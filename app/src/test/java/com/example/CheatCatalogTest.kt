package com.example

import com.example.game.CheatCatalog
import com.example.game.CheatCategory
import com.example.game.CheatState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CheatCatalogTest {
    @Test
    fun catalogHasExact1000UniqueCheats() {
        val all = CheatCatalog.all
        assertEquals("Expected 1000 cheats", 1000, all.size)
        assertEquals("IDs must be unique", 1000, all.map { it.id }.toSet().size)
        assertEquals("Codes must be unique", 1000, all.map { it.code }.toSet().size)
        assertEquals("All 10 categories populated", CheatCategory.entries.size, CheatCatalog.byCategory.size)
    }

    @Test
    fun resolveAppliesCoreAndModifierFlags() {
        val state = CheatState(unlocked = true).withActiveIds(setOf("god_mode", "one_hit_kill", "super_gore", "grav_2", "time_1"))
        assertTrue(state.godMode)
        assertTrue(state.oneHitKill)
        assertTrue(state.superGore)
        assertTrue(state.anyCombatActive)
        assertEquals(0.2f, state.mods.gravityMult, 0.01f)
        assertEquals(0.15f, state.mods.timeScale, 0.01f)
    }
}
