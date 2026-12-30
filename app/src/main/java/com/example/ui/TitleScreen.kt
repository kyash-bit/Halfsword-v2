package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.ArenaRenderer
import com.example.game.CheatEntry
import com.example.game.CheatState
import com.example.game.CombatSound
import com.example.game.PhysicsEngine
import com.example.game.ProgressState
import com.example.game.QualityLevel
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.ForgedGold
import com.example.ui.theme.IronBorder
import com.example.ui.theme.IronCharcoal
import com.example.ui.theme.IronObsidian
import com.example.ui.theme.Oxblood
import com.example.ui.theme.ParchmentBright
import com.example.ui.theme.ParchmentDim
import com.example.ui.theme.ParchmentMuted

@Composable
fun TitleScreen(
    progress: ProgressState,
    cheats: CheatState,
    onEnterLists: () -> Unit,
    onOpenArmory: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onToggleMute: () -> Unit,
    onUnlockCheats: (String) -> Boolean,
    onLockCheats: () -> Unit,
    onActivateCheat: (CheatEntry) -> String?,
    onClearAllCheats: () -> Unit,
    settingsActions: SettingsActions,
    onDispatchDemoSounds: (List<CombatSound>) -> Unit = {},
) {
    var revealed by remember { mutableStateOf(false) }
    var showCheatsDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    val modalOpen = showCheatsDialog || showSettingsDialog
    val demoEngine = remember { PhysicsEngine().apply { startDemoDuel() } }
    val demoRenderer = remember { ArenaRenderer() }
    var frameCount by remember { mutableLongStateOf(0L) }
    var frameTimeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        revealed = true
    }

    LaunchedEffect(progress.goreQuality, progress.effectsQuality, progress.detailsQuality, progress.performanceEnhancer) {
        demoEngine.applyQualitySettings(
            gore = progress.goreQuality,
            effects = progress.effectsQuality,
            details = progress.detailsQuality,
            enhancer = progress.performanceEnhancer,
        )
    }

    val lowDemoMode = progress.performanceEnhancer || progress.detailsQuality <= QualityLevel.LOW
    val topBottomVignette = remember {
        Brush.verticalGradient(
            0.0f to IronObsidian.copy(alpha = 0.86f),
            0.22f to IronObsidian.copy(alpha = 0.34f),
            0.38f to Color.Transparent,
            0.66f to Color.Transparent,
            0.84f to IronObsidian.copy(alpha = 0.62f),
            1.0f to IronObsidian.copy(alpha = 0.94f),
        )
    }
    val sideVignette = remember {
        Brush.horizontalGradient(
            0.0f to IronObsidian.copy(alpha = 0.42f),
            0.14f to Color.Transparent,
            0.86f to Color.Transparent,
            1.0f to IronObsidian.copy(alpha = 0.42f),
        )
    }

    val ctaPulse = if (modalOpen) {
        0.85f
    } else {
        val transition = rememberInfiniteTransition(label = "cta_gold_pulse")
        transition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "cta_gold_alpha",
        ).value
    }

    LaunchedEffect(modalOpen, lowDemoMode) {
        if (modalOpen) {
            demoEngine.drainSoundQueue()
            return@LaunchedEffect
        }
        val stepIntervalNs = if (lowDemoMode) 40_000_000L else 30_000_000L
        var lastStepNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastStepNanos == 0L) {
                    lastStepNanos = nanos
                } else {
                    val elapsed = nanos - lastStepNanos
                    if (elapsed >= stepIntervalNs) {
                        val dt = (elapsed / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
                        frameTimeSec += dt
                        demoEngine.stepDemoFrame(dt)
                        val sounds = demoEngine.drainSoundQueue()
                        if (sounds.isNotEmpty()) {
                            onDispatchDemoSounds(sounds)
                        }
                        frameCount++
                        lastStepNanos = nanos
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IronObsidian),
    ) {
        if (!modalOpen) {
            // Live coded 3D perspective arena with 2 autonomous AI knights fighting in real time
            Canvas(modifier = Modifier.fillMaxSize()) {
                val _tick = frameCount
                with(demoRenderer) {
                    renderScene(demoEngine, frameTimeSec + (_tick * 0f))
                }
            }

            // Atmospheric edge vignettes keep the duel crisp and bright across the center band
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(topBottomVignette),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(sideVignette),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: Heraldic rank & gold on left, sculpted IRONBOUND crest centered, utility dock right
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val topWidth = maxWidth
                val isCompact = topWidth < 760.dp

                val leftStatus: @Composable () -> Unit = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Rank / Progression Badge
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = IronObsidian.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.38f)),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MilitaryTech,
                                    contentDescription = "Knight rank",
                                    tint = ForgedGold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "LVL ${progress.highestLevelReached}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.1.sp,
                                    ),
                                    color = ParchmentBright,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                if (progress.bestLevelCleared > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(1.dp, 12.dp)
                                            .background(ForgedGold.copy(alpha = 0.32f)),
                                    )
                                    Text(
                                        text = "BEST ${progress.bestLevelCleared}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            letterSpacing = 0.8.sp,
                                        ),
                                        color = ForgedGold.copy(alpha = 0.90f),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }

                        // Gold Purse Badge
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = IronObsidian.copy(alpha = 0.84f),
                            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.72f)),
                            modifier = Modifier.testTag("title_gold_badge"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Paid,
                                    contentDescription = "Gold coins",
                                    tint = ForgedGold,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "${progress.gold} G",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.9.sp,
                                    ),
                                    color = ForgedGold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                val titleCrest: @Composable () -> Unit = {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = revealed,
                        enter = fadeIn(tween(420)) + slideInVertically(
                            animationSpec = spring(stiffness = Spring.StiffnessLow),
                            initialOffsetY = { -it / 3 },
                        ),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            // Tapered forged-gold filigree rule with diamond & shield centerpiece
                            CrestDivider(widthDp = if (isCompact) 190 else 256)

                            Text(
                                text = stringResource(R.string.app_name).uppercase(),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = if (isCompact) 36.sp else 48.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = if (isCompact) 7.sp else 10.sp,
                                    shadow = Shadow(
                                        color = Color(0xE6060302),
                                        offset = Offset(0f, 5f),
                                        blurRadius = 18f,
                                    ),
                                ),
                                color = ParchmentBright,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .height(1.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color.Transparent, ForgedGold.copy(alpha = 0.85f)),
                                            ),
                                        ),
                                )
                                Text(
                                    text = stringResource(R.string.title_subtitle).uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 3.2.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        shadow = Shadow(
                                            color = Color(0xDD060302),
                                            offset = Offset(0f, 2f),
                                            blurRadius = 8f,
                                        ),
                                    ),
                                    color = ForgedGold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Box(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .height(1.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(ForgedGold.copy(alpha = 0.85f), Color.Transparent),
                                            ),
                                        ),
                                )
                            }
                        }
                    }
                }

                val utilityDock: @Composable () -> Unit = {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = IronObsidian.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, IronBorder.copy(alpha = 0.9f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            // Admin Panel button
                            val adminCyan = Color(0xFF47C5FB)
                            val cheatsBorder = if (cheats.anyCombatActive) ForgedGold else if (cheats.unlocked) adminCyan else Color.Transparent
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            cheats.anyCombatActive -> Oxblood.copy(alpha = 0.85f)
                                            cheats.unlocked -> adminCyan.copy(alpha = 0.14f)
                                            else -> Color.Transparent
                                        },
                                    )
                                    .then(
                                        if (cheatsBorder != Color.Transparent) {
                                            Modifier.border(1.dp, cheatsBorder.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable { showCheatsDialog = true }
                                    .padding(horizontal = 12.dp)
                                    .testTag("title_cheats_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = "Admin Panel",
                                    tint = when {
                                        cheats.anyCombatActive -> ForgedGold
                                        cheats.unlocked -> adminCyan
                                        else -> ParchmentMuted
                                    },
                                    modifier = Modifier.size(17.dp),
                                )
                                Text(
                                    text = "ADMIN",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp,
                                    ),
                                    color = when {
                                        cheats.anyCombatActive -> ForgedGold
                                        cheats.unlocked -> adminCyan
                                        else -> ParchmentBright
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(1.dp, 22.dp)
                                    .background(IronBorder.copy(alpha = 0.7f)),
                            )

                            IconButton(
                                onClick = { showSettingsDialog = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("title_settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = stringResource(R.string.cd_settings),
                                    tint = ForgedGold,
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(1.dp, 22.dp)
                                    .background(IronBorder.copy(alpha = 0.7f)),
                            )

                            IconButton(
                                onClick = onToggleMute,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("title_audio_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (progress.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                    contentDescription = stringResource(R.string.cd_audio_toggle),
                                    tint = if (progress.muted) ParchmentDim else ParchmentBright,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                if (isCompact) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .widthIn(min = topWidth),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            leftStatus()
                            Spacer(modifier = Modifier.width(12.dp))
                            utilityDock()
                        }
                        titleCrest()
                    }
                } else {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.align(Alignment.TopStart)) { leftStatus() }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 2.dp),
                        ) { titleCrest() }
                        Box(modifier = Modifier.align(Alignment.TopEnd)) { utilityDock() }
                    }
                }
            }

            // Bottom regal obsidian & gold command deck
            AnimatedVisibility(
                visible = revealed,
                enter = fadeIn(tween(460)) + slideInVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    initialOffsetY = { it / 2 },
                ),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = IronObsidian.copy(alpha = 0.82f),
                    border = BorderStroke(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                IronBorder.copy(alpha = 0.85f),
                                ForgedGold.copy(alpha = 0.55f),
                                IronBorder.copy(alpha = 0.85f),
                            ),
                        ),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(14.dp, RoundedCornerShape(12.dp), ambientColor = Color.Black),
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        val deckWidth = maxWidth
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .widthIn(min = deckWidth),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Left Knight Dossier Stats
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                modifier = Modifier.padding(start = 6.dp, end = 12.dp),
                            ) {
                                DossierStat(
                                    icon = Icons.Default.EmojiEvents,
                                    iconTint = ForgedGold,
                                    label = "VICTORIES",
                                    value = progress.totalVictories.toString(),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(1.dp, 28.dp)
                                        .background(ForgedGold.copy(alpha = 0.22f)),
                                )
                                DossierStat(
                                    icon = Icons.Default.LocalFireDepartment,
                                    iconTint = ArterialCrimson,
                                    label = "BEST STREAK",
                                    value = progress.bestStreak.toString(),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(1.dp, 28.dp)
                                        .background(ForgedGold.copy(alpha = 0.22f)),
                                )
                                DossierStat(
                                    icon = Icons.Default.Shield,
                                    iconTint = ParchmentBright.copy(alpha = 0.88f),
                                    label = progress.selectedPlayerTier.title.uppercase(),
                                    value = progress.selectedWeapon.displayName.substringBefore(" ").uppercase(),
                                )
                            }

                            // Right Command Action Buttons
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SecondaryLobbyButton(
                                    icon = Icons.Default.Shield,
                                    label = stringResource(R.string.action_armory),
                                    contentDescription = stringResource(R.string.action_armory),
                                    accent = ForgedGold,
                                    onClick = onOpenArmory,
                                    testTag = "open_armory_button",
                                )

                                SecondaryLobbyButton(
                                    icon = Icons.Default.Groups,
                                    label = stringResource(R.string.action_multiplayer),
                                    contentDescription = stringResource(R.string.cd_multiplayer),
                                    accent = ParchmentBright,
                                    onClick = onOpenMultiplayer,
                                    testTag = "title_multiplayer_button",
                                )

                                // Hero Primary CTA: gradient oxblood-to-crimson with breathing forged-gold trim
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(52.dp)
                                        .shadow(
                                            elevation = 10.dp,
                                            shape = RoundedCornerShape(8.dp),
                                            ambientColor = ArterialCrimson,
                                            spotColor = ArterialCrimson,
                                        )
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color(0xFF5A1014),
                                                    Oxblood,
                                                    Color(0xFFA01E24),
                                                ),
                                            ),
                                        )
                                        .border(
                                            width = 1.75.dp,
                                            color = ForgedGold.copy(alpha = ctaPulse),
                                            shape = RoundedCornerShape(8.dp),
                                        )
                                        .clickable(onClick = onEnterLists)
                                        .padding(horizontal = 24.dp)
                                        .testTag("enter_lists_button"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.SportsMartialArts,
                                            contentDescription = null,
                                            tint = ForgedGold,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.action_enter_lists),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 1.8.sp,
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

        if (showCheatsDialog) {
            CheatsDialog(
                cheats = cheats,
                inArena = false,
                onUnlock = onUnlockCheats,
                onLock = onLockCheats,
                onActivateCheat = onActivateCheat,
                onClearAll = onClearAllCheats,
                onDismiss = { showCheatsDialog = false },
            )
        }

        if (showSettingsDialog) {
            SettingsDialog(
                progress = progress,
                actions = settingsActions,
                onDismiss = { showSettingsDialog = false },
            )
        }
    }
}

@Composable
private fun CrestDivider(widthDp: Int) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(widthDp.dp)
            .height(16.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cy = size.height * 0.5f
            val cx = size.width * 0.5f
            val gap = 16.dp.toPx()

            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, ForgedGold.copy(alpha = 0.85f)),
                    startX = 0f,
                    endX = cx - gap,
                ),
                start = Offset(0f, cy),
                end = Offset(cx - gap, cy),
                strokeWidth = 1.3.dp.toPx(),
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(ForgedGold.copy(alpha = 0.85f), Color.Transparent),
                    startX = cx + gap,
                    endX = size.width,
                ),
                start = Offset(cx + gap, cy),
                end = Offset(size.width, cy),
                strokeWidth = 1.3.dp.toPx(),
            )
            val d = 4.5.dp.toPx()
            val leftDiamond = Path().apply {
                moveTo(cx - gap, cy - d * 0.55f)
                lineTo(cx - gap + d * 0.55f, cy)
                lineTo(cx - gap, cy + d * 0.55f)
                lineTo(cx - gap - d * 0.55f, cy)
                close()
            }
            val rightDiamond = Path().apply {
                moveTo(cx + gap, cy - d * 0.55f)
                lineTo(cx + gap + d * 0.55f, cy)
                lineTo(cx + gap, cy + d * 0.55f)
                lineTo(cx + gap - d * 0.55f, cy)
                close()
            }
            drawPath(leftDiamond, ForgedGold)
            drawPath(rightDiamond, ForgedGold)
        }
        Icon(
            imageVector = Icons.Default.Shield,
            contentDescription = null,
            tint = ForgedGold,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun DossierStat(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(IronCharcoal.copy(alpha = 0.85f))
                .border(1.dp, iconTint.copy(alpha = 0.30f), RoundedCornerShape(6.dp)),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp),
            )
        }
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                ),
                color = ParchmentBright,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    letterSpacing = 1.0.sp,
                ),
                color = ParchmentDim,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun SecondaryLobbyButton(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(52.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        IronCharcoal.copy(alpha = 0.94f),
                        IronObsidian.copy(alpha = 0.96f),
                    ),
                ),
            )
            .border(
                width = 1.25.dp,
                color = ForgedGold.copy(alpha = 0.56f),
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(testTag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = ForgedGold,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp,
                ),
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
