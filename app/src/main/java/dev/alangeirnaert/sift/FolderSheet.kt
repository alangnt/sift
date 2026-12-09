package dev.alangeirnaert.sift

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

/**
 * Bottom sheet listing folders. Tapping one (or creating a new one) calls [onPick] with its path.
 * [currentFolder] is where the photo already is: shown, but not selectable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderSheet(
    folders: List<Folder>,
    currentFolder: String,
    onCreate: (String) -> String?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded), // open fully, no half state
        ),
        shape = SquareShape,
        containerColor = Palette.Background,
        contentColor = Palette.Text,
        scrimColor = Palette.Text.copy(alpha = 0.45f),
        dragHandle = { Box(Modifier.padding(vertical = 14.dp).width(32.dp).height(2.dp).background(Palette.Text)) },
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("Move to folder", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(20.dp))

            NewFolderField(onCreate = { name ->
                val path = onCreate(name)
                if (path != null) onPick(path)
                path != null
            })

            Spacer(Modifier.height(20.dp))
            Rule()
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(folders, key = { it.path }) { folder ->
                    FolderRow(folder, isCurrent = folder.path == currentFolder, onClick = { onPick(folder.path) })
                    Hairline()
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** "New folder" text field + CREATE button. [onCreate] returns false if the name was refused. */
@Composable
private fun NewFolderField(onCreate: (String) -> Boolean) {
    val name = rememberTextFieldState()
    // The refused name: the error shows until the user edits it.
    var refused by remember { mutableStateOf<String?>(null) }
    val error = refused != null && refused == name.text.toString()
    val submit = { if (!onCreate(name.text.toString())) refused = name.text.toString() }

    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            state = name,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Palette.Text),
            cursorBrush = SolidColor(Palette.Text),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            onKeyboardAction = { submit() },
            modifier = Modifier.weight(1f),
            decorator = { field ->
                Box(
                    Modifier
                        .border(1.dp, if (error) Palette.Danger else Palette.Text, SquareShape)
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    if (name.text.isEmpty()) {
                        Text("New folder name", style = MaterialTheme.typography.bodyMedium, color = Palette.TextMuted)
                    }
                    field()
                }
            },
        )
        Spacer(Modifier.width(8.dp))
        FlatButton("Create", onClick = submit, filled = true, enabled = name.text.isNotBlank())
    }
    Text(
        if (error) "That name can't be used." else "Created in Pictures/",
        style = MaterialTheme.typography.bodySmall,
        color = if (error) Palette.Danger else Palette.TextMuted,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun FolderRow(folder: Folder, isCurrent: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = !isCurrent, onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                folder.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) Palette.TextMuted else Palette.Text,
            )
            Text(folder.path.trimEnd('/'), style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        }
        Text(
            if (isCurrent) "Current" else if (folder.count == 0) "New" else folder.count.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = if (folder.count == 0 && !isCurrent) Palette.Text else Palette.TextMuted,
        )
    }
}
