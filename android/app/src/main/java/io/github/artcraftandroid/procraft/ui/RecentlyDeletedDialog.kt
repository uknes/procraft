package io.github.artcraftandroid.procraft.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.artcraftandroid.procraft.canvas.CanvasViewModel
import io.github.artcraftandroid.procraft.gallery.GalleryEntry
import io.github.artcraftandroid.procraft.gallery.Stack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun RecentlyDeletedDialog(vm: CanvasViewModel, close: () -> Unit) {
    val entries by produceState<List<GalleryEntry>?>(null, vm.galleryVersion) {
        value = withContext(Dispatchers.IO) { vm.trashStore.list() }
    }
    var deleting by remember { mutableStateOf<GalleryEntry?>(null) }
    AlertDialog(
        onDismissRequest = close,
        containerColor = Pc.GalleryPopover,
        title = { Text("Recently Deleted", color = Pc.GalleryTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Restore artworks or permanently remove them. Deleted stacks are restored as a whole.", color = Pc.GalleryText, fontSize = 13.sp)
                if (entries == null) Text("Loading…", color = Pc.GalleryText)
                else if (entries.orEmpty().isEmpty()) Text("No deleted artwork", color = Pc.GalleryText)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(entries.orEmpty(), key = { it.dir.path }) { entry ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Pc.Row).padding(10.dp)) {
                            Text(entry.name, color = Pc.Text, fontWeight = FontWeight.SemiBold)
                            if (entry is Stack) Text("${entry.artworks.size} artworks", color = Pc.TextDim, fontSize = 12.sp)
                            Row {
                                TextButton(onClick = { vm.restoreDeleted(entry) }, enabled = !vm.galleryTrashBusy) { Text("Restore", color = Pc.Accent) }
                                TextButton(onClick = { deleting = entry }, enabled = !vm.galleryTrashBusy) { Text("Delete permanently", color = Pc.TextDim) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Done", color = Pc.Accent) } },
    )
    deleting?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = Pc.GalleryPopover,
            title = { Text("Permanently delete?", color = Pc.GalleryTitle) },
            text = { Text("This removes “${entry.name}” and cannot be undone.", color = Pc.GalleryText) },
            confirmButton = { TextButton(onClick = { deleting = null; vm.permanentlyDelete(entry) }, enabled = !vm.galleryTrashBusy) { Text("Delete", color = Pc.Accent) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel", color = Pc.TextDim) } },
        )
    }
}
