package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.game.LanMultiplayerManager
import com.example.game.safeAuthOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `lan host and port parsing`() {
    assertEquals("192.168.43.1" to LanMultiplayerManager.DEFAULT_PORT, LanMultiplayerManager.parseHostAndPort("192.168.43.1"))
    assertEquals("192.168.1.5" to 40123, LanMultiplayerManager.parseHostAndPort(" 192.168.1.5:40123 "))
    assertNull(LanMultiplayerManager.parseHostAndPort(""))
    assertNull(LanMultiplayerManager.parseHostAndPort("192.168.1.5:99999"))
  }

  @Test
  fun `main activity launches without crashing`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val hasGoogleServices = context.resources.getIdentifier("google_app_id", "string", context.packageName) != 0
    val auth = safeAuthOrNull(context)
    if (hasGoogleServices) {
      assertTrue("Expected FirebaseAuth when google-services.json is bundled", auth != null)
    }
    val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    assertTrue("Expected MainActivity instance", controller.get() != null)
  }

  @Test
  fun `sword collisions separate blades and loser receives tomatoes and rocks`() {
    val engine = com.example.game.PhysicsEngine()
    engine.startLocalBout(
      p1Name = "Sir Test",
      p1Tier = com.example.game.ArmorTier.KNIGHT,
      p1Weapon = com.example.game.WeaponType.LONGSWORD,
      p1Loadout = com.example.game.ArmorLoadout.fromTier(com.example.game.ArmorTier.KNIGHT),
      p2Name = "Foe Test",
      p2Tier = com.example.game.ArmorTier.KNIGHT,
      p2Weapon = com.example.game.WeaponType.LONGSWORD,
      p2Loadout = com.example.game.ArmorLoadout.fromTier(com.example.game.ArmorTier.KNIGHT),
      twoPlayer = true,
    )
    // Bring fighters into close blade range and drive both blades toward the center clash
    engine.player.x = -0.55f
    engine.enemy.x = 0.55f
    val p1Attack = com.example.game.FighterControlInput(
      moveX = 0f,
      handTargetX = 0.48f,
      handTargetY = 1.32f,
      bladeLocalAngle = 0.05f,
      isDraggingBlade = true,
    )
    engine.localP2Input = com.example.game.FighterControlInput(
      moveX = 0f,
      handTargetX = 0.36f,
      handTargetY = 1.30f,
      bladeLocalAngle = 1.02f,
      wantsGuard = true,
    )
    repeat(30) {
      engine.stepFrame(1f / 60f, p1Attack)
    }
    assertTrue("Expected sword clash / parry telemetry on colliding blades", engine.parries > 0)

    // Force bout end and verify crowd throws tomatoes and rocks toward the loser
    engine.forceKillEnemy()
    repeat(60) {
      engine.stepFrame(1f / 60f, com.example.game.FighterControlInput())
    }
    assertTrue("Expected crowd to throw tomatoes and rocks when someone loses", engine.thrownProjectiles.isNotEmpty())
  }

  @Test
  fun `demo duel emits combat sounds while keeping haptics silent and lobby audio toggles safely`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val demo = com.example.game.PhysicsEngine()
    demo.startDemoDuel()
    demo.player.x = -0.5f
    demo.enemy.x = 0.5f
    val collected = mutableListOf<com.example.game.CombatSound>()
    repeat(180) {
      demo.stepDemoFrame(1f / 60f)
      collected += demo.drainSoundQueue()
      assertEquals(0f, demo.drainHaptic(), 0.0001f)
    }
    assertTrue("Expected unmuted demo AI duel to emit combat sounds", collected.isNotEmpty())

    val audio = com.example.game.AudioEngine(context.cacheDir, context)
    audio.setLobbyMusicState(inLobby = true, isForeground = true)
    audio.setLobbyMusicState(inLobby = false, isForeground = true)
    audio.muted = true
    audio.masterVolume = 0.5f
    audio.release()
  }

  @Test
  fun `uploaded groan wav decodes and generates distinct vocal variations`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val audio = com.example.game.AudioEngine(cacheDir = null, appContext = context)
    val rawBytes = context.resources.openRawResource(R.raw.groan_base).use { it.readBytes() }
    val decoded = audio.decodeWavToMono22k(rawBytes)
    assertTrue("Expected R.raw.groan_base to decode cleanly", decoded != null && decoded.size > 1000)
    val base = decoded!!

    val lightSharp = audio.transformGroanSample(
      base = base,
      speedStart = 1.24, speedEnd = 1.08,
      trimStartFrac = 0.02, trimEndFrac = 0.62,
      f1 = 700.0, f2 = 1320.0, f3 = 2650.0, formantMix = 0.42,
      subGrowl = 0.0, rasp = 0.28, breath = 0.22, gurgle = 0.0,
      tremoloHz = 0.0, tremoloDepth = 0.0, helmFreq = 0.0,
      reverbTail = 0.03, seed = 212,
    )
    val deepDeath = audio.transformGroanSample(
      base = base,
      speedStart = 0.76, speedEnd = 0.48,
      trimStartFrac = 0.00, trimEndFrac = 1.00,
      f1 = 440.0, f2 = 820.0, f3 = 1880.0, formantMix = 0.50,
      subGrowl = 0.44, rasp = 0.68, breath = 0.40, gurgle = 0.58,
      tremoloHz = 6.2, tremoloDepth = 0.30, helmFreq = 0.0,
      reverbTail = 0.28, seed = 512,
    )
    val helmMuffled = audio.transformGroanSample(
      base = base,
      speedStart = 0.96, speedEnd = 0.84,
      trimStartFrac = 0.00, trimEndFrac = 0.92,
      f1 = 480.0, f2 = 900.0, f3 = 1850.0, formantMix = 0.44,
      subGrowl = 0.18, rasp = 0.36, breath = 0.20, gurgle = 0.06,
      tremoloHz = 7.5, tremoloDepth = 0.12, helmFreq = 390.0,
      reverbTail = 0.14, seed = 411,
    )

    assertTrue("Expected distinct lengths/durations between light and death groans", deepDeath.size > lightSharp.size)
    assertTrue("Expected non-silent output", helmMuffled.any { it.toInt() != 0 })
    assertTrue("Expected distinct PCM output across variants", !lightSharp.contentEquals(helmMuffled))
    audio.release()
  }
}
