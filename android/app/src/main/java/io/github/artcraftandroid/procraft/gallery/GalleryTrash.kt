package io.github.artcraftandroid.procraft.gallery

import java.io.File
import java.nio.file.Files

/**
 * Recoverable deletion for the full Android gallery. Whole artwork/stack directories move
 * to a separate sibling directory, outside the native artwork store and its recovery scans.
 * Nothing is overwritten, and failed moves leave the source intact.
 */
internal class GalleryTrash(private val gallery: File, val root: File) {
    init {
        require(gallery.canonicalFile != root.canonicalFile)
        require(!root.canonicalFile.toPath().startsWith(gallery.canonicalFile.toPath()))
        require(!gallery.canonicalFile.toPath().startsWith(root.canonicalFile.toPath()))
    }

    private fun move(source: File, destination: File): Boolean = runCatching {
        require(source.isDirectory && !Files.isSymbolicLink(source.toPath()))
        require(destination.isDirectory || destination.mkdirs())
        val target = File(destination, source.name)
        require(!target.exists())
        Files.move(source.toPath(), target.toPath())
        true
    }.getOrDefault(false)

    @Synchronized
    fun trash(source: File): Boolean = runCatching {
        val path = source.canonicalFile.toPath()
        val base = gallery.canonicalFile.toPath()
        require(path.startsWith(base) && path != base)
        require(base.relativize(path).nameCount in 1..2)
        move(source, root)
    }.getOrDefault(false)

    @Synchronized
    fun restore(source: File): Boolean = runCatching {
        require(source.canonicalFile.parentFile == root.canonicalFile)
        move(source, gallery)
    }.getOrDefault(false)

    @Synchronized
    fun remove(source: File): Boolean = runCatching {
        require(source.canonicalFile.parentFile == root.canonicalFile)
        require(source.isDirectory && !Files.isSymbolicLink(source.toPath()))
        source.deleteRecursively()
    }.getOrDefault(false)
}
