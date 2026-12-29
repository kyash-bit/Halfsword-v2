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
}
