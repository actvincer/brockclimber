package com.vincerlabs.brockclimber.game

/** All gameplay tuning knobs live here. */
object GameConstants {

    // Board space
    const val BOARD_WIDTH_UNITS = 15f
    const val FLIPPER_INSET_BOARD = 0.75f
    const val RAIL_BAND_FRACTION_OF_HEIGHT = 0.15f
    val FLIPPER_SEPARATION_BOARD = BOARD_WIDTH_UNITS - 2f * FLIPPER_INSET_BOARD

    // Ball physics
    const val BALL_RADIUS_BOARD = 0.5f
    const val GRAVITY_Y = 900f
    const val GRAVITY_Y_MAX = 1100f
    const val ROLLING_FRICTION_COEF = 0.001f
    const val FRICTION_MAX_BOARD = 0.004f
    const val RESTITUTION = 0.5f
    const val BOUNCE_EPSILON = 0.01f

    // Fall-through-hole animation
    const val GRAVITY_Z = 10f
    const val FALL_ANIM_DURATION_MS = 350
    const val FALL_DEPTH_NORMALIZER = 0.6f

    // Vertical gap between consecutive rows is randomized (not a fixed spacing) for an
    // unevenly-distributed climb.
    const val ROW_SPACING_MIN_BOARD = 1.2f
    const val ROW_SPACING_MAX_BOARD = 3f

    // Enough upcoming rows generated ahead to fill the screen all the way to the top (and
    // beyond it), not just a handful near the rail. Sized so that even at the max row spacing,
    // the unresolved buffer's span comfortably exceeds a tall phone screen's board-unit height.
    const val VISIBLE_LOOKAHEAD_ROWS = 20

    // How far before/after a row's worldY the climb height must be for that row to be "live"
    // (continuously checked for a hazard hit each frame), rather than only the single instant
    // the threshold is first crossed.
    const val ROW_ACTIVE_MARGIN_BOARD = 0.6f

    // How far below a hazard row's worldY the rail gets knocked back after a hazard hit — must
    // clear ROW_ACTIVE_MARGIN_BOARD so the row is no longer "live" until re-climbed to.
    const val HAZARD_KNOCKBACK_BOARD = 1.5f

    // Procedural row generation. Hole count ramps up with difficulty (more holes higher up);
    // gaps between holes are randomized across a wide range for irregular spacing rather than
    // an even grid.
    const val MIN_HOLES_PER_ROW_START = 1
    const val MAX_HOLES_PER_ROW_START = 2
    const val MIN_HOLES_PER_ROW_END = 3
    const val MAX_HOLES_PER_ROW_END = 5
    const val HOLE_RADIUS_MAX_BOARD = 0.9f
    const val HOLE_RADIUS_MIN_FLOOR_BOARD = 0.35f
    const val HOLE_RADIUS_RANGE_WIDTH = 0.2f
    const val MIN_HOLE_GAP_BOARD = 0.1f
    const val MAX_HOLE_GAP_BOARD = 1.6f

    // Difficulty ramp
    const val DIFFICULTY_RAMP_ROWS = 40

    // Visual height of the rail band on screen, in board units. Flippers themselves are
    // unbounded (they only ever rise — see GameEngine.onFlipperDrag) since raising them is
    // exactly what climbs the rail; this constant is only used to scale how far a flipper's
    // offset from the current climb height is drawn within the fixed on-screen band.
    const val RAIL_BAND_HEIGHT_BOARD = 4f

    // Flipper paddle visual size, in board units.
    const val FLIPPER_WIDTH_BOARD = 1.1f
    const val FLIPPER_HEIGHT_BOARD = 2.2f

    // Lives: a hazard hit costs one life; the run ends once they're gone.
    const val STARTING_LIVES = 3

    // Haptics: a short tick on every flipper move, amplitude scaled by how far it moved this
    // callback (a proxy for drag speed); a strong distinct buzz when the ball falls in a hole.
    // Amplitude is capped at 255 by the platform, so "double intensity" is approximated by
    // reaching max amplitude at half the speed (reference halved), a higher floor for slow
    // drags, and doubled durations on both ticks.
    const val HAPTIC_FLIPPER_DEADZONE_BOARD = 0.01f
    const val HAPTIC_FLIPPER_SPEED_REFERENCE_BOARD = 0.15f
    const val HAPTIC_FLIPPER_MIN_AMPLITUDE = 40
    const val HAPTIC_FLIPPER_DURATION_MS = 24L
    const val HAPTIC_FALL_DURATION_MS = 300L

    // Buzz when the ball bounces off a flipper, amplitude scaled by its impact speed.
    const val HAPTIC_BALL_HIT_SPEED_REFERENCE_BOARD_PER_SEC = 10f
    const val HAPTIC_BALL_HIT_MIN_AMPLITUDE = 30
    const val HAPTIC_BALL_HIT_DURATION_MS = 20L

    // A one-time title/subtitle drawn into the world at a fixed height (visible near the middle
    // of the screen at the start of a run), so it scrolls with the background and holes rather
    // than being part of the repeating tile pattern.
    const val TITLE_WORLD_Y = 16f

    // A one-time pair of up-arrows above the flippers, fixed at a low world height so they're
    // seen right at the start of a run and scroll away with everything else as you climb.
    const val ARROW_WORLD_Y = 5f
    const val ARROW_WIDTH_BOARD = 0.7f
    const val ARROW_HEIGHT_BOARD = 0.9f

    // Holes are drawn semi-transparent so the scrolling wood background shows through them,
    // rather than being flat solid dots.
    const val HOLE_ALPHA = 0.7f

    fun difficultyT(rowIndex: Int): Float =
        (rowIndex / DIFFICULTY_RAMP_ROWS.toFloat()).coerceIn(0f, 1f)

    /** Max/min hole radius for a given row; range narrows and shifts toward the floor as difficulty ramps. */
    fun holeRadiusRangeAt(rowIndex: Int): ClosedFloatingPointRange<Float> {
        val t = difficultyT(rowIndex)
        val max = lerp(HOLE_RADIUS_MAX_BOARD, HOLE_RADIUS_MIN_FLOOR_BOARD + HOLE_RADIUS_RANGE_WIDTH, t)
        val min = max - HOLE_RADIUS_RANGE_WIDTH
        return min..max
    }

    /** How many holes populate a row; ramps up with difficulty so higher rows are busier. */
    fun holeCountRangeAt(rowIndex: Int): IntRange {
        val t = difficultyT(rowIndex)
        val min = lerp(MIN_HOLES_PER_ROW_START.toFloat(), MIN_HOLES_PER_ROW_END.toFloat(), t).toInt()
        val max = lerp(MAX_HOLES_PER_ROW_START.toFloat(), MAX_HOLES_PER_ROW_END.toFloat(), t).toInt()
        return min..max.coerceAtLeast(min)
    }

    fun gravityAt(rowIndex: Int): Float = lerp(GRAVITY_Y, GRAVITY_Y_MAX, difficultyT(rowIndex))

    fun frictionAt(rowIndex: Int): Float =
        lerp(ROLLING_FRICTION_COEF, FRICTION_MAX_BOARD, difficultyT(rowIndex))

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
