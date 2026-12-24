package com.booda.shadi

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

data class Bullet(var x: Float, var y: Float, val vx: Float, val vy: Float, val damage: Int, val fromPlayer: Boolean, val isRocket: Boolean = false)
data class EnemyEntity(val kind: EnemyKind, var x: Float, var y: Float, var hp: Int, val maxHp: Int, var cooldown: Float = 1.2f)
data class Pickup(val isHeart: Boolean, var x: Float, var y: Float, var collected: Boolean = false)
data class Explosion(var x: Float, var y: Float, var radius: Float, var life: Float = 0.35f)

class GameView(
    context: Context,
    val state: GameState,
    private val onStateChanged: () -> Unit,
    private val onOpenShop: () -> Unit
) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private var thread: Thread? = null
    @Volatile private var running = false
    private var tick = 0f
    private var cameraScroll = 0f

    private var playerX = 180f
    private var playerY = 0f
    private var playerVy = 0f
    private var groundY = 0f
    private var facingRight = true
    private var lastShotMs = 0L
    private var empCharges = 2
    private var levelConfig = LevelGenerator.generate(state.currentLevel)
    private var remainingToSpawn = 0
    private var spawnTimer = 0f
    private var levelBannerTimer = 2.5f

    private val bullets = mutableListOf<Bullet>()
    private val enemies = mutableListOf<EnemyEntity>()
    private val pickups = mutableListOf<Pickup>()
    private val explosions = mutableListOf<Explosion>()
    private val vfx = VisualEffects()

    private var moveLeft = false
    private var moveRight = false
    private var fireHeld = false

    private val shadiSprite: Bitmap? by lazy { loadSprite("sprites/shadi_idle.png") }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 36f
        isFakeBoldText = true
    }

    init {
        holder.addCallback(this)
        loadLevel(state.currentLevel)
    }

    private fun loadSprite(assetPath: String): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inScaled = false }
            context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (_: Exception) {
            null
        }
    }

    fun loadLevel(levelNum: Int) {
        state.currentLevel = levelNum.coerceIn(1, LevelGenerator.TOTAL_LEVELS)
        levelConfig = LevelGenerator.generate(state.currentLevel)
        enemies.clear()
        bullets.clear()
        pickups.clear()
        explosions.clear()
        remainingToSpawn = levelConfig.enemyCount
        spawnTimer = 0.5f
        levelBannerTimer = 2.5f
        state.hp = state.maxHp
        playerX = 180f
        playerVy = 0f
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        running = true
        thread = Thread(this).also { it.start() }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        thread?.join()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        groundY = height * 0.78f
        if (playerY == 0f) playerY = groundY
    }

    override fun run() {
        var lastTime = System.nanoTime()
        while (running) {
            val now = System.nanoTime()
            val dt = ((now - lastTime) / 1_000_000_000f).coerceAtMost(0.05f)
            lastTime = now

            update(dt)
            render()
        }
    }

    private fun update(dt: Float) {
        if (width == 0 || height == 0) return
        tick += dt * 5f
        if (levelBannerTimer > 0f) levelBannerTimer -= dt
        vfx.update(dt)

        val speed = 380f
        if (moveLeft) {
            playerX -= speed * dt
            facingRight = false
            cameraScroll = (cameraScroll - 140f * dt).coerceAtLeast(0f)
        }
        if (moveRight) {
            playerX += speed * dt
            facingRight = true
            cameraScroll += 260f * dt
        }
        playerX = playerX.coerceIn(70f, width - 70f)

        playerVy += 1500f * dt
        playerY += playerVy * dt
        if (playerY >= groundY) {
            playerY = groundY
            playerVy = 0f
        }

        if (fireHeld) tryShoot()

        if (remainingToSpawn > 0 && enemies.size < 6) {
            spawnTimer -= dt
            if (spawnTimer <= 0f) {
                spawnEnemy()
                remainingToSpawn--
                spawnTimer = if (levelConfig.isFinalBoss) 999f else 1.4f
            }
        }

        val bIter = bullets.iterator()
        while (bIter.hasNext()) {
            val b = bIter.next()
            b.x += b.vx * dt
            b.y += b.vy * dt
            if (b.x < -80f || b.x > width + 80f || b.y < -80f || b.y > height + 80f) {
                bIter.remove()
                continue
            }
            if (b.fromPlayer) {
                var hit = false
                for (e in enemies) {
                    if (hypot((b.x - e.x).toDouble(), (b.y - e.y).toDouble()) < 75.0) {
                        e.hp -= b.damage
                        hit = true
                        vfx.spawnBurst(b.x, b.y, Color.rgb(80, 235, 255), count = 8, speed = 260f)
                        if (b.isRocket) {
                            explosions.add(Explosion(b.x, b.y, 130f))
                            vfx.spawnBurst(b.x, b.y, Color.rgb(255, 140, 30), count = 26, speed = 520f)
                            vfx.addShake(16f, 0.28f)
                            for (other in enemies) {
                                if (hypot((other.x - e.x).toDouble(), (other.y - e.y).toDouble()) < 160.0) {
                                    other.hp -= b.damage / 2
                                }
                            }
                        }
                        break
                    }
                }
                if (hit) bIter.remove()
            } else {
                if (hypot((b.x - playerX).toDouble(), (b.y - playerY).toDouble()) < 55.0) {
                    state.takeDamage(b.damage)
                    vfx.spawnBurst(playerX, playerY - 20f, Color.rgb(255, 65, 85), count = 12, speed = 300f)
                    vfx.addShake(9f, 0.16f)
                    bIter.remove()
                    if (state.hp <= 0) {
                        loadLevel(state.currentLevel)
                        onStateChanged()
                        return
                    }
                }
            }
        }

        val eIter = enemies.iterator()
        while (eIter.hasNext()) {
            val e = eIter.next()
            val dir = if (playerX < e.x) -1f else 1f
            val eSpeed = if (e.kind == EnemyKind.BOSS_CAPTAIN) 110f else 155f
            if (abs(playerX - e.x) > 190f) e.x += dir * eSpeed * dt
            e.y = if (e.kind == EnemyKind.DRONE) groundY - 140f else groundY

            e.cooldown -= dt
            if (e.cooldown <= 0f) {
                e.cooldown = if (e.kind == EnemyKind.BOSS_CAPTAIN) 0.9f else 2.0f
                val bVx = if (playerX < e.x) -520f else 520f
                bullets.add(Bullet(e.x + dir * 40f, e.y - 10f, bVx, 0f, if (e.kind == EnemyKind.BOSS_CAPTAIN) 16 else 9, false))
            }

            if (e.hp <= 0) {
                val isBoss = e.kind == EnemyKind.BOSS_CAPTAIN
                explosions.add(Explosion(e.x, e.y, if (isBoss) 220f else 85f))
                vfx.spawnBurst(e.x, e.y, if (isBoss) Color.rgb(60, 180, 255) else Color.rgb(255, 190, 40), count = if (isBoss) 45 else 20, speed = 560f)
                vfx.addShake(if (isBoss) 22f else 10f, if (isBoss) 0.45f else 0.2f)
                pickups.add(Pickup(isHeart = false, x = e.x, y = groundY))
                if (Random.nextFloat() < 0.25f) {
                    pickups.add(Pickup(isHeart = true, x = e.x + 35f, y = groundY))
                }
                eIter.remove()
            }
        }

        for (p in pickups) {
            if (!p.collected && hypot((p.x - playerX).toDouble(), (p.y - playerY).toDouble()) < 75.0) {
                p.collected = true
                if (p.isHeart) {
                    state.pickupHeart()
                    vfx.spawnBurst(p.x, p.y, Color.rgb(245, 50, 90), count = 14, speed = 240f)
                } else {
                    state.coins += 25
                    vfx.spawnBurst(p.x, p.y, Color.rgb(255, 215, 45), count = 14, speed = 240f)
                }
                onStateChanged()
            }
        }
        pickups.removeAll { it.collected }

        val exIter = explosions.iterator()
        while (exIter.hasNext()) {
            val ex = exIter.next()
            ex.life -= dt
            if (ex.life <= 0f) exIter.remove()
        }

        if (remainingToSpawn == 0 && enemies.isEmpty()) {
            state.onLevelCleared(levelConfig)
            onStateChanged()
            if (state.finalBossDefeated && state.currentLevel == LevelGenerator.TOTAL_LEVELS) {
                loadLevel(1)
            } else {
                loadLevel(state.currentLevel)
            }
        }
    }

    private fun spawnEnemy() {
        val kind = if (levelConfig.isFinalBoss) {
            EnemyKind.BOSS_CAPTAIN
        } else {
            when (Random.nextInt(3)) {
                0 -> EnemyKind.GRUNT
                1 -> EnemyKind.DRONE
                else -> EnemyKind.TANK
            }
        }
        val spawnX = width - 90f
        val spawnY = if (kind == EnemyKind.DRONE) groundY - 140f else groundY
        enemies.add(EnemyEntity(kind, spawnX, spawnY, levelConfig.enemyHp, levelConfig.enemyHp))
    }

    private fun tryShoot() {
        val now = System.currentTimeMillis()
        val w = state.equippedWeapon
        if (now - lastShotMs < w.fireCooldownMs) return
        lastShotMs = now

        val dir = if (facingRight) 1f else -1f
        val speed = 920f
        vfx.spawnBurst(playerX + dir * 48f, playerY - 15f, Color.rgb(255, 235, 130), count = 5, speed = 180f)
        when (w) {
            Weapon.SHOTGUN -> {
                for (spread in listOf(-90f, 0f, 90f)) {
                    bullets.add(Bullet(playerX + dir * 45f, playerY - 15f, dir * speed, spread, w.damage, true))
                }
            }
            Weapon.ROCKET -> {
                bullets.add(Bullet(playerX + dir * 45f, playerY - 15f, dir * (speed * 0.75f), 0f, w.damage, true, isRocket = true))
            }
            else -> {
                bullets.add(Bullet(playerX + dir * 45f, playerY - 15f, dir * speed, 0f, w.damage, true))
            }
        }
    }

    fun triggerEmp() {
        if (empCharges <= 0) return
        empCharges--
        vfx.addShake(20f, 0.35f)
        for (e in enemies) {
            e.hp -= 180
            explosions.add(Explosion(e.x, e.y, 120f))
            vfx.spawnBurst(e.x, e.y, Color.rgb(80, 230, 255), count = 24, speed = 500f)
        }
        bullets.removeAll { !it.fromPlayer }
    }

    private fun render() {
        val canvas = holder.lockCanvas() ?: return
        try {
            vfx.drawParallaxBackground(canvas, width, height, groundY, cameraScroll, state.currentLevel)

            canvas.save()
            vfx.applyCameraShake(canvas)

            for (p in pickups) {
                if (p.isHeart) {
                    vfx.drawGlowCircle(canvas, p.x, p.y, 16f, Color.rgb(245, 55, 95), Color.argb(130, 255, 60, 100))
                    EnemyRenderer.drawHeart(canvas, p.x, p.y, 38f)
                } else {
                    vfx.drawGlowCircle(canvas, p.x, p.y, 14f, Color.rgb(255, 215, 45), Color.argb(130, 255, 210, 50))
                    EnemyRenderer.drawCoin(canvas, p.x, p.y, 24f)
                }
            }

            drawShadi(canvas)

            for (e in enemies) {
                EnemyRenderer.drawEnemy(canvas, e.kind, e.x, e.y, 78f, tick)
                val barW = if (e.kind == EnemyKind.BOSS_CAPTAIN) 220f else 80f
                val ratio = (e.hp.toFloat() / e.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                paint.color = Color.DKGRAY
                canvas.drawRect(e.x - barW / 2, e.y - 115f, e.x + barW / 2, e.y - 98f, paint)
                paint.color = Color.RED
                canvas.drawRect(e.x - barW / 2, e.y - 115f, e.x - barW / 2 + barW * ratio, e.y - 98f, paint)
            }

            for (b in bullets) {
                when {
                    b.isRocket -> vfx.drawGlowCircle(canvas, b.x, b.y, 15f, Color.rgb(255, 130, 30), Color.argb(180, 255, 90, 20))
                    b.fromPlayer -> vfx.drawGlowCircle(canvas, b.x, b.y, 8f, Color.rgb(140, 245, 255), Color.argb(160, 40, 200, 255))
                    else -> vfx.drawGlowCircle(canvas, b.x, b.y, 8f, Color.rgb(255, 110, 130), Color.argb(160, 240, 40, 70))
                }
            }

            for (ex in explosions) {
                vfx.drawGlowCircle(canvas, ex.x, ex.y, ex.radius * (1.2f - ex.life) * 0.45f, Color.rgb(255, 220, 120), Color.argb(180, 255, 110, 20))
            }

            vfx.drawParticles(canvas)
            canvas.restore()

            vfx.drawHud(canvas, width, state.hp, state.maxHp, state.coins, state.currentLevel, tick)
            if (levelBannerTimer > 0f) {
                val title = if (levelConfig.isFinalBoss) "الزعيم الأخير! اهزمه لفتح اللعب الحر" else "المرحلة ${state.currentLevel}"
                canvas.drawText(title, width * 0.32f, height * 0.25f, textPaint)
            }

            drawControls(canvas)
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    private fun drawShadi(canvas: Canvas) {
        val sprite = shadiSprite
        if (sprite != null) {
            val targetH = 160f
            val aspect = sprite.width.toFloat() / sprite.height.coerceAtLeast(1)
            val targetW = targetH * aspect
            canvas.save()
            val scaleX = if (facingRight) 1f else -1f
            canvas.scale(scaleX, 1f, playerX, playerY)
            val dst = RectF(playerX - targetW / 2f, playerY - targetH + 45f, playerX + targetW / 2f, playerY + 45f)
            canvas.drawBitmap(sprite, null, dst, paint)
            canvas.restore()
        } else {
            paint.color = when (state.equippedOutfit) {
                Outfit.DOOM_TEE -> Color.rgb(0, 175, 195)
                Outfit.BLUE_CAPTAIN -> Color.rgb(30, 110, 235)
                Outfit.TITAN_ARMOR -> Color.rgb(160, 175, 195)
            }
            canvas.drawRoundRect(RectF(playerX - 35f, playerY - 75f, playerX + 35f, playerY + 45f), 16f, 16f, paint)
            paint.color = Color.rgb(235, 185, 145)
            canvas.drawCircle(playerX, playerY - 102f, 30f, paint)
        }
    }

    private fun drawControls(canvas: Canvas) {
        val h = height.toFloat()
        val w = width.toFloat()
        paint.color = Color.argb(120, 255, 255, 255)
        canvas.drawCircle(130f, h - 140f, 70f, paint)
        canvas.drawCircle(300f, h - 140f, 70f, paint)
        canvas.drawCircle(w - 300f, h - 140f, 70f, paint)
        paint.color = Color.argb(170, 255, 80, 50)
        canvas.drawCircle(w - 130f, h - 140f, 82f, paint)
        paint.color = Color.argb(170, 255, 205, 30)
        canvas.drawRoundRect(RectF(w - 250f, 25f, w - 30f, 95f), 18f, 18f, paint)
        canvas.drawText("المتجر", w - 185f, 70f, Paint(textPaint).apply { color = Color.BLACK; textSize = 30f })
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        val w = width.toFloat()
        val h = height.toFloat()

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (x in (w - 250f)..(w - 30f) && y in 25f..95f) {
                    onOpenShop()
                    return true
                }
                if (hypot((x - 130f).toDouble(), (y - (h - 140f)).toDouble()) < 85) moveLeft = true
                if (hypot((x - 300f).toDouble(), (y - (h - 140f)).toDouble()) < 85) moveRight = true
                if (hypot((x - (w - 300f)).toDouble(), (y - (h - 140f)).toDouble()) < 85 && playerY >= groundY - 2f) {
                    playerVy = -680f
                }
                if (hypot((x - (w - 130f)).toDouble(), (y - (h - 140f)).toDouble()) < 95) fireHeld = true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                moveLeft = false
                moveRight = false
                fireHeld = false
            }
        }
        return true
    }
}
