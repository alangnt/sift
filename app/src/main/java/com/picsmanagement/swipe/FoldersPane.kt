package com.picsmanagement.swipe

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/** FOLDERS tab: every folder with photos. Tapping one opens it for swiping. */
@Composable
fun FoldersPane(folders: List<FolderSummary>, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("02", "Folders", Modifier.weight(1f))
            Text("${folders.size} FOLDERS", style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
        }
        Spacer(Modifier.height(10.dp))
        Hairline()
        LazyColumn(Modifier.weight(1f)) {
            items(folders, key = { it.path }) { folder ->
                FolderBrowseRow(folder, onClick = { onOpen(folder.path) })
                Hairline()
            }
        }
    }
}

@Composable
private fun FolderBrowseRow(folder: FolderSummary, onClick: () -> Unit) {
    val done = folder.remaining == 0
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Cover: the folder's newest photo. Cropped here on purpose, it's only a thumbnail.
        AsyncImage(
            model = folder.cover.uri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(52.dp)
                .background(Palette.Surface)
                .border(1.dp, Palette.Hairline),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                folder.name,
                style = MaterialTheme.typography.bodyMedium,
                color = if (done) Palette.TextMuted else Palette.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                folder.path.trimEnd('/'),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                if (done) "DONE" else "${folder.remaining} LEFT",
                style = MaterialTheme.typography.labelSmall,
                color = if (done) Palette.TextMuted else Palette.Accent,
            )
            Text("${folder.total}", style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
        }
    }
}
