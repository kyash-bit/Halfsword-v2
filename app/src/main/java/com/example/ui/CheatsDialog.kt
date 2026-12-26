package com.example.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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

private val CheatToggleIdleBg = Color(0xFF141110)
private val CheatActionBg = Color(0xFF1A1614)
private val CheatToggleIdleBorder = Color(0xFF3E3530)
private val CheatGoldActionBorder = Color(0x88D9A638)
private val CheatGreenActionBorder = Color(0x8838B064)
private val CheatRedActionBorder = Color(0x88C8322B)
private val CheatAmberActionBorder = Color(0x88E59F3C)

private val CheatCellStroke = Stroke(width = 1.5f)
private val CheatActiveStroke = Stroke(width = 2.4f)

private const val CHEATS_PER_ROW = 5

private class CheatRowPaints(
    val idlePaint: Paint,
    val activePaint: Paint,
    val textBaselineOffset: Float,
    val ellipsisW: Float,
)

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

    var selectedCategory by remember { mutableStateOf<CheatCategory?>(CheatCategory.VITALITY) }
    var searchQuery by remember { mutableStateOf("") }
    var activeOnly by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val baseByCategoryAndQuery = remember(selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        val base = if (q.isNotEmpty() && selectedCategory != null) {
            CheatCatalog.all
        } else {
            selectedCategory?.let { CheatCatalog.byCategory[it].orEmpty() } ?: CheatCatalog.all
        }
        if (q.isEmpty()) base else base.filter { it.searchKey.contains(q) }
    }

    val activeFilterIds = if (activeOnly) cheats.activeIds else emptySet()
    val filteredRows = remember(baseByCategoryAndQuery, activeOnly, activeFilterIds) {
        val list = if (!activeOnly) {
            baseByCategoryAndQuery
        } else {
            baseByCategoryAndQuery.filter { activeFilterIds.contains(it.id) }
        }
        list.chunked(CHEATS_PER_ROW)
    }
    val totalShown = remember(filteredRows) { filteredRows.sumOf { it.size } }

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
            .background(Color(0xFF0B0908))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .then(
                    if (cheats.unlocked) {
                        Modifier
                            .fillMaxWidth(0.97f)
                            .fillMaxHeight(0.95f)
                    } else {
                        Modifier.widthIn(max = 420.dp).fillMaxWidth()
                    },
                )
                .background(IronCharcoal)
                .border(
                    width = 2.dp,
                    color = if (cheats.unlocked) ForgedGold else Oxblood,
                    shape = RectangleShape,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .testTag("cheats_dialog"),
        ) {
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
                    activeIds = cheats.activeIds,
                    activeCount = cheats.activeCount,
                    inArena = inArena,
                    selectedCategory = selectedCategory,
                    searchQuery = searchQuery,
                    activeOnly = activeOnly,
                    statusNotice = statusNotice,
                    filteredRows = filteredRows,
                    totalShown = totalShown,
                    onSelectCategory = { selectedCategory = it },
                    onSearchChange = { searchQuery = it },
                    onToggleActiveOnly = { activeOnly = !activeOnly },
                    onCheatClick = { entry ->
                        statusNotice = onActivateCheat(entry)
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
    activeIds: Set<String>,
    activeCount: Int,
    inArena: Boolean,
    selectedCategory: CheatCategory?,
    searchQuery: String,
    activeOnly: Boolean,
    statusNotice: String?,
    filteredRows: List<List<CheatEntry>>,
    totalShown: Int,
    onSelectCategory: (CheatCategory?) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleActiveOnly: () -> Unit,
    onCheatClick: (CheatEntry) -> Unit,
    onClearAll: () -> Unit,
    onLock: () -> Unit,
    onDismiss: () -> Unit,
) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val rowPaints = remember(density) {
        val pxSize = with(density) { 9.5.sp.toPx() }
        val idle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ParchmentMuted.toArgb()
            textSize = pxSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val active = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ParchmentBright.toArgb()
            textSize = pxSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val fm = idle.fontMetrics
        val baselineOff = -(fm.ascent + fm.descent) * 0.5f
        val ellW = active.measureText("…")
        CheatRowPaints(idle, active, baselineOff, ellW)
    }

    LaunchedEffect(selectedCategory, searchQuery, activeOnly) {
        listState.scrollToItem(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Compact header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(24.dp)
                    .background(Oxblood, CircleShape)
                    .border(1.dp, ForgedGold, CircleShape),
            ) {
                Icon(Icons.Default.LockOpen, contentDescription = null, tint = ForgedGold, modifier = Modifier.size(13.dp))
            }
            BasicText(
                text = "DECREES (1,000)",
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    letterSpacing = 0.8.sp,
                    color = ForgedGold,
                ),
                maxLines = 1,
            )
            if (activeCount > 0) {
                Box(
                    modifier = Modifier
                        .background(Oxblood)
                        .border(0.75.dp, ForgedGold, RectangleShape)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    BasicText(
                        text = "$activeCount ON",
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = ForgedGold,
                        ),
                        maxLines = 1,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .background(IronObsidian)
                    .border(1.dp, IronBorder, RectangleShape)
                    .padding(horizontal = 7.dp),
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = ParchmentDim, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        BasicText(
                            text = "Search all 1,000 cheats or IB-code...",
                            style = TextStyle(fontFamily = FontFamily.SansSerif, color = ParchmentDim, fontSize = 10.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = FontFamily.SansSerif, color = ParchmentBright, fontSize = 10.5.sp),
                        cursorBrush = SolidColor(ForgedGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cheats_search_input"),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { onSearchChange("") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = ParchmentMuted, modifier = Modifier.size(12.dp))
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (cat in CheatCategory.entries) {
                val count = CheatCatalog.byCategory[cat]?.size ?: 0
                CategoryPill(
                    label = cat.label,
                    count = count,
                    selected = selectedCategory == cat && searchQuery.isBlank(),
                    tag = "cheat_cat_${cat.name.lowercase()}",
                    onClick = { onSelectCategory(cat) },
                )
            }
            CategoryPill(
                label = "ALL",
                count = CheatCatalog.all.size,
                selected = selectedCategory == null,
                tag = "cheat_cat_all",
                onClick = { onSelectCategory(null) },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = statusNotice ?: if (inArena) "IN-ARENA READY • $totalShown SHOWN" else "TAP DECREES • $totalShown SHOWN",
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 9.sp,
                    letterSpacing = 0.6.sp,
                    color = if (statusNotice != null) ForgedGold else ParchmentDim,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                text = "SEAL: Kyuubi123",
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 8.sp,
                    color = ParchmentDim.copy(alpha = 0.65f),
                ),
                maxLines = 1,
            )
        }

        HorizontalDivider(color = IronBorder.copy(alpha = 0.6f))

        if (filteredRows.isEmpty()) {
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
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                contentPadding = PaddingValues(bottom = 4.dp),
            ) {
                items(
                    items = filteredRows,
                    key = { row -> row.first().id },
                    contentType = { "cheat_row" },
                ) { rowEntries ->
                    var activeMask = 0
                    for (i in rowEntries.indices) {
                        val e = rowEntries[i]
                        if (e.kind == CheatKind.TOGGLE && activeIds.contains(e.id)) {
                            activeMask = activeMask or (1 shl i)
                        }
                    }
                    CheatGridRow(
                        rowEntries = rowEntries,
                        activeMask = activeMask,
                        paints = rowPaints,
                        onCheatClick = onCheatClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun CheatGridRow(
    rowEntries: List<CheatEntry>,
    activeMask: Int,
    paints: CheatRowPaints,
    onCheatClick: (CheatEntry) -> Unit,
) {
    val latestEntries by rememberUpdatedState(rowEntries)
    val latestOnClick by rememberUpdatedState(onCheatClick)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(29.dp)
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val entries = latestEntries
                    val totalW = size.width.toFloat()
                    if (totalW <= 0f || entries.isEmpty()) return@detectTapGestures
                    val gapPx = 3.dp.toPx()
                    val cellW = (totalW - gapPx * (CHEATS_PER_ROW - 1)) / CHEATS_PER_ROW
                    val step = cellW + gapPx
                    val col = (pos.x / step).toInt().coerceIn(0, CHEATS_PER_ROW - 1)
                    if (col < entries.size && (pos.x - col * step) <= cellW) {
                        latestOnClick(entries[col])
                    }
                }
            },
    ) {
        val gapPx = 3.dp.toPx()
        val cellW = (size.width - gapPx * (CHEATS_PER_ROW - 1)) / CHEATS_PER_ROW
        val cellH = size.height
        val padStart = 6.dp.toPx()
        val padEnd = 4.dp.toPx()
        val availTextW = (cellW - padStart - padEnd).coerceAtLeast(8f)
        val barActiveW = 3.dp.toPx()
        val barActionW = 2.dp.toPx()
        val textCenterY = cellH * 0.5f + paints.textBaselineOffset
        val canvasNative = drawContext.canvas.nativeCanvas

        for (i in 0 until rowEntries.size) {
            val entry = rowEntries[i]
            val active = (activeMask and (1 shl i)) != 0
            val isAction = entry.kind == CheatKind.ACTION
            val left = i * (cellW + gapPx)

            val bgColor = when {
                active -> Oxblood
                isAction -> CheatActionBg
                else -> CheatToggleIdleBg
            }
            val borderColor = when {
                active -> ForgedGold
                isAction -> when (entry.category) {
                    CheatCategory.TREASURY -> CheatGoldActionBorder
                    CheatCategory.GAUNTLET -> CheatGreenActionBorder
                    CheatCategory.AI -> CheatRedActionBorder
                    else -> CheatAmberActionBorder
                }
                else -> CheatToggleIdleBorder
            }

            val topLeft = Offset(left, 0f)
            val cellSize = Size(cellW, cellH)
            drawRect(color = bgColor, topLeft = topLeft, size = cellSize)
            drawRect(
                color = borderColor,
                topLeft = topLeft,
                size = cellSize,
                style = if (active) CheatActiveStroke else CheatCellStroke,
            )
            if (active) {
                drawRect(color = ForgedGold, topLeft = topLeft, size = Size(barActiveW, cellH))
            } else if (isAction) {
                drawRect(color = borderColor, topLeft = topLeft, size = Size(barActionW, cellH))
            }

            val paint = if (active) paints.activePaint else paints.idlePaint
            val name = entry.name
            val textX = left + padStart
            val fitCount = paint.breakText(name, true, availTextW, null)
            if (fitCount >= name.length) {
                canvasNative.drawText(name, 0, name.length, textX, textCenterY, paint)
            } else {
                val trimCount = paint.breakText(name, true, (availTextW - paints.ellipsisW).coerceAtLeast(4f), null)
                if (trimCount > 0) {
                    canvasNative.drawText(name, 0, trimCount, textX, textCenterY, paint)
                    val ellX = textX + paint.measureText(name, 0, trimCount)
                    canvasNative.drawText("…", ellX, textCenterY, paint)
                }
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
    Row(
        modifier = Modifier
            .height(24.dp)
            .background(if (selected) Oxblood else IronObsidian.copy(alpha = 0.8f))
            .border(
                width = if (selected) 1.dp else 0.75.dp,
                color = if (selected) ForgedGold else IronBorder,
                shape = RectangleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        BasicText(
            text = "$label $count",
            style = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 8.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) ParchmentBright else ParchmentMuted,
            ),
            maxLines = 1,
        )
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
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(26.dp)
            .background(bg)
            .border(1.dp, border, RectangleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp)
            .testTag(tag),
    ) {
        BasicText(
            text = text,
            style = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                color = textColor,
            ),
            maxLines = 1,
        )
    }
}
