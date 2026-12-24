package com.booda.shadi

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class GameState {
    PLAYING,
    PAUSED,
    VICTORY,
    GAME_OVER
}

private data class Platform(val rect: RectF)
private data class Spike(val rect: RectF)
private data class Coin(val x: Float, val y: Float, var collected: Boolean = false)

private data class Enemy(
    var x: Float,
    var y: Float,
    val w: Float,
    val h: Float,
    val patrolMinX: Float,
    val patrolMaxX: Float,
    var vx: Float,
    var hp: Int,
    var maxHp: Int,
    val aggroRange: Float,
    val isRanged: Boolean,
    val isBoss: Boolean = false,
    var hitFlash: Int = 0,
    var attackCooldown: Int = 0,
    var facing: Float = -1f
)

private data class Projectile(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val fromPlayer: Boolean,
    val damage: Int,
    var life: Int = 110
)

private data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val color: Int,
    var life: Int
)

private data class SlashEffect(
    var x: Float,
    var y: Float,
    val dir: Float,
    var life: Int
)

class GameView(
    context: Context,
    initialState: GameState,
    private val level: Int = 1,
    private val onScoreChanged: (Int) -> Unit = {},
    private val onLevelComplete: (Int, Int) -> Unit = { _, _ -> },
    private val onGameOver: (Int) -> Unit = {}
) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private var thread: Thread? = null
    @Volatile private var running = false
    private var state: GameState = initialState
    private var finishedNotified = false

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val worldWidth = 4200f
    private val groundY = 760f
    private var cameraX = 0f
    private var shakeFrames = 0

    // Shadi stats
    private var px = 140f
    private var py = groundY - 96f
    private val pw = 64f
    private val ph = 96f
    private var vx = 0f
    private var vy = 0f
    private var facing = 1f
    private var jumpsLeft = 2
    private var hp = 120
    private val maxHp = 120
    private var energy = 100
    private val maxEnergy = 100
    private var invulnFrames = 0
    private var dashFrames = 0
    private var dashCooldown = 0
    private var attackCooldown = 0
    private var rangedCooldown = 0
    private var comboCount = 0
    private var comboTimer = 0
    private var score = 0
    private var animTick = 0f

    // Optional drawable sprites
    private val shadiBmp: Bitmap? = loadDrawableBitmap("shadi_sprite")
    private val enemyBmp: Bitmap? = loadDrawableBitmap("enemy_sprite")
    private val bossBmp: Bitmap? = loadDrawableBitmap("boss_sprite")

    // Entities
    private val platforms = mutableListOf<Platform>()
    private val spikes = mutableListOf<Spike>()
    private val coins = mutableListOf<Coin>()
    private val enemies = mutableListOf<Enemy>()
    private val projectiles = mutableListOf<Projectile>()
    private val particles = mutableListOf<Particle>()
    private val slashes = mutableListOf<SlashEffect>()
    private val goalRect = RectF(worldWidth - 210f, groundY - 210f, worldWidth - 75f, groundY)

    // Controls
    private var moveLeftHeld = false
    private var moveRightHeld = false
    private val leftBtn = RectF()
    private val rightBtn = RectF()
    private val jumpBtn = RectF()
    private val dashBtn = RectF()
    private val meleeBtn = RectF()
    private val rangedBtn = RectF()
    private val pauseBtn = RectF()

    init {
        holder.addCallback(this)
        setupLevel(level)
    }

    private fun loadDrawableBitmap(name: String): Bitmap? {
        val id = resources.getIdentifier(name, "drawable", context.packageName)
        if (id == 0) return null
        return runCatching { BitmapFactory.decodeResource(resources, id) }.getOrNull()
    }

    private fun setupLevel(lvl: Int) {
        platforms.clear()
        spikes.clear()
        coins.clear()
        enemies.clear()
        projectiles.clear()
        particles.clear()
        slashes.clear()

        px = 140f
        py = groundY - ph
        vx = 0f
        vy = 0f
        hp = maxHp
        energy = maxEnergy
        jumpsLeft = 2
        score = 0
        comboCount = 0
        comboTimer = 0
        cameraX = 0f
        shakeFrames = 0
        finishedNotified = false
        state = GameState.PLAYING

        platforms.addAll(
            listOf(
                Platform(RectF(420f, groundY - 155f, 790f, groundY - 120f)),
                Platform(RectF(960f, groundY - 250f, 1360f, groundY - 215f)),
                Platform(RectF(1580f, groundY - 175f, 1980f, groundY - 140f)),
                Platform(RectF(2240f, groundY - 270f, 2660f, groundY - 235f)),
                Platform(RectF(2860f, groundY - 180f, 3260f, groundY - 145f)),
                Platform(RectF(3420f, groundY - 240f, 3760f, groundY - 205f))
            )
        )

        spikes.addAll(
            listOf(
                Spike(RectF(860f, groundY - 28f, 940f, groundY)),
                Spike(RectF(2040f, groundY - 28f, 2130f, groundY)),
                Spike(RectF(3290f, groundY - 28f, 3380f, groundY))
            )
        )

        for (i in 0 until 14) {
            val cx = 300f + i * 260f
            val cy = if (i % 2 == 0) groundY - 290f else groundY - 110f
            coins.add(Coin(cx, cy))
        }

        val scaleHp = 45 + (lvl - 1) * 18
        val spans = listOf(
            520f..840f,
            1050f..1490f,
            1620f..2010f,
            2200f..2650f,
            2740f..3220f,
            3420f..3760f
        )

        spans.forEachIndexed { idx, span ->
            val ranged = idx % 2 == 1
            enemies.add(
                Enemy(
                    x = (span.first + span.last) * 0.5f,
                    y = groundY - 90f,
                    w = 64f,
                    h = 90f,
                    patrolMinX = span.first,
                    patrolMaxX = span.last,
                    vx = if (idx % 2 == 0) 2.5f else -2.5f,
                    hp = scaleHp,
                    maxHp = scaleHp,
                    aggroRange = if (ranged) 430f else 290f,
                    isRanged = ranged
                )
            )
        }

        // Boss at the end of every level
        val bossHp = 200 + lvl * 75
        enemies.add(
            Enemy(
                x = worldWidth - 520f,
                y = groundY - 150f,
                w = 116f,
                h = 150f,
                patrolMinX = worldWidth - 880f,
                patrolMaxX = worldWidth - 260f,
                vx = -2.2f,
                hp = bossHp,
                maxHp = bossHp,
                aggroRange = 640f,
                isRanged = true,
                isBoss = true
            )
        )
    }

    fun resumeGame() {
        if (state == GameState.PAUSED) state = GameState.PLAYING
        if (running) return
        running = true
        thread = Thread(this, "ShadiFinalLoop").also { it.start() }
    }

    fun pauseGame() {
        running = false
        if (state == GameState.PLAYING) state = GameState.PAUSED
        runCatching { thread?.join(300) }
        thread = null
    }

    fun togglePause() {
        state = if (state == GameState.PLAYING) GameState.PAUSED else GameState.PLAYING
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        updateControlLayout(width.toFloat(), height.toFloat())
        resumeGame()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        updateControlLayout(width.toFloat(), height.toFloat())
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        pauseGame()
    }

    private fun updateControlLayout(w: Float, h: Float) {
        val pad = 26f
        val size = min(148f, h * 0.19f)
        val bottomY = h - pad

        leftBtn.set(pad, bottomY - size, pad + size, bottomY)
        rightBtn.set(pad + size + 22f, bottomY - size, pad + size * 2f + 22f, bottomY)

        meleeBtn.set(w - pad - size, bottomY - size, w - pad, bottomY)
        rangedBtn.set(w - pad - size * 2f - 24f, bottomY - size, w - pad - size - 24f, bottomY)
        jumpBtn.set(w - pad - size, bottomY - size * 2f - 22f, w - pad, bottomY - size - 22f)
        dashBtn.set(w - pad - size * 2f - 24f, bottomY - size * 2f - 22f, w - pad - size - 24f, bottomY - size - 22f)

        pauseBtn.set(w - 180f, 24f, w - 28f, 104f)
    }

    override fun run() {
        val frameMs = 16L
        while (running) {
            val t0 = System.currentTimeMillis()
            if (state == GameState.PLAYING) {
                updateSimulation()
            }
            renderFrame()
            val dt = System.currentTimeMillis() - t0
            runCatching { Thread.sleep(max(1L, frameMs - dt)) }
        }
    }

    private fun spawnBurst(x: Float, y: Float, color: Int, count: Int) {
        for (i in 0 until count) {
            val angle = (i.toFloat() / max(1, count)) * 6.28f
            val speed = 3f + (i % 5) * 1.4f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = kotlin.math.cos(angle) * speed,
                    vy = sin(angle) * speed - 2f,
                    color = color,
                    life = 18
                )
            )
        }
    }

    private fun updateSimulation() {
        animTick += 0.28f
        if (shakeFrames > 0) shakeFrames--
        if (invulnFrames > 0) invulnFrames--
        if (dashCooldown > 0) dashCooldown--
        if (attackCooldown > 0) attackCooldown--
        if (rangedCooldown > 0) rangedCooldown--
        if (comboTimer > 0) {
            comboTimer--
            if (comboTimer == 0) comboCount = 0
        }
        energy = min(maxEnergy, energy + 1)

        if (dashFrames > 0) {
            dashFrames--
            vx = facing * 21f
            vy = 0f
        } else {
            val speed = 8.2f
            vx = when {
                moveLeftHeld -> {
                    facing = -1f
                    -speed
                }
                moveRightHeld -> {
                    facing = 1f
                    speed
                }
                else -> vx * 0.72f
            }
            vy += 1.2f
        }

        val prevBottom = py + ph
        px = (px + vx).coerceIn(24f, worldWidth - pw - 24f)
        py += vy

        if (vy >= 0f) {
            for (plat in platforms) {
                val overlapX = px + pw > plat.rect.left + 8f && px < plat.rect.right - 8f
                if (overlapX && prevBottom <= plat.rect.top + 20f && py + ph >= plat.rect.top) {
                    py = plat.rect.top - ph
                    vy = 0f
                    jumpsLeft = 2
                    break
                }
            }
        }

        if (py + ph >= groundY) {
            py = groundY - ph
            vy = 0f
            jumpsLeft = 2
        }

        val playerRect = RectF(px, py, px + pw, py + ph)

        // Spikes
        for (spike in spikes) {
            if (RectF.intersects(playerRect, spike.rect)) {
                damagePlayer(18, if (facing > 0f) -10f else 10f)
            }
        }

        // Coins
        for (c in coins) {
            if (!c.collected) {
                val cRect = RectF(c.x - 24f, c.y - 24f, c.x + 24f, c.y + 24f)
                if (RectF.intersects(playerRect, cRect)) {
                    c.collected = true
                    addScore(50)
                    spawnBurst(c.x, c.y, Color.parseColor("#FACC15"), 6)
                }
            }
        }

        // Enemies AI
        val pCenterX = px + pw * 0.5f
        val pCenterY = py + ph * 0.5f
        val eIter = enemies.iterator()
        while (eIter.hasNext()) {
            val e = eIter.next()
            if (e.hitFlash > 0) e.hitFlash--
            if (e.attackCooldown > 0) e.attackCooldown--

            val eCenterX = e.x + e.w * 0.5f
            val dist = abs(pCenterX - eCenterX)
            val inZone = pCenterX in (e.patrolMinX - 110f)..(e.patrolMaxX + 110f)

            if (dist <= e.aggroRange && (e.isBoss || inZone)) {
                e.facing = if (pCenterX >= eCenterX) 1f else -1f
                if (e.isRanged && e.attackCooldown == 0 && dist > 140f) {
                    val dir = e.facing
                    projectiles.add(
                        Projectile(
                            x = eCenterX + dir * (e.w * 0.5f),
                            y = e.y + e.h * 0.45f,
                            vx = dir * (if (e.isBoss) 10.5f else 8.5f),
                            vy = 0f,
                            fromPlayer = false,
                            damage = if (e.isBoss) 22 else 14
                        )
                    )
                    e.attackCooldown = if (e.isBoss) 55 else 85
                } else {
                    e.x = (e.x + e.facing * (if (e.isBoss) 4.2f else 3.6f)).coerceIn(e.patrolMinX, e.patrolMaxX - e.w)
                }
            } else {
                e.x += e.vx
                if (e.x <= e.patrolMinX) {
                    e.x = e.patrolMinX
                    e.vx = abs(e.vx)
                } else if (e.x + e.w >= e.patrolMaxX) {
                    e.x = e.patrolMaxX - e.w
                    e.vx = -abs(e.vx)
                }
                e.facing = if (e.vx >= 0f) 1f else -1f
            }

            val eRect = RectF(e.x, e.y, e.x + e.w, e.y + e.h)
            if (RectF.intersects(playerRect, eRect) && e.attackCooldown == 0) {
                e.attackCooldown = 48
                damagePlayer(if (e.isBoss) 24 else 14, if (pCenterX < eCenterX) -12f else 12f)
            }
        }

        // Projectiles
        val projIter = projectiles.iterator()
        while (projIter.hasNext()) {
            val pr = projIter.next()
            pr.x += pr.vx
            pr.y += pr.vy
            pr.life--
            if (pr.life <= 0 || pr.x < 0f || pr.x > worldWidth) {
                projIter.remove()
                continue
            }
            val prRect = RectF(pr.x - 16f, pr.y - 12f, pr.x + 16f, pr.y + 12f)
            if (pr.fromPlayer) {
                var hit = false
                val iter = enemies.iterator()
                while (iter.hasNext()) {
                    val e = iter.next()
                    if (RectF.intersects(prRect, RectF(e.x, e.y, e.x + e.w, e.y + e.h))) {
                        damageEnemy(iter, e, pr.damage, if (pr.vx >= 0f) 1f else -1f)
                        hit = true
                        break
                    }
                }
                if (hit) projIter.remove()
            } else if (RectF.intersects(prRect, playerRect)) {
                damagePlayer(pr.damage, if (pr.vx >= 0f) 10f else -10f)
                projIter.remove()
            }
        }

        // Slashes
        val slashIter = slashes.iterator()
        while (slashIter.hasNext()) {
            val s = slashIter.next()
            s.x += s.dir * 16f
            s.life--
            if (s.life <= 0) slashIter.remove()
        }

        // Particles
        val partIter = particles.iterator()
        while (partIter.hasNext()) {
            val pt = partIter.next()
            pt.x += pt.vx
            pt.y += pt.vy
            pt.vy += 0.35f
            pt.life--
            if (pt.life <= 0) partIter.remove()
        }

        // Goal portal (unlocked once boss is defeated)
        val bossAlive = enemies.any { it.isBoss }
        if (!bossAlive && RectF.intersects(playerRect, goalRect) && !finishedNotified) {
            finishedNotified = true
            addScore(300 * level)
            state = GameState.VICTORY
            post { onLevelComplete(level, score) }
        }

        val targetCam = (px - width * 0.34f).coerceIn(0f, max(0f, worldWidth - width))
        cameraX += (targetCam - cameraX) * 0.14f
    }

    private fun damageEnemy(iter: MutableIterator<Enemy>, e: Enemy, dmg: Int, dir: Float) {
        e.hp -= dmg
        e.hitFlash = 8
        e.x = (e.x + dir * (if (e.isBoss) 16f else 44f)).coerceIn(e.patrolMinX, e.patrolMaxX - e.w)
        comboCount++
        comboTimer = 110
        shakeFrames = max(shakeFrames, 5)
        spawnBurst(e.x + e.w * 0.5f, e.y + e.h * 0.5f, Color.parseColor("#F97316"), 8)
        if (e.hp <= 0) {
            addScore((if (e.isBoss) 500 else 120) + comboCount * 15)
            spawnBurst(e.x + e.w * 0.5f, e.y + e.h * 0.5f, Color.parseColor("#EF4444"), 18)
            iter.remove()
        }
    }

    private fun damagePlayer(dmg: Int, knockVx: Float) {
        if (invulnFrames > 0 || dashFrames > 0 || state != GameState.PLAYING) return
        hp = max(0, hp - dmg)
        invulnFrames = 38
        shakeFrames = 10
        vx = knockVx
        vy = -8f
        spawnBurst(px + pw * 0.5f, py + ph * 0.5f, Color.parseColor("#FF8A80"), 12)
        if (hp <= 0 && !finishedNotified) {
            finishedNotified = true
            state = GameState.GAME_OVER
            post { onGameOver(score) }
        }
    }

    private fun addScore(points: Int) {
        score += points
        onScoreChanged(score)
    }

    private fun triggerJump() {
        if (state != GameState.PLAYING) return
        if (jumpsLeft > 0) {
            vy = if (jumpsLeft == 2) -21.5f else -18.5f
            jumpsLeft--
        }
    }

    private fun triggerDash() {
        if (state != GameState.PLAYING || dashCooldown > 0 || energy < 25) return
        energy -= 25
        dashFrames = 10
        dashCooldown = 34
        spawnBurst(px + pw * 0.5f, py + ph * 0.5f, Color.parseColor("#38BDF8"), 10)
    }

    private fun triggerMelee() {
        if (state != GameState.PLAYING || attackCooldown > 0) return
        attackCooldown = 16
        val reachLeft = if (facing > 0f) px + pw * 0.3f else px - 135f
        val hitBox = RectF(reachLeft, py - 12f, reachLeft + 135f + pw * 0.7f, py + ph + 12f)
        slashes.add(SlashEffect(px + pw * 0.5f + facing * 48f, py + ph * 0.5f, facing, 8))

        val iter = enemies.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            if (RectF.intersects(hitBox, RectF(e.x, e.y, e.x + e.w, e.y + e.h))) {
                damageEnemy(iter, e, 30 + min(25, comboCount * 3), facing)
            }
        }
    }

    private fun triggerRanged() {
        if (state != GameState.PLAYING || rangedCooldown > 0 || energy < 20) return
        energy -= 20
        rangedCooldown = 24
        projectiles.add(
            Projectile(
                x = px + pw * 0.5f + facing * 42f,
                y = py + ph * 0.45f,
                vx = facing * 15f,
                vy = 0f,
                fromPlayer = true,
                damage = 22
            )
        )
    }

    private fun renderFrame() {
        val canvas: Canvas = holder.lockCanvas() ?: return
        try {
            val w = canvas.width.toFloat()
            val h = canvas.height.toFloat()
            val scaleY = h / 960f

            // Parallax sky
            val sky = LinearGradient(
                0f, 0f, 0f, h,
                Color.parseColor("#090E1A"),
                Color.parseColor("#1E3A5F"),
                Shader.TileMode.CLAMP
            )
            paint.shader = sky
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null

            // Distant mountains (parallax 0.25)
            paint.color = Color.parseColor("#132238")
            val mOffset = -(cameraX * 0.25f) % 600f
            var mx = mOffset - 600f
            while (mx < w + 600f) {
                canvas.drawRect(mx, h * 0.45f, mx + 260f, groundY * scaleY, paint)
                mx += 340f
            }

            canvas.save()
            val shakeX = if (shakeFrames > 0) ((shakeFrames % 3) - 1) * 9f else 0f
            val shakeY = if (shakeFrames > 0) (((shakeFrames + 1) % 3) - 1) * 7f else 0f
            canvas.scale(1f, scaleY)
            canvas.translate(-cameraX + shakeX, shakeY)

            // Ground
            paint.color = Color.parseColor("#0F172A")
            canvas.drawRect(0f, groundY, worldWidth, 960f, paint)
            paint.color = Color.parseColor("#38BDF8")
            canvas.drawRect(0f, groundY, worldWidth, groundY + 10f, paint)

            // Platforms
            for (plat in platforms) {
                paint.color = Color.parseColor("#334155")
                canvas.drawRoundRect(plat.rect, 12f, 12f, paint)
                paint.color = Color.parseColor("#7DD3FC")
                canvas.drawRect(plat.rect.left, plat.rect.top, plat.rect.right, plat.rect.top + 6f, paint)
            }

            // Spikes
            paint.color = Color.parseColor("#F43F5E")
            for (sp in spikes) {
                canvas.drawRect(sp.rect, paint)
            }

            // Goal portal
            val bossAlive = enemies.any { it.isBoss }
            paint.color = if (bossAlive) Color.parseColor("#475569") else Color.parseColor("#22C55E")
            canvas.drawRoundRect(goalRect, 24f, 24f, paint)

            // Coins
            paint.color = Color.parseColor("#FACC15")
            for (c in coins) {
                if (!c.collected) canvas.drawCircle(c.x, c.y, 18f, paint)
            }

            // Enemies + Boss
            for (e in enemies) {
                paint.color = Color.parseColor("#334155")
                canvas.drawRect(e.patrolMinX, groundY + 15f, e.patrolMaxX, groundY + 21f, paint)

                val rect = RectF(e.x, e.y, e.x + e.w, e.y + e.h)
                val bmp = if (e.isBoss) bossBmp else enemyBmp
                if (bmp != null) {
                    canvas.drawBitmap(bmp, null, rect, paint)
                } else {
                    paint.color = when {
                        e.hitFlash > 0 -> Color.WHITE
                        e.isBoss -> Color.parseColor("#9333EA")
                        e.isRanged -> Color.parseColor("#F97316")
                        else -> Color.parseColor("#EF4444")
                    }
                    canvas.drawRoundRect(rect, 16f, 16f, paint)
                }

                // HP bar
                val ratio = e.hp.toFloat() / max(1, e.maxHp)
                paint.color = Color.parseColor("#1E293B")
                canvas.drawRect(e.x, e.y - 18f, e.x + e.w, e.y - 8f, paint)
                paint.color = if (e.isBoss) Color.parseColor("#E879F9") else Color.RED
                canvas.drawRect(e.x, e.y - 18f, e.x + e.w * ratio, e.y - 8f, paint)
            }

            // Shadi
            val blink = invulnFrames > 0 && (invulnFrames / 3) % 2 == 0
            if (!blink) {
                val bob = if (abs(vx) > 0.6f) sin(animTick).toFloat() * 4f else 0f
                val pRect = RectF(px, py + bob, px + pw, py + ph + bob)
                if (shadiBmp != null) {
                    canvas.drawBitmap(shadiBmp, null, pRect, paint)
                } else {
                    paint.color = Color.parseColor("#38BDF8")
                    canvas.drawRoundRect(pRect, 16f, 16f, paint)
                    paint.color = Color.WHITE
                    val eyeX = if (facing > 0f) px + pw - 22f else px + 8f
                    canvas.drawRect(eyeX, py + 22f + bob, eyeX + 14f, py + 34f + bob, paint)
                }
            }

            // Projectiles
            for (pr in projectiles) {
                paint.color = if (pr.fromPlayer) Color.parseColor("#38BDF8") else Color.parseColor("#FB7185")
                canvas.drawOval(RectF(pr.x - 18f, pr.y - 10f, pr.x + 18f, pr.y + 10f), paint)
            }

            // Slashes
            paint.color = Color.parseColor("#BAE6FD")
            for (s in slashes) {
                canvas.drawOval(RectF(s.x - 52f, s.y - 30f, s.x + 52f, s.y + 30f), paint)
            }

            // Particles
            for (pt in particles) {
                paint.color = pt.color
                canvas.drawCircle(pt.x, pt.y, 7f, paint)
            }

            canvas.restore()

            // HUD
            textPaint.color = Color.WHITE
            textPaint.textSize = 34f
            val statusLabel = if (bossAlive) "اهزم الزعيم لفتح البوابة" else "ادخل البوابة الخضراء!"
            canvas.drawText("مرحلة $level | نقاط $score | $statusLabel", 28f, 62f, textPaint)

            if (comboCount > 1) {
                textPaint.color = Color.parseColor("#FACC15")
                canvas.drawText("COMBO x$comboCount", 28f, 152f, textPaint)
            }

            // HP & Energy bars
            paint.color = Color.parseColor("#334155")
            canvas.drawRect(28f, 80f, 348f, 108f, paint)
            paint.color = Color.parseColor("#22C55E")
            canvas.drawRect(28f, 80f, 28f + 320f * (hp.toFloat() / maxHp), 108f, paint)

            paint.color = Color.parseColor("#1E293B")
            canvas.drawRect(28f, 114f, 268f, 132f, paint)
            paint.color = Color.parseColor("#0EA5E9")
            canvas.drawRect(28f, 114f, 28f + 240f * (energy.toFloat() / maxEnergy), 132f, paint)

            // Touch buttons
            drawPad(canvas, leftBtn, "◀", if (moveLeftHeld) "#475569" else "#1E293B")
            drawPad(canvas, rightBtn, "▶", if (moveRightHeld) "#475569" else "#1E293B")
            drawPad(canvas, jumpBtn, "نط", "#0284C7")
            drawPad(canvas, dashBtn, "داش", "#0D9488")
            drawPad(canvas, meleeBtn, "ضربة", "#DC2626")
            drawPad(canvas, rangedBtn, "طاقة", "#7C3AED")
            drawPad(canvas, pauseBtn, if (state == GameState.PAUSED) "متابعة" else "إيقاف", "#334155")
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    private fun drawPad(canvas: Canvas, rect: RectF, label: String, colorHex: String) {
        paint.color = Color.parseColor(colorHex)
        paint.alpha = 190
        canvas.drawRoundRect(rect, 26f, 26f, paint)
        paint.alpha = 255

        textPaint.color = Color.WHITE
        textPaint.textSize = 34f
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(label, rect.centerX(), rect.centerY() + 12f, textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val idx = event.actionIndex
        val x = event.getX(idx)
        val y = event.getY(idx)

        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                when {
                    pauseBtn.contains(x, y) -> togglePause()
                    leftBtn.contains(x, y) -> moveLeftHeld = true
                    rightBtn.contains(x, y) -> moveRightHeld = true
                    jumpBtn.contains(x, y) -> triggerJump()
                    dashBtn.contains(x, y) -> triggerDash()
                    meleeBtn.contains(x, y) -> triggerMelee()
                    rangedBtn.contains(x, y) -> triggerRanged()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                recomputeDirs(event, idx)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                recomputeDirs(event, -1)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun recomputeDirs(event: MotionEvent, ignoreIdx: Int) {
        var left = false
        var right = false
        for (i in 0 until event.pointerCount) {
            if (i == ignoreIdx && (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_POINTER_UP)) {
                continue
            }
            val tx = event.getX(i)
            val ty = event.getY(i)
            if (leftBtn.contains(tx, ty)) left = true
            if (rightBtn.contains(tx, ty)) right = true
        }
        moveLeftHeld = left
        moveRightHeld = right
    }
}
