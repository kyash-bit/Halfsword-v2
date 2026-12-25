package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.ArenaRenderer
import com.example.game.ArmorRenderer
import com.example.game.ArmorTier
import com.example.game.ChestplatePiece
import com.example.game.EnemyGenerator
import com.example.game.FootingsPiece
import com.example.game.HelmetPiece
import com.example.game.LeggingsPiece
import com.example.game.ProgressState
import com.example.game.WeaponCategory
import com.example.game.WeaponType
import com.example.ui.theme.ForgedGold
import com.example.ui.theme.IronBorder
import com.example.ui.theme.IronCharcoal
import com.example.ui.theme.IronObsidian
import com.example.ui.theme.IronSlate
import com.example.ui.theme.Oxblood
import com.example.ui.theme.ParchmentBright
import com.example.ui.theme.ParchmentDim
import com.example.ui.theme.ParchmentMuted

private enum class ArmoryTab(val label: String) {
    WEAPONS("WEAPONS"),
    ARMOR("ARMOR"),
    ENDLESS("ENDLESS"),
}

private enum class WeaponFilter(val label: String) {
    ALL("ALL"),
    SWORDS("SWORDS"),
    DAGGERS("DAGGERS"),
    BLUNT("BLUNT"),
    AXES("AXES"),
    POLEARMS("POLEARMS"),
    SHIELDS("SHIELDS"),
    AP("ARMOR-PEN"),
}

private enum class ArmorSubTab(val label: String) {
    HELMETS("HELMETS"),
    CHEST("CHEST"),
    LEGGINGS("LEGGINGS"),
    FOOTINGS("FOOTINGS"),
    SETS("FULL SETS"),
}

@Composable
fun ArmoryScreen(
    progress: ProgressState,
    onSelectWeapon: (WeaponType) -> Unit,
    onBuyWeapon: (WeaponType) -> Boolean,
    onSelectPlayerTier: (ArmorTier) -> Unit,
    onSelectHelmet: (HelmetPiece) -> Unit,
    onSelectChestplate: (ChestplatePiece) -> Unit,
    onSelectLeggings: (LeggingsPiece) -> Unit,
    onSelectFootings: (FootingsPiece) -> Unit,
    onStartTournament: () -> Unit,
    onStartLevel: (Int) -> Unit,
    onStartBout: (ArmorTier) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var activeTab by remember { mutableStateOf(ArmoryTab.WEAPONS) }
    var activeFilter by remember { mutableStateOf(WeaponFilter.ALL) }
    var activeArmorTab by remember { mutableStateOf(ArmorSubTab.HELMETS) }
    var previewWeapon by remember(progress.selectedWeapon) { mutableStateOf(progress.selectedWeapon) }
    var inspectedLevel by remember(progress.highestLevelReached) {
        mutableStateOf(progress.highestLevelReached)
    }

    val renderer = remember { ArenaRenderer() }
    var frameTimeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(activeTab) {
        if (activeTab == ArmoryTab.ARMOR || activeTab == ArmoryTab.ENDLESS) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { nanos ->
                    if (lastNanos != 0L) {
                        frameTimeSec += ((nanos - lastNanos) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
                    }
                    lastNanos = nanos
                }
            }
        }
    }

    val filteredWeapons = remember(activeFilter) {
        when (activeFilter) {
            WeaponFilter.ALL -> WeaponType.entries
            WeaponFilter.SWORDS -> WeaponType.entries.filter { it.category == WeaponCategory.SWORDS }
            WeaponFilter.DAGGERS -> WeaponType.entries.filter { it.category == WeaponCategory.DAGGERS }
            WeaponFilter.BLUNT -> WeaponType.entries.filter { it.category == WeaponCategory.BLUNT }
            WeaponFilter.AXES -> WeaponType.entries.filter { it.category == WeaponCategory.AXES }
            WeaponFilter.POLEARMS -> WeaponType.entries.filter { it.category == WeaponCategory.POLEARMS }
            WeaponFilter.SHIELDS -> WeaponType.entries.filter { it.hasShield }
            WeaponFilter.AP -> WeaponType.entries.filter { it.armorPen >= 0.65f }
        }
    }

    val upcomingLevels = remember(progress.highestLevelReached) {
        val base = progress.highestLevelReached.coerceAtLeast(1)
        (0..5).map { EnemyGenerator.forLevel(base + it) }
    }
    val inspectedProfile = remember(inspectedLevel) {
        EnemyGenerator.forLevel(inspectedLevel.coerceAtLeast(1))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(colors = listOf(IronCharcoal, IronObsidian)),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Compact landscape header with inline tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("armory_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = ForgedGold,
                )
            }

            Text(
                text = stringResource(R.string.action_armory),
                style = MaterialTheme.typography.titleLarge,
                color = ParchmentBright,
            )

            Spacer(modifier = Modifier.width(6.dp))

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArmoryTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val totalArmorPieces = HelmetPiece.entries.size + ChestplatePiece.entries.size +
                        LeggingsPiece.entries.size + FootingsPiece.entries.size
                    val countSuffix = when (tab) {
                        ArmoryTab.WEAPONS -> " (${WeaponType.entries.size})"
                        ArmoryTab.ARMOR -> " ($totalArmorPieces)"
                        ArmoryTab.ENDLESS -> " ∞"
                    }
                    Surface(
                        onClick = { activeTab = tab },
                        shape = RoundedCornerShape(4.dp),
                        color = if (selected) Oxblood else IronObsidian.copy(alpha = 0.72f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) ForgedGold else IronBorder,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("armory_tab_${tab.name.lowercase()}"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp),
                        ) {
                            Text(
                                text = "${tab.label}$countSuffix",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) ParchmentBright else ParchmentMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(4.dp),
                color = IronObsidian.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.8f)),
                modifier = Modifier.testTag("armory_gold_badge"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Paid,
                        contentDescription = "Gold",
                        tint = ForgedGold,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${progress.gold} G",
                        style = MaterialTheme.typography.labelMedium,
                        color = ForgedGold,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(4.dp),
                color = IronObsidian.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.45f)),
            ) {
                Text(
                    text = "LVL ${progress.highestLevelReached}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ForgedGold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        // Main landscape two-pane Armory workshop
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // LEFT PANE: Live Inspection Showcase
            val isWeaponTab = activeTab == ArmoryTab.WEAPONS
            val isEndlessTab = activeTab == ArmoryTab.ENDLESS
            val previewWeaponOwned = progress.isWeaponOwned(previewWeapon)
            val canAffordPreview = progress.gold >= previewWeapon.priceGold
            val showBuyAction = isWeaponTab && !previewWeaponOwned
            ShowcasePanel(
                renderer = renderer,
                frameTimeSec = frameTimeSec,
                showFighter = !isWeaponTab,
                previewTier = if (isEndlessTab) inspectedProfile.baseTier else progress.selectedPlayerTier,
                previewWeapon = when {
                    isEndlessTab -> inspectedProfile.weapon
                    isWeaponTab -> previewWeapon
                    else -> progress.selectedWeapon
                },
                previewEnemy = if (isEndlessTab) inspectedProfile else null,
                previewLoadout = if (isEndlessTab) inspectedProfile.armorLoadout else progress.armorLoadout,
                title = when (activeTab) {
                    ArmoryTab.WEAPONS -> previewWeapon.displayName
                    ArmoryTab.ARMOR -> when (activeArmorTab) {
                        ArmorSubTab.HELMETS -> progress.selectedHelmet.displayName
                        ArmorSubTab.CHEST -> progress.selectedChestplate.displayName
                        ArmorSubTab.LEGGINGS -> progress.selectedLeggings.displayName
                        ArmorSubTab.FOOTINGS -> progress.selectedFootings.displayName
                        ArmorSubTab.SETS -> "TIER ${progress.selectedPlayerTier.tierNumber} • ${progress.selectedPlayerTier.title}"
                    }
                    ArmoryTab.ENDLESS -> inspectedProfile.name
                },
                subtitle = when (activeTab) {
                    ArmoryTab.WEAPONS -> if (previewWeaponOwned) {
                        previewWeapon.shortDesc
                    } else {
                        "LOCKED • ${previewWeapon.priceGold} G  •  ${previewWeapon.shortDesc}"
                    }
                    ArmoryTab.ARMOR -> "${progress.selectedHelmet.displayName} • ${progress.selectedChestplate.displayName} • ${progress.selectedFootings.displayName}"
                    ArmoryTab.ENDLESS -> "LVL ${inspectedProfile.level} • ${inspectedProfile.rankTitle} • ${inspectedProfile.weapon.displayName}"
                },
                ctaLabel = when {
                    showBuyAction && canAffordPreview -> "BUY • ${previewWeapon.priceGold} G"
                    showBuyAction -> "NEED ${previewWeapon.priceGold} G"
                    isEndlessTab -> "FIGHT LVL ${inspectedProfile.level}"
                    else -> "FIGHT LVL ${progress.highestLevelReached}"
                },
                ctaTag = if (showBuyAction) "armory_buy_weapon_button" else "armory_fight_button",
                ctaEnabled = if (showBuyAction) canAffordPreview else true,
                ctaContainerColor = if (showBuyAction) ForgedGold else Oxblood,
                onCtaClick = {
                    when {
                        showBuyAction -> {
                            onBuyWeapon(previewWeapon)
                        }
                        isEndlessTab -> onStartLevel(inspectedProfile.level)
                        else -> onStartTournament()
                    }
                },
                secondaryCtaLabel = if (showBuyAction) "FIGHT LVL ${progress.highestLevelReached}" else null,
                secondaryCtaTag = "armory_fight_button",
                onSecondaryCtaClick = if (showBuyAction) onStartTournament else null,
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight(),
            )

            // RIGHT PANE: Filterable Weapon Grid / Armor Grid / Endless Gauntlet Ladder
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (activeTab) {
                    ArmoryTab.WEAPONS -> {
                        // Weapon category filter chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            WeaponFilter.entries.forEach { filter ->
                                val active = filter == activeFilter
                                Surface(
                                    onClick = { activeFilter = filter },
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (active) ForgedGold.copy(alpha = 0.22f) else IronCharcoal,
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) ForgedGold else IronBorder,
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("weapon_filter_${filter.name.lowercase()}"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                    ) {
                                        Text(
                                            text = filter.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (active) ForgedGold else ParchmentMuted,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 4.dp),
                        ) {
                            items(filteredWeapons, key = { it.name }) { weapon ->
                                val owned = progress.isWeaponOwned(weapon)
                                WeaponGridCard(
                                    renderer = renderer,
                                    weapon = weapon,
                                    isSelected = weapon == progress.selectedWeapon,
                                    isPreviewed = weapon == previewWeapon,
                                    isOwned = owned,
                                    canAfford = progress.gold >= weapon.priceGold,
                                    tunicColorHex = progress.selectedPlayerTier.tunicColorHex,
                                    metalTintHex = progress.selectedPlayerTier.metalTintHex,
                                    onClick = {
                                        previewWeapon = weapon
                                        if (owned) {
                                            onSelectWeapon(weapon)
                                        }
                                    },
                                )
                            }
                        }
                    }

                    ArmoryTab.ARMOR -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ArmorSubTab.entries.forEach { sub ->
                                val active = sub == activeArmorTab
                                val subCount = when (sub) {
                                    ArmorSubTab.HELMETS -> HelmetPiece.entries.size
                                    ArmorSubTab.CHEST -> ChestplatePiece.entries.size
                                    ArmorSubTab.LEGGINGS -> LeggingsPiece.entries.size
                                    ArmorSubTab.FOOTINGS -> FootingsPiece.entries.size
                                    ArmorSubTab.SETS -> ArmorTier.entries.size
                                }
                                Surface(
                                    onClick = { activeArmorTab = sub },
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (active) ForgedGold.copy(alpha = 0.22f) else IronCharcoal,
                                    border = BorderStroke(1.dp, if (active) ForgedGold else IronBorder),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("armor_subtab_${sub.name.lowercase()}"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                    ) {
                                        Text(
                                            text = "${sub.label} ($subCount)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (active) ForgedGold else ParchmentMuted,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 4.dp),
                        ) {
                            when (activeArmorTab) {
                                ArmorSubTab.HELMETS -> items(HelmetPiece.entries, key = { it.name }) { piece ->
                                    ArmorPieceCard(
                                        name = piece.displayName,
                                        desc = piece.shortDesc,
                                        armorValue = piece.headArmor,
                                        weight = piece.weight,
                                        isSelected = piece == progress.selectedHelmet,
                                        tag = "helmet_card_${piece.name.lowercase()}",
                                        onClick = { onSelectHelmet(piece) },
                                        drawIcon = { with(ArmorRenderer) { drawHelmetIcon(piece) } },
                                    )
                                }
                                ArmorSubTab.CHEST -> items(ChestplatePiece.entries, key = { it.name }) { piece ->
                                    ArmorPieceCard(
                                        name = piece.displayName,
                                        desc = piece.shortDesc,
                                        armorValue = piece.torsoArmor,
                                        weight = piece.weight,
                                        isSelected = piece == progress.selectedChestplate,
                                        tag = "chest_card_${piece.name.lowercase()}",
                                        onClick = { onSelectChestplate(piece) },
                                        drawIcon = { with(ArmorRenderer) { drawChestplateIcon(piece) } },
                                    )
                                }
                                ArmorSubTab.LEGGINGS -> items(LeggingsPiece.entries, key = { it.name }) { piece ->
                                    ArmorPieceCard(
                                        name = piece.displayName,
                                        desc = piece.shortDesc,
                                        armorValue = piece.legsArmor,
                                        weight = piece.weight,
                                        isSelected = piece == progress.selectedLeggings,
                                        tag = "leggings_card_${piece.name.lowercase()}",
                                        onClick = { onSelectLeggings(piece) },
                                        drawIcon = { with(ArmorRenderer) { drawLeggingsIcon(piece) } },
                                    )
                                }
                                ArmorSubTab.FOOTINGS -> items(FootingsPiece.entries, key = { it.name }) { piece ->
                                    ArmorPieceCard(
                                        name = piece.displayName,
                                        desc = piece.shortDesc,
                                        armorValue = piece.footArmor,
                                        weight = piece.weight,
                                        isSelected = piece == progress.selectedFootings,
                                        tag = "footings_card_${piece.name.lowercase()}",
                                        onClick = { onSelectFootings(piece) },
                                        drawIcon = { with(ArmorRenderer) { drawFootingsIcon(piece) } },
                                    )
                                }
                                ArmorSubTab.SETS -> items(ArmorTier.entries, key = { it.name }) { tier ->
                                    val isSelected = tier == progress.selectedPlayerTier
                                    ArmorGridCard(
                                        tier = tier,
                                        isUnlocked = true,
                                        isSelected = isSelected,
                                        onSelect = { onSelectPlayerTier(tier) },
                                        onDuel = { onStartBout(tier) },
                                    )
                                }
                            }
                        }
                    }

                    ArmoryTab.ENDLESS -> {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = IronSlate,
                            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("endless_lists_card"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "INFINITE GAUNTLET",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ForgedGold,
                                    )
                                    Text(
                                        text = "Current: Lvl ${progress.highestLevelReached}  •  Best cleared: ${progress.bestLevelCleared}  •  Boss every 5 lvls",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ParchmentMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (progress.highestLevelReached > 1) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = IronObsidian,
                                        border = BorderStroke(1.dp, IronBorder),
                                        onClick = { onStartLevel(1) },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("endless_restart_button"),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                        ) {
                                            Text(
                                                text = "START LVL 1",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ParchmentMuted,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 4.dp),
                        ) {
                            items(upcomingLevels, key = { it.level }) { profile ->
                                EndlessChallengerRow(
                                    profile = profile,
                                    isSelected = profile.level == inspectedLevel,
                                    isCurrent = profile.level == progress.highestLevelReached,
                                    onInspect = { inspectedLevel = profile.level },
                                    onFight = { onStartLevel(profile.level) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
