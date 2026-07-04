package com.vincerlabs.brockclimber.game

import com.vincerlabs.brockclimber.game.model.BallState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicsEngineTest {

    private val boardWidth = GameConstants.BOARD_WIDTH_UNITS
    private val ballRadius = GameConstants.BALL_RADIUS_BOARD
    private val separation = GameConstants.FLIPPER_SEPARATION_BOARD
    private val minX = GameConstants.FLIPPER_INSET_BOARD + ballRadius
    private val maxX = boardWidth - GameConstants.FLIPPER_INSET_BOARD - ballRadius

    @Test
    fun `level rail does not accelerate a stationary ball`() {
        val ball = BallState(xBoard = boardWidth / 2f, vxBoard = 0f)
        val result = PhysicsEngine.stepBall(
            ball, leftY = 2f, rightY = 2f, dt = 1f / 60f,
            gravity = GameConstants.GRAVITY_Y, friction = GameConstants.ROLLING_FRICTION_COEF,
            restitution = GameConstants.RESTITUTION, minXBoard = minX,
            maxXBoard = maxX, flipperSeparationBoard = separation
        )
        assertEquals(0f, result.ball.vxBoard, 0.0001f)
    }

    @Test
    fun `tilted rail accelerates ball toward the lower side`() {
        val ball = BallState(xBoard = boardWidth / 2f, vxBoard = 0f)
        // Right flipper higher than left => rail tilts down toward the left => ball should
        // accelerate in the negative X direction.
        val result = PhysicsEngine.stepBall(
            ball, leftY = 0f, rightY = 3f, dt = 1f / 60f,
            gravity = GameConstants.GRAVITY_Y, friction = GameConstants.ROLLING_FRICTION_COEF,
            restitution = GameConstants.RESTITUTION, minXBoard = minX,
            maxXBoard = maxX, flipperSeparationBoard = separation
        )
        assertTrue(result.ball.vxBoard < 0f)
    }

    @Test
    fun `ball bounces off the right wall with restitution applied`() {
        val ball = BallState(xBoard = maxX - 0.001f, vxBoard = 5f)
        val result = PhysicsEngine.stepBall(
            ball, leftY = 2f, rightY = 2f, dt = 1f / 60f,
            gravity = 0f, friction = 0f,
            restitution = GameConstants.RESTITUTION, minXBoard = minX,
            maxXBoard = maxX, flipperSeparationBoard = separation
        )
        assertTrue("ball should bounce back with negative velocity", result.ball.vxBoard < 0f)
        assertTrue("bounced velocity should be scaled by restitution", result.ball.vxBoard > -5f)
        assertEquals("bounce should report a flipper hit speed", 5f, result.flipperHitSpeed ?: 0f, 0.0001f)
    }
}
