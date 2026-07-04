package com.vincerlabs.brockclimber.game.model

data class Hole(
    val id: Int,
    val xBoard: Float,
    val radiusBoard: Float
)

/**
 * worldY is fixed at creation; rows approach the rail as GameSnapshot.worldScrollBoard rises.
 * Rows are never removed once resolved (safely passed or hit) — resolved just marks them so
 * they render with a passed indicator instead of disappearing.
 */
data class HoleRow(
    val rowIndex: Int,
    val worldY: Float,
    val holes: List<Hole>,
    val resolved: Boolean = false
)

enum class FlipperSide { LEFT, RIGHT }

enum class GamePhase { PLAYING, ROW_FALL_ANIM, GAME_OVER }

data class BallState(
    val xBoard: Float,
    val vxBoard: Float = 0f,
    val zDepth: Float = 0f,
    val vzDepth: Float = 0f
)

/**
 * Single immutable snapshot of all game state. GameEngine replaces this whole object on every
 * mutation (rather than exposing many independent mutableStateOf fields) so Compose only has one
 * recomposition scope to track for the entire play screen.
 */
data class GameSnapshot(
    val leftFlipperY: Float,
    val rightFlipperY: Float,
    val ball: BallState,
    val rows: List<HoleRow>,
    val nextRowIndex: Int,
    val worldScrollBoard: Float,
    val score: Int,
    val highScore: Int,
    val lives: Int,
    val phase: GamePhase,
    val fallAnimElapsedMs: Float = 0f
)
