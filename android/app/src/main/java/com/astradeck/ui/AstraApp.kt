package com.astradeck.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.VibrationEffect
import android.os.VibratorManager
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.astradeck.data.AppGraph
import com.astradeck.data.ArcadeBiosFinding
import com.astradeck.data.BoxArtRepository.BoxArtCandidate
import com.astradeck.data.DownloadableCoreCatalog
import com.astradeck.data.RetroArchCoreCatalog
import com.astradeck.emulation.ControllerMappingStore
import com.astradeck.emulation.EmbeddedCoreCatalog
import com.astradeck.emulation.SaveStateStore
import com.astradeck.model.DownloadKind
import com.astradeck.model.Game
import com.astradeck.model.GameSource
import com.astradeck.ui.components.BootAnimation
import com.astradeck.ui.components.DeckBackdrop
import com.astradeck.ui.components.DeckDisplayFilter
import com.astradeck.ui.components.DeckTab
import com.astradeck.ui.components.DisplayFilterOverlay
import com.astradeck.ui.components.LocalBoxArtPaths
import com.astradeck.ui.components.QuickAccessOverlay
import com.astradeck.ui.components.QuickAccessState
import com.astradeck.ui.components.TopStatusBar
import com.astradeck.ui.focus.DeckDirection
import com.astradeck.ui.focus.FocusLayers
import com.astradeck.ui.focus.LocalFocusLayer
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.screens.AppsScreen
import com.astradeck.ui.screens.ConsoleHomeScreen
import com.astradeck.ui.screens.DownloadsScreen
import com.astradeck.ui.screens.DriversScreen
import com.astradeck.ui.screens.EmulationScreen
import com.astradeck.ui.screens.EmulatorsScreen
import com.astradeck.ui.screens.GameDetailScreen
import com.astradeck.ui.screens.LibraryScreen
import com.astradeck.ui.screens.NetworkScreen
import com.astradeck.ui.screens.OnboardingScreen
import com.astradeck.ui.screens.OnboardingStep
import com.astradeck.ui.screens.SettingsScreen
import com.astradeck.ui.theme.AmbientArtworkLevel
import com.astradeck.ui.theme.AstraTheme
import com.astradeck.ui.theme.ClockFormat
import com.astradeck.ui.theme.DeckBrand
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckIconStyle
import com.astradeck.ui.theme.DeckTheme
import com.astradeck.ui.theme.DeckTypography
import com.astradeck.ui.theme.HomeLayout
import com.astradeck.ui.theme.ThemePack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Keys that keep their navigation/activation meaning while a mapping row is
 * focused in Quick Access. Everything else bindable is treated as a direct
 * binding press for that row.
 */
private val remapActivationKeys = setOf(
    KeyEvent.KEYCODE_DPAD_UP,
    KeyEvent.KEYCODE_DPAD_DOWN,
    KeyEvent.KEYCODE_DPAD_LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER,
    KeyEvent.KEYCODE_NUMPAD_ENTER,
    KeyEvent.KEYCODE_SPACE,
    KeyEvent.KEYCODE_TAB,
    KeyEvent.KEYCODE_BUTTON_A,
    KeyEvent.KEYCODE_BUTTON_B,
    KeyEvent.KEYCODE_BUTTON_MODE,
    KeyEvent.KEYCODE_BACK,
)

@Composable
fun AstraApp() {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("astradeck_ui", Context.MODE_PRIVATE)
    }
    var theme by remember {
        mutableStateOf(DeckTheme.fromKey(preferences.getString("theme", null)))
    }
    var iconStyle by remember {
        mutableStateOf(DeckIconStyle.fromKey(preferences.getString("icon_style", null)))
    }
    var uiScale by remember {
        mutableStateOf(preferences.getFloat("ui_scale", 0.8f).coerceIn(0.75f, 1.2f))
    }
    var displayFilter by remember {
        mutableStateOf(
            DeckDisplayFilter.fromKey(preferences.getString("display_filter", null)),
        )
    }
    var homeLayout by remember {
        mutableStateOf(HomeLayout.fromKey(preferences.getString("home_layout", null)))
    }
    var ambientLevel by remember {
        mutableStateOf(AmbientArtworkLevel.fromKey(preferences.getString("ambient_artwork", null)))
    }
    var clockFormat by remember {
        mutableStateOf(ClockFormat.fromKey(preferences.getString("clock_format", null)))
    }
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity.density, baseDensity.fontScale, uiScale) {
        Density(baseDensity.density * uiScale, baseDensity.fontScale)
    }
    val graph = remember(context) { AppGraph.get(context) }
    val boxArtCovers by graph.boxArt.covers.collectAsState()
    val customThemes by graph.themePacks.themes.collectAsState()
    var activeThemePackId by remember {
        mutableStateOf(preferences.getString("theme_pack", null))
    }
    val activeThemePack = customThemes.firstOrNull { it.id == activeThemePackId }

    AstraTheme(
        theme = theme,
        iconStyle = iconStyle,
        brand = activeThemePack?.brand ?: DeckBrand.NONE,
        paletteOverride = activeThemePack?.toPalette(),
        styleOverride = activeThemePack?.toStyle(),
    ) {
        CompositionLocalProvider(
            LocalBoxArtPaths provides boxArtCovers,
            LocalDensity provides scaledDensity,
        ) {
            AstraRoot(
                theme = theme,
                onThemeChange = { next ->
                    if (next != theme) {
                        theme = next
                        preferences.edit().putString("theme", next.key).apply()
                    }
                    activeThemePackId = null
                    preferences.edit().remove("theme_pack").apply()
                },
                uiScale = uiScale,
                onUiScaleChange = { next ->
                    val clamped = next.coerceIn(0.75f, 1.2f)
                    uiScale = clamped
                    preferences.edit().putFloat("ui_scale", clamped).apply()
                },
                displayFilter = displayFilter,
                onDisplayFilterChange = { next ->
                    displayFilter = next
                    preferences.edit().putString("display_filter", next.key).apply()
                },
                homeLayout = homeLayout,
                onHomeLayoutChange = { next ->
                    if (next != homeLayout) {
                        homeLayout = next
                        preferences.edit().putString("home_layout", next.key).apply()
                    }
                },
                clockFormat = clockFormat,
                onClockFormatChange = { next ->
                    if (next != clockFormat) {
                        clockFormat = next
                        preferences.edit().putString("clock_format", next.key).apply()
                    }
                },
                ambientLevel = ambientLevel,
                onAmbientLevelChange = { next ->
                    if (next != ambientLevel) {
                        ambientLevel = next
                        preferences.edit().putString("ambient_artwork", next.key).apply()
                    }
                },
                iconStyle = iconStyle,
                onIconStyleChange = { next ->
                    if (next != iconStyle) {
                        iconStyle = next
                        preferences.edit().putString("icon_style", next.key).apply()
                    }
                },
                customThemes = customThemes,
                activeThemePackId = activeThemePack?.id,
                onApplyThemePack = { pack ->
                    activeThemePackId = pack.id
                    preferences.edit().putString("theme_pack", pack.id).apply()
                    if (pack.iconStyle != iconStyle) {
                        iconStyle = pack.iconStyle
                        preferences.edit().putString("icon_style", pack.iconStyle.key).apply()
                    }
                },
                onClearThemePack = {
                    activeThemePackId = null
                    preferences.edit().remove("theme_pack").apply()
                },
            )
        }
    }
}

@Composable
private fun AstraRoot(
    theme: DeckTheme,
    onThemeChange: (DeckTheme) -> Unit,
    iconStyle: DeckIconStyle,
    onIconStyleChange: (DeckIconStyle) -> Unit,
    uiScale: Float,
    onUiScaleChange: (Float) -> Unit,
    displayFilter: DeckDisplayFilter,
    onDisplayFilterChange: (DeckDisplayFilter) -> Unit,
    homeLayout: HomeLayout,
    onHomeLayoutChange: (HomeLayout) -> Unit,
    clockFormat: ClockFormat,
    onClockFormatChange: (ClockFormat) -> Unit,
    ambientLevel: AmbientArtworkLevel,
    onAmbientLevelChange: (AmbientArtworkLevel) -> Unit,
    customThemes: List<ThemePack>,
    activeThemePackId: String?,
    onApplyThemePack: (ThemePack) -> Unit,
    onClearThemePack: () -> Unit,
) {
    val controller = remember { SpatialFocusController() }
    val quickAccessState = remember { QuickAccessState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = context as? Activity
    val preferences = remember(context) {
        context.getSharedPreferences("astradeck_ui", Context.MODE_PRIVATE)
    }
    val graph = remember(context) { AppGraph.get(context) }

    val games by graph.library.games.collectAsState()
    val saveRevision by SaveStateStore.revision.collectAsState()
    // Android launcher packages are surfaced only in the App Drawer.
    val gameLibrary = remember(games) { games.filter { it.source != GameSource.ANDROID } }
    // A state written by a different core cannot be restored by this game's
    // current core, so treat it as not resumable on Home, Library, and Detail
    // until the core is switched back. The Saves tab still lists the slot and
    // marks it as a different core.
    val resumeStates = remember(context, gameLibrary, saveRevision) {
        gameLibrary.mapNotNull { game ->
            val core = game.embeddedCore ?: return@mapNotNull null
            SaveStateStore.info(context, game.id, SaveStateStore.AUTO_SLOT)
                ?.takeIf { it.coreId.isBlank() || it.coreId == core.id }
                ?.let { game.id to it }
        }.toMap()
    }
    val romFolders by graph.library.romFolders.collectAsState()
    val launchEvents by graph.library.events.collectAsState()
    val scanning by graph.library.scanning.collectAsState()
    val libraryError by graph.library.error.collectAsState()
    val device by graph.device.state.collectAsState()
    val gamepads by graph.controllers.gamepads.collectAsState()
    val downloads by graph.downloads.tasks.collectAsState()
    val installedCorePacks by graph.cores.installed.collectAsState()
    val biosFiles by graph.bios.files.collectAsState()
    val profiles by graph.network.profiles.collectAsState()
    val activeProfileId by graph.network.activeId.collectAsState()
    val killSwitch by graph.network.killSwitch.collectAsState()
    val testingProfileId by graph.network.testingId.collectAsState()
    val assignments by graph.network.assignments.collectAsState()
    val installedDrivers by graph.drivers.installed.collectAsState()
    val activeDriverId by graph.drivers.activeId.collectAsState()
    val driverOverrides by graph.drivers.overrides.collectAsState()
    val catalog by graph.catalog.state.collectAsState()
    val emulators by graph.emulators.state.collectAsState()
    val boxArtCovers by graph.boxArt.covers.collectAsState()
    val boxArtProgress by graph.boxArt.progress.collectAsState()
    val boxArtBytes by graph.boxArt.cacheBytes.collectAsState()
    val sessionReport by graph.sessions.report.collectAsState()
    val releaseEmulatorsAfterExit by graph.sessions.releaseAfterExit.collectAsState()
    val lastEmulator by graph.sessions.lastEmulator.collectAsState()
    val achievementStatus by graph.achievements.status.collectAsState()
    val achievementCredentials by graph.achievements.credentials.collectAsState()

    val versionName = remember(context) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "0.2.0" }
    }
    val vibrator = remember(context) {
        runCatching {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        }.getOrNull()
    }

    var tab by remember { mutableStateOf(DeckTab.HOME) }
    var detailGame by remember { mutableStateOf<Game?>(null) }
    var bootVisible by rememberSaveable { mutableStateOf(true) }
    var driversOpen by remember { mutableStateOf(false) }
    var emulationSystemsOpen by remember { mutableStateOf(false) }
    var quickAccessOpen by remember { mutableStateOf(false) }
    var onboardingOpen by remember {
        mutableStateOf(!preferences.getBoolean("onboarding_complete", false))
    }
    var onboardingStep by remember { mutableStateOf(0) }
    var homeFocusId by remember { mutableStateOf<String?>(null) }
    var libraryFocusId by remember { mutableStateOf<String?>(null) }
    var consoleSpotlightId by remember { mutableStateOf<String?>(null) }
    var libraryWheelMode by remember { mutableStateOf(true) }
    var librarySelectedId by remember { mutableStateOf<String?>(null) }
    var libraryRomOnly by remember { mutableStateOf(false) }
    var libraryPlatform by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var toastToken by remember { mutableStateOf(0) }
    var lastBackAt by remember { mutableStateOf(0L) }
    var fetchingBoxArtIds by remember { mutableStateOf(emptySet<String>()) }
    var boxArtCandidateGameId by remember { mutableStateOf<String?>(null) }
    var boxArtCandidates by remember { mutableStateOf(emptyList<BoxArtCandidate>()) }
    var boxArtCandidateMessage by remember { mutableStateOf<String?>(null) }
    var boxArtCandidatesBusy by remember { mutableStateOf(false) }
    var boxArtCandidateToken by remember { mutableStateOf(0) }
    var arcadeFindings by remember { mutableStateOf(emptyList<ArcadeBiosFinding>()) }
    var arcadeScanning by remember { mutableStateOf(false) }

    val activeProfile = profiles.firstOrNull { it.id == activeProfileId }
    val activeDriver = installedDrivers.firstOrNull { it.id == activeDriverId }
    val bundledCores = EmbeddedCoreCatalog.bundledCores()
    val installedCoreIds = installedCorePacks.map { it.core.id }.toSet()
    val bundledCoreIds = bundledCores.map { it.id }.toSet()
    val installedEmulatorCount = emulators.count { it.installed }
    val downloadsBadge = downloads.count { it.state.isActive }.takeIf { it > 0 }
    val canInstallPackages = graph.emulators.canInstallPackages()

    fun showToast(message: String) {
        toast = message
        toastToken += 1
        val token = toastToken
        scope.launch {
            delay(2800)
            if (toastToken == token) toast = null
        }
    }

    fun selectTheme(next: DeckTheme) {
        if (next != theme) onThemeChange(next)
        onClearThemePack()
        showToast("Theme set to ${next.label}")
    }

    fun applyThemePack(pack: ThemePack) {
        onApplyThemePack(pack)
        showToast("Theme set to ${pack.name}")
    }

    fun saveThemePack(pack: ThemePack) {
        scope.launch {
            val saved = runCatching {
                withContext(Dispatchers.IO) { graph.themePacks.save(pack) }
            }.getOrElse { error ->
                showToast(error.message ?: "That theme could not be saved")
                return@launch
            }
            onApplyThemePack(saved)
            showToast("Saved ${saved.name}")
        }
    }

    fun deleteThemePack(id: String) {
        val name = customThemes.firstOrNull { it.id == id }?.name ?: "theme"
        if (activeThemePackId == id) onClearThemePack()
        graph.themePacks.delete(id)
        showToast("Deleted $name")
    }

    fun importThemePack(uri: Uri) {
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                graph.themePacks.importPackage(uri)
            }.getOrElse { error ->
                showToast(error.message ?: "That theme package could not be imported")
                return@launch
            }
            onApplyThemePack(imported)
            showToast("Imported and applied ${imported.name}")
        }
    }

    /**
     * Adapts a Pegasus/QML theme package into a normal Astra pack. Only the
     * palette, manifest text, and an inferred generic emblem are used; the QML
     * layout itself is never executed or copied.
     */
    fun importPegasusTheme(uri: Uri) {
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                graph.pegasusThemes.read(uri).mapCatching { pack ->
                    val name = if (customThemes.any { it.name.equals(pack.name, ignoreCase = true) }) {
                        "${pack.name.take(ThemePack.MAX_NAME - 11)} (imported)"
                    } else {
                        pack.name
                    }
                    graph.themePacks.save(pack.copy(id = "", name = name))
                }
            }.getOrElse { error ->
                showToast(error.message ?: "That Pegasus theme could not be read")
                return@launch
            }
            onApplyThemePack(imported)
            showToast("Applied ${imported.name} · QML layout not applied")
        }
    }

    fun exportThemePack(pack: ThemePack, uri: Uri) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                graph.themePacks.exportPackage(pack, uri)
            }
            showToast(
                result.fold(
                    onSuccess = { "Exported ${graph.themePacks.exportFileName(pack)}" },
                    onFailure = { it.message ?: "That theme could not be exported" },
                ),
            )
        }
    }

    val romFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            val error = graph.library.addRomFolder(uri)
            showToast(error ?: "Scanning the selected folder for ROMs…")
        }
    }

    val biosPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNullOrEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val results = withContext(Dispatchers.IO) {
                uris.map { graph.bios.import(it) }
            }
            val imported = results.count { it.isSuccess }
            val firstError = results.firstNotNullOfOrNull { it.exceptionOrNull()?.message }
            showToast(
                when {
                    imported > 0 && firstError != null ->
                        "Imported $imported BIOS file(s); skipped the rest: $firstError"
                    imported > 0 ->
                        "Imported $imported BIOS file${if (imported == 1) "" else "s"}"
                    else ->
                        firstError ?: "No BIOS files imported"
                },
            )
        }
    }

    fun openInstallPermission() {
        val error = runCatching {
            context.startActivity(graph.emulators.installPermissionIntent())
        }.exceptionOrNull()
        showToast(
            error?.message
                ?: "Allow Astra to install unknown apps, then return",
        )
    }

    fun openDeveloperOptions() {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val error = runCatching { context.startActivity(intent) }.exceptionOrNull()
        showToast(error?.message ?: "Opened developer options")
    }

    fun launchGame(target: Game) {
        val launchable = (target.installed || target.usesEmbeddedCore) &&
            (target.romUri != null || !target.packageName.isNullOrBlank())
        if (!launchable) {
            showToast(
                when {
                    target.romUri != null && target.usesEmbeddedCore ->
                        "Rescan the ROM folder before launching ${target.title}"
                    target.romUri != null ->
                        "Install ${target.emulatorName ?: "the matching emulator"} from Emulators first"
                    else -> "${target.title} is not installed on this device"
                },
            )
            return
        }
        val error = graph.library.launch(target)
        showToast(error ?: "Opening ${target.title}")
    }

    fun fetchBoxArt(target: Game) {
        if (target.id in fetchingBoxArtIds) return
        fetchingBoxArtIds = fetchingBoxArtIds + target.id
        scope.launch {
            try {
                val result = graph.boxArt.fetch(target)
                showToast(result.message)
            } finally {
                fetchingBoxArtIds = fetchingBoxArtIds - target.id
            }
        }
    }

    fun clearBoxArt(target: Game) {
        graph.boxArt.clearFor(target.id)
        boxArtCandidates = emptyList()
        boxArtCandidateMessage = null
        showToast("Box art removed for ${target.title}")
    }

    fun findBoxArtCandidates(target: Game, query: String) {
        boxArtCandidateGameId = target.id
        boxArtCandidates = emptyList()
        boxArtCandidateMessage = null
        boxArtCandidatesBusy = true
        val token = boxArtCandidateToken + 1
        boxArtCandidateToken = token
        scope.launch {
            try {
                val result = graph.boxArt.candidates(target, query)
                if (token != boxArtCandidateToken) return@launch
                boxArtCandidates = result.candidates
                boxArtCandidateMessage = result.message
            } finally {
                if (token == boxArtCandidateToken) boxArtCandidatesBusy = false
            }
        }
    }

    fun pickBoxArtCandidate(target: Game, candidate: BoxArtCandidate) {
        if (target.id in fetchingBoxArtIds) return
        fetchingBoxArtIds = fetchingBoxArtIds + target.id
        scope.launch {
            try {
                val result = graph.boxArt.fetchCandidate(target, candidate)
                showToast(result.message)
                if (result.path != null) {
                    boxArtCandidates = emptyList()
                    boxArtCandidateMessage = null
                }
            } finally {
                fetchingBoxArtIds = fetchingBoxArtIds - target.id
            }
        }
    }

    fun fetchMissingBoxArt() {
        if (boxArtProgress.running) {
            showToast("A box art scan is already running")
            return
        }
        graph.boxArt.fetchMissing(games)
        showToast("Box art scan started · catalog: libretro-thumbnails")
    }

    fun clearBoxArtCache() {
        graph.boxArt.clearAll()
        showToast("Box art cache cleared")
    }

    fun completeOnboarding(playFirst: Boolean) {
        preferences.edit().putBoolean("onboarding_complete", true).apply()
        onboardingOpen = false
        onboardingStep = 0
        quickAccessOpen = false
        driversOpen = false
        emulationSystemsOpen = false
        libraryRomOnly = false
        libraryPlatform = null
        detailGame = null
        tab = DeckTab.HOME
        controller.setActiveLayer(FocusLayers.MAIN)
        controller.restoreFocus(FocusLayers.MAIN)
        showToast(
            if (playFirst) {
                "Setup complete · welcome to Astra"
            } else {
                "Setup complete · you can replay it from Settings"
            },
        )
    }

    fun replayOnboarding() {
        onboardingStep = 0
        onboardingOpen = true
        quickAccessOpen = false
        driversOpen = false
        emulationSystemsOpen = false
        libraryRomOnly = false
        detailGame = null
        controller.setActiveLayer(FocusLayers.ONBOARDING)
    }

    fun openQuickAccess() {
        if (quickAccessOpen || onboardingOpen) return
        controller.setActiveLayer(FocusLayers.OVERLAY)
        quickAccessOpen = true
    }

    fun closeQuickAccess() {
        if (!quickAccessOpen) return
        quickAccessState.cancelRemap()
        quickAccessOpen = false
        controller.setActiveLayer(FocusLayers.MAIN)
        controller.restoreFocus(FocusLayers.MAIN)
    }

    /**
     * Single destination switch shared by LB/RB, Quick Access > Nav, and the
     * top-bar shortcuts. Clearing the per-screen carry-over keeps each trip to
     * a destination predictable, exactly like the old bottom bar did.
     */
    fun selectTab(next: DeckTab) {
        detailGame = null
        driversOpen = false
        emulationSystemsOpen = false
        libraryRomOnly = false
        libraryPlatform = null
        homeFocusId = null
        libraryFocusId = null
        tab = next
    }

    fun cycleTab(delta: Int) {
        if (detailGame != null || driversOpen || onboardingOpen) return
        val tabs = DeckTab.entries
        val index = tabs.indexOf(tab)
        selectTab(tabs[(index + delta + tabs.size) % tabs.size])
    }

    val latestCycleTab by rememberUpdatedState({ delta: Int -> cycleTab(delta) })
    LaunchedEffect(Unit) {
        DeckShortcuts.tabCycles.collect { delta ->
            if (!bootVisible) latestCycleTab(delta)
        }
    }

    /** Home key and Back both land on the carousel, never a dead end. */
    fun goHome() {
        quickAccessState.cancelRemap()
        quickAccessOpen = false
        detailGame = null
        driversOpen = false
        emulationSystemsOpen = false
        libraryRomOnly = false
        libraryPlatform = null
        tab = DeckTab.HOME
        controller.setActiveLayer(FocusLayers.MAIN)
        controller.restoreFocus(FocusLayers.MAIN)
    }

    fun handleBack() {
        when {
            onboardingOpen -> {
                if (onboardingStep > 0) {
                    onboardingStep -= 1
                } else {
                    showToast("Use Skip setup to leave onboarding")
                }
            }
            quickAccessOpen -> closeQuickAccess()
            driversOpen -> driversOpen = false
            emulationSystemsOpen -> emulationSystemsOpen = false
            detailGame != null -> detailGame = null
            tab != DeckTab.HOME -> tab = DeckTab.HOME
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackAt < 2000L) {
                    activity?.finish()
                } else {
                    lastBackAt = now
                    showToast("Press B again to exit")
                }
            }
        }
    }

    LaunchedEffect(Unit) { graph.start() }

    LaunchedEffect(libraryError) {
        libraryError?.let { showToast(it) }
    }

    LaunchedEffect(sessionReport) {
        val report = sessionReport ?: return@LaunchedEffect
        showToast(report.message)
        graph.sessions.dismissReport()
    }

    SideEffect {
        if (onboardingOpen && controller.activeLayer != FocusLayers.ONBOARDING) {
            controller.setActiveLayer(FocusLayers.ONBOARDING)
        }
    }

    fun handleBackKey() {
        if (bootVisible) {
            bootVisible = false
            return
        }
        // Back cancels a pending remap instead of closing Quick Access. The
        // activity back callback and the preview key handler can both see the
        // same press, so the second one must consume this flag, not close.
        if (quickAccessOpen && quickAccessState.remapAction != null) {
            quickAccessState.cancelRemap()
            quickAccessState.remapMessage = "Remap cancelled"
            quickAccessState.remapCancelPending = true
            return
        }
        if (quickAccessState.consumeBackCancel()) return
        handleBack()
    }

    BackHandler { handleBackKey() }

    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // Let each screen's InitialFocus claim its first control first. An
        // eager root request can land after layout and override the screen's
        // request, leaving the focus ring invisible until the first D-pad
        // press. Only fall back to the root if nothing claimed focus.
        repeat(30) { withFrameNanos { } }
        if (controller.focusedId == null) {
            runCatching { rootFocus.requestFocus() }
        }
    }

    // Ambient artwork follows whatever game the shell is presenting: the open
    // detail sheet, the console spotlight, or the wheel selection on Home and
    // Library. Other destinations keep the pure theme backdrop.
    val ambientGame = run {
        if (onboardingOpen || bootVisible) return@run null
        if (detailGame != null) {
            detailGame?.let { selected ->
                gameLibrary.firstOrNull { it.id == selected.id } ?: selected
            }
        } else if (tab == DeckTab.HOME && homeLayout == HomeLayout.CONSOLE) {
            consoleSpotlightId?.let { id -> gameLibrary.firstOrNull { it.id == id } }
        } else if (tab == DeckTab.HOME || tab == DeckTab.LIBRARY) {
            librarySelectedId?.let { id -> gameLibrary.firstOrNull { it.id == id } }
        } else {
            null
        }
    }
    val ambientCoverPath = ambientGame?.let { boxArtCovers[it.id] }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeckColors.Background)
            .onPreviewKeyEvent { event ->
                if (bootVisible) {
                    if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                        bootVisible = false
                    }
                    return@onPreviewKeyEvent true
                }
                val native = event.nativeKeyEvent
                if (quickAccessOpen && quickAccessState.remapAction != null) {
                    // Capture at the root: the D-pad/A/B navigation below would
                    // otherwise eat the very buttons being bound.
                    if (native.action == KeyEvent.ACTION_DOWN) {
                        quickAccessState.captureKey(context, native.keyCode)
                    }
                    return@onPreviewKeyEvent true
                }
                // Pressing another gamepad button on a focused mapping row
                // binds that button directly. Without this the row's clickable
                // would swallow the first press just to open capture, and the
                // player would have to press the same button twice.
                if (quickAccessOpen &&
                    native.action == KeyEvent.ACTION_DOWN &&
                    native.repeatCount == 0 &&
                    native.keyCode !in remapActivationKeys &&
                    ControllerMappingStore.isBindableKey(native.keyCode)
                ) {
                    val coreId = quickAccessState.remapCoreId
                    val actionId = controller.focusedId
                        ?.takeIf { it.startsWith("qa-input-") }
                        ?.removePrefix("qa-input-")
                        ?.toIntOrNull()
                    if (coreId != null &&
                        actionId != null &&
                        ControllerMappingStore.actions.any { it.id == actionId }
                    ) {
                        quickAccessState.remapCoreId = coreId
                        quickAccessState.beginRemap(actionId)
                        quickAccessState.captureKey(context, native.keyCode)
                        return@onPreviewKeyEvent true
                    }
                }
                if (native.action == KeyEvent.ACTION_UP &&
                    native.keyCode == quickAccessState.swallowKeyUp
                ) {
                    quickAccessState.swallowKeyUp = -1
                    return@onPreviewKeyEvent true
                }
                if (native.action == KeyEvent.ACTION_DOWN &&
                    native.keyCode != KeyEvent.KEYCODE_BACK
                ) {
                    // A stale cancel flag must never eat a later Back press.
                    quickAccessState.remapCancelPending = false
                }
                if (native.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                when (native.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        controller.move(DeckDirection.Up)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        controller.move(DeckDirection.Down)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        controller.move(DeckDirection.Left)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        controller.move(DeckDirection.Right)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_BUTTON_A,
                    -> {
                        controller.activate()
                        true
                    }
                    KeyEvent.KEYCODE_BACK,
                    KeyEvent.KEYCODE_BUTTON_B,
                    -> {
                        handleBackKey()
                        true
                    }
                    KeyEvent.KEYCODE_BUTTON_MODE -> {
                        if (!onboardingOpen) {
                            if (quickAccessOpen) closeQuickAccess() else openQuickAccess()
                        }
                        true
                    }
                    KeyEvent.KEYCODE_HOME,
                    KeyEvent.KEYCODE_MOVE_HOME,
                    -> {
                        if (onboardingOpen) {
                            false
                        } else {
                            goHome()
                            true
                        }
                    }
                    else -> false
                }
            }
            .focusRequester(rootFocus)
            .focusable(),
    ) {
        DeckBackdrop(
            ambientCoverPath = ambientCoverPath,
            ambientLevel = ambientLevel,
        )

        if (!onboardingOpen) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                TopStatusBar(
                    batteryPercent = device.batteryPercent,
                    charging = device.charging,
                    networkLabel = device.network.label,
                    clockFormat = clockFormat,
                    profileName = activeProfile?.name,
                    latencyMs = activeProfile?.latencyMs,
                    currentTab = tab,
                    onQuickAccess = { openQuickAccess() },
                    onTunnelClick = {
                        selectTab(DeckTab.NETWORK)
                    },
                    onProfileClick = {
                        selectTab(DeckTab.NETWORK)
                    },
                    controller = controller,
                )

                Box(Modifier.weight(1f)) {
                    val selectedGame = detailGame
                    val game = selectedGame?.let { selected ->
                        games.firstOrNull { it.id == selected.id } ?: selected
                    }
                    val detailSaveStates = remember(game?.id, game?.usesEmbeddedCore, saveRevision) {
                        val target = game
                        if (target != null && target.usesEmbeddedCore) {
                            SaveStateStore.slots(context, target.id)
                        } else {
                            emptyList()
                        }
                    }
                    when {
                        game != null -> GameDetailScreen(
                            game = game,
                            controller = controller,
                            events = launchEvents,
                            profiles = profiles,
                            assignedProfileId = game.packageName?.let { assignments[it] },
                            drivers = installedDrivers,
                            assignedDriverId = game.packageName?.let { driverOverrides[it] },
                            onBack = { detailGame = null },
                            onPlay = { target -> launchGame(target) },
                            onAssignTunnel = { profileId ->
                                val packageName = game.packageName
                                if (packageName == null) {
                                    showToast("This item has no package name")
                                } else {
                                    graph.network.assignGame(packageName, profileId)
                                    showToast(
                                        if (profileId == null) {
                                            "Direct connection selected for ${game.title}"
                                        } else {
                                            "Profile assigned to ${game.title} · stored only"
                                        },
                                    )
                                }
                            },
                            onAssignDriver = { driverId ->
                                val packageName = game.packageName
                                if (packageName == null) {
                                    showToast("This item has no package name")
                                } else {
                                    graph.drivers.setGameOverride(packageName, driverId)
                                    showToast(
                                        if (driverId == null) {
                                            "Driver override cleared for ${game.title}"
                                        } else {
                                            "Driver override saved · runtime engine not installed"
                                        },
                                    )
                                }
                            },
                            onOpenAppInfo = {
                                val core = game.embeddedCore
                                if (game.usesEmbeddedCore && core != null) {
                                    showToast(
                                        "${core.name} · ${core.license} · bundled in-process " +
                                            "from ${core.sourceUrl}",
                                    )
                                } else {
                                    val packageName = game.packageName ?: game.emulatorPackage
                                    if (packageName == null) {
                                        showToast("This item has no Android package")
                                    } else {
                                        showToast(
                                            graph.library.openAppInfo(packageName)
                                                ?: "Opened Android app info",
                                        )
                                    }
                                }
                            },
                            onVerify = {
                                graph.library.refresh()
                                showToast("Rescanning installed packages and ROM folders…")
                            },
                            onUninstall = {
                                val packageName = game.packageName
                                if (game.romUri != null) {
                                    showToast("ROMs stay in your folder; uninstall the emulator in Emulators")
                                } else if (packageName == null) {
                                    showToast("This item cannot be uninstalled here")
                                } else {
                                    val error = graph.library.uninstall(packageName, game.title)
                                    showToast(error ?: "Uninstall requested for ${game.title}")
                                    if (error == null) detailGame = null
                                }
                            },
                            onAction = { showToast(it) },
                            saveStates = detailSaveStates,
                            onDeleteSaveState = { slot ->
                                SaveStateStore.deleteSlot(context, game.id, slot)
                                showToast("${SaveStateStore.slotName(slot)} deleted")
                            },
                            boxArtCached = boxArtCovers.containsKey(game.id),
                            boxArtMatchedName = graph.boxArt.entry(game.id)?.matchedName,
                            boxArtBusy = game.id in fetchingBoxArtIds,
                            onFetchBoxArt = { fetchBoxArt(game) },
                            onClearBoxArt = { clearBoxArt(game) },
                            boxArtCandidates = if (boxArtCandidateGameId == game.id) {
                                boxArtCandidates
                            } else {
                                emptyList()
                            },
                            boxArtCandidatesBusy =
                                boxArtCandidateGameId == game.id && boxArtCandidatesBusy,
                            boxArtCandidateMessage = if (boxArtCandidateGameId == game.id) {
                                boxArtCandidateMessage
                            } else {
                                null
                            },
                            onFindBoxArtCandidates = { query ->
                                findBoxArtCandidates(game, query)
                            },
                            onPickBoxArtCandidate = { candidate ->
                                pickBoxArtCandidate(game, candidate)
                            },
                            retroArchCores = graph.library.retroArchCoreOptions(game),
                            onAssignCore = { coreFile ->
                                val error = graph.library.setRetroArchCore(game.id, coreFile)
                                val coreName = coreFile
                                    ?.let { RetroArchCoreCatalog.find(it)?.name }
                                showToast(
                                    error ?: when {
                                        coreFile == null ->
                                            "Automatic core match restored for ${game.title}"
                                        coreName != null ->
                                            "$coreName selected for ${game.title}"
                                        else ->
                                            "RetroArch core saved for ${game.title}"
                                    },
                                )
                            },
                            embeddedCores = graph.library.embeddedCoreOptions(game),
                            onAssignEmbeddedCore = { coreId ->
                                val coreName = graph.library.embeddedCoreOptions(game)
                                    .firstOrNull { it.id == coreId }
                                    ?.name
                                val error = graph.library.setEmbeddedCore(game.id, coreId)
                                showToast(
                                    error ?: when {
                                        coreId == null ->
                                            "Automatic core match restored for ${game.title}"
                                        coreName != null ->
                                            "$coreName selected for ${game.title}"
                                        else ->
                                            "On-device core saved for ${game.title}"
                                    },
                                )
                            },
                        )

                        driversOpen -> DriversScreen(
                            controller = controller,
                            gpu = device.gpu,
                            catalog = catalog,
                            installed = installedDrivers,
                            activeDriverId = activeDriverId,
                            downloads = downloads,
                            games = games,
                            overrides = driverOverrides,
                            onBack = { driversOpen = false },
                            onRefreshCatalog = {
                                graph.catalog.refresh()
                                showToast("Refreshing driver and runtime catalogs…")
                            },
                            onDownloadDriver = { entry ->
                                graph.downloads.enqueue(graph.driverDownload(entry))
                                showToast("Queued ${entry.name}")
                            },
                            onUseDriver = { id ->
                                graph.drivers.setActive(id.takeIf { it.isNotBlank() })
                                showToast("Driver selection saved · staged only, nothing is applied")
                            },
                            onRemoveDriver = { id ->
                                val removed = graph.drivers.remove(id)
                                showToast(
                                    if (removed) {
                                        "Driver pack removed"
                                    } else {
                                        "Could not remove that driver pack"
                                    },
                                )
                            },
                            onDownloadRuntime = { entry ->
                                graph.downloads.enqueue(graph.runtimeDownload(entry))
                                showToast("Queued ${entry.name} · staging only")
                            },
                            onAssignDriver = { packageName, driverId ->
                                graph.drivers.setGameOverride(packageName, driverId)
                                showToast("Per-game driver override saved · stored only")
                            },
                            onOpenInstallPermission = { openInstallPermission() },
                            onAction = { showToast(it) },
                        )

                        tab == DeckTab.HOME && homeLayout == HomeLayout.CONSOLE ->
                            ConsoleHomeScreen(
                                controller = controller,
                                games = gameLibrary,
                                device = device,
                                clockFormat = clockFormat,
                                resumeStates = resumeStates,
                                onSpotlightChange = { consoleSpotlightId = it },
                                onOpenGame = { target ->
                                    homeFocusId = controller.focusedId ?: "console-open-spotlight"
                                    librarySelectedId = target.id
                                    detailGame = target
                                },
                                onResumeGame = { target -> launchGame(target) },
                                onOpenSystem = { key ->
                                    if (key.isNullOrBlank()) {
                                        libraryRomOnly = false
                                        libraryPlatform = null
                                        libraryFocusId = null
                                        homeFocusId = null
                                        tab = DeckTab.LIBRARY
                                    } else {
                                        libraryRomOnly = true
                                        libraryPlatform = key
                                        libraryFocusId = null
                                        homeFocusId = null
                                        tab = DeckTab.LIBRARY
                                    }
                                },
                                onSeeLibrary = {
                                    libraryRomOnly = false
                                    libraryPlatform = null
                                    libraryFocusId = null
                                    homeFocusId = null
                                    tab = DeckTab.LIBRARY
                                },
                                onRefresh = { graph.library.refresh() },
                                scanning = scanning,
                            )

                        tab == DeckTab.HOME -> LibraryScreen(
                            controller = controller,
                            games = gameLibrary,
                            onOpenGame = { target ->
                                homeFocusId = controller.focusedId ?: "lib-wheel"
                                librarySelectedId = target.id
                                detailGame = target
                            },
                            initialFocusId = homeFocusId,
                            scanning = scanning,
                            wheelMode = true,
                            initialSelectedGameId = librarySelectedId,
                            onSelectedGameChange = { librarySelectedId = it },
                            resumeStates = resumeStates,
                            onRefresh = { graph.library.refresh() },
                            onAddRomFolder = { romFolderPicker.launch(null) },
                            homeMode = true,
                            onOpenDownloads = { selectTab(DeckTab.DOWNLOADS) },
                            onOpenThemes = { selectTab(DeckTab.THEMES) },
                            onOpenSettings = { selectTab(DeckTab.SETTINGS) },
                        )

                        tab == DeckTab.LIBRARY -> LibraryScreen(
                            controller = controller,
                            games = gameLibrary,
                            onOpenGame = { target ->
                                libraryFocusId = controller.focusedId ?: "lib-${target.id}"
                                librarySelectedId = target.id
                                detailGame = target
                            },
                            initialFocusId = libraryFocusId,
                            initialRomFilter = libraryRomOnly,
                            initialPlatform = libraryPlatform,
                            scanning = scanning,
                            wheelMode = libraryWheelMode,
                            onWheelModeChange = { libraryWheelMode = it },
                            initialSelectedGameId = librarySelectedId,
                            onSelectedGameChange = { librarySelectedId = it },
                            resumeStates = resumeStates,
                            onRefresh = { graph.library.refresh() },
                            onAddRomFolder = { romFolderPicker.launch(null) },
                        )

                        tab == DeckTab.EMULATORS && emulationSystemsOpen -> EmulatorsScreen(
                            controller = controller,
                            emulators = emulators,
                            downloads = downloads,
                            romFolders = romFolders,
                            canInstallPackages = canInstallPackages,
                            onRefresh = {
                                graph.emulators.refresh()
                                showToast("Resolving official emulator releases…")
                            },
                            onAddRomFolder = { romFolderPicker.launch(null) },
                            onRemoveRomFolder = { uri ->
                                graph.library.removeRomFolder(uri)
                                showToast("ROM folder removed · library rescanned")
                            },
                            onInstall = { item ->
                                val task = graph.emulatorDownload(item)
                                if (task == null) {
                                    showToast("${item.def.name} is already current")
                                } else {
                                    graph.downloads.enqueue(task)
                                    showToast(
                                        "Queued ${item.def.name} ${item.latest?.version.orEmpty()}",
                                    )
                                }
                            },
                            onOpen = { item ->
                                val error = graph.emulators.launch(item)
                                if (error == null) {
                                    graph.sessions.beginDirect(
                                        packageName = item.installedPackage
                                            ?: item.def.packageName,
                                        title = item.def.name,
                                        emulatorName = item.def.name,
                                    )
                                }
                                showToast(error ?: "Opening ${item.def.name}")
                            },
                            onOpenRom = { item, uri ->
                                val error = graph.emulators.launch(item, uri)
                                if (error == null) {
                                    graph.sessions.beginDirect(
                                        packageName = item.installedPackage
                                            ?: item.def.packageName,
                                        title = uri.lastPathSegment
                                            ?.substringAfterLast('/')
                                            ?: item.def.name,
                                        emulatorName = item.def.name,
                                    )
                                }
                                showToast(error ?: "Opening ROM in ${item.def.name}")
                            },
                            onUninstall = { item ->
                                graph.emulators.uninstall(
                                    item.installedPackage ?: item.def.packageName,
                                )
                                showToast("Uninstall requested for ${item.def.name}")
                            },
                            onOpenInstallPermission = { openInstallPermission() },
                            onAction = { showToast(it) },
                        )

                        tab == DeckTab.EMULATORS -> EmulationScreen(
                            controller = controller,
                            games = games,
                            installedEmulatorCount = installedEmulatorCount,
                            romFolderCount = romFolders.size,
                            scanning = scanning,
                            onOpenSystems = { emulationSystemsOpen = true },
                            onOpenPlatform = { key ->
                                libraryRomOnly = true
                                libraryPlatform = key
                                libraryFocusId = null
                                homeFocusId = null
                                tab = DeckTab.LIBRARY
                            },
                            onAddRomFolder = { romFolderPicker.launch(null) },
                            onRescan = { graph.library.refresh() },
                            onSeeAllRoms = {
                                libraryRomOnly = true
                                libraryPlatform = null
                                libraryFocusId = null
                                homeFocusId = null
                                tab = DeckTab.LIBRARY
                            },
                        )

                        tab == DeckTab.APPS -> AppsScreen(
                            controller = controller,
                            games = games,
                            scanning = scanning,
                            onLaunchApp = { target -> launchGame(target) },
                            onRefresh = { graph.library.refresh() },
                        )

                        tab == DeckTab.DOWNLOADS -> DownloadsScreen(
                            controller = controller,
                            tasks = downloads,
                            storageUsedGb = device.storageUsedGb,
                            storageTotalGb = device.storageTotalGb,
                            installedCores = installedCoreIds,
                            includedCores = bundledCores,
                            biosFiles = biosFiles,
                            arcadeFindings = arcadeFindings,
                            arcadeScanning = arcadeScanning,
                            gpu = device.gpu,
                            catalog = catalog,
                            installedDrivers = installedDrivers,
                            activeDriverId = activeDriverId,
                            onImportBios = { biosPicker.launch(arrayOf("*/*")) },
                            onRemoveBios = { asset ->
                                scope.launch {
                                    graph.bios.remove(asset).fold(
                                        onSuccess = {
                                            showToast("Removed ${asset.label}")
                                        },
                                        onFailure = {
                                            showToast(
                                                it.message ?: "Could not remove that BIOS file",
                                            )
                                        },
                                    )
                                }
                            },
                            onScanArcadeBios = {
                                if (arcadeScanning) {
                                    showToast("An arcade BIOS scan is already running")
                                } else {
                                    arcadeScanning = true
                                    scope.launch {
                                        val found = withContext(Dispatchers.IO) {
                                            runCatching { graph.arcadeFinder.scan() }
                                        }
                                        arcadeScanning = false
                                        found.fold(
                                            onSuccess = { findings ->
                                                arcadeFindings = findings
                                                showToast(
                                                    if (findings.isEmpty()) {
                                                        "No arcade BIOS archives found in granted folders"
                                                    } else {
                                                        "Found ${findings.size} arcade archive" +
                                                            if (findings.size == 1) "" else "s"
                                                    },
                                                )
                                            },
                                            onFailure = {
                                                showToast(
                                                    it.message ?: "The arcade BIOS scan failed",
                                                )
                                            },
                                        )
                                    }
                                }
                            },
                            onImportArcadeBios = { finding ->
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        graph.bios.import(finding.uri)
                                    }
                                    result.fold(
                                        onSuccess = {
                                            showToast(
                                                "Imported ${finding.fileName} · MAME can use it",
                                            )
                                            arcadeFindings = arcadeFindings.filterNot {
                                                it.id == finding.id
                                            }
                                        },
                                        onFailure = {
                                            showToast(
                                                it.message ?: "Could not import ${finding.fileName}",
                                            )
                                        },
                                    )
                                }
                            },
                            onPause = { graph.downloads.pause(it) },
                            onResume = { graph.downloads.resume(it) },
                            onCancel = { graph.downloads.remove(it) },
                            onPauseAll = {
                                graph.downloads.pauseAll()
                                showToast("All active downloads paused")
                            },
                            onResumeAll = {
                                graph.downloads.resumeAll()
                                showToast("Resuming the download queue")
                            },
                            onClearCompleted = {
                                graph.downloads.clearCompleted()
                                showToast("Cleared completed and failed downloads")
                            },
                            onInstallCore = { core ->
                                val busy = downloads.any {
                                    it.kind == DownloadKind.CORE &&
                                        it.sourceId == core.id &&
                                        it.state.isActive
                                }
                                if (busy) {
                                    showToast("${core.name} is already downloading")
                                } else {
                                    graph.downloads.enqueue(graph.coreDownload(core))
                                    showToast("Downloading the ${core.name} core")
                                }
                            },
                            onRemoveCore = { core ->
                                graph.removeCore(core)
                                showToast("Confirm the ${core.name} uninstall in Android")
                            },
                            onInstallEssentials = {
                                val queued = downloads
                                    .filter {
                                        it.kind == DownloadKind.CORE &&
                                            it.state.isActive
                                    }
                                    .mapNotNull { it.sourceId }
                                    .toSet()
                                val missing = DownloadableCoreCatalog.essentials
                                    .mapNotNull(DownloadableCoreCatalog::byId)
                                    .filter { it.id !in bundledCoreIds }
                                    .filter { it.id !in installedCoreIds }
                                    .filter { it.id !in queued }
                                if (missing.isEmpty()) {
                                    showToast("All recommended cores are ready")
                                } else {
                                    missing.forEach {
                                        graph.downloads.enqueue(graph.coreDownload(it))
                                    }
                                    showToast(
                                        "Queueing ${missing.size} recommended core" +
                                            if (missing.size == 1) "" else "s",
                                    )
                                }
                            },
                            onDownloadDriver = { entry ->
                                graph.downloads.enqueue(graph.driverDownload(entry))
                                showToast("Queued ${entry.name}")
                            },
                            onDownloadRuntime = { entry ->
                                graph.downloads.enqueue(graph.runtimeDownload(entry))
                                showToast("Queued ${entry.name} · staging only")
                            },
                            onRefreshDriverCatalog = {
                                graph.catalog.refresh()
                                showToast("Refreshing driver and runtime catalogs…")
                            },
                            onOpenDrivers = { driversOpen = true },
                            onAction = { showToast(it) },
                        )

                        tab == DeckTab.NETWORK -> NetworkScreen(
                            controller = controller,
                            profiles = profiles,
                            activeId = activeProfileId,
                            killSwitch = killSwitch,
                            testingId = testingProfileId,
                            assignments = assignments,
                            games = games,
                            network = device.network,
                            onSelectTunnel = { id ->
                                graph.network.setActive(id)
                                val name = profiles.firstOrNull { it.id == id }?.name
                                showToast(
                                    if (name != null) {
                                        "Profile selected: $name · routing engine not installed"
                                    } else {
                                        "Direct connection selected"
                                    },
                                )
                            },
                            onTest = { id ->
                                graph.network.test(id)
                                val name = profiles.firstOrNull { it.id == id }?.name
                                showToast("Testing reachability for ${name ?: "profile"}…")
                            },
                            onKillSwitchChange = { enabled ->
                                graph.network.setKillSwitch(enabled)
                                showToast(
                                    if (enabled) {
                                        "Kill switch preference saved · not enforceable yet"
                                    } else {
                                        "Kill switch preference off"
                                    },
                                )
                            },
                            onImportWireGuard = { name, config ->
                                val error = graph.network.importWireGuard(name, config)
                                showToast(
                                    error
                                        ?: "Profile stored · private keys discarded · no routing",
                                )
                                error
                            },
                            onAddProxy = { name, uri ->
                                val error = graph.network.addProxy(name, uri)
                                showToast(
                                    error
                                        ?: "Proxy profile stored · routing engine not installed",
                                )
                                error
                            },
                            onRemoveProfile = { id ->
                                graph.network.remove(id)
                                showToast("Profile removed")
                            },
                            onAssignGame = { packageName, profileId ->
                                graph.network.assignGame(packageName, profileId)
                                showToast(
                                    if (profileId == null) {
                                        "Game assignment cleared"
                                    } else {
                                        "Game assignment saved · stored only"
                                    },
                                )
                            },
                            onAction = { showToast(it) },
                        )

                        tab == DeckTab.SETTINGS || tab == DeckTab.THEMES -> SettingsScreen(
                            controller = controller,
                            device = device,
                            games = games,
                            gamepads = gamepads,
                            theme = theme,
                            onThemeChange = { selectTheme(it) },
                            iconStyle = iconStyle,
                            onIconStyleChange = { next ->
                                onIconStyleChange(next)
                                showToast("System icons set to ${next.label}")
                            },
                            uiScale = uiScale,
                            onUiScaleChange = onUiScaleChange,
                            displayFilter = displayFilter,
                            onDisplayFilterChange = onDisplayFilterChange,
                            customThemes = customThemes,
                            activeCustomId = activeThemePackId,
                            onApplyCustomTheme = { applyThemePack(it) },
                            onSaveCustomTheme = { saveThemePack(it) },
                            onDeleteCustomTheme = { deleteThemePack(it) },
                            onImportThemePack = { importThemePack(it) },
                            onImportPegasusTheme = { importPegasusTheme(it) },
                            onExportThemePack = { pack, uri -> exportThemePack(pack, uri) },
                            onStageThemeImage = { uri ->
                                withContext(Dispatchers.IO) { graph.themePacks.stageImage(uri) }
                            },
                            activeDriverName = activeDriver?.name,
                            tunnelName = activeProfile?.name,
                            killSwitch = killSwitch,
                            versionName = versionName,
                            homeLayout = homeLayout,
                            onHomeLayoutChange = { next ->
                                if (next != homeLayout) {
                                    onHomeLayoutChange(next)
                                    showToast("Home layout set to ${next.label}")
                                }
                            },
                            clockFormat = clockFormat,
                            onClockFormatChange = { next ->
                                if (next != clockFormat) {
                                    onClockFormatChange(next)
                                    showToast("Clock set to ${next.label}")
                                }
                            },
                            ambientLevel = ambientLevel,
                            onAmbientLevelChange = { next ->
                                if (next != ambientLevel) {
                                    onAmbientLevelChange(next)
                                    showToast("Ambient artwork set to ${next.label}")
                                }
                            },
                            achievementStatus = achievementStatus,
                            achievementCredentials = achievementCredentials,
                            onAchievementsSignIn = { username, key ->
                                graph.achievements.signIn(username, key)
                                showToast("Checking RetroAchievements…")
                            },
                            onAchievementsSignOut = {
                                graph.achievements.signOut()
                                showToast("Disconnected from RetroAchievements")
                            },
                            onAchievementsRefresh = {
                                graph.achievements.refresh()
                                showToast("Refreshing achievement progress…")
                            },
                            onKillSwitchChange = { enabled ->
                                graph.network.setKillSwitch(enabled)
                                showToast("Kill switch preference saved · not enforceable yet")
                            },
                            onRefreshDevice = {
                                graph.device.refresh()
                                showToast("Refreshing device readings…")
                            },
                            onRefreshSources = {
                                graph.catalog.refresh()
                                graph.emulators.refresh()
                                graph.library.refresh()
                                showToast("Refreshing sources and installed packages…")
                            },
                            onOpenNetwork = {
                                detailGame = null
                                driversOpen = false
                                tab = DeckTab.NETWORK
                            },
                            onOpenDrivers = { driversOpen = true },
                            onOpenEmulators = {
                                detailGame = null
                                driversOpen = false
                                tab = DeckTab.EMULATORS
                            },
                            onReplayOnboarding = { replayOnboarding() },
                            onAction = { showToast(it) },
                            boxArtCached = boxArtCovers.size,
                            boxArtBytes = boxArtBytes,
                            boxArtRunning = boxArtProgress.running,
                            boxArtProgress = when {
                                boxArtProgress.running -> buildString {
                                    append(
                                        "${boxArtProgress.completed} of " +
                                            "${boxArtProgress.total} checked",
                                    )
                                    boxArtProgress.phase?.let {
                                        append(" · ")
                                        append(it)
                                    }
                                }
                                else -> boxArtProgress.message
                            },
                            onFetchMissingBoxArt = { fetchMissingBoxArt() },
                            onClearBoxArtCache = { clearBoxArtCache() },
                            releaseEmulatorsAfterExit = releaseEmulatorsAfterExit,
                            onReleaseEmulatorsChange = { enabled ->
                                graph.sessions.setReleaseAfterExit(enabled)
                                showToast(
                                    if (enabled) {
                                        "Emulators will be released when Astra returns"
                                    } else {
                                        "Emulators stay cached after you return"
                                    },
                                )
                            },
                            lastEmulatorName = lastEmulator?.name,
                            initialAppearance = tab == DeckTab.THEMES,
                            onCloseLastEmulator = {
                                showToast(graph.sessions.closeLastEmulator())
                            },
                            onOpenLastEmulatorSettings = {
                                val packageName = lastEmulator?.packageName
                                if (packageName.isNullOrBlank()) {
                                    showToast("No emulator has been launched from Astra yet")
                                } else {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                        .setData(Uri.fromParts("package", packageName, null))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    val error = runCatching {
                                        context.startActivity(intent)
                                    }.exceptionOrNull()
                                    showToast(
                                        error?.message
                                            ?: "Opened Android app info · use Force stop",
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }

        QuickAccessOverlay(
            visible = quickAccessOpen && !onboardingOpen,
            game = detailGame,
            controller = controller,
            state = quickAccessState,
            activeTab = tab,
            device = device,
            profileName = activeProfile?.name,
            profileLatencyMs = activeProfile?.latencyMs,
            activeDriverName = activeDriver?.name,
            killSwitch = killSwitch,
            onKillSwitchChange = { enabled ->
                graph.network.setKillSwitch(enabled)
                showToast(
                    if (enabled) {
                        "Kill switch preference saved · not enforceable yet"
                    } else {
                        "Kill switch preference off"
                    },
                )
            },
            onClose = { closeQuickAccess() },
            onExitGame = {
                closeQuickAccess()
                detailGame = null
                tab = DeckTab.HOME
                val message = graph.sessions.closeLastEmulator()
                graph.sessions.dismissReport()
                showToast(message)
            },
            onOpenNetwork = {
                closeQuickAccess()
                selectTab(DeckTab.NETWORK)
            },
            onNavigate = { target ->
                closeQuickAccess()
                selectTab(target)
            },
            onAction = { showToast(it) },
        )

        if (onboardingOpen) {
            CompositionLocalProvider(LocalFocusLayer provides FocusLayers.ONBOARDING) {
                OnboardingScreen(
                    step = onboardingStep,
                    controller = controller,
                    device = device,
                    games = games,
                    emulatorCount = installedEmulatorCount,
                    onStepChange = { next ->
                        onboardingStep = next.coerceIn(0, OnboardingStep.entries.lastIndex)
                    },
                    onFinish = { playFirst -> completeOnboarding(playFirst) },
                    onSkip = { completeOnboarding(false) },
                    onOpenDeveloperOptions = { openDeveloperOptions() },
                    onTestVibration = {
                        val ok = runCatching {
                            vibrator?.vibrate(
                                VibrationEffect.createOneShot(
                                    140L,
                                    VibrationEffect.DEFAULT_AMPLITUDE,
                                ),
                            ) != null
                        }.getOrDefault(false)
                        showToast(
                            if (ok) {
                                "Vibration requested"
                            } else {
                                "This device has no usable vibrator"
                            },
                        )
                    },
                    onAction = { showToast(it) },
                )
            }
        }

        AnimatedVisibility(
            visible = toast != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(DeckColors.Surface2)
                    .border(1.dp, DeckColors.StrokeMedium, RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .background(DeckColors.Accent, CircleShape),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = toast.orEmpty(),
                    style = DeckTypography.labelMedium,
                    color = DeckColors.TextPrimary,
                )
            }
        }

        // Shell-only treatment. This canvas runs above Astra's UI and does
        // not reach an emulator's SurfaceView, so emulator video stays unfiltered.
        DisplayFilterOverlay(
            filter = displayFilter,
            modifier = Modifier.fillMaxSize(),
        )

        // Cold-start brand sequence. It runs once per process, consumes input
        // while visible, and fades into the shell. The animation is drawn in
        // Compose; no video, font, or third-party logo asset is bundled.
        AnimatedVisibility(
            visible = bootVisible,
            enter = fadeIn(animationSpec = tween(0)),
            exit = fadeOut(animationSpec = tween(460)),
            modifier = Modifier.fillMaxSize(),
        ) {
            BootAnimation(
                onFinished = { bootVisible = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
