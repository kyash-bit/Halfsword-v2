package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.GameViewModel
import com.example.game.ScreenRoute
import com.example.ui.ArenaScreen
import com.example.ui.ArmoryScreen
import com.example.ui.TitleScreen
import com.example.ui.theme.IronboundTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()
        setContent {
            IronboundTheme {
                val vm: GameViewModel = viewModel()
                val screen by vm.screen.collectAsStateWithLifecycle()
                val progress by vm.progress.collectAsStateWithLifecycle()
                val cheats by vm.cheats.collectAsStateWithLifecycle()

                when (screen) {
                    ScreenRoute.TITLE -> TitleScreen(
                        progress = progress,
                        cheats = cheats,
                        onEnterLists = { vm.startTournamentBout() },
                        onOpenArmory = { vm.navigateTo(ScreenRoute.ARMORY) },
                        onToggleMute = { vm.toggleMute() },
                        onUnlockCheats = { vm.tryUnlockCheats(it) },
                        onLockCheats = { vm.lockCheats() },
                        onToggleCheat = { vm.toggleCheat(it) },
                        onGrantGold = { vm.grantCheatGold() },
                        onUnlockAllWeapons = { vm.cheatUnlockAllWeapons() },
                        onSkipLevels = { vm.cheatSkipLevels() },
                    )
                    ScreenRoute.ARMORY -> ArmoryScreen(
                        progress = progress,
                        onSelectWeapon = { vm.selectWeapon(it) },
                        onBuyWeapon = { vm.buyWeapon(it) },
                        onSelectPlayerTier = { vm.selectPlayerTier(it) },
                        onSelectHelmet = { vm.selectHelmet(it) },
                        onSelectChestplate = { vm.selectChestplate(it) },
                        onSelectLeggings = { vm.selectLeggings(it) },
                        onSelectFootings = { vm.selectFootings(it) },
                        onStartTournament = { vm.startTournamentBout() },
                        onStartLevel = { level -> vm.startTournamentBout(level) },
                        onStartBout = { tier -> vm.startFreeBout(tier) },
                        onBack = { vm.navigateTo(ScreenRoute.TITLE) },
                    )
                    ScreenRoute.ARENA -> ArenaScreen(
                        viewModel = vm,
                        onExitToTitle = { vm.navigateTo(ScreenRoute.TITLE) },
                        onOpenArmory = { vm.navigateTo(ScreenRoute.ARMORY) },
                    )
                }
            }
        }
    }
}
