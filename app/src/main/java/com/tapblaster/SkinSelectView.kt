package com.tapblaster

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import androidx.core.graphics.toColorInt

/**
 * SkinSelectView — a full-screen skin picker overlay.
 *
 * Shows all skins in a grid. Locked skins show score requirement.
 * Tapping an unlocked skin selects it immediately.
 * Has a close button to return to the game.
 */
class SkinSelectView(
    context: Context,
    private val bestScore: Int,
    private val onClose: () -> Unit
) : View(context) {

    private val bgPaint = Paint().apply { color = "#f00a0a14".toColorInt() }
    private val overlayPaint = Paint().apply { color = "#ee0a0a14".toColorInt() }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 60f
        typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
    }
    private val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 28f
        typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
    }
    private val lockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#aaaacc".toColorInt(); textSize = 22f; textAlign = Paint.Align.CENTER
    }
    private val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        maskFilter = BlurMaskFilter(25f, BlurMaskFilter.Blur.NORMAL)
    }
    private val selectedRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 6f; color = Color.WHITE
    }
    private val lockedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#44ffffff".toColorInt()
    }
    private val closePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#6c5ce7".toColorInt()
    }
    private val closeTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 36f
        typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
    }

    private val skinRects = mutableListOf<Pair<RectF, SkinManager.Skin>>()
    private val closeBtnRect = RectF()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()

        canvas.drawRect(0f, 0f, w, h, overlayPaint)
        canvas.drawText("🎨 SKINS", w / 2f, 100f, titlePaint)

        skinRects.clear()

        val cols = 2
        val cellW = w / cols
        val cellH = 220f
        val startY = 130f

        SkinManager.skins.forEachIndexed { index, skin ->
            val col = index % cols
            val row = index / cols
            val cx = cellW * col + cellW / 2f
            val cy = startY + row * cellH + cellH / 2f

            val rect = RectF(cellW * col + 20f, startY + row * cellH + 10f,
                cellW * (col + 1) - 20f, startY + (row + 1) * cellH - 10f)
            skinRects.add(Pair(rect, skin))

            val unlocked = SkinManager.isUnlocked(skin, bestScore)
            val selected = SkinManager.currentSkin.id == skin.id

            // Card background
            val cardPaint = Paint().apply {
                color = if (selected) "#33ffffff".toColorInt()
                else "#1affffff".toColorInt()
            }
            canvas.drawRoundRect(rect, 20f, 20f, cardPaint)

            // Draw 3 sample circles
            val sampleColors = skin.colors.take(3)
            val positions = listOf(-55f, 0f, 55f)
            sampleColors.forEachIndexed { i, color ->
                val sx = cx + positions[i]
                val sy = cy - 30f
                if (unlocked) {
                    glowPaint.color = (color and 0x00FFFFFF) or 0x44000000
                    canvas.drawCircle(sx, sy, 32f, glowPaint)
                    circlePaint.color = color
                    canvas.drawCircle(sx, sy, 24f, circlePaint)
                } else {
                    circlePaint.color = color
                    circlePaint.alpha = 60
                    canvas.drawCircle(sx, sy, 24f, circlePaint)
                    circlePaint.alpha = 255
                }
            }

            // Selected ring
            if (selected) {
                canvas.drawRoundRect(rect, 20f, 20f, selectedRingPaint)
            }

            // Skin name
            namePaint.color = if (unlocked) Color.WHITE else "#666688".toColorInt()
            canvas.drawText("${skin.emoji} ${skin.name}", cx, cy + 40f, namePaint)

            // Lock status
            if (!unlocked) {
                canvas.drawText("🔒 ${skin.unlockScore} pts", cx, cy + 72f, lockPaint)
            } else if (selected) {
                lockPaint.color = "#55efc4".toColorInt()
                canvas.drawText("✓ Selected", cx, cy + 72f, lockPaint)
                lockPaint.color = "#aaaacc".toColorInt()
            } else {
                lockPaint.color = "#aaaacc".toColorInt()
                canvas.drawText("Tap to select", cx, cy + 72f, lockPaint)
            }
        }

        // Close button
        val btnW = 280f; val btnH = 90f
        val btnX = w / 2f - btnW / 2f
        val btnY = h - 130f
        closeBtnRect.set(btnX, btnY, btnX + btnW, btnY + btnH)
        canvas.drawRoundRect(closeBtnRect, 45f, 45f, closePaint)
        canvas.drawText("✕ CLOSE", w / 2f, btnY + btnH * 0.64f, closeTxtPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return true
        val tx = event.x; val ty = event.y

        if (closeBtnRect.contains(tx, ty)) {
            onClose()
            return true
        }

        for ((rect, skin) in skinRects) {
            if (rect.contains(tx, ty)) {
                if (SkinManager.isUnlocked(skin, bestScore)) {
                    SkinManager.selectSkin(context, skin.id)
                    invalidate()
                }
                return true
            }
        }
        return true
    }
}
