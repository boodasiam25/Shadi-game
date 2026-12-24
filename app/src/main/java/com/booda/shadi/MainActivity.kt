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
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var rootLayout: FrameLayout
    private lateinit var menuOverlay: LinearLayout
    private lateinit var statsText: TextView
    private var gameView: GameView? = null
    private var selectedLevel = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        selectedLevel = getUnlockedLevel()

        rootLayout = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0B1120"))
        }

        menuOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
        }

        val title = TextView(this).apply {
            text = "شادي يقاتل الأعداء"
            textSize = 32f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        statsText = TextView(this).apply {
            text = buildStatsText()
            textSize = 18f
            setTextColor(Color.parseColor("#7DD3FC"))
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 32)
        }

        val levelRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }

        val prevBtn = Button(this).apply {
            text = "◀ مرحلة"
            setOnClickListener {
                if (selectedLevel > 1) {
                    selectedLevel--
                    statsText.text = buildStatsText()
                }
            }
        }

        val nextBtn = Button(this).apply {
            text = "مرحلة ▶"
            setOnClickListener {
                val maxUnlocked = getUnlockedLevel()
                if (selectedLevel < maxUnlocked) {
                    selectedLevel++
                    statsText.text = buildStatsText()
                }
            }
        }

        levelRow.addView(prevBtn)
        levelRow.addView(nextBtn)

        val playBtn = Button(this).apply {
            text = "ابدأ اللعب"
            textSize = 22f
            setPadding(48, 20, 48, 20)
            setOnClickListener { launchLevel(selectedLevel) }
        }

        menuOverlay.addView(title)
        menuOverlay.addView(statsText)
        menuOverlay.addView(levelRow)
        menuOverlay.addView(playBtn)

        rootLayout.addView(menuOverlay)
        setContentView(rootLayout)
    }

    private fun launchLevel(level: Int) {
        gameView?.let {
            it.pauseGame()
            rootLayout.removeView(it)
        }

        val view = GameView(
            context = this,
            initialState = GameState.PLAYING,
            level = level,
            onScoreChanged = { score -> saveBestScore(score) },
            onLevelComplete = { completedLevel, finalScore ->
                saveBestScore(finalScore)
                unlockNextLevel(completedLevel + 1)
                runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle("اكتملت المرحلة $completedLevel!")
                        .setMessage("نقاطك: $finalScore")
                        .setCancelable(false)
                        .setPositiveButton("المرحلة التالية") { _, _ ->
                            selectedLevel = completedLevel + 1
                            launchLevel(selectedLevel)
                        }
                        .setNegativeButton("القائمة") { _, _ -> returnToMenu() }
                        .show()
                }
            },
            onGameOver = { finalScore ->
                saveBestScore(finalScore)
                runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle("سقط شادي!")
                        .setMessage("نقاطك: $finalScore")
                        .setCancelable(false)
                        .setPositiveButton("إعادة المحاولة") { _, _ -> launchLevel(level) }
                        .setNegativeButton("القائمة") { _, _ -> returnToMenu() }
                        .show()
                }
            }
        )

        gameView = view
        rootLayout.addView(view, 0)
        menuOverlay.visibility = View.GONE
    }

    private fun returnToMenu() {
        gameView?.let {
            it.pauseGame()
            rootLayout.removeView(it)
        }
        gameView = null
        selectedLevel = getUnlockedLevel()
        statsText.text = buildStatsText()
        menuOverlay.visibility = View.VISIBLE
    }

    private fun buildStatsText(): String =
        "المرحلة المختارة: $selectedLevel (المفتوح: ${getUnlockedLevel()})  |  أعلى نتيجة: ${getBestScore()}"

    private fun prefs() = getSharedPreferences("shadi_prefs", Context.MODE_PRIVATE)

    private fun getBestScore(): Int = prefs().getInt("best_score", 0)

    private fun saveBestScore(score: Int) {
        if (score > getBestScore()) {
            prefs().edit().putInt("best_score", score).apply()
        }
    }

    private fun getUnlockedLevel(): Int = prefs().getInt("unlocked_level", 1)

    private fun unlockNextLevel(level: Int) {
        if (level > getUnlockedLevel()) {
            prefs().edit().putInt("unlocked_level", level).apply()
        }
    }

    override fun onPause() {
        super.onPause()
        gameView?.pauseGame()
    }

    override fun onResume() {
        super.onResume()
        gameView?.resumeGame()
    }

    override fun onDestroy() {
        gameView?.pauseGame()
        super.onDestroy()
    }
}
