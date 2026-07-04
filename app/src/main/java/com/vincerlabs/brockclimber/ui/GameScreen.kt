package com.vincerlabs.brockclimber.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import com.vincerlabs.brockclimber.R
import com.vincerlabs.brockclimber.game.GameConstants
import com.vincerlabs.brockclimber.game.GameEngine
import com.vincerlabs.brockclimber.game.model.FlipperSide
import com.vincerlabs.brockclimber.game.model.GamePhase

@Composable
fun GameScreen() {
    val context = LocalContext.current
    val engine = remember { GameEngine(context) }
    val snapshot = engine.snapshot

    // Per-frame physics loop, cancelled automatically when this composable leaves composition.
    LaunchedEffect(engine) {
        var lastFrameTimeNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameTimeNanos ->
                val dt = ((frameTimeNanos - lastFrameTimeNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                lastFrameTimeNanos = frameTimeNanos
                engine.onFrame(dt)
            }
        }
    }

    val backgroundBitmap = ImageBitmap.imageResource(id = R.drawable.backing_panel)
    val ballBitmap = ImageBitmap.imageResource(id = R.drawable.ball)

    if (snapshot.phase == GamePhase.GAME_OVER) {
        GameOverScreen(
            finalScore = snapshot.score,
            highScore = snapshot.highScore,
            onRestart = { engine.restart() }
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val pxPerBoardUnit = constraints.maxWidth.toFloat() / GameConstants.BOARD_WIDTH_UNITS

            GameCanvas(
                snapshot = snapshot,
                backgroundBitmap = backgroundBitmap,
                ballBitmap = ballBitmap,
                modifier = Modifier.fillMaxSize()
            )

            ScoreOverlay(
                score = snapshot.score,
                highScore = snapshot.highScore,
                lives = snapshot.lives,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
            )

            Row(modifier = Modifier.fillMaxSize()) {
                FlipperTouchZone(
                    side = FlipperSide.LEFT,
                    onDrag = { side, delta -> engine.onFlipperDrag(side, delta, pxPerBoardUnit) },
                    modifier = Modifier.weight(1f).fillMaxSize()
                )
                FlipperTouchZone(
                    side = FlipperSide.RIGHT,
                    onDrag = { side, delta -> engine.onFlipperDrag(side, delta, pxPerBoardUnit) },
                    modifier = Modifier.weight(1f).fillMaxSize()
                )
            }
        }
    }
}
