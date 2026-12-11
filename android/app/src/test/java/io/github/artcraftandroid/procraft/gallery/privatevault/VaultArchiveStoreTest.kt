package io.github.artcraftandroid.procraft.gallery.privatevault

import java.io.File
import io.github.artcraftandroid.procraft.gallery.Artwork
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VaultArchiveStoreTest {
    @get:Rule val temporary = TemporaryFolder()
    private val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")

    private fun project(root: File): File = File(root, "artwork-original").apply {
        mkdirs()
        File(this, "artwork.json").writeText("{\"name\":\"Private Ink\"}")
        File(this, "layers").mkdirs()
        File(this, "layers/0.bin").writeBytes(ByteArray(4096) { (it % 251).toByte() })
        File(this, "thumbnail.png").writeBytes(byteArrayOf(1, 2, 3))
    }

    @Test
    fun lockAndRestorePreserveEveryProjectFile() {
        val gallery = temporary.newFolder("gallery")
        val source = project(gallery)
        val original = source.walkTopDown().filter { it.isFile }.associate { it.relativeTo(source).path to it.readBytes() }
        val vault = VaultArchiveStore(temporary.newFolder("vault")) { key }
        val result = vault.lock(Artwork(source, "Private Ink", 100, 100, 1), gallery)
        assertFalse(result.cleanupPending)
        assertFalse(source.exists())
        val private = vault.list().single()
        assertEquals("Private Ink", private.name)
        vault.restore(private.id, gallery)
        val restored = gallery.listFiles()!!.single()
        for ((path, bytes) in original) assertArrayEquals(bytes, File(restored, path).readBytes())
        assertTrue(vault.list().isEmpty())
    }

    @Test
    fun tamperedArchiveNeverPublishesPlaintextProject() {
        val gallery = temporary.newFolder("gallery")
        val root = temporary.newFolder("vault")
        val source = project(gallery)
        val vault = VaultArchiveStore(root) { key }
        vault.lock(Artwork(source, "Private Ink", 100, 100, 1), gallery)
        val id = vault.list().single().id
        val project = File(root, "entries/$id/project.pcv")
        val bytes = project.readBytes().apply { this[40] = (this[40].toInt() xor 1).toByte() }
        project.writeBytes(bytes)
        assertThrows(Exception::class.java) { vault.restore(id, gallery) }
        assertTrue(gallery.listFiles()!!.isEmpty())
        assertTrue(project.isFile)
    }
}
