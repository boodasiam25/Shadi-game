package com.booda.shadi

import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val color: Int,
    var life: Int,
    val maxLife: Int = 20,
    val radius: Float = 7f
)

class VisualEffects {
    private val particles = mutableListOf<Particle>()

    fun clear() {
        particles.clear()
    }

    fun spawnBurst(
        x: Float,
        y: Float,
        color: Int,
        count: Int = 10,
        radius: Float = 7f,
        life: Int = 20
    ) {
        val safeCount = max(1, count)
        for (i in 0 until safeCount) {
            val angle = (i.toFloat() / safeCount) * 6.2831853f
            val speed = 2.8f + (i % 5) * 1.35f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 2f,
                    color = color,
                    life = life,
                    maxLife = life,
                    radius = radius
                )
            )
        }
    }

    fun update() {
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.x += p.vx
            p.y += p.vy
            p.vy += 0.35f
            p.life--
            if (p.life <= 0) iter.remove()
        }
    }

    fun draw(canvas: Canvas, paint: Paint) {
        for (p in particles) {
            val ratio = (p.life.toFloat() / max(1, p.maxLife)).coerceIn(0f, 1f)
            paint.color = p.color
            paint.alpha = (ratio * 255f).toInt()
            canvas.drawCircle(p.x, p.y, p.radius * (0.4f + 0.6f * ratio), paint)
        }
        paint.alpha = 255
    }
}
