package com.tapblaster

import android.graphics.*
import androidx.core.graphics.toColorInt
import kotlin.math.*
import kotlin.random.Random

// ── Power-up types ────────────────────────────────────────────────────────────

enum class PowerUpType {
    FREEZE,   // ⚡ Freezes timer for 3 seconds
    BOMB,     // 💣 Clears all circles for big points
    FEVER,    // 🔥 Double points for 5 seconds
    EXTRA_TIME // ⏱ Adds 5 seconds to timer
}

// ── Power-up data class ───────────────────────────────────────────────────────

data class PowerUp(
    val x: Float,
    val y: Float,
    val type: PowerUpType,
    val bornAt: Long = System.currentTimeMillis(),
    val lifeMs: Long = 3000L,  // disappears after 3 seconds
    val pulseOffset: Float = Random.nextFloat() * (2f * PI.toFloat())
)

// ── PowerUpManager ────────────────────────────────────────────────────────────

class PowerUpManager {

    val activePowerUps = mutableListOf<PowerUp>()

    // Active effect state
    var isFreezeActive = false
        private set
    var isFeverActive = false
        private set

    private var freezeEndTime = 0L
    private var feverEndTime = 0L

    // Paints
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        maskFilter = BlurMaskFilter(35f, BlurMaskFilter.Blur.NORMAL)
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 36f
    }
    private val feverOverlayPaint = Paint().apply {
        color = "#33ff6b00".toColorInt()
    }
    private val freezeOverlayPaint = Paint().apply {
        color = "#2200cfff".toColorInt()
    }
    private val effectTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 32f
        typeface = Typeface.DEFAULT_BOLD
    }

    // ── Spawning ──────────────────────────────────────────────────────────────

    /**
     * Called every frame. Spawns a power-up randomly.
     * Chance: ~1 every 8-12 seconds on average.
     */
    fun maybeSpawn(viewWidth: Int, viewHeight: Int, frameCount: Long) {
        if ((frameCount % 480) != 0L) return  // check every ~8 seconds
        if (Random.nextFloat() > 0.65f) return  // 65% chance when check hits
        if (activePowerUps.size >= 2) return    // max 2 on screen at once

        val margin = 120f
        val x = Random.nextFloat() * (viewWidth - margin * 2f) + margin
        val y = Random.nextFloat() * (viewHeight - margin * 2f - 160f) + margin + 100f
        val type = PowerUpType.entries.random()
        activePowerUps.add(PowerUp(x, y, type))
    }

    // ── Update ────────────────────────────────────────────────────────────────

    fun update() {
        val now = System.currentTimeMillis()

        // Expire power-ups on screen
        val iter = activePowerUps.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            if (now - p.bornAt >= p.lifeMs) iter.remove()
        }

        // Check active effects expiry
        if (isFreezeActive && now >= freezeEndTime) isFreezeActive = false
        if (isFeverActive && now >= feverEndTime) isFeverActive = false
    }

    // ── Touch ─────────────────────────────────────────────────────────────────

    /**
     * Check if a tap hits any power-up.
     * Returns the PowerUpType hit, or null if none.
     */
    fun checkTap(tx: Float, ty: Float): PowerUpType? {
        val iter = activePowerUps.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            if (hypot(p.x - tx, p.y - ty) <= 55f) {
                iter.remove()
                applyEffect(p.type)
                return p.type
            }
        }
        return null
    }

    // ── Apply effects ─────────────────────────────────────────────────────────

    private fun applyEffect(type: PowerUpType) {
        val now = System.currentTimeMillis()
        when (type) {
            PowerUpType.FREEZE -> {
                isFreezeActive = true
                freezeEndTime = now + 3000L
            }
            PowerUpType.FEVER -> {
                isFeverActive = true
                feverEndTime = now + 5000L
            }
            PowerUpType.BOMB, PowerUpType.EXTRA_TIME -> {
                // Handled directly in GameView
            }
        }
    }

    /** Score multiplier — 2x during fever */
    fun scoreMultiplier() = if (isFeverActive) 2 else 1

    /** Remaining freeze time in seconds */
    fun freezeSecondsLeft(): Int {
        if (!isFreezeActive) return 0
        return ((freezeEndTime - System.currentTimeMillis()) / 1000L + 1L)
            .toInt().coerceAtLeast(0)
    }

    /** Remaining fever time in seconds */
    fun feverSecondsLeft(): Int {
        if (!isFeverActive) return 0
        return ((feverEndTime - System.currentTimeMillis()) / 1000L + 1L)
            .toInt().coerceAtLeast(0)
    }

    fun clearAll() {
        activePowerUps.clear()
        isFreezeActive = false
        isFeverActive = false
    }

    // ── Draw ──────────────────────────────────────────────────────────────────

    fun draw(canvas: Canvas, w: Float, h: Float) {
        val now = System.currentTimeMillis()

        // Draw fever overlay
        if (isFeverActive) {
            canvas.drawRect(0f, 150f, w, h - 20f, feverOverlayPaint)
            effectTextPaint.color = "#ff6b00".toColorInt()
            effectTextPaint.alpha = 200
            canvas.drawText(
                "🔥 FEVER x2  ${feverSecondsLeft()}s",
                w / 2f, 180f, effectTextPaint
            )
        }

        // Draw freeze overlay
        if (isFreezeActive) {
            canvas.drawRect(0f, 150f, w, h - 20f, freezeOverlayPaint)
            effectTextPaint.color = "#00cfff".toColorInt()
            effectTextPaint.alpha = 200
            canvas.drawText(
                "⚡ FROZEN  ${freezeSecondsLeft()}s",
                w / 2f, 180f, effectTextPaint
            )
        }

        // Draw power-ups on screen
        for (p in activePowerUps) {
            val age = (now - p.bornAt).toFloat()
            val life = (age / p.lifeMs).coerceIn(0f, 1f)
            val alpha = (1f - life * life).coerceIn(0f, 1f)
            val pulse = 1f + 0.15f * sin((now * 0.008 + p.pulseOffset).toDouble()).toFloat()
            val color = colorForType(p.type)

            // Glow
            glowPaint.color = (color and 0x00FFFFFF) or 0x66000000
            canvas.drawCircle(p.x, p.y, 55f * pulse, glowPaint)

            // Circle body
            paint.color = color
            paint.alpha = (alpha * 255).toInt()
            canvas.drawCircle(p.x, p.y, 42f * pulse, paint)

            // Ring
            ringPaint.color = Color.WHITE
            ringPaint.alpha = (alpha * 180).toInt()
            canvas.drawCircle(p.x, p.y, 48f * pulse, ringPaint)

            // Expiry ring
            ringPaint.color = color
            ringPaint.alpha = ((1f - life) * 120).toInt()
            canvas.drawCircle(p.x, p.y, 42f + life * 30f, ringPaint)

            // Emoji label
            labelPaint.alpha = (alpha * 255).toInt()
            canvas.drawText(emojiForType(p.type), p.x, p.y + 13f, labelPaint)
        }
    }

    private fun colorForType(type: PowerUpType) = when (type) {
        PowerUpType.FREEZE     -> "#00cfff".toColorInt()
        PowerUpType.BOMB       -> "#e17055".toColorInt()
        PowerUpType.FEVER      -> "#ff6b00".toColorInt()
        PowerUpType.EXTRA_TIME -> "#55efc4".toColorInt()
    }

    private fun emojiForType(type: PowerUpType) = when (type) {
        PowerUpType.FREEZE     -> "⚡"
        PowerUpType.BOMB       -> "💣"
        PowerUpType.FEVER      -> "🔥"
        PowerUpType.EXTRA_TIME -> "⏱"
    }
}
