package com.picsmanagement.swipe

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * The swipe UI: progress, card stack, Trash / Folder / Keep buttons.
 * [folder] = null reviews every photo; a folder path reviews only that folder.
 * [onBack] shows a "← FOLDERS" link above the title (used when a folder is open).
 */
@Composable
fun ReviewPane(vm: PhotoViewModel, folder: String?, onBack: (() -> Unit)? = null) {
    val scope = rememberCoroutineScope()

    // Photos in scope, and the ones still to review. Recomputed only when the lists change.
    val allPhotos = vm.photos
    val allRemaining = vm.remaining
    val total = remember(allPhotos, folder) { if (folder == null) allPhotos.size else allPhotos.count { it.folder == folder } }
    val remaining = remember(allRemaining, folder) {
        if (folder == null) allRemaining else allRemaining.filter { it.folder == folder }
    }
    val reviewed = total - remaining.size

    val current = remaining.firstOrNull()
    val next = remaining.getOrNull(1)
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

    var showFolders by remember { mutableStateOf(false) }

    /** Picked a folder: the card leaves through the top. */
    fun fileInto(folderPath: String) {
        val photo = current ?: return
        showFolders = false
        if (swipeState.isAnimating) return
        scope.launch {
            swipeState.flyUp()
            vm.markForMove(photo, folderPath)
        }
    }

    if (showFolders && current != null) {
        FolderSheet(
            folders = vm.folders,
            currentFolder = current.folder,
            onCreate = vm::createFolder,
            onPick = ::fileInto,
            onDismiss = { showFolders = false },
        )
    }

    Column(Modifier.fillMaxSize()) {
        // Title + counter
        Spacer(Modifier.height(16.dp))
        if (folder != null && onBack != null) {
            Text(
                "← FOLDERS",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.Accent,
                modifier = Modifier
                    .clickable(onClick = onBack)
                    .padding(vertical = 6.dp),
            )
            Spacer(Modifier.height(6.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (folder == null) {
                SectionLabel("01", "All photos", Modifier.weight(1f))
            } else {
                Text(
                    folderName(folder),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                "${reviewed.toString().padStart(total.toString().length, '0')} / $total  ·  " +
                    "${if (total == 0) 0 else reviewed * 100 / total}% COMPLETE",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.TextMuted,
            )
        }
        Spacer(Modifier.height(10.dp))
        ProgressLine(if (total == 0) 0f else reviewed / total.toFloat())

        // Card stack
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (current == null) {
                DoneMessage(reviewed = reviewed, total = total, inFolder = folder != null)
            } else {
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

        // Trash / Folder / Keep
        if (current != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlineButton(
                    "← Trash",
                    onClick = { swipeWithButton(SwipeDirection.Left) },
                    color = Palette.Danger,
                    emphasized = true,
                    modifier = Modifier.weight(1f),
                )
                OutlineButton(
                    "Folder",
                    onClick = { if (!swipeState.isAnimating) showFolders = true },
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
    }
}

@Composable
private fun DoneMessage(reviewed: Int, total: Int, inFolder: Boolean) {
    Column(Modifier.fillMaxWidth()) {
        SectionLabel("--", "Done")
        Spacer(Modifier.height(12.dp))
        if (total == 0) {
            Text(
                if (inFolder) "This folder is empty." else "No photos found.",
                style = MaterialTheme.typography.displaySmall,
            )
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
                "$reviewed of $total photos reviewed${if (inFolder) " in this folder" else ""}.",
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextMuted,
            )
        }
    }
}
