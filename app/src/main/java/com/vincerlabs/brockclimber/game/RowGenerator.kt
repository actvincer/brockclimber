package com.vincerlabs.brockclimber.game

import com.vincerlabs.brockclimber.game.model.Hole
import com.vincerlabs.brockclimber.game.model.HoleRow
import kotlin.random.Random

/**
 * Pure, side-effect-free procedural hole-row generation. Holes are laid out left to right with
 * randomized gaps (rather than an even grid) for an irregular, organic spacing, then the whole
 * row is scaled/centered so it always fits within the board without overlapping.
 */
object RowGenerator {

    fun generateRow(rowIndex: Int, worldY: Float, random: Random = Random.Default): HoleRow {
        val countRange = GameConstants.holeCountRangeAt(rowIndex)
        val holeCount = random.nextInt(countRange.first, countRange.last + 1)
        val radiusRange = GameConstants.holeRadiusRangeAt(rowIndex)

        var radii = (0 until holeCount).map { random.nextFloatIn(radiusRange.start, radiusRange.endInclusive) }
        val totalDiameter = radii.sumOf { (2f * it).toDouble() }.toFloat()
        val maxDiameterBudget = GameConstants.BOARD_WIDTH_UNITS * 0.9f
        if (totalDiameter > maxDiameterBudget) {
            val shrink = maxDiameterBudget / totalDiameter
            radii = radii.map { it * shrink }
        }

        val gaps = if (holeCount > 1) {
            (0 until holeCount - 1).map { random.nextFloatIn(GameConstants.MIN_HOLE_GAP_BOARD, GameConstants.MAX_HOLE_GAP_BOARD) }
        } else {
            emptyList()
        }

        val scaledDiameter = radii.sumOf { (2f * it).toDouble() }.toFloat()
        val remainingWidth = (GameConstants.BOARD_WIDTH_UNITS - scaledDiameter).coerceAtLeast(0f)
        val gapSum = gaps.sum()
        val scaledGaps = if (gapSum > remainingWidth && gapSum > 0f) {
            gaps.map { it * remainingWidth / gapSum }
        } else {
            gaps
        }

        // Randomize the whole cluster's horizontal offset rather than always centering it —
        // centering left both edges permanently empty since holes rarely fill the full width.
        val usedWidth = scaledDiameter + scaledGaps.sum()
        val leftoverSlack = (GameConstants.BOARD_WIDTH_UNITS - usedWidth).coerceAtLeast(0f)
        val startX = random.nextFloatIn(0f, leftoverSlack)

        var cursor = startX
        val holes = radii.mapIndexed { i, radius ->
            val centerX = cursor + radius
            cursor += 2f * radius + scaledGaps.getOrElse(i) { 0f }
            Hole(id = rowIndex * 1000 + i, xBoard = centerX, radiusBoard = radius)
        }

        return HoleRow(rowIndex = rowIndex, worldY = worldY, holes = holes)
    }
}

private fun Random.nextFloatIn(from: Float, to: Float): Float {
    if (to <= from) return from
    return from + this.nextFloat() * (to - from)
}
