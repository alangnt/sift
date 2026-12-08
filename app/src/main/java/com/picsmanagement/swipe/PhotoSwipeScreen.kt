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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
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

    if (access == MediaAccess.None) {
        PermissionScreen(onGrant = askForAccess)
    } else {
        SwipeScreen(vm, partialAccess = access == MediaAccess.Partial, onAllowAll = askForAccess)
    }
}

@Composable
private fun PermissionScreen(onGrant: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Photo Swipe", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(16.dp))
        Text(
            "Swipe right to keep a photo, left to trash it.\n" +
                "Nothing is trashed until you confirm, and trashed photos can be restored for 30 days.",
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        Button(onClick = onGrant) { Text("Allow access to photos") }
        TextButton(onClick = {
            // If the user refused twice, Android stops showing the dialog: Settings is the only way.
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                )
            )
        }) { Text("Open app settings") }
    }
}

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
            Toast.makeText(context, "Moved ${pendingTrash.size} photos to trash", Toast.LENGTH_SHORT).show()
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

    if (!vm.hasLoaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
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

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        // Header: progress + undo
        val total = vm.photos.size
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${vm.reviewedCount} / $total",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = vm::undo, enabled = vm.canUndo) { Text("↶ Undo") }
        }
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else vm.reviewedCount / total.toFloat() },
            modifier = Modifier.fillMaxWidth(),
        )

        if (partialAccess) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "You only shared some photos.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onAllowAll) { Text("Change") }
            }
        }

        // The card stack
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (next != null) {
                // The next photo peeks from behind, so the next card appears instantly.
                AsyncImage(
                    model = next.uri,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 0.92f
                            scaleY = 0.92f
                            alpha = 0.5f
                        }
                        .clip(RoundedCornerShape(24.dp)),
                )
            }
            if (current != null) {
                key(current.id) {
                    SwipeCard(
                        photo = current,
                        state = swipeState,
                        onSwiped = { direction -> decide(current, direction) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                Text(
                    if (total == 0) "No photos found." else "All photos reviewed 🎉",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Keep / Trash buttons
        if (current != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                RoundButton("✕", TrashRed, "Trash") { swipeWithButton(SwipeDirection.Left) }
                RoundButton("✓", KeepGreen, "Keep") { swipeWithButton(SwipeDirection.Right) }
            }
            Spacer(Modifier.height(12.dp))
        }

        // Confirm the trash
        val trashCount = vm.toTrash.size
        if (trashCount > 0) {
            Button(
                onClick = ::confirmTrash,
                colors = ButtonDefaults.buttonColors(containerColor = TrashRed, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    "Move $trashCount photo${if (trashCount > 1) "s" else ""} to trash",
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun RoundButton(symbol: String, color: Color, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledIconButton(
            onClick = onClick,
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = color, contentColor = Color.White),
            modifier = Modifier.size(64.dp),
        ) {
            Text(symbol, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun PhotoSwipeTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        androidx.compose.material3.dynamicDarkColorScheme(context)
    } else {
        androidx.compose.material3.darkColorScheme()
    }
    MaterialTheme(colorScheme = colors) {
        Surface(Modifier.fillMaxSize(), color = Color.Black, content = content)
    }
}
