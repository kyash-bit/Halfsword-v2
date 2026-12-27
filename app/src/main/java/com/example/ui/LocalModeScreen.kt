package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.example.game.ArmorTier
import com.example.game.ProgressState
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
import kotlin.random.Random

@Composable
fun LocalModeScreen(
    progress: ProgressState,
    onStartLocalBout: (
        p1Name: String,
        p1Tier: ArmorTier,
        p1Weapon: WeaponType,
        p2Name: String,
        p2Tier: ArmorTier,
        p2Weapon: WeaponType,
        twoPlayer: Boolean,
    ) -> Unit,
    onBack: () -> Unit,
) {
    var twoPlayer by rememberSaveable { mutableStateOf(true) }
    var p1Name by rememberSaveable { mutableStateOf("PLAYER 1") }
    var p2Name by rememberSaveable { mutableStateOf("PLAYER 2") }
    var p1TierName by rememberSaveable { mutableStateOf(progress.selectedPlayerTier.name) }
    var p1WeaponName by rememberSaveable { mutableStateOf(progress.selectedWeapon.name) }
    var p2TierName by rememberSaveable { mutableStateOf(ArmorTier.SOLDIER.name) }
    var p2WeaponName by rememberSaveable { mutableStateOf(WeaponType.HALBERD.name) }

    val p1Tier = remember(p1TierName) { ArmorTier.entries.find { it.name == p1TierName } ?: ArmorTier.PEASANT }
    val p1Weapon = remember(p1WeaponName) { WeaponType.entries.find { it.name == p1WeaponName } ?: WeaponType.LONGSWORD }
    val p2Tier = remember(p2TierName) { ArmorTier.entries.find { it.name == p2TierName } ?: ArmorTier.SOLDIER }
    val p2Weapon = remember(p2WeaponName) { WeaponType.entries.find { it.name == p2WeaponName } ?: WeaponType.HALBERD }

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
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top Header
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
                        modifier = Modifier.testTag("local_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = ForgedGold,
                        )
                    }
                    Column {
                        Text(
                            text = "LOCAL LISTS",
                            style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 2.sp),
                            color = ForgedGold,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.WifiOff,
                                contentDescription = null,
                                tint = ParchmentDim,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "Offline play — no account or internet required",
                                style = MaterialTheme.typography.labelSmall,
                                color = ParchmentMuted,
                            )
                        }
                    }
                }

                // Mode Switcher: 2P Same Device vs VS AI
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LocalModeTab(
                        label = "2P DUEL",
                        icon = Icons.Default.People,
                        selected = twoPlayer,
                        accent = ForgedGold,
                        onClick = {
                            twoPlayer = true
                            if (p2Name == "AI KNIGHT") p2Name = "PLAYER 2"
                        },
                        tag = "local_mode_2p_tab",
                    )
                    LocalModeTab(
                        label = "VS AI",
                        icon = Icons.Default.Person,
                        selected = !twoPlayer,
                        accent = ArterialCrimson,
                        onClick = {
                            twoPlayer = false
                            if (p2Name == "PLAYER 2") p2Name = "AI KNIGHT"
                        },
                        tag = "local_mode_ai_tab",
                    )
                }
            }

            // Side-by-side Fighter Cards
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FighterConfigCard(
                    title = "LEFT CORNER  •  P1",
                    accent = ForgedGold,
                    name = p1Name,
                    onNameChange = { p1Name = it.take(18) },
                    selectedTier = p1Tier,
                    onSelectTier = { p1TierName = it.name },
                    selectedWeapon = p1Weapon,
                    onSelectWeapon = { p1WeaponName = it.name },
                    onRandomize = {
                        p1TierName = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)].name
                        p1WeaponName = WeaponType.entries[Random.nextInt(WeaponType.entries.size)].name
                    },
                    tagPrefix = "local_p1",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )

                FighterConfigCard(
                    title = if (twoPlayer) "RIGHT CORNER  •  P2" else "RIGHT CORNER  •  AI",
                    accent = ArterialCrimson,
                    name = p2Name,
                    onNameChange = { p2Name = it.take(18) },
                    selectedTier = p2Tier,
                    onSelectTier = { p2TierName = it.name },
                    selectedWeapon = p2Weapon,
                    onSelectWeapon = { p2WeaponName = it.name },
                    onRandomize = {
                        p2TierName = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)].name
                        p2WeaponName = WeaponType.entries[Random.nextInt(WeaponType.entries.size)].name
                    },
                    tagPrefix = "local_p2",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }

            // Bottom launch bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (twoPlayer) {
                        "Split controls: P1 uses left side  •  P2 uses right side  •  Drag arena half to swing"
                    } else {
                        "Custom offline skirmish against AI with any weapon and armor tier"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            p1TierName = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)].name
                            p1WeaponName = WeaponType.entries[Random.nextInt(WeaponType.entries.size)].name
                            p2TierName = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)].name
                            p2WeaponName = WeaponType.entries[Random.nextInt(WeaponType.entries.size)].name
                        },
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("local_randomize_all_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Casino,
                            contentDescription = null,
                            tint = ForgedGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "RANDOM GEAR",
                            style = MaterialTheme.typography.labelMedium,
                            color = ForgedGold,
                        )
                    }

                    Button(
                        onClick = {
                            onStartLocalBout(
                                p1Name,
                                p1Tier,
                                p1Weapon,
                                p2Name,
                                p2Tier,
                                p2Weapon,
                                twoPlayer,
                            )
                        },
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Oxblood,
                            contentColor = ParchmentBright,
                        ),
                        border = BorderStroke(1.75.dp, ForgedGold),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("local_start_duel_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SportsMartialArts,
                            contentDescription = null,
                            tint = ForgedGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (twoPlayer) "START 2P DUEL" else "START SKIRMISH",
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalModeTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else IronSlate.copy(alpha = 0.65f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else IronBorder,
        ),
        modifier = Modifier
            .height(48.dp)
            .testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 14.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else ParchmentMuted,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.1.sp),
                color = if (selected) ParchmentBright else ParchmentMuted,
            )
        }
    }
}

@Composable
private fun FighterConfigCard(
    title: String,
    accent: Color,
    name: String,
    onNameChange: (String) -> Unit,
    selectedTier: ArmorTier,
    onSelectTier: (ArmorTier) -> Unit,
    selectedWeapon: WeaponType,
    onSelectWeapon: (WeaponType) -> Unit,
    onRandomize: () -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = IronCharcoal.copy(alpha = 0.90f),
        border = BorderStroke(1.25.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = accent,
                    )
                }
                IconButton(
                    onClick = onRandomize,
                    modifier = Modifier.testTag("${tagPrefix}_random_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Casino,
                        contentDescription = "Randomize gear",
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                singleLine = true,
                label = { Text("Knight Name", style = MaterialTheme.typography.labelSmall) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = IronBorder,
                    focusedTextColor = ParchmentBright,
                    unfocusedTextColor = ParchmentBright,
                    cursorColor = accent,
                    focusedLabelColor = accent,
                    unfocusedLabelColor = ParchmentDim,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_name_input"),
            )

            Text(
                text = "ARMOR  •  ${selectedTier.title.uppercase()}",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = ParchmentMuted,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(end = 4.dp),
            ) {
                items(ArmorTier.entries, key = { it.name }) { tier ->
                    val chosen = tier == selectedTier
                    Surface(
                        onClick = { onSelectTier(tier) },
                        shape = RoundedCornerShape(5.dp),
                        color = if (chosen) accent.copy(alpha = 0.24f) else IronObsidian.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, if (chosen) accent else IronBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("${tagPrefix}_tier_${tier.name.lowercase()}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = tier.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (chosen) ParchmentBright else ParchmentMuted,
                                maxLines = 1,
                            )
                            Text(
                                text = "T${tier.tierNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (chosen) accent else ParchmentDim,
                            )
                        }
                    }
                }
            }

            Text(
                text = "WEAPON  •  ${selectedWeapon.displayName.uppercase()}",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = ParchmentMuted,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(end = 4.dp),
            ) {
                items(WeaponType.entries, key = { it.name }) { weapon ->
                    val chosen = weapon == selectedWeapon
                    Surface(
                        onClick = { onSelectWeapon(weapon) },
                        shape = RoundedCornerShape(5.dp),
                        color = if (chosen) accent.copy(alpha = 0.24f) else IronObsidian.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, if (chosen) accent else IronBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("${tagPrefix}_weapon_${weapon.name.lowercase()}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = weapon.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (chosen) ParchmentBright else ParchmentMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (weapon.canHalfSword) "Half-sword" else "Standard",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (chosen) accent else ParchmentDim,
                            )
                        }
                    }
                }
            }
        }
    }
}
