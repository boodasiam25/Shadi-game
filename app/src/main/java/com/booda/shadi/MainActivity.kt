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
    private var gameView: GameView? = null
    private lateinit var menuOverlay: LinearLayout
    private lateinit var bestScoreText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
    }

    private fun startGame() {
        gameView?.let { rootLayout.removeView(it) }

        val view = GameView(
            context = this,
            onScoreChanged = { _ -> },
            onGameOver = { finalScore ->
                saveBestScoreIfHigher(finalScore)
                runOnUiThread {
                    showGameOverDialog(finalScore)
                }
            }
        )

        gameView = view
        rootLayout.addView(view, 0)
        menuOverlay.visibility = View.GONE
    }

    private fun showGameOverDialog(score: Int) {
        val best = getBestScore()
        AlertDialog.Builder(this)
            .setTitle("انتهت الجولة")
            .setMessage("نتيجتك: $score\nأعلى نتيجة: $best")
            .setCancelable(false)
            .setPositiveButton("إعادة اللعب") { _, _ ->
                startGame()
            }
            .setNegativeButton("القائمة") { _, _ ->
                gameView?.let { rootLayout.removeView(it) }
                gameView = null
                bestScoreText.text = "أعلى نتيجة: $best"
                menuOverlay.visibility = View.VISIBLE
            }
            .show()
    }

    private fun getPrefs() = getSharedPreferences("shadi_prefs", Context.MODE_PRIVATE)

    private fun getBestScore(): Int = getPrefs().getInt("best_score", 0)

    private fun saveBestScoreIfHigher(score: Int) {
        val current = getBestScore()
        if (score > current) {
            getPrefs().edit().putInt("best_score", score).apply()
        }
    }

    override fun onPause() {
        super.onPause()
        gameView?.pause()
    }

    override fun onResume() {
        super.onResume()
        gameView?.resume()
    }

    override fun onDestroy() {
        gameView?.pause()
        super.onDestroy()
    }
}
