package fr.spotifeur

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.spotifeur.presentation.SpotifeurMain
import fr.spotifeur.presentation.components.StartupIntroOverlay
import fr.spotifeur.data.model.Song
import fr.spotifeur.data.preferences.AppSettings
import fr.spotifeur.presentation.components.subcomps.LocalTrackQuality
import fr.spotifeur.ui.theme.LocalShowScrollbar
import fr.spotifeur.ui.theme.SpotifeurTheme
import fr.spotifeur.utils.AppLocales

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLocales.wrap(newBase))

    override fun onStart() {
        super.onStart()
        fr.spotifeur.update.AppUpdater.get(this).checkOnOpen()
    }

    override fun onStop() {
        ViewModelProvider(this)[SpotifeurModel::class.java].player.persistNow()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureEdgeToEdgeDisplayCutout(window)
        if (!ViewModelProvider(this)[SpotifeurModel::class.java].startupIntroDone.value) {
            applyIntroSystemBars(window, window.decorView)
        }
        setContent {
            val model: SpotifeurModel = viewModel()
            val settings by model.ui.settings.collectAsStateWithLifecycle()
            val downloads by model.ui.downloadCollections.collectAsStateWithLifecycle()
            val startupIntroDone by model.startupIntroDone.collectAsStateWithLifecycle()
            val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
            // Asked once, at first launch, so local files are in the library right away.
            val media = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) model.refreshLocalTracks()
            }
            LaunchedEffect(Unit) {
                val preferences = getSharedPreferences("first_launch", MODE_PRIVATE)
                if (!preferences.getBoolean("media_requested", false)) {
                    preferences.edit().putBoolean("media_requested", true).apply()
                    if (ContextCompat.checkSelfPermission(this@MainActivity, fr.spotifeur.data.LocalLibrary.PERMISSION) != PackageManager.PERMISSION_GRANTED) {
                        media.launch(fr.spotifeur.data.LocalLibrary.PERMISSION)
                    }
                }
            }
            val downloading = downloads.values.any { it.isActive }
            LaunchedEffect(downloading) {
                if (downloading && Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    val preferences = getSharedPreferences("download_notifications", MODE_PRIVATE)
                    if (!preferences.getBoolean("requested", false)) {
                        preferences.edit().putBoolean("requested", true).apply()
                        notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
            val dark = when (settings.themeMode) {
                AppSettings.THEME_LIGHT -> false
                AppSettings.THEME_DARK -> true
                else -> isSystemInDarkTheme()
            }
            SpotifeurTheme(darkTheme = dark) {
                StartupIntroSystemBarsEffect(
                    window = window,
                    introActive = !startupIntroDone,
                    darkThemeAfterIntro = dark,
                )
                val qualityRevision by model.ui.qualityRevision.collectAsStateWithLifecycle()
                val quality = remember(settings.showQualityInLists, qualityRevision) {
                    { song: Song -> if (settings.showQualityInLists) model.ui.qualityOf(song) else null }
                }
                val swipe = remember(settings.swipeRight, settings.swipeLeft) {
                    fr.spotifeur.presentation.components.TrackSwipeConfig(
                        fr.spotifeur.presentation.components.TrackSwipeAction.of(settings.swipeRight),
                        fr.spotifeur.presentation.components.TrackSwipeAction.of(settings.swipeLeft),
                    ) { action, song ->
                        when (action) {
                            fr.spotifeur.presentation.components.TrackSwipeAction.ADD_TO_QUEUE -> model.ui.addSongToQueue(song)
                            fr.spotifeur.presentation.components.TrackSwipeAction.PLAY_NEXT -> model.ui.addSongNextToQueue(song)
                            fr.spotifeur.presentation.components.TrackSwipeAction.LIKE -> model.ui.toggleFavoriteSpecificSong(song)
                            else -> Unit
                        }
                    }
                }
                CompositionLocalProvider(
                    LocalShowScrollbar provides settings.showScrollbar,
                    fr.spotifeur.ui.glass.LocalGlassCapabilities provides fr.spotifeur.ui.glass.GlassCapabilities(disableBlurPreference = settings.disableBlur),
                    fr.spotifeur.ui.glass.LocalGlassMotion provides fr.spotifeur.ui.glass.rememberGlassMotionConfig(),
                    LocalTrackQuality provides quality,
                    fr.spotifeur.presentation.components.LocalCompactLists provides settings.compactLists,
                    fr.spotifeur.presentation.components.LocalSourceBadges provides settings.showSourceBadges,
                    fr.spotifeur.presentation.components.LocalTrackSwipe provides swipe,
                ) {
                    SpotifeurMain(model)
                    if (startupIntroDone) fr.spotifeur.update.UpdatePrompt()
                    AnimatedVisibility(
                        visible = !startupIntroDone,
                        modifier = Modifier.fillMaxSize(),
                        exit = fadeOut(animationSpec = tween(durationMillis = 450)),
                    ) {
                        StartupIntroOverlay(onFinished = model::finishStartupIntro)
                    }
                }
            }
        }
    }
}

private fun configureEdgeToEdgeDisplayCutout(window: Window) {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
}

private fun applyIntroSystemBars(window: Window, view: View) {
    configureEdgeToEdgeDisplayCutout(window)
    WindowCompat.getInsetsController(window, view).run {
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        isAppearanceLightStatusBars = false
        isAppearanceLightNavigationBars = false
        hide(WindowInsetsCompat.Type.systemBars())
    }
}

private fun restoreAppSystemBars(window: Window, view: View, darkTheme: Boolean) {
    WindowCompat.getInsetsController(window, view).run {
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        // SRIFYY uses an obsidian dark Liquid Glass UI regardless of system theme mode.
        isAppearanceLightStatusBars = false
        isAppearanceLightNavigationBars = false
        show(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun StartupIntroSystemBarsEffect(
    window: Window,
    introActive: Boolean,
    darkThemeAfterIntro: Boolean,
) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestDarkTheme by rememberUpdatedState(darkThemeAfterIntro)

    if (introActive) {
        SideEffect {
            applyIntroSystemBars(window, view)
        }
    }

    DisposableEffect(introActive, view, lifecycleOwner) {
        if (!introActive) {
            return@DisposableEffect onDispose {}
        }
        applyIntroSystemBars(window, view)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                applyIntroSystemBars(window, view)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            restoreAppSystemBars(window, view, latestDarkTheme)
        }
    }
}
