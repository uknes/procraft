package io.github.artcraftandroid.procraft.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.artcraftandroid.procraft.canvas.CanvasViewModel
import io.github.artcraftandroid.procraft.gallery.Artwork
import io.github.artcraftandroid.procraft.gallery.GalleryEntry
import io.github.artcraftandroid.procraft.gallery.Stack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class BrowseArtwork(val artwork: Artwork, val stackName: String? = null)
internal enum class BrowseOrder(val label: String) {
    Recent("Recent"), Name("Name"), Size("Size"), Favorites("Favorites"),
}

internal fun browseArtworks(entries: List<GalleryEntry>): List<BrowseArtwork> = entries.flatMap {
    when (it) {
        is Artwork -> listOf(BrowseArtwork(it))
        is Stack -> it.artworks.map { artwork -> BrowseArtwork(artwork, it.name) }
    }
}

internal fun filterArtworks(
    entries: List<BrowseArtwork>, query: String, order: BrowseOrder,
    favorites: Set<String>, tags: Map<String, String>,
): List<BrowseArtwork> {
    val term = query.trim()
    val filtered = entries.filter {
        val a = it.artwork
        (order != BrowseOrder.Favorites || a.dir.name in favorites) &&
            (a.name.contains(term, ignoreCase = true) ||
                it.stackName.orEmpty().contains(term, ignoreCase = true) ||
                tags[a.dir.name].orEmpty().contains(term, ignoreCase = true))
    }
    return when (order) {
        BrowseOrder.Name -> filtered.sortedBy { it.artwork.name.lowercase(java.util.Locale.ROOT) }
        BrowseOrder.Size -> filtered.sortedByDescending { it.artwork.width.toLong() * it.artwork.height }
        else -> filtered.sortedByDescending { it.artwork.modified }
    }
}

/** Independent search view leaves the native gallery's drag/drop order and stack animations intact. */
@Composable
internal fun GalleryBrowser(vm: CanvasViewModel, close: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("full-gallery-organization", android.content.Context.MODE_PRIVATE) }
    var favorites by remember(prefs) { mutableStateOf(prefs.getStringSet("favorites", emptySet()).orEmpty().toSet()) }
    var tags by remember(prefs) {
        mutableStateOf(prefs.all.filterKeys { it.startsWith("tags:") }.mapNotNull { (key, value) ->
            (value as? String)?.let { key.removePrefix("tags:") to it }
        }.toMap())
    }
    var query by remember { mutableStateOf("") }
    var order by remember { mutableStateOf(BrowseOrder.Recent) }
    var editing by remember { mutableStateOf<Artwork?>(null) }
    val entries by produceState<List<BrowseArtwork>?>(null, vm.galleryVersion) {
        value = withContext(Dispatchers.IO) { browseArtworks(vm.store.list()) }
    }
    val visible = remember(entries, query, order, favorites, tags) {
        filterArtworks(entries.orEmpty(), query, order, favorites, tags)
    }
    AlertDialog(
        onDismissRequest = close,
        containerColor = Pc.GalleryPopover,
        title = { Text("Browse artwork", color = Pc.GalleryTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BasicTextField(
                    query, { query = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Pc.Row).padding(12.dp),
                    textStyle = TextStyle(color = Pc.Text, fontSize = 16.sp), cursorBrush = SolidColor(Pc.Accent),
                    decorationBox = { field ->
                        Box {
                            if (query.isEmpty()) Text("Search names, stacks and tags", color = Pc.TextDim, fontSize = 14.sp)
                            field()
                        }
                    },
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (option in BrowseOrder.entries) {
                        Text(option.label, color = if (order == option) Pc.Accent else Pc.GalleryText,
                            modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(Pc.Row)
                                .clickable { order = option }.padding(horizontal = 10.dp, vertical = 8.dp))
                    }
                }
                if (entries == null) Text("Loading artwork…", color = Pc.GalleryText)
                else if (visible.isEmpty()) Text("No matching artwork", color = Pc.GalleryText)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(visible, key = { it.artwork.dir.path }) { item ->
                        val a = item.artwork
                        val id = a.dir.name
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Pc.Row).padding(8.dp)) {
                            Column(Modifier.weight(1f).clickable(enabled = !vm.opening) { close(); vm.openArtwork(a) }.padding(5.dp)) {
                                Text(a.name, color = Pc.Text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(listOfNotNull(item.stackName, "${a.width} × ${a.height}px").joinToString(" · "), color = Pc.TextDim, fontSize = 12.sp)
                                tags[id]?.takeIf { it.isNotBlank() }?.let { Text(it, color = Pc.TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            }
                            Text(if (id in favorites) "★" else "☆", color = Pc.Accent, fontSize = 22.sp,
                                modifier = Modifier.clickable {
                                    favorites = if (id in favorites) favorites - id else favorites + id
                                    prefs.edit().putStringSet("favorites", favorites).apply()
                                }.padding(8.dp))
                            Text("Tags", color = Pc.Accent, fontSize = 13.sp, modifier = Modifier.clickable { editing = a }.padding(8.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Done", color = Pc.Accent) } },
    )
    editing?.let { a ->
        var value by remember(a.dir) { mutableStateOf(tags[a.dir.name].orEmpty()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = Pc.GalleryPopover,
            title = { Text("Artwork tags", color = Pc.GalleryTitle) },
            text = {
                BasicTextField(value, { value = it.take(512) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().background(Pc.Row).padding(12.dp),
                    textStyle = TextStyle(color = Pc.Text, fontSize = 16.sp), cursorBrush = SolidColor(Pc.Accent))
            },
            confirmButton = { TextButton(onClick = {
                val id = a.dir.name
                val clean = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(", ")
                tags = if (clean.isBlank()) tags - id else tags + (id to clean)
                prefs.edit().apply { if (clean.isBlank()) remove("tags:$id") else putString("tags:$id", clean) }.apply()
                editing = null
            }) { Text("Save", color = Pc.Accent) } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel", color = Pc.TextDim) } },
        )
    }
}
