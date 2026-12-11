package io.github.artcraftandroid.procraftpocket

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/** Private names are only loaded after native authentication; no private thumbnails are cached. */
@Composable
internal fun PrivateVaultGallery(vm: PocketViewModel) {
    val c = LocalPocketColors.current
    val context = LocalContext.current
    val activity = VaultAuthentication.activity(context) as? ComponentActivity
    var unlocked by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<PrivateArtwork>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    var restore by remember { mutableStateOf<PrivateArtwork?>(null) }
    var authenticating by remember { mutableStateOf(false) }
    var cleanupPending by remember { mutableStateOf(false) }
    val request = remember { arrayOfNulls<android.os.CancellationSignal>(1) }
    val active = remember { booleanArrayOf(true) }

    fun lock() {
        unlocked = false
        entries = emptyList()
        restore = null
        message = null
        cleanupPending = false
    }

    fun foreground() = active[0] && activity?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == true

    DisposableEffect(activity) {
        active[0] = true
        val window = activity?.window
        val wasSecure = window?.attributes?.flags?.and(WindowManager.LayoutParams.FLAG_SECURE) != 0
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) lock() }
        activity?.lifecycle?.addObserver(observer)
        onDispose {
            active[0] = false
            request[0]?.cancel()
            activity?.lifecycle?.removeObserver(observer)
            lock()
            if (!wasSecure) window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    fun authenticate(title: String, action: () -> Unit) {
        if (authenticating || vm.busy) return
        authenticating = true
        request[0] = VaultAuthentication.request(context, title) { ok, error ->
            authenticating = false
            if (foreground()) {
                if (ok) action() else message = error
            }
        }
    }

    fun load() = vm.readVault { result ->
        if (foreground()) result.fold(
            onSuccess = { entries = it; unlocked = true; cleanupPending = vm.vaultCleanupPending(); message = null },
            onFailure = { lock(); message = it.message ?: "Vault could not be opened." },
        )
    }

    Column(Modifier.fillMaxSize().background(c.gallery).padding(WindowInsets.safeDrawing.asPaddingValues()).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("‹ Gallery", Modifier.clickable(enabled = !vm.busy) { vm.showVault(false) }, color = c.accent, fontSize = 15.sp)
            Spacer(Modifier.width(16.dp))
            Text("Private Vault", color = c.galleryTitle, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(24.dp))
        if (!unlocked) {
            Text("Your artwork stays encrypted on this device.", color = c.galleryTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Use your fingerprint or Android screen lock. Private projects can be restored to the gallery after authentication.", color = c.gallerySize, fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))
            VaultAction("Unlock vault", !authenticating && !vm.busy) { authenticate("Unlock Private Vault") { load() } }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VaultAction("Lock vault", !vm.busy) { lock() }
                if (cleanupPending) VaultAction("Retry cleanup", !vm.busy) {
                    authenticate("Verify and clean private copies") {
                        vm.retryVaultCleanup { result ->
                            if (foreground() && unlocked) {
                                cleanupPending = vm.vaultCleanupPending()
                                message = result.fold({ if (it) "Cleanup complete." else "Some plaintext copies remain." }, { it.message })
                            }
                        }
                    }
                }
            }
            if (cleanupPending) Text("A previous move left a plaintext copy in internal storage. Retry cleanup before restoring.", color = c.gallerySize, fontSize = 13.sp)
            if (entries.isEmpty()) Text("No private artwork", Modifier.padding(vertical = 12.dp), color = c.gallerySize)
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(entries, key = { it.id }) { entry ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.glass)
                        .clickable(enabled = !vm.busy && !cleanupPending) { restore = entry }.padding(14.dp)) {
                        Text(entry.name, color = c.galleryTitle, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text("Encrypted artwork · Restore to gallery", color = c.gallerySize, fontSize = 12.sp)
                    }
                }
            }
        }
        if (vm.busy) Text("Working… keep ProCraft open.", Modifier.padding(vertical = 8.dp), color = c.gallerySize)
        message?.let { Text(it, Modifier.padding(vertical = 8.dp), color = c.gallerySize, fontSize = 13.sp) }
    }
    restore?.let { entry ->
        AlertDialog(
            onDismissRequest = { restore = null },
            containerColor = c.gallery,
            title = { Text("Restore to gallery?", color = c.galleryTitle) },
            text = { Text("This makes the editable artwork visible in the normal gallery again.", color = c.gallerySize) },
            confirmButton = {
                TextButton(onClick = {
                    restore = null
                    authenticate("Restore private artwork") {
                        vm.restorePrivate(entry.id) { result ->
                            if (foreground() && unlocked) result.fold(
                                onSuccess = { entries = it; message = "Artwork restored." },
                                onFailure = { message = it.message ?: "Restore failed." },
                            )
                        }
                    }
                }) { Text("Restore", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { restore = null }) { Text("Cancel", color = c.gallerySize) } },
        )
    }
}

@Composable
private fun VaultAction(label: String, enabled: Boolean, action: () -> Unit) {
    val c = LocalPocketColors.current
    Text(label, Modifier.clip(RoundedCornerShape(12.dp)).background(c.glass).clickable(enabled = enabled, onClick = action).padding(horizontal = 14.dp, vertical = 12.dp),
        color = if (enabled) c.accent else c.gallerySize, fontSize = 15.sp, fontWeight = FontWeight.Medium)
}
