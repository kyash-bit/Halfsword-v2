package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.CheatCatalog
import com.example.game.CheatCategory
import com.example.game.CheatEntry
import com.example.game.CheatKind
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
    onActivateCheat: (CheatEntry) -> String?,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }

    // Catalog filter state (unlocked view)
    var selectedCategory by remember { mutableStateOf<CheatCategory?>(null) } // null = ALL
    var searchQuery by remember { mutableStateOf("") }
    var activeOnly by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val filteredCheats by remember {
        derivedStateOf {
            val base = selectedCategory?.let { CheatCatalog.byCategory[it].orEmpty() } ?: CheatCatalog.all
            val q = searchQuery.trim().lowercase()
            base.filter { entry ->
                if (activeOnly && !cheats.activeIds.contains(entry.id)) return@filter false
                if (q.isEmpty()) return@filter true
                entry.name.lowercase().contains(q) ||
                    entry.shortDesc.lowercase().contains(q) ||
                    entry.code.lowercase().contains(q) ||
                    entry.category.label.lowercase().contains(q)
            }
        }
    }

    fun attemptUnlock() {
        if (onUnlock(passwordInput)) {
            showError = false
            passwordInput = ""
            statusNotice = null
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
                .background(IronObsidian.copy(alpha = 0.86f))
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
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .then(
                        if (cheats.unlocked) {
                            Modifier
                                .fillMaxWidth(0.96f)
                                .fillMaxHeight(0.94f)
                        } else {
                            Modifier.widthIn(max = 420.dp).fillMaxWidth()
                        },
                    )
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
                    CornerRivet(modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
                    CornerRivet(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
                    CornerRivet(modifier = Modifier.align(Alignment.BottomStart).padding(6.dp))
                    CornerRivet(modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp))

                    if (!cheats.unlocked) {
                        LockedLedgerView(
                            passwordInput = passwordInput,
                            passwordVisible = passwordVisible,
                            showError = showError,
                            onPasswordChange = {
                                passwordInput = it
                                if (showError) showError = false
                            },
                            onToggleVisibility = { passwordVisible = !passwordVisible },
                            onAttemptUnlock = { attemptUnlock() },
                            onDismiss = onDismiss,
                        )
                    } else {
                        UnlockedLedgerView(
                            cheats = cheats,
                            inArena = inArena,
                            selectedCategory = selectedCategory,
                            searchQuery = searchQuery,
                            activeOnly = activeOnly,
                            statusNotice = statusNotice,
                            filteredCheats = filteredCheats,
                            onSelectCategory = { selectedCategory = it },
                            onSearchChange = { searchQuery = it },
                            onToggleActiveOnly = { activeOnly = !activeOnly },
                            onCheatClick = { entry ->
                                val msg = onActivateCheat(entry)
                                statusNotice = msg
                            },
                            onClearAll = {
                                onClearAll()
                                statusNotice = "ALL TOGGLES CLEARED"
                            },
                            onLock = {
                                onLock()
                                statusNotice = null
                            },
                            onDismiss = onDismiss,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LockedLedgerView(
    passwordInput: String,
    passwordVisible: Boolean,
    showError: Boolean,
    onPasswordChange: (String) -> Unit,
    onToggleVisibility: () -> Unit,
    onAttemptUnlock: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = IronObsidian,
                border = BorderStroke(1.5.dp, ForgedGold),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = ForgedGold,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column {
                Text(
                    text = "SEALED LEDGER",
                    style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.sp),
                    color = ForgedGold,
                )
                Text(
                    text = "1,000 ROYAL DECREES • ENTER SEAL",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                    color = ParchmentMuted,
                )
            }
        }

        HorizontalDivider(color = ForgedGold.copy(alpha = 0.35f))

        OutlinedTextField(
            value = passwordInput,
            onValueChange = onPasswordChange,
            label = { Text("ROYAL PASSWORD", style = MaterialTheme.typography.labelSmall) },
            placeholder = { Text("Enter passphrase...", color = ParchmentDim) },
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Default.Key, contentDescription = null, tint = ForgedGold, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                IconButton(
                    onClick = onToggleVisibility,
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
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            isError = showError,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onAttemptUnlock() }),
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
                onClick = onAttemptUnlock,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Oxblood, contentColor = ParchmentBright),
                border = BorderStroke(1.5.dp, ForgedGold),
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
                    .testTag("cheats_unlock_button"),
            ) {
                Text("UNSEAL", style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp))
            }
        }
    }
}

@Composable
private fun UnlockedLedgerView(
    cheats: CheatState,
    inArena: Boolean,
    selectedCategory: CheatCategory?,
    searchQuery: String,
    activeOnly: Boolean,
    statusNotice: String?,
    filteredCheats: List<CheatEntry>,
    onSelectCategory: (CheatCategory?) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleActiveOnly: () -> Unit,
    onCheatClick: (CheatEntry) -> Unit,
    onClearAll: () -> Unit,
    onLock: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        // Ultra-compact top bar: crest + active counter + search + small action chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Oxblood,
                border = BorderStroke(1.dp, ForgedGold),
                modifier = Modifier.size(26.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, tint = ForgedGold, modifier = Modifier.size(14.dp))
                }
            }
            Text(
                text = "DECREES (${CheatCatalog.all.size})",
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp, fontSize = 12.sp),
                color = ForgedGold,
                maxLines = 1,
            )
            if (cheats.activeCount > 0) {
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = Oxblood,
                    border = BorderStroke(0.75.dp, ForgedGold),
                ) {
                    Text(
                        text = "${cheats.activeCount} ON",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = ForgedGold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }

            // Compact inline search field
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = IronObsidian,
                border = BorderStroke(1.dp, IronBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = ParchmentDim, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search 1,000 cheats or code (IB-0001)...",
                                color = ParchmentDim,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = ParchmentBright, fontSize = 11.sp),
                            cursorBrush = SolidColor(ForgedGold),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cheats_search_input"),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clickable { onSearchChange("") },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = ParchmentMuted, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }

            SmallHeaderPill(
                text = if (activeOnly) "ACTIVE ✓" else "ACTIVE",
                bg = if (activeOnly) ForgedGold.copy(alpha = 0.25f) else IronObsidian,
                border = if (activeOnly) ForgedGold else IronBorder,
                textColor = if (activeOnly) ForgedGold else ParchmentMuted,
                tag = "cheats_active_filter",
                onClick = onToggleActiveOnly,
            )
            SmallHeaderPill(
                text = "RESET",
                bg = IronObsidian,
                border = BalanceAmber.copy(alpha = 0.65f),
                textColor = BalanceAmber,
                tag = "cheats_clear_button",
                onClick = onClearAll,
            )
            SmallHeaderPill(
                text = "SEAL",
                bg = IronObsidian,
                border = ArterialCrimson.copy(alpha = 0.7f),
                textColor = ArterialCrimson,
                tag = "cheats_relock_button",
                onClick = onLock,
            )
            SmallHeaderPill(
                text = "DONE",
                bg = Oxblood,
                border = ForgedGold,
                textColor = ParchmentBright,
                tag = "cheats_done_button",
                onClick = onDismiss,
            )
        }

        // Scrollable category tab pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryPill(
                label = "ALL",
                count = CheatCatalog.all.size,
                selected = selectedCategory == null,
                tag = "cheat_cat_all",
                onClick = { onSelectCategory(null) },
            )
            for (cat in CheatCategory.entries) {
                val count = CheatCatalog.byCategory[cat]?.size ?: 0
                CategoryPill(
                    label = cat.label,
                    count = count,
                    selected = selectedCategory == cat,
                    tag = "cheat_cat_${cat.name.lowercase()}",
                    onClick = { onSelectCategory(cat) },
                )
            }
        }

        // Optional crisp status bar when user clicks a cheat
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = statusNotice ?: if (inArena) "IN-ARENA READY • ${filteredCheats.size} SHOWN" else "TAP ANY SMALL DECREE • ${filteredCheats.size} SHOWN",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.8.sp),
                color = if (statusNotice != null) ForgedGold else ParchmentDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "SEAL: Kyuubi123",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                color = ParchmentDim.copy(alpha = 0.65f),
            )
        }

        HorizontalDivider(color = IronBorder.copy(alpha = 0.6f))

        // High-density small button grid — 4 to 6 compact pills per row on landscape phone
        if (filteredCheats.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "NO MATCHING DECREES FOUND",
                    style = MaterialTheme.typography.labelMedium,
                    color = ParchmentDim,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(bottom = 4.dp),
            ) {
                items(filteredCheats, key = { it.id }) { entry ->
                    val isActive = entry.kind == CheatKind.TOGGLE && cheats.activeIds.contains(entry.id)
                    CompactCheatButton(
                        entry = entry,
                        active = isActive,
                        onClick = { onCheatClick(entry) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactCheatButton(
    entry: CheatEntry,
    active: Boolean,
    onClick: () -> Unit,
) {
    val isAction = entry.kind == CheatKind.ACTION
    val accentColor = when {
        active -> ForgedGold
        isAction -> when (entry.category) {
            CheatCategory.TREASURY -> ForgedGold
            CheatCategory.GAUNTLET -> VictoryEmerald
            CheatCategory.AI -> ArterialCrimson
            else -> BalanceAmber
        }
        else -> IronBorder
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(4.dp),
        color = when {
            active -> Oxblood
            isAction -> IronObsidian.copy(alpha = 0.92f)
            else -> IronObsidian.copy(alpha = 0.72f)
        },
        border = BorderStroke(
            width = if (active) 1.25.dp else 0.75.dp,
            color = accentColor.copy(alpha = if (active) 1f else 0.55f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .testTag("cheat_btn_${entry.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    fontSize = 9.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) ParchmentBright else ParchmentMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${entry.code} • ${if (isAction) "DO" else if (active) "ON" else "OFF"}",
                    fontSize = 7.5.sp,
                    lineHeight = 8.sp,
                    color = when {
                        active -> ForgedGold
                        isAction -> accentColor.copy(alpha = 0.85f)
                        else -> ParchmentDim
                    },
                    maxLines = 1,
                )
            }
            if (active) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(ForgedGold, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun CategoryPill(
    label: String,
    count: Int,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(3.dp),
        color = if (selected) Oxblood else IronObsidian.copy(alpha = 0.8f),
        border = BorderStroke(
            width = if (selected) 1.dp else 0.75.dp,
            color = if (selected) ForgedGold else IronBorder,
        ),
        modifier = Modifier
            .height(26.dp)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) ParchmentBright else ParchmentMuted,
                maxLines = 1,
            )
            Text(
                text = count.toString(),
                fontSize = 8.sp,
                color = if (selected) ForgedGold else ParchmentDim,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SmallHeaderPill(
    text: String,
    bg: Color,
    border: Color,
    textColor: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(4.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .height(30.dp)
            .testTag(tag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Text(
                text = text,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp,
                color = textColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CornerRivet(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(5.dp)
            .background(ForgedGold.copy(alpha = 0.55f), CircleShape),
    )
}
