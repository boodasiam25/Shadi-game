package com.booda.shadi

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var rootLayout: FrameLayout
    private var gameView: GameView? = null
    private lateinit var menuOverlay: LinearLayout
    private lateinit var bestScoreText: TextView
    private var currentState: GameState = defaultGameState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            val stack = throwable.stackTraceToString()
            runOnUiThread {
                showCrashScreen(stack)
            }
        }

        try {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            rootLayout = FrameLayout(this).apply {
                setBackgroundColor(Color.parseColor("#10131A"))
            }

            menuOverlay = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(48, 48, 48, 48)
            }

            val titleText = TextView(this).apply {
                text = "شادي يقاتل الأعداء"
                textSize = 30f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            }

            bestScoreText = TextView(this).apply {
                text = "أعلى نتيجة: ${getBestScore()}"
                textSize = 18f
                setTextColor(Color.parseColor("#90CAF9"))
                gravity = Gravity.CENTER
                setPadding(0, 16, 0, 32)
            }

            val startButton = Button(this).apply {
                text = "ابدأ اللعب"
                textSize = 20f
                setOnClickListener { startGame() }
            }

            menuOverlay.addView(titleText)
            menuOverlay.addView(bestScoreText)
            menuOverlay.addView(startButton)

            rootLayout.addView(menuOverlay)
            setContentView(rootLayout)
        } catch (t: Throwable) {
            showCrashScreen(t.stackTraceToString())
        }
    }

    private fun showCrashScreen(details: String) {
        val scroll = ScrollView(this)
        val tv = TextView(this).apply {
            text = details
            textSize = 12f
            setTextColor(Color.parseColor("#FF8A80"))
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(24, 24, 24, 24)
        }
        scroll.addView(tv)
        setContentView(scroll)
    }

    private fun startGame() {
        try {
            gameView?.let {
                invokeIfExists(it, "pause")
                invokeIfExists(it, "pauseGame")
                rootLayout.removeView(it)
            }

            val view = GameView(
                this,
                currentState,
                {
                    runOnUiThread {
                        bestScoreText.text = "أعلى نتيجة: ${getBestScore()}"
                    }
                },
                {
                    runOnUiThread {
                        AlertDialog.Builder(this)
                            .setTitle("المتجر")
                            .setMessage("المتجر قيد التطوير حاليًا.")
                            .setPositiveButton("حسنًا", null)
                            .show()
                    }
                }
            )

            gameView = view
            invokeIfExists(view, "resume")
            invokeIfExists(view, "resumeGame")
            rootLayout.addView(view, 0)
            menuOverlay.visibility = View.GONE
        } catch (t: Throwable) {
            showCrashScreen(t.stackTraceToString())
        }
    }

    private fun invokeIfExists(target: Any, methodName: String) {
        try {
            val method = target.javaClass.getMethod(methodName)
            method.invoke(target)
        } catch (_: Throwable) {
        }
    }

    private fun getPrefs() = getSharedPreferences("shadi_prefs", Context.MODE_PRIVATE)

    private fun getBestScore(): Int = getPrefs().getInt("best_score", 0)

    override fun onPause() {
        super.onPause()
        gameView?.let {
            invokeIfExists(it, "pause")
            invokeIfExists(it, "pauseGame")
        }
    }

    override fun onResume() {
        super.onResume()
        gameView?.let {
            invokeIfExists(it, "resume")
            invokeIfExists(it, "resumeGame")
        }
    }

    override fun onDestroy() {
        gameView?.let {
            invokeIfExists(it, "pause")
            invokeIfExists(it, "pauseGame")
        }
        super.onDestroy()
    }

    companion object {
        private fun defaultGameState(): GameState {
            val values = GameState::class.java.enumConstants
            return values?.firstOrNull() ?: error("GameState has no enum constants")
        }
    }
}
