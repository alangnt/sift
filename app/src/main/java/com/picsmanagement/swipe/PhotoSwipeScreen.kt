package com.picsmanagement.swipe

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.graphics.graphicsLayer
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
            SwipeScreen(vm, partialAccess = access == MediaAccess.Partial, onAllowAll = askForAccess)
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

// ---------------------------------------------------------------- swipe

@Composable
private fun SwipeScreen(vm: PhotoViewModel, partialAccess: Boolean, onAllowAll: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Android shows its own "Move N items to trash?" dialog. We learn the answer here.
    var pendingTrash by remember { mutableStateOf<List<Photo>>(emptyList()) }
    val trashLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            vm.onTrashed(pendingTrash)
            Toast.makeText(context, "Moved ${pendingTrash.size} to trash", Toast.LENGTH_SHORT).show()
        }
        pendingTrash = emptyList()
    }

    fun confirmTrash() {
        val photos = vm.toTrash
        if (photos.isEmpty()) return
        try {
            val request = MediaStore.createTrashRequest(context.contentResolver, photos.map { it.uri }, true)
            pendingTrash = photos
            trashLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
        } catch (e: Exception) {
            Toast.makeText(context, "Could not trash photos: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    val current = vm.remaining.firstOrNull()
    val next = vm.remaining.getOrNull(1)
    val swipeState = rememberSwipeState(current?.id ?: -1L)

    fun decide(photo: Photo, direction: SwipeDirection) {
        when (direction) {
            SwipeDirection.Right -> vm.keep(photo)
            SwipeDirection.Left -> vm.markForTrash(photo)
        }
    }

    /** Keep/Trash buttons: same fly-out animation as a real swipe. */
    fun swipeWithButton(direction: SwipeDirection) {
        val photo = current ?: return
        if (swipeState.isAnimating) return // ignore double taps
        scope.launch {
            swipeState.flyOut(direction)
            decide(photo, direction)
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Wordmark(Modifier.weight(1f))
            OutlineButton("↶ Undo", onClick = vm::undo, enabled = vm.canUndo)
        }

        // Progress
        val total = vm.photos.size
        val reviewed = vm.reviewedCount
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("01", "Review", Modifier.weight(1f))
            Text(
                "${reviewed.toString().padStart(total.toString().length, '0')} / $total  ·  " +
                    "${if (total == 0) 0 else reviewed * 100 / total}% COMPLETE",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.TextMuted,
            )
        }
        Spacer(Modifier.height(10.dp))
        ProgressLine(if (total == 0) 0f else reviewed / total.toFloat())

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

        // Card stack
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                !vm.hasLoaded -> Text("Loading photos…", color = Palette.TextMuted, style = MaterialTheme.typography.bodyMedium)

                current == null -> DoneMessage(reviewed = reviewed, total = total)

                else -> {
                    if (next != null) {
                        // The next photo waits behind, slightly smaller and dimmed.
                        PhotoFrame(
                            photo = next,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = 0.94f
                                    scaleY = 0.94f
                                    alpha = 0.35f
                                },
                        )
                    }
                    key(current.id) {
                        SwipeCard(
                            photo = current,
                            state = swipeState,
                            onSwiped = { direction -> decide(current, direction) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        // Keep / Trash
        if (current != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlineButton(
                    "← Trash",
                    onClick = { swipeWithButton(SwipeDirection.Left) },
                    color = Palette.Danger,
                    emphasized = true,
                    modifier = Modifier.weight(1f),
                )
                OutlineButton(
                    "Keep →",
                    onClick = { swipeWithButton(SwipeDirection.Right) },
                    color = Palette.Accent,
                    emphasized = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Confirm the trash
        val trashCount = vm.toTrash.size
        if (trashCount > 0) {
            Spacer(Modifier.height(16.dp))
            Hairline()
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "$trashCount marked for trash",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Recoverable for 30 days.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextMuted,
                    )
                }
                OutlineButton("Move to trash", onClick = ::confirmTrash, color = Palette.Danger, emphasized = true)
            }
        }
    }
}

@Composable
private fun DoneMessage(reviewed: Int, total: Int) {
    Column(Modifier.fillMaxWidth()) {
        SectionLabel("02", "Done")
        Spacer(Modifier.height(12.dp))
        if (total == 0) {
            Text("No photos found.", style = MaterialTheme.typography.displaySmall)
        } else {
            Text(
                buildAnnotatedString {
                    append("All ")
                    withStyle(SpanStyle(color = Palette.Accent)) { append("caught up") }
                    append(".")
                },
                style = MaterialTheme.typography.displaySmall,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "$reviewed of $total photos reviewed.",
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextMuted,
            )
        }
    }
}
