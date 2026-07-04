package com.vincerlabs.brockclimber.game

import com.vincerlabs.brockclimber.game.model.BallState
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sign
import kotlin.math.sin

/**
 * Pure, Android/Compose-free port of the source RailBallSet.UpdateBallLoc physics.
 * The ball moves X-only along a rail whose slope is defined by the two flipper heights;
 * the source's Y/MinY() vertical-freefall branch is intentionally dropped since the ball
 * is now a horizontal-only indicator on a screen-fixed rail band (see plan doc).
 */
/** ball: the stepped state; flipperHitSpeed: non-null impact speed (board units/sec) if it bounced off a flipper this frame. */
data class BallStepResult(val ball: BallState, val flipperHitSpeed: Float? = null)

object PhysicsEngine {

    fun railAngle(leftY: Float, rightY: Float, flipperSeparationBoard: Float): Float =
        atan2((rightY - leftY).toDouble(), flipperSeparationBoard.toDouble()).toFloat()

    /**
     * minXBoard/maxXBoard: the ball's allowed center range, computed by the caller from where
     * the flippers actually sit (not the raw board edges) — otherwise the ball can visually
     * roll past the flipper paddles before bouncing.
     */
    fun stepBall(
        ball: BallState,
        leftY: Float,
        rightY: Float,
        dt: Float,
        gravity: Float,
        friction: Float,
        restitution: Float,
        minXBoard: Float,
        maxXBoard: Float,
        flipperSeparationBoard: Float
    ): BallStepResult {
        val angle = railAngle(leftY, rightY, flipperSeparationBoard)
        // Negative sign: a positive angle means the rail rises toward +X (right side higher),
        // so gravity must pull the ball toward -X (downhill), not along +X.
        val gravityAlongRail = -gravity * sin(angle)
        val speedSign = sign(ball.vxBoard)
        val frictionForce = if (ball.vxBoard == 0f) 0f else -speedSign * friction

        var vx = ball.vxBoard
        if (abs(gravityAlongRail) > abs(frictionForce)) {
            val totalForce = gravityAlongRail + frictionForce
            vx += abs(sin(angle)) * totalForce * dt
        }
        // else: static friction holds the ball in place this frame.

        var x = ball.xBoard + vx * dt

        var hitSpeed: Float? = null
        if (x > maxXBoard) {
            hitSpeed = abs(vx)
            x = maxXBoard - GameConstants.BOUNCE_EPSILON
            vx = -vx * restitution
        }
        if (x < minXBoard) {
            hitSpeed = abs(vx)
            x = minXBoard + GameConstants.BOUNCE_EPSILON
            vx = -vx * restitution
        }

        return BallStepResult(ball.copy(xBoard = x, vxBoard = vx), hitSpeed)
    }

    /** Drives the hole-fall zDepth/vzDepth animation while phase == ROW_FALL_ANIM. */
    fun stepBallFalling(ball: BallState, dt: Float, gravityZ: Float): BallState {
        val vz = ball.vzDepth + gravityZ * dt
        val z = ball.zDepth + vz * dt
        return ball.copy(zDepth = z, vzDepth = vz)
    }
}
