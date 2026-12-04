package com.example

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun offlineGameAssetsExist() {
    val requiredAssets =
      listOf(
        "src/main/assets/index.html",
        "src/main/assets/css/styles.css",
        "src/main/assets/js/storage.js",
        "src/main/assets/js/audio.js",
        "src/main/assets/js/levels.js",
        "src/main/assets/js/engine.js",
        "src/main/assets/js/main.js",
      )
    for (relPath in requiredAssets) {
      val file = File(relPath)
      assertTrue("Missing asset: ${file.absolutePath}", file.exists() && file.length() > 0)
    }
  }
}
