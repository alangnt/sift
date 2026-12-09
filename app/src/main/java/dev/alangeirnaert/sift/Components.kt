package dev.alangeirnaert.sift

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Everything is square. */
val SquareShape = RectangleShape

/** "Sift.", set like a poster headline. */
@Composable
fun Wordmark(modifier: Modifier = Modifier) {
    Text("Sift.", modifier, style = MaterialTheme.typography.headlineMedium)
}

/** Numbered section label, e.g. "01  All photos": grey index, ink title. */
@Composable
fun SectionLabel(index: String, title: String, modifier: Modifier = Modifier) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = Palette.TextMuted)) { append(index) }
            append("   ")
            append(title)
        },
        style = MaterialTheme.typography.titleSmall,
        modifier = modifier,
    )
}

/** Light rule between rows. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier, thickness = 1.dp, color = Palette.Hairline)
}

/** Ink rule: closes a block (tabs, footer, legend). */
@Composable
fun Rule(modifier: Modifier = Modifier, thickness: Dp = 1.dp) {
    HorizontalDivider(modifier, thickness = thickness, color = Palette.Text)
}

/**
 * Square button. [filled] = the main action: solid ink, paper text.
 * Otherwise a 1dp outline in [color].
 */
@Composable
fun FlatButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Palette.Text,
    filled: Boolean = false,
    enabled: Boolean = true,
) {
    val ink = if (enabled) color else Palette.TextMuted
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = SquareShape,
        color = if (filled) ink else Color.Transparent,
        contentColor = if (filled) Palette.Background else ink,
        border = if (filled) null else BorderStroke(1.dp, if (enabled) color else Palette.Hairline),
        modifier = modifier,
    ) {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }
}

/** Borderless text action, e.g. "Undo". */
@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = if (enabled) Palette.Text else Palette.Hairline,
        modifier = modifier
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
    )
}

/** 2dp progress line: light track, ink fill. */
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
                .background(Palette.Text)
        )
    }
}

/** A tab: its title and a count shown small beside it. */
data class TabItem(val title: String, val count: Int)

/** Flush-left text tabs. The selected one is ink with a 2dp underline; an ink rule closes the row. */
@Composable
fun Tabs(items: List<TabItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            items.forEachIndexed { index, item ->
                val isSelected = index == selected
                Column(
                    Modifier
                        .width(IntrinsicSize.Max)
                        .clickable { onSelect(index) },
                ) {
                    Text(
                        buildAnnotatedString {
                            append(item.title)
                            withStyle(
                                MaterialTheme.typography.labelSmall.toSpanStyle()
                                    .copy(color = Palette.TextMuted)
                            ) { append("  ${item.count}") }
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isSelected) Palette.Text else Palette.TextMuted,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (isSelected) Palette.Text else Color.Transparent)
                    )
                }
            }
        }
        Rule()
    }
}
