package com.vincerlabs.brockclimber.game

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vincerlabs.brockclimber.game.model.BallState
import com.vincerlabs.brockclimber.game.model.FlipperSide
import com.vincerlabs.brockclimber.game.model.GamePhase
import com.vincerlabs.brockclimber.game.model.GameSnapshot
import kotlin.math.abs
import kotlin.random.Random

/**
 * Single mutable state holder for the whole game. Every mutation replaces the entire
 * [snapshot] in one assignment so Compose has exactly one recomposition scope to track,
 * rather than N independent mutableStateOf fields.
 *
 * Modeled on the classic "Ice Cold Beer" cabinet: two flippers each only ever rise (see
 * onFlipperDrag), and the bar's climbed height is simply their average — there is no timer.
 * Raising either flipper both tilts the rail (their difference) and climbs it (their average)
 * at once. Every hole is a hazard: rolling too close to a hole's center when its row reaches
 * the rail ends the run. Score is the number of rows survived without touching one.
 */
class GameEngine(context: Context) {

    private val highScoreStore = HighScoreStore(context)
    private val haptics = Haptics(context)

    var snapshot by mutableStateOf(initialSnapshot())
        private set

    private fun initialSnapshot(): GameSnapshot {
        val startFlipperY = GameConstants.RAIL_BAND_HEIGHT_BOARD / 2f
        var worldY = startFlipperY
        val rows = (0 until GameConstants.VISIBLE_LOOKAHEAD_ROWS).map { i ->
            worldY += randomRowSpacing()
            RowGenerator.generateRow(rowIndex = i, worldY = worldY)
        }
        return GameSnapshot(
            leftFlipperY = startFlipperY,
            rightFlipperY = startFlipperY,
            ball = BallState(xBoard = GameConstants.BOARD_WIDTH_UNITS / 2f),
            rows = rows,
            nextRowIndex = rows.size,
            worldScrollBoard = startFlipperY,
            score = 0,
            highScore = highScoreStore.getHighScore(),
            lives = GameConstants.STARTING_LIVES,
            phase = GamePhase.PLAYING
        )
    }

    /**
     * deltaYPx: cumulative-since-last-frame pixel delta (positive = finger moved down).
     * Lowering a flipper is allowed but floored at the bottom of the currently visible rail
     * band (relative to the current climb height), so it can never drag below the screen.
     * There is no upper bound: raising both flippers is exactly what climbs the rail higher,
     * forever. Each actual move (post-clamp) ticks a haptic proportional to how far it moved.
     */
    fun onFlipperDrag(side: FlipperSide, deltaYPx: Float, pxPerBoardUnit: Float) {
        if (snapshot.phase == GamePhase.GAME_OVER || pxPerBoardUnit <= 0f) return
        val deltaYBoard = deltaYPx / pxPerBoardUnit
        val s = snapshot
        val floor = s.worldScrollBoard - GameConstants.RAIL_BAND_HEIGHT_BOARD / 2f
        snapshot = when (side) {
            FlipperSide.LEFT -> {
                val newY = (s.leftFlipperY - deltaYBoard).coerceAtLeast(floor)
                haptics.flipperMoved(newY - s.leftFlipperY)
                s.copy(leftFlipperY = newY)
            }
            FlipperSide.RIGHT -> {
                val newY = (s.rightFlipperY - deltaYBoard).coerceAtLeast(floor)
                haptics.flipperMoved(newY - s.rightFlipperY)
                s.copy(rightFlipperY = newY)
            }
        }
    }

    /** Per-frame physics/state tick, driven from the withFrameNanos loop in GameScreen. */
    fun onFrame(dtSeconds: Float) {
        val s = snapshot
        when (s.phase) {
            GamePhase.PLAYING -> stepPlaying(s, dtSeconds)
            GamePhase.ROW_FALL_ANIM -> stepFallAnim(s, dtSeconds)
            GamePhase.GAME_OVER -> Unit
        }
    }

    private fun stepPlaying(s: GameSnapshot, dtSeconds: Float) {
        val nextRow = s.rows.filter { !it.resolved }.minByOrNull { it.worldY }
        val difficultyRowIndex = nextRow?.rowIndex ?: s.nextRowIndex

        val ballStep = PhysicsEngine.stepBall(
            ball = s.ball,
            leftY = s.leftFlipperY,
            rightY = s.rightFlipperY,
            dt = dtSeconds,
            gravity = GameConstants.gravityAt(difficultyRowIndex),
            friction = GameConstants.frictionAt(difficultyRowIndex),
            restitution = GameConstants.RESTITUTION,
            minXBoard = GameConstants.FLIPPER_INSET_BOARD + GameConstants.BALL_RADIUS_BOARD,
            maxXBoard = GameConstants.BOARD_WIDTH_UNITS - GameConstants.FLIPPER_INSET_BOARD - GameConstants.BALL_RADIUS_BOARD,
            flipperSeparationBoard = GameConstants.FLIPPER_SEPARATION_BOARD
        )
        val newBall = ballStep.ball
        ballStep.flipperHitSpeed?.let { haptics.ballHitFlipper(it) }

        // Climb height is derived directly from the flippers, not a timer: raising either one
        // both tilts (their difference) and climbs (their average) the rail at once.
        val newScroll = (s.leftFlipperY + s.rightFlipperY) / 2f

        if (nextRow == null) {
            snapshot = topUpRows(s.copy(ball = newBall, worldScrollBoard = newScroll))
            return
        }

        // A row is "live" for a small window around the moment the climb height reaches it —
        // checked every frame the ball is in that window, not just the single instant it's
        // first crossed. Otherwise rolling the ball into a hole slightly before/after that exact
        // frame (or a net-downward flipper move) would never register.
        val distanceFromRow = newScroll - nextRow.worldY
        if (distanceFromRow >= -GameConstants.ROW_ACTIVE_MARGIN_BOARD) {
            val hit = nextRow.holes.firstOrNull { hole -> abs(newBall.xBoard - hole.xBoard) < hole.radiusBoard }
            if (hit != null) {
                haptics.ballFellIn()
                // Leave the row unresolved (not marked passed) — after the fall, the rail is
                // knocked back down below it, so it stays a live obstacle to retry.
                snapshot = s.copy(
                    ball = newBall,
                    worldScrollBoard = nextRow.worldY,
                    phase = GamePhase.ROW_FALL_ANIM,
                    fallAnimElapsedMs = 0f
                )
                return
            }
        }

        snapshot = if (distanceFromRow > GameConstants.ROW_ACTIVE_MARGIN_BOARD) {
            // Fully exited the row's live window without ever being caught: score it. Rows are
            // never removed, just marked resolved, so they keep rendering (with a passed border).
            val markedRows = s.rows.map { if (it.rowIndex == nextRow.rowIndex) it.copy(resolved = true) else it }
            val newScore = s.score + 1
            persistHighScoreIfNeeded(newScore)
            topUpRows(
                s.copy(
                    ball = newBall,
                    worldScrollBoard = newScroll,
                    rows = markedRows,
                    score = newScore,
                    highScore = maxOf(s.highScore, newScore)
                )
            )
        } else {
            s.copy(ball = newBall, worldScrollBoard = newScroll)
        }
    }

    private fun stepFallAnim(s: GameSnapshot, dtSeconds: Float) {
        val elapsedMs = s.fallAnimElapsedMs + dtSeconds * 1000f
        val newBall = PhysicsEngine.stepBallFalling(s.ball, dtSeconds, GameConstants.GRAVITY_Z)

        snapshot = if (elapsedMs < GameConstants.FALL_ANIM_DURATION_MS) {
            s.copy(ball = newBall, fallAnimElapsedMs = elapsedMs)
        } else {
            val remainingLives = s.lives - 1
            if (remainingLives <= 0) {
                persistHighScoreIfNeeded(s.score)
                s.copy(
                    ball = newBall,
                    lives = remainingLives,
                    phase = GamePhase.GAME_OVER,
                    fallAnimElapsedMs = elapsedMs,
                    highScore = highScoreStore.getHighScore()
                )
            } else {
                // Lose a life and knock the rail back down below the row that got us (shifting
                // both flippers by the same amount preserves their current tilt), so that row
                // has to be climbed through — and dodged — again.
                val knockedScroll = (s.worldScrollBoard - GameConstants.HAZARD_KNOCKBACK_BOARD).coerceAtLeast(0f)
                val shift = knockedScroll - (s.leftFlipperY + s.rightFlipperY) / 2f
                s.copy(
                    ball = BallState(xBoard = GameConstants.BOARD_WIDTH_UNITS / 2f),
                    leftFlipperY = (s.leftFlipperY + shift).coerceAtLeast(0f),
                    rightFlipperY = (s.rightFlipperY + shift).coerceAtLeast(0f),
                    worldScrollBoard = knockedScroll,
                    lives = remainingLives,
                    phase = GamePhase.PLAYING,
                    fallAnimElapsedMs = elapsedMs
                )
            }
        }
    }

    /**
     * Keeps VISIBLE_LOOKAHEAD_ROWS unresolved rows generated ahead of the current scroll
     * position, with irregular vertical gaps. Resolved rows are never removed (they stay
     * rendered as passed), so only unresolved ones count toward the lookahead target.
     */
    private fun topUpRows(s: GameSnapshot): GameSnapshot {
        var rows = s.rows
        var nextRowIndex = s.nextRowIndex
        while (rows.count { !it.resolved } < GameConstants.VISIBLE_LOOKAHEAD_ROWS) {
            val lastWorldY = rows.maxOfOrNull { it.worldY } ?: s.worldScrollBoard
            val newWorldY = lastWorldY + randomRowSpacing()
            rows = rows + RowGenerator.generateRow(rowIndex = nextRowIndex, worldY = newWorldY)
            nextRowIndex++
        }
        return s.copy(rows = rows, nextRowIndex = nextRowIndex)
    }

    private fun randomRowSpacing(): Float =
        Random.nextFloat() * (GameConstants.ROW_SPACING_MAX_BOARD - GameConstants.ROW_SPACING_MIN_BOARD) +
            GameConstants.ROW_SPACING_MIN_BOARD

    fun restart() {
        snapshot = initialSnapshot()
    }

    private fun persistHighScoreIfNeeded(score: Int) {
        if (score > highScoreStore.getHighScore()) {
            highScoreStore.setHighScore(score)
        }
    }
}
