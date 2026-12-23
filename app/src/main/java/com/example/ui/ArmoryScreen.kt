package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
import com.example.ui.theme.SteelLight

@Composable
fun ArmoryScreen(
    progress: ProgressState,
    onSelectWeapon: (WeaponType) -> Unit,
    onSelectPlayerTier: (ArmorTier) -> Unit,
    onStartTournament: () -> Unit,
    onStartBout: (ArmorTier) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(IronCharcoal, IronObsidian),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.action_armory),
                    style = MaterialTheme.typography.headlineSmall,
                    color = ParchmentBright,
                )
                Text(
                    text = "FORGE YOUR LOADOUT & CHOOSE A CHALLENGER",
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentDim,
                )
            }
        }

        // Scrollable Weapon & Armor Tier Lists
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                SectionLabel(text = stringResource(R.string.label_weapon_select))
            }
            items(WeaponType.entries, key = { it.name }) { weapon ->
                val isSelected = weapon == progress.selectedWeapon
                WeaponCard(
                    weapon = weapon,
                    isSelected = isSelected,
                    onClick = { onSelectWeapon(weapon) },
                )
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
                SectionLabel(text = stringResource(R.string.label_armor_tier))
            }
            items(ArmorTier.entries, key = { it.name }) { tier ->
                val unlocked = (tier.tierNumber - 1) <= progress.highestUnlockedTier
                val isSelected = tier == progress.selectedPlayerTier
                ArmorTierCard(
                    tier = tier,
                    isUnlocked = unlocked,
                    isSelected = isSelected,
                    onSelectArmor = { if (unlocked) onSelectPlayerTier(tier) },
                    onChallenge = { onStartBout(tier) },
                )
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }

        // Sticky bottom launch CTA
        Surface(
            color = IronCharcoal.copy(alpha = 0.95f),
            border = BorderStroke(1.dp, IronBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Button(
                    onClick = onStartTournament,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Oxblood,
                        contentColor = ParchmentBright,
                    ),
                    border = BorderStroke(1.5.dp, ForgedGold.copy(alpha = 0.78f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .height(52.dp)
                        .testTag("armory_fight_button"),
                ) {
                    Text(
                        text = "FIGHT AS ${progress.selectedPlayerTier.title.uppercase()}  •  ${progress.selectedWeapon.displayName.uppercase()}",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(color = ForgedGold),
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
    )
}

@Composable
private fun WeaponCard(
    weapon: WeaponType,
    isSelected: Boolean,
    onClick: () -> Unit,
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
            .clickable(onClick = onClick)
            .testTag("weapon_card_${weapon.name.lowercase()}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = weapon.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isSelected) ParchmentBright else ParchmentMuted,
                    )
                    if (weapon.canHalfSword) {
                        Spacer(modifier = Modifier.width(8.dp))
                        TagChip(text = "HALF-SWORD", highlight = true)
                    }
                    if (weapon.hasShield) {
                        Spacer(modifier = Modifier.width(8.dp))
                        TagChip(text = "SHIELD", highlight = false)
                    }
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = ForgedGold,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = weapon.shortDesc,
                style = MaterialTheme.typography.bodyMedium,
                color = ParchmentDim,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RatingBar(label = "REACH", value = weapon.ratingReach, modifier = Modifier.weight(1f))
                RatingBar(label = "ARMOR PEN", value = weapon.ratingArmorPen, modifier = Modifier.weight(1f))
                RatingBar(label = "SPEED", value = weapon.ratingSpeed, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TagChip(text: String, highlight: Boolean) {
    Surface(
        shape = RoundedCornerShape(3.dp),
        color = if (highlight) ForgedGold.copy(alpha = 0.16f) else SteelLight.copy(alpha = 0.14f),
        border = BorderStroke(
            0.75.dp,
            if (highlight) ForgedGold.copy(alpha = 0.6f) else SteelLight.copy(alpha = 0.45f),
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlight) ForgedGold else SteelLight,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun RatingBar(label: String, value: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = ParchmentDim)
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (i in 1..5) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .background(
                            color = if (i <= value) ForgedGold else IronBorder,
                            shape = RoundedCornerShape(2.dp),
                        ),
                )
            }
        }
    }
}

@Composable
private fun ArmorTierCard(
    tier: ArmorTier,
    isUnlocked: Boolean,
    isSelected: Boolean,
    onSelectArmor: () -> Unit,
    onChallenge: () -> Unit,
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
            .clickable(onClick = onSelectArmor)
            .testTag("tier_card_${tier.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = if (isUnlocked) Oxblood.copy(alpha = 0.35f) else IronObsidian,
                    border = BorderStroke(1.dp, if (isUnlocked) ForgedGold.copy(alpha = 0.5f) else IronBorder),
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isUnlocked) Icons.Default.Shield else Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (isUnlocked) ForgedGold else ParchmentDim,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "TIER ${tier.tierNumber}  •  ${tier.title.uppercase()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isUnlocked) ParchmentBright else ParchmentDim,
                    )
                    Text(
                        text = "${tier.armorDesc}  —  vs ${tier.opponentName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ParchmentDim,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = ArterialCrimson.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, ArterialCrimson.copy(alpha = 0.65f)),
                onClick = onChallenge,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("challenge_tier_${tier.tierNumber}"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp),
                ) {
                    Text(
                        text = "DUEL",
                        style = MaterialTheme.typography.labelMedium,
                        color = ParchmentBright,
                    )
                }
            }
        }
    }
}
