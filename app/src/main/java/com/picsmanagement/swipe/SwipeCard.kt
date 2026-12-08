package com.picsmanagement.swipe

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

val CardShape = SquareShape

enum class SwipeDirection(val sign: Float) { Left(-1f), Right(1f) }

/** Where the card is. Lives outside the card so the Keep/Trash buttons can animate it too. */
@Stable
class SwipeState {
    val offsetX = Animatable(0f)

    /** Card width, set on layout. A plain var: nothing needs to redraw when it changes. */
    var widthPx = 1f

    /** How far you must drag before letting go counts as a swipe. */
    val threshold: Float get() = widthPx / 3f
    val isAnimating: Boolean get() = offsetX.isRunning

    suspend fun flyOut(direction: SwipeDirection) {
        offsetX.animateTo(direction.sign * widthPx * 1.5f, tween(durationMillis = 220))
    }

    suspend fun snapBack() {
        offsetX.animateTo(0f, spring())
    }
}

/** A fresh state for every photo, so a new card always starts centered. */
@Composable
fun rememberSwipeState(key: Any): SwipeState = remember(key) { SwipeState() }

/** Photo in a square, hairline-bordered frame. Shared by the swipe card and the card peeking behind it. */
@Composable
fun PhotoFrame(photo: Photo, modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    Box(
        modifier
            .clip(CardShape)
            .background(Palette.Surface)
            .border(1.dp, Palette.Hairline, CardShape)
    ) {
        AsyncImage(
            model = photo.uri,
            contentDescription = null,
            contentScale = ContentScale.Fit, // show the whole photo, you need it to decide
            modifier = Modifier.fillMaxSize(),
        )
        content()
    }
}

@Composable
fun SwipeCard(
    photo: Photo,
    state: SwipeState,
    onSwiped: (SwipeDirection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val currentOnSwiped by rememberUpdatedState(onSwiped)

    BoxWithConstraints(modifier) {
        state.widthPx = constraints.maxWidth.toFloat()
        val offset = state.offsetX.value
        val progress = (offset / state.threshold).coerceIn(-1f, 1f)

        PhotoFrame(
            photo = photo,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = offset
                    rotationZ = offset / state.widthPx * 10f // gentle tilt, up to 10°
                }
                .pointerInput(photo.id) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch { state.offsetX.snapTo(state.offsetX.value + dragAmount) }
                        },
                        onDragEnd = {
                            scope.launch {
                                val x = state.offsetX.value
                                when {
                                    x > state.threshold -> {
                                        state.flyOut(SwipeDirection.Right)
                                        currentOnSwiped(SwipeDirection.Right)
                                    }
                                    x < -state.threshold -> {
                                        state.flyOut(SwipeDirection.Left)
                                        currentOnSwiped(SwipeDirection.Left)
                                    }
                                    else -> state.snapBack()
                                }
                            }
                        },
                        onDragCancel = { scope.launch { state.snapBack() } },
                    )
                },
        ) {
            // Labels fade in as you drag.
            Box(Modifier.fillMaxSize()) {
                SwipeLabel(
                    text = "KEEP",
                    color = Palette.Accent,
                    alpha = progress.coerceAtLeast(0f),
                    modifier = Modifier.align(Alignment.TopStart),
                )
                SwipeLabel(
                    text = "TRASH",
                    color = Palette.Danger,
                    alpha = (-progress).coerceAtLeast(0f),
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }
    }
}

@Composable
private fun SwipeLabel(text: String, color: Color, alpha: Float, modifier: Modifier = Modifier) {
    if (alpha <= 0f) return
    Text(
        text = text,
        color = color,
        fontFamily = PlexMono,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 2.sp,
        modifier = modifier
            .padding(16.dp)
            .graphicsLayer { this.alpha = alpha }
            .background(Palette.Background.copy(alpha = 0.75f), SquareShape)
            .border(1.dp, color.copy(alpha = 0.7f), SquareShape)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    )
}
