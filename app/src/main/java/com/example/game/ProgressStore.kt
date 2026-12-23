package com.example.game

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ironboundDataStore by preferencesDataStore(name = "ironbound_progress")

class ProgressStore(private val context: Context) {
    private object Keys {
        val HIGHEST_TIER = intPreferencesKey("highest_unlocked_tier")
        val BEST_STREAK = intPreferencesKey("best_streak")
        val TOTAL_VICTORIES = intPreferencesKey("total_victories")
        val TOTAL_GAP_CRITS = intPreferencesKey("total_gap_crits")
        val SELECTED_WEAPON = stringPreferencesKey("selected_weapon")
        val SELECTED_TIER = stringPreferencesKey("selected_player_tier")
        val MUTED = booleanPreferencesKey("muted")
    }

    val progressFlow: Flow<ProgressState> = context.ironboundDataStore.data.map { prefs ->
        val weaponName = prefs[Keys.SELECTED_WEAPON]
        val tierName = prefs[Keys.SELECTED_TIER]
        ProgressState(
            highestUnlockedTier = (prefs[Keys.HIGHEST_TIER] ?: 0).coerceIn(0, ArmorTier.entries.lastIndex),
            bestStreak = prefs[Keys.BEST_STREAK] ?: 0,
            totalVictories = prefs[Keys.TOTAL_VICTORIES] ?: 0,
            totalGapCrits = prefs[Keys.TOTAL_GAP_CRITS] ?: 0,
            selectedWeapon = WeaponType.entries.find { it.name == weaponName } ?: WeaponType.LONGSWORD,
            selectedPlayerTier = ArmorTier.entries.find { it.name == tierName } ?: ArmorTier.PEASANT,
            muted = prefs[Keys.MUTED] ?: false,
        )
    }

    suspend fun recordVictory(tierIndex: Int, streak: Int, gapCritsEarned: Int) {
        context.ironboundDataStore.edit { prefs ->
            val currentMaxTier = prefs[Keys.HIGHEST_TIER] ?: 0
            val nextUnlock = (tierIndex + 1).coerceAtMost(ArmorTier.entries.lastIndex)
            if (nextUnlock > currentMaxTier) {
                prefs[Keys.HIGHEST_TIER] = nextUnlock
            }
            val currentBestStreak = prefs[Keys.BEST_STREAK] ?: 0
            if (streak > currentBestStreak) {
                prefs[Keys.BEST_STREAK] = streak
            }
            prefs[Keys.TOTAL_VICTORIES] = (prefs[Keys.TOTAL_VICTORIES] ?: 0) + 1
            prefs[Keys.TOTAL_GAP_CRITS] = (prefs[Keys.TOTAL_GAP_CRITS] ?: 0) + gapCritsEarned
        }
    }

    suspend fun setSelectedWeapon(weapon: WeaponType) {
        context.ironboundDataStore.edit { it[Keys.SELECTED_WEAPON] = weapon.name }
    }

    suspend fun setSelectedPlayerTier(tier: ArmorTier) {
        context.ironboundDataStore.edit { it[Keys.SELECTED_TIER] = tier.name }
    }

    suspend fun setMuted(muted: Boolean) {
        context.ironboundDataStore.edit { it[Keys.MUTED] = muted }
    }
}
