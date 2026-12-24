package com.booda.shadi

import kotlin.math.min
import kotlin.random.Random

enum class Weapon(val title: String, val price: Int, val damage: Int, val fireCooldownMs: Long) {
    PISTOL("مسدس شادي", 0, 20, 260),
    SHOTGUN("شوتجن", 500, 45, 550),
    PLASMA("بلازما", 1400, 65, 180),
    ROCKET("قاذف دمار", 3000, 140, 850)
}

enum class Outfit(val title: String, val price: Int, val bonusArmor: Int) {
    DOOM_TEE("تشيرت شادي", 0, 0),
    BLUE_CAPTAIN("بدلة الكابتن الزرقاء", 800, 15),
    TITAN_ARMOR("درع التيتانيوم", 2200, 35)
}

data class LevelConfig(
    val levelNumber: Int,
    val enemyCount: Int,
    val enemyHp: Int,
    val coinReward: Int,
    val isFinalBoss: Boolean,
    val targetDurationSec: Int = 300
)

class GameState(
    var coins: Int = 0,
    var hp: Int = 100,
    val maxHp: Int = 100,
    var currentLevel: Int = 1,
    var unlockedLevel: Int = 1,
    var finalBossDefeated: Boolean = false,
    var equippedWeapon: Weapon = Weapon.PISTOL,
    var equippedOutfit: Outfit = Outfit.DOOM_TEE,
    val ownedWeapons: MutableSet<Weapon> = mutableSetOf(Weapon.PISTOL),
    val ownedOutfits: MutableSet<Outfit> = mutableSetOf(Outfit.DOOM_TEE)
) {
    fun pickupHeart() {
        hp = min(maxHp, hp + 25)
    }

    fun takeDamage(rawDamage: Int) {
        val mitigated = (rawDamage - equippedOutfit.bonusArmor / 3).coerceAtLeast(1)
        hp = (hp - mitigated).coerceAtLeast(0)
    }

    fun buyWeapon(weapon: Weapon): Boolean {
        if (weapon in ownedWeapons) {
            equippedWeapon = weapon
            return true
        }
        if (coins >= weapon.price) {
            coins -= weapon.price
            ownedWeapons.add(weapon)
            equippedWeapon = weapon
            return true
        }
        return false
    }

    fun buyOutfit(outfit: Outfit): Boolean {
        if (outfit in ownedOutfits) {
            equippedOutfit = outfit
            return true
        }
        if (coins >= outfit.price) {
            coins -= outfit.price
            ownedOutfits.add(outfit)
            equippedOutfit = outfit
            return true
        }
        return false
    }

    fun onLevelCleared(config: LevelConfig) {
        coins += config.coinReward
        if (config.isFinalBoss) {
            finalBossDefeated = true
        }
        if (currentLevel < 700) {
            currentLevel++
            unlockedLevel = maxOf(unlockedLevel, currentLevel)
        }
    }
}

object LevelGenerator {
    const val TOTAL_LEVELS = 700

    fun generate(level: Int): LevelConfig {
        val clamped = level.coerceIn(1, TOTAL_LEVELS)
        val rng = Random(clamped * 7919)
        val isFinalBoss = clamped == TOTAL_LEVELS
        val waveScale = 1 + (clamped / 15)
        val enemyCount = if (isFinalBoss) 1 else (8 + rng.nextInt(5, 12) + waveScale).coerceAtMost(80)
        val enemyHp = if (isFinalBoss) 6500 else (40 + clamped * 6 + rng.nextInt(0, 25))
        val coinReward = if (isFinalBoss) 5000 else (60 + clamped * 3)
        return LevelConfig(
            levelNumber = clamped,
            enemyCount = enemyCount,
            enemyHp = enemyHp,
            coinReward = coinReward,
            isFinalBoss = isFinalBoss
        )
    }
}
