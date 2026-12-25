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
    val armorLoadout: ArmorLoadout,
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
 * infinite scaling medieval champions for Levels 9+. Every level increases difficulty.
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

    private fun pickMixedLoadout(level: Int, isBoss: Boolean, rng: Random): ArmorLoadout {
        val helms = HelmetPiece.entries
        val chests = ChestplatePiece.entries
        val legs = LeggingsPiece.entries
        val feet = FootingsPiece.entries

        // Floor index climbs with level so higher-level enemies wear heavier, deadlier armor
        val progress = ((level - 1) / 3.0f).toInt()
        val helmMin = (if (isBoss) helms.lastIndex - 3 else (progress + 4).coerceAtMost(helms.lastIndex - 4)).coerceIn(0, helms.lastIndex)
        val chestMin = (if (isBoss) chests.lastIndex - 3 else (progress + 3).coerceAtMost(chests.lastIndex - 4)).coerceIn(0, chests.lastIndex)
        val legMin = (if (isBoss) legs.lastIndex - 3 else (progress + 3).coerceAtMost(legs.lastIndex - 4)).coerceIn(0, legs.lastIndex)
        val footMin = (if (isBoss) feet.lastIndex - 3 else (progress + 3).coerceAtMost(feet.lastIndex - 4)).coerceIn(0, feet.lastIndex)

        return ArmorLoadout(
            helmet = helms[rng.nextInt(helmMin, helms.size)],
            chestplate = chests[rng.nextInt(chestMin, chests.size)],
            leggings = legs[rng.nextInt(legMin, legs.size)],
            footings = feet[rng.nextInt(footMin, feet.size)],
        )
    }

    fun forLevel(level: Int): EnemyProfile {
        val safeLevel = level.coerceAtLeast(1)
        val curatedCount = ArmorTier.entries.size

        // Monotonic per-level difficulty curve starting directly at Level 1
        val lvlStep = safeLevel - 1
        val isBoss = if (safeLevel <= curatedCount) safeLevel == curatedCount else safeLevel % 5 == 0

        if (safeLevel <= curatedCount) {
            val tier = ArmorTier.entries[lvlStep]
            val loadout = ArmorLoadout.fromTier(tier)
            val hpScale = 1.0f + lvlStep * 0.14f + if (isBoss) 0.28f else 0f
            val damageScale = 1.0f + lvlStep * 0.065f + if (isBoss) 0.10f else 0f
            val poiseScale = 1.0f + lvlStep * 0.06f + if (isBoss) 0.12f else 0f
            val armorBonus = (lvlStep * 0.015f).coerceAtMost(0.12f)
            val aiAggression = min(0.95f, tier.aiAggression + lvlStep * 0.018f)
            val aiDefense = min(0.94f, tier.aiDefense + lvlStep * 0.020f)
            val aiHalfSword = min(0.95f, tier.aiHalfSwordSkill + lvlStep * 0.015f)
            val aiReaction = 0.96f + lvlStep * 0.045f

            return EnemyProfile(
                level = safeLevel,
                name = tier.opponentName,
                rankTitle = tier.title,
                baseTier = tier,
                weapon = tier.defaultEnemyWeapon,
                armorLoadout = loadout,
                tunicColorHex = tier.tunicColorHex,
                metalTintHex = tier.metalTintHex,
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

        // Endless procedural champions for levels 9+ — strictly harder every single level
        val rng = Random(safeLevel * 7919L + 0x4B1D3L)
        val overflow = safeLevel - curatedCount

        val baseTierIndex = if (isBoss) {
            ArmorTier.entries.lastIndex
        } else {
            rng.nextInt((curatedCount - 3).coerceAtLeast(0), curatedCount)
        }
        val baseTier = ArmorTier.entries[baseTierIndex]
        val loadout = pickMixedLoadout(safeLevel, isBoss, rng)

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

        // Continuous monotonic per-level scaling (no flat early cap!)
        val armorBonus = (0.10f + overflow * 0.006f + if (isBoss) 0.05f else 0f).coerceAtMost(0.30f)
        val hpScale = 1.98f + overflow * 0.14f + if (isBoss) 0.55f else 0f
        val damageScale = 1.46f + overflow * 0.055f + if (isBoss) 0.22f else 0f
        val poiseScale = 1.42f + overflow * 0.045f + if (isBoss) 0.20f else 0f

        val aiAggression = min(0.99f, 0.85f + overflow * 0.008f + if (isBoss) 0.06f else 0f)
        val aiDefense = min(0.98f, 0.82f + overflow * 0.008f + if (isBoss) 0.06f else 0f)
        val aiHalfSword = min(0.99f, 0.84f + overflow * 0.007f + if (isBoss) 0.05f else 0f)
        val aiReaction = min(1.95f, 1.28f + overflow * 0.018f + if (isBoss) 0.10f else 0f)

        return EnemyProfile(
            level = safeLevel,
            name = name,
            rankTitle = rankTitle,
            baseTier = baseTier,
            weapon = weapon,
            armorLoadout = loadout,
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
