package com.tapblaster

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * SoundManager — handles all game sounds and haptic feedback.
 *
 * HOW TO ADD SOUND FILES:
 * 1. Create folder: app/src/main/res/raw/
 * 2. Add these mp3/ogg files to that folder:
 *    - pop.ogg        (short pop sound for tapping a circle)
 *    - combo.ogg      (ascending chime for combo hits)
 *    - miss.ogg       (short error buzz for missing)
 *    - gameover.ogg   (end game jingle)
 *    - tick.ogg       (ticking sound when time is low)
 *
 * FREE SOUND SOURCES:
 * - freesound.org
 * - mixkit.co/free-sound-effects
 * - zapsplat.com
 *
 * QUICK START (no sound files needed):
 * If you don't have sound files yet, the manager will just skip
 * sound playback silently — no crashes.
 */
object SoundManager {

    private var soundPool: SoundPool? = null
    private var popId = 0
    private var comboId = 0
    private var missId = 0
    private var gameoverId = 0
    private var tickId = 0
    private var loaded = false

    private var vibrator: Vibrator? = null

    fun init(context: Context) {
        // Setup SoundPool
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(attrs)
            .build()

        soundPool?.setOnLoadCompleteListener { _, _, _ -> loaded = true }

        // Load sounds — wrap each in try/catch so missing files don't crash
        try { popId = soundPool?.load(context, R.raw.pop, 1) ?: 0 } catch (_: Exception) {}
        try { comboId = soundPool?.load(context, R.raw.combo, 1) ?: 0 } catch (_: Exception) {}
        try { missId = soundPool?.load(context, R.raw.miss, 1) ?: 0 } catch (_: Exception) {}
        try { gameoverId = soundPool?.load(context, R.raw.gameover, 1) ?: 0 } catch (_: Exception) {}
        try { tickId = soundPool?.load(context, R.raw.tick, 1) ?: 0 } catch (_: Exception) {}

        // Setup vibrator
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    // ── Sound playback ────────────────────────────────────────────────────

    /** Play pop when a circle is tapped successfully */
    fun playPop(comboCount: Int = 1) {
        // Pitch increases slightly with combo — satisfying escalation
        val pitch = 1f + (comboCount * 0.05f).coerceAtMost(0.5f)
        play(popId, pitch)
    }

    /** Play combo chime when combo milestone reached */
    fun playCombo() = play(comboId, 1f)

    /** Play miss sound when combo resets */
    fun playMiss() = play(missId, 1f)

    /** Play game over jingle */
    fun playGameOver() = play(gameoverId, 1f)

    /** Play tick sound when time is below 5 seconds */
    fun playTick() = play(tickId, 1f)

    private fun play(soundId: Int, pitch: Float) {
        if (!loaded || soundId == 0) return
        soundPool?.play(soundId, 1f, 1f, 1, 0, pitch)
    }

    // ── Haptics ───────────────────────────────────────────────────────────

    /** Short tap vibration when circle is hit */
    fun vibrateHit() = vibrate(30L)

    /** Double pulse when combo milestone */
    fun vibrateCombo() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(
                VibrationEffect.createWaveform(
                    longArrayOf(0, 40, 60, 40), -1
                )
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(longArrayOf(0, 40, 60, 40), -1)
        }
    }

    /** Long buzz when time runs out */
    fun vibrateGameOver() = vibrate(200L)

    private fun vibrate(ms: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(ms)
        }
    }

    // ── Cleanup ───────────────────────────────────────────────────────────

    fun release() {
        soundPool?.release()
        soundPool = null
        loaded = false
    }
}
