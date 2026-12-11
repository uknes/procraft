package io.github.artcraftandroid.procraft.ui

import io.github.artcraftandroid.procraft.gallery.Artwork
import io.github.artcraftandroid.procraft.gallery.Stack
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class GalleryBrowserTest {
    private val ink = Artwork(File("/artworks/folder/ink"), "Ink Study", 400, 400, 10)
    private val sketch = Artwork(File("/artworks/sketch"), "Sketch", 100, 100, 20)
    private val entries = browseArtworks(listOf(Stack(File("/artworks/folder"), "Manga", listOf(ink)), sketch))

    @Test
    fun searchMatchesNamesStacksAndTags() {
        for (query in listOf(" INK ", "manga", "samurai")) {
            assertEquals(listOf(ink), filterArtworks(entries, query, BrowseOrder.Recent, emptySet(), mapOf("ink" to "samurai")).map { it.artwork })
        }
    }

    @Test
    fun sortingAndFavorites() {
        assertEquals(listOf(sketch, ink), filterArtworks(entries, "", BrowseOrder.Recent, emptySet(), emptyMap()).map { it.artwork })
        assertEquals(listOf(ink, sketch), filterArtworks(entries, "", BrowseOrder.Size, emptySet(), emptyMap()).map { it.artwork })
        assertEquals(listOf(ink), filterArtworks(entries, "", BrowseOrder.Favorites, setOf("ink"), emptyMap()).map { it.artwork })
    }
}
