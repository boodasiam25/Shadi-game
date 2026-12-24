package com.booda.shadi

import android.app.Activity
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
import java.io.File

class MainActivity : Activity() {

    private lateinit var rootLayout: FrameLayout
    private var gameView: View? = null
    private lateinit var menuOverlay: LinearLayout
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            val stack = throwable.stackTraceToString()
            runCatching {
                File(filesDir, "last_crash.txt").writeText(stack)
            }
            runOnUiThread {
                runCatching { showCrashScreen(stack) }
            }
        }

        runCatching {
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
                textSize = 28f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            }

            val crashFile = File(filesDir, "last_crash.txt")
            val lastCrash = if (crashFile.exists()) crashFile.readText().take(400) else ""

            statusText = TextView(this).apply {
                text = if (lastCrash.isNotEmpty()) "آخر كراش:\n$lastCrash" else "أعلى نتيجة: ${getBestScore()}"
                textSize = if (lastCrash.isNotEmpty()) 12f else 18f
                setTextColor(if (lastCrash.isNotEmpty()) Color.parseColor("#FF8A80") else Color.parseColor("#90CAF9"))
                gravity = Gravity.CENTER
                setPadding(0, 16, 0, 24)
            }

            val startButton = Button(this).apply {
                text = "ابدأ اللعب"
                textSize = 20f
                setOnClickListener { startGameSafely() }
            }

            menuOverlay.addView(titleText)
            menuOverlay.addView(statusText)
            menuOverlay.addView(startButton)

            rootLayout.addView(menuOverlay)
            setContentView(rootLayout)
        }.onFailure { err ->
            showCrashScreen(err.stackTraceToString())
        }
    }

    private fun startGameSafely() {
        runCatching {
            val stateClass = Class.forName("com.booda.shadi.GameState")
            val initialState = stateClass.enumConstants?.firstOrNull()

            val ctor = GameView::class.java.constructors.firstOrNull { it.parameterCount == 4 }
                ?: error("No 4-arg constructor found on GameView")

            val onDone: () -> Unit = {
                runOnUiThread {
                    statusText.text = "أعلى نتيجة: ${getBestScore()}"
                }
            }

            val view = ctor.newInstance(this, initialState, onDone, onDone) as View
            gameView = view
            rootLayout.addView(view, 0)
            menuOverlay.visibility = View.GONE
        }.onFailure { err ->
            showCrashScreen("START_GAME_ERROR:\n${err.stackTraceToString()}")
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

    private fun getBestScore(): Int =
        getSharedPreferences("shadi_prefs", Context.MODE_PRIVATE).getInt("best_score", 0)
}
