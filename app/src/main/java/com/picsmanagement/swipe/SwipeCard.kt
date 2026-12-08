package com.picsmanagement.swipe

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import kotlinx.coroutines.launch

val CardShape = SquareShape

enum class SwipeDirection(val sign: Float) { Left(-1f), Right(1f) }

/** Where the card is. Lives outside the card so the Keep/Trash buttons can animate it too. */
@Stable
class SwipeState {
    val offsetX = Animatable(0f)
    val offsetY = Animatable(0f)

    /** Card size, set on layout. Plain vars: nothing needs to redraw when they change. */
    var widthPx = 1f
    var heightPx = 1f

    /** How far you must drag before letting go counts as a swipe. */
    val threshold: Float get() = widthPx / 3f
    val isAnimating: Boolean get() = offsetX.isRunning || offsetY.isRunning

    suspend fun flyOut(direction: SwipeDirection) {
        offsetX.animateTo(direction.sign * widthPx * 1.5f, tween(durationMillis = 220))
    }

    /** "Filed into a folder": the card leaves through the top. */
    suspend fun flyUp() {
        offsetY.animateTo(-heightPx * 1.2f, tween(durationMillis = 220))
    }

    suspend fun snapBack() {
        offsetX.animateTo(0f, spring())
    }
}

/** A fresh state for every photo, so a new card always starts centered. */
@Composable
fun rememberSwipeState(key: Any): SwipeState = remember(key) { SwipeState() }

/**
 * Photo in a square, hairline-bordered frame. Shared by the swipe card and the card peeking behind it.
 *
 * The frame takes the photo's own shape (portrait, landscape, panorama...), as big as fits in the
 * available space. The whole picture is always visible: it is scaled down, never cropped.
 */
@Composable
fun PhotoFrame(photo: Photo, modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val painter = rememberAsyncImagePainter(photo.uri)
        val painterState by painter.state.collectAsState()

        // Width / height of the decoded photo (EXIF rotation already applied). Unknown while loading.
        val photoRatio = (painterState as? AsyncImagePainter.State.Success)
            ?.painter?.intrinsicSize
            ?.takeIf { it.isSpecified && it.width > 0f && it.height > 0f }
            ?.let { it.width / it.height }

        val frame = if (photoRatio == null) {
            Modifier.fillMaxSize() // loading: no border yet, so nothing jumps
        } else {
            val spaceRatio = maxWidth / maxHeight
            Modifier
                // A photo "taller" than the space is limited by height, a "wider" one by width.
                .aspectRatio(photoRatio, matchHeightConstraintsFirst = photoRatio < spaceRatio)
                .clip(CardShape)
                .background(Palette.Surface)
                .border(1.dp, Palette.Hairline, CardShape)
        }

        Box(frame) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Fit, // safety net: never crop, even if sizes disagree
                modifier = Modifier.fillMaxSize(),
            )
            if (photoRatio != null) content()
        }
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
        state.heightPx = constraints.maxHeight.toFloat()
        val offset = state.offsetX.value
        val progress = (offset / state.threshold).coerceIn(-1f, 1f)

        PhotoFrame(
            photo = photo,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = offset
                    translationY = state.offsetY.value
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
