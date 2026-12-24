package com.booda.shadi

import android.app.AlertDialog
import android.os.Bundle
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var state: GameState
    private lateinit var gameView: GameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = loadState()

        val root = FrameLayout(this)
        gameView = GameView(
            context = this,
            state = state,
            onStateChanged = { saveState() },
            onOpenShop = { runOnUiThread { showShopDialog() } }
        )
        root.addView(gameView)
        setContentView(root)
    }

    private fun showShopDialog() {
        val items = mutableListOf<String>()
        val actions = mutableListOf<() -> Unit>()

        for (w in Weapon.entries) {
            val tag = if (w in state.ownedWeapons) "تجهيز" else "${w.price} كوينز"
            items.add("سلاح: ${w.title} ($tag)")
            actions.add {
                state.buyWeapon(w)
                saveState()
            }
        }
        for (o in Outfit.entries) {
            val tag = if (o in state.ownedOutfits) "تجهيز" else "${o.price} كوينز"
            items.add("لبس: ${o.title} ($tag)")
            actions.add {
                state.buyOutfit(o)
                saveState()
            }
        }
        items.add("موجة صدمة EMP (فوري)")
        actions.add { gameView.triggerEmp() }

        AlertDialog.Builder(this)
            .setTitle("متجر شادي | الكوينز: ${state.coins}")
            .setItems(items.toTypedArray()) { _, which -> actions[which]() }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun saveState() {
        getSharedPreferences("shadi_save", MODE_PRIVATE).edit()
            .putInt("coins", state.coins)
            .putInt("hp", state.hp)
            .putInt("currentLevel", state.currentLevel)
            .putInt("unlockedLevel", state.unlockedLevel)
            .putBoolean("finalBossDefeated", state.finalBossDefeated)
            .putString("weapon", state.equippedWeapon.name)
            .putString("outfit", state.equippedOutfit.name)
            .putStringSet("ownedWeapons", state.ownedWeapons.map { it.name }.toSet())
            .putStringSet("ownedOutfits", state.ownedOutfits.map { it.name }.toSet())
            .apply()
    }

    private fun loadState(): GameState {
        val prefs = getSharedPreferences("shadi_save", MODE_PRIVATE)
        val weapon = runCatching { Weapon.valueOf(prefs.getString("weapon", "PISTOL")!!) }.getOrDefault(Weapon.PISTOL)
        val outfit = runCatching { Outfit.valueOf(prefs.getString("outfit", "DOOM_TEE")!!) }.getOrDefault(Outfit.DOOM_TEE)
        val ownedW = prefs.getStringSet("ownedWeapons", setOf("PISTOL"))!!
            .mapNotNull { runCatching { Weapon.valueOf(it) }.getOrNull() }.toMutableSet()
        val ownedO = prefs.getStringSet("ownedOutfits", setOf("DOOM_TEE"))!!
            .mapNotNull { runCatching { Outfit.valueOf(it) }.getOrNull() }.toMutableSet()

        return GameState(
            coins = prefs.getInt("coins", 0),
            hp = prefs.getInt("hp", 100),
            currentLevel = prefs.getInt("currentLevel", 1),
            unlockedLevel = prefs.getInt("unlockedLevel", 1),
            finalBossDefeated = prefs.getBoolean("finalBossDefeated", false),
            equippedWeapon = weapon,
            equippedOutfit = outfit,
            ownedWeapons = ownedW,
            ownedOutfits = ownedO
        )
    }
}
cat << 'EOF' > app/src/main/java/com/booda/shadi/MainActivity.kt
package com.booda.shadi

import android.app.AlertDialog
import android.os.Bundle
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var state: GameState
    private lateinit var gameView: GameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = loadState()

        val root = FrameLayout(this)
        gameView = GameView(
            context = this,
            state = state,
            onStateChanged = { saveState() },
            onOpenShop = { runOnUiThread { showShopDialog() } }
        )
        root.addView(gameView)
        setContentView(root)
    }

    private fun showShopDialog() {
        val items = mutableListOf<String>()
        val actions = mutableListOf<() -> Unit>()

        for (w in Weapon.entries) {
            val tag = if (w in state.ownedWeapons) "تجهيز" else "${w.price} كوينز"
            items.add("سلاح: ${w.title} ($tag)")
            actions.add {
                state.buyWeapon(w)
                saveState()
            }
        }
        for (o in Outfit.entries) {
            val tag = if (o in state.ownedOutfits) "تجهيز" else "${o.price} كوينز"
            items.add("لبس: ${o.title} ($tag)")
            actions.add {
                state.buyOutfit(o)
                saveState()
            }
        }
        items.add("موجة صدمة EMP (فوري)")
        actions.add { gameView.triggerEmp() }

        AlertDialog.Builder(this)
            .setTitle("متجر شادي | الكوينز: ${state.coins}")
            .setItems(items.toTypedArray()) { _, which -> actions[which]() }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun saveState() {
        getSharedPreferences("shadi_save", MODE_PRIVATE).edit()
            .putInt("coins", state.coins)
            .putInt("hp", state.hp)
            .putInt("currentLevel", state.currentLevel)
            .putInt("unlockedLevel", state.unlockedLevel)
            .putBoolean("finalBossDefeated", state.finalBossDefeated)
            .putString("weapon", state.equippedWeapon.name)
            .putString("outfit", state.equippedOutfit.name)
            .putStringSet("ownedWeapons", state.ownedWeapons.map { it.name }.toSet())
            .putStringSet("ownedOutfits", state.ownedOutfits.map { it.name }.toSet())
            .apply()
    }

    private fun loadState(): GameState {
        val prefs = getSharedPreferences("shadi_save", MODE_PRIVATE)
        val weapon = runCatching { Weapon.valueOf(prefs.getString("weapon", "PISTOL")!!) }.getOrDefault(Weapon.PISTOL)
        val outfit = runCatching { Outfit.valueOf(prefs.getString("outfit", "DOOM_TEE")!!) }.getOrDefault(Outfit.DOOM_TEE)
        val ownedW = prefs.getStringSet("ownedWeapons", setOf("PISTOL"))!!
            .mapNotNull { runCatching { Weapon.valueOf(it) }.getOrNull() }.toMutableSet()
        val ownedO = prefs.getStringSet("ownedOutfits", setOf("DOOM_TEE"))!!
            .mapNotNull { runCatching { Outfit.valueOf(it) }.getOrNull() }.toMutableSet()

        return GameState(
            coins = prefs.getInt("coins", 0),
            hp = prefs.getInt("hp", 100),
            currentLevel = prefs.getInt("currentLevel", 1),
            unlockedLevel = prefs.getInt("unlockedLevel", 1),
            finalBossDefeated = prefs.getBoolean("finalBossDefeated", false),
            equippedWeapon = weapon,
            equippedOutfit = outfit,
            ownedWeapons = ownedW,
            ownedOutfits = ownedO
        )
    }
}
