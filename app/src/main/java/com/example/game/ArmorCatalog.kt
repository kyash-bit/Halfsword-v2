package com.example.game

import androidx.compose.runtime.Immutable

enum class ArmorSlot(val label: String) {
    HELMET("HELMETS"),
    CHESTPLATE("CHEST"),
    LEGGINGS("LEGGINGS"),
    FOOTINGS("FOOTINGS"),
}

enum class HelmetVisual {
    BARE_COIF,
    PADDED_CAP,
    LEATHER_SPANGEN,
    KETTLE_HELM,
    CHAPEL_DE_FER,
    NASAL_HELM,
    BARBUTE,
    GREAT_HELM,
    TEMPLAR_GREATHELM,
    SUGARLOAF,
    SALLET_OPEN,
    GOTHIC_SALLET,
    EXECUTIONER_MASK,
    KLAPPVISOR,
    HOUNDSKULL,
    ARMET,
    MAXIMILIAN,
    CROWNED_JOUST,
}

enum class ChestVisual {
    LINEN_SHIRT,
    QUILTED_GAMBESON,
    LEATHER_JERKIN,
    CHAIN_HAUBERK,
    RIVETED_BRIGANDINE,
    COAT_OF_PLATES,
    HALF_PLATE,
    TEMPLAR_SURCOAT,
    GOTHIC_CUIRASS,
    MILANESE_PLATE,
    EXECUTIONER_HARNESS,
    FLUTED_MAXIMILIAN,
    ROYAL_GILDED,
    IMPERIAL_BLACK,
}

enum class LegVisual {
    WOOL_HOSE,
    PADDED_CHAUSSES,
    LEATHER_GREAVES,
    CHAIN_CHAUSSES,
    SPLINTED_CUISSES,
    BRIGANDINE_LEGS,
    HALF_PLATE_LEGS,
    GOTHIC_CUISSES,
    MILANESE_LEGS,
    CHARRED_GREAVES,
    FLUTED_LEG_PLATE,
    ROYAL_GILDED_LEGS,
}

enum class FootVisual {
    WRAPPED_BOOTS,
    LEATHER_TURNSHOES,
    CUFFED_BOOTS,
    BUCKLED_RIDING,
    IRON_SHOD_BOOTS,
    MAIL_SABATONS,
    SOLDIER_SABATONS,
    BROAD_SABATONS,
    GOTHIC_SABATONS,
    SPURRED_SABATONS,
    POULAINE_SABATONS,
    ROYAL_GILDED_BOOTS,
}

enum class HelmetPiece(
    val displayName: String,
    val shortDesc: String,
    val visual: HelmetVisual,
    val headArmor: Float,
    val neckArmor: Float,
    val weight: Float,
    val metalTintHex: Long,
    val accentHex: Long,
    val clothTintHex: Long,
    val hasPlume: Boolean = false,
) {
    BARE_COIF(
        "Linen Coif", "Tied cloth hood, zero steel", HelmetVisual.BARE_COIF,
        0.04f, 0.02f, 0.88f, 0xFF7D7466, 0xFF4F3E30, 0xFF6B5D4D,
    ),
    PADDED_CAP(
        "Arming Cap", "Quilted coif & chin strap", HelmetVisual.PADDED_CAP,
        0.14f, 0.06f, 0.91f, 0xFF8A7D68, 0xFF5B4836, 0xFF555E4B,
    ),
    LEATHER_SPANGEN(
        "Boiled Leather", "Riveted leather dome & bands", HelmetVisual.LEATHER_SPANGEN,
        0.26f, 0.10f, 0.94f, 0xFF6E4B32, 0xFFBFA05E, 0xFF4A3122,
    ),
    KETTLE_HELM(
        "Kettle Helm", "Wide steel brim deflects chops", HelmetVisual.KETTLE_HELM,
        0.46f, 0.14f, 0.99f, 0xFF8A9199, 0xFFC0A05A, 0xFF4A5344,
    ),
    CHAPEL_DE_FER(
        "Chapel-de-Fer", "Fluted kettle dome & mail veil", HelmetVisual.CHAPEL_DE_FER,
        0.54f, 0.28f, 1.03f, 0xFF9AA2AC, 0xFFD2AE5D, 0xFF4F555E,
    ),
    NASAL_HELM(
        "Nasal Helm", "Norman conical cap & steel bar", HelmetVisual.NASAL_HELM,
        0.52f, 0.20f, 1.01f, 0xFF9098A1, 0xFFC7A458, 0xFF594333,
    ),
    BARBUTE(
        "Barbute", "Italian T-visor face plate", HelmetVisual.BARBUTE,
        0.66f, 0.30f, 1.07f, 0xFFAEB5BE, 0xFFD4AF5C, 0xFF5D2A24,
    ),
    SALLET_OPEN(
        "Open Sallet", "Swept tail & brass brow band", HelmetVisual.SALLET_OPEN,
        0.64f, 0.28f, 1.05f, 0xFF98A0AA, 0xFFC8A158, 0xFF5D2A24,
    ),
    GREAT_HELM(
        "Great Helm", "Flat-top steel pot & cross slit", HelmetVisual.GREAT_HELM,
        0.74f, 0.38f, 1.13f, 0xFF9AA1AA, 0xFFD4AF5C, 0xFF6B2822,
    ),
    TEMPLAR_GREATHELM(
        "Crusader Helm", "Gold cross-faced pot helm", HelmetVisual.TEMPLAR_GREATHELM,
        0.79f, 0.44f, 1.15f, 0xFF8C949E, 0xFFE2BE68, 0xFF9B241E,
    ),
    SUGARLOAF(
        "Sugarloaf Helm", "Pointed crown sheds heavy blows", HelmetVisual.SUGARLOAF,
        0.76f, 0.40f, 1.14f, 0xFFAAB2BC, 0xFFD6AE5A, 0xFF283A52,
    ),
    GOTHIC_SALLET(
        "Gothic Sallet", "Articulated tail & steel bevor", HelmetVisual.GOTHIC_SALLET,
        0.82f, 0.56f, 1.17f, 0xFFC0C7D1, 0xFFDAB560, 0xFF701D18,
    ),
    EXECUTIONER_MASK(
        "Iron Mask", "Charred riveted war mask", HelmetVisual.EXECUTIONER_MASK,
        0.80f, 0.48f, 1.16f, 0xFF5E6268, 0xFF9E2B24, 0xFF341818,
    ),
    KLAPPVISOR(
        "Klappvisor", "Hinged snout visor & aventail", HelmetVisual.KLAPPVISOR,
        0.84f, 0.52f, 1.18f, 0xFFB5BDC7, 0xFFD6AE5A, 0xFF2E4735,
    ),
    HOUNDSKULL(
        "Houndskull", "Conical snout deflects thrusts", HelmetVisual.HOUNDSKULL,
        0.86f, 0.58f, 1.21f, 0xFFC2C9D2, 0xFFE0BA64, 0xFF283A52, hasPlume = true,
    ),
    ARMET(
        "Plumed Armet", "Full cheek-lock knight helm", HelmetVisual.ARMET,
        0.89f, 0.62f, 1.22f, 0xFFC8CFD8, 0xFFD6AE5A, 0xFF8C1F1A, hasPlume = true,
    ),
    MAXIMILIAN(
        "Maximilian", "Fluted bellows visor & crest", HelmetVisual.MAXIMILIAN,
        0.91f, 0.68f, 1.26f, 0xFFD2D8E0, 0xFFE5C57B, 0xFF3C4D63, hasPlume = true,
    ),
    CROWNED_JOUST(
        "Crowned Helm", "Gilded coronet & royal wings", HelmetVisual.CROWNED_JOUST,
        0.93f, 0.72f, 1.29f, 0xFF8D98A8, 0xFFF0CB70, 0xFF6B1E3E, hasPlume = true,
    ),
}

enum class ChestplatePiece(
    val displayName: String,
    val shortDesc: String,
    val visual: ChestVisual,
    val torsoArmor: Float,
    val armsArmor: Float,
    val neckBonus: Float,
    val weight: Float,
    val metalTintHex: Long,
    val tunicColorHex: Long,
    val accentHex: Long,
    val hasCape: Boolean = false,
    val capeColorHex: Long = 0xFF5D2A24,
) {
    LINEN_SHIRT(
        "Linen Shirt", "Rawhide apron & hemp belt", ChestVisual.LINEN_SHIRT,
        0.10f, 0.05f, 0.00f, 0.90f, 0xFF7D7468, 0xFF736451, 0xFF4F3828,
    ),
    QUILTED_GAMBESON(
        "Gambeson", "Diamond-quilted linen jack", ChestVisual.QUILTED_GAMBESON,
        0.28f, 0.20f, 0.04f, 0.96f, 0xFF858C94, 0xFF4C5645, 0xFFB89652,
    ),
    LEATHER_JERKIN(
        "Studded Leather", "Hardened cuirass & brass studs", ChestVisual.LEATHER_JERKIN,
        0.38f, 0.28f, 0.06f, 1.00f, 0xFF6E513B, 0xFF4A3122, 0xFFC7A458,
    ),
    CHAIN_HAUBERK(
        "Chain Hauberk", "Riveted iron rings & surcoat", ChestVisual.CHAIN_HAUBERK,
        0.52f, 0.44f, 0.14f, 1.08f, 0xFF8A9099, 0xFF3E4A56, 0xFFC7A458,
    ),
    RIVETED_BRIGANDINE(
        "Brigandine", "Cloth-faced riveted steel lames", ChestVisual.RIVETED_BRIGANDINE,
        0.60f, 0.46f, 0.10f, 1.12f, 0xFF969CA6, 0xFF682721, 0xFFD6AE5A,
        hasCape = true, capeColorHex = 0xFF521D19,
    ),
    COAT_OF_PLATES(
        "Coat of Plates", "Vertical iron splints & straps", ChestVisual.COAT_OF_PLATES,
        0.66f, 0.50f, 0.14f, 1.15f, 0xFFA2A8B2, 0xFF514335, 0xFFD6AE5A,
        hasCape = true, capeColorHex = 0xFF3D3228,
    ),
    HALF_PLATE(
        "Half-Plate", "Steel breastplate over mail skirt", ChestVisual.HALF_PLATE,
        0.76f, 0.64f, 0.18f, 1.22f, 0xFFB0B7C0, 0xFF283A52, 0xFFD6AE5A,
        hasCape = true, capeColorHex = 0xFF202F42,
    ),
    TEMPLAR_SURCOAT(
        "Templar Surcoat", "Crossed tabard over black plate", ChestVisual.TEMPLAR_SURCOAT,
        0.86f, 0.80f, 0.24f, 1.32f, 0xFF7D848F, 0xFFB5A482, 0xFF9B241E,
        hasCape = true, capeColorHex = 0xFF7A1D18,
    ),
    GOTHIC_CUIRASS(
        "Gothic Cuirass", "Fluted breastplate & fauld lames", ChestVisual.GOTHIC_CUIRASS,
        0.88f, 0.82f, 0.26f, 1.34f, 0xFFC8CFD8, 0xFF701D18, 0xFFD6AE5A,
        hasCape = true, capeColorHex = 0xFF581612,
    ),
    MILANESE_PLATE(
        "Milanese Plate", "Broad blued plate & lance rest", ChestVisual.MILANESE_PLATE,
        0.89f, 0.84f, 0.28f, 1.35f, 0xFF8C9BB0, 0xFF263B52, 0xFFE0BA64,
        hasCape = true, capeColorHex = 0xFF1D2D40,
    ),
    EXECUTIONER_HARNESS(
        "Headsman Plate", "Charred iron & spiked rondels", ChestVisual.EXECUTIONER_HARNESS,
        0.87f, 0.82f, 0.24f, 1.33f, 0xFF5E6268, 0xFF3E1818, 0xFFBA5D3D,
        hasCape = true, capeColorHex = 0xFF2E1010,
    ),
    FLUTED_MAXIMILIAN(
        "Maximilian Plate", "Radiating flutes & roped edges", ChestVisual.FLUTED_MAXIMILIAN,
        0.91f, 0.87f, 0.30f, 1.39f, 0xFFD2D8E0, 0xFF30445A, 0xFFE5C57B,
        hasCape = true, capeColorHex = 0xFF243447,
    ),
    ROYAL_GILDED(
        "Royal Gilded", "Blued steel & gold filigree", ChestVisual.ROYAL_GILDED,
        0.92f, 0.88f, 0.32f, 1.40f, 0xFF8F9FB5, 0xFF472844, 0xFFF0CB70,
        hasCape = true, capeColorHex = 0xFF6B1E3E,
    ),
    IMPERIAL_BLACK(
        "Imperial Black", "Obsidian plate & sovereign mantle", ChestVisual.IMPERIAL_BLACK,
        0.93f, 0.90f, 0.34f, 1.42f, 0xFF464950, 0xFF1F1C22, 0xFFEBC56A,
        hasCape = true, capeColorHex = 0xFF7A1818,
    ),
}

enum class LeggingsPiece(
    val displayName: String,
    val shortDesc: String,
    val visual: LegVisual,
    val legsArmor: Float,
    val weight: Float,
    val metalTintHex: Long,
    val clothTintHex: Long,
    val accentHex: Long,
) {
    WOOL_HOSE(
        "Wool Hose", "Rough spun cloth & garters", LegVisual.WOOL_HOSE,
        0.05f, 0.90f, 0xFF7D7466, 0xFF6B5D4D, 0xFF4A3525,
    ),
    PADDED_CHAUSSES(
        "Padded Chausses", "Quilted thigh & knee padding", LegVisual.PADDED_CHAUSSES,
        0.16f, 0.94f, 0xFF858C94, 0xFF4E5747, 0xFF9C8454,
    ),
    LEATHER_GREAVES(
        "Leather Greaves", "Buckled rawhide shin guards", LegVisual.LEATHER_GREAVES,
        0.28f, 0.98f, 0xFF6E4E36, 0xFF4D3422, 0xFFC09C56,
    ),
    CHAIN_CHAUSSES(
        "Mail Chausses", "Iron ring leggings & straps", LegVisual.CHAIN_CHAUSSES,
        0.42f, 1.04f, 0xFF858B94, 0xFF4A4E57, 0xFFBCA05E,
    ),
    SPLINTED_CUISSES(
        "Splinted Cuisses", "Steel strips over quilted cloth", LegVisual.SPLINTED_CUISSES,
        0.50f, 1.07f, 0xFF98A0AA, 0xFF5D2A24, 0xFFD0A955,
    ),
    BRIGANDINE_LEGS(
        "Brigandine Legs", "Riveted thigh plates & knee cops", LegVisual.BRIGANDINE_LEGS,
        0.58f, 1.11f, 0xFF9DA4AE, 0xFF682721, 0xFFD6AE5A,
    ),
    HALF_PLATE_LEGS(
        "Half-Plate Legs", "Steel poleyns & buckled greaves", LegVisual.HALF_PLATE_LEGS,
        0.68f, 1.16f, 0xFFAFB6BF, 0xFF283A52, 0xFFD6AE5A,
    ),
    GOTHIC_CUISSES(
        "Gothic Cuisses", "Winged knee cops & closed greaves", LegVisual.GOTHIC_CUISSES,
        0.78f, 1.24f, 0xFFC8CFD8, 0xFF701D18, 0xFFD6AE5A,
    ),
    MILANESE_LEGS(
        "Milanese Legs", "Rounded blued cuisses & greaves", LegVisual.MILANESE_LEGS,
        0.82f, 1.26f, 0xFF8C9BB0, 0xFF263B52, 0xFFE0BA64,
    ),
    CHARRED_GREAVES(
        "Headsman Legs", "Blackened iron & heavy rivets", LegVisual.CHARRED_GREAVES,
        0.80f, 1.25f, 0xFF5E6268, 0xFF3E1818, 0xFFBA5D3D,
    ),
    FLUTED_LEG_PLATE(
        "Fluted Leggings", "Maximilian ribbed leg harness", LegVisual.FLUTED_LEG_PLATE,
        0.86f, 1.29f, 0xFFD2D8E0, 0xFF30445A, 0xFFE5C57B,
    ),
    ROYAL_GILDED_LEGS(
        "Royal Greaves", "Gilded knee wings & trimmed plate", LegVisual.ROYAL_GILDED_LEGS,
        0.90f, 1.32f, 0xFF8F9FB5, 0xFF472844, 0xFFF0CB70,
    ),
}

enum class FootingsPiece(
    val displayName: String,
    val shortDesc: String,
    val visual: FootVisual,
    val footArmor: Float,
    val poiseBonus: Float,
    val weight: Float,
    val metalTintHex: Long,
    val leatherHex: Long,
    val accentHex: Long,
) {
    WRAPPED_BOOTS(
        "Wrapped Boots", "Cloth bindings & soft leather", FootVisual.WRAPPED_BOOTS,
        0.04f, 0.00f, 0.90f, 0xFF7D7466, 0xFF523C2B, 0xFF8A7A62,
    ),
    LEATHER_TURNSHOES(
        "Leather Boots", "Low stitched medieval shoes", FootVisual.LEATHER_TURNSHOES,
        0.10f, 0.02f, 0.93f, 0xFF6E513B, 0xFF4A3122, 0xFF9C7B4C,
    ),
    CUFFED_BOOTS(
        "Cuffed Boots", "Folded ankle cuff & thick sole", FootVisual.CUFFED_BOOTS,
        0.18f, 0.04f, 0.96f, 0xFF7A5A42, 0xFF3E291C, 0xFFB89652,
    ),
    BUCKLED_RIDING(
        "Buckled Boots", "Twin brass straps & heel spur", FootVisual.BUCKLED_RIDING,
        0.26f, 0.06f, 0.99f, 0xFF805D42, 0xFF3A2418, 0xFFD0A955,
    ),
    IRON_SHOD_BOOTS(
        "Iron-Shod Boots", "Steel toe cap & studded sole", FootVisual.IRON_SHOD_BOOTS,
        0.38f, 0.08f, 1.03f, 0xFF8E96A0, 0xFF3D2A1D, 0xFFC7A458,
    ),
    MAIL_SABATONS(
        "Mail Sabatons", "Ring-mail foot cover & leather", FootVisual.MAIL_SABATONS,
        0.48f, 0.08f, 1.05f, 0xFF8B919A, 0xFF44362B, 0xFFC0A05A,
    ),
    SOLDIER_SABATONS(
        "Soldier Sabatons", "Overlapping steel foot lames", FootVisual.SOLDIER_SABATONS,
        0.60f, 0.10f, 1.09f, 0xFF9FA7B2, 0xFF3B281B, 0xFFD6AE5A,
    ),
    BROAD_SABATONS(
        "Bear-Paw Sabatons", "Wide blunted duckbill steel toes", FootVisual.BROAD_SABATONS,
        0.72f, 0.14f, 1.13f, 0xFFAEB6C0, 0xFF38261A, 0xFFD6AE5A,
    ),
    GOTHIC_SABATONS(
        "Gothic Sabatons", "Articulated lames & heel plates", FootVisual.GOTHIC_SABATONS,
        0.80f, 0.14f, 1.15f, 0xFFC8CFD8, 0xFF332218, 0xFFD6AE5A,
    ),
    SPURRED_SABATONS(
        "Spurred Sabatons", "Knight steel shoes & rowel spurs", FootVisual.SPURRED_SABATONS,
        0.84f, 0.16f, 1.17f, 0xFFB8C0CC, 0xFF2E1E15, 0xFFE5C57B,
    ),
    POULAINE_SABATONS(
        "Poulaine Sabatons", "Long pointed gothic armored toes", FootVisual.POULAINE_SABATONS,
        0.86f, 0.16f, 1.18f, 0xFFD2D8E0, 0xFF281A14, 0xFFE2BE68,
    ),
    ROYAL_GILDED_BOOTS(
        "Royal Sabatons", "Gilded trims & golden spurs", FootVisual.ROYAL_GILDED_BOOTS,
        0.92f, 0.20f, 1.20f, 0xFF8F9FB5, 0xFF2E1A2A, 0xFFF0CB70,
    ),
}

@Immutable
data class ArmorLoadout(
    val helmet: HelmetPiece = HelmetPiece.BARE_COIF,
    val chestplate: ChestplatePiece = ChestplatePiece.LINEN_SHIRT,
    val leggings: LeggingsPiece = LeggingsPiece.WOOL_HOSE,
    val footings: FootingsPiece = FootingsPiece.WRAPPED_BOOTS,
) {
    val headProtection: Float get() = helmet.headArmor.coerceIn(0f, 0.94f)
    val neckProtection: Float get() = (helmet.neckArmor + chestplate.neckBonus).coerceIn(0f, 0.92f)
    val torsoProtection: Float get() = chestplate.torsoArmor.coerceIn(0f, 0.94f)
    val armsProtection: Float get() = chestplate.armsArmor.coerceIn(0f, 0.92f)
    val legsProtection: Float get() = (leggings.legsArmor * 0.72f + footings.footArmor * 0.28f).coerceIn(0f, 0.94f)

    val weightMultiplier: Float
        get() = (helmet.weight * 0.20f + chestplate.weight * 0.42f + leggings.weight * 0.24f + footings.weight * 0.14f)
            .coerceIn(0.88f, 1.48f)

    val poiseBonus: Float get() = footings.poiseBonus

    fun protectionFor(zone: HitZone): Float = when (zone) {
        HitZone.HEAD -> headProtection
        HitZone.NECK -> neckProtection
        HitZone.TORSO -> torsoProtection
        HitZone.ARMS -> armsProtection
        HitZone.LEGS -> legsProtection
    }

    val summaryLabel: String
        get() = "${helmet.displayName} • ${chestplate.displayName}"

    companion object {
        fun fromTier(tier: ArmorTier): ArmorLoadout = when (tier) {
            ArmorTier.PEASANT -> ArmorLoadout(
                helmet = HelmetPiece.BARE_COIF,
                chestplate = ChestplatePiece.LINEN_SHIRT,
                leggings = LeggingsPiece.WOOL_HOSE,
                footings = FootingsPiece.WRAPPED_BOOTS,
            )
            ArmorTier.COMMONER -> ArmorLoadout(
                helmet = HelmetPiece.KETTLE_HELM,
                chestplate = ChestplatePiece.QUILTED_GAMBESON,
                leggings = LeggingsPiece.PADDED_CHAUSSES,
                footings = FootingsPiece.CUFFED_BOOTS,
            )
            ArmorTier.SOLDIER -> ArmorLoadout(
                helmet = HelmetPiece.SALLET_OPEN,
                chestplate = ChestplatePiece.RIVETED_BRIGANDINE,
                leggings = LeggingsPiece.BRIGANDINE_LEGS,
                footings = FootingsPiece.SOLDIER_SABATONS,
            )
            ArmorTier.MAN_AT_ARMS -> ArmorLoadout(
                helmet = HelmetPiece.HOUNDSKULL,
                chestplate = ChestplatePiece.HALF_PLATE,
                leggings = LeggingsPiece.HALF_PLATE_LEGS,
                footings = FootingsPiece.BROAD_SABATONS,
            )
            ArmorTier.KNIGHT -> ArmorLoadout(
                helmet = HelmetPiece.ARMET,
                chestplate = ChestplatePiece.GOTHIC_CUIRASS,
                leggings = LeggingsPiece.GOTHIC_CUISSES,
                footings = FootingsPiece.GOTHIC_SABATONS,
            )
            ArmorTier.TEMPLAR -> ArmorLoadout(
                helmet = HelmetPiece.TEMPLAR_GREATHELM,
                chestplate = ChestplatePiece.TEMPLAR_SURCOAT,
                leggings = LeggingsPiece.MILANESE_LEGS,
                footings = FootingsPiece.SPURRED_SABATONS,
            )
            ArmorTier.EXECUTIONER -> ArmorLoadout(
                helmet = HelmetPiece.EXECUTIONER_MASK,
                chestplate = ChestplatePiece.EXECUTIONER_HARNESS,
                leggings = LeggingsPiece.CHARRED_GREAVES,
                footings = FootingsPiece.POULAINE_SABATONS,
            )
            ArmorTier.CHAMPION -> ArmorLoadout(
                helmet = HelmetPiece.CROWNED_JOUST,
                chestplate = ChestplatePiece.ROYAL_GILDED,
                leggings = LeggingsPiece.ROYAL_GILDED_LEGS,
                footings = FootingsPiece.ROYAL_GILDED_BOOTS,
            )
        }
    }
}
