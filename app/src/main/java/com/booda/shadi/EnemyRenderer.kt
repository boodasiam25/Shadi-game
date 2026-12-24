package com.booda.shadi

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

enum class EnemyKind {
    GRUNT,      // جندي أرضي
    DRONE,      // طائرة/درون هجومية
    TANK,       // مدرع تقيل
    BOSS_CAPTAIN // الزعيم الأخير (مستوحى من أسلوب الكابتن الأزرق بالمسدس)
}

object EnemyRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.BLACK
    }

    fun drawEnemy(canvas: Canvas, kind: EnemyKind, x: Float, y: Float, size: Float, tick: Float) {
        val bob = kotlin.math.sin(tick.toDouble()).toFloat() * 6f
        when (kind) {
            EnemyKind.GRUNT -> drawGrunt(canvas, x, y + bob, size)
            EnemyKind.DRONE -> drawDrone(canvas, x, y + bob, size)
            EnemyKind.TANK -> drawTank(canvas, x, y, size)
            EnemyKind.BOSS_CAPTAIN -> drawBossCaptain(canvas, x, y + bob * 0.5f, size * 1.45f)
        }
    }

    private fun drawGrunt(canvas: Canvas, x: Float, y: Float, s: Float) {
        // جسم
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(190, 45, 55)
        canvas.drawRoundRect(RectF(x - s * 0.35f, y - s * 0.2f, x + s * 0.35f, y + s * 0.55f), 14f, 14f, paint)
        canvas.drawRoundRect(RectF(x - s * 0.35f, y - s * 0.2f, x + s * 0.35f, y + s * 0.55f), 14f, 14f, strokePaint)

        // رأس + خوذة
        paint.color = Color.rgb(55, 55, 65)
        canvas.drawCircle(x, y - s * 0.42f, s * 0.28f, paint)
        canvas.drawCircle(x, y - s * 0.42f, s * 0.28f, strokePaint)

        // عين غاضبة
        paint.color = Color.YELLOW
        canvas.drawRect(RectF(x - s * 0.18f, y - s * 0.48f, x + s * 0.12f, y - s * 0.36f), paint)
    }

    private fun drawDrone(canvas: Canvas, x: Float, y: Float, s: Float) {
        // مراوح
        paint.style = Paint.Style.FILL
        paint.color = Color.DKGRAY
        canvas.drawRect(RectF(x - s * 0.65f, y - s * 0.45f, x + s * 0.65f, y - s * 0.35f), paint)

        // بدن دائري
        paint.color = Color.rgb(110, 60, 175)
        canvas.drawOval(RectF(x - s * 0.45f, y - s * 0.3f, x + s * 0.45f, y + s * 0.35f), paint)
        canvas.drawOval(RectF(x - s * 0.45f, y - s * 0.3f, x + s * 0.45f, y + s * 0.35f), strokePaint)

        // عدسة ليزر
        paint.color = Color.CYAN
        canvas.drawCircle(x - s * 0.15f, y, s * 0.14f, paint)
    }

    private fun drawTank(canvas: Canvas, x: Float, y: Float, s: Float) {
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(75, 95, 70)
        canvas.drawRoundRect(RectF(x - s * 0.55f, y - s * 0.35f, x + s * 0.55f, y + s * 0.55f), 18f, 18f, paint)
        canvas.drawRoundRect(RectF(x - s * 0.55f, y - s * 0.35f, x + s * 0.55f, y + s * 0.55f), 18f, 18f, strokePaint)

        // درع أمامي
        paint.color = Color.rgb(215, 145, 35)
        canvas.drawRect(RectF(x - s * 0.45f, y - s * 0.1f, x + s * 0.15f, y + s * 0.45f), paint)
    }

    private fun drawBossCaptain(canvas: Canvas, x: Float, y: Float, s: Float) {
        // معطف/بدلة زرقاء للزعيم الأخير
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(20, 95, 210)
        canvas.drawRoundRect(RectF(x - s * 0.45f, y - s * 0.15f, x + s * 0.45f, y + s * 0.65f), 20f, 20f, paint)
        canvas.drawRoundRect(RectF(x - s * 0.45f, y - s * 0.15f, x + s * 0.45f, y + s * 0.65f), 20f, 20f, strokePaint)

        // رأس + قبعة كابتن
        paint.color = Color.rgb(235, 190, 155)
        canvas.drawCircle(x, y - s * 0.42f, s * 0.28f, paint)
        canvas.drawCircle(x, y - s * 0.42f, s * 0.28f, strokePaint)

        paint.color = Color.rgb(15, 55, 140)
        canvas.drawRect(RectF(x - s * 0.36f, y - s * 0.72f, x + s * 0.36f, y - s * 0.52f), paint)

        // مسدس الزعيم
        paint.color = Color.rgb(40, 40, 45)
        canvas.drawRect(RectF(x - s * 0.85f, y + s * 0.05f, x - s * 0.3f, y + s * 0.24f), paint)
    }

    fun drawCoin(canvas: Canvas, x: Float, y: Float, radius: Float) {
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(255, 205, 30)
        canvas.drawCircle(x, y, radius, paint)
        canvas.drawCircle(x, y, radius, strokePaint)
        paint.color = Color.rgb(255, 238, 130)
        canvas.drawCircle(x - radius * 0.25f, y - radius * 0.25f, radius * 0.28f, paint)
    }

    fun drawHeart(canvas: Canvas, x: Float, y: Float, size: Float) {
        val path = Path().apply {
            moveTo(x, y + size * 0.45f)
            cubicTo(x - size * 0.8f, y - size * 0.1f, x - size * 0.45f, y - size * 0.7f, x, y - size * 0.25f)
            cubicTo(x + size * 0.45f, y - size * 0.7f, x + size * 0.8f, y - size * 0.1f, x, y + size * 0.45f)
            close()
        }
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(235, 35, 70)
        canvas.drawPath(path, paint)
        canvas.drawPath(path, strokePaint)
    }
}
