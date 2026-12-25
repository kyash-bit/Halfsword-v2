package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.ArenaRenderer
import com.example.game.ArmorTier
import com.example.game.EnemyProfile
import com.example.game.HitZone
import com.example.game.WeaponType
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.BalanceAmber
import com.example.ui.theme.ForgedGold
import com.example.ui.theme.IronBorder
import com.example.ui.theme.IronCharcoal
import com.example.ui.theme.IronObsidian
import com.example.ui.theme.IronSlate
import com.example.ui.theme.ParchmentBright
import com.example.ui.theme.ParchmentDim
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.Oxblood
import com.example.ui.theme.SteelLight

@Composable
internal fun ShowcasePanel(
    renderer: ArenaRenderer,
    frameTimeSec: Float,
    showFighter: Boolean,
    previewTier: ArmorTier,
    previewWeapon: WeaponType,
    previewEnemy: EnemyProfile?,
    previewLoadout: com.example.game.ArmorLoadout? = null,
    title: String,
    subtitle: String,
    ctaLabel: String,
    ctaTag: String,
    onCtaClick: () -> Unit,
    ctaEnabled: Boolean = true,
    ctaContainerColor: Color = Oxblood,
    secondaryCtaLabel: String? = null,
    secondaryCtaTag: String = "armory_secondary_button",
    onSecondaryCtaClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = IronCharcoal.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.45f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Live forge-lit Canvas pedestal
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                if (previewEnemy?.isBoss == true) Oxblood.copy(alpha = 0.55f) else IronSlate,
                                IronObsidian,
                            ),
                        ),
                        shape = RoundedCornerShape(6.dp),
                    ),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                ) {
                    with(renderer) {
                        if (showFighter) {
                            renderFighterPreview(
                                tier = previewTier,
                                weapon = previewWeapon,
                                enemyProfile = previewEnemy,
                                loadout = previewLoadout,
                                frameTimeSec = frameTimeSec,
                            )
                        } else {
                            renderWeaponPreview(
                                weapon = previewWeapon,
                                tunicColorHex = previewLoadout?.chestplate?.tunicColorHex ?: previewTier.tunicColorHex,
                                metalTintHex = previewLoadout?.chestplate?.metalTintHex ?: previewTier.metalTintHex,
                                tiltRad = 0.34f,
                                showShield = true,
                            )
                        }
                    }
                }

                // Subtle top-left corner tags inside pedestal
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (previewEnemy?.isBoss == true) {
                        ArmoryTagChip(text = "BOSS", color = ArterialCrimson)
                    }
                    if (!showFighter) {
                        if (previewWeapon.canHalfSword) ArmoryTagChip(text = "HALF-SWORD", color = ForgedGold)
                        if (previewWeapon.isTwoHandedStandard) ArmoryTagChip(text = "2-HAND", color = SteelLight)
                        if (previewWeapon.hasShield) ArmoryTagChip(text = "SHIELD", color = SteelLight)
                    } else if (previewEnemy != null) {
                        ArmoryTagChip(text = "LVL ${previewEnemy.level}", color = ForgedGold)
                    } else {
                        ArmoryTagChip(text = "CUSTOM", color = ForgedGold)
                    }
                }
            }

            // Title & compact description
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ParchmentBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ParchmentMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Detailed stat readouts based on inspection mode
            if (!showFighter) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatBar(label = "REACH", value = previewWeapon.ratingReach / 5f, modifier = Modifier.weight(1f))
                    StatBar(label = "PEN", value = previewWeapon.ratingArmorPen / 5f, modifier = Modifier.weight(1f))
                    StatBar(label = "SPEED", value = previewWeapon.ratingSpeed / 5f, modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MiniMetric("CUT", (previewWeapon.cutDamage * 100).toInt().toString(), Modifier.weight(1f))
                    MiniMetric("THR", (previewWeapon.thrustDamage * 100).toInt().toString(), Modifier.weight(1f))
                    MiniMetric("BLT", (previewWeapon.bluntDamage * 100).toInt().toString(), Modifier.weight(1f))
                    MiniMetric("WT", String.format(java.util.Locale.US, "%.1f", previewWeapon.mass), Modifier.weight(1f))
                }
            } else {
                val activeLoadout = previewLoadout ?: previewEnemy?.armorLoadout ?: com.example.game.ArmorLoadout.fromTier(previewTier)
                val bonus = previewEnemy?.armorBonus ?: 0f
                val armorHead = (activeLoadout.protectionFor(HitZone.HEAD) + bonus).coerceAtMost(0.94f)
                val armorTorso = (activeLoadout.protectionFor(HitZone.TORSO) + bonus).coerceAtMost(0.94f)
                val armorLimbs = (((activeLoadout.protectionFor(HitZone.ARMS) + activeLoadout.protectionFor(HitZone.LEGS)) * 0.5f) + bonus).coerceAtMost(0.94f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatBar(label = "HEAD", value = armorHead, modifier = Modifier.weight(1f))
                    StatBar(label = "TORSO", value = armorTorso, modifier = Modifier.weight(1f))
                    StatBar(label = "LIMBS", value = armorLimbs, modifier = Modifier.weight(1f))
                }
                if (previewEnemy != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MiniMetric("HP", "x${String.format(java.util.Locale.US, "%.1f", previewEnemy.hpScale)}", Modifier.weight(1f))
                        MiniMetric("DMG", "x${String.format(java.util.Locale.US, "%.1f", previewEnemy.damageScale)}", Modifier.weight(1f))
                        MiniMetric("AI", "${(previewEnemy.aiAggression * 100).toInt()}%", Modifier.weight(1f))
                        MiniMetric("DEF", "${(previewEnemy.aiDefense * 100).toInt()}%", Modifier.weight(1f))
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MiniMetric("NECK", "${(activeLoadout.protectionFor(HitZone.NECK) * 100).toInt()}%", Modifier.weight(1f))
                        MiniMetric("FEET", "${(activeLoadout.footings.footArmor * 100).toInt()}%", Modifier.weight(1f))
                        MiniMetric("WT", "x${String.format(java.util.Locale.US, "%.2f", activeLoadout.weightMultiplier)}", Modifier.weight(1f))
                    }
                }
            }

            if (secondaryCtaLabel != null && onSecondaryCtaClick != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onCtaClick,
                        enabled = ctaEnabled,
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ctaContainerColor,
                            contentColor = IronObsidian,
                            disabledContainerColor = IronObsidian.copy(alpha = 0.72f),
                            disabledContentColor = ParchmentDim,
                        ),
                        border = BorderStroke(
                            1.5.dp,
                            if (ctaEnabled) ForgedGold else ArterialCrimson.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(48.dp)
                            .testTag(ctaTag),
                    ) {
                        Text(
                            text = ctaLabel,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = onSecondaryCtaClick,
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Oxblood,
                            contentColor = ParchmentBright,
                        ),
                        border = BorderStroke(1.25.dp, ForgedGold.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag(secondaryCtaTag),
                    ) {
                        Text(
                            text = secondaryCtaLabel,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Button(
                    onClick = onCtaClick,
                    enabled = ctaEnabled,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ctaContainerColor,
                        contentColor = ParchmentBright,
                    ),
                    border = BorderStroke(1.5.dp, ForgedGold.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag(ctaTag),
                ) {
                    Text(
                        text = ctaLabel,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun WeaponGridCard(
    renderer: ArenaRenderer,
    weapon: WeaponType,
    isSelected: Boolean,
    isPreviewed: Boolean,
    isOwned: Boolean,
    canAfford: Boolean,
    tunicColorHex: Long,
    metalTintHex: Long,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = when {
            isSelected || isPreviewed -> IronSlate
            isOwned -> IronCharcoal
            else -> IronObsidian.copy(alpha = 0.90f)
        },
        border = BorderStroke(
            width = if (isSelected || isPreviewed) 1.5.dp else 1.dp,
            color = when {
                isSelected -> ForgedGold
                isPreviewed -> BalanceAmber
                isOwned -> IronBorder
                else -> IronBorder.copy(alpha = 0.55f)
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clickable(onClick = onClick)
            .testTag("weapon_card_${weapon.name.lowercase()}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = weapon.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) ParchmentBright else ParchmentMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isSelected && isOwned) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Equipped",
                        tint = ForgedGold,
                        modifier = Modifier.size(16.dp),
                    )
                } else if (!isOwned) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Locked",
                        tint = if (canAfford) ForgedGold else ParchmentDim,
                        modifier = Modifier.size(14.dp),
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
                            tiltRad = 0.22f,
                            showShield = true,
                        )
                    }
                }
                Row(
                    modifier = Modifier.align(Alignment.BottomStart),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (weapon.canHalfSword) TinyBadge("HS", ForgedGold)
                    if (weapon.hasShield) TinyBadge("SHD", SteelLight)
                    if (weapon.armorPen >= 0.70f) TinyBadge("AP", BalanceAmber)
                }
                if (!isOwned) {
                    Box(modifier = Modifier.align(Alignment.BottomEnd)) {
                        TinyBadge(
                            text = "${weapon.priceGold} G",
                            color = if (canAfford) ForgedGold else ArterialCrimson,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ArmorGridCard(
    tier: ArmorTier,
    isUnlocked: Boolean,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDuel: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isSelected) IronSlate else IronCharcoal,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) ForgedGold else IronBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("tier_card_${tier.name.lowercase()}"),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    // Heraldic swatch reflecting exact armor colors
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color(tier.tunicColorHex),
                        border = BorderStroke(1.5.dp, Color(tier.metalTintHex)),
                        modifier = Modifier.size(30.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isUnlocked) {
                                    if (isSelected) Icons.Default.Check else Icons.Default.Star
                                } else {
                                    Icons.Default.Lock
                                },
                                contentDescription = null,
                                tint = if (isUnlocked) ForgedGold else ParchmentBright.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "T${tier.tierNumber} • ${tier.title.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isUnlocked) ParchmentBright else ParchmentDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = tier.opponentName,
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatBar(label = "ARMOR", value = tier.armorTorso, modifier = Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = ArterialCrimson.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, ArterialCrimson.copy(alpha = 0.65f)),
                    onClick = onDuel,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("challenge_tier_${tier.tierNumber}"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        Text(
                            text = "DUEL",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentBright,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun EndlessChallengerRow(
    profile: EnemyProfile,
    isSelected: Boolean,
    isCurrent: Boolean,
    onInspect: () -> Unit,
    onFight: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isSelected) IronSlate else IronCharcoal,
        border = BorderStroke(
            width = if (isSelected || profile.isBoss) 1.5.dp else 1.dp,
            color = when {
                isSelected -> ForgedGold
                profile.isBoss -> ArterialCrimson.copy(alpha = 0.72f)
                else -> IronBorder
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect)
            .testTag("endless_row_${profile.level}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(profile.tunicColorHex),
                    border = BorderStroke(1.5.dp, Color(profile.metalTintHex)),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = profile.level.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = ParchmentBright,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = ParchmentBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (profile.isBoss) {
                            TinyBadge("BOSS", ArterialCrimson)
                        } else if (isCurrent) {
                            TinyBadge("NEXT", ForgedGold)
                        }
                    }
                    Text(
                        text = "${profile.rankTitle} • ${profile.weapon.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = if (isCurrent) Oxblood else IronObsidian,
                border = BorderStroke(1.dp, if (isCurrent || profile.isBoss) ForgedGold else IronBorder),
                onClick = onFight,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("endless_fight_${profile.level}"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = "FIGHT",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentBright,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ArmoryTagChip(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(3.dp),
        color = color.copy(alpha = 0.22f),
        border = BorderStroke(0.75.dp, color.copy(alpha = 0.7f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun TinyBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(2.dp),
        color = color.copy(alpha = 0.24f),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.75f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun StatBar(label: String, value: Float, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = ParchmentDim)
            Text(
                text = "${(value.coerceIn(0f, 1f) * 100).toInt()}",
                style = MaterialTheme.typography.labelSmall,
                color = ParchmentMuted,
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .background(IronObsidian, RoundedCornerShape(2.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value.coerceIn(0f, 1f))
                    .height(5.dp)
                    .background(ForgedGold, RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
private fun MiniMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = IronObsidian.copy(alpha = 0.78f),
        border = BorderStroke(0.75.dp, IronBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = value, style = MaterialTheme.typography.labelMedium, color = ParchmentBright, maxLines = 1)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = ParchmentDim, maxLines = 1)
        }
    }
}

@Composable
internal fun ArmorPieceCard(
    name: String,
    desc: String,
    armorValue: Float,
    weight: Float,
    isSelected: Boolean,
    tag: String,
    onClick: () -> Unit,
    drawIcon: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isSelected) IronSlate else IronCharcoal,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) ForgedGold else IronBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(98.dp)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .background(IronObsidian.copy(alpha = 0.85f), RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                ) {
                    drawIcon()
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) ParchmentBright else ParchmentMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isSelected) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Equipped",
                            tint = ForgedGold,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    text = desc,
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                StatBar(label = "DEF • WT x${String.format(java.util.Locale.US, "%.2f", weight)}", value = armorValue)
            }
        }
    }
}
