package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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

private enum class ArmoryViewMode {
    P1,
    SPLIT,
    P2,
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(IronObsidian, IronCharcoal, IronObsidian),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        val screenWidth = maxWidth
        val defaultMode = if (screenWidth >= 900.dp) ArmoryViewMode.SPLIT else ArmoryViewMode.P1
        var viewModeName by rememberSaveable { mutableStateOf("") }
        val viewMode = ArmoryViewMode.entries.find { it.name == viewModeName } ?: defaultMode
        val p2Label = if (savedSetup.twoPlayer) "P2" else "AI"

        val randomizeP1 = {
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
        }
        val randomizeP2 = {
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
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Top bar: horizontally scrollable so nothing squeezes or vanishes at any UI scale
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val topMaxWidth = maxWidth
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .widthIn(min = topMaxWidth),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                                text = "ARMORY",
                                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 2.sp),
                                color = ForgedGold,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Text(
                                text = if (savedSetup.twoPlayer) "All gear unlocked" else "Knight & AI • All unlocked",
                                style = MaterialTheme.typography.labelSmall,
                                color = ParchmentMuted,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // P1 / SPLIT / P2(AI) focus switcher
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ArmoryModeChip(
                            label = "P1",
                            selected = viewMode == ArmoryViewMode.P1,
                            accent = ForgedGold,
                            onClick = { viewModeName = ArmoryViewMode.P1.name },
                            tag = "local_armory_mode_p1",
                        )
                        ArmoryModeChip(
                            label = "SPLIT",
                            icon = Icons.Default.ViewAgenda,
                            selected = viewMode == ArmoryViewMode.SPLIT,
                            accent = ParchmentBright,
                            onClick = { viewModeName = ArmoryViewMode.SPLIT.name },
                            tag = "local_armory_mode_split",
                        )
                        ArmoryModeChip(
                            label = p2Label,
                            selected = viewMode == ArmoryViewMode.P2,
                            accent = ArterialCrimson,
                            onClick = { viewModeName = ArmoryViewMode.P2.name },
                            tag = "local_armory_mode_p2",
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = onStartLocalBout,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Oxblood,
                            contentColor = ParchmentBright,
                        ),
                        border = BorderStroke(1.5.dp, ForgedGold),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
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
                            text = if (savedSetup.twoPlayer) "START DUEL" else "START",
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            when (viewMode) {
                ArmoryViewMode.P1 -> {
                    FocusedArmoryPane(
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
                        onRandomize = randomizeP1,
                        onSwitchSplit = { viewModeName = ArmoryViewMode.SPLIT.name },
                        tagPrefix = "local_armory_p1",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }

                ArmoryViewMode.P2 -> {
                    FocusedArmoryPane(
                        cornerLabel = p2Label,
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
                        onRandomize = randomizeP2,
                        onSwitchSplit = { viewModeName = ArmoryViewMode.SPLIT.name },
                        tagPrefix = "local_armory_p2",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }

                ArmoryViewMode.SPLIT -> {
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
                            onRandomize = randomizeP1,
                            onExpand = { viewModeName = ArmoryViewMode.P1.name },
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
                            cornerLabel = p2Label,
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
                            onRandomize = randomizeP2,
                            onExpand = { viewModeName = ArmoryViewMode.P2.name },
                            tagPrefix = "local_armory_p2",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArmoryModeChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    tag: String,
    icon: ImageVector? = null,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else IronObsidian.copy(alpha = 0.78f),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else IronBorder),
        modifier = Modifier
            .height(48.dp)
            .widthIn(min = 52.dp)
            .testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accent else ParchmentDim,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = 0.8.sp,
                ),
                color = if (selected) ParchmentBright else ParchmentMuted,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Full-width single-fighter view with left preview rail and full-height gear grid
 * so players can comfortably inspect and select gear even on compact phones.
 */
@Composable
private fun FocusedArmoryPane(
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
    onSwitchSplit: () -> Unit,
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
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
        ) {
            val previewRailWidth = (maxWidth * 0.28f).coerceIn(155.dp, 230.dp)

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Left rail: Live preview + stats + quick actions
                Column(
                    modifier = Modifier
                        .width(previewRailWidth)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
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
                                style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.8.sp),
                                color = ParchmentBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = onRandomize,
                            modifier = Modifier.testTag("${tagPrefix}_random_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Casino,
                                contentDescription = "Randomize $cornerLabel loadout",
                                tint = accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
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
                                .padding(6.dp),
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

                    Text(
                        text = weapon.displayName,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "DEF $avgArmorPct%  •  WT $wtText",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentMuted,
                        maxLines = 1,
                    )

                    ZoneStatBar("HEAD", loadout.headProtection, accent)
                    ZoneStatBar("NECK", loadout.neckProtection, accent)
                    ZoneStatBar("TORSO", loadout.torsoProtection, accent)
                    ZoneStatBar("ARMS", loadout.armsProtection, SteelLight)
                    ZoneStatBar("LEGS", loadout.legsProtection, SteelLight)

                    Spacer(modifier = Modifier.height(2.dp))

                    Surface(
                        onClick = onSwitchSplit,
                        shape = RoundedCornerShape(5.dp),
                        color = IronObsidian.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, IronBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("${tagPrefix}_split_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            modifier = Modifier.padding(horizontal = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloseFullscreen,
                                contentDescription = null,
                                tint = ParchmentMuted,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "COMPARE SPLIT",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                                color = ParchmentMuted,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                VerticalDivider(color = IronBorder.copy(alpha = 0.65f))

                // Right area: full-height tabs + spacious gear grid
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ArmoryCategoryTabs(
                        activeTab = activeTab,
                        accent = accent,
                        tagPrefix = tagPrefix,
                        onSelectTab = { activeTabName = it.name },
                    )

                    ArmoryItemGrid(
                        activeTab = activeTab,
                        weapon = weapon,
                        loadout = loadout,
                        accent = accent,
                        tagPrefix = tagPrefix,
                        minCardWidth = 156.dp,
                        cardHeight = 64.dp,
                        onSelectWeapon = onSelectWeapon,
                        onSelectTier = onSelectTier,
                        onSelectHelmet = onSelectHelmet,
                        onSelectChest = onSelectChest,
                        onSelectLegs = onSelectLegs,
                        onSelectFeet = onSelectFeet,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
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
    onExpand: () -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    var activeTabName by rememberSaveable(tagPrefix) { mutableStateOf(LocalArmoryTab.WEAPONS.name) }
    var showPreview by rememberSaveable(tagPrefix) { mutableStateOf(true) }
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
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
        ) {
            val isShort = maxHeight < 360.dp

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Pane Header with preview toggle + expand-to-full button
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
                            style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.8.sp),
                            color = ParchmentBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        IconButton(
                            onClick = { showPreview = !showPreview },
                            modifier = Modifier.testTag("${tagPrefix}_preview_toggle"),
                        ) {
                            Icon(
                                imageVector = if (showPreview) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Toggle $cornerLabel preview",
                                tint = ParchmentMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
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
                        IconButton(
                            onClick = onExpand,
                            modifier = Modifier.testTag("${tagPrefix}_expand_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInFull,
                                contentDescription = "Expand $cornerLabel armory",
                                tint = accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                if (showPreview) {
                    val previewHeight = if (isShort) 76.dp else 96.dp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(previewHeight),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(if (isShort) 68.dp else 88.dp)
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = weapon.displayName,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "DEF $avgArmorPct% • $wtText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ParchmentMuted,
                                    maxLines = 1,
                                )
                            }
                            if (isShort) {
                                ZoneStatBar("HEAD", loadout.headProtection, accent)
                                ZoneStatBar("TORSO", loadout.torsoProtection, accent)
                                ZoneStatBar("LIMBS", (loadout.armsProtection + loadout.legsProtection) / 2f, SteelLight)
                            } else {
                                ZoneStatBar("HEAD", loadout.headProtection, accent)
                                ZoneStatBar("NECK", loadout.neckProtection, accent)
                                ZoneStatBar("TORSO", loadout.torsoProtection, accent)
                                ZoneStatBar("ARMS", loadout.armsProtection, SteelLight)
                                ZoneStatBar("LEGS", loadout.legsProtection, SteelLight)
                            }
                        }
                    }
                }

                HorizontalDivider(color = IronBorder.copy(alpha = 0.7f))

                ArmoryCategoryTabs(
                    activeTab = activeTab,
                    accent = accent,
                    tagPrefix = tagPrefix,
                    onSelectTab = { activeTabName = it.name },
                )

                ArmoryItemGrid(
                    activeTab = activeTab,
                    weapon = weapon,
                    loadout = loadout,
                    accent = accent,
                    tagPrefix = tagPrefix,
                    minCardWidth = 136.dp,
                    cardHeight = 62.dp,
                    onSelectWeapon = onSelectWeapon,
                    onSelectTier = onSelectTier,
                    onSelectHelmet = onSelectHelmet,
                    onSelectChest = onSelectChest,
                    onSelectLegs = onSelectLegs,
                    onSelectFeet = onSelectFeet,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ArmoryCategoryTabs(
    activeTab: LocalArmoryTab,
    accent: Color,
    tagPrefix: String,
    onSelectTab: (LocalArmoryTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        for (tab in LocalArmoryTab.entries) {
            val selected = tab == activeTab
            Surface(
                onClick = { onSelectTab(tab) },
                shape = RoundedCornerShape(5.dp),
                color = if (selected) accent.copy(alpha = 0.22f) else IronObsidian.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, if (selected) accent else IronBorder),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("${tagPrefix}_tab_${tab.name.lowercase()}"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 11.dp),
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = if (selected) accent else ParchmentDim,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = if (selected) ParchmentBright else ParchmentMuted,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ArmoryItemGrid(
    activeTab: LocalArmoryTab,
    weapon: WeaponType,
    loadout: ArmorLoadout,
    accent: Color,
    tagPrefix: String,
    minCardWidth: androidx.compose.ui.unit.Dp,
    cardHeight: androidx.compose.ui.unit.Dp,
    onSelectWeapon: (WeaponType) -> Unit,
    onSelectTier: (ArmorTier) -> Unit,
    onSelectHelmet: (HelmetPiece) -> Unit,
    onSelectChest: (ChestplatePiece) -> Unit,
    onSelectLegs: (LeggingsPiece) -> Unit,
    onSelectFeet: (FootingsPiece) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = minCardWidth),
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        when (activeTab) {
            LocalArmoryTab.WEAPONS -> {
                items(WeaponType.entries, key = { it.name }) { item ->
                    val selected = item == weapon
                    val detail = "Cut ${(item.cutDamage * 100).roundToInt()} • Blunt ${(item.bluntDamage * 100).roundToInt()}"
                    SplitArmoryItemCard(
                        title = item.displayName,
                        subtitle = detail,
                        selected = selected,
                        accent = accent,
                        cardHeight = cardHeight,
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
                        cardHeight = cardHeight,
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
                        cardHeight = cardHeight,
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
                        cardHeight = cardHeight,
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
                        cardHeight = cardHeight,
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
                        cardHeight = cardHeight,
                        onClick = { onSelectTier(item) },
                        tag = "${tagPrefix}_set_${item.name.lowercase()}",
                    )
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
    cardHeight: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(7.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else IronObsidian.copy(alpha = 0.80f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else IronBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) ParchmentBright else ParchmentMuted,
                    maxLines = 2,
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
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Equipped",
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
