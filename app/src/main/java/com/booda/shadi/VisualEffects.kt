package com.booda.shadi

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.sin
import kotlin.random.Random

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var color: Int,
    var life: Float,
    val maxLife: Float
)

class VisualEffects {
    private val particles = mutableListOf<Particle>()
    private var shakeTime = 0f
    private var shakeIntensity = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun addShake(intensity: Float, duration: Float = 0.22f) {
        shakeIntensity = maxOf(shakeIntensity, intensity)
        shakeTime = maxOf(shakeTime, duration)
    }

    fun spawnBurst(x: Float, y: Float, color: Int, count: Int = 18, speed: Float = 420f) {
        for (i in 0 until count) {
            val angle = Random.nextFloat() * (Math.PI * 2.0).toFloat()
            val spd = Random.nextFloat() * speed + 60f
            val life = Random.nextFloat() * 0.35f + 0.2f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = kotlin.math.cos(angle) * spd,
                    vy = kotlin.math.sin(angle) * spd - 90f,
                    radius = Random.nextFloat() * 8f + 4f,
                    color = color,
                    life = life,
                    maxLife = life
                )
            )
        }
    }

    fun update(dt: Float) {
        if (shakeTime > 0f) {
            shakeTime = (shakeTime - dt).coerceAtLeast(0f)
            if (shakeTime == 0f) shakeIntensity = 0f
        }
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.vy += 680f * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.life -= dt
            if (p.life <= 0f) it.remove()
        }
    }

    fun applyCameraShake(canvas: Canvas) {
        if (shakeTime > 0f) {
            val dx = (Random.nextFloat() * 2f - 1f) * shakeIntensity
            val dy = (Random.nextFloat() * 2f - 1f) * shakeIntensity
            canvas.translate(dx, dy)
        }
    }

    fun drawParallaxBackground(canvas: Canvas, width: Int, height: Int, groundY: Float, cameraScroll: Float, level: Int) {
        val w = width.toFloat()
        val h = height.toFloat()

        // سماء متدرجة تتغير حسب تقدم المراحل
        val topColor = when ((level / 100) % 4) {
            0 -> Color.rgb(10, 16, 34)
            1 -> Color.rgb(38, 12, 28)
            2 -> Color.rgb(12, 32, 36)
            else -> Color.rgb(24, 14, 42)
        }
        val skyShader = LinearGradient(0f, 0f, 0f, groundY, topColor, Color.rgb(42, 54, 86), Shader.TileMode.CLAMP)
        paint.shader = skyShader
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, w, groundY + 50f, paint)
        paint.shader = null

        // طبقة بعيدة (أبراج/جبال)
        drawScrollingBlocks(canvas, w, groundY, cameraScroll * 0.18f, 240f, 190f, Color.argb(120, 28, 36, 58))
        // طبقة متوسطة (مبانٍ صناعية)
        drawScrollingBlocks(canvas, w, groundY, cameraScroll * 0.42f, 160f, 115f, Color.argb(190, 38, 48, 74))

        // أرضية معدنية بتدريج وخطوط مضيئة
        val groundShader = LinearGradient(0f, groundY + 40f, 0f, h, Color.rgb(55, 65, 88), Color.rgb(16, 20, 30), Shader.TileMode.CLAMP)
        paint.shader = groundShader
        canvas.drawRect(0f, groundY + 40f, w, h, paint)
        paint.shader = null

        paint.color = Color.rgb(0, 220, 255)
        paint.strokeWidth = 5f
        canvas.drawLine(0f, groundY + 42f, w, groundY + 42f, paint)
    }

    private fun drawScrollingBlocks(canvas: Canvas, w: Float, groundY: Float, scroll: Float, step: Float, maxH: Float, color: Int) {
        paint.color = color
        val offset = -(scroll % step)
        var x = offset - step
        var idx = 0
        while (x < w + step) {
            val bh = (60f + ((idx * 53) % maxH.toInt())).coerceAtMost(maxH)
            canvas.drawRect(x, groundY + 40f - bh, x + step * 0.72f, groundY + 40f, paint)
            x += step
            idx++
        }
    }

    fun drawGlowCircle(canvas: Canvas, x: Float, y: Float, radius: Float, coreColor: Int, glowColor: Int) {
        val shader = RadialGradient(x, y, radius * 2.2f, intArrayOf(glowColor, Color.TRANSPARENT), floatArrayOf(0.15f, 1f), Shader.TileMode.CLAMP)
        paint.shader = shader
        canvas.drawCircle(x, y, radius * 2.2f, paint)
        paint.shader = null
        paint.color = coreColor
        canvas.drawCircle(x, y, radius, paint)
    }

    fun drawParticles(canvas: Canvas) {
        for (p in particles) {
            val alpha = ((p.life / p.maxLife).coerceIn(0f, 1f) * 255).toInt()
            paint.color = Color.argb(alpha, Color.red(p.color), Color.green(p.color), Color.blue(p.color))
            canvas.drawCircle(p.x, p.y, p.radius * (p.life / p.maxLife + 0.3f), paint)
        }
    }

    fun drawHud(canvas: Canvas, width: Int, hp: Int, maxHp: Int, coins: Int, level: Int, tick: Float) {
        // شريط HP متدرج
        val barX = 28f
        val barY = 26f
        val barW = 320f
        val barH = 34f
        val ratio = (hp.toFloat() / maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)

        paint.color = Color.argb(190, 15, 20, 30)
        canvas.drawRoundRect(barX, barY, barX + barW, barY + barH, 14f, 14f, paint)

        val hpColor = when {
            ratio > 0.5f -> Color.rgb(45, 225, 115)
            ratio > 0.25f -> Color.rgb(255, 195, 35)
            else -> Color.rgb(240, 55, 75)
        }
        paint.color = hpColor
        canvas.drawRoundRect(barX + 4f, barY + 4f, barX + 4f + (barW - 8f) * ratio, barY + barH - 4f, 12f, 12f, paint)

        paint.color = Color.WHITE
        paint.textSize = 26f
        paint.isFakeBoldText = true
        canvas.drawText("HP $hp/$maxHp", barX + 16f, barY + 26f, paint)

        // شارة المرحلة والكوينز
        val pulse = (sin(tick.toDouble()) * 3.0).toFloat()
        EnemyRenderer.drawCoin(canvas, barX + barW + 45f, barY + 17f, 18f + pulse * 0.2f)
        canvas.drawText("$coins | LV $level/700", barX + barW + 76f, barY + 27f, paint)
    }
}
