package com.example

import com.example.game.CheatCatalog
import com.example.game.CheatCategory
import com.example.game.CheatState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CheatCatalogTest {
    @Test
    fun catalogHasExact1300UniqueCheats() {
        val all = CheatCatalog.all
        assertEquals("Expected 1300 admin commands & cheats", 1300, all.size)
        assertEquals("IDs must be unique", 1300, all.map { it.id }.toSet().size)
        assertEquals("Codes must be unique", 1300, all.map { it.code }.toSet().size)
        assertEquals("All 11 categories populated", CheatCategory.entries.size, CheatCatalog.byCategory.size)
    }

    @Test
    fun resolveAppliesCoreAndAdminModifierFlags() {
        val state = CheatState(unlocked = true).withActiveIds(
            setOf(
                "god_mode",
                "one_hit_kill",
                "super_gore",
                "grav_2",
                "time_1",
                "admin_auto_revive",
                "admin_dragon_always",
                "admin_dragon_hold",
                "admin_dragon_onetap",
                "admin_hyper_crit",
                "admin_shield_breaker",
                "admin_blood_nova",
                "wyrm_spd_15",
            ),
        )
        assertTrue(state.godMode)
        assertTrue(state.oneHitKill)
        assertTrue(state.superGore)
        assertTrue(state.anyCombatActive)
        assertEquals(0.2f, state.mods.gravityMult, 0.01f)
        assertEquals(0.15f, state.mods.timeScale, 0.01f)
        assertTrue(state.mods.autoRevive)
        assertTrue(state.mods.dragonAlways)
        assertTrue(state.mods.dragonEasyHold)
        assertTrue(state.mods.dragonOneTapMount)
        assertTrue(state.mods.hyperCrit)
        assertTrue(state.mods.shieldBreaker)
        assertTrue(state.mods.bloodNova)
        assertEquals(1.7f, state.mods.dragonSpeedMult, 0.02f)
    }
}
