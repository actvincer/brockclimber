package com.vincerlabs.brockclimber.ui

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import com.vincerlabs.brockclimber.game.model.FlipperSide

/**
 * A transparent full-height touch region for one side of the screen. Two of these placed as
 * non-overlapping siblings (left half / right half) give true independent two-finger drag:
 * Compose routes each pointer to whichever composable subtree is under it, so a finger in the
 * left zone and a finger in the right zone are tracked by two concurrent, independent
 * detectVerticalDragGestures coroutines with no manual pointer-id bookkeeping.
 *
 * Keep the screen root free of any gesture modifier of its own (no verticalScroll/draggable
 * wrapping the whole screen) so a parent never intercepts a child's pointer stream.
 */
@Composable
fun FlipperTouchZone(
    side: FlipperSide,
    onDrag: (FlipperSide, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.pointerInput(side) {
            detectVerticalDragGestures { change, dragAmount ->
                change.consume()
                onDrag(side, dragAmount)
            }
        }
    )
}
