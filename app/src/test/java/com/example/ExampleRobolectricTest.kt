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

    fun verifyCleanPcm(label: String, pcm16: ByteArray) {
      val count = pcm16.size / 2
      var peak = 0.0
      var sum = 0.0
      var lowEnergy = 0.0
      var totalEnergy = 0.0
      var lp = 0.0
      val alpha = 1.0 - kotlin.math.exp(-2.0 * kotlin.math.PI * 220.0 / 22050.0)
      for (i in 0 until count) {
        val lo = pcm16[i * 2].toInt() and 0xFF
        val hi = pcm16[i * 2 + 1].toInt() shl 8
        val s = (lo or hi).toShort().toDouble() / 32768.0
        val a = kotlin.math.abs(s)
        if (a > peak) peak = a
        sum += s
        lp += alpha * (s - lp)
        lowEnergy += lp * lp
        totalEnergy += s * s
      }
      val dc = kotlin.math.abs(sum / count)
      val lowRatio = lowEnergy / totalEnergy.coerceAtLeast(1e-9)
      assertTrue("$label peak should stay unclipped (<= 0.72), got $peak", peak <= 0.72)
      assertTrue("$label DC offset should be near zero (< 0.01), got $dc", dc < 0.01)
      assertTrue("$label should not be bass-boosted (low220 ratio < 0.35), got $lowRatio", lowRatio < 0.35)
    }
    verifyCleanPcm("lightSharp", lightSharp)
    verifyCleanPcm("deepDeath", deepDeath)
    verifyCleanPcm("helmMuffled", helmMuffled)
    audio.release()
  }

  @Test
  fun `lan compact wire codec round trips input and state accurately`() {
    val input = com.example.game.FighterControlInput(
      moveX = -0.82f,
      handTargetX = 0.44f,
      handTargetY = 1.38f,
      bladeLocalAngle = -0.27f,
      thrustBoost = 0.65f,
      wantsGuard = true,
      wantsHalfSword = false,
      isDraggingBlade = true,
    )
    val encodedInput = LanMultiplayerManager.encodeCompactInput(
      input = input,
      triggerKick = true,
      standUpTaps = 7L,
      yielded = true,
      seq = 42L,
    )
    val decodedInput = LanMultiplayerManager.decodeCompactInput(encodedInput, peerId = "guest_1")
    assertTrue("Expected decoded input", decodedInput != null)
    decodedInput!!
    assertEquals(42L, decodedInput.seq)
    assertEquals(-0.82, decodedInput.moveX, 0.002)
    assertEquals(0.44, decodedInput.handTargetX, 0.002)
    assertEquals(1.38, decodedInput.handTargetY, 0.002)
    assertEquals(-0.27, decodedInput.bladeLocalAngle, 0.002)
    assertEquals(0.65, decodedInput.thrustBoost, 0.02)
    assertEquals(7L, decodedInput.standUpTaps)
    assertTrue(decodedInput.wantsGuard)
    assertTrue(!decodedInput.wantsHalfSword)
    assertTrue(decodedInput.triggerKick)
    assertTrue(decodedInput.draggingBlade)
    assertTrue(decodedInput.yielded)

    val state = com.example.game.DuelLiveStateDoc(
      id = "live",
      hostId = "host_1",
      seq = 123L,
      roundNumber = 3L,
      boutTime = 14.52,
      outcome = "NONE",
      statusBanner = "CLASH|HEAVY",
      landedHits = 4L,
      parries = 6L,
      gapCrits = 1L,
      p1X = -0.915,
      p1Vx = 1.24,
      p1Hp = 0.785,
      p1Stamina = 0.62,
      p1Balance = 0.88,
      p1Bleed = 0.12,
      p1HandX = -0.412,
      p1HandY = 1.315,
      p1BladeAngle = 0.425,
      p1Lean = -0.14,
      p1StandUp = 0.0,
      p1Grip = com.example.game.GripMode.HALF_SWORD.name,
      p1Guard = true,
      p1Fallen = false,
      p1Dead = false,
      p1Decap = false,
      p1HelmOff = true,
      p2X = 0.842,
      p2Vx = -0.95,
      p2Hp = 0.542,
      p2Stamina = 0.48,
      p2Balance = 0.67,
      p2Bleed = 0.35,
      p2HandX = 0.312,
      p2HandY = 1.210,
      p2BladeAngle = 2.615,
      p2Lean = 0.21,
      p2StandUp = 0.45,
      p2Grip = com.example.game.GripMode.STANDARD.name,
      p2Guard = false,
      p2Fallen = true,
      p2Dead = false,
      p2Decap = false,
      p2HelmOff = false,
    )
    val encodedState = LanMultiplayerManager.encodeCompactState(state)
    assertTrue("Expected compact state packet < 280 bytes, was ${encodedState.length}", encodedState.length < 280)
    val decodedState = LanMultiplayerManager.decodeCompactState(encodedState, hostId = "host_1")
    assertTrue("Expected decoded state", decodedState != null)
    decodedState!!
    assertEquals(123L, decodedState.seq)
    assertEquals(3L, decodedState.roundNumber)
    assertEquals(14.52, decodedState.boutTime, 0.02)
    assertEquals("CLASH HEAVY", decodedState.statusBanner)
    assertEquals(4L, decodedState.landedHits)
    assertEquals(6L, decodedState.parries)
    assertEquals(1L, decodedState.gapCrits)
    assertEquals(-0.915, decodedState.p1X, 0.002)
    assertEquals(com.example.game.GripMode.HALF_SWORD.name, decodedState.p1Grip)
    assertTrue(decodedState.p1Guard)
    assertTrue(decodedState.p1HelmOff)
    assertTrue(!decodedState.p1Fallen)
    assertEquals(0.842, decodedState.p2X, 0.002)
    assertEquals(com.example.game.GripMode.STANDARD.name, decodedState.p2Grip)
    assertTrue(decodedState.p2Fallen)
    assertTrue(!decodedState.p2Guard)
    assertEquals(0.45, decodedState.p2StandUp, 0.02)
  }

  @Test
  fun `second groan wav decodes and differs from first groan sample`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val audio = com.example.game.AudioEngine(cacheDir = null, appContext = context)
    val bytes1 = context.resources.openRawResource(R.raw.groan_base).use { it.readBytes() }
    val bytes2 = context.resources.openRawResource(R.raw.groan_base_2).use { it.readBytes() }
    val g1 = audio.decodeWavToMono22k(bytes1)
    val g2 = audio.decodeWavToMono22k(bytes2)
    assertTrue("Expected groan_base_2 to decode cleanly", g2 != null && g2.size > 1000)
    assertTrue("Expected groan_base and groan_base_2 to differ", !g1!!.contentEquals(g2!!))
    audio.release()
  }

  @Test
  fun `dragon event cheat toggles 50 pct mode and dragon truce lets fighters slay dragon`() {
    val entry = com.example.game.CheatCatalog.byId["dragon_event_50"]
    assertTrue("Expected dragon_event_50 cheat entry", entry != null)
    val mods = com.example.game.CheatCatalog.resolve(setOf("dragon_event_50"))
    assertTrue("Expected dragonEvent50 resolved true", mods.dragonEvent50)

    val summon = com.example.game.CheatCatalog.byId["summon_dragon"]
    assertTrue("Expected summon_dragon cheat entry", summon != null)

    val engine = com.example.game.PhysicsEngine()
    engine.startBout(
      playerTier = com.example.game.ArmorTier.KNIGHT,
      playerWeapon = com.example.game.WeaponType.LONGSWORD,
      enemyTier = com.example.game.ArmorTier.SOLDIER,
      enemyWeapon = com.example.game.WeaponType.HALBERD,
    )
    assertTrue("Expected dragon event to start cleanly", engine.triggerDragonEventNow())
    assertTrue("Expected truce active when dragon appears", engine.dragon.isTruceActive)

    // Step dragon descent + hover while positioning player & enemy beneath it
    engine.dragon.y = 2.15f
    engine.dragon.phase = com.example.game.DragonPhase.RECOVERING
    engine.player.x = -0.35f
    engine.enemy.x = 0.35f
    val strikeDragon = com.example.game.FighterControlInput(
      moveX = 0f,
      handTargetX = 0.32f,
      handTargetY = 1.95f,
      bladeLocalAngle = 1.35f,
      isDraggingBlade = true,
      thrustBoost = 0.8f,
    )
    repeat(180) {
      engine.stepFrame(1f / 60f, strikeDragon)
    }
    assertTrue("Expected mythic dragon maxHp to be massive", engine.dragon.maxHp >= 24.0f)
    assertTrue("Expected fighters to hurt dragon without hurting each other pre-fire", engine.dragon.hp < engine.dragon.maxHp)
    // Verify forced lethal strike slays dragon and yields +500 bonus gold
    engine.dragon.hp = 0.05f
    engine.dragon.y = 2.15f
    engine.dragon.playerHitCooldown = 0f
    engine.dragon.phase = com.example.game.DragonPhase.RECOVERING
    engine.player.x = -0.25f
    repeat(40) {
      engine.stepFrame(1f / 60f, strikeDragon)
    }
    assertTrue("Expected dragon slain bonus flag", engine.dragon.slainDuringBout)
    assertEquals("Expected +500 bonus gold award after slaying mythic dragon", 500, engine.drainDragonBonusGold())
  }

  @Test
  fun `attacking dragon produces gore wounds blood coat and swoop maul damages knights`() {
    val engine = com.example.game.PhysicsEngine()
    engine.startBout(
      playerTier = com.example.game.ArmorTier.KNIGHT,
      playerWeapon = com.example.game.WeaponType.LONGSWORD,
      enemyTier = com.example.game.ArmorTier.SOLDIER,
      enemyWeapon = com.example.game.WeaponType.HALBERD,
    )
    assertTrue(engine.triggerDragonEventNow())
    engine.dragon.y = 2.05f
    engine.dragon.phase = com.example.game.DragonPhase.RECOVERING
    engine.dragon.playerHitCooldown = 0f
    engine.player.x = -0.35f
    val strikeDragon = com.example.game.FighterControlInput(
      moveX = 0f,
      handTargetX = 0.34f,
      handTargetY = 1.92f,
      bladeLocalAngle = 1.32f,
      isDraggingBlade = true,
      thrustBoost = 0.85f,
    )
    var sawBloodParticles = false
    repeat(120) {
      engine.stepFrame(1f / 60f, strikeDragon)
      if (engine.particles.any {
          it.kind == com.example.game.ParticleKind.BLOOD ||
            it.kind == com.example.game.ParticleKind.ARTERIAL_DROP ||
            it.kind == com.example.game.ParticleKind.FLESH_CHUNK
        }
      ) {
        sawBloodParticles = true
      }
    }
    assertTrue("Expected persistent dragon wounds when striking dragon", engine.dragon.wounds.isNotEmpty())
    assertTrue("Expected player weapon/armor bloodCoat after striking dragon", engine.player.bloodCoat > 0f)
    assertTrue("Expected blood or flesh gore particles when attacking dragon", sawBloodParticles)

    // Verify violent SWOOP_MAUL damages an unguarded knight
    val hpBeforeMaul = engine.player.hp
    engine.dragon.phase = com.example.game.DragonPhase.SWOOP_MAUL
    engine.dragon.phaseTimer = 0.42f
    engine.dragon.targetIsPlayer = true
    engine.dragon.maulHitCooldownP = 0f
    engine.dragon.x = engine.player.x - 0.85f
    engine.dragon.y = 1.42f
    engine.dragon.facing = 1f
    repeat(20) {
      engine.stepFrame(1f / 60f, com.example.game.FighterControlInput())
    }
    assertTrue("Expected SWOOP_MAUL to damage knight", engine.player.hp < hpBeforeMaul)
  }

  @Test
  fun `dragon mount hold-on completes plunge with brisk taps and flings on zero taps`() {
    val engine = com.example.game.PhysicsEngine()
    engine.startBout(
      playerTier = com.example.game.ArmorTier.KNIGHT,
      playerWeapon = com.example.game.WeaponType.LONGSWORD,
      enemyTier = com.example.game.ArmorTier.SOLDIER,
      enemyWeapon = com.example.game.WeaponType.HALBERD,
    )
    engine.triggerDragonEventNow()
    engine.dragon.phase = com.example.game.DragonPhase.RECOVERING
    engine.dragon.targetIsPlayer = false
    engine.dragon.facing = 1f
    engine.dragon.x = 0.8f
    engine.dragon.y = 2.0f
    engine.player.x = -0.6f
    assertTrue("Expected player can mount when dragon turned away", engine.triggerDragonMount(forPlayer = true))
    repeat(30) {
      engine.stepFrame(1f / 60f, com.example.game.FighterControlInput())
    }
    assertEquals("Expected dragon mount to enter Stage 2 hold-on struggle", 2, engine.dragon.mountStage)
    val startHp = engine.dragon.hp

    // Briskly tap 8 times over ~1 second -> should reach Stage 3 plunge and chunk 50% HP
    repeat(8) {
      engine.onDragonMountHoldTap()
      repeat(8) {
        engine.stepFrame(1f / 60f, com.example.game.FighterControlInput())
      }
    }
    repeat(50) {
      engine.stepFrame(1f / 60f, com.example.game.FighterControlInput())
    }
    assertTrue("Expected brisk tapping to deal ~50% dragon HP plunge", engine.dragon.hp <= startHp - engine.dragon.maxHp * 0.45f)

    // Now test 0 taps -> grip drains and dragon flings player off (Stage 5 -> unmounted)
    engine.dragon.phase = com.example.game.DragonPhase.RECOVERING
    engine.dragon.targetIsPlayer = false
    engine.dragon.facing = 1f
    engine.dragon.x = 0.8f
    engine.dragon.y = 2.0f
    engine.player.x = -0.6f
    engine.player.isFallen = false
    engine.player.spawnInvulnTimer = 0f
    engine.dragon.mountCooldown = 0f
    assertTrue(engine.triggerDragonMount(forPlayer = true))
    repeat(30) { engine.stepFrame(1f / 60f, com.example.game.FighterControlInput()) }
    var sawFlingStage = false
    repeat(320) {
      engine.stepFrame(1f / 60f, com.example.game.FighterControlInput())
      if (engine.dragon.mountStage == 5) sawFlingStage = true
    }
    assertTrue("Expected 0 taps to drain grip and fling player off", sawFlingStage)
  }

  @Test
  fun `lan udp requires bidirectional confirmation before disabling tcp fallback`() {
    val now = 10_000L
    // One-way UDP (local rx fresh, peer confirmation 0) must keep TCP fallback active
    assertTrue(
      "One-way UDP must NOT disable TCP fallback",
      !LanMultiplayerManager.shouldUseUdpOnly(
        lastUdpRxMs = 9_500L,
        peerUdpConfirmedRxMs = 0L,
        hasUdpSocketAndAddr = true,
        forceTcpToo = false,
        nowMs = now,
      ),
    )
    // Stale peer confirmation must also fall back to TCP
    assertTrue(
      "Expired peer UDP confirmation must fall back to TCP",
      !LanMultiplayerManager.shouldUseUdpOnly(
        lastUdpRxMs = 9_800L,
        peerUdpConfirmedRxMs = 6_000L,
        hasUdpSocketAndAddr = true,
        forceTcpToo = false,
        nowMs = now,
      ),
    )
    // Both fresh + forceTcpToo = false -> UDP-only allowed
    assertTrue(
      "Fresh bidirectional UDP should allow UDP-only mode",
      LanMultiplayerManager.shouldUseUdpOnly(
        lastUdpRxMs = 9_800L,
        peerUdpConfirmedRxMs = 9_700L,
        hasUdpSocketAndAddr = true,
        forceTcpToo = false,
        nowMs = now,
      ),
    )
    // Keyframe override forceTcpToo = true -> always also send TCP
    assertTrue(
      "Keyframe forceTcpToo must force TCP alongside UDP",
      !LanMultiplayerManager.shouldUseUdpOnly(
        lastUdpRxMs = 9_800L,
        peerUdpConfirmedRxMs = 9_700L,
        hasUdpSocketAndAddr = true,
        forceTcpToo = true,
        nowMs = now,
      ),
    )
  }

  @Test
  fun `admin panel operations heal fighters control dragon swap armor and auto revive`() {
    val engine = com.example.game.PhysicsEngine()
    engine.cheats = com.example.game.CheatState(unlocked = true).withActiveIds(
      setOf("admin_auto_revive", "admin_dragon_always", "admin_dragon_hold"),
    )
    engine.startBout(
      playerTier = com.example.game.ArmorTier.PEASANT,
      playerWeapon = com.example.game.WeaponType.LONGSWORD,
      enemyTier = com.example.game.ArmorTier.KNIGHT,
      enemyWeapon = com.example.game.WeaponType.HALBERD,
    )
    engine.rollDragonEventForBout()
    assertTrue("Expected admin_dragon_always to always schedule dragon", engine.dragon.pendingSpawnTimer > 0f)

    // Test live armor tier swap & admin heal both
    engine.player.hp = 0.2f
    engine.enemy.hp = 0.3f
    engine.setPlayerTierNow(com.example.game.ArmorTier.CHAMPION)
    assertEquals(com.example.game.ArmorTier.CHAMPION, engine.player.tier)
    engine.adminHealBoth()
    assertEquals(1.0f, engine.player.hp, 0.01f)
    assertEquals(1.0f, engine.enemy.hp, 0.01f)

    // Test Phoenix Auto-Revive keeps player alive even on fatal HP
    engine.player.hp = 0f
    engine.player.isDead = true
    engine.player.isFallen = true
    engine.stepFrame(1f / 60f, com.example.game.FighterControlInput())
    assertTrue("Expected auto-revive to keep bout active", engine.outcome == com.example.game.BoutOutcome.NONE)
    assertTrue("Expected auto-revive to restore player HP", engine.player.hp > 0.9f && !engine.player.isDead)

    // Test Force Wyrm Leap & Slay Active Wyrm
    assertTrue("Expected adminForceMountDragon to summon and mount wyrm", engine.adminForceMountDragon())
    assertTrue(engine.dragon.isActive && engine.dragon.mountedByPlayer == true)
    assertTrue("Expected adminSlayDragonNow to execute wyrm", engine.adminSlayDragonNow())
    assertEquals(500, engine.drainDragonBonusGold())
  }
}
