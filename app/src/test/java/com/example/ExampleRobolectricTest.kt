package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Level Devil Pro", appName)
  }

  @Test
  fun `verify offline html5 game assets exist`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val assetManager = context.assets
    val requiredFiles =
      listOf(
        "index.html",
        "css/styles.css",
        "js/storage.js",
        "js/audio.js",
        "js/levels.js",
        "js/engine.js",
        "js/main.js",
      )
    for (path in requiredFiles) {
      assetManager.open(path).use { stream ->
        assertTrue("Asset $path should be non-empty", stream.available() > 0)
      }
    }
  }
}
