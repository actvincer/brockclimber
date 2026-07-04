package com.vincerlabs.brockclimber.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vincerlabs.brockclimber.ui.theme.ScoreOverlayBg
import com.vincerlabs.brockclimber.ui.theme.ScoreText

@Composable
fun ScoreOverlay(score: Int, highScore: Int, lives: Int, modifier: Modifier = Modifier) {
    Text(
        text = "Score: $score   Best: $highScore   Lives: ${"♥".repeat(lives)}",
        color = ScoreText,
        modifier = modifier
            .background(ScoreOverlayBg, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}
