package io.github.artcraftandroid.procraftpocket

import org.junit.Assert.assertEquals
import org.junit.Test

class GalleryOrganizationTest {
    private val ink = GalleryItem("/gallery/stack/a", "Ink Study", 100, 100, 10)
    private val pencil = GalleryItem("/gallery/b", "Pencil", 100, 100, 20)
    private val items = listOf(ink, pencil)

    @Test
    fun searchIsTrimmedAndCaseInsensitive() {
        assertEquals(listOf(ink), filterGallery(items, " INK ", GalleryFilter.All, emptySet()))
    }

    @Test
    fun recentSortsNewestFirst() {
        assertEquals(listOf(pencil, ink), filterGallery(items, "", GalleryFilter.Recent, emptySet()))
    }

    @Test
    fun favoriteSurvivesFolderMove() {
        assertEquals(listOf(ink), filterGallery(items, "", GalleryFilter.Favorites, setOf("a")))
        val moved = ink.copy(dir = "/gallery/a")
        assertEquals(listOf(moved), filterGallery(listOf(moved), "", GalleryFilter.Favorites, setOf("a")))
    }
}
