package io.github.artcraftandroid.procraft.gallery

import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GalleryTrashTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun wholeStackSurvivesMoveAndRestore() {
        val gallery = temp.newFolder("artworks")
        val trash = GalleryTrash(gallery, File(temp.root, "trash"))
        val stack = File(gallery, "stack").apply { mkdir() }
        File(stack, "stack.json").writeText("name")
        File(stack, "drawing").mkdir()
        File(stack, "drawing/layers.bin").writeBytes(byteArrayOf(1, 2, 3))
        assertTrue(trash.trash(stack))
        assertFalse(stack.exists())
        assertTrue(trash.restore(File(trash.root, "stack")))
        assertArrayEquals(byteArrayOf(1, 2, 3), File(stack, "drawing/layers.bin").readBytes())
        assertEquals("name", File(stack, "stack.json").readText())
    }

    @Test
    fun collisionAndOutOfStorePathsCannotOverwrite() {
        val gallery = temp.newFolder("artworks")
        val trash = GalleryTrash(gallery, temp.newFolder("trash"))
        val source = File(gallery, "drawing").apply { mkdir() }
        File(trash.root, "drawing").mkdir()
        assertFalse(trash.trash(source))
        assertTrue(source.isDirectory)
        assertFalse(trash.trash(temp.root))
        assertFalse(trash.remove(source))
        assertTrue(source.isDirectory)
    }
}
