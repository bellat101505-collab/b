package com.bloxy.game

import android.os.Bundle
import android.os.Process
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.File
import kotlin.system.exitProcess

class MainActivity : AppCompatActivity() {

    private var gameView: GameView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val crashFile = File(filesDir, "last_crash.txt")
        Thread.setDefaultUncaughtExceptionHandler { _, e ->
            try {
                crashFile.writeText(e.stackTraceToString())
            } catch (_: Exception) {
            }
            Process.killProcess(Process.myPid())
            exitProcess(10)
        }

        // If the last run crashed, show the error instead of starting the game.
        if (crashFile.exists()) {
            val report = crashFile.readText()
            crashFile.delete()
            val tv = TextView(this).apply {
                text = "Bloxy crashed last time. Screenshot this:\n\n$report"
                textSize = 12f
                setTextIsSelectable(true)
                setPadding(24, 48, 24, 24)
            }
            setContentView(ScrollView(this).apply { addView(tv) })
            return
        }

        val view = GameView(this)
        gameView = view
        setContentView(view)
        hideSystemBars()
    }

    override fun onPause() {
        gameView?.autosaveNow()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    /** Immersive fullscreen. Only called once the content view exists. */
    private fun hideSystemBars() {
        if (gameView == null) return
        try {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val c = WindowCompat.getInsetsController(window, window.decorView)
            c.hide(WindowInsetsCompat.Type.systemBars())
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } catch (_: Exception) {
            // Fullscreen is cosmetic; never crash over it.
        }
    }
}
