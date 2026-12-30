package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Whatshot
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.theme.Oxblood
import com.example.ui.theme.ParchmentBright
import com.example.ui.theme.ParchmentDim
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.VictoryEmerald
import java.text.NumberFormat
import java.util.Locale

private val CONSOLE_PINNED_IDS = listOf(
    "admin_win_bout",
    "summon_dragon",
    "admin_mount_dragon",
    "admin_slay_dragon",
    "admin_heal_both",
    "admin_full_recover",
    "admin_smite_foe",
    "admin_launch_foe",
    "admin_clear_gore",
    "admin_max_account",
    "god_mode",
    "one_hit_kill",
    "admin_auto_revive",
    "admin_dragon_always",
    "admin_dragon_hold",
    "admin_dragon_onetap",
    "dragon_event_50",
    "infinite_stamina",
    "iron_balance",
    "admin_hyper_crit",
    "admin_shield_breaker",
    "admin_blood_nova",
    "super_gore",
    "always_dismember",
    "free_shop",
    "ai_passive",
    "admin_enemy_berserk",
    "admin_zero_hitstop",
)

private val CONSOLE_PINNED_SET = CONSOLE_PINNED_IDS.toSet()

private enum class AdminTab {
    CONSOLE,
    CATEGORY,
    ALL,
}

private enum class AdminKindFilter(val label: String) {
    ALL("ALL"),
    TOGGLE("TOGGLES"),
    ACTION("COMMANDS"),
}

private data class AdminPresetSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val toggleIds: List<String>,
    val actionIds: List<String> = emptyList(),
)

private val ADMIN_PRESETS = listOf(
    AdminPresetSpec(
        id = "god_duelist",
        title = "GOD DUELIST",
        subtitle = "God + OHK + Inf Stam",
        icon = Icons.Default.Security,
        accent = ForgedGold,
        toggleIds = listOf("god_mode", "one_hit_kill", "infinite_stamina", "iron_balance", "admin_hyper_crit"),
    ),
    AdminPresetSpec(
        id = "wyrm_slayer",
        title = "WYRM MASTER",
        subtitle = "100% Wyrm + Easy Hold",
        icon = Icons.Default.Whatshot,
        accent = Color(0xFFFF6D3A),
        toggleIds = listOf("admin_dragon_always", "admin_dragon_hold", "admin_dragon_onetap"),
        actionIds = listOf("summon_dragon"),
    ),
    AdminPresetSpec(
        id = "gore_chaos",
        title = "BLOOD CHAOS",
        subtitle = "Super Gore + Blood Nova",
        icon = Icons.Default.WaterDrop,
        accent = ArterialCrimson,
        toggleIds = listOf("super_gore", "always_dismember", "helm_pop", "admin_blood_nova", "gore_tier_25"),
    ),
    AdminPresetSpec(
        id = "max_account",
        title = "MAX PROFILE",
        subtitle = "999K Gold + All Gear",
        icon = Icons.Default.RocketLaunch,
        accent = VictoryEmerald,
        toggleIds = listOf("free_shop"),
        actionIds = listOf("admin_max_account"),
    ),
)

private sealed interface AdminGridItem {
    data object PresetDeck : AdminGridItem
    data class SectionHeader(
        val key: String,
        val title: String,
        val count: Int,
        val icon: ImageVector,
        val accent: Color,
    ) : AdminGridItem

    data class EntryCard(val entry: CheatEntry) : AdminGridItem
}

private fun isScalingTierEntry(e: CheatEntry): Boolean {
    if (e.kind == CheatKind.ACTION) return false
    if (CONSOLE_PINNED_SET.contains(e.id)) return false
    return e.id.any { it.isDigit() } || e.name.contains("%") || e.name.contains("x ") || e.endsWithMultiplier()
}

private fun CheatEntry.endsWithMultiplier(): Boolean =
    name.endsWith("x") || name.lastOrNull()?.isDigit() == true

private fun buildAdminGridItems(
    entries: List<CheatEntry>,
    showPresetDeck: Boolean,
): List<AdminGridItem> {
    val actions = mutableListOf<CheatEntry>()
    val coreToggles = mutableListOf<CheatEntry>()
    val scalingTiers = mutableListOf<CheatEntry>()

    for (e in entries) {
        when {
            e.kind == CheatKind.ACTION -> actions.add(e)
            isScalingTierEntry(e) -> scalingTiers.add(e)
            else -> coreToggles.add(e)
        }
    }

    val items = ArrayList<AdminGridItem>(entries.size + 4)
    if (showPresetDeck) {
        items.add(AdminGridItem.PresetDeck)
    }
    if (actions.isNotEmpty()) {
        items.add(
            AdminGridItem.SectionHeader(
                key = "sec_actions",
                title = "INSTANT ADMIN COMMANDS",
                count = actions.size,
                icon = Icons.Default.Bolt,
                accent = BalanceAmber,
            ),
        )
        actions.forEach { items.add(AdminGridItem.EntryCard(it)) }
    }
    if (coreToggles.isNotEmpty()) {
        items.add(
            AdminGridItem.SectionHeader(
                key = "sec_toggles",
                title = "LIVE SYSTEM OVERRIDES",
                count = coreToggles.size,
                icon = Icons.Default.AdminPanelSettings,
                accent = ForgedGold,
            ),
        )
        coreToggles.forEach { items.add(AdminGridItem.EntryCard(it)) }
    }
    if (scalingTiers.isNotEmpty()) {
        items.add(
            AdminGridItem.SectionHeader(
                key = "sec_tiers",
                title = "TUNING & SCALING TIERS",
                count = scalingTiers.size,
                icon = Icons.Default.Tune,
                accent = ParchmentMuted,
            ),
        )
        scalingTiers.forEach { items.add(AdminGridItem.EntryCard(it)) }
    }
    return items
}

private fun categoryIcon(cat: CheatCategory): ImageVector = when (cat) {
    CheatCategory.ADMIN -> Icons.Default.AdminPanelSettings
    CheatCategory.VITALITY -> Icons.Default.Favorite
    CheatCategory.OFFENSE -> Icons.Default.SportsMartialArts
    CheatCategory.PHYSICS -> Icons.Default.Speed
    CheatCategory.GORE -> Icons.Default.WaterDrop
    CheatCategory.STAMINA -> Icons.Default.Bolt
    CheatCategory.AI -> Icons.Default.Psychology
    CheatCategory.ARENA -> Icons.Default.Whatshot
    CheatCategory.ARSENAL -> Icons.Default.Shield
    CheatCategory.TREASURY -> Icons.Default.Paid
    CheatCategory.GAUNTLET -> Icons.Default.EmojiEvents
}

private fun categoryAccent(cat: CheatCategory): Color = when (cat) {
    CheatCategory.ADMIN -> Color(0xFF47C5FB)
    CheatCategory.VITALITY -> VictoryEmerald
    CheatCategory.OFFENSE -> ArterialCrimson
    CheatCategory.PHYSICS -> Color(0xFF5CA8E6)
    CheatCategory.GORE -> Color(0xFFD93B32)
    CheatCategory.STAMINA -> BalanceAmber
    CheatCategory.AI -> Color(0xFFC084FC)
    CheatCategory.ARENA -> Color(0xFFFF7A33)
    CheatCategory.ARSENAL -> Color(0xFFAAB4BE)
    CheatCategory.TREASURY -> ForgedGold
    CheatCategory.GAUNTLET -> Color(0xFF4AD395)
}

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
    BackHandler(onBack = onDismiss)

    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }

    var activeTab by remember { mutableStateOf(AdminTab.CONSOLE) }
    var selectedCategory by remember { mutableStateOf(CheatCategory.ADMIN) }
    var kindFilter by remember { mutableStateOf(AdminKindFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var activeOnly by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val totalCount = CheatCatalog.all.size
    val totalFormatted = remember(totalCount) {
        NumberFormat.getIntegerInstance(Locale.US).format(totalCount)
    }

    val consolePinnedEntries = remember {
        CONSOLE_PINNED_IDS.mapNotNull { CheatCatalog.byId[it] }
    }

    val baseEntries = remember(activeTab, selectedCategory, searchQuery, consolePinnedEntries) {
        val q = searchQuery.trim().lowercase()
        val source = when {
            q.isNotEmpty() -> CheatCatalog.all
            activeTab == AdminTab.CONSOLE -> consolePinnedEntries
            activeTab == AdminTab.ALL -> CheatCatalog.all
            else -> CheatCatalog.byCategory[selectedCategory].orEmpty()
        }
        if (q.isEmpty()) source else source.filter { it.searchKey.contains(q) }
    }

    val activeFilterIds = if (activeOnly) cheats.activeIds else emptySet()
    val filteredEntries = remember(baseEntries, activeOnly, activeFilterIds, kindFilter) {
        baseEntries.filter { entry ->
            val kindOk = when (kindFilter) {
                AdminKindFilter.ALL -> true
                AdminKindFilter.TOGGLE -> entry.kind == CheatKind.TOGGLE
                AdminKindFilter.ACTION -> entry.kind == CheatKind.ACTION
            }
            val activeOk = !activeOnly || activeFilterIds.contains(entry.id)
            kindOk && activeOk
        }
    }

    val showPresetDeck = activeTab == AdminTab.CONSOLE && searchQuery.isBlank() && !activeOnly && kindFilter == AdminKindFilter.ALL
    val organizedItems = remember(filteredEntries, showPresetDeck) {
        buildAdminGridItems(filteredEntries, showPresetDeck)
    }

    val activeCountByCategory = remember(cheats.activeIds) {
        val map = mutableMapOf<CheatCategory, Int>()
        for (id in cheats.activeIds) {
            val cat = CheatCatalog.byId[id]?.category ?: continue
            map[cat] = (map[cat] ?: 0) + 1
        }
        map
    }

    fun attemptUnlock() {
        if (onUnlock(passwordInput)) {
            showError = false
            passwordInput = ""
            statusNotice = "ADMIN PRIVILEGES GRANTED"
        } else {
            showError = true
        }
    }

    fun applyPreset(preset: AdminPresetSpec) {
        for (id in preset.toggleIds) {
            val entry = CheatCatalog.byId[id] ?: continue
            if (!cheats.activeIds.contains(id)) {
                onActivateCheat(entry)
            }
        }
        var lastActionMsg: String? = null
        for (id in preset.actionIds) {
            val entry = CheatCatalog.byId[id] ?: continue
            lastActionMsg = onActivateCheat(entry)
        }
        statusNotice = lastActionMsg ?: "PRESET APPLIED: ${preset.title}"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDC050608))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.Transparent,
            border = BorderStroke(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    if (cheats.unlocked) {
                        listOf(Color(0xFF47C5FB), ForgedGold.copy(alpha = 0.8f), Color(0xFF47C5FB).copy(alpha = 0.55f))
                    } else {
                        listOf(ArterialCrimson.copy(alpha = 0.9f), ForgedGold.copy(alpha = 0.7f), Oxblood)
                    },
                ),
            ),
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .shadow(24.dp, RoundedCornerShape(16.dp), ambientColor = if (cheats.unlocked) Color(0xFF47C5FB) else ArterialCrimson)
                .then(
                    if (cheats.unlocked) {
                        Modifier
                            .fillMaxWidth(0.97f)
                            .fillMaxHeight(0.95f)
                    } else {
                        Modifier
                            .widthIn(max = 450.dp)
                            .fillMaxWidth()
                    },
                )
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF14181F), Color(0xFF0E1015), Color(0xFF08090C)),
                    ),
                    shape = RoundedCornerShape(16.dp),
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .testTag("cheats_dialog"),
        ) {
            if (!cheats.unlocked) {
                LockedAdminConsoleView(
                    totalFormatted = totalFormatted,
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
                UnlockedAdminConsoleView(
                    totalFormatted = totalFormatted,
                    activeIds = cheats.activeIds,
                    activeCount = cheats.activeCount,
                    activeCountByCategory = activeCountByCategory,
                    inArena = inArena,
                    activeTab = activeTab,
                    selectedCategory = selectedCategory,
                    kindFilter = kindFilter,
                    searchQuery = searchQuery,
                    activeOnly = activeOnly,
                    statusNotice = statusNotice,
                    organizedItems = organizedItems,
                    shownCount = filteredEntries.size,
                    pinnedCount = consolePinnedEntries.size,
                    onSelectConsole = {
                        activeTab = AdminTab.CONSOLE
                        searchQuery = ""
                    },
                    onSelectCategory = { cat ->
                        activeTab = AdminTab.CATEGORY
                        selectedCategory = cat
                        searchQuery = ""
                    },
                    onSelectAll = {
                        activeTab = AdminTab.ALL
                    },
                    onCycleKindFilter = {
                        kindFilter = when (kindFilter) {
                            AdminKindFilter.ALL -> AdminKindFilter.ACTION
                            AdminKindFilter.ACTION -> AdminKindFilter.TOGGLE
                            AdminKindFilter.TOGGLE -> AdminKindFilter.ALL
                        }
                    },
                    onSearchChange = { searchQuery = it },
                    onToggleActiveOnly = { activeOnly = !activeOnly },
                    onResetFilters = {
                        searchQuery = ""
                        activeOnly = false
                        kindFilter = AdminKindFilter.ALL
                        activeTab = AdminTab.CONSOLE
                    },
                    onApplyPreset = { applyPreset(it) },
                    onCheatClick = { entry ->
                        statusNotice = onActivateCheat(entry)
                    },
                    onClearAll = {
                        onClearAll()
                        statusNotice = "ALL ACTIVE OVERRIDES CLEARED"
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

@Composable
private fun LockedAdminConsoleView(
    totalFormatted: String,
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
            .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .shadow(16.dp, CircleShape, ambientColor = Color(0xFF47C5FB))
                .background(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF1F384A), Color(0xFF141B24), Color(0xFF0A0D12)),
                    ),
                    shape = CircleShape,
                )
                .border(2.dp, ForgedGold, CircleShape),
        ) {
            Icon(
                imageVector = Icons.Default.AdminPanelSettings,
                contentDescription = "Locked admin panel",
                tint = ForgedGold,
                modifier = Modifier.size(32.dp),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "ADMIN PANEL",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.4.sp,
                ),
                color = ForgedGold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "$totalFormatted Commands & Overrides  •  Administrator Auth",
                style = MaterialTheme.typography.bodySmall,
                color = ParchmentMuted,
                textAlign = TextAlign.Center,
            )
        }

        HorizontalDivider(
            color = Color(0xFF47C5FB).copy(alpha = 0.25f),
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        OutlinedTextField(
            value = passwordInput,
            onValueChange = onPasswordChange,
            label = { Text("ADMIN PASSKEY", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp)) },
            placeholder = { Text("Enter admin passkey...", color = ParchmentDim) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            leadingIcon = {
                Icon(Icons.Default.Key, contentDescription = null, tint = Color(0xFF47C5FB), modifier = Modifier.size(19.dp))
            },
            trailingIcon = {
                IconButton(
                    onClick = onToggleVisibility,
                    modifier = Modifier.testTag("cheats_password_visibility"),
                ) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (passwordVisible) "Hide passkey" else "Show passkey",
                        tint = ParchmentMuted,
                        modifier = Modifier.size(19.dp),
                    )
                }
            },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            isError = showError,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onAttemptUnlock() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = IronObsidian,
                unfocusedContainerColor = IronObsidian.copy(alpha = 0.9f),
                errorContainerColor = Color(0xFF210D0C),
                focusedBorderColor = Color(0xFF47C5FB),
                unfocusedBorderColor = IronBorder,
                errorBorderColor = ArterialCrimson,
                focusedLabelColor = Color(0xFF47C5FB),
                unfocusedLabelColor = ParchmentMuted,
                focusedTextColor = ParchmentBright,
                unfocusedTextColor = ParchmentBright,
                errorTextColor = ParchmentBright,
                cursorColor = Color(0xFF47C5FB),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cheats_password_input"),
        )

        AnimatedVisibility(visible = showError, enter = fadeIn(), exit = fadeOut()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Oxblood.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, ArterialCrimson.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "INVALID PASSKEY — ACCESS DENIED",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    ),
                    color = Color(0xFFFFB4AB),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .testTag("cheats_error_text"),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, IronBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("cheats_close_button"),
            ) {
                Text("CLOSE", style = MaterialTheme.typography.labelLarge, color = ParchmentMuted)
            }
            Button(
                onClick = onAttemptUnlock,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF152938), contentColor = ParchmentBright),
                border = BorderStroke(1.5.dp, Color(0xFF47C5FB)),
                modifier = Modifier
                    .weight(1.45f)
                    .height(50.dp)
                    .testTag("cheats_unlock_button"),
            ) {
                Icon(Icons.Default.LockOpen, contentDescription = null, tint = Color(0xFF47C5FB), modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    "AUTHORIZE",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.6.sp,
                    ),
                )
            }
        }
    }
}

@Composable
private fun UnlockedAdminConsoleView(
    totalFormatted: String,
    activeIds: Set<String>,
    activeCount: Int,
    activeCountByCategory: Map<CheatCategory, Int>,
    inArena: Boolean,
    activeTab: AdminTab,
    selectedCategory: CheatCategory,
    kindFilter: AdminKindFilter,
    searchQuery: String,
    activeOnly: Boolean,
    statusNotice: String?,
    organizedItems: List<AdminGridItem>,
    shownCount: Int,
    pinnedCount: Int,
    onSelectConsole: () -> Unit,
    onSelectCategory: (CheatCategory) -> Unit,
    onSelectAll: () -> Unit,
    onCycleKindFilter: () -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleActiveOnly: () -> Unit,
    onResetFilters: () -> Unit,
    onApplyPreset: (AdminPresetSpec) -> Unit,
    onCheatClick: (CheatEntry) -> Unit,
    onClearAll: () -> Unit,
    onLock: () -> Unit,
    onDismiss: () -> Unit,
) {
    val gridState = rememberLazyGridState()
    LaunchedEffect(activeTab, selectedCategory, searchQuery, activeOnly, kindFilter) {
        gridState.scrollToItem(0)
    }

    val adminCyan = Color(0xFF47C5FB)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Admin Console Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        brush = Brush.radialGradient(listOf(Color(0xFF1D3A4D), Color(0xFF0E161E))),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .border(1.2.dp, adminCyan, RoundedCornerShape(10.dp)),
            ) {
                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = adminCyan, modifier = Modifier.size(20.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "ADMIN PANEL",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.6.sp,
                        ),
                        color = ParchmentBright,
                        maxLines = 1,
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (inArena) VictoryEmerald.copy(alpha = 0.16f) else Color(0xFF18222C),
                        border = BorderStroke(1.dp, if (inArena) VictoryEmerald.copy(alpha = 0.7f) else adminCyan.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = if (inArena) "LIVE ARENA" else "STANDBY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.7.sp,
                            ),
                            color = if (inArena) VictoryEmerald else adminCyan,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (activeCount > 0) Oxblood else IronObsidian,
                        border = BorderStroke(1.dp, if (activeCount > 0) ForgedGold else IronBorder),
                    ) {
                        Text(
                            text = if (activeCount > 0) "$activeCount OVERRIDES" else "$totalFormatted CMDS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                            ),
                            color = if (activeCount > 0) ForgedGold else ParchmentMuted,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = statusNotice ?: if (inArena) "Root session active  •  Instant commands & live combat rules ready" else "Root session ready  •  Account ops, loadout packs & pre-bout rules",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (statusNotice != null) VictoryEmerald else ParchmentDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AdminHeaderButton(
                    text = "RESET",
                    icon = Icons.Default.Refresh,
                    accent = BalanceAmber,
                    filled = false,
                    tag = "cheats_clear_button",
                    onClick = onClearAll,
                )
                AdminHeaderButton(
                    text = "LOCK",
                    icon = Icons.Default.Lock,
                    accent = ArterialCrimson,
                    filled = false,
                    tag = "cheats_relock_button",
                    onClick = onLock,
                )
                AdminHeaderButton(
                    text = "CLOSE",
                    icon = Icons.Default.CheckCircle,
                    accent = adminCyan,
                    filled = true,
                    tag = "cheats_done_button",
                    onClick = onDismiss,
                )
            }
        }

        // 2. Search Bar + Kind Filter + Active Filter
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(IronObsidian)
                    .border(1.dp, if (searchQuery.isNotBlank()) adminCyan.copy(alpha = 0.75f) else IronBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp),
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = if (searchQuery.isNotBlank()) adminCyan else ParchmentDim, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search $totalFormatted admin commands, overrides, or ADM codes...",
                            style = MaterialTheme.typography.bodySmall,
                            color = ParchmentDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            color = ParchmentBright,
                            fontSize = 13.sp,
                        ),
                        cursorBrush = SolidColor(adminCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cheats_search_input"),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = ParchmentMuted, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (kindFilter != AdminKindFilter.ALL) adminCyan.copy(alpha = 0.16f) else IronObsidian,
                border = BorderStroke(1.2.dp, if (kindFilter != AdminKindFilter.ALL) adminCyan else IronBorder),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onCycleKindFilter)
                    .testTag("admin_kind_filter"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    Icon(
                        imageVector = if (kindFilter == AdminKindFilter.ACTION) Icons.Default.Bolt else Icons.Default.Tune,
                        contentDescription = "Filter type",
                        tint = if (kindFilter != AdminKindFilter.ALL) adminCyan else ParchmentMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = kindFilter.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                        ),
                        color = if (kindFilter != AdminKindFilter.ALL) adminCyan else ParchmentBright,
                        maxLines = 1,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (activeOnly) ForgedGold.copy(alpha = 0.22f) else IronObsidian,
                border = BorderStroke(1.2.dp, if (activeOnly) ForgedGold else IronBorder),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleActiveOnly)
                    .testTag("cheats_active_filter"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (activeOnly) ForgedGold else ParchmentMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (activeOnly) "ACTIVE ONLY" else "ACTIVE ($activeCount)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                        ),
                        color = if (activeOnly) ForgedGold else ParchmentBright,
                        maxLines = 1,
                    )
                }
            }
        }

        // 3. Console + 11 Module Tabs Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryTabChip(
                label = "CONSOLE",
                count = pinnedCount,
                activeInCat = 0,
                icon = Icons.Default.Terminal,
                accent = adminCyan,
                selected = activeTab == AdminTab.CONSOLE && searchQuery.isBlank(),
                tag = "cheat_cat_featured",
                onClick = onSelectConsole,
            )
            for (cat in CheatCategory.entries) {
                val count = CheatCatalog.byCategory[cat]?.size ?: 0
                val selected = activeTab == AdminTab.CATEGORY && selectedCategory == cat && searchQuery.isBlank()
                val activeInCat = activeCountByCategory[cat] ?: 0
                CategoryTabChip(
                    label = cat.label,
                    count = count,
                    activeInCat = activeInCat,
                    icon = categoryIcon(cat),
                    accent = categoryAccent(cat),
                    selected = selected,
                    tag = "cheat_cat_${cat.name.lowercase()}",
                    onClick = { onSelectCategory(cat) },
                )
            }
            CategoryTabChip(
                label = "ALL",
                count = CheatCatalog.all.size,
                activeInCat = activeCount,
                icon = Icons.Default.AutoAwesome,
                accent = ForgedGold,
                selected = activeTab == AdminTab.ALL && searchQuery.isBlank(),
                tag = "cheat_cat_all",
                onClick = onSelectAll,
            )
        }

        HorizontalDivider(color = adminCyan.copy(alpha = 0.16f))

        // 4. Responsive Admin Module Grid
        if (organizedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = ParchmentDim.copy(alpha = 0.6f),
                        modifier = Modifier.size(38.dp),
                    )
                    Text(
                        text = if (activeOnly) "NO ACTIVE OVERRIDES" else "NO MATCHING COMMANDS",
                        style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.2.sp),
                        color = ParchmentMuted,
                    )
                    OutlinedButton(
                        onClick = onResetFilters,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, adminCyan.copy(alpha = 0.65f)),
                    ) {
                        Text("OPEN CONSOLE", color = adminCyan, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val columns = when {
                    maxWidth >= 960.dp -> 4
                    maxWidth >= 600.dp -> 3
                    else -> 2
                }
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(columns),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(
                        items = organizedItems,
                        key = { item ->
                            when (item) {
                                AdminGridItem.PresetDeck -> "preset_deck"
                                is AdminGridItem.SectionHeader -> item.key
                                is AdminGridItem.EntryCard -> item.entry.id
                            }
                        },
                        span = { item ->
                            when (item) {
                                AdminGridItem.PresetDeck,
                                is AdminGridItem.SectionHeader, -> GridItemSpan(maxLineSpan)
                                is AdminGridItem.EntryCard -> GridItemSpan(1)
                            }
                        },
                        contentType = { item ->
                            when (item) {
                                AdminGridItem.PresetDeck -> "preset_deck"
                                is AdminGridItem.SectionHeader -> "section_header"
                                is AdminGridItem.EntryCard -> "cheat_card"
                            }
                        },
                    ) { item ->
                        when (item) {
                            AdminGridItem.PresetDeck -> AdminPresetsBar(
                                presets = ADMIN_PRESETS,
                                activeIds = activeIds,
                                onApplyPreset = onApplyPreset,
                            )
                            is AdminGridItem.SectionHeader -> AdminSectionHeaderRow(item)
                            is AdminGridItem.EntryCard -> {
                                val entry = item.entry
                                val active = entry.kind == CheatKind.TOGGLE && activeIds.contains(entry.id)
                                AdminModuleCard(
                                    entry = entry,
                                    active = active,
                                    onClick = { onCheatClick(entry) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Console Metadata Footer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$shownCount COMMANDS SHOWN",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 0.8.sp,
                ),
                color = ParchmentDim,
            )
            Text(
                text = "PASSKEY: Kyuubi123  •  ROOT ACCESS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 0.6.sp,
                ),
                color = adminCyan.copy(alpha = 0.65f),
            )
        }
    }
}

@Composable
private fun AdminPresetsBar(
    presets: List<AdminPresetSpec>,
    activeIds: Set<String>,
    onApplyPreset: (AdminPresetSpec) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.RocketLaunch,
                contentDescription = null,
                tint = Color(0xFF47C5FB),
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "ONE-TAP ADMIN MACROS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp,
                    fontSize = 10.sp,
                ),
                color = Color(0xFF47C5FB),
            )
            HorizontalDivider(
                color = Color(0xFF47C5FB).copy(alpha = 0.25f),
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (preset in presets) {
                val allEnabled = preset.toggleIds.isNotEmpty() && preset.toggleIds.all { activeIds.contains(it) }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (allEnabled) preset.accent.copy(alpha = 0.22f) else IronCharcoal,
                    border = BorderStroke(
                        width = if (allEnabled) 1.5.dp else 1.dp,
                        color = if (allEnabled) preset.accent else preset.accent.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier
                        .height(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onApplyPreset(preset) }
                        .testTag("admin_preset_${preset.id}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .background(preset.accent.copy(alpha = 0.16f), RoundedCornerShape(8.dp)),
                        ) {
                            Icon(
                                imageVector = preset.icon,
                                contentDescription = preset.title,
                                tint = preset.accent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Column(verticalArrangement = Arrangement.Center) {
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.7.sp,
                                    fontSize = 10.5.sp,
                                ),
                                color = if (allEnabled) preset.accent else ParchmentBright,
                                maxLines = 1,
                            )
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                                color = ParchmentMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSectionHeaderRow(header: AdminGridItem.SectionHeader) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = header.icon,
            contentDescription = null,
            tint = header.accent,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = "${header.title}  •  ${header.count}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = 1.2.sp,
                fontSize = 10.sp,
            ),
            color = header.accent,
            maxLines = 1,
        )
        HorizontalDivider(
            color = header.accent.copy(alpha = 0.25f),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AdminModuleCard(
    entry: CheatEntry,
    active: Boolean,
    onClick: () -> Unit,
) {
    val isAction = entry.kind == CheatKind.ACTION
    val accent = categoryAccent(entry.category)
    val borderColor by animateColorAsState(
        targetValue = when {
            active -> ForgedGold
            isAction -> accent.copy(alpha = 0.6f)
            else -> IronBorder.copy(alpha = 0.85f)
        },
        animationSpec = tween(160),
        label = "admin_card_border",
    )
    val bgBrush = when {
        active -> Brush.horizontalGradient(listOf(Color(0xFF33210D), Color(0xFF1F160E)))
        isAction -> Brush.horizontalGradient(listOf(Color(0xFF1A2029), Color(0xFF12151B)))
        else -> Brush.horizontalGradient(listOf(Color(0xFF181B21), Color(0xFF101217)))
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        border = BorderStroke(if (active) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgBrush, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("cheat_card_${entry.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(if (active) ForgedGold else accent.copy(alpha = if (isAction) 0.9f else 0.45f)),
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(30.dp)
                    .background(
                        color = if (active) ForgedGold.copy(alpha = 0.22f) else accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                    ),
            ) {
                Icon(
                    imageVector = if (isAction) Icons.Default.Bolt else categoryIcon(entry.category),
                    contentDescription = null,
                    tint = if (active) ForgedGold else accent,
                    modifier = Modifier.size(16.dp),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Bold,
                        fontSize = 11.5.sp,
                    ),
                    color = if (active) ParchmentBright else ParchmentBright.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = entry.shortDesc.ifBlank { entry.code },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.5.sp, lineHeight = 11.sp),
                    color = if (active) ForgedGold.copy(alpha = 0.85f) else ParchmentDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = when {
                    active -> ForgedGold
                    isAction -> accent.copy(alpha = 0.18f)
                    else -> IronObsidian.copy(alpha = 0.85f)
                },
                border = if (!active) BorderStroke(0.75.dp, if (isAction) accent.copy(alpha = 0.6f) else IronBorder) else null,
                modifier = Modifier.padding(end = 8.dp),
            ) {
                Text(
                    text = when {
                        active -> "ON"
                        isAction -> "EXEC"
                        else -> "OFF"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp,
                    ),
                    color = when {
                        active -> IronObsidian
                        isAction -> accent
                        else -> ParchmentDim
                    },
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun CategoryTabChip(
    label: String,
    count: Int,
    activeInCat: Int,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) Color(0xFF192734) else IronObsidian.copy(alpha = 0.88f),
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = when {
                selected -> accent
                activeInCat > 0 -> ForgedGold.copy(alpha = 0.65f)
                else -> IronBorder.copy(alpha = 0.8f)
            },
        ),
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else accent.copy(alpha = 0.85f),
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                ),
                color = if (selected) ParchmentBright else ParchmentMuted,
                maxLines = 1,
            )
            if (activeInCat > 0) {
                Surface(
                    shape = CircleShape,
                    color = ForgedGold,
                ) {
                    Text(
                        text = "$activeInCat",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black,
                        ),
                        color = IronObsidian,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            } else {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (selected) accent else ParchmentDim,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AdminHeaderButton(
    text: String,
    icon: ImageVector,
    accent: Color,
    filled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (filled) accent.copy(alpha = 0.22f) else IronObsidian,
        border = BorderStroke(1.2.dp, if (filled) accent else accent.copy(alpha = 0.65f)),
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = accent,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.7.sp,
                ),
                color = if (filled) ParchmentBright else accent,
                maxLines = 1,
            )
        }
    }
}
