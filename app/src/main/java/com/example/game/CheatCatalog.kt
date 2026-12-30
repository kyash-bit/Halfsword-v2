package com.example.game

import androidx.compose.runtime.Immutable

enum class CheatCategory(val label: String) {
    ADMIN("ADMIN OPS"),
    VITALITY("VITALITY"),
    OFFENSE("OFFENSE"),
    PHYSICS("PHYSICS"),
    GORE("GORE"),
    STAMINA("STAMINA"),
    AI("AI & FOES"),
    ARENA("ARENA & WYRM"),
    ARSENAL("ARSENAL"),
    TREASURY("TREASURY"),
    GAUNTLET("GAUNTLET"),
}

enum class CheatKind {
    TOGGLE,
    ACTION,
}

sealed interface CheatEffect {
    // Core toggles
    data object GodMode : CheatEffect
    data object OneHitKill : CheatEffect
    data object InfiniteStamina : CheatEffect
    data object IronBalance : CheatEffect
    data object InstantBehead : CheatEffect
    data object SuperGore : CheatEffect
    data object NoBleed : CheatEffect
    data object Vampire : CheatEffect
    data object NoKnockdown : CheatEffect
    data object AlwaysDismember : CheatEffect
    data object HelmPopAlways : CheatEffect
    data object EnemyPassive : CheatEffect
    data object EnemyFragile : CheatEffect
    data object FreeShop : CheatEffect
    data object DragonEvent50 : CheatEffect

    // Numeric multipliers / modifiers
    data class HpRegen(val perSec: Float) : CheatEffect
    data class PlayerDefense(val bonus: Float) : CheatEffect
    data class Thorns(val pct: Float) : CheatEffect
    data class PlayerDamage(val mult: Float) : CheatEffect
    data class EnemyDamage(val mult: Float) : CheatEffect
    data class ArmorPen(val bonus: Float) : CheatEffect
    data class Knockback(val mult: Float) : CheatEffect
    data class BleedPower(val mult: Float) : CheatEffect
    data class Gravity(val mult: Float) : CheatEffect
    data class TimeScale(val scale: Float) : CheatEffect
    data class MoveSpeed(val mult: Float) : CheatEffect
    data class EnemySpeed(val mult: Float) : CheatEffect
    data class RagdollDamp(val mult: Float) : CheatEffect
    data class GorePower(val mult: Float) : CheatEffect
    data class ArterialPower(val mult: Float) : CheatEffect
    data class BloodHue(val colorHex: Long) : CheatEffect
    data class StaminaRegen(val mult: Float) : CheatEffect
    data class BalanceRegen(val mult: Float) : CheatEffect
    data class StandUpSpeed(val mult: Float) : CheatEffect
    data class KickForce(val mult: Float) : CheatEffect
    data class AiAggression(val mult: Float) : CheatEffect
    data class AiDefense(val mult: Float) : CheatEffect
    data class CameraZoom(val mult: Float) : CheatEffect
    data class ShakeScale(val mult: Float) : CheatEffect
    data class HitstopScale(val mult: Float) : CheatEffect
    data class ScreenTint(val colorHex: Long) : CheatEffect
    data class GoldRewardMult(val mult: Float) : CheatEffect

    // Admin & mythic rules
    data object AutoRevive : CheatEffect
    data object IntactLimbs : CheatEffect
    data object DragonAlways : CheatEffect
    data object DragonEasyHold : CheatEffect
    data object DragonOneTapMount : CheatEffect
    data class WyrmSpeed(val mult: Float) : CheatEffect
    data object HyperCrit : CheatEffect
    data object ShieldBreaker : CheatEffect
    data object BloodNova : CheatEffect
    data object Immovable : CheatEffect
    data object ZeroHitstop : CheatEffect
    data object EnemyBerserk : CheatEffect

    // Instant actions
    data class GrantGold(val amount: Int) : CheatEffect
    data object ResetGold : CheatEffect
    data object UnlockAllWeapons : CheatEffect
    data class UnlockWeapon(val weapon: WeaponType) : CheatEffect
    data class EquipWeapon(val weapon: WeaponType) : CheatEffect
    data class UnlockCategory(val category: WeaponCategory) : CheatEffect
    data class SkipLevels(val delta: Int) : CheatEffect
    data class JumpToLevel(val level: Int) : CheatEffect
    data object ResetLevel : CheatEffect
    data class AddStreak(val delta: Int) : CheatEffect
    data object HealPlayer : CheatEffect
    data object RestoreStamina : CheatEffect
    data object StandUpNow : CheatEffect
    data object SlayEnemy : CheatEffect
    data object StaggerEnemy : CheatEffect
    data object DisarmEnemy : CheatEffect
    data object BleedEnemy : CheatEffect
    data object CrushEnemyHelm : CheatEffect
    data class SetEnemyWeapon(val weapon: WeaponType) : CheatEffect
    data class SetEnemyTier(val tier: ArmorTier) : CheatEffect
    data object SummonDragon : CheatEffect

    // Instant Admin Console operations
    data object InstantWinBout : CheatEffect
    data object HealBoth : CheatEffect
    data object FullRecover : CheatEffect
    data object SlayDragonNow : CheatEffect
    data object ForceMountDragon : CheatEffect
    data object DragonForceRage : CheatEffect
    data object SmiteEnemy : CheatEffect
    data object LaunchEnemy : CheatEffect
    data object SwapPositions : CheatEffect
    data object ClearGoreNow : CheatEffect
    data object SeverEnemyArm : CheatEffect
    data object SeverEnemyOffArm : CheatEffect
    data object BreakEnemyPoise : CheatEffect
    data object FirestormBurst : CheatEffect
    data object ResetBoutNow : CheatEffect
    data object MirrorEnemyToPlayer : CheatEffect
    data object MirrorPlayerToEnemy : CheatEffect
    data object MaxAccount : CheatEffect
    data class SetPlayerTier(val tier: ArmorTier) : CheatEffect
    data object RestorePlayerLimbs : CheatEffect
    data object HealDragonNow : CheatEffect
}

@Immutable
data class CheatEntry(
    val id: String,
    val code: String,
    val name: String,
    val shortDesc: String,
    val category: CheatCategory,
    val kind: CheatKind,
    val effect: CheatEffect,
    val searchKey: String,
    val idleLabel: String,
    val activeLabel: String,
)

@Immutable
data class ResolvedCheatMods(
    val godMode: Boolean = false,
    val oneHitKill: Boolean = false,
    val infiniteStamina: Boolean = false,
    val ironBalance: Boolean = false,
    val instantBehead: Boolean = false,
    val superGore: Boolean = false,
    val noBleed: Boolean = false,
    val vampireMode: Boolean = false,
    val noKnockdown: Boolean = false,
    val alwaysDismember: Boolean = false,
    val helmPopAlways: Boolean = false,
    val enemyPassive: Boolean = false,
    val enemyFragile: Boolean = false,
    val freeShop: Boolean = false,
    val hpRegenPerSec: Float = 0f,
    val playerDefenseBonus: Float = 0f,
    val thornsPct: Float = 0f,
    val playerDmgMult: Float = 1f,
    val enemyDmgMult: Float = 1f,
    val armorPenBonus: Float = 0f,
    val knockbackMult: Float = 1f,
    val bleedMult: Float = 1f,
    val gravityMult: Float = 1f,
    val timeScale: Float = 1f,
    val moveSpeedMult: Float = 1f,
    val enemySpeedMult: Float = 1f,
    val ragdollDampMult: Float = 1f,
    val goreMult: Float = 1f,
    val arterialMult: Float = 1f,
    val bloodHueHex: Long? = null,
    val staminaRegenMult: Float = 1f,
    val balanceRegenMult: Float = 1f,
    val standUpMult: Float = 1f,
    val kickForceMult: Float = 1f,
    val aiAggressionMult: Float = 1f,
    val aiDefenseMult: Float = 1f,
    val cameraZoomMult: Float = 1f,
    val shakeMult: Float = 1f,
    val hitstopMult: Float = 1f,
    val screenTintHex: Long? = null,
    val goldRewardMult: Float = 1f,
    val dragonEvent50: Boolean = false,
    val autoRevive: Boolean = false,
    val noPlayerDismember: Boolean = false,
    val dragonAlways: Boolean = false,
    val dragonEasyHold: Boolean = false,
    val dragonOneTapMount: Boolean = false,
    val dragonSpeedMult: Float = 1f,
    val hyperCrit: Boolean = false,
    val shieldBreaker: Boolean = false,
    val bloodNova: Boolean = false,
    val immovablePlayer: Boolean = false,
    val zeroHitstop: Boolean = false,
    val enemyBerserk: Boolean = false,
)

object CheatCatalog {
    val all: List<CheatEntry> by lazy { buildCatalog() }
    val byId: Map<String, CheatEntry> by lazy { all.associateBy { it.id } }
    val byCategory: Map<CheatCategory, List<CheatEntry>> by lazy { all.groupBy { it.category } }

    fun resolve(activeIds: Set<String>): ResolvedCheatMods {
        if (activeIds.isEmpty()) return ResolvedCheatMods()
        var m = ResolvedCheatMods()
        for (id in activeIds) {
            val e = byId[id]?.effect ?: continue
            m = when (e) {
                CheatEffect.GodMode -> m.copy(godMode = true)
                CheatEffect.OneHitKill -> m.copy(oneHitKill = true)
                CheatEffect.InfiniteStamina -> m.copy(infiniteStamina = true)
                CheatEffect.IronBalance -> m.copy(ironBalance = true)
                CheatEffect.InstantBehead -> m.copy(instantBehead = true)
                CheatEffect.SuperGore -> m.copy(superGore = true, goreMult = maxOf(m.goreMult, 2.6f))
                CheatEffect.NoBleed -> m.copy(noBleed = true)
                CheatEffect.Vampire -> m.copy(vampireMode = true)
                CheatEffect.NoKnockdown -> m.copy(noKnockdown = true)
                CheatEffect.AlwaysDismember -> m.copy(alwaysDismember = true, instantBehead = true)
                CheatEffect.HelmPopAlways -> m.copy(helmPopAlways = true)
                CheatEffect.EnemyPassive -> m.copy(enemyPassive = true)
                CheatEffect.EnemyFragile -> m.copy(enemyFragile = true)
                CheatEffect.FreeShop -> m.copy(freeShop = true)
                CheatEffect.DragonEvent50 -> m.copy(dragonEvent50 = true)
                CheatEffect.AutoRevive -> m.copy(autoRevive = true)
                CheatEffect.IntactLimbs -> m.copy(noPlayerDismember = true)
                CheatEffect.DragonAlways -> m.copy(dragonAlways = true)
                CheatEffect.DragonEasyHold -> m.copy(dragonEasyHold = true)
                CheatEffect.DragonOneTapMount -> m.copy(dragonOneTapMount = true)
                is CheatEffect.WyrmSpeed -> m.copy(dragonSpeedMult = e.mult)
                CheatEffect.HyperCrit -> m.copy(hyperCrit = true)
                CheatEffect.ShieldBreaker -> m.copy(shieldBreaker = true)
                CheatEffect.BloodNova -> m.copy(bloodNova = true)
                CheatEffect.Immovable -> m.copy(immovablePlayer = true)
                CheatEffect.ZeroHitstop -> m.copy(zeroHitstop = true, hitstopMult = 0f)
                CheatEffect.EnemyBerserk -> m.copy(enemyBerserk = true, aiAggressionMult = maxOf(m.aiAggressionMult, 2.2f))
                is CheatEffect.HpRegen -> m.copy(hpRegenPerSec = m.hpRegenPerSec + e.perSec)
                is CheatEffect.PlayerDefense -> m.copy(playerDefenseBonus = (m.playerDefenseBonus + e.bonus).coerceAtMost(0.95f))
                is CheatEffect.Thorns -> m.copy(thornsPct = (m.thornsPct + e.pct).coerceAtMost(2.5f))
                is CheatEffect.PlayerDamage -> m.copy(playerDmgMult = maxOf(m.playerDmgMult, e.mult))
                is CheatEffect.EnemyDamage -> m.copy(enemyDmgMult = e.mult)
                is CheatEffect.ArmorPen -> m.copy(armorPenBonus = (m.armorPenBonus + e.bonus).coerceAtMost(0.96f))
                is CheatEffect.Knockback -> m.copy(knockbackMult = e.mult)
                is CheatEffect.BleedPower -> m.copy(bleedMult = maxOf(m.bleedMult, e.mult))
                is CheatEffect.Gravity -> m.copy(gravityMult = e.mult)
                is CheatEffect.TimeScale -> m.copy(timeScale = e.scale)
                is CheatEffect.MoveSpeed -> m.copy(moveSpeedMult = e.mult)
                is CheatEffect.EnemySpeed -> m.copy(enemySpeedMult = e.mult)
                is CheatEffect.RagdollDamp -> m.copy(ragdollDampMult = e.mult)
                is CheatEffect.GorePower -> m.copy(goreMult = maxOf(m.goreMult, e.mult))
                is CheatEffect.ArterialPower -> m.copy(arterialMult = maxOf(m.arterialMult, e.mult))
                is CheatEffect.BloodHue -> m.copy(bloodHueHex = e.colorHex)
                is CheatEffect.StaminaRegen -> m.copy(staminaRegenMult = maxOf(m.staminaRegenMult, e.mult))
                is CheatEffect.BalanceRegen -> m.copy(balanceRegenMult = maxOf(m.balanceRegenMult, e.mult))
                is CheatEffect.StandUpSpeed -> m.copy(standUpMult = maxOf(m.standUpMult, e.mult))
                is CheatEffect.KickForce -> m.copy(kickForceMult = maxOf(m.kickForceMult, e.mult))
                is CheatEffect.AiAggression -> m.copy(aiAggressionMult = e.mult)
                is CheatEffect.AiDefense -> m.copy(aiDefenseMult = e.mult)
                is CheatEffect.CameraZoom -> m.copy(cameraZoomMult = e.mult)
                is CheatEffect.ShakeScale -> m.copy(shakeMult = e.mult)
                is CheatEffect.HitstopScale -> m.copy(hitstopMult = e.mult)
                is CheatEffect.ScreenTint -> m.copy(screenTintHex = e.colorHex)
                is CheatEffect.GoldRewardMult -> m.copy(goldRewardMult = maxOf(m.goldRewardMult, e.mult))
                else -> m
            }
        }
        return m
    }

    private fun buildCatalog(): List<CheatEntry> {
        val list = ArrayList<CheatEntry>(1300)
        var seq = 1
        fun add(
            id: String,
            name: String,
            desc: String,
            cat: CheatCategory,
            kind: CheatKind,
            effect: CheatEffect,
        ) {
            val code = "ADM-" + seq.toString().padStart(4, '0')
            seq++
            val searchKey = "${name.lowercase()} ${desc.lowercase()} ${code.lowercase()} ${cat.label.lowercase()} ${id.lowercase()}"
            val idleLabel = if (kind == CheatKind.ACTION) "$code • EXEC" else "$code • OFF"
            val activeLabel = "$code • ON"
            list.add(
                CheatEntry(
                    id = id,
                    code = code,
                    name = name,
                    shortDesc = desc,
                    category = cat,
                    kind = kind,
                    effect = effect,
                    searchKey = searchKey,
                    idleLabel = idleLabel,
                    activeLabel = activeLabel,
                ),
            )
        }

        // ---- 0. ADMIN OPS (140 entries) ----
        // 18 Instant Arena / Wyrm / Account Operations
        add("admin_win_bout", "Instant Victory", "Execute foe & award win now", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.InstantWinBout)
        add("admin_heal_both", "Heal Both Fighters", "Restore P1 & Foe to 100%", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.HealBoth)
        add("admin_full_recover", "Full P1 Recover", "Max HP, stamina, poise & rise", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.FullRecover)
        add("admin_slay_dragon", "Slay Active Wyrm", "Execute dragon (+500G)", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.SlayDragonNow)
        add("admin_mount_dragon", "Force Wyrm Leap", "Leap onto dragon back now", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.ForceMountDragon)
        add("admin_rage_dragon", "Enrage Wyrm", "Trigger wyrm swoop maul", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.DragonForceRage)
        add("admin_smite_foe", "Lightning Smite", "Deal 60% shock dmg & launch", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.SmiteEnemy)
        add("admin_launch_foe", "Sky Launch Foe", "Hurl enemy across arena", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.LaunchEnemy)
        add("admin_swap_sides", "Swap Sides", "Teleport P1 & Foe positions", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.SwapPositions)
        add("admin_clear_gore", "Purge Gore FX", "Clear pools, decals & drops", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.ClearGoreNow)
        add("admin_sever_arm", "Sever Sword Arm", "Chop enemy weapon arm off", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.SeverEnemyArm)
        add("admin_sever_offarm", "Sever Off-Arm", "Chop enemy shield arm off", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.SeverEnemyOffArm)
        add("admin_break_poise", "Shatter Foe Poise", "Drain enemy stamina & poise", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.BreakEnemyPoise)
        add("admin_firestorm", "Firestorm Blast", "Erupt dragonfire embers", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.FirestormBurst)
        add("admin_reset_bout", "Reset Live Bout", "Fresh HP, gear & positions", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.ResetBoutNow)
        add("admin_clone_foe", "Clone Foe Gear", "Copy enemy loadout to P1", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.MirrorEnemyToPlayer)
        add("admin_clone_to_foe", "Mirror To Foe", "Give foe P1 weapon & armor", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.MirrorPlayerToEnemy)
        add("admin_max_account", "Max Everything", "999,999G + All Gear + Lvl 100", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.MaxAccount)
        add("admin_restore_limbs", "Regrow P1 Limbs", "Restore arms & helmet now", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.RestorePlayerLimbs)
        add("admin_heal_dragon", "Heal Active Wyrm", "Restore dragon HP to 100%", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.HealDragonNow)

        // 11 Live Admin Rule Toggles
        add("admin_auto_revive", "Phoenix Revive", "Auto-revive at 100% on death", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.AutoRevive)
        add("admin_intact_limbs", "Intact Limbs", "Player limbs cannot sever", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.IntactLimbs)
        add("admin_dragon_always", "Always Wyrm 100%", "Dragon spawns every bout", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.DragonAlways)
        add("admin_dragon_hold", "Wyrm Whisperer", "Zero grip drain when riding", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.DragonEasyHold)
        add("admin_dragon_onetap", "Wyrm Spine Buster", "Mount stab deals 100% wyrm HP", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.DragonOneTapMount)
        add("admin_hyper_crit", "Guaranteed Crits", "Every strike scores a crit", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.HyperCrit)
        add("admin_shield_breaker", "Shield Breaker", "Every blow breaks foe guard", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.ShieldBreaker)
        add("admin_blood_nova", "Blood Nova", "Hits trigger crimson shock", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.BloodNova)
        add("admin_immovable", "Immovable Stance", "Zero player knockback/recoil", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.Immovable)
        add("admin_zero_hitstop", "Zero Hitstop", "Remove swing freeze frames", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.ZeroHitstop)
        add("admin_enemy_berserk", "Berserk Foe AI", "Enemy rushes nonstop", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.EnemyBerserk)

        // 10 Live Player Armor Swaps
        for (tier in ArmorTier.entries) {
            add("p1_tier_${tier.name.lowercase()}", "P1: ${tier.title}", "Equip ${tier.title.lowercase()} armor", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.SetPlayerTier(tier))
        }
        // 20 Wyrm Speed Tiers
        for (i in 1..20) {
            val spd = 0.3f + (i - 1) * 0.1f
            add("wyrm_spd_$i", "Wyrm Spd ${fmt1(spd)}x", "Dragon action speed ${fmt1(spd)}x", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.WyrmSpeed(spd))
        }
        // 20 Win Streak Injectors
        val streakSteps = listOf(1, 2, 3, 5, 8, 10, 12, 15, 20, 25, 30, 40, 50, 65, 75, 100, 150, 200, 300, 500)
        for (s in streakSteps) {
            add("streak_add_$s", "+$s Streak", "Add $s to win streak", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.AddStreak(s))
        }
        // 21 High-Tier Admin Boss Jumps (155..255)
        for (i in 0..20) {
            val lvl = 155 + i * 5
            add("admin_boss_$lvl", "Admin Boss $lvl", "Jump to gauntlet $lvl", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.JumpToLevel(lvl))
        }
        // 20 Overdrive Damage Toggles (x20..x100)
        for (i in 1..20) {
            val mult = 16f + i * 4f
            add("admin_dmg_$i", "GodDmg x${mult.toInt()}", "Player dmg x${mult.toInt()}", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.PlayerDamage(mult))
        }
        // 20 Admin Gold Vault Drops & High Bounties
        for (i in 1..10) {
            val amt = i * 100_000
            add("admin_gold_$i", "+${amt / 1000}K Vault", "Drop $amt gold now", CheatCategory.ADMIN, CheatKind.ACTION, CheatEffect.GrantGold(amt))
        }
        for (i in 1..10) {
            val mult = 10f + i * 4f
            add("admin_bounty_$i", "MegaBounty x${mult.toInt()}", "Bout gold x${mult.toInt()}", CheatCategory.ADMIN, CheatKind.TOGGLE, CheatEffect.GoldRewardMult(mult))
        }

        // ---- 1. VITALITY (110 cheats) ----
        add("god_mode", "God Mode", "Immune to all harm", CheatCategory.VITALITY, CheatKind.TOGGLE, CheatEffect.GodMode)
        add("no_bleed", "Clot Blood", "Zero bleed drain", CheatCategory.VITALITY, CheatKind.TOGGLE, CheatEffect.NoBleed)
        add("vampire", "Vampiric Blade", "Heal 25% of hits", CheatCategory.VITALITY, CheatKind.TOGGLE, CheatEffect.Vampire)
        add("heal_now", "Full Mend", "Restore HP to 100%", CheatCategory.VITALITY, CheatKind.ACTION, CheatEffect.HealPlayer)
        add("stand_now", "Rise Instantly", "Stand from mud", CheatCategory.VITALITY, CheatKind.ACTION, CheatEffect.StandUpNow)
        for (i in 1..35) {
            val rate = i * 0.01f
            add("regen_$i", "Regen +${i}%/s", "Passive heal +${i}%/s", CheatCategory.VITALITY, CheatKind.TOGGLE, CheatEffect.HpRegen(rate))
        }
        for (i in 1..30) {
            val pct = (i * 3).coerceAtMost(90)
            add("ward_$i", "Ward +${pct}%", "Extra armor +${pct}%", CheatCategory.VITALITY, CheatKind.TOGGLE, CheatEffect.PlayerDefense(pct / 100f))
        }
        for (i in 1..20) {
            val pct = i * 10
            add("thorns_$i", "Thorns ${pct}%", "Reflect ${pct}% dmg", CheatCategory.VITALITY, CheatKind.TOGGLE, CheatEffect.Thorns(pct / 100f))
        }
        for (i in 1..20) {
            val mult = (100 - i * 4) / 100f
            add("foe_weak_$i", "Mercy ${(mult * 100).toInt()}%", "Foe dmg ${(mult * 100).toInt()}%", CheatCategory.VITALITY, CheatKind.TOGGLE, CheatEffect.EnemyDamage(mult))
        }

        // ---- 2. OFFENSE (130 cheats) ----
        add("one_hit_kill", "One-Hit Kill", "Bypasses all armor", CheatCategory.OFFENSE, CheatKind.TOGGLE, CheatEffect.OneHitKill)
        for (i in 1..45) {
            val mult = 1.0f + i * 0.5f
            add("dmg_${i}", "Might x${fmt1(mult)}", "Player dmg x${fmt1(mult)}", CheatCategory.OFFENSE, CheatKind.TOGGLE, CheatEffect.PlayerDamage(mult))
        }
        for (i in 1..24) {
            val pct = i * 4
            add("pen_$i", "Pierce +${pct}%", "Armor pen +${pct}%", CheatCategory.OFFENSE, CheatKind.TOGGLE, CheatEffect.ArmorPen(pct / 100f))
        }
        for (i in 1..30) {
            val mult = 0.5f + i * 0.25f
            add("kb_$i", "Launch x${fmt2(mult)}", "Knockback x${fmt2(mult)}", CheatCategory.OFFENSE, CheatKind.TOGGLE, CheatEffect.Knockback(mult))
        }
        for (i in 1..30) {
            val mult = 1.0f + i * 0.25f
            add("bleed_$i", "Rupture x${fmt2(mult)}", "Bleed rate x${fmt2(mult)}", CheatCategory.OFFENSE, CheatKind.TOGGLE, CheatEffect.BleedPower(mult))
        }

        // ---- 3. PHYSICS (130 cheats) ----
        for (i in 1..30) {
            val g = i * 0.1f
            val label = when {
                i == 1 -> "Zero-G Lite"
                i == 2 -> "Lunar 0.2x"
                i == 4 -> "Mars 0.4x"
                i == 10 -> "Earth 1.0x"
                else -> "Grav ${fmt1(g)}x"
            }
            add("grav_$i", label, "Gravity ${fmt1(g)}x", CheatCategory.PHYSICS, CheatKind.TOGGLE, CheatEffect.Gravity(g))
        }
        for (i in 1..40) {
            val spd = 0.5f + i * 0.15f
            add("speed_$i", "Haste ${fmt2(spd)}x", "Move spd ${fmt2(spd)}x", CheatCategory.PHYSICS, CheatKind.TOGGLE, CheatEffect.MoveSpeed(spd))
        }
        for (i in 1..30) {
            val damp = 0.88f + i * 0.008f
            add("ragdoll_$i", "Flop ${i}", "Ragdoll damp ${fmt3(damp)}", CheatCategory.PHYSICS, CheatKind.TOGGLE, CheatEffect.RagdollDamp(damp.coerceIn(0.85f, 1.08f)))
        }
        for (i in 1..30) {
            val kick = 1.0f + i * 0.3f
            add("kick_$i", "Kick x${fmt1(kick)}", "Kick force x${fmt1(kick)}", CheatCategory.PHYSICS, CheatKind.TOGGLE, CheatEffect.KickForce(kick))
        }

        // ---- 4. GORE (120 cheats) ----
        add("super_gore", "Super Gore", "3x blood & bone", CheatCategory.GORE, CheatKind.TOGGLE, CheatEffect.SuperGore)
        add("instant_behead", "Instant Behead", "Decapitates on kill", CheatCategory.GORE, CheatKind.TOGGLE, CheatEffect.InstantBehead)
        add("always_dismember", "Executioner", "Forced decapitation", CheatCategory.GORE, CheatKind.TOGGLE, CheatEffect.AlwaysDismember)
        add("helm_pop", "Helm Breaker", "Always pop helmets", CheatCategory.GORE, CheatKind.TOGGLE, CheatEffect.HelmPopAlways)
        for (i in 1..42) {
            val mult = 1.0f + i * 0.35f
            add("gore_tier_$i", "Gore x${fmt1(mult)}", "Blood spray x${fmt1(mult)}", CheatCategory.GORE, CheatKind.TOGGLE, CheatEffect.GorePower(mult))
        }
        for (i in 1..24) {
            val mult = 1.0f + i * 0.25f
            add("art_$i", "Geyser x${fmt2(mult)}", "Arterial jet x${fmt2(mult)}", CheatCategory.GORE, CheatKind.TOGGLE, CheatEffect.ArterialPower(mult))
        }
        val hues = listOf(
            "Crimson" to 0xFFDC1F16L, "Oxblood" to 0xFF6E0E0AL, "Royal Ichor" to 0xFFD9A62EL, "Venom" to 0xFF28B84EL,
            "Frost" to 0xFF39A8E8L, "Black Oil" to 0xFF19191CL, "Violet" to 0xFF9C2FE6L, "Magenta" to 0xFFE6288FL,
            "Amber" to 0xFFE67B20L, "Acid" to 0xFFB4E619L, "Silver" to 0xFFC5CED8L, "Bone" to 0xFFDFD5C0L,
            "Coral" to 0xFFFF5C47L, "Rust" to 0xFF8C3616L, "Emerald" to 0xFF147D44L, "Teal" to 0xFF199E9EL,
            "Indigo" to 0xFF3F38C7L, "Plum" to 0xFF6C245BL, "Ash" to 0xFF6B6966L, "Rose" to 0xFFD65E79L,
            "Gold Dust" to 0xFFFFCE52L, "Toxic" to 0xFF5CE600L, "Obsidian" to 0xFF0A090CL, "Scarlet" to 0xFFFF1A0FL,
            "Garnet" to 0xFF7D1128L, "Copper" to 0xFFB86435L, "Plasma" to 0xFF00D4FFL, "Solar" to 0xFFFF8F00L,
            "Blight" to 0xFF6E8A1CL, "Ghost" to 0xFFD2ECF5L, "Blood Noir" to 0xFF2C0606L, "Hellfire" to 0xFFFF4500L,
            "Mercury" to 0xFF99A5B2L, "Ink" to 0xFF0E1117L, "Claret" to 0xFF871739L, "Sanguine" to 0xFFAD201AL,
            "Brimstone" to 0xFFE6C81EL, "Deep Sea" to 0xFF0A4D68L, "Neon Pink" to 0xFFFF2EE6L, "Cinder" to 0xFF5E2212L,
            "Wyrm Blood" to 0xFFFF3800L, "Abyssal" to 0xFF150A2EL, "Molten" to 0xFFFFAA00L, "Spectral" to 0xFF88FFF7L,
            "Cobalt" to 0xFF1A5CFFL, "Viridian" to 0xFF00B87AL, "Rustgold" to 0xFFC27C28L, "Valkyrie" to 0xFFFFD1E8L,
            "Shadowflame" to 0xFF5E00A8L, "Pure Crimson" to 0xFFE50000L,
        )
        for ((idx, pair) in hues.withIndex()) {
            add("hue_$idx", "${pair.first} Blood", "Recolor gore", CheatCategory.GORE, CheatKind.TOGGLE, CheatEffect.BloodHue(pair.second))
        }

        // ---- 5. STAMINA (90 cheats) ----
        add("infinite_stamina", "Inf. Stamina", "Never tire in battle", CheatCategory.STAMINA, CheatKind.TOGGLE, CheatEffect.InfiniteStamina)
        add("iron_balance", "Iron Balance", "Unknockdownable", CheatCategory.STAMINA, CheatKind.TOGGLE, CheatEffect.IronBalance)
        add("no_knockdown", "Anchored Feet", "Ignore knockdowns", CheatCategory.STAMINA, CheatKind.TOGGLE, CheatEffect.NoKnockdown)
        add("restore_stam", "Second Wind", "Full stamina & poise", CheatCategory.STAMINA, CheatKind.ACTION, CheatEffect.RestoreStamina)
        for (i in 1..36) {
            val mult = 1.0f + i * 0.25f
            add("stam_r_$i", "Breath x${fmt2(mult)}", "Stamina regen x${fmt2(mult)}", CheatCategory.STAMINA, CheatKind.TOGGLE, CheatEffect.StaminaRegen(mult))
        }
        for (i in 1..25) {
            val mult = 1.0f + i * 0.25f
            add("bal_r_$i", "Poise x${fmt2(mult)}", "Balance regen x${fmt2(mult)}", CheatCategory.STAMINA, CheatKind.TOGGLE, CheatEffect.BalanceRegen(mult))
        }
        for (i in 1..25) {
            val mult = 1.0f + i * 0.3f
            add("rise_$i", "Rise x${fmt1(mult)}", "Stand-up speed x${fmt1(mult)}", CheatCategory.STAMINA, CheatKind.TOGGLE, CheatEffect.StandUpSpeed(mult))
        }

        // ---- 6. AI & FOES (140 cheats) ----
        add("slay_foe", "Slay Foe", "Instant execution", CheatCategory.AI, CheatKind.ACTION, CheatEffect.SlayEnemy)
        add("stagger_foe", "Stagger Foe", "Break enemy poise", CheatCategory.AI, CheatKind.ACTION, CheatEffect.StaggerEnemy)
        add("disarm_foe", "Disarm Foe", "Drop foe weapon", CheatCategory.AI, CheatKind.ACTION, CheatEffect.DisarmEnemy)
        add("bleed_foe", "Curse Bleed", "Open foe artery", CheatCategory.AI, CheatKind.ACTION, CheatEffect.BleedEnemy)
        add("crush_helm", "Shatter Helm", "Pop foe helmet", CheatCategory.AI, CheatKind.ACTION, CheatEffect.CrushEnemyHelm)
        add("ai_passive", "Pacifist AI", "Foe stops attacking", CheatCategory.AI, CheatKind.TOGGLE, CheatEffect.EnemyPassive)
        add("ai_fragile", "Glass Foe", "Foe dies in 1-2 hits", CheatCategory.AI, CheatKind.TOGGLE, CheatEffect.EnemyFragile)
        for (i in 1..29) {
            val m = 0.1f * i
            add("ai_agg_$i", "Fury ${(m * 100).toInt()}%", "AI aggression ${(m * 100).toInt()}%", CheatCategory.AI, CheatKind.TOGGLE, CheatEffect.AiAggression(m))
        }
        for (i in 1..19) {
            val m = 0.1f * i
            add("ai_def_$i", "Guard ${(m * 100).toInt()}%", "AI defense ${(m * 100).toInt()}%", CheatCategory.AI, CheatKind.TOGGLE, CheatEffect.AiDefense(m))
        }
        for (i in 1..29) {
            val m = 0.2f + i * 0.1f
            add("ai_spd_$i", "Foe Spd ${fmt1(m)}x", "Enemy pace ${fmt1(m)}x", CheatCategory.AI, CheatKind.TOGGLE, CheatEffect.EnemySpeed(m))
        }
        for (tier in ArmorTier.entries) {
            add("foe_tier_${tier.name.lowercase()}", "Foe: ${tier.title}", "Swap foe armor", CheatCategory.AI, CheatKind.ACTION, CheatEffect.SetEnemyTier(tier))
        }
        for (w in WeaponType.entries) {
            add("foe_wpn_${w.name.lowercase()}", "Give ${w.displayName.take(12)}", "Swap foe weapon", CheatCategory.AI, CheatKind.ACTION, CheatEffect.SetEnemyWeapon(w))
        }

        // ---- 7. ARENA & WYRM (110 cheats) ----
        add("dragon_event_50", "Dragon Event 50%", "50% red dragon spawn (norm 10%)", CheatCategory.ARENA, CheatKind.TOGGLE, CheatEffect.DragonEvent50)
        add("summon_dragon", "Summon Dragon", "Drop red dragon into arena now", CheatCategory.ARENA, CheatKind.ACTION, CheatEffect.SummonDragon)
        for (i in 1..32) {
            val scale = 0.15f + (i - 1) * 0.08f
            add("time_$i", "Time ${fmt2(scale)}x", "Sim speed ${fmt2(scale)}x", CheatCategory.ARENA, CheatKind.TOGGLE, CheatEffect.TimeScale(scale))
        }
        for (i in 1..26) {
            val z = 0.65f + (i - 1) * 0.06f
            add("zoom_$i", "Zoom ${fmt2(z)}x", "Camera span ${fmt2(z)}x", CheatCategory.ARENA, CheatKind.TOGGLE, CheatEffect.CameraZoom(z))
        }
        for (i in 1..12) {
            val sh = (i - 1) * 0.25f
            add("shake_$i", "Shake ${fmt2(sh)}x", "Cam shake ${fmt2(sh)}x", CheatCategory.ARENA, CheatKind.TOGGLE, CheatEffect.ShakeScale(sh))
        }
        for (i in 1..10) {
            val hs = (i - 1) * 0.3f
            add("hstop_$i", "Hitstop ${fmt1(hs)}x", "Impact freeze ${fmt1(hs)}x", CheatCategory.ARENA, CheatKind.TOGGLE, CheatEffect.HitstopScale(hs))
        }
        val tints = listOf(
            "Blood Moon" to 0x33B81515L, "Eclipse" to 0x4805060AL, "Frostbite" to 0x2E2E89C9L, "Golden Hour" to 0x2ED9961AL,
            "Plague Mist" to 0x2B2F8C35L, "Brimstone" to 0x30C94C14L, "Sepia" to 0x338A6238L, "Amethyst" to 0x2E7328B8L,
            "Storm" to 0x2E243B55L, "Inferno" to 0x38D62800L, "Moonlight" to 0x299BBCE6L, "Parchment" to 0x28E8D5A8L,
            "Ember" to 0x2AE8681CL, "Jade" to 0x28199463L, "Crimson Haze" to 0x328F0B0BL, "Twilight" to 0x323D1B54L,
            "Sandstorm" to 0x30B89254L, "Steel Blue" to 0x2C4C6A88L, "Solar Flare" to 0x2EFFAA1AL, "Void Mist" to 0x400E091AL,
            "Wyrm Glow" to 0x34FF4800L, "Obsidian Fog" to 0x3D121418L, "Glacier" to 0x2A7FE5FFL, "verdant" to 0x28279E48L,
            "Copper Dusk" to 0x2EB86435L, "Royal Dusk" to 0x2E4B2882L, "Ashfall" to 0x2C545454L, "Neon Dusk" to 0x2AD6288FL,
        )
        for ((idx, pair) in tints.withIndex()) {
            add("tint_$idx", pair.first.replaceFirstChar { it.uppercase() }, "Arena filter", CheatCategory.ARENA, CheatKind.TOGGLE, CheatEffect.ScreenTint(pair.second))
        }

        // ---- 8. ARSENAL (120 cheats) ----
        add("unlock_all_weapons", "All Weapons", "Unlock all 48", CheatCategory.ARSENAL, CheatKind.ACTION, CheatEffect.UnlockAllWeapons)
        for (cat in WeaponCategory.entries) {
            add("unlock_cat_${cat.name.lowercase()}", "Pack: ${cat.name}", "Unlock ${cat.name.lowercase()}", CheatCategory.ARSENAL, CheatKind.ACTION, CheatEffect.UnlockCategory(cat))
        }
        // 48 unlock + 48 instant equip
        for (w in WeaponType.entries) {
            add("unl_w_${w.name.lowercase()}", "Own ${w.displayName.take(12)}", "Unlock weapon", CheatCategory.ARSENAL, CheatKind.ACTION, CheatEffect.UnlockWeapon(w))
        }
        for (w in WeaponType.entries) {
            add("eq_w_${w.name.lowercase()}", "Equip ${w.displayName.take(10)}", "Use immediately", CheatCategory.ARSENAL, CheatKind.ACTION, CheatEffect.EquipWeapon(w))
        }
        val bonusCount = 120 - (1 + WeaponCategory.entries.size + WeaponType.entries.size * 2)
        val featuredWeapons = WeaponType.entries.take(bonusCount.coerceAtLeast(0))
        for ((idx, w) in featuredWeapons.withIndex()) {
            add("arsenal_vip_$idx", "Master ${w.displayName.take(9)}", "Own & equip", CheatCategory.ARSENAL, CheatKind.ACTION, CheatEffect.EquipWeapon(w))
        }

        // ---- 9. TREASURY (100 cheats) ----
        add("free_shop", "Free Armory", "Weapons cost 0 G", CheatCategory.TREASURY, CheatKind.TOGGLE, CheatEffect.FreeShop)
        add("gold_reset", "Empty Purse", "Set gold to 0", CheatCategory.TREASURY, CheatKind.ACTION, CheatEffect.ResetGold)
        val goldAmounts = listOf(
            50, 100, 150, 200, 250, 300, 400, 500, 600, 750, 800, 900, 1000, 1250, 1500, 2000, 2500, 3000,
            3500, 4000, 5000, 6000, 7500, 8000, 10000, 12500, 15000, 20000, 25000, 30000, 40000, 50000,
            60000, 75000, 80000, 90000, 100000, 150000, 200000, 250000, 300000, 500000,
        )
        for (amt in goldAmounts) {
            val lbl = if (amt >= 1000) "+${amt / 1000}K G" else "+$amt G"
            add("gold_$amt", lbl, "Add $amt gold", CheatCategory.TREASURY, CheatKind.ACTION, CheatEffect.GrantGold(amt))
        }
        val remainingGold = 100 - (2 + goldAmounts.size)
        for (i in 1..remainingGold) {
            val mult = 1.0f + i * 0.5f
            add("gmult_$i", "Bounty x${fmt1(mult)}", "Win gold x${fmt1(mult)}", CheatCategory.TREASURY, CheatKind.TOGGLE, CheatEffect.GoldRewardMult(mult))
        }

        // ---- 10. GAUNTLET (110 cheats) ----
        add("lvl_reset", "Reset Lvl 1", "Back to start", CheatCategory.GAUNTLET, CheatKind.ACTION, CheatEffect.ResetLevel)
        val skipSteps = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12, 15, 20, 25, 30, 40, 50, 75, 100, 150, 200, 300, 500)
        for (d in skipSteps) {
            add("skip_$d", "+$d LVL", "Advance $d levels", CheatCategory.GAUNTLET, CheatKind.ACTION, CheatEffect.SkipLevels(d))
        }
        val bossLevels = (1..36).map { it * 5 } // 5, 10, ..., 180
        for (lvl in bossLevels) {
            add("boss_$lvl", "Boss Lvl $lvl", "Jump to boss $lvl", CheatCategory.GAUNTLET, CheatKind.ACTION, CheatEffect.JumpToLevel(lvl))
        }
        val jumpLevels = listOf(
            2, 3, 4, 6, 7, 8, 9, 11, 12, 13, 14, 16, 17, 18, 19, 21, 22, 23, 24, 26,
            28, 32, 36, 42, 48, 52, 64, 72, 84, 99, 101, 111, 125, 135, 145, 165, 175, 188, 199, 210,
            222, 235, 245, 260, 275, 285, 300, 350, 400, 500,
        )
        for (lvl in jumpLevels) {
            add("jump_$lvl", "Jump Lvl $lvl", "Start at lvl $lvl", CheatCategory.GAUNTLET, CheatKind.ACTION, CheatEffect.JumpToLevel(lvl))
        }

        return list
    }

    private fun fmt1(v: Float): String = String.format(java.util.Locale.US, "%.1f", v)
    private fun fmt2(v: Float): String = String.format(java.util.Locale.US, "%.2f", v)
    private fun fmt3(v: Float): String = String.format(java.util.Locale.US, "%.3f", v)
}
