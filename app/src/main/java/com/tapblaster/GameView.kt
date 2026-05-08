package com.tapblaster

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.core.graphics.toColorInt
import kotlin.math.*
import kotlin.random.Random

data class Circle(
    val x: Float, val y: Float, val r: Float, val color: Int, val lifeMs: Long,
    val bornAt: Long = System.currentTimeMillis(),
    val pulseOffset: Float = Random.nextFloat() * (2f * PI.toFloat())
)

data class Particle(
    var x: Float, var y: Float, var vx: Float, var vy: Float,
    var radius: Float, val color: Int, var alpha: Float = 1f,
    val life: Int = Random.nextInt(30, 60)
)

data class FloatText(
    var x: Float, var y: Float, var alpha: Float = 1f,
    val text: String, val color: Int
)

private const val GAME_MS = 30_000L
private const val TICK_MS = 16L
private const val TIMER_MS = 100L

@SuppressLint("ClickableViewAccessibility")
class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback {

    private val activity get() = context as? GameActivity
    private var gameThread: GameThread? = null
    private val handler = Handler(Looper.getMainLooper())

    private enum class State { IDLE, PLAYING, OVER }
    private var state = State.IDLE

    private var score = 0
    private var best = 0
    private var combo = 0
    private var level = 1
    private var timeLeft = GAME_MS
    private var timerRunnable: Runnable? = null

    // Use lock object for all three lists
    private val lock = Any()
    private val circles = mutableListOf<Circle>()
    private val particles = mutableListOf<Particle>()
    private val floatTexts = mutableListOf<FloatText>()

    private var toastText = ""
    private var toastAlpha = 0f
    private var frameCount = 0L
    private var lastSpawn = 0L
    private val btnRect = RectF()
    private val skinBtnRect = RectF()
    private val powerUpManager = PowerUpManager()


    private val bgPaint = Paint().apply { color = "#0a0a14".toColorInt() }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 80f
        typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#aaaacc".toColorInt(); textSize = 36f; textAlign = Paint.Align.CENTER
    }
    private val hudValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 52f
        typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
    }
    private val hudLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#8888aa".toColorInt(); textSize = 26f; textAlign = Paint.Align.CENTER
    }
    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 3f
    }
    private val barBgPaint = Paint().apply { color = "#33334a".toColorInt() }
    private val barFgPaint = Paint()
    private val overlayPaint = Paint().apply { color = "#dd0a0a14".toColorInt() }
    private val btnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#6c5ce7".toColorInt() }
    private val btnTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 44f
        typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
    }
    private val ftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 48f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
    }
    private val toastPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#fdcb6e".toColorInt(); textSize = 38f
        typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
    }
    private val shinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(85, 255, 255, 255)
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        maskFilter = BlurMaskFilter(40f, BlurMaskFilter.Blur.NORMAL)
    }
    private val hudBgPaint = Paint().apply { color = "#1a1a2e".toColorInt() }

    init { holder.addCallback(this) }

    override fun surfaceCreated(h: SurfaceHolder) { startThread() }
    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, ht: Int) {}
    override fun surfaceDestroyed(h: SurfaceHolder) { stopThread() }

    fun pause() { stopThread(); stopTimer() }
    fun resume() { if (holder.surface.isValid) startThread() }

    private fun startThread() { gameThread = GameThread(holder).also { it.start() } }
    private fun stopThread() { gameThread?.running = false; gameThread?.join(); gameThread = null }

    private fun startGame() {
        synchronized(lock) {
            circles.clear(); particles.clear(); floatTexts.clear()
            powerUpManager.clearAll()

        }
        score = 0; combo = 0; level = 1; timeLeft = GAME_MS
        frameCount = 0; lastSpawn = 0; state = State.PLAYING
        startTimer()
    }

    private fun startTimer() {
        stopTimer()
        val r = object : Runnable {
            override fun run() {
                if (state != State.PLAYING) return
                if (!powerUpManager.isFreezeActive) {
                    timeLeft -= TIMER_MS
                }
                if (timeLeft <= 0L) {
                    timeLeft = 0L
                    endGame()
                } else {
                    // Play tick sound in last 5 seconds
                    if (timeLeft <= 5000L) {
                        SoundManager.playTick()
                    }
                    handler.postDelayed(this, TIMER_MS)
                }
            }
        }
        timerRunnable = r
        handler.postDelayed(r, TIMER_MS)
    }

    private fun stopTimer() { timerRunnable?.let { handler.removeCallbacks(it) }; timerRunnable = null }
    private fun endGame() {
        state = State.OVER
        val previousBest = best          // save old best FIRST
        if (score > best) best = score   // then update best
        SoundManager.playGameOver()
        SoundManager.vibrateGameOver()
        activity?.let { act ->
            SkinManager.saveBestScore(act, best)
            // Show ad if ready
            act.runOnUiThread {
                AdManager.maybeShowInterstitial(act) {}
            }
        }

        // Check if any new skins were unlocked
        val newUnlocks = SkinManager.checkNewUnlocks(previousBest, best)
        if (newUnlocks.isNotEmpty()) {
            val skin = newUnlocks.first()
            synchronized(lock) {
                floatTexts.add(FloatText(
                    width / 2f, height * 0.4f,
                    text = "🎉 ${skin.emoji} ${skin.name} UNLOCKED!",
                    color = "#ffd700".toColorInt()
                ))
            }
        }
    }

    private fun update() {
        if (state != State.PLAYING) return
        frameCount++
        val spawnEvery = maxOf(18L, 38L - level * 2L)
        synchronized(lock) {
            if (frameCount - lastSpawn >= spawnEvery && circles.size < 8) {
                spawnCircle(); lastSpawn = frameCount
            }
            val now = System.currentTimeMillis()
            val ci = circles.iterator()
            while (ci.hasNext()) {
                val c = ci.next()
                if (now - c.bornAt >= c.lifeMs) { ci.remove(); combo = 0 }
            }
            val pi = particles.iterator()
            while (pi.hasNext()) {
                val p = pi.next()
                p.x += p.vx; p.y += p.vy; p.vy += 0.3f
                p.vx *= 0.94f; p.vy *= 0.94f
                p.alpha -= 1f / p.life; p.radius *= 0.96f
                if (p.alpha <= 0f) pi.remove()
            }
            val fi = floatTexts.iterator()
            while (fi.hasNext()) {
                val ft = fi.next(); ft.y -= 4f; ft.alpha -= 0.025f
                if (ft.alpha <= 0f) fi.remove()
            }
            powerUpManager.maybeSpawn(width, height, frameCount)
            powerUpManager.update()
        }
        if (toastAlpha > 0f) toastAlpha -= 0.018f
    }

    private fun spawnCircle() {
        val margin = 100f
        val cr = Random.nextFloat() * 60f + 50f
        val cx = Random.nextFloat() * (width - margin * 2f) + margin
        // Keep circles away from HUD (top 150) and Banner (bottom 180)
        val cy = Random.nextFloat() * (height - margin * 2f - 330f) + margin + 150f
        circles.add(Circle(cx, cy, cr, SkinManager.currentColors.random(), maxOf(900L, 2200L - level * 120L)))
    }

    private fun burst(x: Float, y: Float, color: Int) {
        repeat(14) {
            val angle = Random.nextFloat() * 2f * PI.toFloat()
            val speed = Random.nextFloat() * 10f + 3f
            particles.add(Particle(x, y, cos(angle) * speed, sin(angle) * speed,
                Random.nextFloat() * 10f + 4f, color))
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return true
        performClick()
        val tx = event.x; val ty = event.y
        when (state) {
            State.IDLE, State.OVER -> {
                when {
                    btnRect.contains(tx, ty) -> startGame()
                    skinBtnRect.contains(tx, ty) -> activity?.openSkinSelector()
                }
            }
            State.PLAYING -> {
                // Check power-up tap first
                val puHit = powerUpManager.checkTap(tx, ty)
                if (puHit != null) {
                    when (puHit) {
                        PowerUpType.BOMB -> {
                            // Clear all circles and award points
                            synchronized(lock) {
                                val pts = circles.size * 15 * powerUpManager.scoreMultiplier()
                                score += pts
                                if (score > best) best = score
                                level = score / 80 + 1
                                circles.forEach { c -> burst(c.x, c.y, c.color) }
                                circles.clear()
                                floatTexts.add(FloatText(tx, ty, text = "BOOM! +$pts", color = "#e17055".toColorInt()))
                            }
                            SoundManager.playCombo()
                            SoundManager.vibrateCombo()
                        }
                        PowerUpType.EXTRA_TIME -> {
                            timeLeft += 5000L
                            floatTexts.add(FloatText(tx, ty, text = "+5s ⏱", color = "#55efc4".toColorInt()))
                            SoundManager.playCombo()
                            SoundManager.vibrateHit()
                        }
                        PowerUpType.FREEZE -> {
                            floatTexts.add(FloatText(tx, ty, text = "FROZEN! ⚡", color = "#00cfff".toColorInt()))
                            SoundManager.playCombo()
                            SoundManager.vibrateHit()
                        }
                        PowerUpType.FEVER -> {
                            floatTexts.add(FloatText(tx, ty, text = "FEVER! 🔥", color = "#ff6b00".toColorInt()))
                            SoundManager.playCombo()
                            SoundManager.vibrateCombo()
                        }
                    }
                    return true
                }

                synchronized(lock) {
                    var hit = false
                    val iter = circles.iterator()
                    while (iter.hasNext()) {
                        val c = iter.next()
                        if (hypot(c.x - tx, c.y - ty) <= c.r + 20f) {
                            iter.remove(); combo++
                            SoundManager.playPop(combo)
                            SoundManager.vibrateHit()
                            val mul = maxOf(1, combo / 3)
                            val base = 10 * mul * if (c.r < 60f) 2 else 1
                            val pts = base * powerUpManager.scoreMultiplier()
                            score += pts; if (score > best) best = score
                            level = score / 80 + 1
                            burst(c.x, c.y, c.color)
                            floatTexts.add(FloatText(c.x, c.y - c.r, text = "+$pts", color = c.color))
                            if (combo % 3 == 0) {
                                toastText = "COMBO x${combo / 3 + 1}!"
                                toastAlpha = 1f
                                SoundManager.playCombo()
                                SoundManager.vibrateCombo()
                            }
                            hit = true; break
                        }
                    }
                    if (!hit) combo = 0
                    if (!hit) SoundManager.playMiss()
                }
            }
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    fun renderFrame(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        bgPaint.color = SkinManager.currentBgColor
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        when (state) {
            State.IDLE -> drawIdle(canvas, w, h)
            State.PLAYING -> drawGame(canvas, w, h)
            State.OVER -> drawOver(canvas, w, h)
        }
    }

    private fun drawIdle(canvas: Canvas, w: Float, h: Float) {
        canvas.drawText("TAP BLASTER", w / 2f, h * 0.38f, titlePaint)
        canvas.drawText("Tap circles before they vanish", w / 2f, h * 0.48f, subPaint)
        canvas.drawText("Build combos to multiply score!", w / 2f, h * 0.54f, subPaint)
        drawBtn(canvas, w, h * 0.73f, "PLAY", "#6c5ce7")
        drawBtn(canvas, w, h * 0.86f, "🎨 SKINS", "#e17055")

    }

    private fun drawGame(canvas: Canvas, w: Float, h: Float) {
        hudBgPaint.color = SkinManager.currentHudColor
        canvas.drawRect(0f, 0f, w, 150f, hudBgPaint)
        hud(canvas, w * 0.12f, "SCORE", score.toString())
        hud(canvas, w * 0.38f, "BEST", best.toString())
        hud(canvas, w * 0.62f, "COMBO", "x${maxOf(1, combo)}")
        hud(canvas, w * 0.88f, "LEVEL", level.toString())

        val now = System.currentTimeMillis()
        synchronized(lock) {
            for (c in circles) {
                val life = ((now - c.bornAt).toFloat() / c.lifeMs).coerceIn(0f, 1f)
                val alpha = (1f - life * life).coerceIn(0f, 1f)
                val pulse = 1f + 0.1f * sin(now * 0.006 + c.pulseOffset).toFloat()
                glowPaint.color = (c.color and 0x00FFFFFF) or 0x55000000
                canvas.drawCircle(c.x, c.y, c.r * pulse * 2f, glowPaint)
                shapePaint.color = c.color; shapePaint.alpha = (alpha * 255).toInt()
                canvas.drawCircle(c.x, c.y, c.r * pulse, shapePaint)
                canvas.drawCircle(c.x - c.r * .25f, c.y - c.r * .25f, c.r * .3f, shinePaint)
                ringPaint.color = c.color; ringPaint.alpha = ((1f - life) * 100).toInt()
                canvas.drawCircle(c.x, c.y, c.r + life * c.r * 2.2f, ringPaint)
            }
            for (p in particles) {
                shapePaint.color = p.color; shapePaint.alpha = (p.alpha * 255).toInt()
                canvas.drawCircle(p.x, p.y, p.radius, shapePaint)
            }
            for (ft in floatTexts) {
                ftPaint.color = ft.color; ftPaint.alpha = (ft.alpha * 255).toInt()
                canvas.drawText(ft.text, ft.x, ft.y, ftPaint)
            }
        }

        if (toastAlpha > 0f) {
            toastPaint.alpha = (toastAlpha * 255).toInt()
            canvas.drawText(toastText, w / 2f, 220f, toastPaint)
        }
        powerUpManager.draw(canvas, w, h)

        val bx = 20f; val by = h - 170f; val bw = w - 40f; val bh = 14f
        canvas.drawRoundRect(bx, by, bx + bw, by + bh, 7f, 7f, barBgPaint)
        val pct = (timeLeft.toFloat() / GAME_MS).coerceIn(0f, 1f)
        barFgPaint.color = when {
            pct > 0.4f -> "#6c5ce7".toColorInt()
            pct > 0.2f -> "#fdcb6e".toColorInt()
            else -> "#e17055".toColorInt()
        }
        canvas.drawRoundRect(bx, by, bx + bw * pct, by + bh, 7f, 7f, barFgPaint)
        canvas.drawText("${timeLeft / 1000L}s", w / 2f, h - 185f, subPaint)
    }

    private fun drawOver(canvas: Canvas, w: Float, h: Float) {
        canvas.drawRect(0f, 0f, w, h, overlayPaint)
        canvas.drawText("TIME'S UP", w / 2f, h * 0.28f, titlePaint)
        val big = Paint(titlePaint).apply { textSize = 120f }
        canvas.drawText(score.toString(), w / 2f, h * 0.46f, big)
        canvas.drawText("Best: $best", w / 2f, h * 0.56f, subPaint)
        canvas.drawText("Max combo: x${maxOf(1, combo)}", w / 2f, h * 0.62f, subPaint)
        drawBtn(canvas, w, h * 0.73f, "PLAY AGAIN", "#6c5ce7")
        drawBtn(canvas, w, h * 0.86f, "🎨 SKINS", "#e17055")  // ADD THIS
    }

    private fun drawBtn(canvas: Canvas, w: Float, by: Float, label: String, hex: String) {
        val bw = 340f; val bh = 110f
        val bx = w / 2f - bw / 2f
        val rect = when {
            label.contains("SKIN") -> skinBtnRect
            else -> btnRect
        }
        rect.set(bx, by, bx + bw, by + bh)
        btnPaint.color = hex.toColorInt()
        canvas.drawRoundRect(rect, 55f, 55f, btnPaint)
        btnTxtPaint.color = Color.WHITE
        canvas.drawText(label, w / 2f, by + bh * 0.64f, btnTxtPaint)
    }
    private fun hud(canvas: Canvas, cx: Float, label: String, value: String) {
        canvas.drawText(label, cx, 55f, hudLblPaint)
        canvas.drawText(value, cx, 120f, hudValPaint)
    }

    inner class GameThread(private val sh: SurfaceHolder) : Thread() {
        var running = true
        override fun run() {
            while (running) {
                update()
                val canvas = sh.lockCanvas() ?: continue
                try { synchronized(sh) { renderFrame(canvas) } }
                finally { sh.unlockCanvasAndPost(canvas) }
                sleep(TICK_MS)
            }
        }
    }
}
