package io.github.artcraftandroid.procraftpocket

import java.io.File

enum class GalleryFilter(val label: String) {
    All("All artwork"),
    Recent("Recent"),
    Favorites("Favorites"),
}

/** Stable artwork directory name survives moves between the gallery and native stacks. */
fun filterGallery(items: List<GalleryItem>, query: String, filter: GalleryFilter, favorites: Set<String>): List<GalleryItem> {
    val matching = items.filter { it.name.contains(query.trim(), ignoreCase = true) }
    return when (filter) {
        GalleryFilter.All -> matching
        GalleryFilter.Recent -> matching.sortedByDescending { it.modifiedMs }
        GalleryFilter.Favorites -> matching.filter { File(it.dir).name in favorites }
    }
}
