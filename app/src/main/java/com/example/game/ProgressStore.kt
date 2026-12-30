package com.example.game

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ironboundDataStore by preferencesDataStore(name = "ironbound_progress")

class ProgressStore(private val context: Context) {
    private object Keys {
        val HIGHEST_TIER = intPreferencesKey("highest_unlocked_tier")
        val HIGHEST_LEVEL_REACHED = intPreferencesKey("highest_level_reached")
        val BEST_LEVEL_CLEARED = intPreferencesKey("best_level_cleared")
        val BEST_STREAK = intPreferencesKey("best_streak")
        val TOTAL_VICTORIES = intPreferencesKey("total_victories")
        val TOTAL_GAP_CRITS = intPreferencesKey("total_gap_crits")
        val GOLD = intPreferencesKey("gold_coins")
        val OWNED_WEAPONS = stringSetPreferencesKey("owned_weapons")
        val SELECTED_WEAPON = stringPreferencesKey("selected_weapon")
        val SELECTED_TIER = stringPreferencesKey("selected_player_tier")
        val SELECTED_HELMET = stringPreferencesKey("selected_helmet")
        val SELECTED_CHESTPLATE = stringPreferencesKey("selected_chestplate")
        val SELECTED_LEGGINGS = stringPreferencesKey("selected_leggings")
        val SELECTED_FOOTINGS = stringPreferencesKey("selected_footings")
        val MUTED = booleanPreferencesKey("muted")
        val GORE_QUALITY = stringPreferencesKey("gore_quality")
        val EFFECTS_QUALITY = stringPreferencesKey("effects_quality")
        val DETAILS_QUALITY = stringPreferencesKey("details_quality")
        val UI_SCALE = floatPreferencesKey("ui_scale")
        val MASTER_VOLUME = floatPreferencesKey("master_volume")
        val VOCALS_ENABLED = booleanPreferencesKey("vocals_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SCREEN_SHAKE = floatPreferencesKey("screen_shake")
        val HIT_STOP_ENABLED = booleanPreferencesKey("hit_stop_enabled")
        val BLADE_SENSITIVITY = floatPreferencesKey("blade_sensitivity")
        val LEFT_HANDED_CONTROLS = booleanPreferencesKey("left_handed_controls")
        val SHOW_CONTROL_HINTS = booleanPreferencesKey("show_control_hints")
        val SHOW_COMBAT_CALLOUTS = booleanPreferencesKey("show_combat_callouts")
        val PERFORMANCE_ENHANCER = booleanPreferencesKey("performance_enhancer")
        val LOCAL_TWO_PLAYER = booleanPreferencesKey("local_two_player")
        val LOCAL_P1_NAME = stringPreferencesKey("local_p1_name")
        val LOCAL_P2_NAME = stringPreferencesKey("local_p2_name")
        val LOCAL_P1_TIER = stringPreferencesKey("local_p1_tier")
        val LOCAL_P1_WEAPON = stringPreferencesKey("local_p1_weapon")
        val LOCAL_P2_TIER = stringPreferencesKey("local_p2_tier")
        val LOCAL_P2_WEAPON = stringPreferencesKey("local_p2_weapon")
        val LOCAL_P1_HELMET = stringPreferencesKey("local_p1_helmet")
        val LOCAL_P1_CHEST = stringPreferencesKey("local_p1_chest")
        val LOCAL_P1_LEGS = stringPreferencesKey("local_p1_legs")
        val LOCAL_P1_FEET = stringPreferencesKey("local_p1_feet")
        val LOCAL_P2_HELMET = stringPreferencesKey("local_p2_helmet")
        val LOCAL_P2_CHEST = stringPreferencesKey("local_p2_chest")
        val LOCAL_P2_LEGS = stringPreferencesKey("local_p2_legs")
        val LOCAL_P2_FEET = stringPreferencesKey("local_p2_feet")
        val UPGRADE_ARMOR = intPreferencesKey("upgrade_armor")
        val UPGRADE_WEAPON_DAMAGE = intPreferencesKey("upgrade_weapon_damage")
        val UPGRADE_HEALING = intPreferencesKey("upgrade_healing")
        val UPGRADE_HASTE = intPreferencesKey("upgrade_haste")
        val UPGRADE_CRIT = intPreferencesKey("upgrade_crit")
        val UPGRADE_STAMINA = intPreferencesKey("upgrade_stamina")
        val UPGRADE_PARRY = intPreferencesKey("upgrade_parry")
        val UPGRADE_SHIELD = intPreferencesKey("upgrade_shield")
        val UPGRADE_GOLD_FIND = intPreferencesKey("upgrade_gold_find")
        val UPGRADE_LIFESTEAL = intPreferencesKey("upgrade_lifesteal")
    }

    val localSetupFlow: Flow<GameViewModel.LocalBoutSetup> = context.ironboundDataStore.data.map { prefs ->
        val twoPlayer = prefs[Keys.LOCAL_TWO_PLAYER] ?: true
        val p1Tier = ArmorTier.entries.find { it.name == prefs[Keys.LOCAL_P1_TIER] } ?: ArmorTier.PEASANT
        val p1Weapon = WeaponType.entries.find { it.name == prefs[Keys.LOCAL_P1_WEAPON] } ?: WeaponType.LONGSWORD
        val p2Tier = ArmorTier.entries.find { it.name == prefs[Keys.LOCAL_P2_TIER] } ?: ArmorTier.SOLDIER
        val p2Weapon = WeaponType.entries.find { it.name == prefs[Keys.LOCAL_P2_WEAPON] } ?: WeaponType.HALBERD
        val p1Default = ArmorLoadout.fromTier(p1Tier)
        val p2Default = ArmorLoadout.fromTier(p2Tier)
        val p1Loadout = ArmorLoadout(
            helmet = HelmetPiece.entries.find { it.name == prefs[Keys.LOCAL_P1_HELMET] } ?: p1Default.helmet,
            chestplate = ChestplatePiece.entries.find { it.name == prefs[Keys.LOCAL_P1_CHEST] } ?: p1Default.chestplate,
            leggings = LeggingsPiece.entries.find { it.name == prefs[Keys.LOCAL_P1_LEGS] } ?: p1Default.leggings,
            footings = FootingsPiece.entries.find { it.name == prefs[Keys.LOCAL_P1_FEET] } ?: p1Default.footings,
        )
        val p2Loadout = ArmorLoadout(
            helmet = HelmetPiece.entries.find { it.name == prefs[Keys.LOCAL_P2_HELMET] } ?: p2Default.helmet,
            chestplate = ChestplatePiece.entries.find { it.name == prefs[Keys.LOCAL_P2_CHEST] } ?: p2Default.chestplate,
            leggings = LeggingsPiece.entries.find { it.name == prefs[Keys.LOCAL_P2_LEGS] } ?: p2Default.leggings,
            footings = FootingsPiece.entries.find { it.name == prefs[Keys.LOCAL_P2_FEET] } ?: p2Default.footings,
        )
        GameViewModel.LocalBoutSetup(
            p1Name = prefs[Keys.LOCAL_P1_NAME] ?: "PLAYER 1",
            p1Tier = p1Tier,
            p1Weapon = p1Weapon,
            p2Name = prefs[Keys.LOCAL_P2_NAME] ?: if (twoPlayer) "PLAYER 2" else "AI KNIGHT",
            p2Tier = p2Tier,
            p2Weapon = p2Weapon,
            twoPlayer = twoPlayer,
            p1Loadout = p1Loadout,
            p2Loadout = p2Loadout,
        )
    }

    val progressFlow: Flow<ProgressState> = context.ironboundDataStore.data.map { prefs ->
        val savedOwned = (prefs[Keys.OWNED_WEAPONS] ?: emptySet()) + WeaponType.LONGSWORD.name
        val weaponName = prefs[Keys.SELECTED_WEAPON]
        val parsedWeapon = WeaponType.entries.find { it.name == weaponName } ?: WeaponType.LONGSWORD
        val safeSelectedWeapon = if (savedOwned.contains(parsedWeapon.name)) parsedWeapon else WeaponType.LONGSWORD

        val tierName = prefs[Keys.SELECTED_TIER]
        val selectedTier = ArmorTier.entries.find { it.name == tierName } ?: ArmorTier.PEASANT
        val defaultLoadout = ArmorLoadout.fromTier(selectedTier)
        val maxTier = (prefs[Keys.HIGHEST_TIER] ?: 0).coerceIn(0, ArmorTier.entries.lastIndex)
        val savedHighestLevel = (prefs[Keys.HIGHEST_LEVEL_REACHED] ?: (maxTier + 1)).coerceAtLeast(1)
        val savedBestCleared = (prefs[Keys.BEST_LEVEL_CLEARED] ?: maxTier).coerceAtLeast(0)
        ProgressState(
            highestUnlockedTier = maxTier,
            highestLevelReached = savedHighestLevel,
            bestLevelCleared = savedBestCleared,
            bestStreak = prefs[Keys.BEST_STREAK] ?: 0,
            totalVictories = prefs[Keys.TOTAL_VICTORIES] ?: 0,
            totalGapCrits = prefs[Keys.TOTAL_GAP_CRITS] ?: 0,
            gold = (prefs[Keys.GOLD] ?: 120).coerceAtLeast(0),
            ownedWeapons = savedOwned,
            selectedWeapon = safeSelectedWeapon,
            selectedPlayerTier = selectedTier,
            selectedHelmet = HelmetPiece.entries.find { it.name == prefs[Keys.SELECTED_HELMET] } ?: defaultLoadout.helmet,
            selectedChestplate = ChestplatePiece.entries.find { it.name == prefs[Keys.SELECTED_CHESTPLATE] } ?: defaultLoadout.chestplate,
            selectedLeggings = LeggingsPiece.entries.find { it.name == prefs[Keys.SELECTED_LEGGINGS] } ?: defaultLoadout.leggings,
            selectedFootings = FootingsPiece.entries.find { it.name == prefs[Keys.SELECTED_FOOTINGS] } ?: defaultLoadout.footings,
            muted = prefs[Keys.MUTED] ?: false,
            goreQuality = QualityLevel.entries.find { it.name == prefs[Keys.GORE_QUALITY] } ?: QualityLevel.HIGH,
            effectsQuality = QualityLevel.entries.find { it.name == prefs[Keys.EFFECTS_QUALITY] } ?: QualityLevel.HIGH,
            detailsQuality = QualityLevel.entries.find { it.name == prefs[Keys.DETAILS_QUALITY] } ?: QualityLevel.HIGH,
            uiScale = (prefs[Keys.UI_SCALE] ?: 0.75f).coerceIn(0.25f, 2.0f),
            masterVolume = (prefs[Keys.MASTER_VOLUME] ?: 1.0f).coerceIn(0f, 1.0f),
            vocalsEnabled = prefs[Keys.VOCALS_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            screenShake = (prefs[Keys.SCREEN_SHAKE] ?: 1.0f).coerceIn(0f, 1.5f),
            hitStopEnabled = prefs[Keys.HIT_STOP_ENABLED] ?: true,
            bladeSensitivity = (prefs[Keys.BLADE_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 2.0f),
            leftHandedControls = prefs[Keys.LEFT_HANDED_CONTROLS] ?: false,
            showControlHints = prefs[Keys.SHOW_CONTROL_HINTS] ?: true,
            showCombatCallouts = prefs[Keys.SHOW_COMBAT_CALLOUTS] ?: true,
            performanceEnhancer = prefs[Keys.PERFORMANCE_ENHANCER] ?: false,
            upgradeArmor = (prefs[Keys.UPGRADE_ARMOR] ?: 1).coerceIn(1, 50),
            upgradeWeaponDamage = (prefs[Keys.UPGRADE_WEAPON_DAMAGE] ?: 1).coerceIn(1, 35),
            upgradeHealing = (prefs[Keys.UPGRADE_HEALING] ?: 0).coerceIn(0, 5),
            upgradeHaste = (prefs[Keys.UPGRADE_HASTE] ?: 1).coerceIn(1, 5),
            upgradeCrit = (prefs[Keys.UPGRADE_CRIT] ?: 1).coerceIn(1, 25),
            upgradeStamina = (prefs[Keys.UPGRADE_STAMINA] ?: 1).coerceIn(1, 20),
            upgradeParry = (prefs[Keys.UPGRADE_PARRY] ?: 1).coerceIn(1, 15),
            upgradeShield = (prefs[Keys.UPGRADE_SHIELD] ?: 0).coerceIn(0, 15),
            upgradeGoldFind = (prefs[Keys.UPGRADE_GOLD_FIND] ?: 1).coerceIn(1, 10),
            upgradeLifesteal = (prefs[Keys.UPGRADE_LIFESTEAL] ?: 0).coerceIn(0, 10),
        )
    }

    suspend fun upgradeSkill(keyName: String, cost: Int, maxLevel: Int): Boolean {
        var success = false
        context.ironboundDataStore.edit { prefs ->
            val prefKey = when (keyName) {
                "armor" -> Keys.UPGRADE_ARMOR
                "weapon_damage" -> Keys.UPGRADE_WEAPON_DAMAGE
                "healing" -> Keys.UPGRADE_HEALING
                "haste" -> Keys.UPGRADE_HASTE
                "crit" -> Keys.UPGRADE_CRIT
                "stamina" -> Keys.UPGRADE_STAMINA
                "parry" -> Keys.UPGRADE_PARRY
                "shield" -> Keys.UPGRADE_SHIELD
                "gold_find" -> Keys.UPGRADE_GOLD_FIND
                "lifesteal" -> Keys.UPGRADE_LIFESTEAL
                else -> return@edit
            }
            val defaultVal = if (keyName == "healing" || keyName == "shield" || keyName == "lifesteal") 0 else 1
            val currentLevel = (prefs[prefKey] ?: defaultVal).coerceIn(0, maxLevel)
            if (currentLevel >= maxLevel) return@edit
            val gold = (prefs[Keys.GOLD] ?: 120).coerceAtLeast(0)
            if (gold >= cost) {
                prefs[Keys.GOLD] = gold - cost
                prefs[prefKey] = currentLevel + 1
                success = true
            }
        }
        return success
    }

    suspend fun recordVictory(levelCleared: Int, streak: Int, gapCritsEarned: Int, goldEarned: Int) {
        context.ironboundDataStore.edit { prefs ->
            val currentMaxTier = prefs[Keys.HIGHEST_TIER] ?: 0
            val nextUnlock = levelCleared.coerceIn(0, ArmorTier.entries.lastIndex)
            if (nextUnlock > currentMaxTier) {
                prefs[Keys.HIGHEST_TIER] = nextUnlock
            }
            val currentBestCleared = prefs[Keys.BEST_LEVEL_CLEARED] ?: 0
            if (levelCleared > currentBestCleared) {
                prefs[Keys.BEST_LEVEL_CLEARED] = levelCleared
            }
            val currentHighestReached = prefs[Keys.HIGHEST_LEVEL_REACHED] ?: 1
            val nextLevel = levelCleared + 1
            if (nextLevel > currentHighestReached) {
                prefs[Keys.HIGHEST_LEVEL_REACHED] = nextLevel
            }
            val currentBestStreak = prefs[Keys.BEST_STREAK] ?: 0
            if (streak > currentBestStreak) {
                prefs[Keys.BEST_STREAK] = streak
            }
            prefs[Keys.TOTAL_VICTORIES] = (prefs[Keys.TOTAL_VICTORIES] ?: 0) + 1
            prefs[Keys.TOTAL_GAP_CRITS] = (prefs[Keys.TOTAL_GAP_CRITS] ?: 0) + gapCritsEarned
            prefs[Keys.GOLD] = (prefs[Keys.GOLD] ?: 120) + goldEarned.coerceAtLeast(0)
        }
    }

    suspend fun purchaseWeapon(weapon: WeaponType): Boolean {
        var bought = false
        context.ironboundDataStore.edit { prefs ->
            val owned = (prefs[Keys.OWNED_WEAPONS] ?: emptySet()) + WeaponType.LONGSWORD.name
            if (owned.contains(weapon.name)) {
                prefs[Keys.SELECTED_WEAPON] = weapon.name
                bought = true
                return@edit
            }
            val currentGold = (prefs[Keys.GOLD] ?: 120).coerceAtLeast(0)
            if (currentGold >= weapon.priceGold) {
                prefs[Keys.GOLD] = currentGold - weapon.priceGold
                prefs[Keys.OWNED_WEAPONS] = owned + weapon.name
                prefs[Keys.SELECTED_WEAPON] = weapon.name
                bought = true
            }
        }
        return bought
    }

    suspend fun addGold(amount: Int) {
        context.ironboundDataStore.edit { prefs ->
            val cur = (prefs[Keys.GOLD] ?: 120).coerceAtLeast(0)
            prefs[Keys.GOLD] = (cur + amount).coerceIn(0, 999_999)
        }
    }

    suspend fun setGold(amount: Int) {
        context.ironboundDataStore.edit { prefs ->
            prefs[Keys.GOLD] = amount.coerceIn(0, 999_999)
        }
    }

    suspend fun unlockAllWeapons() {
        context.ironboundDataStore.edit { prefs ->
            prefs[Keys.OWNED_WEAPONS] = WeaponType.entries.map { it.name }.toSet()
        }
    }

    suspend fun unlockWeapons(weaponNames: Set<String>) {
        context.ironboundDataStore.edit { prefs ->
            val current = (prefs[Keys.OWNED_WEAPONS] ?: emptySet()) + WeaponType.LONGSWORD.name
            prefs[Keys.OWNED_WEAPONS] = current + weaponNames
        }
    }

    suspend fun skipLevels(delta: Int) {
        context.ironboundDataStore.edit { prefs ->
            val cur = (prefs[Keys.HIGHEST_LEVEL_REACHED] ?: 1).coerceAtLeast(1)
            val next = (cur + delta).coerceAtLeast(1)
            prefs[Keys.HIGHEST_LEVEL_REACHED] = next
            val curBest = prefs[Keys.BEST_LEVEL_CLEARED] ?: 0
            if (next - 1 > curBest) prefs[Keys.BEST_LEVEL_CLEARED] = next - 1
            val tierUnlock = (next - 1).coerceIn(0, ArmorTier.entries.lastIndex)
            if (tierUnlock > (prefs[Keys.HIGHEST_TIER] ?: 0)) {
                prefs[Keys.HIGHEST_TIER] = tierUnlock
            }
        }
    }

    suspend fun setLevel(level: Int) {
        context.ironboundDataStore.edit { prefs ->
            val target = level.coerceAtLeast(1)
            prefs[Keys.HIGHEST_LEVEL_REACHED] = target
            val curBest = prefs[Keys.BEST_LEVEL_CLEARED] ?: 0
            if (target - 1 > curBest) prefs[Keys.BEST_LEVEL_CLEARED] = target - 1
            val tierUnlock = (target - 1).coerceIn(0, ArmorTier.entries.lastIndex)
            if (tierUnlock > (prefs[Keys.HIGHEST_TIER] ?: 0)) {
                prefs[Keys.HIGHEST_TIER] = tierUnlock
            }
        }
    }

    suspend fun resetToLevelOne() {
        context.ironboundDataStore.edit { prefs ->
            prefs[Keys.HIGHEST_LEVEL_REACHED] = 1
            prefs[Keys.BEST_LEVEL_CLEARED] = 0
            prefs[Keys.HIGHEST_TIER] = 0
        }
    }

    suspend fun setSelectedWeapon(weapon: WeaponType) {
        context.ironboundDataStore.edit { prefs ->
            val owned = (prefs[Keys.OWNED_WEAPONS] ?: emptySet()) + WeaponType.LONGSWORD.name
            if (owned.contains(weapon.name)) {
                prefs[Keys.SELECTED_WEAPON] = weapon.name
            }
        }
    }

    suspend fun setSelectedPlayerTier(tier: ArmorTier) {
        val loadout = ArmorLoadout.fromTier(tier)
        context.ironboundDataStore.edit {
            it[Keys.SELECTED_TIER] = tier.name
            it[Keys.SELECTED_HELMET] = loadout.helmet.name
            it[Keys.SELECTED_CHESTPLATE] = loadout.chestplate.name
            it[Keys.SELECTED_LEGGINGS] = loadout.leggings.name
            it[Keys.SELECTED_FOOTINGS] = loadout.footings.name
        }
    }

    suspend fun setSelectedHelmet(piece: HelmetPiece) {
        context.ironboundDataStore.edit { it[Keys.SELECTED_HELMET] = piece.name }
    }

    suspend fun setSelectedChestplate(piece: ChestplatePiece) {
        context.ironboundDataStore.edit { it[Keys.SELECTED_CHESTPLATE] = piece.name }
    }

    suspend fun setSelectedLeggings(piece: LeggingsPiece) {
        context.ironboundDataStore.edit { it[Keys.SELECTED_LEGGINGS] = piece.name }
    }

    suspend fun setSelectedFootings(piece: FootingsPiece) {
        context.ironboundDataStore.edit { it[Keys.SELECTED_FOOTINGS] = piece.name }
    }

    suspend fun setMuted(muted: Boolean) {
        context.ironboundDataStore.edit { it[Keys.MUTED] = muted }
    }

    suspend fun setGoreQuality(level: QualityLevel) {
        context.ironboundDataStore.edit { it[Keys.GORE_QUALITY] = level.name }
    }

    suspend fun setEffectsQuality(level: QualityLevel) {
        context.ironboundDataStore.edit { it[Keys.EFFECTS_QUALITY] = level.name }
    }

    suspend fun setDetailsQuality(level: QualityLevel) {
        context.ironboundDataStore.edit { it[Keys.DETAILS_QUALITY] = level.name }
    }

    suspend fun setAllQualityLevels(
        gore: QualityLevel,
        effects: QualityLevel,
        details: QualityLevel,
    ) {
        context.ironboundDataStore.edit {
            it[Keys.GORE_QUALITY] = gore.name
            it[Keys.EFFECTS_QUALITY] = effects.name
            it[Keys.DETAILS_QUALITY] = details.name
        }
    }

    suspend fun setUiScale(scale: Float) {
        context.ironboundDataStore.edit { it[Keys.UI_SCALE] = scale.coerceIn(0.25f, 2.0f) }
    }

    suspend fun setMasterVolume(volume: Float) {
        context.ironboundDataStore.edit { it[Keys.MASTER_VOLUME] = volume.coerceIn(0f, 1.0f) }
    }

    suspend fun setVocalsEnabled(enabled: Boolean) {
        context.ironboundDataStore.edit { it[Keys.VOCALS_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.ironboundDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setScreenShake(shake: Float) {
        context.ironboundDataStore.edit { it[Keys.SCREEN_SHAKE] = shake.coerceIn(0f, 1.5f) }
    }

    suspend fun setHitStopEnabled(enabled: Boolean) {
        context.ironboundDataStore.edit { it[Keys.HIT_STOP_ENABLED] = enabled }
    }

    suspend fun setBladeSensitivity(sensitivity: Float) {
        context.ironboundDataStore.edit { it[Keys.BLADE_SENSITIVITY] = sensitivity.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setLeftHandedControls(enabled: Boolean) {
        context.ironboundDataStore.edit { it[Keys.LEFT_HANDED_CONTROLS] = enabled }
    }

    suspend fun setShowControlHints(enabled: Boolean) {
        context.ironboundDataStore.edit { it[Keys.SHOW_CONTROL_HINTS] = enabled }
    }

    suspend fun setShowCombatCallouts(enabled: Boolean) {
        context.ironboundDataStore.edit { it[Keys.SHOW_COMBAT_CALLOUTS] = enabled }
    }

    suspend fun setPerformanceEnhancer(enabled: Boolean) {
        context.ironboundDataStore.edit { it[Keys.PERFORMANCE_ENHANCER] = enabled }
    }

    suspend fun resetSettingsToDefaults() {
        context.ironboundDataStore.edit {
            it[Keys.MUTED] = false
            it[Keys.GORE_QUALITY] = QualityLevel.HIGH.name
            it[Keys.EFFECTS_QUALITY] = QualityLevel.HIGH.name
            it[Keys.DETAILS_QUALITY] = QualityLevel.HIGH.name
            it[Keys.UI_SCALE] = 0.75f
            it[Keys.MASTER_VOLUME] = 1.0f
            it[Keys.VOCALS_ENABLED] = true
            it[Keys.HAPTICS_ENABLED] = true
            it[Keys.SCREEN_SHAKE] = 1.0f
            it[Keys.HIT_STOP_ENABLED] = true
            it[Keys.BLADE_SENSITIVITY] = 1.0f
            it[Keys.LEFT_HANDED_CONTROLS] = false
            it[Keys.SHOW_CONTROL_HINTS] = true
            it[Keys.SHOW_COMBAT_CALLOUTS] = true
            it[Keys.PERFORMANCE_ENHANCER] = false
        }
    }

    suspend fun saveLocalSetup(setup: GameViewModel.LocalBoutSetup) {
        context.ironboundDataStore.edit {
            it[Keys.LOCAL_TWO_PLAYER] = setup.twoPlayer
            it[Keys.LOCAL_P1_NAME] = setup.p1Name
            it[Keys.LOCAL_P2_NAME] = setup.p2Name
            it[Keys.LOCAL_P1_TIER] = setup.p1Tier.name
            it[Keys.LOCAL_P1_WEAPON] = setup.p1Weapon.name
            it[Keys.LOCAL_P2_TIER] = setup.p2Tier.name
            it[Keys.LOCAL_P2_WEAPON] = setup.p2Weapon.name
            it[Keys.LOCAL_P1_HELMET] = setup.p1Loadout.helmet.name
            it[Keys.LOCAL_P1_CHEST] = setup.p1Loadout.chestplate.name
            it[Keys.LOCAL_P1_LEGS] = setup.p1Loadout.leggings.name
            it[Keys.LOCAL_P1_FEET] = setup.p1Loadout.footings.name
            it[Keys.LOCAL_P2_HELMET] = setup.p2Loadout.helmet.name
            it[Keys.LOCAL_P2_CHEST] = setup.p2Loadout.chestplate.name
            it[Keys.LOCAL_P2_LEGS] = setup.p2Loadout.leggings.name
            it[Keys.LOCAL_P2_FEET] = setup.p2Loadout.footings.name
        }
    }
}
