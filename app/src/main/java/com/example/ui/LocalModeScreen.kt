package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.outlined.SportsMartialArts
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    val p1Name = savedSetup.p1Name
    val p2Name = if (savedSetup.p2Name.equals("AI KNIGHT", ignoreCase = true)) "PLAYER 2" else savedSetup.p2Name
    val p1Tier = savedSetup.p1Tier
    val p1Weapon = savedSetup.p1Weapon
    val p2Tier = savedSetup.p2Tier
    val p2Weapon = savedSetup.p2Weapon

    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF281E12),
                        IronObsidian,
                        IronCharcoal,
                        IronObsidian,
                        Color(0xFF2B1214),
                    ),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Forged Top Bar — Pure 1-Phone 2P Split Duel (no VS AI)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = IronObsidian.copy(alpha = 0.84f),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            ForgedGold.copy(alpha = 0.65f),
                            IronBorder,
                            ArterialCrimson.copy(alpha = 0.65f),
                        ),
                    ),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("local_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = ForgedGold,
                            )
                        }
                        Column {
                            Text(
                                text = "1-PHONE DUEL",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 2.4.sp,
                                ),
                                color = ForgedGold,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Smartphone,
                                    contentDescription = null,
                                    tint = ParchmentDim,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "2 players • 1 device • Split-screen sword combat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ParchmentMuted,
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = Oxblood.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.75f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.People,
                                contentDescription = null,
                                tint = ForgedGold,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "2P SPLIT",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.2.sp,
                                ),
                                color = ParchmentBright,
                            )
                        }
                    }
                }
            }

            // Dramatic Side-by-Side Faceoff Cards with Centered VS Crest Medallion
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    FighterDuelCard(
                        badge = "P1",
                        cornerLabel = "LEFT SIDE",
                        accent = ForgedGold,
                        name = p1Name,
                        onNameChange = { onSetupChanged(savedSetup.copy(p1Name = it.take(18), twoPlayer = true)) },
                        selectedTier = p1Tier,
                        onSelectTier = {
                            onSetupChanged(
                                savedSetup.copy(
                                    p1Tier = it,
                                    p1Loadout = ArmorLoadout.fromTier(it),
                                    twoPlayer = true,
                                ),
                            )
                        },
                        selectedWeapon = p1Weapon,
                        onSelectWeapon = { onSetupChanged(savedSetup.copy(p1Weapon = it, twoPlayer = true)) },
                        onRandomize = {
                            val tier = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)]
                            onSetupChanged(
                                savedSetup.copy(
                                    p1Tier = tier,
                                    p1Loadout = ArmorLoadout.fromTier(tier),
                                    p1Weapon = WeaponType.entries[Random.nextInt(WeaponType.entries.size)],
                                    twoPlayer = true,
                                ),
                            )
                        },
                        tagPrefix = "local_p1",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )

                    FighterDuelCard(
                        badge = "P2",
                        cornerLabel = "RIGHT SIDE",
                        accent = ArterialCrimson,
                        name = p2Name,
                        onNameChange = { onSetupChanged(savedSetup.copy(p2Name = it.take(18), twoPlayer = true)) },
                        selectedTier = p2Tier,
                        onSelectTier = {
                            onSetupChanged(
                                savedSetup.copy(
                                    p2Tier = it,
                                    p2Loadout = ArmorLoadout.fromTier(it),
                                    twoPlayer = true,
                                ),
                            )
                        },
                        selectedWeapon = p2Weapon,
                        onSelectWeapon = { onSetupChanged(savedSetup.copy(p2Weapon = it, twoPlayer = true)) },
                        onRandomize = {
                            val tier = ArmorTier.entries[Random.nextInt(ArmorTier.entries.size)]
                            onSetupChanged(
                                savedSetup.copy(
                                    p2Tier = tier,
                                    p2Loadout = ArmorLoadout.fromTier(tier),
                                    p2Weapon = WeaponType.entries[Random.nextInt(WeaponType.entries.size)],
                                    twoPlayer = true,
                                ),
                            )
                        },
                        tagPrefix = "local_p2",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }

                // Floating VS Heraldry Crest
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(54.dp)
                        .shadow(14.dp, CircleShape, ambientColor = Color.Black)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF3E1818), IronObsidian),
                            ),
                        )
                        .border(
                            width = 2.dp,
                            brush = Brush.horizontalGradient(listOf(ForgedGold, ArterialCrimson)),
                            shape = CircleShape,
                        ),
                ) {
                    Text(
                        text = "VS",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.5.sp,
                        ),
                        color = ParchmentBright,
                    )
                }
            }

            // Sleek Bottom Launch Command Dock
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = IronObsidian.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.40f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Left half swings P1  •  Right half swings P2  •  Double-tap your side to thrust",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = onOpenArmory,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.25.dp, ForgedGold.copy(alpha = 0.7f)),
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
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                ),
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
                                        twoPlayer = true,
                                    ),
                                )
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.55f)),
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
                                text = "RANDOM",
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                                color = ForgedGold,
                            )
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(50.dp)
                                .shadow(10.dp, RoundedCornerShape(8.dp), ambientColor = ArterialCrimson)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF5A1014), Oxblood, Color(0xFFA01E24)),
                                    ),
                                )
                                .border(1.75.dp, ForgedGold, RoundedCornerShape(8.dp))
                                .clickable {
                                    onStartLocalBout(
                                        p1Name,
                                        p1Tier,
                                        p1Weapon,
                                        p2Name,
                                        p2Tier,
                                        p2Weapon,
                                        true,
                                    )
                                }
                                .padding(horizontal = 22.dp)
                                .testTag("local_start_duel_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SportsMartialArts,
                                    contentDescription = null,
                                    tint = ForgedGold,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "START DUEL",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.6.sp,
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
    }
}

@Composable
private fun FighterDuelCard(
    badge: String,
    cornerLabel: String,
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
        shape = RoundedCornerShape(14.dp),
        color = IronCharcoal.copy(alpha = 0.88f),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = 0.90f), accent.copy(alpha = 0.28f)),
            ),
        ),
        modifier = modifier.shadow(10.dp, RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.12f), IronCharcoal, IronObsidian.copy(alpha = 0.92f)),
                    ),
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.22f))
                            .border(1.25.dp, accent, RoundedCornerShape(8.dp)),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                            color = accent,
                        )
                    }
                    Column {
                        Text(
                            text = cornerLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp,
                            ),
                            color = accent,
                        )
                        Text(
                            text = "${selectedTier.title} • ${selectedWeapon.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = IronObsidian.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                ) {
                    IconButton(
                        onClick = onRandomize,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("${tagPrefix}_random_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Casino,
                            contentDescription = "Randomize gear",
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                singleLine = true,
                label = { Text("Knight Name", style = MaterialTheme.typography.labelSmall) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = accent.copy(alpha = 0.85f),
                        modifier = Modifier.size(17.dp),
                    )
                },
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

            // Armor Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ARMOR",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    ),
                    color = ParchmentMuted,
                )
                Text(
                    text = "TIER ${selectedTier.tierNumber} • ${selectedTier.title.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(end = 4.dp),
            ) {
                items(ArmorTier.entries, key = { it.name }) { tier ->
                    val chosen = tier == selectedTier
                    Surface(
                        onClick = { onSelectTier(tier) },
                        shape = RoundedCornerShape(7.dp),
                        color = if (chosen) accent.copy(alpha = 0.24f) else IronObsidian.copy(alpha = 0.78f),
                        border = BorderStroke(if (chosen) 1.5.dp else 1.dp, if (chosen) accent else IronBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("${tagPrefix}_tier_${tier.name.lowercase()}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = tier.title,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (chosen) ParchmentBright else ParchmentMuted,
                                maxLines = 1,
                            )
                            Text(
                                text = "T${tier.tierNumber}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = if (chosen) accent else ParchmentDim,
                            )
                        }
                    }
                }
            }

            // Weapon Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "WEAPON",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    ),
                    color = ParchmentMuted,
                )
                Text(
                    text = selectedWeapon.displayName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(end = 4.dp),
            ) {
                items(WeaponType.entries, key = { it.name }) { weapon ->
                    val chosen = weapon == selectedWeapon
                    Surface(
                        onClick = { onSelectWeapon(weapon) },
                        shape = RoundedCornerShape(7.dp),
                        color = if (chosen) accent.copy(alpha = 0.24f) else IronObsidian.copy(alpha = 0.78f),
                        border = BorderStroke(if (chosen) 1.5.dp else 1.dp, if (chosen) accent else IronBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("${tagPrefix}_weapon_${weapon.name.lowercase()}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = weapon.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (chosen) ParchmentBright else ParchmentMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (weapon.canHalfSword) "Half-sword" else "Standard",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = if (chosen) accent else ParchmentDim,
                            )
                        }
                    }
                }
            }
        }
    }
}
