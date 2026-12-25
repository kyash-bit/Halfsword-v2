package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.CheatState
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
import com.example.ui.theme.VictoryEmerald

@Composable
fun CheatsDialog(
    cheats: CheatState,
    inArena: Boolean,
    onUnlock: (String) -> Boolean,
    onLock: () -> Unit,
    onToggleCheat: ((CheatState) -> CheatState) -> Unit,
    onGrantGold: () -> Unit,
    onUnlockAllWeapons: () -> Unit,
    onSkipLevels: () -> Unit,
    onSlayEnemyNow: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }
    var actionNotice by remember { mutableStateOf<String?>(null) }

    fun attemptUnlock() {
        if (onUnlock(passwordInput)) {
            showError = false
            passwordInput = ""
            actionNotice = null
        } else {
            showError = true
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(IronObsidian.copy(alpha = 0.84f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = IronCharcoal,
                border = BorderStroke(
                    width = 2.dp,
                    color = if (cheats.unlocked) ForgedGold else Oxblood,
                ),
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .widthIn(max = if (cheats.unlocked) 620.dp else 430.dp)
                    .fillMaxWidth()
                    .clickable(enabled = false) {}
                    .testTag("cheats_dialog"),
            ) {
                Box(
                    modifier = Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(
                                IronSlate.copy(alpha = 0.72f),
                                IronCharcoal,
                                IronObsidian.copy(alpha = 0.96f),
                            ),
                        ),
                    ),
                ) {
                    // Decorative iron corner rivets matching the arena armor theme
                    CornerRivet(modifier = Modifier.align(Alignment.TopStart).padding(8.dp))
                    CornerRivet(modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
                    CornerRivet(modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
                    CornerRivet(modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Wax-seal crest header
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (cheats.unlocked) Oxblood else IronObsidian,
                                border = BorderStroke(1.5.dp, ForgedGold),
                                modifier = Modifier.size(34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (cheats.unlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = ForgedGold,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = if (cheats.unlocked) "ROYAL DECREE • CHEATS" else "SEALED LEDGER",
                                    style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.sp),
                                    color = ForgedGold,
                                )
                                Text(
                                    text = if (cheats.unlocked) {
                                        "UNSEALED BY ROYAL AUTHORITY"
                                    } else {
                                        "ENTER THE ROYAL SEAL TO UNLOCK"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                                    color = ParchmentMuted,
                                )
                            }
                        }

                        HorizontalDivider(color = ForgedGold.copy(alpha = 0.35f))

                        if (!cheats.unlocked) {
                            // LOCKED STATE — Password Prompt
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = {
                                    passwordInput = it
                                    if (showError) showError = false
                                },
                                label = { Text("ROYAL PASSWORD", style = MaterialTheme.typography.labelSmall) },
                                placeholder = { Text("Enter passphrase...", color = ParchmentDim) },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Key,
                                        contentDescription = null,
                                        tint = ForgedGold,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { passwordVisible = !passwordVisible },
                                        modifier = Modifier.testTag("cheats_password_visibility"),
                                    ) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                            tint = ParchmentMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                isError = showError,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { attemptUnlock() }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = IronObsidian,
                                    unfocusedContainerColor = IronObsidian.copy(alpha = 0.85f),
                                    errorContainerColor = IronObsidian,
                                    focusedBorderColor = ForgedGold,
                                    unfocusedBorderColor = IronBorder,
                                    errorBorderColor = ArterialCrimson,
                                    focusedLabelColor = ForgedGold,
                                    unfocusedLabelColor = ParchmentMuted,
                                    focusedTextColor = ParchmentBright,
                                    unfocusedTextColor = ParchmentBright,
                                    errorTextColor = ParchmentBright,
                                    cursorColor = ForgedGold,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cheats_password_input"),
                            )

                            if (showError) {
                                Text(
                                    text = "WRONG SEAL — ACCESS DENIED",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ArterialCrimson,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag("cheats_error_text"),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, IronBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("cheats_close_button"),
                                ) {
                                    Text("CLOSE", style = MaterialTheme.typography.labelLarge, color = ParchmentMuted)
                                }
                                Button(
                                    onClick = { attemptUnlock() },
                                    shape = RoundedCornerShape(4.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Oxblood,
                                        contentColor = ParchmentBright,
                                    ),
                                    border = BorderStroke(1.5.dp, ForgedGold),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(48.dp)
                                        .testTag("cheats_unlock_button"),
                                ) {
                                    Text("UNSEAL", style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp))
                                }
                            }
                        } else {
                            // UNLOCKED STATE — 2-column combat decree toggles
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CheatToggleTile(
                                    label = "GOD MODE",
                                    detail = "Immune to all harm",
                                    icon = Icons.Default.Shield,
                                    active = cheats.godMode,
                                    tag = "cheat_toggle_god_mode",
                                    onClick = { onToggleCheat { it.copy(godMode = !it.godMode) } },
                                    modifier = Modifier.weight(1f),
                                )
                                CheatToggleTile(
                                    label = "ONE-HIT KILL",
                                    detail = "Bypasses all armor",
                                    icon = Icons.Default.Bolt,
                                    active = cheats.oneHitKill,
                                    tag = "cheat_toggle_one_hit",
                                    onClick = { onToggleCheat { it.copy(oneHitKill = !it.oneHitKill) } },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CheatToggleTile(
                                    label = "INF. STAMINA",
                                    detail = "Never tire in battle",
                                    icon = Icons.Default.BatteryChargingFull,
                                    active = cheats.infiniteStamina,
                                    tag = "cheat_toggle_stamina",
                                    onClick = { onToggleCheat { it.copy(infiniteStamina = !it.infiniteStamina) } },
                                    modifier = Modifier.weight(1f),
                                )
                                CheatToggleTile(
                                    label = "IRON BALANCE",
                                    detail = "Unknockdownable",
                                    icon = Icons.Default.WorkspacePremium,
                                    active = cheats.ironBalance,
                                    tag = "cheat_toggle_balance",
                                    onClick = { onToggleCheat { it.copy(ironBalance = !it.ironBalance) } },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CheatToggleTile(
                                    label = "INSTANT BEHEAD",
                                    detail = "Decapitates on kill",
                                    icon = Icons.Default.ContentCut,
                                    active = cheats.instantBehead,
                                    tag = "cheat_toggle_behead",
                                    onClick = { onToggleCheat { it.copy(instantBehead = !it.instantBehead) } },
                                    modifier = Modifier.weight(1f),
                                )
                                CheatToggleTile(
                                    label = "SUPER GORE",
                                    detail = "3x blood & bone",
                                    icon = Icons.Default.WaterDrop,
                                    active = cheats.superGore,
                                    tag = "cheat_toggle_gore",
                                    onClick = { onToggleCheat { it.copy(superGore = !it.superGore) } },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            HorizontalDivider(color = IronBorder.copy(alpha = 0.7f))

                            // Treasury & Instant Decree actions
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CheatActionTile(
                                    label = "+5,000 G",
                                    icon = Icons.Default.Paid,
                                    accent = ForgedGold,
                                    tag = "cheat_action_gold",
                                    onClick = {
                                        onGrantGold()
                                        actionNotice = "+5,000 GOLD ADDED TO PURSE"
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                CheatActionTile(
                                    label = "ALL WEAPONS",
                                    icon = Icons.Default.LockOpen,
                                    accent = BalanceAmber,
                                    tag = "cheat_action_weapons",
                                    onClick = {
                                        onUnlockAllWeapons()
                                        actionNotice = "ALL 48 WEAPONS UNLOCKED"
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                CheatActionTile(
                                    label = "+5 LVL",
                                    icon = Icons.Default.FastForward,
                                    accent = VictoryEmerald,
                                    tag = "cheat_action_skip_levels",
                                    onClick = {
                                        onSkipLevels()
                                        actionNotice = "ADVANCED +5 GAUNTLET LEVELS"
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                if (inArena && onSlayEnemyNow != null) {
                                    CheatActionTile(
                                        label = "SLAY FOE",
                                        icon = Icons.Default.Dangerous,
                                        accent = ArterialCrimson,
                                        tag = "cheat_action_slay",
                                        onClick = {
                                            onSlayEnemyNow()
                                            onDismiss()
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            if (actionNotice != null) {
                                Text(
                                    text = actionNotice ?: "",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                                    color = ForgedGold,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onLock()
                                        actionNotice = null
                                    },
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, ArterialCrimson.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("cheats_relock_button"),
                                ) {
                                    Text("RE-SEAL LEDGER", style = MaterialTheme.typography.labelMedium, color = ArterialCrimson)
                                }
                                Button(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(4.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Oxblood,
                                        contentColor = ParchmentBright,
                                    ),
                                    border = BorderStroke(1.5.dp, ForgedGold),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("cheats_done_button"),
                                ) {
                                    Text("DONE", style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.5.sp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CheatToggleTile(
    label: String,
    detail: String,
    icon: ImageVector,
    active: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (active) Oxblood.copy(alpha = 0.90f) else IronObsidian.copy(alpha = 0.80f),
        border = BorderStroke(
            width = if (active) 1.5.dp else 1.dp,
            color = if (active) ForgedGold else IronBorder,
        ),
        modifier = modifier
            .height(50.dp)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) ForgedGold else ParchmentDim,
                    modifier = Modifier.size(18.dp),
                )
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) ParchmentBright else ParchmentMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) ParchmentBright.copy(alpha = 0.78f) else ParchmentDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(3.dp),
                color = if (active) ForgedGold else IronCharcoal,
                border = BorderStroke(0.75.dp, if (active) ParchmentBright else IronBorder),
            ) {
                Text(
                    text = if (active) "ON" else "OFF",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) IronObsidian else ParchmentDim,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun CheatActionTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = IronObsidian.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.8f)),
        modifier = modifier
            .height(48.dp)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ParchmentBright,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CornerRivet(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(6.dp)
            .background(ForgedGold.copy(alpha = 0.55f), CircleShape),
    )
}
