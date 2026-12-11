package io.github.artcraftandroid.procraftpocket

import java.io.File

enum class GalleryFilter(val label: String) {
    All("All artwork"),
    Recent("Recent"),
    Favorites("Favorites"),
    Name("Name A–Z"),
    Size("Canvas size"),
}

/** Stable artwork directory name survives moves between the gallery and native stacks. */
fun filterGallery(items: List<GalleryItem>, query: String, filter: GalleryFilter, favorites: Set<String>, tags: Map<String, Set<String>> = emptyMap()): List<GalleryItem> {
    val term = query.trim()
    val matching = items.filter {
        it.name.contains(term, ignoreCase = true) ||
            tags[File(it.dir).name].orEmpty().any { tag -> tag.contains(term, ignoreCase = true) }
    }
    return when (filter) {
        GalleryFilter.All -> matching
        GalleryFilter.Recent -> matching.sortedByDescending { it.modifiedMs }
        GalleryFilter.Favorites -> matching.filter { File(it.dir).name in favorites }
        GalleryFilter.Name -> matching.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        GalleryFilter.Size -> matching.sortedByDescending { it.width.toLong() * it.height.toLong() }
    }
}
