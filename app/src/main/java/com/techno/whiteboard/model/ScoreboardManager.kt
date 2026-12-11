package com.techno.whiteboard.model

import android.graphics.Color

enum class ScoreboardMode {
    OFF,
    UNIFIED,   // Mode 1: Single unified score board for all split screens
    SEPARATE   // Mode 2: Each split screen zone has its own score board with +/-
}

object ScoreboardManager {
    var mode: ScoreboardMode = ScoreboardMode.OFF
        private set

    // Scores for Zone 1..4 (indices 0..3)
    private val scores = IntArray(4) { 0 }

    // Zone accents
    val zoneColors = intArrayOf(
        Color.parseColor("#38BDF8"), // Zone 1: Cyan
        Color.parseColor("#F59E0B"), // Zone 2: Amber
        Color.parseColor("#10B981"), // Zone 3: Emerald
        Color.parseColor("#A855F7")  // Zone 4: Purple
    )

    val zoneNames = arrayOf(
        "Zone 1",
        "Zone 2",
        "Zone 3",
        "Zone 4"
    )

    private val scoreListeners = mutableListOf<() -> Unit>()
    private val modeListeners = mutableListOf<(ScoreboardMode) -> Unit>()

    fun addScoreListener(listener: () -> Unit) {
        if (!scoreListeners.contains(listener)) {
            scoreListeners.add(listener)
        }
    }

    fun removeScoreListener(listener: () -> Unit) {
        scoreListeners.remove(listener)
    }

    fun addModeListener(listener: (ScoreboardMode) -> Unit) {
        if (!modeListeners.contains(listener)) {
            modeListeners.add(listener)
        }
    }

    fun removeModeListener(listener: (ScoreboardMode) -> Unit) {
        modeListeners.remove(listener)
    }

    private fun notifyScoresUpdated() {
        scoreListeners.toList().forEach { it.invoke() }
    }

    private fun notifyModeChanged(newMode: ScoreboardMode) {
        modeListeners.toList().forEach { it.invoke(newMode) }
    }

    fun getScore(zoneIndex: Int): Int {
        if (zoneIndex in 0..3) {
            return scores[zoneIndex]
        }
        return 0
    }

    fun setScore(zoneIndex: Int, value: Int) {
        if (zoneIndex in 0..3) {
            scores[zoneIndex] = value.coerceAtLeast(0)
            notifyScoresUpdated()
        }
    }

    fun incrementScore(zoneIndex: Int, amount: Int = 1) {
        if (zoneIndex in 0..3) {
            scores[zoneIndex] = (scores[zoneIndex] + amount).coerceAtLeast(0)
            notifyScoresUpdated()
        }
    }

    fun decrementScore(zoneIndex: Int, amount: Int = 1) {
        if (zoneIndex in 0..3) {
            scores[zoneIndex] = (scores[zoneIndex] - amount).coerceAtLeast(0)
            notifyScoresUpdated()
        }
    }

    fun resetScore(zoneIndex: Int) {
        if (zoneIndex in 0..3) {
            scores[zoneIndex] = 0
            notifyScoresUpdated()
        }
    }

    fun resetAllScores() {
        for (i in 0..3) {
            scores[i] = 0
        }
        notifyScoresUpdated()
    }

    fun setScoreboardMode(newMode: ScoreboardMode) {
        mode = newMode
        notifyModeChanged(mode)
    }
}
