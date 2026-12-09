package com.example.solitaire16

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator

data class BestScore(
    val bestMoves: Int? = null,
    val bestTimeSeconds: Int? = null
)

class SolitairePrefs(context: Context) {
    private val prefs = context.getSharedPreferences("solitaire16_stats", Context.MODE_PRIVATE)

    fun getBestScore(drawCount: Int): BestScore {
        val moves = prefs.getInt("best_moves_$drawCount", -1).takeIf { it > 0 }
        val time = prefs.getInt("best_time_$drawCount", -1).takeIf { it >= 0 }
        return BestScore(bestMoves = moves, bestTimeSeconds = time)
    }

    fun recordWin(drawCount: Int, moves: Int, timeSeconds: Int): BestScore {
        val current = getBestScore(drawCount)
        val newBestMoves = if (current.bestMoves == null || moves < current.bestMoves) moves else current.bestMoves
        val newBestTime = if (current.bestTimeSeconds == null || timeSeconds < current.bestTimeSeconds) timeSeconds else current.bestTimeSeconds

        prefs.edit()
            .putInt("best_moves_$drawCount", newBestMoves)
            .putInt("best_time_$drawCount", newBestTime)
            .apply()

        return BestScore(bestMoves = newBestMoves, bestTimeSeconds = newBestTime)
    }

    fun isSoundEnabled(): Boolean = prefs.getBoolean("sound_enabled", true)

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("sound_enabled", enabled).apply()
    }

    fun getDeckTheme(): DeckTheme {
        val savedName = prefs.getString("deck_theme", DeckTheme.CLASSIC_BLUE.name)
        return DeckTheme.entries.firstOrNull { it.name == savedName } ?: DeckTheme.CLASSIC_BLUE
    }

    fun setDeckTheme(theme: DeckTheme) {
        prefs.edit().putString("deck_theme", theme.name).apply()
    }
}

class SoundEffectsPlayer(private val prefs: SolitairePrefs) {
    private val toneGen: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, 65)
    }.getOrNull()

    fun playFlip() {
        if (!prefs.isSoundEnabled()) return
        runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP, 35) }
    }

    fun playDrop() {
        if (!prefs.isSoundEnabled()) return
        runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_ACK, 55) }
    }

    fun playFoundation() {
        if (!prefs.isSoundEnabled()) return
        runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP2, 70) }
    }

    fun playHint() {
        if (!prefs.isSoundEnabled()) return
        runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_NACK, 65) }
    }

    fun playWin() {
        if (!prefs.isSoundEnabled()) return
        runCatching { toneGen?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 350) }
    }

    fun release() {
        runCatching { toneGen?.release() }
    }
}
