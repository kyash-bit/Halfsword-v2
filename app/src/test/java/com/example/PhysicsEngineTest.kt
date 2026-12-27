package com.example

import com.example.game.ArmorTier
import com.example.game.FighterControlInput
import com.example.game.GripMode
import com.example.game.PhysicsEngine
import com.example.game.WeaponType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class PhysicsEngineTest {

    @Test
    fun longswordUsesOneArmInStandardAndTwoArmsInHalfSword() {
        val engine = PhysicsEngine()
        engine.startBout(
            playerTier = ArmorTier.COMMONER,
            playerWeapon = WeaponType.LONGSWORD,
            enemyTier = ArmorTier.PEASANT,
            enemyWeapon = WeaponType.BILLHOOK,
        )

        val stdInput = FighterControlInput(
            handTargetX = 0.44f,
            handTargetY = 1.24f,
            bladeLocalAngle = 0.55f,
            wantsHalfSword = false,
        )
        repeat(20) { engine.stepFrame(1f / 60f, stdInput) }

        assertEquals(GripMode.STANDARD, engine.player.gripMode)
        // Rear hand acts as counterbalance behind torso (to the left of player X while facing right)
        assertTrue(
            "Standard Longsword off-hand should trail behind torso, was ${engine.player.offHandPos.x} vs ${engine.player.chestPos.x}",
            engine.player.offHandPos.x < engine.player.chestPos.x,
        )

        // Switch to Half-Sword: rear hand moves onto pommel in front of/near body
        val hsInput = stdInput.copy(wantsHalfSword = true)
        repeat(20) { engine.stepFrame(1f / 60f, hsInput) }
        assertEquals(GripMode.HALF_SWORD, engine.player.gripMode)
        val distToPommel = sqrt(
            (engine.player.offHandPos.x - engine.player.pommelX).let { it * it } +
                (engine.player.offHandPos.y - engine.player.pommelY).let { it * it },
        )
        assertTrue("Half-sword off-hand should grip near pommel, dist=$distToPommel", distToPommel < 0.25f)
    }

    @Test
    fun overheadSwingReachesHighVelocityAndRegistersHit() {
        val engine = PhysicsEngine()
        engine.startBout(
            playerTier = ArmorTier.KNIGHT,
            playerWeapon = WeaponType.LONGSWORD,
            enemyTier = ArmorTier.PEASANT,
            enemyWeapon = WeaponType.RONDEL_DAGGER,
        )

        // Place opponent squarely in sword reach
        engine.player.x = -0.60f
        engine.enemy.x = 0.65f

        val windup = FighterControlInput(
            handTargetX = 0.24f,
            handTargetY = 1.72f,
            bladeLocalAngle = 2.15f,
            isDraggingBlade = true,
        )
        repeat(20) { engine.stepFrame(1f / 60f, windup) }

        val chop = FighterControlInput(
            handTargetX = 0.66f,
            handTargetY = 0.92f,
            bladeLocalAngle = -0.65f,
            isDraggingBlade = true,
        )
        var maxTipSpeed = 0f
        repeat(30) {
            engine.stepFrame(1f / 60f, chop)
            val spd = sqrt(engine.player.tipVx * engine.player.tipVx + engine.player.tipVy * engine.player.tipVy)
            if (spd > maxTipSpeed) maxTipSpeed = spd
        }

        assertTrue("Expected crisp overhead swing speed > 5.0 m/s, got $maxTipSpeed", maxTipSpeed > 5.0f)
        assertTrue("Expected landed hit or enemy damage during chop", engine.landedHits > 0 || engine.enemy.hp < 1f || engine.parries > 0)
    }

    @Test
    fun allFourteenWeaponsSimulateStablyWithoutNaN() {
        assertEquals(48, WeaponType.entries.size)
        for (weapon in WeaponType.entries) {
            val engine = PhysicsEngine()
            engine.startBout(ArmorTier.SOLDIER, weapon, ArmorTier.SOLDIER, WeaponType.LONGSWORD)
            val input = FighterControlInput(
                moveX = 0.5f,
                handTargetX = 0.55f,
                handTargetY = 1.35f,
                bladeLocalAngle = 0.2f,
                wantsHalfSword = weapon.canHalfSword,
                isDraggingBlade = true,
            )
            repeat(30) { engine.stepFrame(1f / 60f, input) }
            assertFalse("tipX NaN for $weapon", engine.player.tipX.isNaN())
            assertFalse("tipY NaN for $weapon", engine.player.tipY.isNaN())
            assertFalse("offHandX NaN for $weapon", engine.player.offHandPos.x.isNaN())
            assertFalse("offHandY NaN for $weapon", engine.player.offHandPos.y.isNaN())
        }
    }

    @Test
    fun endlessLevelsGenerateDeterministicallyAndScaleCleanly() {
        assertEquals(8, ArmorTier.entries.size)
        val levels = listOf(1, 2, 5, 8, 9, 10, 15, 25, 100, 500)
        for (lvl in levels) {
            val a = com.example.game.EnemyGenerator.forLevel(lvl)
            val b = com.example.game.EnemyGenerator.forLevel(lvl)
            assertEquals("Level $lvl must be deterministic", a, b)
            assertEquals(lvl, a.level)
            assertTrue("Name blank for lvl $lvl", a.name.isNotBlank())
            assertTrue("Rank blank for lvl $lvl", a.rankTitle.isNotBlank())
            assertTrue("hpScale must be >= 1f for lvl $lvl: ${a.hpScale}", a.hpScale >= 1f)
            assertTrue("damageScale must be >= 1f for lvl $lvl: ${a.damageScale}", a.damageScale >= 1f)
            assertTrue("poiseScale must be >= 1f for lvl $lvl: ${a.poiseScale}", a.poiseScale >= 1f)
            assertTrue("aiAggression out of bounds for lvl $lvl", a.aiAggression in 0f..1f)
            assertTrue("aiDefense out of bounds for lvl $lvl", a.aiDefense in 0f..1f)
            assertTrue("aiHalfSwordSkill out of bounds for lvl $lvl", a.aiHalfSwordSkill in 0f..1f)
            if (lvl >= 10 && lvl % 5 == 0) {
                assertTrue("Expected boss flag at lvl $lvl", a.isBoss)
            }
        }
        assertTrue("Level 8 should be curated final boss", com.example.game.EnemyGenerator.forLevel(8).isBoss)
        // Verify enemies get strictly harder every single level
        val l1 = com.example.game.EnemyGenerator.forLevel(1)
        val l2 = com.example.game.EnemyGenerator.forLevel(2)
        val l5 = com.example.game.EnemyGenerator.forLevel(5)
        val l9 = com.example.game.EnemyGenerator.forLevel(9)
        val l12 = com.example.game.EnemyGenerator.forLevel(12)
        val l25 = com.example.game.EnemyGenerator.forLevel(25)
        assertTrue("L2 harder than L1", l2.hpScale > l1.hpScale && l2.damageScale > l1.damageScale)
        assertTrue("L5 harder than L2", l5.hpScale > l2.hpScale && l5.damageScale > l2.damageScale)
        assertTrue("L9 harder than L5", l9.hpScale > l5.hpScale && l9.damageScale > l5.damageScale)
        assertTrue("L12 harder than L9", l12.hpScale > l9.hpScale && l12.damageScale > l9.damageScale)
        assertTrue("L25 harder than L12", l25.hpScale > l12.hpScale && l25.damageScale > l12.damageScale)
    }

    @Test
    fun customArmorLoadoutAppliesPerZoneProtectionAndSimulates() {
        val mixed = com.example.game.ArmorLoadout(
            helmet = com.example.game.HelmetPiece.CROWNED_JOUST,
            chestplate = com.example.game.ChestplatePiece.LINEN_SHIRT,
            leggings = com.example.game.LeggingsPiece.ROYAL_GILDED_LEGS,
            footings = com.example.game.FootingsPiece.POULAINE_SABATONS,
        )
        val engine = PhysicsEngine()
        engine.startBout(
            playerTier = ArmorTier.PEASANT,
            playerWeapon = WeaponType.LONGSWORD,
            enemyTier = ArmorTier.KNIGHT,
            enemyWeapon = WeaponType.POLEAXE,
            playerLoadout = mixed,
        )
        assertTrue("Head should be heavily armored", engine.player.armorFor(com.example.game.HitZone.HEAD) > 0.90f)
        assertTrue("Torso should be light linen", engine.player.armorFor(com.example.game.HitZone.TORSO) < 0.20f)
        assertTrue("Legs should be heavily armored", engine.player.armorFor(com.example.game.HitZone.LEGS) > 0.85f)

        val input = FighterControlInput(moveX = 0.4f, handTargetX = 0.5f, handTargetY = 1.3f, isDraggingBlade = true)
        repeat(40) { engine.stepFrame(1f / 60f, input) }
        assertFalse(engine.player.hp.isNaN())
        assertFalse(engine.player.tipX.isNaN())
    }

    @Test
    fun endlessBossBoutSimulatesStablyWithoutNaN() {
        val boss = com.example.game.EnemyGenerator.forLevel(25)
        val engine = PhysicsEngine()
        engine.startBout(
            playerTier = ArmorTier.CHAMPION,
            playerWeapon = WeaponType.WAR_HAMMER,
            enemyTier = boss.baseTier,
            enemyWeapon = boss.weapon,
            enemyProfile = boss,
        )
        assertEquals(25, engine.enemy.level)
        assertTrue(engine.enemy.isBoss)
        assertTrue(engine.enemy.armorFor(com.example.game.HitZone.TORSO) <= 0.94f)

        val input = FighterControlInput(
            moveX = 0.6f,
            handTargetX = 0.6f,
            handTargetY = 1.25f,
            bladeLocalAngle = 0.3f,
            isDraggingBlade = true,
        )
        repeat(60) { engine.stepFrame(1f / 60f, input) }
        assertFalse(engine.enemy.hp.isNaN())
        assertFalse(engine.enemy.tipX.isNaN())
        assertFalse(engine.player.hp.isNaN())
    }

    @Test
    fun qualitySettingsNoneClearsAndSuppressesGoreAndEffects() {
        val engine = PhysicsEngine()
        engine.applyQualitySettings(
            gore = com.example.game.QualityLevel.ULTRA_HIGH,
            effects = com.example.game.QualityLevel.ULTRA_HIGH,
            details = com.example.game.QualityLevel.ULTRA_HIGH,
        )
        engine.startBout(
            playerTier = ArmorTier.PEASANT,
            playerWeapon = WeaponType.LONGSWORD,
            enemyTier = ArmorTier.PEASANT,
            enemyWeapon = WeaponType.LONGSWORD,
        )
        engine.player.x = -0.55f
        engine.enemy.x = 0.55f
        val chop = FighterControlInput(
            handTargetX = 0.65f,
            handTargetY = 1.05f,
            bladeLocalAngle = -0.55f,
            isDraggingBlade = true,
        )
        repeat(25) { engine.stepFrame(1f / 60f, chop) }

        engine.applyQualitySettings(
            gore = com.example.game.QualityLevel.NONE,
            effects = com.example.game.QualityLevel.NONE,
            details = com.example.game.QualityLevel.NONE,
        )
        assertTrue(engine.particles.isEmpty())
        assertTrue(engine.bloodDecals.isEmpty())
        assertTrue(engine.screenBloodDrops.isEmpty())
        assertTrue(engine.player.wounds.isEmpty())
        assertTrue(engine.enemy.wounds.isEmpty())
        assertTrue(engine.player.trail.isEmpty())
        assertEquals(0f, engine.shakeIntensity, 0.0001f)

        repeat(30) { engine.stepFrame(1f / 60f, chop) }
        assertTrue("Expected zero particles when Gore & Effects are NONE", engine.particles.isEmpty())
        assertTrue("Expected zero decals when Gore is NONE", engine.bloodDecals.isEmpty())
        assertTrue("Expected zero screen drops when Gore is NONE", engine.screenBloodDrops.isEmpty())
        assertTrue("Expected zero sword trail samples when Effects is NONE", engine.player.trail.isEmpty())
    }
}
