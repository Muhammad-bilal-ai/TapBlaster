package com.tapblaster

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity

class GameActivity : AppCompatActivity() {

    private lateinit var gameView: GameView
    private var best: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Lock to portrait
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        // Keep screen on while playing
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Full screen immersive
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
                android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
                        android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                        android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                )

        // Initialize AdMob via AdManager
        AdManager.init(this)

        // Initialize sounds, skins and load best score
        SoundManager.init(this)
        SkinManager.init(this)
        best = SkinManager.loadBestScore(this)

        val root = FrameLayout(this)
        gameView = GameView(this)
        root.addView(gameView)

        // Add Banner Ad at the bottom
        val banner = AdManager.createBanner(this)
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        }
        root.addView(banner, params)

        setContentView(root)
    }

    fun openSkinSelector() {
        runOnUiThread {
            val skinView = SkinSelectView(this, best) {
                // on close — remove skin view
                val root = findViewById<android.view.ViewGroup>(android.R.id.content)
                // Find and remove the SkinSelectView
                for (i in 0 until root.childCount) {
                    if (root.getChildAt(i) is SkinSelectView) {
                        root.removeViewAt(i)
                        break
                    }
                }
                // Refresh best score in case it was updated (though it's usually updated in GameView)
                best = SkinManager.loadBestScore(this@GameActivity)
            }
            val root = findViewById<android.view.ViewGroup>(android.R.id.content)
            root.addView(skinView)
        }
    }

    override fun onPause() {
        super.onPause()
        gameView.pause()
    }

    override fun onResume() {
        super.onResume()
        gameView.resume()
    }

    override fun onDestroy() {
        super.onDestroy()
        SoundManager.release()
    }
}
