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
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Modifier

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

    private fun resolveGameState(): Any {
        val stateClass = Class.forName("com.booda.shadi.GameState")

        stateClass.enumConstants?.firstOrNull()?.let { return it }

        runCatching {
            val instanceField = stateClass.getField("INSTANCE")
            instanceField.get(null)?.let { return it }
        }

        for (nested in stateClass.declaredClasses) {
            nested.enumConstants?.firstOrNull()?.let { return it }
            runCatching {
                val f = nested.getField("INSTANCE")
                f.get(null)?.let { return it }
            }
            if (stateClass.isAssignableFrom(nested)) {
                runCatching {
                    val ctor = nested.getDeclaredConstructor().apply { isAccessible = true }
                    return ctor.newInstance()
                }
            }
        }

        for (ctor in stateClass.declaredConstructors) {
            if (ctor.parameterCount == 0 && Modifier.isPublic(ctor.modifiers)) {
                return ctor.newInstance()
            }
        }

        val info = buildString {
            append("GameState isEnum=${stateClass.isEnum}, modifiers=${stateClass.modifiers}\n")
            append("Declared classes: ${stateClass.declaredClasses.joinToString { it.name }}\n")
            append("Fields: ${stateClass.declaredFields.joinToString { it.name }}")
        }
        error("Could not resolve non-null GameState:\n$info")
    }

    private fun startGameSafely() {
        runCatching {
            val initialState = resolveGameState()

            val ctor = GameView::class.java.constructors.firstOrNull { it.parameterCount == 4 }
                ?: error("No 4-arg constructor found on GameView")

            val onDone: () -> Unit = {
                runOnUiThread {
                    statusText.text = "أعلى نتيجة: ${getBestScore()}"
                }
            }

            val view = ctor.newInstance(this, initialState, onDone, onDone) as View
            gameView = view
            invokeIfExists(view, "resume")
            invokeIfExists(view, "resumeGame")
            rootLayout.addView(view, 0)
            menuOverlay.visibility = View.GONE
        }.onFailure { err ->
            val rootCause = if (err is InvocationTargetException && err.targetException != null) {
                err.targetException!!
            } else {
                err
            }
            showCrashScreen("START_GAME_ERROR:\n${rootCause.stackTraceToString()}")
        }
    }

    private fun invokeIfExists(target: Any, methodName: String) {
        try {
            val method = target.javaClass.getMethod(methodName)
            method.invoke(target)
        } catch (_: Throwable) {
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
}
