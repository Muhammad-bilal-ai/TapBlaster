package com.tapblaster

import android.content.Context
import androidx.core.content.edit
import androidx.core.graphics.toColorInt

/**
 * SkinManager — handles unlockable circle skin themes.
 *
 * Skins are unlocked by reaching score milestones.
 * Selected skin is saved permanently using SharedPreferences.
 *
 * SKINS:
 * - Default   : purple/neon     (always unlocked)
 * - Fire      : red/orange      (unlock at 500 points)
 * - Ocean     : blue/cyan       (unlock at 1000 points)
 * - Galaxy    : pink/purple mix (unlock at 2000 points)
 * - Rainbow   : all colors      (unlock at 5000 points)
 * - Gold      : gold/yellow     (unlock at 10000 points)
 */
object SkinManager {

    private const val PREFS_NAME = "tap_blaster_prefs"
    private const val KEY_SELECTED_SKIN = "selected_skin"
    private const val KEY_BEST_SCORE = "best_score"

    // ── Skin definitions ──────────────────────────────────────────────────────

    data class Skin(
        val id: String,
        val name: String,
        val emoji: String,
        val unlockScore: Int,
        val colors: IntArray,
        val bgColor: String,
        val hudColor: String
    )

    val skins = listOf(
        Skin(
            id = "default",
            name = "Neon",
            emoji = "💜",
            unlockScore = 0,
            colors = intArrayOf(
                "#6c5ce7".toColorInt(), "#00cec9".toColorInt(),
                "#fd79a8".toColorInt(), "#fdcb6e".toColorInt(),
                "#55efc4".toColorInt(), "#e17055".toColorInt(),
                "#74b9ff".toColorInt()
            ),
            bgColor = "#0a0a14",
            hudColor = "#1a1a2e"
        ),
        Skin(
            id = "fire",
            name = "Fire",
            emoji = "🔥",
            unlockScore = 500,
            colors = intArrayOf(
                "#ff4500".toColorInt(), "#ff6b00".toColorInt(),
                "#ff8c00".toColorInt(), "#ffd700".toColorInt(),
                "#ff3300".toColorInt(), "#ff9500".toColorInt(),
                "#ffcc00".toColorInt()
            ),
            bgColor = "#1a0500",
            hudColor = "#2a0800"
        ),
        Skin(
            id = "ocean",
            name = "Ocean",
            emoji = "🌊",
            unlockScore = 1000,
            colors = intArrayOf(
                "#0077ff".toColorInt(), "#00cfff".toColorInt(),
                "#0099cc".toColorInt(), "#00e5ff".toColorInt(),
                "#005f99".toColorInt(), "#33ccff".toColorInt(),
                "#0055aa".toColorInt()
            ),
            bgColor = "#00050f",
            hudColor = "#000d1a"
        ),
        Skin(
            id = "galaxy",
            name = "Galaxy",
            emoji = "🌌",
            unlockScore = 2000,
            colors = intArrayOf(
                "#cc00ff".toColorInt(), "#ff00cc".toColorInt(),
                "#9900ff".toColorInt(), "#ff44aa".toColorInt(),
                "#aa00ff".toColorInt(), "#dd00ff".toColorInt(),
                "#ff0099".toColorInt()
            ),
            bgColor = "#05000f",
            hudColor = "#0d0020"
        ),
        Skin(
            id = "rainbow",
            name = "Rainbow",
            emoji = "🌈",
            unlockScore = 5000,
            colors = intArrayOf(
                "#ff0000".toColorInt(), "#ff7700".toColorInt(),
                "#ffff00".toColorInt(), "#00ff00".toColorInt(),
                "#0000ff".toColorInt(), "#8b00ff".toColorInt(),
                "#ff00ff".toColorInt()
            ),
            bgColor = "#0a0a0a",
            hudColor = "#1a1a1a"
        ),
        Skin(
            id = "gold",
            name = "Gold",
            emoji = "👑",
            unlockScore = 10000,
            colors = intArrayOf(
                "#ffd700".toColorInt(), "#ffb300".toColorInt(),
                "#ffc200".toColorInt(), "#ffe066".toColorInt(),
                "#ff9500".toColorInt(), "#ffdf00".toColorInt(),
                "#ffa500".toColorInt()
            ),
            bgColor = "#0f0900",
            hudColor = "#1a1000"
        )
    )

    private var selectedSkinId = "default"

    // ── Current skin ──────────────────────────────────────────────────────────

    val currentSkin: Skin
        get() = skins.find { it.id == selectedSkinId } ?: skins[0]

    val currentColors: IntArray
        get() = currentSkin.colors

    val currentBgColor: Int
        get() = currentSkin.bgColor.toColorInt()

    val currentHudColor: Int
        get() = currentSkin.hudColor.toColorInt()

    // ── Persistence ───────────────────────────────────────────────────────────

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        selectedSkinId = prefs.getString(KEY_SELECTED_SKIN, "default") ?: "default"
    }

    fun saveBestScore(context: Context, score: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getInt(KEY_BEST_SCORE, 0)
        if (score > current) {
            prefs.edit { putInt(KEY_BEST_SCORE, score) }
        }
    }

    fun loadBestScore(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_BEST_SCORE, 0)
    }

    fun selectSkin(context: Context, skinId: String) {
        selectedSkinId = skinId
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putString(KEY_SELECTED_SKIN, skinId) }
    }

    // ── Unlock logic ──────────────────────────────────────────────────────────

    fun isUnlocked(skin: Skin, bestScore: Int): Boolean {
        return bestScore >= skin.unlockScore
    }

    fun justUnlocked(skin: Skin, oldBest: Int, newBest: Int): Boolean {
        return oldBest < skin.unlockScore && newBest >= skin.unlockScore
    }

    /** Returns list of newly unlocked skins after achieving newBest score */
    fun checkNewUnlocks(oldBest: Int, newBest: Int): List<Skin> {
        return skins.filter { justUnlocked(it, oldBest, newBest) }
    }
}
