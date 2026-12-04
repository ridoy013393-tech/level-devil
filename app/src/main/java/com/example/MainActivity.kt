package com.example

import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.SfxType
import com.example.ui.*
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
    )
    configureImmersiveFullscreen()
    setContent {
      MyApplicationTheme {
        LevelDevilAppRoot(onExitApp = { finish() })
      }
    }
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) {
      applyImmersiveSystemBars()
    }
  }

  private fun configureImmersiveFullscreen() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      window.attributes =
        window.attributes.apply {
          layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
    applyImmersiveSystemBars()
  }

  private fun applyImmersiveSystemBars() {
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    controller.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  }
}

@Composable
fun LevelDevilAppRoot(
  onExitApp: () -> Unit,
  vm: GameViewModel = viewModel(),
) {
  val lifecycleOwner = LocalLifecycleOwner.current
  val screen by vm.screen.collectAsStateWithLifecycle()
  val progress by vm.progress.collectAsStateWithLifecycle()
  val records by vm.levelRecords.collectAsStateWithLifecycle()
  val achievements by vm.achievements.collectAsStateWithLifecycle()
  val settings by vm.settings.collectAsStateWithLifecycle()
  val session by vm.session.collectAsStateWithLifecycle()
  val toastMsg by vm.toastMessage.collectAsStateWithLifecycle()

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_PAUSE -> vm.onAppPause()
        Lifecycle.Event.ON_RESUME -> vm.onAppResume()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(toastMsg) {
    if (toastMsg != null) {
      delay(2200)
      vm.clearToast()
    }
  }

  BackHandler {
    if (!vm.handleBackPressed()) {
      onExitApp()
    }
  }

  Box(modifier = Modifier.fillMaxSize().background(ObsidianDeep)) {
    when (val s = screen) {
      AppScreen.Splash ->
        SplashScreen(
          onFinished = { vm.navigateTo(AppScreen.MainMenu) },
        )

      AppScreen.MainMenu ->
        MainMenuScreen(
          progress = progress,
          onPlayContinue = { vm.startContinueClassic() },
          onMascotWalkStep = { step -> vm.playMascotWalkStep(step) },
          onMascotJump = { vm.playMascotJump() },
          onOpenModes = {
            vm.playButtonSfx()
            vm.navigateTo(AppScreen.ModeSelect)
          },
          onOpenWorlds = {
            vm.playButtonSfx()
            vm.navigateTo(AppScreen.WorldSelect)
          },
          onOpenShop = {
            vm.playButtonSfx()
            vm.navigateTo(AppScreen.CharacterShop)
          },
          onOpenAchievements = {
            vm.playButtonSfx()
            vm.navigateTo(AppScreen.Achievements)
          },
          onOpenAudioSettings = {
            vm.playButtonSfx()
            vm.navigateTo(AppScreen.AudioSettings)
          },
          onOpenGraphicsSettings = {
            vm.playButtonSfx()
            vm.navigateTo(AppScreen.GraphicsSettings)
          },
          onOpenControlCustomization = {
            vm.playButtonSfx()
            vm.navigateTo(AppScreen.ControlCustomization)
          },
          onOpenAppUpdate = {
            vm.playButtonSfx()
            vm.navigateTo(AppScreen.AppUpdate)
          },
        )

      AppScreen.ModeSelect ->
        ModeSelectScreen(
          progress = progress,
          todayKey = vm.todayDateKey(),
          onBack = { vm.handleBackPressed() },
          onSelectMode = { mode -> vm.startMode(mode) },
        )

      AppScreen.WorldSelect ->
        WorldSelectScreen(
          progress = progress,
          records = records,
          onBack = { vm.handleBackPressed() },
          onSelectWorld = { worldId ->
            vm.playButtonSfx()
            vm.navigateTo(AppScreen.LevelSelect(worldId))
          },
          onSelectSecrets = {
            vm.playButtonSfx()
            vm.navigateTo(AppScreen.LevelSelect(0))
          },
        )

      is AppScreen.LevelSelect ->
        LevelSelectScreen(
          worldId = s.worldId,
          progress = progress,
          records = records,
          onBack = { vm.handleBackPressed() },
          onSelectLevel = { lvlId -> vm.startLevel(lvlId) },
        )

      AppScreen.CharacterShop ->
        CharacterShopScreen(
          progress = progress,
          onBack = { vm.handleBackPressed() },
          onBuyOrEquip = { skin -> vm.buyOrEquipSkin(skin) },
        )

      AppScreen.Achievements ->
        AchievementsScreen(
          progress = progress,
          achievements = achievements,
          onBack = { vm.handleBackPressed() },
        )

      AppScreen.AudioSettings ->
        AudioSettingsScreen(
          progress = progress,
          settings = settings,
          onBack = { vm.handleBackPressed() },
          onUpdateVolumes = { master, music, sfx -> vm.updateAudioSettings(master, music, sfx) },
          onToggleBgm = { vm.updateBgmEnabled(it) },
          onTestSfx = { vm.audioEngine.playSfx(SfxType.VICTORY) },
        )

      AppScreen.GraphicsSettings ->
        GraphicsSettingsScreen(
          progress = progress,
          settings = settings,
          currentQuality = vm.toGraphicsQuality(settings),
          onBack = { vm.handleBackPressed() },
          onUpdateGraphics = { q, ghost -> vm.updateGraphicsSettings(q, ghost) },
          onResetProgress = { vm.resetAllProgress() },
        )

      AppScreen.ControlCustomization ->
        ControlCustomizationScreen(
          progress = progress,
          config = vm.toControlConfig(settings),
          audioSink = vm.audioEngine,
          onBack = { vm.handleBackPressed() },
          onUpdateConfig = { cfg -> vm.updateControlSettings(cfg) },
          onSaveProfile = { name, cfg -> vm.saveControlProfile(name, cfg) },
          onLoadProfile = { name -> vm.loadControlProfile(name) },
        )

      AppScreen.AppUpdate -> {
        val updateState by vm.updateCheckState.collectAsStateWithLifecycle()
        AppUpdateScreen(
          progress = progress,
          initialDownloadUrl = vm.effectiveDownloadUrl(settings),
          initialManifestUrl = vm.effectiveManifestUrl(settings),
          checkState = updateState,
          onBack = { vm.handleBackPressed() },
          onSaveUrls = { dl, manifest -> vm.saveUpdateUrls(dl, manifest) },
          onCheckUpdate = { manifest -> vm.checkForAppUpdate(manifest) },
          onOneClickDownload = { url -> vm.triggerOneClickDownload(url) },
          onOpenPlayStore = { vm.openPlayStoreUpdate() },
        )
      }

      AppScreen.Gameplay ->
        GameplayScreen(
          session = session,
          progress = progress,
          settings = settings,
          quality = vm.toGraphicsQuality(settings),
          controlConfig = vm.toControlConfig(settings),
          audioEngine = vm.audioEngine,
          onPauseRequest = { vm.pauseGameplay() },
          onResume = { vm.resumeGameplay() },
          onRestart = { vm.restartActiveLevel() },
          onNextAfterVictory = { vm.nextAfterVictory() },
          onExitToMenu = { vm.exitGameplayToMenu() },
          onUpdateAudio = { m, mu, sf -> vm.updateAudioSettings(m, mu, sf) },
          onToggleBgm = { vm.updateBgmEnabled(it) },
          onPanelMusicVolume = { vm.setSoundPanelMusicVolume(it) },
          onPanelSfxVolume = { vm.setSoundPanelSfxVolume(it) },
          onToggleMuteAll = { vm.toggleMuteAll(it) },
          onAdjustSoundStep = { vm.adjustSoundByStep(it) },
          onUpdateControls = { cfg -> vm.updateControlSettings(cfg) },
          onEngineDeath = { deaths, over -> vm.onEngineDeath(deaths, over) },
          onEngineWin = { id, deaths, time, ghost, secId, gems, boss ->
            vm.onEngineWin(id, deaths, time, ghost, secId, gems, boss)
          },
        )
    }

    toastMsg?.let { msg ->
      Snackbar(
        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
      ) {
        Text(msg)
      }
    }
  }
}
