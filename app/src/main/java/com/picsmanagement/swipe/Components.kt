package com.picsmanagement.swipe

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Everything is square. */
val SquareShape = RectangleShape

/** "PHOTO SWIPE", two-tone. */
@Composable
fun Wordmark(modifier: Modifier = Modifier) {
    Row(modifier) {
        Text("PHOTO", color = Palette.Accent, fontFamily = PlexMono, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text(" SWIPE", color = Palette.Text, fontFamily = PlexMono, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
    }
}

/** Small uppercase label, e.g. "01 / REVIEW". */
@Composable
fun SectionLabel(index: String, title: String, modifier: Modifier = Modifier) {
    Text(
        "$index / ${title.uppercase()}",
        style = MaterialTheme.typography.labelSmall,
        color = Palette.TextMuted,
        modifier = modifier,
    )
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier, thickness = 1.dp, color = Palette.Hairline)
}

/** Square outlined button, uppercase label. [emphasized] tints the border and background with [color]. */
@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Palette.Text,
    emphasized: Boolean = false,
    enabled: Boolean = true,
) {
    val contentColor = if (enabled) color else Palette.TextMuted.copy(alpha = 0.4f)
    val borderColor = if (enabled && emphasized) color.copy(alpha = 0.6f) else Palette.Hairline
    val background = if (enabled && emphasized) color.copy(alpha = 0.08f) else Color.Transparent

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = SquareShape,
        color = background,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier,
    ) {
        Box(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }
}

/** 2dp progress line: hairline track, accent fill. */
@Composable
fun ProgressLine(progress: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(Palette.Hairline)
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(2.dp)
                .background(Palette.Accent)
        )
    }
}

/** Text tabs: selected one in full color with a 2dp accent underline. */
@Composable
fun Tabs(titles: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row {
            titles.forEachIndexed { index, title ->
                val isSelected = index == selected
                Column(
                    Modifier
                        .weight(1f)
                        .clickable { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        title.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) Palette.Text else Palette.TextMuted,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (isSelected) Palette.Accent else Color.Transparent)
                    )
                }
            }
        }
        Hairline()
    }
}
