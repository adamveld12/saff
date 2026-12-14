package com.vdhsn.saff.launcher

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.result.PickVisualMediaRequest
import androidx.core.content.IntentCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import android.content.res.Configuration
import android.os.Bundle
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.input.pointer.PointerEventPass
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.Alignment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vdhsn.saff.designsystem.molecules.SToast
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.designsystem.theme.SaffronTheme
import com.vdhsn.saff.launcher.ui.DrawerSettingsScreen
import com.vdhsn.saff.launcher.ui.Dialogs
import com.vdhsn.saff.launcher.ui.HomeScreen
import com.vdhsn.saff.launcher.ui.LocalCachedIcon
import com.vdhsn.saff.launcher.ui.LocalPhotoRequester
import com.vdhsn.saff.launcher.ui.LocalWidgetHost
import com.vdhsn.saff.launcher.ui.SearchScreen
import com.vdhsn.saff.launcher.ui.SearchSettingsScreen
import com.vdhsn.saff.launcher.ui.TipsScreen
import com.vdhsn.saff.launcher.ui.WalkthroughScreen
import java.text.Collator

private const val CAMERA_URI = "cameraUri"

class MainActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                with(application as SaffApp) {
                    val model = ModelClient { searchSettings.settings().modelSpeed }
                    val prompt = MlKitPromptAssistantService(applicationContext, confirmations, model, MlKitToolRouterService())
                    LauncherViewModel(
                    apps,
                    drawers,
                    widgets,
                    clock,
                    systemApps,
                    PrefsHintService(applicationContext),
                    actions,
                    searchSettings,
                    SpeechVoiceService(applicationContext),
                    ChosenAssistantService(MlKitAgentAssistantService(applicationContext, confirmations, model), prompt) { searchSettings.settings().assistantBackend },
                    history,
                    catalogService(applicationContext),
                    prompt,
                    images,
                    calendar,
                    SystemWallpaperService(applicationContext),
                    Collator.getInstance(resources.configuration.locales[0]),
                    )
                } as T
        }
    }

    private val microphonePrompt = registerForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.send(LauncherEvent.PermissionResult(ActionPermission.Microphone, it, !it && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO))) }
    private val calendarPrompt = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.send(LauncherEvent.PermissionResult(ActionPermission.Calendar, it, !it && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR)))
        if (!it) viewModel.send(LauncherEvent.ActionFailed("Calendar access was denied"))
    }
    private val bluetoothPrompt = registerForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.send(LauncherEvent.PermissionResult(ActionPermission.Bluetooth, it, !it && !shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT))) }
    private val permissions = object : PermissionRequester {
        override fun request(permission: ActionPermission) = when (permission) {
            ActionPermission.Microphone -> microphonePrompt.launch(Manifest.permission.RECORD_AUDIO)
            ActionPermission.Calendar -> calendarPrompt.launch(Manifest.permission.READ_CALENDAR)
            ActionPermission.Bluetooth -> bluetoothPrompt.launch(Manifest.permission.BLUETOOTH_CONNECT)
            else -> Unit
        }
    }

    private val images get() = (application as SaffApp).images
    // Kept across process death, which can happen while the camera app is in front.
    private var cameraUri: String? = null
    private val cameraResult = registerForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        cameraUri?.let { if (taken) attach(Uri.parse(it)) else images.discard(it) }
        cameraUri = null
    }
    private val galleryResult = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { uri -> viewModel.send(LauncherEvent.PhotoShared(uri.toString())) } }
    private val photos = object : PhotoRequester {
        override fun camera() {
            val uri = images.newCameraUri() ?: return viewModel.send(LauncherEvent.ActionFailed("Couldn't open the camera"))
            cameraUri = uri
            try {
                cameraResult.launch(Uri.parse(uri))
            } catch (_: ActivityNotFoundException) {
                images.discard(uri)
                cameraUri = null
                viewModel.send(LauncherEvent.ActionFailed("No camera app found"))
            }
        }
        override fun gallery() = galleryResult.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    private fun attach(uri: Uri) = viewModel.send(LauncherEvent.Chat(ChatEvent.Attach(uri.toString())))

    /** A photo shared in from another app opens the assistant with it attached. */
    private fun sharedPhoto(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND || intent.type?.startsWith("image/") != true) return
        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { viewModel.send(LauncherEvent.PhotoShared(it.toString())) }
    }

    private val widgetResult = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { viewModel.send(LauncherEvent.WidgetResult(it.resultCode == RESULT_OK)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraUri = savedInstanceState?.getString(CAMERA_URI)
        enableEdgeToEdge()
        if (savedInstanceState == null) sharedPhoto(intent)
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
            // A rotation recreates this effect; the count it saved says which asks it already launched.
            var permissionAsked by rememberSaveable { mutableIntStateOf(0) }
            LaunchedEffect(state.permissionAsks) {
                if (state.permissionAsks <= permissionAsked) return@LaunchedEffect
                permissionAsked = state.permissionAsks
                state.permissionAsk?.takeIf { it !in state.blockedPermissions }?.let(permissions::request)
            }
            LaunchedEffect(state.widgetAsks) {
                val widgets = (application as SaffApp).widgets
                if (state.widgetLaunched == state.widgetAsks) return@LaunchedEffect
                viewModel.send(LauncherEvent.WidgetAskLaunched)
                try {
                    when (val ask = state.widgetAsk) {
                        is WidgetAsk.Bind -> widgetResult.launch(widgets.bindIntent(ask.id, ask.provider))
                        is WidgetAsk.Configure -> widgets.configureIntent(ask.id)?.let(widgetResult::launch)
                        null -> Unit
                    }
                } catch (_: ActivityNotFoundException) {
                    viewModel.send(LauncherEvent.WidgetResult(false))
                }
            }
            val overlay = overlayOpen(state)
            SaffronTheme {
                CompositionLocalProvider(LocalCachedIcon provides cachedIcon, LocalWidgetHost provides (application as SaffApp).widgets, LocalPhotoRequester provides photos) {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.alpha(if (overlay) 0f else 1f)) { HomeScreen(state, viewModel::send, viewModel::icon) { now.value } }
                    if (overlay) Box(
                        Modifier.fillMaxSize()
                            // Keeps touches from reaching the hidden home screen.
                            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
                    )
                    // Hidden, not removed, behind the app picker so its scroll position survives.
                    state.drawers.find { it.id == state.settingsDrawer }?.let { Box(hidden(state.dialog is Dialog.Picker || state.dialog is Dialog.WidgetPicker || state.walkthroughPage != null)) { DrawerSettingsScreen(it, state, viewModel::send, viewModel::icon) } }
                    // Search settings, opened from the mic, hides it so the keyboard goes away.
                    if (state.searchOpen && !state.searchSettingsOpen) Box(hidden(state.walkthroughPage != null)) { SearchScreen(state, viewModel::send, viewModel::icon, java.time.ZoneId.systemDefault()) { voiceLevel.value } }
                    // Hidden, not removed, behind the hot bar picker so its scroll position survives.
                    if (state.searchSettingsOpen) Box(hidden(state.dialog is Dialog.HotBarPicker || state.tipsOpen || state.walkthroughPage != null)) { SearchSettingsScreen(state, viewModel::send) }
                    // Hidden, not removed, behind the walkthrough so Back returns to it.
                    if (state.tipsOpen) Box(hidden(state.walkthroughPage != null)) { TipsScreen(viewModel::send) }
                    state.walkthroughPage?.let { WalkthroughScreen(it, viewModel::send) }
                    // Last so the app picker draws above drawer settings.
                    Dialogs(state, viewModel::send, viewModel::icon)
                    state.message?.let {
                        SToast(it, Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(Saffron.spacing.xl))
                    }
                }
                }
            }
            BackHandler { viewModel.send(LauncherEvent.BackPressed) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(CAMERA_URI, cameraUri)
    }

    override fun onStart() {
        super.onStart()
        (application as SaffApp).widgets.startListening()
    }

    override fun onStop() {
        super.onStop()
        (application as SaffApp).widgets.stopListening()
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
        if (intent.action == OPEN_SEARCH_SETTINGS) viewModel.send(LauncherEvent.SearchSettingsRequested)
        sharedPhoto(intent)
    }
}

/** Hides a screen kept under another, so its state survives, and keeps touches from reaching it. */
private fun hidden(hide: Boolean) = if (hide) Modifier.alpha(0f).clearAndSetSemantics {}.focusProperties { canFocus = false }.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } } } else Modifier
