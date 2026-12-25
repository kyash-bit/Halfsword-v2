package com.example.game

import kotlin.math.min
import kotlin.random.Random

/**
 * Fully resolved enemy definition for a given endless level (1, 2, 3, ..., ∞).
 */
data class EnemyProfile(
    val level: Int,
    val name: String,
    val rankTitle: String,
    val baseTier: ArmorTier,
    val weapon: WeaponType,
    val tunicColorHex: Long,
    val metalTintHex: Long,
    val armorBonus: Float,
    val hpScale: Float,
    val damageScale: Float,
    val poiseScale: Float,
    val aiAggression: Float,
    val aiDefense: Float,
    val aiHalfSwordSkill: Float,
    val aiReactionScale: Float,
    val isBoss: Boolean,
)

/**
 * Deterministic generator producing handcrafted opponents for Levels 1–8 and
 * infinite scaling medieval champions for Levels 9+.
 */
object EnemyGenerator {
    private val titles = arrayOf(
        "Sir", "Baron", "Warden", "Marshal", "Captain", "Lord",
        "Hector", "Brother", "Paladin", "Count", "Sellsword", "Duke",
        "Chevalier", "Ritter", "Vanguard", "Reeve",
    )

    private val firstNames = arrayOf(
        "Dietrich", "Wulfric", "Ottmar", "Severin", "Gottfried", "Kael",
        "Halvard", "Ulrich", "Bertram", "Caspar", "Gideon", "Sigmund",
        "Aldric", "Roland", "Bastian", "Lothar", "Eberhard", "Henrik",
        "Corvus", "Tiber", "Marek", "Joren", "Theron", "Vael",
    )

    private val epithets = arrayOf(
        "the Iron", "of Ulm", "the Red", "the Grim", "of Steyr", "Blacksteel",
        "the Undying", "of Mainz", "the Butcher", "Ironhelm", "the Silent",
        "of Prague", "the Broken", "Goldhand", "the Pale", "of Graz",
        "Oathbreaker", "the Crow", "the Tall", "Ashen",
    )

    private val bossTitles = arrayOf(
        "Grand Champion", "Blood Warlord", "Iron Sovereign",
        "Black Marshal", "High Executioner", "Duke of Ash",
    )

    private val heraldicTunics = longArrayOf(
        0xFF701D18, // Oxblood crimson
        0xFF283A52, // Prussian steel blue
        0xFF2E4735, // Pine forest green
        0xFF472844, // Royal plum
        0xFF6B4E23, // Ochre gold
        0xFF2C2B2E, // Obsidian charcoal
        0xFF7B2D26, // Rust vermilion
        0xFF3E4B57, // Slate storm
        0xFF5D3A24, // Burnt umber
        0xFF8C7A5B, // Templar bone
    )

    private val steelTints = longArrayOf(
        0xFFC8CFD8, // Bright gothic steel
        0xFF9EA6B0, // Forged iron
        0xFF7A818A, // Blackened harness
        0xFFB5A07D, // Burnished brass-steel
        0xFF8B9AB0, // Blued Milanese plate
        0xFF696460, // Charred ash plate
    )

    private val eliteWeapons = WeaponType.entries

    private val bossWeapons = listOf(
        WeaponType.FLAMBERGE,
        WeaponType.GREATSWORD,
        WeaponType.CLAYMORE,
        WeaponType.EXECUTIONER_SWORD,
        WeaponType.POLEAXE,
        WeaponType.HALBERD,
        WeaponType.LUCERNE_HAMMER,
        WeaponType.BEC_DE_CORBIN,
        WeaponType.BARDICHE,
        WeaponType.DANE_AXE,
        WeaponType.LOCHABER_AXE,
        WeaponType.GLAIVE,
        WeaponType.VOULGE,
        WeaponType.WAR_MAUL,
        WeaponType.WAR_FLAIL,
        WeaponType.PARTISAN,
        WeaponType.RANSEUR,
        WeaponType.ESTOC,
        WeaponType.BATTLE_AXE,
        WeaponType.KRIEGSMESSER,
        WeaponType.SIDE_SWORD,
        WeaponType.SCHIAVONA,
    )

    fun forLevel(level: Int): EnemyProfile {
        val safeLevel = level.coerceAtLeast(1)
        val curatedCount = ArmorTier.entries.size

        // Curated handcrafted ladder for levels 1..8
        if (safeLevel <= curatedCount) {
            val tier = ArmorTier.entries[safeLevel - 1]
            return EnemyProfile(
                level = safeLevel,
                name = tier.opponentName,
                rankTitle = tier.title,
                baseTier = tier,
                weapon = tier.defaultEnemyWeapon,
                tunicColorHex = tier.tunicColorHex,
                metalTintHex = tier.metalTintHex,
                armorBonus = 0f,
                hpScale = 1f,
                damageScale = 1f,
                poiseScale = 1f,
                aiAggression = tier.aiAggression,
                aiDefense = tier.aiDefense,
                aiHalfSwordSkill = tier.aiHalfSwordSkill,
                aiReactionScale = 1.0f + (safeLevel - 1) * 0.03f,
                isBoss = safeLevel == curatedCount,
            )
        }

        // Endless procedural champions for levels 9+
        val rng = Random(safeLevel * 7919L + 0x4B1D3L)
        val isBoss = safeLevel % 5 == 0
        val overflow = safeLevel - curatedCount

        val baseTierIndex = when {
            isBoss -> ArmorTier.entries.lastIndex
            rng.nextFloat() < 0.25f -> (curatedCount - 3).coerceAtLeast(2) // Occasional agile veteran
            else -> rng.nextInt((curatedCount - 4).coerceAtLeast(0), curatedCount)
        }
        val baseTier = ArmorTier.entries[baseTierIndex]

        val name = if (isBoss) {
            val first = firstNames[rng.nextInt(firstNames.size)]
            val epithet = epithets[rng.nextInt(epithets.size)]
            "$first $epithet"
        } else {
            val title = titles[rng.nextInt(titles.size)]
            val first = firstNames[rng.nextInt(firstNames.size)]
            if (rng.nextFloat() < 0.65f) {
                "$title $first ${epithets[rng.nextInt(epithets.size)]}"
            } else {
                "$title $first"
            }
        }

        val rankTitle = if (isBoss) {
            bossTitles[(safeLevel / 5) % bossTitles.size]
        } else {
            val cycle = (overflow - 1) / 5 + 1
            if (cycle <= 1) "Veteran ${baseTier.title}" else "${baseTier.title} +$cycle"
        }

        val weaponPool = if (isBoss) bossWeapons else eliteWeapons
        val weapon = weaponPool[rng.nextInt(weaponPool.size)]

        val tunic = heraldicTunics[rng.nextInt(heraldicTunics.size)]
        val metal = steelTints[rng.nextInt(steelTints.size)]

        // Gentle, bounded escalation so high levels feel tougher without becoming unfair
        val armorBonus = (overflow * 0.008f + if (isBoss) 0.04f else 0f).coerceAtMost(0.12f)
        val hpScale = (1f + overflow * 0.055f + if (isBoss) 0.35f else 0f).coerceAtMost(3.4f)
        val damageScale = (1f + overflow * 0.022f + if (isBoss) 0.14f else 0f).coerceAtMost(1.85f)
        val poiseScale = (1f + overflow * 0.018f + if (isBoss) 0.18f else 0f).coerceAtMost(1.65f)

        val aiAggression = min(0.98f, 0.78f + overflow * 0.010f + if (isBoss) 0.08f else 0f)
        val aiDefense = min(0.96f, 0.76f + overflow * 0.010f + if (isBoss) 0.07f else 0f)
        val aiHalfSword = min(0.98f, 0.80f + overflow * 0.008f + if (isBoss) 0.06f else 0f)
        val aiReaction = min(1.48f, 1.18f + overflow * 0.012f + if (isBoss) 0.08f else 0f)

        return EnemyProfile(
            level = safeLevel,
            name = name,
            rankTitle = rankTitle,
            baseTier = baseTier,
            weapon = weapon,
            tunicColorHex = tunic,
            metalTintHex = metal,
            armorBonus = armorBonus,
            hpScale = hpScale,
            damageScale = damageScale,
            poiseScale = poiseScale,
            aiAggression = aiAggression,
            aiDefense = aiDefense,
            aiHalfSwordSkill = aiHalfSword,
            aiReactionScale = aiReaction,
            isBoss = isBoss,
        )
    }
}
