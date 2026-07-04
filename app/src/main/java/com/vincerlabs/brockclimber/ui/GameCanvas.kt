package com.vincerlabs.brockclimber.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vincerlabs.brockclimber.game.GameConstants
import com.vincerlabs.brockclimber.game.model.GameSnapshot
import com.vincerlabs.brockclimber.ui.theme.FlipperMetalEdge
import com.vincerlabs.brockclimber.ui.theme.FlipperMetalHighlight
import com.vincerlabs.brockclimber.ui.theme.FlipperMetalMid
import com.vincerlabs.brockclimber.ui.theme.FlipperMetalOutline
import androidx.compose.ui.graphics.Path
import com.vincerlabs.brockclimber.ui.theme.ArrowColor
import com.vincerlabs.brockclimber.ui.theme.HoleBorder
import com.vincerlabs.brockclimber.ui.theme.HoleFill
import com.vincerlabs.brockclimber.ui.theme.HolePassedBorder
import kotlin.math.roundToInt

/**
 * Pure render function of one [GameSnapshot]. Bitmaps are decoded once by the caller and passed
 * in, never decoded inside this composable's draw path.
 */
@Composable
fun GameCanvas(
    snapshot: GameSnapshot,
    backgroundBitmap: ImageBitmap,
    ballBitmap: ImageBitmap,
    modifier: Modifier = Modifier
) {
    val titlePaint = remember {
        Paint().apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val subtitlePaint = remember {
        Paint().apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pxPerBoardUnit = w / GameConstants.BOARD_WIDTH_UNITS

        // Background tiles vertically and scrolls with the same worldScrollBoard as the holes,
        // so the whole scene feels like it's climbing together rather than a static wallpaper.
        // The source texture isn't a seamless tile on its own, so every other copy is mirrored
        // vertically ("ping-pong" tiling): each boundary then joins a texture to its own
        // reflection, which is seamless by construction, and the alternating flip makes the
        // repeat far less noticeable than a plain repeat would be.
        // Each tile is drawn a couple pixels taller than its slot and overlaps into the next
        // one's region; since tiles are drawn top-to-bottom (later draws win on overlap), this
        // guarantees no hairline gap from independent per-tile subpixel rounding as it scrolls.
        val bgSeamGuardPx = 2f
        val bgTileHeightPx = w * (backgroundBitmap.height.toFloat() / backgroundBitmap.width.toFloat())
        val bgScrollPx = snapshot.worldScrollBoard * pxPerBoardUnit
        val bgOffsetPx = bgScrollPx.mod(bgTileHeightPx)
        val bgBaseTileIndex = kotlin.math.floor(bgScrollPx / bgTileHeightPx).toInt() - 1
        var bgTileY = bgOffsetPx - bgTileHeightPx
        var bgTileIndex = bgBaseTileIndex
        while (bgTileY < h) {
            val flipped = (((bgTileIndex % 2) + 2) % 2) == 1
            val bgDstSize = IntSize(w.roundToInt(), (bgTileHeightPx + bgSeamGuardPx).roundToInt())
            if (flipped) {
                scale(scaleX = 1f, scaleY = -1f, pivot = Offset(w / 2f, bgTileY + bgDstSize.height / 2f)) {
                    drawImage(
                        backgroundBitmap,
                        dstOffset = IntOffset(0, bgTileY.roundToInt()),
                        dstSize = bgDstSize
                    )
                }
            } else {
                drawImage(
                    backgroundBitmap,
                    dstOffset = IntOffset(0, bgTileY.roundToInt()),
                    dstSize = bgDstSize
                )
            }
            bgTileY += bgTileHeightPx
            bgTileIndex++
        }

        val railBandHeightPx = h * GameConstants.RAIL_BAND_FRACTION_OF_HEIGHT
        val bandBottomPx = h
        val bandTopPx = h - railBandHeightPx
        val railRestY = (bandTopPx + bandBottomPx) / 2f

        // Flippers are unbounded and only ever rise (they ARE the climb). What's drawn is each
        // flipper's offset from the current climb height (worldScrollBoard), so the rail stays
        // in a fixed on-screen band while the world scrolls past it underneath.
        fun flipperScreenY(yBoard: Float): Float {
            val localOffsetBoard = yBoard - snapshot.worldScrollBoard
            return (railRestY - localOffsetBoard * pxPerBoardUnit).coerceIn(bandTopPx, bandBottomPx)
        }

        val leftX = GameConstants.FLIPPER_INSET_BOARD * pxPerBoardUnit
        val rightX = (GameConstants.BOARD_WIDTH_UNITS - GameConstants.FLIPPER_INSET_BOARD) * pxPerBoardUnit
        val leftY = flipperScreenY(snapshot.leftFlipperY)
        val rightY = flipperScreenY(snapshot.rightFlipperY)

        fun railYAt(xBoard: Float): Float {
            val t = ((xBoard - GameConstants.FLIPPER_INSET_BOARD) / GameConstants.FLIPPER_SEPARATION_BOARD)
                .coerceIn(0f, 1f)
            return leftY + (rightY - leftY) * t
        }

        // Rows are static in X and continuously scroll in Y with worldScrollBoard: the world
        // scrolls down past the rail so the rod always feels like it's steadily climbing,
        // rather than snapping row to row. A row's screenY equals railRestY exactly the instant
        // it's reached (worldY == worldScrollBoard). Rows are never removed once resolved, they
        // just gain a green passed border, so the whole climb stays visible above the rail.
        // Offset up by one ball radius to match the ball's own on-top-of-the-rail offset below —
        // otherwise the ball's drawn center sits a full radius above the hole's drawn center,
        // making it look like only the ball's bottom edge needs to reach the hole.
        val unscaledBallRadiusPx = GameConstants.BALL_RADIUS_BOARD * pxPerBoardUnit
        snapshot.rows.forEach { row ->
            val rowScreenY = railRestY - (row.worldY - snapshot.worldScrollBoard) * pxPerBoardUnit - unscaledBallRadiusPx
            row.holes.forEach { hole ->
                val cx = hole.xBoard * pxPerBoardUnit
                val radiusPx = hole.radiusBoard * pxPerBoardUnit
                drawCircle(
                    color = HoleFill,
                    radius = radiusPx,
                    center = Offset(cx, rowScreenY),
                    alpha = GameConstants.HOLE_ALPHA
                )
                drawCircle(
                    color = HoleBorder,
                    radius = radiusPx,
                    center = Offset(cx, rowScreenY),
                    style = Stroke(width = 4f)
                )
                if (row.resolved) {
                    drawCircle(
                        color = HolePassedBorder,
                        radius = radiusPx,
                        center = Offset(cx, rowScreenY),
                        style = Stroke(width = 6f)
                    )
                }
            }
        }

        // Title: a one-time text element fixed at a single world height (not part of the
        // repeating background tile), so it scrolls with everything else and is only ever seen
        // once as the climb passes it. Drawn after the holes so it's never covered by one.
        val titleScreenY = railRestY - (GameConstants.TITLE_WORLD_Y - snapshot.worldScrollBoard) * pxPerBoardUnit
        titlePaint.textSize = pxPerBoardUnit * 2.2f
        subtitlePaint.textSize = pxPerBoardUnit * 0.9f
        drawContext.canvas.nativeCanvas.apply {
            drawText("Brock Climber", w / 2f, titleScreenY, titlePaint)
            drawText("(c) 2026 Vincer Games", w / 2f, titleScreenY + titlePaint.textSize * 1.3f, subtitlePaint)
        }

        // Up-arrows above the flippers: a one-time world-space hint (fixed worldY, scrolls with
        // everything else) rather than a persistent HUD element glued to the flippers.
        val arrowScreenY = railRestY - (GameConstants.ARROW_WORLD_Y - snapshot.worldScrollBoard) * pxPerBoardUnit
        val arrowWidthPx = GameConstants.ARROW_WIDTH_BOARD * pxPerBoardUnit
        val arrowHeightPx = GameConstants.ARROW_HEIGHT_BOARD * pxPerBoardUnit

        fun drawUpArrow(centerX: Float, centerY: Float) {
            val path = Path().apply {
                moveTo(centerX, centerY - arrowHeightPx / 2f)
                lineTo(centerX - arrowWidthPx / 2f, centerY + arrowHeightPx / 2f)
                lineTo(centerX + arrowWidthPx / 2f, centerY + arrowHeightPx / 2f)
                close()
            }
            drawPath(path, color = ArrowColor)
        }

        drawUpArrow(leftX, arrowScreenY)
        drawUpArrow(rightX, arrowScreenY)

        // Rail: a brushed-metal gradient bar rather than a flat black line, matching the
        // flippers. The gradient axis is perpendicular to the bar's own direction (not a fixed
        // vertical axis), so the highlight rotates together with the tilt instead of looking
        // like a static overlay painted across a rotating bar.
        val railStrokeWidth = 16f
        val railMidX = (leftX + rightX) / 2f
        val railMidY = (leftY + rightY) / 2f
        val railDx = rightX - leftX
        val railDy = rightY - leftY
        val railLen = kotlin.math.sqrt(railDx * railDx + railDy * railDy).let { if (it == 0f) 1f else it }
        val railPerpX = -railDy / railLen
        val railPerpY = railDx / railLen
        val railHalfStroke = railStrokeWidth / 2f
        val railGradient = Brush.linearGradient(
            colors = listOf(FlipperMetalEdge, FlipperMetalHighlight, FlipperMetalMid, FlipperMetalEdge),
            start = Offset(railMidX - railPerpX * railHalfStroke, railMidY - railPerpY * railHalfStroke),
            end = Offset(railMidX + railPerpX * railHalfStroke, railMidY + railPerpY * railHalfStroke)
        )
        drawLine(
            brush = railGradient,
            start = Offset(leftX, leftY),
            end = Offset(rightX, rightY),
            strokeWidth = railStrokeWidth,
            cap = StrokeCap.Round
        )

        // Flippers: a brushed-metal gradient bar (dark -> bright highlight -> dark) rather than
        // an image asset, simulating a lit cylindrical steel rod.
        val flipperWidthPx = GameConstants.FLIPPER_WIDTH_BOARD * pxPerBoardUnit
        val flipperHeightPx = GameConstants.FLIPPER_HEIGHT_BOARD * pxPerBoardUnit
        val flipperCornerRadius = CornerRadius(flipperWidthPx / 2.5f)

        fun drawMetalFlipper(centerX: Float, centerY: Float) {
            val topLeft = Offset(centerX - flipperWidthPx / 2f, centerY - flipperHeightPx / 2f)
            val flipperSize = Size(flipperWidthPx, flipperHeightPx)
            val gradient = Brush.linearGradient(
                colors = listOf(FlipperMetalEdge, FlipperMetalHighlight, FlipperMetalMid, FlipperMetalEdge),
                start = Offset(topLeft.x, centerY),
                end = Offset(topLeft.x + flipperWidthPx, centerY)
            )
            drawRoundRect(brush = gradient, topLeft = topLeft, size = flipperSize, cornerRadius = flipperCornerRadius)
            drawRoundRect(
                color = FlipperMetalOutline,
                topLeft = topLeft,
                size = flipperSize,
                cornerRadius = flipperCornerRadius,
                style = Stroke(width = 3f)
            )
        }

        drawMetalFlipper(leftX, leftY)
        drawMetalFlipper(rightX, rightY)

        // Ball: shrinks/fades as it drops through a hole (zDepth). It rests on top of the rail
        // line between the two flippers (tangent to it), not centered through the middle of it.
        val fallT = (snapshot.ball.zDepth / GameConstants.FALL_DEPTH_NORMALIZER).coerceIn(0f, 1f)
        val ballScale = 1f - fallT
        if (ballScale > 0.01f) {
            val ballRadiusPx = GameConstants.BALL_RADIUS_BOARD * pxPerBoardUnit * ballScale
            val ballCx = snapshot.ball.xBoard * pxPerBoardUnit
            val ballCy = railYAt(snapshot.ball.xBoard) - ballRadiusPx
            drawImage(
                ballBitmap,
                dstOffset = IntOffset(
                    (ballCx - ballRadiusPx).roundToInt(),
                    (ballCy - ballRadiusPx).roundToInt()
                ),
                dstSize = IntSize((2f * ballRadiusPx).roundToInt(), (2f * ballRadiusPx).roundToInt()),
                alpha = ballScale
            )
        }
    }
}
