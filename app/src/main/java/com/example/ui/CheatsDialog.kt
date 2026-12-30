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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WaterDrop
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

private val FEATURED_CHEAT_IDS = listOf(
    "summon_dragon",
    "dragon_event_50",
    "god_mode",
    "one_hit_kill",
    "infinite_stamina",
    "iron_balance",
    "no_knockdown",
    "no_bleed",
    "vampire",
    "super_gore",
    "instant_behead",
    "always_dismember",
    "helm_pop",
    "ai_passive",
    "ai_fragile",
    "free_shop",
)

private val FEATURED_SET = FEATURED_CHEAT_IDS.toSet()

private enum class VaultTab {
    FEATURED,
    CATEGORY,
    ALL,
}

private sealed interface VaultGridItem {
    data class SectionHeader(
        val key: String,
        val title: String,
        val count: Int,
        val icon: ImageVector,
        val accent: Color,
    ) : VaultGridItem

    data class EntryCard(val entry: CheatEntry) : VaultGridItem
}

private fun isScalingTierEntry(e: CheatEntry): Boolean {
    if (e.kind == CheatKind.ACTION) return false
    if (FEATURED_SET.contains(e.id)) return false
    return e.id.any { it.isDigit() } || e.name.contains("%") || e.name.contains("x ") || e.name.endsWith("x")
}

private fun buildOrganizedItems(entries: List<CheatEntry>): List<VaultGridItem> {
    if (entries.isEmpty()) return emptyList()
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

    val items = ArrayList<VaultGridItem>(entries.size + 3)
    if (actions.isNotEmpty()) {
        items.add(
            VaultGridItem.SectionHeader(
                key = "sec_actions",
                title = "INSTANT ACTIONS",
                count = actions.size,
                icon = Icons.Default.Bolt,
                accent = BalanceAmber,
            ),
        )
        actions.forEach { items.add(VaultGridItem.EntryCard(it)) }
    }
    if (coreToggles.isNotEmpty()) {
        items.add(
            VaultGridItem.SectionHeader(
                key = "sec_toggles",
                title = "CORE DECREES",
                count = coreToggles.size,
                icon = Icons.Default.Star,
                accent = ForgedGold,
            ),
        )
        coreToggles.forEach { items.add(VaultGridItem.EntryCard(it)) }
    }
    if (scalingTiers.isNotEmpty()) {
        items.add(
            VaultGridItem.SectionHeader(
                key = "sec_tiers",
                title = "STAT & SCALING TIERS",
                count = scalingTiers.size,
                icon = Icons.Default.Tune,
                accent = ParchmentMuted,
            ),
        )
        scalingTiers.forEach { items.add(VaultGridItem.EntryCard(it)) }
    }
    return items
}

private fun categoryIcon(cat: CheatCategory): ImageVector = when (cat) {
    CheatCategory.VITALITY -> Icons.Default.Favorite
    CheatCategory.OFFENSE -> Icons.Default.SportsMartialArts
    CheatCategory.PHYSICS -> Icons.Default.Speed
    CheatCategory.GORE -> Icons.Default.WaterDrop
    CheatCategory.STAMINA -> Icons.Default.Bolt
    CheatCategory.AI -> Icons.Default.Psychology
    CheatCategory.ARENA -> Icons.Default.AutoAwesome
    CheatCategory.ARSENAL -> Icons.Default.Shield
    CheatCategory.TREASURY -> Icons.Default.Paid
    CheatCategory.GAUNTLET -> Icons.Default.EmojiEvents
}

private fun categoryAccent(cat: CheatCategory): Color = when (cat) {
    CheatCategory.VITALITY -> VictoryEmerald
    CheatCategory.OFFENSE -> ArterialCrimson
    CheatCategory.PHYSICS -> Color(0xFF5CA8E6)
    CheatCategory.GORE -> Color(0xFFD93B32)
    CheatCategory.STAMINA -> BalanceAmber
    CheatCategory.AI -> Color(0xFFC084FC)
    CheatCategory.ARENA -> Color(0xFFF2C14E)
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

    var activeTab by remember { mutableStateOf(VaultTab.FEATURED) }
    var selectedCategory by remember { mutableStateOf(CheatCategory.VITALITY) }
    var searchQuery by remember { mutableStateOf("") }
    var activeOnly by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val featuredEntries = remember {
        FEATURED_CHEAT_IDS.mapNotNull { CheatCatalog.byId[it] }
    }

    val baseEntries = remember(activeTab, selectedCategory, searchQuery, featuredEntries) {
        val q = searchQuery.trim().lowercase()
        val source = when {
            q.isNotEmpty() -> CheatCatalog.all
            activeTab == VaultTab.FEATURED -> featuredEntries
            activeTab == VaultTab.ALL -> CheatCatalog.all
            else -> CheatCatalog.byCategory[selectedCategory].orEmpty()
        }
        if (q.isEmpty()) source else source.filter { it.searchKey.contains(q) }
    }

    val activeFilterIds = if (activeOnly) cheats.activeIds else emptySet()
    val filteredEntries = remember(baseEntries, activeOnly, activeFilterIds) {
        if (!activeOnly) baseEntries else baseEntries.filter { activeFilterIds.contains(it.id) }
    }

    val organizedItems = remember(filteredEntries) {
        buildOrganizedItems(filteredEntries)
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
            statusNotice = null
        } else {
            showError = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9070504))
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
                        listOf(ForgedGold, BalanceAmber.copy(alpha = 0.55f), ForgedGold.copy(alpha = 0.85f))
                    } else {
                        listOf(ArterialCrimson.copy(alpha = 0.9f), ForgedGold.copy(alpha = 0.65f), Oxblood)
                    },
                ),
            ),
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .shadow(24.dp, RoundedCornerShape(16.dp), ambientColor = if (cheats.unlocked) ForgedGold else ArterialCrimson)
                .then(
                    if (cheats.unlocked) {
                        Modifier
                            .fillMaxWidth(0.97f)
                            .fillMaxHeight(0.95f)
                    } else {
                        Modifier
                            .widthIn(max = 440.dp)
                            .fillMaxWidth()
                    },
                )
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF1D1714), Color(0xFF110D0B), Color(0xFF0B0807)),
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
                LockedVaultView(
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
                UnlockedVaultView(
                    activeIds = cheats.activeIds,
                    activeCount = cheats.activeCount,
                    activeCountByCategory = activeCountByCategory,
                    inArena = inArena,
                    activeTab = activeTab,
                    selectedCategory = selectedCategory,
                    searchQuery = searchQuery,
                    activeOnly = activeOnly,
                    statusNotice = statusNotice,
                    organizedItems = organizedItems,
                    shownCount = filteredEntries.size,
                    onSelectFeatured = {
                        activeTab = VaultTab.FEATURED
                        searchQuery = ""
                    },
                    onSelectCategory = { cat ->
                        activeTab = VaultTab.CATEGORY
                        selectedCategory = cat
                        searchQuery = ""
                    },
                    onSelectAll = {
                        activeTab = VaultTab.ALL
                    },
                    onSearchChange = { searchQuery = it },
                    onToggleActiveOnly = { activeOnly = !activeOnly },
                    onResetFilters = {
                        searchQuery = ""
                        activeOnly = false
                        activeTab = VaultTab.FEATURED
                    },
                    onCheatClick = { entry ->
                        statusNotice = onActivateCheat(entry)
                    },
                    onClearAll = {
                        onClearAll()
                        statusNotice = "ALL DECREES CLEARED"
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
private fun LockedVaultView(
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
                .shadow(16.dp, CircleShape, ambientColor = ArterialCrimson)
                .background(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF8C1B15), Oxblood, Color(0xFF280908)),
                    ),
                    shape = CircleShape,
                )
                .border(2.dp, ForgedGold, CircleShape),
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Locked vault",
                tint = ForgedGold,
                modifier = Modifier.size(30.dp),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "ROYAL DECREES VAULT",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.2.sp,
                ),
                color = ForgedGold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "1,000 Organized Modifiers  •  Present the Royal Seal",
                style = MaterialTheme.typography.bodySmall,
                color = ParchmentMuted,
                textAlign = TextAlign.Center,
            )
        }

        HorizontalDivider(
            color = ForgedGold.copy(alpha = 0.25f),
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        OutlinedTextField(
            value = passwordInput,
            onValueChange = onPasswordChange,
            label = { Text("ROYAL PASSWORD", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp)) },
            placeholder = { Text("Enter passphrase...", color = ParchmentDim) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            leadingIcon = {
                Icon(Icons.Default.Key, contentDescription = null, tint = ForgedGold, modifier = Modifier.size(19.dp))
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

        AnimatedVisibility(visible = showError, enter = fadeIn(), exit = fadeOut()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Oxblood.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, ArterialCrimson.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "WRONG SEAL — ACCESS DENIED",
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
                colors = ButtonDefaults.buttonColors(containerColor = Oxblood, contentColor = ParchmentBright),
                border = BorderStroke(1.5.dp, ForgedGold),
                modifier = Modifier
                    .weight(1.45f)
                    .height(50.dp)
                    .testTag("cheats_unlock_button"),
            ) {
                Icon(Icons.Default.LockOpen, contentDescription = null, tint = ForgedGold, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    "UNSEAL",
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
private fun UnlockedVaultView(
    activeIds: Set<String>,
    activeCount: Int,
    activeCountByCategory: Map<CheatCategory, Int>,
    inArena: Boolean,
    activeTab: VaultTab,
    selectedCategory: CheatCategory,
    searchQuery: String,
    activeOnly: Boolean,
    statusNotice: String?,
    organizedItems: List<VaultGridItem>,
    shownCount: Int,
    onSelectFeatured: () -> Unit,
    onSelectCategory: (CheatCategory) -> Unit,
    onSelectAll: () -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleActiveOnly: () -> Unit,
    onResetFilters: () -> Unit,
    onCheatClick: (CheatEntry) -> Unit,
    onClearAll: () -> Unit,
    onLock: () -> Unit,
    onDismiss: () -> Unit,
) {
    val gridState = rememberLazyGridState()
    LaunchedEffect(activeTab, selectedCategory, searchQuery, activeOnly) {
        gridState.scrollToItem(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Sleek Vault Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        brush = Brush.radialGradient(listOf(Oxblood, Color(0xFF280B09))),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .border(1.2.dp, ForgedGold, RoundedCornerShape(10.dp)),
            ) {
                Icon(Icons.Default.LockOpen, contentDescription = null, tint = ForgedGold, modifier = Modifier.size(18.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "ROYAL DECREES",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.6.sp,
                        ),
                        color = ForgedGold,
                        maxLines = 1,
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (activeCount > 0) Oxblood else IronObsidian,
                        border = BorderStroke(1.dp, if (activeCount > 0) ForgedGold else IronBorder),
                    ) {
                        Text(
                            text = if (activeCount > 0) "$activeCount ACTIVE" else "1,000 TOTAL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            ),
                            color = if (activeCount > 0) ForgedGold else ParchmentMuted,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = statusNotice ?: if (inArena) "Arena live  •  Grouped by actions, core decrees & tiers" else "Vault open  •  Featured decrees pinned first for quick use",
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
                VaultActionButton(
                    text = "RESET",
                    icon = Icons.Default.Refresh,
                    accent = BalanceAmber,
                    filled = false,
                    tag = "cheats_clear_button",
                    onClick = onClearAll,
                )
                VaultActionButton(
                    text = "SEAL",
                    icon = Icons.Default.Lock,
                    accent = ArterialCrimson,
                    filled = false,
                    tag = "cheats_relock_button",
                    onClick = onLock,
                )
                VaultActionButton(
                    text = "DONE",
                    icon = Icons.Default.CheckCircle,
                    accent = ForgedGold,
                    filled = true,
                    tag = "cheats_done_button",
                    onClick = onDismiss,
                )
            }
        }

        // 2. Search Bar + Active Filter Toggle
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
                    .border(1.dp, if (searchQuery.isNotBlank()) ForgedGold.copy(alpha = 0.7f) else IronBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp),
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = if (searchQuery.isNotBlank()) ForgedGold else ParchmentDim, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search all 1,000 decrees by name, effect, or code...",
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
                        cursorBrush = SolidColor(ForgedGold),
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
                    modifier = Modifier.padding(horizontal = 14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (activeOnly) ForgedGold else ParchmentMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (activeOnly) "ACTIVE ONLY" else "ACTIVE ($activeCount)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                        ),
                        color = if (activeOnly) ForgedGold else ParchmentBright,
                        maxLines = 1,
                    )
                }
            }
        }

        // 3. Organized Tab Strip (Featured first + 10 Categories with active counts + ALL)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryTabChip(
                label = "FEATURED",
                count = FEATURED_CHEAT_IDS.size,
                activeInCat = 0,
                icon = Icons.Default.Star,
                accent = ForgedGold,
                selected = activeTab == VaultTab.FEATURED && searchQuery.isBlank(),
                tag = "cheat_cat_featured",
                onClick = onSelectFeatured,
            )
            for (cat in CheatCategory.entries) {
                val count = CheatCatalog.byCategory[cat]?.size ?: 0
                val selected = activeTab == VaultTab.CATEGORY && selectedCategory == cat && searchQuery.isBlank()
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
                selected = activeTab == VaultTab.ALL && searchQuery.isBlank(),
                tag = "cheat_cat_all",
                onClick = onSelectAll,
            )
        }

        HorizontalDivider(color = ForgedGold.copy(alpha = 0.16f))

        // 4. Grouped Responsive Card Grid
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
                        text = if (activeOnly) "NO ACTIVE DECREES YET" else "NO MATCHING DECREES FOUND",
                        style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.2.sp),
                        color = ParchmentMuted,
                    )
                    OutlinedButton(
                        onClick = onResetFilters,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.6f)),
                    ) {
                        Text("SHOW FEATURED", color = ForgedGold, style = MaterialTheme.typography.labelMedium)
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
                                is VaultGridItem.SectionHeader -> item.key
                                is VaultGridItem.EntryCard -> item.entry.id
                            }
                        },
                        span = { item ->
                            when (item) {
                                is VaultGridItem.SectionHeader -> GridItemSpan(maxLineSpan)
                                is VaultGridItem.EntryCard -> GridItemSpan(1)
                            }
                        },
                        contentType = { item ->
                            when (item) {
                                is VaultGridItem.SectionHeader -> "section_header"
                                is VaultGridItem.EntryCard -> "cheat_card"
                            }
                        },
                    ) { item ->
                        when (item) {
                            is VaultGridItem.SectionHeader -> VaultSectionHeaderRow(item)
                            is VaultGridItem.EntryCard -> {
                                val entry = item.entry
                                val active = entry.kind == CheatKind.TOGGLE && activeIds.contains(entry.id)
                                CheatDecreeCard(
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

        // 5. Subtle footer metadata
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$shownCount DECREES SHOWN",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 0.8.sp,
                ),
                color = ParchmentDim,
            )
            Text(
                text = "SEAL: Kyuubi123",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 0.6.sp,
                ),
                color = ParchmentDim.copy(alpha = 0.65f),
            )
        }
    }
}

@Composable
private fun VaultSectionHeaderRow(header: VaultGridItem.SectionHeader) {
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
private fun CheatDecreeCard(
    entry: CheatEntry,
    active: Boolean,
    onClick: () -> Unit,
) {
    val isAction = entry.kind == CheatKind.ACTION
    val accent = categoryAccent(entry.category)
    val borderColor by animateColorAsState(
        targetValue = when {
            active -> ForgedGold
            isAction -> accent.copy(alpha = 0.55f)
            else -> IronBorder.copy(alpha = 0.85f)
        },
        animationSpec = tween(160),
        label = "card_border",
    )
    val bgBrush = when {
        active -> Brush.horizontalGradient(listOf(Oxblood, Color(0xFF2E120F)))
        isAction -> Brush.horizontalGradient(listOf(Color(0xFF1F1916), Color(0xFF14100E)))
        else -> Brush.horizontalGradient(listOf(IronCharcoal, Color(0xFF120F0D)))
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
                        color = if (active) ForgedGold.copy(alpha = 0.22f) else accent.copy(alpha = 0.12f),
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
                        active -> entry.activeLabel.ifBlank { "ON" }
                        isAction -> "CAST"
                        else -> entry.idleLabel.ifBlank { "OFF" }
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
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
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
        color = if (selected) Oxblood else IronObsidian.copy(alpha = 0.85f),
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = when {
                selected -> ForgedGold
                activeInCat > 0 -> ForgedGold.copy(alpha = 0.55f)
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
                tint = if (selected) ForgedGold else accent.copy(alpha = 0.85f),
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
                    color = if (selected) ForgedGold else ParchmentDim,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun VaultActionButton(
    text: String,
    icon: ImageVector,
    accent: Color,
    filled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (filled) Oxblood else IronObsidian,
        border = BorderStroke(1.2.dp, if (filled) ForgedGold else accent.copy(alpha = 0.65f)),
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
                tint = if (filled) ForgedGold else accent,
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
