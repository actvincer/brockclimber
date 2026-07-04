package com.vincerlabs.brockclimber.game

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.abs

/** Small wrapper around the platform Vibrator so GameEngine doesn't touch Android APIs directly. */
class Haptics(context: Context) {

    private val vibrator: Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

    /** Short tick whose amplitude scales with how far a flipper moved this drag callback. */
    fun flipperMoved(deltaBoard: Float) {
        val magnitude = abs(deltaBoard)
        if (magnitude < GameConstants.HAPTIC_FLIPPER_DEADZONE_BOARD) return
        val amplitude = (magnitude / GameConstants.HAPTIC_FLIPPER_SPEED_REFERENCE_BOARD * 255f)
            .toInt()
            .coerceIn(GameConstants.HAPTIC_FLIPPER_MIN_AMPLITUDE, 255)
        vibrator.vibrate(VibrationEffect.createOneShot(GameConstants.HAPTIC_FLIPPER_DURATION_MS, amplitude))
    }

    /** Distinct, stronger buzz for the moment the ball falls into a hazard hole. */
    fun ballFellIn() {
        vibrator.vibrate(VibrationEffect.createOneShot(GameConstants.HAPTIC_FALL_DURATION_MS, 255))
    }

    /** Short tick whose amplitude scales with the ball's speed when it bounces off a flipper. */
    fun ballHitFlipper(speedBoardPerSec: Float) {
        val amplitude = (abs(speedBoardPerSec) / GameConstants.HAPTIC_BALL_HIT_SPEED_REFERENCE_BOARD_PER_SEC * 255f)
            .toInt()
            .coerceIn(GameConstants.HAPTIC_BALL_HIT_MIN_AMPLITUDE, 255)
        vibrator.vibrate(VibrationEffect.createOneShot(GameConstants.HAPTIC_BALL_HIT_DURATION_MS, amplitude))
    }
}
