package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.outlined.Hardware
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.ArenaRenderer
import com.example.game.ArmorLoadout
import com.example.game.ArmorTier
import com.example.game.ChestplatePiece
import com.example.game.FootingsPiece
import com.example.game.GameViewModel
import com.example.game.HelmetPiece
import com.example.game.LeggingsPiece
import com.example.game.WeaponType
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.ForgedGold
import com.example.ui.theme.IronBorder
import com.example.ui.theme.IronCharcoal
import com.example.ui.theme.IronObsidian
import com.example.ui.theme.IronSlate
import com.example.ui.theme.Oxblood
import com.example.ui.theme.ParchmentBright
import com.example.ui.theme.ParchmentDim
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.SteelLight
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class LocalArmoryTab(val label: String, val icon: ImageVector) {
    WEAPONS("WEAPONS", Icons.Default.SportsMartialArts),
    HELMET("HELM", Icons.Default.Shield),
    CHEST("CHEST", Icons.Default.Checkroom),
    LEGS("LEGS", Icons.Default.Layers),
    FEET("BOOTS", Icons.Default.DirectionsRun),
    SETS("SETS", Icons.Outlined.Hardware),
}

@Composable
fun LocalArmoryScreen(
    savedSetup: GameViewModel.LocalBoutSetup,
    onSetupChanged: (GameViewModel.LocalBoutSetup) -> Unit,
    onStartLocalBout: () -> Unit,
    onBack: () -> Unit,
) {
    val renderer = remember { ArenaRenderer() }
    var frameTimeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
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

    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(IronObsidian, IronCharcoal, IronObsidian),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("local_armory_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = ForgedGold,
                        )
                    }
                    Column {
                        Text(
                            text = "SPLIT ARMORY",
                            style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.sp),
                            color = ForgedGold,
                            maxLines = 1,
                        )
                        Text(
                            text = if (savedSetup.twoPlayer) {
                                "Both knights equip live side by side  •  All gear unlocked"
                            } else {
                                "Customize knight & AI opponent  •  All gear unlocked"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Button(
                    onClick = onStartLocalBout,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Oxblood,
                        contentColor = ParchmentBright,
                    ),
                    border = BorderStroke(1.5.dp, ForgedGold),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("local_armory_start_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SportsMartialArts,
                        contentDescription = null,
                        tint = ForgedGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (savedSetup.twoPlayer) "START DUEL" else "START SKIRMISH",
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
                        maxLines = 1,
                    )
                }
            }

            // 50/50 split-screen armory panes
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SplitArmoryPane(
                    cornerLabel = "P1",
                    fighterName = savedSetup.p1Name,
                    accent = ForgedGold,
                    renderer = renderer,
                    frameTimeSec = frameTimeSec,
                    tier = savedSetup.p1Tier,
                    weapon = savedSetup.p1Weapon,
                    loadout = savedSetup.p1Loadout,
                    onSelectWeapon = { onSetupChanged(savedSetup.copy(p1Weapon = it)) },
                    onSelectTier = { tier ->
                        onSetupChanged(
                            savedSetup.copy(
                                p1Tier = tier,
                                p1Loadout = ArmorLoadout.fromTier(tier),
                            ),
                        )
                    },
                    onSelectHelmet = {
                        onSetupChanged(savedSetup.copy(p1Loadout = savedSetup.p1Loadout.copy(helmet = it)))
                    },
                    onSelectChest = {
                        onSetupChanged(savedSetup.copy(p1Loadout = savedSetup.p1Loadout.copy(chestplate = it)))
                    },
                    onSelectLegs = {
                        onSetupChanged(savedSetup.copy(p1Loadout = savedSetup.p1Loadout.copy(leggings = it)))
                    },
                    onSelectFeet = {
                        onSetupChanged(savedSetup.copy(p1Loadout = savedSetup.p1Loadout.copy(footings = it)))
                    },
                    onRandomize = {
                        onSetupChanged(
                            savedSetup.copy(
                                p1Weapon = WeaponType.entries[Random.nextInt(WeaponType.entries.size)],
                                p1Loadout = ArmorLoadout(
                                    helmet = HelmetPiece.entries[Random.nextInt(HelmetPiece.entries.size)],
                                    chestplate = ChestplatePiece.entries[Random.nextInt(ChestplatePiece.entries.size)],
                                    leggings = LeggingsPiece.entries[Random.nextInt(LeggingsPiece.entries.size)],
                                    footings = FootingsPiece.entries[Random.nextInt(FootingsPiece.entries.size)],
                                ),
                            ),
                        )
                    },
                    tagPrefix = "local_armory_p1",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )

                VerticalDivider(
                    color = ForgedGold.copy(alpha = 0.28f),
                    modifier = Modifier.fillMaxHeight(0.94f),
                )

                SplitArmoryPane(
                    cornerLabel = if (savedSetup.twoPlayer) "P2" else "AI",
                    fighterName = savedSetup.p2Name,
                    accent = ArterialCrimson,
                    renderer = renderer,
                    frameTimeSec = frameTimeSec,
                    tier = savedSetup.p2Tier,
                    weapon = savedSetup.p2Weapon,
                    loadout = savedSetup.p2Loadout,
                    onSelectWeapon = { onSetupChanged(savedSetup.copy(p2Weapon = it)) },
                    onSelectTier = { tier ->
                        onSetupChanged(
                            savedSetup.copy(
                                p2Tier = tier,
                                p2Loadout = ArmorLoadout.fromTier(tier),
                            ),
                        )
                    },
                    onSelectHelmet = {
                        onSetupChanged(savedSetup.copy(p2Loadout = savedSetup.p2Loadout.copy(helmet = it)))
                    },
                    onSelectChest = {
                        onSetupChanged(savedSetup.copy(p2Loadout = savedSetup.p2Loadout.copy(chestplate = it)))
                    },
                    onSelectLegs = {
                        onSetupChanged(savedSetup.copy(p2Loadout = savedSetup.p2Loadout.copy(leggings = it)))
                    },
                    onSelectFeet = {
                        onSetupChanged(savedSetup.copy(p2Loadout = savedSetup.p2Loadout.copy(footings = it)))
                    },
                    onRandomize = {
                        onSetupChanged(
                            savedSetup.copy(
                                p2Weapon = WeaponType.entries[Random.nextInt(WeaponType.entries.size)],
                                p2Loadout = ArmorLoadout(
                                    helmet = HelmetPiece.entries[Random.nextInt(HelmetPiece.entries.size)],
                                    chestplate = ChestplatePiece.entries[Random.nextInt(ChestplatePiece.entries.size)],
                                    leggings = LeggingsPiece.entries[Random.nextInt(LeggingsPiece.entries.size)],
                                    footings = FootingsPiece.entries[Random.nextInt(FootingsPiece.entries.size)],
                                ),
                            ),
                        )
                    },
                    tagPrefix = "local_armory_p2",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun SplitArmoryPane(
    cornerLabel: String,
    fighterName: String,
    accent: Color,
    renderer: ArenaRenderer,
    frameTimeSec: Float,
    tier: ArmorTier,
    weapon: WeaponType,
    loadout: ArmorLoadout,
    onSelectWeapon: (WeaponType) -> Unit,
    onSelectTier: (ArmorTier) -> Unit,
    onSelectHelmet: (HelmetPiece) -> Unit,
    onSelectChest: (ChestplatePiece) -> Unit,
    onSelectLegs: (LeggingsPiece) -> Unit,
    onSelectFeet: (FootingsPiece) -> Unit,
    onRandomize: () -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    var activeTabName by rememberSaveable(tagPrefix) { mutableStateOf(LocalArmoryTab.WEAPONS.name) }
    val activeTab = LocalArmoryTab.entries.find { it.name == activeTabName } ?: LocalArmoryTab.WEAPONS

    val avgArmorPct = (
        (loadout.headProtection + loadout.neckProtection + loadout.torsoProtection + loadout.armsProtection + loadout.legsProtection) / 5f * 100f
        ).roundToInt()
    val wtText = "${((loadout.weightMultiplier * 100f).roundToInt() / 100f)}x"

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = IronCharcoal.copy(alpha = 0.92f),
        border = BorderStroke(1.25.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Pane Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = accent.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, accent),
                    ) {
                        Text(
                            text = cornerLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = fighterName.ifBlank { cornerLabel },
                        style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.sp),
                        color = ParchmentBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "DEF $avgArmorPct%  •  WT $wtText",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentMuted,
                        maxLines = 1,
                    )
                    IconButton(
                        onClick = onRandomize,
                        modifier = Modifier.testTag("${tagPrefix}_random_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Casino,
                            contentDescription = "Randomize $cornerLabel loadout",
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Live Fighter Preview + 5-zone protection strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .fillMaxHeight()
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(IronSlate, IronObsidian),
                            ),
                            shape = RoundedCornerShape(6.dp),
                        ),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                    ) {
                        with(renderer) {
                            renderFighterPreview(
                                tier = tier,
                                weapon = weapon,
                                enemyProfile = null,
                                loadout = loadout,
                                frameTimeSec = frameTimeSec,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = weapon.displayName,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ZoneStatBar("HEAD", loadout.headProtection, accent)
                    ZoneStatBar("NECK", loadout.neckProtection, accent)
                    ZoneStatBar("TORSO", loadout.torsoProtection, accent)
                    ZoneStatBar("ARMS", loadout.armsProtection, SteelLight)
                    ZoneStatBar("LEGS", loadout.legsProtection, SteelLight)
                }
            }

            HorizontalDivider(color = IronBorder.copy(alpha = 0.7f))

            // Independent category tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                for (tab in LocalArmoryTab.entries) {
                    val selected = tab == activeTab
                    Surface(
                        onClick = { activeTabName = tab.name },
                        shape = RoundedCornerShape(5.dp),
                        color = if (selected) accent.copy(alpha = 0.22f) else IronObsidian.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, if (selected) accent else IronBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("${tagPrefix}_tab_${tab.name.lowercase()}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp),
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = if (selected) accent else ParchmentDim,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                ),
                                color = if (selected) ParchmentBright else ParchmentMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Item grid for active tab
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when (activeTab) {
                    LocalArmoryTab.WEAPONS -> {
                        items(WeaponType.entries, key = { it.name }) { item ->
                            val selected = item == weapon
                            val detail = buildString {
                                append("Cut ${(item.cutDamage * 100).roundToInt()}")
                                append(" • Blunt ${(item.bluntDamage * 100).roundToInt()}")
                            }
                            SplitArmoryItemCard(
                                title = item.displayName,
                                subtitle = detail,
                                selected = selected,
                                accent = accent,
                                onClick = { onSelectWeapon(item) },
                                tag = "${tagPrefix}_weapon_${item.name.lowercase()}",
                            )
                        }
                    }
                    LocalArmoryTab.HELMET -> {
                        items(HelmetPiece.entries, key = { it.name }) { item ->
                            SplitArmoryItemCard(
                                title = item.displayName,
                                subtitle = "Head ${(item.headArmor * 100).roundToInt()}% • Neck ${(item.neckArmor * 100).roundToInt()}%",
                                selected = item == loadout.helmet,
                                accent = accent,
                                onClick = { onSelectHelmet(item) },
                                tag = "${tagPrefix}_helm_${item.name.lowercase()}",
                            )
                        }
                    }
                    LocalArmoryTab.CHEST -> {
                        items(ChestplatePiece.entries, key = { it.name }) { item ->
                            SplitArmoryItemCard(
                                title = item.displayName,
                                subtitle = "Torso ${(item.torsoArmor * 100).roundToInt()}% • Arms ${(item.armsArmor * 100).roundToInt()}%",
                                selected = item == loadout.chestplate,
                                accent = accent,
                                onClick = { onSelectChest(item) },
                                tag = "${tagPrefix}_chest_${item.name.lowercase()}",
                            )
                        }
                    }
                    LocalArmoryTab.LEGS -> {
                        items(LeggingsPiece.entries, key = { it.name }) { item ->
                            SplitArmoryItemCard(
                                title = item.displayName,
                                subtitle = "Legs ${(item.legsArmor * 100).roundToInt()}%",
                                selected = item == loadout.leggings,
                                accent = accent,
                                onClick = { onSelectLegs(item) },
                                tag = "${tagPrefix}_legs_${item.name.lowercase()}",
                            )
                        }
                    }
                    LocalArmoryTab.FEET -> {
                        items(FootingsPiece.entries, key = { it.name }) { item ->
                            SplitArmoryItemCard(
                                title = item.displayName,
                                subtitle = "Foot ${(item.footArmor * 100).roundToInt()}% • Poise +${(item.poiseBonus * 100).roundToInt()}",
                                selected = item == loadout.footings,
                                accent = accent,
                                onClick = { onSelectFeet(item) },
                                tag = "${tagPrefix}_feet_${item.name.lowercase()}",
                            )
                        }
                    }
                    LocalArmoryTab.SETS -> {
                        items(ArmorTier.entries, key = { it.name }) { item ->
                            val presetLoadout = remember(item) { ArmorLoadout.fromTier(item) }
                            val matchesPreset = loadout == presetLoadout
                            SplitArmoryItemCard(
                                title = item.title,
                                subtitle = "Tier ${item.tierNumber} Full Set",
                                selected = matchesPreset,
                                accent = accent,
                                onClick = { onSelectTier(item) },
                                tag = "${tagPrefix}_set_${item.name.lowercase()}",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoneStatBar(
    label: String,
    value: Float,
    color: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ParchmentDim,
            modifier = Modifier.width(38.dp),
            maxLines = 1,
        )
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            color = color,
            trackColor = IronObsidian,
            modifier = Modifier
                .weight(1f)
                .height(4.dp),
        )
        Text(
            text = "${(value * 100).roundToInt()}",
            style = MaterialTheme.typography.labelSmall,
            color = ParchmentMuted,
            modifier = Modifier.width(22.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun SplitArmoryItemCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else IronObsidian.copy(alpha = 0.78f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else IronBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) ParchmentBright else ParchmentMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) accent else ParchmentDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Equipped",
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
