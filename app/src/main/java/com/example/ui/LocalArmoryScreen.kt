package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Hardware
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.ArenaRenderer
import com.example.game.ArmorLoadout
import com.example.game.ArmorRenderer
import com.example.game.ArmorTier
import com.example.game.ChestplatePiece
import com.example.game.FootingsPiece
import com.example.game.GameViewModel
import com.example.game.HelmetPiece
import com.example.game.LeggingsPiece
import com.example.game.WeaponType
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.BalanceAmber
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
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class SplitArmoryTab(val label: String, val icon: ImageVector) {
    WEAPONS("WEAPONS", Icons.Default.SportsMartialArts),
    HELMET("HELM", Icons.Default.Shield),
    CHEST("CHEST", Icons.Default.Checkroom),
    LEGS("LEGS", Icons.Default.Layers),
    FEET("BOOTS", Icons.AutoMirrored.Filled.DirectionsRun),
    SETS("SETS", Icons.Outlined.Hardware),
}

private fun SplitArmoryTab.itemCount(): Int = when (this) {
    SplitArmoryTab.WEAPONS -> WeaponType.entries.size
    SplitArmoryTab.HELMET -> HelmetPiece.entries.size
    SplitArmoryTab.CHEST -> ChestplatePiece.entries.size
    SplitArmoryTab.LEGS -> LeggingsPiece.entries.size
    SplitArmoryTab.FEET -> FootingsPiece.entries.size
    SplitArmoryTab.SETS -> ArmorTier.entries.size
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

    val p2DisplayName = if (savedSetup.p2Name.equals("AI KNIGHT", ignoreCase = true)) {
        "PLAYER 2"
    } else {
        savedSetup.p2Name
    }

    val randomizeP1 = {
        val tier = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)]
        onSetupChanged(
            savedSetup.copy(
                p1Tier = tier,
                p1Weapon = WeaponType.entries[Random.nextInt(WeaponType.entries.size)],
                p1Loadout = ArmorLoadout(
                    helmet = HelmetPiece.entries[Random.nextInt(HelmetPiece.entries.size)],
                    chestplate = ChestplatePiece.entries[Random.nextInt(ChestplatePiece.entries.size)],
                    leggings = LeggingsPiece.entries[Random.nextInt(LeggingsPiece.entries.size)],
                    footings = FootingsPiece.entries[Random.nextInt(FootingsPiece.entries.size)],
                ),
                twoPlayer = true,
            ),
        )
    }

    val randomizeP2 = {
        val tier = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)]
        onSetupChanged(
            savedSetup.copy(
                p2Tier = tier,
                p2Weapon = WeaponType.entries[Random.nextInt(WeaponType.entries.size)],
                p2Loadout = ArmorLoadout(
                    helmet = HelmetPiece.entries[Random.nextInt(HelmetPiece.entries.size)],
                    chestplate = ChestplatePiece.entries[Random.nextInt(ChestplatePiece.entries.size)],
                    leggings = LeggingsPiece.entries[Random.nextInt(LeggingsPiece.entries.size)],
                    footings = FootingsPiece.entries[Random.nextInt(FootingsPiece.entries.size)],
                ),
                twoPlayer = true,
            ),
        )
    }

    val randomizeBoth = {
        val t1 = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)]
        val t2 = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)]
        onSetupChanged(
            savedSetup.copy(
                p1Tier = t1,
                p1Weapon = WeaponType.entries[Random.nextInt(WeaponType.entries.size)],
                p1Loadout = ArmorLoadout(
                    helmet = HelmetPiece.entries[Random.nextInt(HelmetPiece.entries.size)],
                    chestplate = ChestplatePiece.entries[Random.nextInt(ChestplatePiece.entries.size)],
                    leggings = LeggingsPiece.entries[Random.nextInt(LeggingsPiece.entries.size)],
                    footings = FootingsPiece.entries[Random.nextInt(FootingsPiece.entries.size)],
                ),
                p2Tier = t2,
                p2Weapon = WeaponType.entries[Random.nextInt(WeaponType.entries.size)],
                p2Loadout = ArmorLoadout(
                    helmet = HelmetPiece.entries[Random.nextInt(HelmetPiece.entries.size)],
                    chestplate = ChestplatePiece.entries[Random.nextInt(ChestplatePiece.entries.size)],
                    leggings = LeggingsPiece.entries[Random.nextInt(LeggingsPiece.entries.size)],
                    footings = FootingsPiece.entries[Random.nextInt(FootingsPiece.entries.size)],
                ),
                twoPlayer = true,
            ),
        )
    }

    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF231A0F),
                        IronObsidian,
                        IronCharcoal,
                        IronObsidian,
                        Color(0xFF261012),
                    ),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            // Forged Top Command Bar
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = IronObsidian.copy(alpha = 0.88f),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            ForgedGold.copy(alpha = 0.70f),
                            IronBorder,
                            ArterialCrimson.copy(alpha = 0.70f),
                        ),
                    ),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val topMinWidth = maxWidth
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .widthIn(min = topMinWidth)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "SPLIT ARMORY",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 2.sp,
                                        ),
                                        color = ForgedGold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Oxblood.copy(alpha = 0.72f),
                                        border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.55f)),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.People,
                                                contentDescription = null,
                                                tint = ForgedGold,
                                                modifier = Modifier.size(11.dp),
                                            )
                                            Text(
                                                text = "2P",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                ),
                                                color = ParchmentBright,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Smartphone,
                                        contentDescription = null,
                                        tint = ParchmentDim,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Text(
                                        text = "1-Phone Duel • Edit names • All gear unlocked",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ParchmentMuted,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                onClick = randomizeBoth,
                                shape = RoundedCornerShape(7.dp),
                                color = IronCharcoal,
                                border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("local_armory_random_both_button"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Casino,
                                        contentDescription = "Randomize both fighters",
                                        tint = ForgedGold,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Text(
                                        text = "RANDOM",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.9.sp,
                                        ),
                                        color = ForgedGold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(48.dp)
                                    .shadow(8.dp, RoundedCornerShape(7.dp), ambientColor = ArterialCrimson)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(Color(0xFF5A1014), Oxblood, Color(0xFF9E1D23)),
                                        ),
                                    )
                                    .border(1.5.dp, ForgedGold, RoundedCornerShape(7.dp))
                                    .clickable(onClick = onStartLocalBout)
                                    .padding(horizontal = 18.dp)
                                    .testTag("local_armory_start_button"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.SportsMartialArts,
                                        contentDescription = null,
                                        tint = ForgedGold,
                                        modifier = Modifier.size(19.dp),
                                    )
                                    Text(
                                        text = "START DUEL",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.4.sp,
                                        ),
                                        color = ParchmentBright,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Dual Side-by-Side Split Armory with Centered VS Crest
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SplitFighterArmoryPane(
                        cornerLabel = "P1",
                        fighterName = savedSetup.p1Name,
                        defaultName = "PLAYER 1",
                        accent = ForgedGold,
                        renderer = renderer,
                        frameTimeSec = frameTimeSec,
                        tier = savedSetup.p1Tier,
                        weapon = savedSetup.p1Weapon,
                        loadout = savedSetup.p1Loadout,
                        onNameChange = { onSetupChanged(savedSetup.copy(p1Name = it.take(18), twoPlayer = true)) },
                        onSelectWeapon = { onSetupChanged(savedSetup.copy(p1Weapon = it, twoPlayer = true)) },
                        onSelectTier = { tier ->
                            onSetupChanged(
                                savedSetup.copy(
                                    p1Tier = tier,
                                    p1Loadout = ArmorLoadout.fromTier(tier),
                                    twoPlayer = true,
                                ),
                            )
                        },
                        onSelectHelmet = {
                            onSetupChanged(savedSetup.copy(p1Loadout = savedSetup.p1Loadout.copy(helmet = it), twoPlayer = true))
                        },
                        onSelectChest = {
                            onSetupChanged(savedSetup.copy(p1Loadout = savedSetup.p1Loadout.copy(chestplate = it), twoPlayer = true))
                        },
                        onSelectLegs = {
                            onSetupChanged(savedSetup.copy(p1Loadout = savedSetup.p1Loadout.copy(leggings = it), twoPlayer = true))
                        },
                        onSelectFeet = {
                            onSetupChanged(savedSetup.copy(p1Loadout = savedSetup.p1Loadout.copy(footings = it), twoPlayer = true))
                        },
                        onRandomize = randomizeP1,
                        tagPrefix = "local_armory_p1",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )

                    SplitFighterArmoryPane(
                        cornerLabel = "P2",
                        fighterName = p2DisplayName,
                        defaultName = "PLAYER 2",
                        accent = ArterialCrimson,
                        renderer = renderer,
                        frameTimeSec = frameTimeSec,
                        tier = savedSetup.p2Tier,
                        weapon = savedSetup.p2Weapon,
                        loadout = savedSetup.p2Loadout,
                        onNameChange = { onSetupChanged(savedSetup.copy(p2Name = it.take(18), twoPlayer = true)) },
                        onSelectWeapon = { onSetupChanged(savedSetup.copy(p2Weapon = it, twoPlayer = true)) },
                        onSelectTier = { tier ->
                            onSetupChanged(
                                savedSetup.copy(
                                    p2Tier = tier,
                                    p2Loadout = ArmorLoadout.fromTier(tier),
                                    twoPlayer = true,
                                ),
                            )
                        },
                        onSelectHelmet = {
                            onSetupChanged(savedSetup.copy(p2Loadout = savedSetup.p2Loadout.copy(helmet = it), twoPlayer = true))
                        },
                        onSelectChest = {
                            onSetupChanged(savedSetup.copy(p2Loadout = savedSetup.p2Loadout.copy(chestplate = it), twoPlayer = true))
                        },
                        onSelectLegs = {
                            onSetupChanged(savedSetup.copy(p2Loadout = savedSetup.p2Loadout.copy(leggings = it), twoPlayer = true))
                        },
                        onSelectFeet = {
                            onSetupChanged(savedSetup.copy(p2Loadout = savedSetup.p2Loadout.copy(footings = it), twoPlayer = true))
                        },
                        onRandomize = randomizeP2,
                        tagPrefix = "local_armory_p2",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }

                // Subtle center line + floating VS crest
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(1.dp)
                        .fillMaxHeight(0.92f)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, ForgedGold.copy(alpha = 0.35f), Color.Transparent),
                            ),
                        ),
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(34.dp)
                        .shadow(10.dp, CircleShape, ambientColor = Color.Black)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF3E1818), IronObsidian),
                            ),
                        )
                        .border(
                            width = 1.5.dp,
                            brush = Brush.horizontalGradient(listOf(ForgedGold, ArterialCrimson)),
                            shape = CircleShape,
                        ),
                ) {
                    Text(
                        text = "VS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp,
                        ),
                        color = ParchmentBright,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitFighterArmoryPane(
    cornerLabel: String,
    fighterName: String,
    defaultName: String,
    accent: Color,
    renderer: ArenaRenderer,
    frameTimeSec: Float,
    tier: ArmorTier,
    weapon: WeaponType,
    loadout: ArmorLoadout,
    onNameChange: (String) -> Unit,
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
    var activeTabName by rememberSaveable(tagPrefix) { mutableStateOf(SplitArmoryTab.WEAPONS.name) }
    var showPreview by rememberSaveable(tagPrefix) { mutableStateOf(true) }
    val activeTab = SplitArmoryTab.entries.find { it.name == activeTabName } ?: SplitArmoryTab.WEAPONS

    val avgArmorPct = (
        (loadout.headProtection + loadout.neckProtection + loadout.torsoProtection + loadout.armsProtection + loadout.legsProtection) / 5f * 100f
        ).roundToInt()
    val wtText = "${String.format(Locale.US, "%.2f", loadout.weightMultiplier)}x"

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = IronCharcoal.copy(alpha = 0.90f),
        border = BorderStroke(
            width = 1.4.dp,
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.25f)),
            ),
        ),
        modifier = modifier.shadow(8.dp, RoundedCornerShape(10.dp)),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isShort = maxHeight < 330.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(accent.copy(alpha = 0.10f), Color.Transparent, IronObsidian.copy(alpha = 0.35f)),
                        ),
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                // Header: Corner badge + Editable Fighter Name + Preview toggle + Randomize
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.22f),
                        border = BorderStroke(1.25.dp, accent),
                    ) {
                        Text(
                            text = cornerLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp,
                            ),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        )
                    }

                    // Compact inline editable name box (48.dp touch target, never clips vertically)
                    InlineFighterNameField(
                        value = fighterName,
                        placeholder = defaultName,
                        accent = accent,
                        onValueChange = onNameChange,
                        tag = "${tagPrefix}_name_input",
                        modifier = Modifier.weight(1f),
                    )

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
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }

                // Live Knight Pedestal + Weapon Readout + Armor Zone Bars
                if (showPreview) {
                    val previewHeight = if (isShort) 78.dp else 98.dp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(previewHeight),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(if (isShort) 72.dp else 90.dp)
                                .fillMaxHeight()
                                .background(
                                    brush = Brush.radialGradient(
                                        colors = listOf(IronSlate, IronObsidian),
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .border(
                                    width = 1.dp,
                                    color = accent.copy(alpha = 0.42f),
                                    shape = RoundedCornerShape(8.dp),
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
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "DEF $avgArmorPct% • $wtText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ParchmentMuted,
                                    maxLines = 1,
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SplitTraitChip("CUT ${(weapon.cutDamage * 100).roundToInt()}", accent)
                                SplitTraitChip("BLT ${(weapon.bluntDamage * 100).roundToInt()}", SteelLight)
                                if (weapon.canHalfSword) SplitTraitChip("HS", ForgedGold)
                                if (weapon.hasShield) SplitTraitChip("SHD", SteelLight)
                                if (weapon.armorPen >= 0.70f) SplitTraitChip("AP", BalanceAmber)
                            }

                            if (isShort) {
                                SplitZoneStatBar("HEAD", loadout.headProtection, accent)
                                SplitZoneStatBar("TORSO", loadout.torsoProtection, accent)
                                SplitZoneStatBar("LIMBS", (loadout.armsProtection + loadout.legsProtection) / 2f, SteelLight)
                            } else {
                                SplitZoneStatBar("HEAD", loadout.headProtection, accent)
                                SplitZoneStatBar("TORSO", loadout.torsoProtection, accent)
                                SplitZoneStatBar("ARMS", loadout.armsProtection, SteelLight)
                                SplitZoneStatBar("LEGS", loadout.legsProtection, SteelLight)
                            }
                        }
                    }
                }

                HorizontalDivider(color = IronBorder.copy(alpha = 0.65f))

                // Category Tabs with Counts
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    for (tab in SplitArmoryTab.entries) {
                        val selected = tab == activeTab
                        Surface(
                            onClick = { activeTabName = tab.name },
                            shape = RoundedCornerShape(6.dp),
                            color = if (selected) accent.copy(alpha = 0.24f) else IronObsidian.copy(alpha = 0.78f),
                            border = BorderStroke(if (selected) 1.25.dp else 1.dp, if (selected) accent else IronBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("${tagPrefix}_tab_${tab.name.lowercase()}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp),
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = if (selected) accent else ParchmentDim,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "${tab.label} (${tab.itemCount()})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (selected) ParchmentBright else ParchmentMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                // Visual Gear Grid — shows real weapon and armor drawings!
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 132.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    when (activeTab) {
                        SplitArmoryTab.WEAPONS -> {
                            items(WeaponType.entries, key = { it.name }) { item ->
                                SplitWeaponVisualCard(
                                    renderer = renderer,
                                    weapon = item,
                                    tunicColorHex = tier.tunicColorHex,
                                    metalTintHex = tier.metalTintHex,
                                    selected = item == weapon,
                                    accent = accent,
                                    onClick = { onSelectWeapon(item) },
                                    tag = "${tagPrefix}_weapon_${item.name.lowercase()}",
                                )
                            }
                        }
                        SplitArmoryTab.HELMET -> {
                            items(HelmetPiece.entries, key = { it.name }) { item ->
                                SplitArmorVisualCard(
                                    name = item.displayName,
                                    subtitle = "Head ${(item.headArmor * 100).roundToInt()}% • Neck ${(item.neckArmor * 100).roundToInt()}%",
                                    armorValue = item.headArmor,
                                    weight = item.weight,
                                    selected = item == loadout.helmet,
                                    accent = accent,
                                    onClick = { onSelectHelmet(item) },
                                    tag = "${tagPrefix}_helm_${item.name.lowercase()}",
                                    drawIcon = { with(ArmorRenderer) { drawHelmetIcon(item) } },
                                )
                            }
                        }
                        SplitArmoryTab.CHEST -> {
                            items(ChestplatePiece.entries, key = { it.name }) { item ->
                                SplitArmorVisualCard(
                                    name = item.displayName,
                                    subtitle = "Torso ${(item.torsoArmor * 100).roundToInt()}% • Arms ${(item.armsArmor * 100).roundToInt()}%",
                                    armorValue = item.torsoArmor,
                                    weight = item.weight,
                                    selected = item == loadout.chestplate,
                                    accent = accent,
                                    onClick = { onSelectChest(item) },
                                    tag = "${tagPrefix}_chest_${item.name.lowercase()}",
                                    drawIcon = { with(ArmorRenderer) { drawChestplateIcon(item) } },
                                )
                            }
                        }
                        SplitArmoryTab.LEGS -> {
                            items(LeggingsPiece.entries, key = { it.name }) { item ->
                                SplitArmorVisualCard(
                                    name = item.displayName,
                                    subtitle = "Legs ${(item.legsArmor * 100).roundToInt()}%",
                                    armorValue = item.legsArmor,
                                    weight = item.weight,
                                    selected = item == loadout.leggings,
                                    accent = accent,
                                    onClick = { onSelectLegs(item) },
                                    tag = "${tagPrefix}_legs_${item.name.lowercase()}",
                                    drawIcon = { with(ArmorRenderer) { drawLeggingsIcon(item) } },
                                )
                            }
                        }
                        SplitArmoryTab.FEET -> {
                            items(FootingsPiece.entries, key = { it.name }) { item ->
                                SplitArmorVisualCard(
                                    name = item.displayName,
                                    subtitle = "Foot ${(item.footArmor * 100).roundToInt()}% • Poise +${(item.poiseBonus * 100).roundToInt()}",
                                    armorValue = item.footArmor,
                                    weight = item.weight,
                                    selected = item == loadout.footings,
                                    accent = accent,
                                    onClick = { onSelectFeet(item) },
                                    tag = "${tagPrefix}_feet_${item.name.lowercase()}",
                                    drawIcon = { with(ArmorRenderer) { drawFootingsIcon(item) } },
                                )
                            }
                        }
                        SplitArmoryTab.SETS -> {
                            items(ArmorTier.entries, key = { it.name }) { item ->
                                val preset = remember(item) { ArmorLoadout.fromTier(item) }
                                val matches = loadout == preset
                                SplitSetVisualCard(
                                    renderer = renderer,
                                    tier = item,
                                    weapon = weapon,
                                    presetLoadout = preset,
                                    selected = matches,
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
}

@Composable
private fun InlineFighterNameField(
    value: String,
    placeholder: String,
    accent: Color,
    onValueChange: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = IronObsidian.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
            .height(48.dp)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Edit knight name",
                tint = accent.copy(alpha = 0.85f),
                modifier = Modifier.size(14.dp),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.6.sp,
                        ),
                        color = ParchmentDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelLarge.copy(
                        color = ParchmentBright,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                    ),
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SplitWeaponVisualCard(
    renderer: ArenaRenderer,
    weapon: WeaponType,
    tunicColorHex: Long,
    metalTintHex: Long,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) accent.copy(alpha = 0.20f) else IronObsidian.copy(alpha = 0.85f),
        border = BorderStroke(
            width = if (selected) 1.75.dp else 1.dp,
            color = if (selected) accent else IronBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(94.dp)
            .testTag(tag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = weapon.displayName,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) ParchmentBright else ParchmentMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Equipped",
                        tint = accent,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    with(renderer) {
                        renderWeaponPreview(
                            weapon = weapon,
                            tunicColorHex = tunicColorHex,
                            metalTintHex = metalTintHex,
                            tiltRad = 0.24f,
                            showShield = true,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (weapon.canHalfSword) SplitTraitChip("HS", ForgedGold)
                    if (weapon.hasShield) SplitTraitChip("SHD", SteelLight)
                    if (weapon.armorPen >= 0.70f) SplitTraitChip("AP", BalanceAmber)
                }
                Text(
                    text = "${(weapon.cutDamage * 100).roundToInt()}/${(weapon.bluntDamage * 100).roundToInt()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (selected) accent else ParchmentDim,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SplitArmorVisualCard(
    name: String,
    subtitle: String,
    armorValue: Float,
    weight: Float,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    tag: String,
    drawIcon: DrawScope.() -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) accent.copy(alpha = 0.20f) else IronObsidian.copy(alpha = 0.85f),
        border = BorderStroke(
            width = if (selected) 1.75.dp else 1.dp,
            color = if (selected) accent else IronBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(94.dp)
            .testTag(tag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) ParchmentBright else ParchmentMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Equipped",
                        tint = accent,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(IronSlate.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .border(1.dp, IronBorder.copy(alpha = 0.6f), RoundedCornerShape(6.dp)),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp),
                    ) {
                        drawIcon()
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = if (selected) accent else ParchmentDim,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    LinearProgressIndicator(
                        progress = { armorValue.coerceIn(0f, 1f) },
                        color = accent,
                        trackColor = IronCharcoal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                    )
                    Text(
                        text = "WT ${String.format(Locale.US, "%.2f", weight)}x",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = ParchmentMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitSetVisualCard(
    renderer: ArenaRenderer,
    tier: ArmorTier,
    weapon: WeaponType,
    presetLoadout: ArmorLoadout,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    tag: String,
) {
    val avgPct = (
        (presetLoadout.headProtection + presetLoadout.neckProtection + presetLoadout.torsoProtection +
            presetLoadout.armsProtection + presetLoadout.legsProtection) / 5f * 100f
        ).roundToInt()

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else IronObsidian.copy(alpha = 0.85f),
        border = BorderStroke(
            width = if (selected) 1.75.dp else 1.dp,
            color = if (selected) accent else IronBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(94.dp)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.radialGradient(colors = listOf(Color(tier.tunicColorHex).copy(alpha = 0.45f), IronObsidian)),
                        RoundedCornerShape(6.dp),
                    )
                    .border(1.dp, Color(tier.metalTintHex).copy(alpha = 0.65f), RoundedCornerShape(6.dp)),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp),
                ) {
                    with(renderer) {
                        renderFighterPreview(
                            tier = tier,
                            weapon = weapon,
                            enemyProfile = null,
                            loadout = presetLoadout,
                            frameTimeSec = 0f,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = tier.title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (selected) ParchmentBright else ParchmentMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Equipped",
                            tint = accent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Text(
                    text = "Tier ${tier.tierNumber} Full Set",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (selected) accent else ParchmentDim,
                    maxLines = 1,
                )
                LinearProgressIndicator(
                    progress = { (avgPct / 100f).coerceIn(0f, 1f) },
                    color = accent,
                    trackColor = IronCharcoal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                )
                Text(
                    text = "DEF $avgPct%",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = ParchmentMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SplitTraitChip(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(3.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(0.75.dp, color.copy(alpha = 0.55f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun SplitZoneStatBar(
    label: String,
    value: Float,
    color: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = ParchmentDim,
            modifier = Modifier.width(34.dp),
            maxLines = 1,
        )
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            color = color,
            trackColor = IronObsidian,
            modifier = Modifier
                .weight(1f)
                .height(3.5.dp),
        )
        Text(
            text = "${(value * 100).roundToInt()}",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = ParchmentMuted,
            modifier = Modifier.width(20.dp),
            maxLines = 1,
        )
    }
}
