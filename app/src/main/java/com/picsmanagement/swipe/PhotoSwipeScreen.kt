package com.picsmanagement.swipe

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

/** Top of the app: asks for photo access, then shows the swipe screen. */
@Composable
fun PhotoSwipeApp(vm: PhotoViewModel = viewModel()) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(MediaAccess.current(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        access = MediaAccess.current(context)
        if (access != MediaAccess.None) vm.load() // also catches a new "Select photos" choice
    }

    // The user may change the permission in Settings while the app is in the background.
    LifecycleResumeEffect(Unit) {
        access = MediaAccess.current(context)
        onPauseOrDispose { }
    }

    LaunchedEffect(access) {
        if (access != MediaAccess.None) vm.load()
    }

    val askForAccess = { permissionLauncher.launch(MediaAccess.permissionsToRequest()) }

    Box(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        if (access == MediaAccess.None) {
            PermissionScreen(onGrant = askForAccess)
        } else {
            MainScreen(vm, partialAccess = access == MediaAccess.Partial, onAllowAll = askForAccess)
        }
    }
}

// ---------------------------------------------------------------- permission

@Composable
private fun PermissionScreen(onGrant: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        Wordmark(Modifier.padding(vertical = 8.dp))
        Spacer(Modifier.weight(1f))

        SectionLabel("00", "Setup")
        Spacer(Modifier.height(12.dp))
        Text(
            buildAnnotatedString {
                append("Sort your photos, ")
                withStyle(SpanStyle(color = Palette.Accent)) { append("one swipe") }
                append(" at a time.")
            },
            style = MaterialTheme.typography.displaySmall,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "Nothing leaves your gallery until you confirm. Trashed photos stay recoverable for 30 days.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextMuted,
        )

        Spacer(Modifier.height(28.dp))
        Hairline()
        LegendRow(arrow = "←", gesture = "Swipe left", action = "Trash", color = Palette.Danger)
        Hairline()
        LegendRow(arrow = "→", gesture = "Swipe right", action = "Keep", color = Palette.Accent)
        Hairline()

        Spacer(Modifier.weight(1f))
        OutlineButton(
            "Allow access to photos →",
            onClick = onGrant,
            color = Palette.Accent,
            emphasized = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            // If the user refused twice, Android stops showing the dialog: Settings is the only way.
            "OPEN APP SETTINGS",
            style = MaterialTheme.typography.labelLarge,
            color = Palette.TextMuted,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clickable {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        )
                    )
                }
                .padding(16.dp),
        )
    }
}

@Composable
private fun LegendRow(arrow: String, gesture: String, action: String, color: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(arrow, color = color, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(16.dp))
        Text(gesture, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(action.uppercase(), color = color, style = MaterialTheme.typography.labelSmall)
    }
}

// ---------------------------------------------------------------- main

private enum class Tab { All, Folders }

/** Header, ALL / FOLDERS tabs, and the APPLY footer shared by both tabs. */
@Composable
private fun MainScreen(vm: PhotoViewModel, partialAccess: Boolean, onAllowAll: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    // Android shows its own "Move N items to trash?" dialog. We learn the answer here.
    var pendingTrash by remember { mutableStateOf<List<Photo>>(emptyList()) }
    val trashLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            vm.onTrashed(pendingTrash)
            toast("Moved ${pendingTrash.size} to trash")
        }
        pendingTrash = emptyList()
    }

    fun startTrash() {
        val photos = vm.toTrash
        if (photos.isEmpty()) return
        try {
            val request = MediaStore.createTrashRequest(context.contentResolver, photos.map { it.uri }, true)
            pendingTrash = photos
            trashLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
        } catch (e: Exception) {
            toast("Could not trash photos: ${e.message}")
        }
    }

    // Moving files we didn't create needs the user's OK too ("Allow Photo Swipe to modify N photos?").
    var pendingMoves by remember { mutableStateOf<List<Pair<Photo, String>>>(emptyList()) }
    val writeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val moves = pendingMoves
        pendingMoves = emptyList()
        if (result.resultCode == Activity.RESULT_OK) {
            scope.launch {
                val report = vm.applyMoves(moves)
                toast(
                    listOfNotNull(
                        "Moved ${report.moved + report.copied} to folders",
                        "${report.copied} copied, originals go to trash".takeIf { report.copied > 0 },
                        "${report.failed} failed".takeIf { report.failed > 0 },
                    ).joinToString(" · ")
                )
                startTrash() // then the trash, if any (including originals of copied photos)
            }
        }
    }

    /** APPLY: first the folder moves, then the trash. */
    fun apply() {
        val moves = vm.toMove
        if (moves.isEmpty()) return startTrash()
        try {
            val request = MediaStore.createWriteRequest(context.contentResolver, moves.map { it.first.uri })
            pendingMoves = moves
            writeLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
        } catch (e: Exception) {
            toast("Could not move photos: ${e.message}")
        }
    }

    // "Media management" special access: lets the app skip Android's confirmation dialogs.
    var canManageMedia by remember { mutableStateOf(canManageMedia(context)) }
    LifecycleResumeEffect(Unit) {
        canManageMedia = canManageMedia(context)
        onPauseOrDispose { }
    }

    // Navigation: which tab, and which folder is open inside FOLDERS. Survives rotation.
    var tab by rememberSaveable { mutableStateOf(Tab.All) }
    var openFolder by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = tab == Tab.Folders && openFolder != null) { openFolder = null }
    BackHandler(enabled = tab == Tab.Folders && openFolder == null) { tab = Tab.All }

    Column(Modifier.fillMaxSize()) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Wordmark(Modifier.weight(1f))
            OutlineButton("↶ Undo", onClick = vm::undo, enabled = vm.canUndo)
        }
        Spacer(Modifier.height(12.dp))

        Tabs(
            titles = listOf("All · ${vm.remaining.size}", "Folders · ${vm.folderSummaries.size}"),
            selected = tab.ordinal,
            onSelect = { index ->
                val picked = Tab.entries[index]
                if (picked == Tab.Folders && tab == Tab.Folders) openFolder = null // tap again = back to list
                tab = picked
            },
        )

        if (partialAccess) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .border(1.dp, Palette.Hairline, SquareShape)
                    .padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Only some photos are shared.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextMuted,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "CHANGE ↗",
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.Accent,
                    modifier = Modifier
                        .clickable(onClick = onAllowAll)
                        .padding(14.dp),
                )
            }
        }

        Box(Modifier.weight(1f)) {
            val folder = openFolder
            when {
                !vm.hasLoaded -> Text(
                    "Loading photos…",
                    color = Palette.TextMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.Center),
                )
                tab == Tab.All -> ReviewPane(vm, folder = null)
                folder != null -> key(folder) { ReviewPane(vm, folder = folder, onBack = { openFolder = null }) }
                else -> FoldersPane(vm.folderSummaries, onOpen = { openFolder = it })
            }
        }

        PendingFooter(
            trashCount = vm.toTrash.size,
            moveCount = vm.toMove.size,
            canManageMedia = canManageMedia,
            onApply = ::apply,
        )
    }
}

/** Pending changes: nothing happens on disk until APPLY. Hidden when nothing is pending. */
@Composable
private fun PendingFooter(trashCount: Int, moveCount: Int, canManageMedia: Boolean, onApply: () -> Unit) {
    if (trashCount + moveCount == 0) return
    val context = LocalContext.current
    Column {
        Spacer(Modifier.height(16.dp))
        Hairline()
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    listOfNotNull(
                        "$trashCount to trash".takeIf { trashCount > 0 },
                        "$moveCount to folders".takeIf { moveCount > 0 },
                    ).joinToString("  ·  "),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (canManageMedia) {
                    Text(
                        "Nothing changes until you apply.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextMuted,
                    )
                } else {
                    Text(
                        "Skip confirmations ↗",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.Accent,
                        modifier = Modifier.clickable {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_REQUEST_MANAGE_MEDIA,
                                    Uri.fromParts("package", context.packageName, null),
                                )
                            )
                        },
                    )
                }
            }
            OutlineButton("Apply", onClick = onApply, color = Palette.Accent, emphasized = true)
        }
    }
}

/** True if the user granted "Media management" (Android 12+): no confirmation dialogs needed. */
private fun canManageMedia(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && MediaStore.canManageMedia(context)
