package com.vdhsn.saff.launcher

import android.Manifest
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vdhsn.saff.designsystem.theme.SaffronTheme
import com.vdhsn.saff.launcher.ui.DrawerSettingsScreen
import com.vdhsn.saff.launcher.ui.Dialogs
import com.vdhsn.saff.launcher.ui.HomeScreen
import com.vdhsn.saff.launcher.ui.LocalCachedIcon
import com.vdhsn.saff.launcher.ui.SearchScreen
import com.vdhsn.saff.launcher.ui.SearchSettingsScreen
import java.text.Collator

private const val BLUR_RADIUS_PX = 60

class MainActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                with(application as SaffApp) { LauncherViewModel(
                    apps,
                    drawers,
                    clock,
                    systemApps,
                    PrefsHintService(applicationContext),
                    actions,
                    searchSettings,
                    SpeechVoiceService(applicationContext),
                    MlKitAgentAssistantService(applicationContext, confirmations) { searchSettings.settings().let { it.modelStage to it.modelSpeed } },
                    history,
                    catalogService(applicationContext),
                    SystemWallpaperService(applicationContext),
                    SystemBlurService(applicationContext),
                    Collator.getInstance(resources.configuration.locales[0]),
                ) } as T
        }
    }

    private val microphonePrompt = registerForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.send(LauncherEvent.MicPermissionResult(it, !it && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO))) }
    private val permissions = object : PermissionRequester {
        override fun requestMicrophone() = microphonePrompt.launch(Manifest.permission.RECORD_AUDIO)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // The clock and mic loudness are collected apart, so their updates recompose only what shows them.
            val state by viewModel.screen.collectAsStateWithLifecycle()
            val now = viewModel.now.collectAsStateWithLifecycle()
            val voiceLevel = viewModel.voiceLevel.collectAsStateWithLifecycle()
            val view = LocalView.current
            val cachedIcon = remember { viewModel::cachedIcon }
            // Window calls are binder IPC; make them only when the value changes, not on every recomposition.
            val light = lightBars(state)
            LaunchedEffect(light) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = light
                    isAppearanceLightNavigationBars = light
                }
            }
            LaunchedEffect(state.permissionAsks) { if (state.permissionAsk == ActionPermission.Microphone && !state.micBlocked) permissions.requestMicrophone() }
            val overlay = overlayOpen(state)
            val blurred = overlay && state.blurAvailable
            // Read only in draw, so the fade doesn't recompose the whole screen each frame.
            val dim = animateFloatAsState(if (overlay) dimAlpha(blurred) else 0f, tween(250))
            val dimShown by remember { derivedStateOf { dim.value > 0f } }
            LaunchedEffect(blurred) { setWindowBlur(blurred) }
            SaffronTheme {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color.White)) {
                CompositionLocalProvider(LocalContentColor provides Color.White, LocalCachedIcon provides cachedIcon) {
                    Box(Modifier.fillMaxSize()) {
                        CompositionLocalProvider(LocalContentColor provides homeContentColor(state)) {
                            Box(Modifier.alpha(if (overlay) 0f else 1f)) { HomeScreen(state, viewModel::send, viewModel::icon) { now.value } }
                        }
                        if (dimShown) Box(
                            Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = dim.value)) }
                                // Keeps touches from reaching the hidden home screen.
                                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
                        )
                        state.drawers.find { it.id == state.settingsDrawer }?.let { DrawerSettingsScreen(it, state, viewModel::send, viewModel::icon) }
                        // Search settings, opened from the mic, hides it so the keyboard goes away.
                        if (state.searchOpen && !state.searchSettingsOpen) SearchScreen(state, viewModel::send, viewModel::icon) { voiceLevel.value }
                        if (state.searchSettingsOpen) SearchSettingsScreen(state, viewModel::send)
                        // Last so the app picker draws above drawer settings.
                        Dialogs(state, viewModel::send, viewModel::icon)
                        state.message?.let {
                            Text(
                                it, color = Color.White,
                                modifier = Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(24.dp)
                                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
            }
            BackHandler { viewModel.send(LauncherEvent.BackPressed) }
        }
    }

    /** Blurs the wallpaper behind the window; only called with true when blur is available. */
    private fun setWindowBlur(on: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) window.attributes = window.attributes.apply { blurBehindRadius = if (on) BLUR_RADIUS_PX else 0 }
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND) else window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
    }

    override fun onResume() {
        super.onResume()
        viewModel.send(LauncherEvent.Resumed)
    }

    override fun onPause() {
        super.onPause()
        viewModel.send(LauncherEvent.Paused)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        viewModel.send(LauncherEvent.LocaleChanged(Collator.getInstance(newConfig.locales[0])))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (isHomeIntent(intent.action, intent.categories)) viewModel.send(LauncherEvent.HomePressed)
    }
}
