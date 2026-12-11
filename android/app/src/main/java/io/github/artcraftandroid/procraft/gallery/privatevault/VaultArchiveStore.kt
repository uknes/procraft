package io.github.artcraftandroid.procraft.gallery.privatevault

import java.io.File
import io.github.artcraftandroid.procraft.gallery.Artwork
import java.io.OutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.nio.file.Files
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.FutureTask
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.SecretKey

internal data class PrivateArtwork(val id: String, val name: String)
internal data class VaultMoveResult(val cleanupPending: Boolean)

/**
 * Private archive store, outside the normal artwork store and Android backup. It never
 * deletes the only verified copy of a project. A crash can leave a redundant copy rather
 * than lose an artwork. Private editing is intentionally not supported by this archive layer.
 */
internal class VaultArchiveStore(
    private val root: File,
    private val testKeyProvider: (() -> SecretKey)? = null,
) {
    private val entries = File(root, "entries")
    private val pending = File(root, "pending-cleanup")
    private val staging = File(root, "staging")
    private val sink = object : OutputStream() {
        override fun write(b: Int) = Unit
        override fun write(b: ByteArray, off: Int, len: Int) = Unit
    }

    private fun validId(id: String) = runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)
    private fun entry(id: String): File {
        require(validId(id))
        return File(entries, id)
    }

    fun hasArchives(): Boolean = entries.listFiles().orEmpty().any { it.isDirectory && validId(it.name) }

    private fun key(create: Boolean): SecretKey = testKeyProvider?.invoke() ?: VaultKeys.existing()
        ?: if (create && !hasArchives() && !cleanupPending()) VaultKeys.createForNewVault() else error("Vault key is unavailable. Do not reset it.")

    private fun move(source: File, dest: File) {
        require(!dest.exists()) { "Destination already exists" }
        Files.move(source.toPath(), dest.toPath(), StandardCopyOption.ATOMIC_MOVE)
    }

    /** Persist directory entries before deleting the source of a move. Fail closed on I/O errors. */
    private fun syncDirectory(dir: File) {
        FileChannel.open(dir.toPath(), StandardOpenOption.READ).use { it.force(true) }
    }

    private fun writeEncrypted(file: File, bytes: ByteArray, key: SecretKey) {
        file.outputStream().use { out ->
            bytes.inputStream().use { VaultCipher.encrypt(it, out, key) }
            out.fd.sync()
        }
    }

    private fun verify(archive: File, key: SecretKey) {
        archive.inputStream().use { VaultCipher.decrypt(it, sink, key) }
    }

    /** Serialize the complete native project without a plaintext ZIP file on disk. */
    private fun archive(source: File, out: File, key: SecretKey) {
        val pipeIn = PipedInputStream(128 * 1024)
        val pipeOut = PipedOutputStream(pipeIn)
        val producer = FutureTask {
            ZipOutputStream(pipeOut).use { zip ->
                for (file in source.walkTopDown().onEnter { dir ->
                    require(!Files.isSymbolicLink(dir.toPath())) { "Unexpected link in project" }
                    true
                }.onFail { _, error -> throw error }) {
                    if (file == source) continue
                    require(!Files.isSymbolicLink(file.toPath())) { "Unexpected link in project" }
                    require(file.isFile || file.isDirectory) { "Unsupported project entry" }
                    val relative = file.relativeTo(source).invariantSeparatorsPath
                    zip.putNextEntry(ZipEntry(if (file.isDirectory) "$relative/" else relative))
                    if (file.isFile) file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
        val thread = Thread(producer, "procraft-vault-archive").apply { isDaemon = true; start() }
        try {
            pipeIn.use { input ->
                out.outputStream().use { output ->
                    VaultCipher.encrypt(input, output, key)
                    output.fd.sync()
                }
            }
            producer.get()
        } finally {
            runCatching { pipeIn.close() }
            runCatching { pipeOut.close() }
            if (!producer.isDone) thread.join()
        }
    }

    @Synchronized
    fun lock(item: Artwork, galleryRoot: File): VaultMoveResult {
        val source = item.dir
        require(source.isDirectory && !Files.isSymbolicLink(source.toPath()))
        require(source.canonicalFile.toPath().startsWith(galleryRoot.canonicalFile.toPath()) && source.canonicalFile != galleryRoot.canonicalFile)
        entries.mkdirs()
        pending.mkdirs()
        staging.mkdirs()
        val key = key(create = true)
        val id = UUID.randomUUID().toString()
        val draft = File(staging, "$id-encrypt")
        check(draft.mkdir())
        val published = entry(id)
        try {
            val project = File(draft, "project.pcv")
            archive(source, project, key)
            writeEncrypted(File(draft, "name.pcv"), item.name.toByteArray(Charsets.UTF_8), key)
            verify(project, key)
            verify(File(draft, "name.pcv"), key)
            syncDirectory(draft)
            move(draft, published)
            syncDirectory(entries)
            syncDirectory(root)
            val old = File(pending, id)
            try {
                move(source, old)
            } catch (failure: Exception) {
                // The original is still present. The encrypted backup may safely be kept.
                throw IllegalStateException("Encrypted backup created, but the public artwork could not be moved.", failure)
            }
            // If durability of the move cannot be confirmed, keep the recoverable plaintext
            // quarantined and report cleanup needed instead of deleting it.
            val durable = runCatching {
                syncDirectory(pending)
                source.parentFile?.let(::syncDirectory)
            }.isSuccess
            return VaultMoveResult(!durable || !old.deleteRecursively())
        } finally {
            if (draft.exists()) draft.deleteRecursively()
        }
    }

    @Synchronized
    fun list(): List<PrivateArtwork> {
        if (!hasArchives()) return emptyList()
        val key = key(create = false)
        return entries.listFiles().orEmpty().filter { it.isDirectory && validId(it.name) }
            .sortedByDescending { it.lastModified() }
            .map { dir ->
                val output = java.io.ByteArrayOutputStream()
                File(dir, "name.pcv").inputStream().use { VaultCipher.decrypt(it, output, key) }
                PrivateArtwork(dir.name, output.toString(Charsets.UTF_8.name()))
            }
    }

    fun cleanupPending(): Boolean = pending.listFiles().orEmpty().isNotEmpty()

    /** Leftovers from interrupted operations are never visible in the gallery. */
    @Synchronized
    fun clearInterruptedStaging() {
        for (dir in staging.listFiles().orEmpty()) {
            val id = dir.name.removeSuffix("-restore").removeSuffix("-encrypt")
            if (validId(id)) dir.deleteRecursively()
        }
    }

    /** Explicit authenticated retry. Only remove old plaintext after verifying its encrypted backup. */
    @Synchronized
    fun retryCleanup(): Boolean {
        val key = key(create = false)
        for (old in pending.listFiles().orEmpty()) {
            if (!validId(old.name)) continue
            val backup = File(entry(old.name), "project.pcv")
            if (backup.isFile) {
                verify(backup, key)
                old.deleteRecursively()
            }
        }
        return !cleanupPending()
    }

    @Synchronized
    fun restore(id: String, galleryRoot: File) {
        check(!cleanupPending()) { "Resolve pending plaintext cleanup before restoring." }
        val dir = entry(id)
        val key = key(create = false)
        staging.mkdirs()
        val work = File(staging, UUID.randomUUID().toString() + "-restore")
        check(work.mkdir())
        try {
            val zip = File(work, "verified.zip")
            File(dir, "project.pcv").inputStream().use { input ->
                zip.outputStream().use { output -> VaultCipher.decrypt(input, output, key); output.fd.sync() }
            }
            val project = File(work, "project").apply { check(mkdir()) }
            extract(zip, project)
            project.walkBottomUp().filter { it.isDirectory }.forEach(::syncDirectory)
            // Use a fresh opaque project directory to avoid replacing a public artwork.
            galleryRoot.mkdirs()
            move(project, File(galleryRoot, UUID.randomUUID().toString()))
            syncDirectory(galleryRoot)
            // The public project is now complete. Keep a redundant encrypted copy if removal fails.
            if (!dir.deleteRecursively()) error("Artwork restored; encrypted backup could not be removed.")
        } finally {
            work.deleteRecursively()
        }
    }

    private fun extract(zip: File, destination: File) {
        val root = destination.canonicalFile.toPath()
        var count = 0
        var total = 0L
        val buffer = ByteArray(64 * 1024)
        ZipInputStream(zip.inputStream().buffered()).use { input ->
            while (true) {
                val item = input.nextEntry ?: break
                require(++count <= 100_000) { "Archive has too many entries" }
                val file = File(destination, item.name).canonicalFile
                require(file.toPath().startsWith(root) && file.toPath() != root) { "Unsafe archive path" }
                if (item.isDirectory) {
                    check(file.isDirectory || file.mkdirs())
                } else {
                    check(file.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
                    check(!file.exists())
                    file.outputStream().use { output ->
                        while (true) {
                            val size = input.read(buffer)
                            if (size < 0) break
                            total += size
                            require(total <= 8L * 1024 * 1024 * 1024) { "Archive exceeds restoration limit" }
                            output.write(buffer, 0, size)
                        }
                        output.fd.sync()
                    }
                }
                input.closeEntry()
            }
        }
        require(count > 0) { "Empty artwork archive" }
    }
}
