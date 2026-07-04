package com.vincerlabs.brockclimber.game

import android.content.Context

class HighScoreStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getHighScore(): Int = prefs.getInt(KEY_HIGH_SCORE, 0)

    fun setHighScore(value: Int) {
        prefs.edit().putInt(KEY_HIGH_SCORE, value).apply()
    }

    companion object {
        private const val PREFS_NAME = "brock_climber_prefs"
        private const val KEY_HIGH_SCORE = "high_score"
    }
}
