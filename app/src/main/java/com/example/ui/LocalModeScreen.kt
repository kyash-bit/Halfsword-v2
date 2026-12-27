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
import androidx.compose.material.icons.filled.Checkroom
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
import com.example.game.ArmorLoadout
import com.example.game.ArmorTier
import com.example.game.GameViewModel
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
    savedSetup: GameViewModel.LocalBoutSetup,
    onSetupChanged: (GameViewModel.LocalBoutSetup) -> Unit,
    onStartLocalBout: (
        p1Name: String,
        p1Tier: ArmorTier,
        p1Weapon: WeaponType,
        p2Name: String,
        p2Tier: ArmorTier,
        p2Weapon: WeaponType,
        twoPlayer: Boolean,
    ) -> Unit,
    onOpenArmory: () -> Unit,
    onBack: () -> Unit,
) {
    val twoPlayer = savedSetup.twoPlayer
    val p1Name = savedSetup.p1Name
    val p2Name = savedSetup.p2Name
    val p1Tier = savedSetup.p1Tier
    val p1Weapon = savedSetup.p1Weapon
    val p2Tier = savedSetup.p2Tier
    val p2Weapon = savedSetup.p2Weapon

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
                            onSetupChanged(
                                savedSetup.copy(
                                    twoPlayer = true,
                                    p2Name = if (p2Name == "AI KNIGHT") "PLAYER 2" else p2Name,
                                ),
                            )
                        },
                        tag = "local_mode_2p_tab",
                    )
                    LocalModeTab(
                        label = "VS AI",
                        icon = Icons.Default.Person,
                        selected = !twoPlayer,
                        accent = ArterialCrimson,
                        onClick = {
                            onSetupChanged(
                                savedSetup.copy(
                                    twoPlayer = false,
                                    p2Name = if (p2Name == "PLAYER 2") "AI KNIGHT" else p2Name,
                                ),
                            )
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
                    onNameChange = { onSetupChanged(savedSetup.copy(p1Name = it.take(18))) },
                    selectedTier = p1Tier,
                    onSelectTier = {
                        onSetupChanged(
                            savedSetup.copy(
                                p1Tier = it,
                                p1Loadout = ArmorLoadout.fromTier(it),
                            ),
                        )
                    },
                    selectedWeapon = p1Weapon,
                    onSelectWeapon = { onSetupChanged(savedSetup.copy(p1Weapon = it)) },
                    onRandomize = {
                        val tier = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)]
                        onSetupChanged(
                            savedSetup.copy(
                                p1Tier = tier,
                                p1Loadout = ArmorLoadout.fromTier(tier),
                                p1Weapon = WeaponType.entries[Random.nextInt(WeaponType.entries.size)],
                            ),
                        )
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
                    onNameChange = { onSetupChanged(savedSetup.copy(p2Name = it.take(18))) },
                    selectedTier = p2Tier,
                    onSelectTier = {
                        onSetupChanged(
                            savedSetup.copy(
                                p2Tier = it,
                                p2Loadout = ArmorLoadout.fromTier(it),
                            ),
                        )
                    },
                    selectedWeapon = p2Weapon,
                    onSelectWeapon = { onSetupChanged(savedSetup.copy(p2Weapon = it)) },
                    onRandomize = {
                        val tier = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)]
                        onSetupChanged(
                            savedSetup.copy(
                                p2Tier = tier,
                                p2Loadout = ArmorLoadout.fromTier(tier),
                                p2Weapon = WeaponType.entries[Random.nextInt(WeaponType.entries.size)],
                            ),
                        )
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
                        onClick = onOpenArmory,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.25.dp, ForgedGold.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("local_open_armory_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Checkroom,
                            contentDescription = null,
                            tint = ForgedGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ARMORY",
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                            color = ParchmentBright,
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val p1RandTier = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)]
                            val p2RandTier = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)]
                            onSetupChanged(
                                savedSetup.copy(
                                    p1Tier = p1RandTier,
                                    p1Loadout = ArmorLoadout.fromTier(p1RandTier),
                                    p1Weapon = WeaponType.entries[Random.nextInt(WeaponType.entries.size)],
                                    p2Tier = p2RandTier,
                                    p2Loadout = ArmorLoadout.fromTier(p2RandTier),
                                    p2Weapon = WeaponType.entries[Random.nextInt(WeaponType.entries.size)],
                                ),
                            )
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
