package com.astradeck.emulation

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.astradeck.data.AppGraph
import com.astradeck.model.Game
import com.astradeck.model.formatBytes
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.locks.LockSupport
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

private val OVERLAY_SCRIM = Color.argb(242, 10, 14, 20)
private val PANEL_BG = Color.rgb(17, 24, 35)
private val SURFACE = Color.rgb(22, 32, 45)
private val SURFACE_FOCUS = Color.rgb(30, 42, 58)
private val ACCENT = Color.rgb(76, 194, 255)
private val TEXT_PRIMARY = Color.rgb(242, 246, 252)
private val TEXT_SECONDARY = Color.rgb(167, 179, 198)
private val TEXT_TERTIARY = Color.rgb(107, 119, 138)
private val DANGER = Color.rgb(255, 107, 107)
private val STROKE = Color.argb(36, 255, 255, 255)
private val STROKE_STRONG = Color.argb(74, 255, 255, 255)

/**
 * In-process libretro player. No external emulator activity, no RetroArch core
 * mapping: the bundled core renders into this activity's surface and AAudio
 * plays its output directly.
 *
 * Back opens an in-game menu instead of closing the ROM: Resume, a per-core
 * controller mapping panel, and Exit session. The render loop and audio pause
 * while the menu is visible.
 */
class EmbeddedPlayerActivity : Activity() {

    private enum class OverlayMode { HIDDEN, MENU, SAVES, SLOT, CONFIRM_DELETE, MAPPING, EXIT }

    private class FocusTarget(
        val view: View,
        val danger: Boolean,
        val onConfirm: () -> Unit,
    )

    private var session: EmbeddedSession? = null
    private var playerSurface: PlayerSurface? = null
    private var loop: RenderLoop? = null
    private var errorView: TextView? = null
    private var playStartedAtMs = 0L
    private var playGameId: String? = null
    private var playRecorded = false
    private var fatalError = false
    private var skipPauseStateSave = false
    private var resumedFromState = false

    private var overlay: FrameLayout? = null
    private var overlayMode = OverlayMode.HIDDEN
    private val focusTargets = mutableListOf<FocusTarget>()
    private var focusIndex = 0
    private var focusColumns = 1
    private var captureAction: Int? = null
    private var captureValue: TextView? = null
    private var swallowKeyUp = -1
    private val hatDpad = DpadHatBridge()

    private var mapping: MutableMap<Int, Int> = mutableMapOf()
    private var activeSlot: Int = SaveStateStore.AUTO_SLOT
    private var coreId = ""
    private var coreName = ""
    private var gameTitle = ""
    private var backCallback: OnBackInvokedCallback? = null
    private var lastBackAtMs = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val requestedCoreId = intent.getStringExtra(EXTRA_CORE_ID)
        val bundled = EmbeddedCoreCatalog.byId(requestedCoreId)
        val overridePath = intent.getStringExtra(EXTRA_CORE_LIBRARY_PATH)
        val core = when {
            bundled != null -> bundled.copy(
                libraryPathOverride = overridePath ?: bundled.libraryPathOverride,
            )
            requestedCoreId != null && !overridePath.isNullOrBlank() -> EmbeddedCore(
                id = requestedCoreId,
                name = intent.getStringExtra(EXTRA_CORE_NAME) ?: requestedCoreId,
                platforms = emptySet(),
                libraryFileName = File(overridePath).name,
                license = "",
                sourceUrl = "",
                libraryPathOverride = overridePath,
            )
            else -> null
        }
        val romUri = intent.getStringExtra(EXTRA_ROM_URI)
        val romTreeUri = intent.getStringExtra(EXTRA_ROM_TREE_URI)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Embedded game" }
        val gameId = intent.getStringExtra(EXTRA_GAME_ID).orEmpty().ifBlank { romUri.orEmpty() }
        if (core == null || romUri.isNullOrBlank()) {
            finish()
            return
        }
        coreId = core.id
        coreName = core.name
        gameTitle = title
        mapping = ControllerMappingStore.load(this, core.id)

        val newSession = EmbeddedSession(
            this,
            core,
            gameId,
            title,
            romUri,
            romTreeUri,
            ControllerMappingStore.stickDeadzone(this),
        )
        session = newSession
        if (newSession.error == null) {
            playStartedAtMs = System.currentTimeMillis()
            playGameId = gameId
            resumedFromState = newSession.restoreAutoState()
        }

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val surfaceView = PlayerSurface(this)
        playerSurface = surfaceView
        surfaceView.onSurfaceReady = { holder -> startLoop(holder) }
        surfaceView.onSurfaceGone = { stopLoop() }
        root.addView(
            surfaceView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val errors = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 17f
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            setPadding(48, 48, 48, 48)
            visibility = View.GONE
        }
        errorView = errors
        root.addView(
            errors,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val scene = buildOverlay()
        overlay = scene
        root.addView(
            scene,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        setContentView(root)
        hideSystemBars()
        registerBackCallback()
        if (resumedFromState) {
            Toast.makeText(this, "Resumed from your last state", Toast.LENGTH_SHORT).show()
        }

        newSession.error?.let { message ->
            errors.text = "$message\n\nBack exits"
            errors.visibility = View.VISIBLE
        }
        if (newSession.error == null && surfaceView.holder.surface.isValid) {
            startLoop(surfaceView.holder)
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        if (overlayMode == OverlayMode.HIDDEN) session?.resumeAudio()
        val holder = playerSurface?.holder
        if (session?.error == null && holder?.surface?.isValid == true) startLoop(holder)
    }

    override fun onPause() {
        stopLoop()
        session?.pauseAudio()
        session?.save()
        hatDpad.reset()
        if (!skipPauseStateSave && !fatalError && session?.error == null) {
            session?.saveState(SaveStateStore.AUTO_SLOT)
        }
        super.onPause()
    }

    override fun onDestroy() {
        stopLoop()
        unregisterBackCallback()
        if (!isChangingConfigurations) recordPlaytime()
        session?.close()
        session = null
        super.onDestroy()
    }

    /**
     * The embedded core owns the whole session, so elapsed wall time is the
     * most accurate figure Astra can obtain. Failed loads are not counted.
     */
    private fun recordPlaytime() {
        if (playRecorded) return
        playRecorded = true
        val gameId = playGameId ?: return
        val elapsed = System.currentTimeMillis() - playStartedAtMs
        if (elapsed <= 0L) return
        runCatching {
            val graph = AppGraph.get(this)
            graph.playStats.record(gameId, elapsed)
            graph.achievements.refresh()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        requestBack()
    }

    private fun registerBackCallback() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val callback = OnBackInvokedCallback { requestBack() }
        onBackInvokedDispatcher.registerOnBackInvokedCallback(
            OnBackInvokedDispatcher.PRIORITY_DEFAULT,
            callback,
        )
        backCallback = callback
    }

    private fun unregisterBackCallback() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        backCallback?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
        backCallback = null
    }

    /**
     * One entry point for Back no matter whether it arrives as a key event, an
     * onBackPressed() call, or the API 33+ back callback. The short guard stops
     * two of those paths from acting twice on a single press.
     */
    private fun requestBack() {
        val now = SystemClock.uptimeMillis()
        if (now - lastBackAtMs < 300L) return
        lastBackAtMs = now
        if (captureAction != null) {
            cancelCapture()
            return
        }
        if (overlayMode != OverlayMode.HIDDEN) {
            handleOverlayBack()
            return
        }
        val active = session
        if (active == null || active.error != null || fatalError) {
            finish()
        } else {
            openPauseMenu()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP && event.keyCode == swallowKeyUp) {
            swallowKeyUp = -1
            return true
        }
        if (overlayMode != OverlayMode.HIDDEN) {
            if (handleOverlayKey(event)) return true
            return super.dispatchKeyEvent(event)
        }
        if (event.keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
            // Never let the guide button hand the game to another activity.
            return true
        }
        val active = session ?: return super.dispatchKeyEvent(event)
        val button = mapping[event.keyCode] ?: return super.dispatchKeyEvent(event)
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount == 0) active.press(button, true)
                return true
            }
            KeyEvent.ACTION_UP -> {
                active.press(button, false)
                return true
            }
        }
        return true
    }

    /**
     * While a game is running, hat axes are merged into the left stick, the
     * same way Android pads without native D-pad keys report them. While an
     * overlay is visible the render surface is paused, so the same hat motion
     * is bridged into D-pad key events: overlay focus, remap capture and the
     * pause menu then behave exactly as they do with a key-reporting D-pad.
     */
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (overlayMode != OverlayMode.HIDDEN) {
            hatDpad.onMotionEvent(event) { key -> dispatchKeyEvent(key) }
            return true
        }
        val joystick = event.source and InputDevice.SOURCE_JOYSTICK ==
            InputDevice.SOURCE_JOYSTICK
        if (!joystick) return super.dispatchGenericMotionEvent(event)
        val active = session ?: return super.dispatchGenericMotionEvent(event)
        val stickX = event.getAxisValue(MotionEvent.AXIS_X)
        val stickY = event.getAxisValue(MotionEvent.AXIS_Y)
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val x = if (abs(hatX) > abs(stickX)) hatX else stickX
        val y = if (abs(hatY) > abs(stickY)) hatY else stickY
        active.setStick(x, y)
        active.setRightStick(
            event.getAxisValue(MotionEvent.AXIS_RX),
            event.getAxisValue(MotionEvent.AXIS_RY),
        )
        return true
    }

    private fun openPauseMenu() {
        val active = session ?: return
        if (active.error != null || fatalError) return
        hatDpad.reset()
        active.releaseAll()
        loop?.setPaused(true)
        active.pauseAudio()
        showMenuPanel()
    }

    private fun exitSession() {
        hatDpad.reset()
        overlayMode = OverlayMode.HIDDEN
        overlay?.apply {
            visibility = View.GONE
            removeAllViews()
        }
        captureAction = null
        captureValue = null
        skipPauseStateSave = true
        stopLoop()
        recordPlaytime()
        session?.save()
        session?.saveState(SaveStateStore.AUTO_SLOT)
        finish()
    }

    // ---------------------------------------------------------------------
    // Overlay panels
    // ---------------------------------------------------------------------

    private fun buildOverlay(): FrameLayout = FrameLayout(this).apply {
        setBackgroundColor(OVERLAY_SCRIM)
        visibility = View.GONE
        isClickable = true
        setOnClickListener { }
    }

    private fun showMenuPanel() {
        overlayMode = OverlayMode.MENU
        captureAction = null
        captureValue = null
        focusTargets.clear()

        val panel = newPanel()
        addHeader(panel, "PAUSED", gameTitle, coreName)
        addMenuButton(panel, "Resume", false) { closeOverlay() }
        addMenuButton(panel, "Save states", false) { showSaveStatesPanel(0) }
        addMenuButton(panel, "Controller mapping", false) { showMappingPanel(0) }
        addMenuButton(panel, "Restart from beginning", false) { restartFromBeginning() }
        addMenuButton(panel, "Exit session", true) { showExitPanel() }
        addHint(panel, "A select  ·  B or Back resume")
        showPanel(panel, columns = 1, startFocus = 0)
    }

    // ---------------------------------------------------------------------
    // Save-state timeline
    // ---------------------------------------------------------------------

    private fun savedGameId(): String = playGameId.orEmpty()

    private fun coreLabel(id: String): String = when {
        id.isBlank() -> "Unknown core"
        id == coreId -> coreName
        else -> EmbeddedCoreCatalog.byId(id)?.name ?: id
    }

    private fun slotSummary(info: SaveStateStore.Info): String = buildString {
        append("Saved ")
        append(SaveStateStore.absoluteTime(info.savedAtMs))
        append("  ·  ")
        append(formatBytes(info.sizeBytes))
        append("  ·  ")
        append(coreLabel(info.coreId))
    }

    private fun addSlotRow(
        panel: LinearLayout,
        slot: Int,
        info: SaveStateStore.Info?,
        onConfirm: () -> Unit,
    ) {
        val available = info != null
        val wrongCore = info != null &&
            info.coreId.isNotBlank() &&
            info.coreId != coreId
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = rounded(SURFACE, STROKE, 12)
            isClickable = true
            setOnClickListener { onConfirm() }
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val name = textView(
            SaveStateStore.slotName(slot).uppercase(),
            12f,
            if (available) ACCENT else TEXT_TERTIARY,
            medium = true,
        ).apply { letterSpacing = 0.12f }
        val status = textView(
            when {
                wrongCore -> "DIFFERENT CORE"
                available -> "READY"
                else -> "EMPTY"
            },
            11f,
            when {
                wrongCore -> DANGER
                available -> TEXT_SECONDARY
                else -> TEXT_TERTIARY
            },
            medium = true,
        )
        top.addView(
            name,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        top.addView(
            status,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        row.addView(
            top,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        val detail = textView(
            if (info != null) slotSummary(info) else "No state saved in this slot yet",
            13f,
            if (wrongCore) DANGER else if (available) TEXT_SECONDARY else TEXT_TERTIARY,
        ).apply {
            setPadding(0, dp(5), 0, 0)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        row.addView(
            detail,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        panel.addView(
            row,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8) },
        )
        focusTargets += FocusTarget(row, false, onConfirm)
    }

    private fun showSaveStatesPanel(startFocus: Int) {
        overlayMode = OverlayMode.SAVES
        activeSlot = SaveStateStore.AUTO_SLOT
        captureAction = null
        captureValue = null
        focusTargets.clear()

        val gameId = savedGameId()
        val slots = SaveStateStore.slots(this, gameId)
        val panel = newPanel()
        addHeader(
            panel,
            "SAVE STATES",
            "Save state timeline",
            "$gameTitle  ·  $coreName  ·  app-private storage",
        )
        slots.forEachIndexed { slot, info ->
            addSlotRow(panel, slot, info) { showSlotPanel(slot) }
        }
        addHint(panel, "Automatic resume point plus four manual slots  ·  A opens actions  ·  B back")
        showPanel(panel, columns = 1, startFocus = startFocus)
    }

    private fun showSlotPanel(slot: Int) {
        val safeSlot = slot.coerceIn(0, SaveStateStore.SLOT_COUNT - 1)
        activeSlot = safeSlot
        overlayMode = OverlayMode.SLOT
        captureAction = null
        captureValue = null
        focusTargets.clear()

        val info = SaveStateStore.info(this, savedGameId(), safeSlot)
        val slotName = SaveStateStore.slotName(safeSlot)
        val panel = newPanel()
        addHeader(
            panel,
            slotName.uppercase(),
            slotName,
            when {
                info == null -> "Empty slot  ·  save the current game here"
                info.coreId.isNotBlank() && info.coreId != coreId ->
                    "${slotSummary(info)}  ·  saved with a different core"
                else -> slotSummary(info)
            },
        )
        val wrongCore = info != null && info.coreId.isNotBlank() && info.coreId != coreId
        if (info != null) {
            addMenuButton(
                panel,
                if (wrongCore) "Load unavailable · different core" else "Load state",
                false,
            ) { loadStateFromSlot(safeSlot) }
        }
        val saveLabel = when {
            safeSlot == SaveStateStore.AUTO_SLOT && info != null -> "Update resume point"
            info != null -> "Overwrite $slotName"
            else -> "Save to $slotName"
        }
        addMenuButton(panel, saveLabel, false) { saveStateFromSlot(safeSlot) }
        if (info != null) {
            addMenuButton(panel, "Delete state", true) { showDeleteStatePanel(safeSlot) }
        }
        addMenuButton(panel, "Back to timeline", false) { showSaveStatesPanel(safeSlot) }
        addHint(panel, "Saving captures the exact point that is running now")
        showPanel(panel, columns = 1, startFocus = 0)
    }

    private fun showDeleteStatePanel(slot: Int) {
        val safeSlot = slot.coerceIn(0, SaveStateStore.SLOT_COUNT - 1)
        activeSlot = safeSlot
        overlayMode = OverlayMode.CONFIRM_DELETE
        captureAction = null
        captureValue = null
        focusTargets.clear()

        val slotName = SaveStateStore.slotName(safeSlot)
        val info = SaveStateStore.info(this, savedGameId(), safeSlot)
        val panel = newPanel()
        addHeader(
            panel,
            "DELETE STATE",
            "Delete $slotName?",
            info?.let { slotSummary(it) } ?: "This slot is already empty",
        )
        panel.addView(
            textView(
                "Only the app-private save-state file is removed. In-game saves " +
                    "and save RAM are not touched. This cannot be undone.",
                13f,
                TEXT_SECONDARY,
            ).apply { setLineSpacing(dp(3).toFloat(), 1f) },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(4) },
        )
        addMenuButton(panel, "Keep state", false) { showSlotPanel(safeSlot) }
        addMenuButton(panel, "Delete $slotName", true) {
            val active = session
            if (active != null) {
                active.clearState(safeSlot)
            } else {
                SaveStateStore.deleteSlot(this, savedGameId(), safeSlot)
            }
            Toast.makeText(this, "$slotName deleted", Toast.LENGTH_SHORT).show()
            showSaveStatesPanel(safeSlot)
        }
        addHint(panel, "A select  ·  B back")
        showPanel(panel, columns = 1, startFocus = 0)
    }

    private fun saveStateFromSlot(slot: Int) {
        val active = session ?: return
        val slotName = SaveStateStore.slotName(slot)
        val saved = active.saveState(slot)
        Toast.makeText(
            this,
            if (saved) "$slotName saved" else "This core could not save a state",
            Toast.LENGTH_SHORT,
        ).show()
        showSlotPanel(slot)
    }

    private fun loadStateFromSlot(slot: Int) {
        val active = session ?: return
        val info = SaveStateStore.info(this, savedGameId(), slot)
        if (info == null) {
            Toast.makeText(
                this,
                "${SaveStateStore.slotName(slot)} is empty",
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        if (info.coreId.isNotBlank() && info.coreId != coreId) {
            Toast.makeText(
                this,
                "Saved with ${coreLabel(info.coreId)} · this session uses $coreName",
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        if (active.loadState(slot)) {
            Toast.makeText(
                this,
                "Loaded ${SaveStateStore.slotName(slot).lowercase()}",
                Toast.LENGTH_SHORT,
            ).show()
            closeOverlay()
        } else {
            Toast.makeText(
                this,
                "That saved state could not be loaded",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun restartFromBeginning() {
        val active = session ?: return
        active.reset()
        // Drop the pre-restart resume point right away so a crash or process
        // death after the reset cannot bring the old state back. The next
        // pause, background, or exit writes a fresh slot 0 for this run.
        active.clearState(SaveStateStore.AUTO_SLOT)
        Toast.makeText(this, "Restarted from the beginning", Toast.LENGTH_SHORT).show()
        closeOverlay()
    }

    private fun showMappingPanel(startFocus: Int) {
        overlayMode = OverlayMode.MAPPING
        captureAction = null
        captureValue = null
        focusTargets.clear()

        val panel = newPanel()
        addHeader(panel, "CONTROLS", "Controller mapping", "$coreName  ·  saved for this core")
        panel.addView(
            textView(
                mappingHint(),
                12f,
                TEXT_SECONDARY,
            ).apply { setLineSpacing(dp(2).toFloat(), 1f) },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(10) },
        )

        ControllerMappingStore.actionsFor(coreId).chunked(2).forEachIndexed { index, pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            pair.forEachIndexed { slot, action ->
                val cell = mappingCell(action)
                val params = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f,
                )
                if (slot == 0) params.marginEnd = dp(4) else params.marginStart = dp(4)
                if (index > 0) params.topMargin = dp(6)
                row.addView(cell, params)
            }
            if (pair.size == 1) {
                row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            }
            panel.addView(
                row,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
        }

        panel.addView(View(this), LinearLayout.LayoutParams(1, dp(14)))

        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        addInlineButton(actionsRow, "Reset defaults", true, 0, dp(4)) {
            mapping = ControllerMappingStore.reset(this, coreId)
            showMappingPanel(0)
        }
        addInlineButton(actionsRow, "Done", false, dp(4), 0) { showMenuPanel() }
        panel.addView(
            actionsRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        addHint(panel, "Changes save as soon as you bind a button")
        showPanel(panel, columns = 2, startFocus = startFocus)
    }

    private fun mappingHint(): String = when {
        ControllerMappingStore.isPlayStation(coreId) ->
            "Tap a row, then press the button to bind. This core uses a " +
                "DualShock pad, so the sticks, L2/R2 and L3/R3 are analog-capable. " +
                "The guide button stays Quick Access."
        ControllerMappingStore.isGenesis(coreId) ->
            "Tap a row, then press the button to bind. BlastEm runs both ports as " +
                "6-button pads; Z and C sit on the shoulders by default. " +
                "The guide button stays Quick Access."
        else ->
            "Tap a row, then press the button to bind. Menu keys stay fixed."
    }

    private fun showExitPanel() {
        overlayMode = OverlayMode.EXIT
        captureAction = null
        captureValue = null
        focusTargets.clear()

        val panel = newPanel()
        addHeader(panel, "EXIT SESSION", "Close this game?", coreName)
        panel.addView(
            textView(
                "SRAM, your automatic resume point, and in-game saves are written " +
                    "before the core shuts down. Your playtime and achievements are kept " +
                    "in the library.",
                13f,
                TEXT_SECONDARY,
            ).apply { setLineSpacing(dp(3).toFloat(), 1f) },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(4) },
        )
        addMenuButton(panel, "Cancel", false) { showMenuPanel() }
        addMenuButton(panel, "Exit session", true) { exitSession() }
        addHint(panel, "Back returns to the game")
        showPanel(panel, columns = 1, startFocus = 0)
    }

    private fun showPanel(panel: View, columns: Int, startFocus: Int) {
        focusColumns = columns
        focusIndex = startFocus.coerceIn(0, maxOf(0, focusTargets.lastIndex))

        val scrim = overlay ?: return
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(dp(18), dp(16), dp(18), dp(16))
            isClickable = true
            setOnClickListener { }
        }
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(
                panel,
                LinearLayout.LayoutParams(
                    panelWidth(),
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        scroll.addView(
            wrapper,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        scrim.removeAllViews()
        scrim.addView(
            scroll,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        scrim.visibility = View.VISIBLE
        updateFocus()
    }

    private fun closeOverlay() {
        hatDpad.reset()
        overlayMode = OverlayMode.HIDDEN
        captureAction = null
        captureValue = null
        swallowKeyUp = -1
        focusTargets.clear()
        overlay?.apply {
            visibility = View.GONE
            removeAllViews()
        }
        session?.releaseAll()
        session?.resumeAudio()
        loop?.setPaused(false)
    }

    // ---------------------------------------------------------------------
    // Overlay input
    // ---------------------------------------------------------------------

    private fun handleOverlayKey(event: KeyEvent): Boolean {
        val capturing = captureAction
        if (capturing != null) return captureKey(event, capturing)
        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_B -> {
                if (event.action == KeyEvent.ACTION_UP) requestBack()
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (event.action == KeyEvent.ACTION_DOWN) moveFocus(-focusColumns)
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (event.action == KeyEvent.ACTION_DOWN) moveFocus(focusColumns)
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (event.action == KeyEvent.ACTION_DOWN && focusColumns > 1) moveFocus(-1)
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (event.action == KeyEvent.ACTION_DOWN && focusColumns > 1) moveFocus(1)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_SPACE,
            -> {
                if (event.action == KeyEvent.ACTION_UP) confirmFocus()
                return true
            }
        }
        return false
    }

    private fun handleOverlayBack() {
        when (overlayMode) {
            OverlayMode.MENU -> closeOverlay()
            OverlayMode.SAVES -> showMenuPanel()
            OverlayMode.SLOT -> showSaveStatesPanel(activeSlot)
            OverlayMode.CONFIRM_DELETE -> showSlotPanel(activeSlot)
            OverlayMode.MAPPING, OverlayMode.EXIT -> showMenuPanel()
            OverlayMode.HIDDEN -> Unit
        }
    }

    private fun captureKey(event: KeyEvent, action: Int): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) return false
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) return true
        val keyCode = event.keyCode
        if (!ControllerMappingStore.isBindableKey(keyCode)) return super.dispatchKeyEvent(event)

        val oldKey = mapping.entries.firstOrNull { it.value == action }?.key
        if (oldKey != null && oldKey != keyCode) mapping.remove(oldKey)
        mapping[keyCode] = action
        ControllerMappingStore.save(this, coreId, mapping)
        swallowKeyUp = keyCode
        captureAction = null
        captureValue = null

        val index = ControllerMappingStore.actionsFor(coreId).indexOfFirst { it.id == action }
        showMappingPanel(index.coerceAtLeast(0))
        return true
    }

    private fun moveFocus(delta: Int) {
        if (focusTargets.isEmpty()) return
        val next = (focusIndex + delta).coerceIn(0, focusTargets.lastIndex)
        if (next == focusIndex) return
        focusIndex = next
        updateFocus()
    }

    private fun confirmFocus() {
        focusTargets.getOrNull(focusIndex)?.onConfirm?.invoke()
    }

    private fun updateFocus() {
        if (focusTargets.isEmpty()) return
        focusIndex = focusIndex.coerceIn(0, focusTargets.lastIndex)
        focusTargets.forEachIndexed { index, target ->
            val focused = index == focusIndex
            target.view.background = rounded(
                if (focused) SURFACE_FOCUS else SURFACE,
                when {
                    focused && target.danger -> DANGER
                    focused -> ACCENT
                    else -> STROKE
                },
                12,
            )
        }
        val focusedView = focusTargets[focusIndex].view
        focusedView.post {
            focusedView.requestRectangleOnScreen(
                Rect(0, 0, focusedView.width, focusedView.height),
                true,
            )
        }
    }

    // ---------------------------------------------------------------------
    // Overlay views
    // ---------------------------------------------------------------------

    private fun newPanel(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(26), dp(22), dp(26), dp(22))
        background = rounded(PANEL_BG, STROKE_STRONG, 22)
        isClickable = true
        setOnClickListener { }
    }

    private fun addHeader(
        panel: LinearLayout,
        kicker: String,
        title: String,
        subtitle: String?,
    ) {
        panel.addView(
            textView(kicker, 11f, ACCENT, medium = true).apply {
                letterSpacing = 0.18f
            },
        )
        panel.addView(
            textView(title, 26f, TEXT_PRIMARY, medium = true).apply {
                setPadding(0, dp(6), 0, 0)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            },
        )
        if (!subtitle.isNullOrBlank()) {
            panel.addView(
                textView(subtitle, 13f, TEXT_SECONDARY).apply {
                    setPadding(0, dp(4), 0, 0)
                },
            )
        }
        panel.addView(View(this), LinearLayout.LayoutParams(1, dp(18)))
    }

    private fun addMenuButton(
        panel: LinearLayout,
        label: String,
        danger: Boolean,
        onConfirm: () -> Unit,
    ) {
        val button = textView(
            label,
            16f,
            if (danger) DANGER else TEXT_PRIMARY,
            medium = true,
        ).apply {
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(13), dp(18), dp(13))
            background = rounded(SURFACE, STROKE, 12)
            isClickable = true
            setOnClickListener { onConfirm() }
        }
        panel.addView(
            button,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8) },
        )
        focusTargets += FocusTarget(button, danger, onConfirm)
    }

    private fun addInlineButton(
        row: LinearLayout,
        label: String,
        danger: Boolean,
        marginStart: Int,
        marginEnd: Int,
        onConfirm: () -> Unit,
    ) {
        val button = textView(
            label,
            14f,
            if (danger) DANGER else TEXT_PRIMARY,
            medium = true,
        ).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = rounded(SURFACE, STROKE, 12)
            isClickable = true
            setOnClickListener { onConfirm() }
        }
        val params = LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            1f,
        ).apply {
            this.marginStart = marginStart
            this.marginEnd = marginEnd
        }
        row.addView(button, params)
        focusTargets += FocusTarget(button, danger, onConfirm)
    }

    private fun mappingCell(action: ControllerMappingStore.Action): View {
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = rounded(SURFACE, STROKE, 12)
            isClickable = true
        }
        val name = textView(action.label, 13f, TEXT_SECONDARY)
        val value = textView(boundLabel(action.id), 13f, TEXT_PRIMARY, medium = true).apply {
            gravity = Gravity.END
            setPadding(dp(8), 0, 0, 0)
        }
        cell.addView(
            name,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        cell.addView(
            value,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        cell.setOnClickListener { beginCapture(action.id, value) }
        focusTargets += FocusTarget(cell, false) { beginCapture(action.id, value) }
        return cell
    }

    private fun beginCapture(action: Int, value: TextView) {
        val previous = captureAction
        if (previous != null && previous != action) {
            captureValue?.apply {
                text = boundLabel(previous)
                setTextColor(TEXT_PRIMARY)
            }
        }
        captureAction = action
        captureValue = value
        value.text = "Press a button…"
        value.setTextColor(ACCENT)
        val index = ControllerMappingStore.actionsFor(coreId).indexOfFirst { it.id == action }
        if (index >= 0) focusIndex = index
        updateFocus()
    }

    private fun cancelCapture() {
        val action = captureAction ?: return
        captureValue?.apply {
            text = boundLabel(action)
            setTextColor(TEXT_PRIMARY)
        }
        captureAction = null
        captureValue = null
        updateFocus()
    }

    private fun boundLabel(action: Int): String {
        val key = ControllerMappingStore.boundKey(mapping, action)
        return if (key == null) "Unbound" else ControllerMappingStore.keyLabel(key)
    }

    private fun addHint(panel: LinearLayout, text: String) {
        panel.addView(
            textView(text, 11f, TEXT_TERTIARY).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(14), 0, 0)
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
    }

    private fun textView(
        text: String,
        size: Float,
        color: Int,
        medium: Boolean = false,
    ): TextView = TextView(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(color)
        if (medium) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun rounded(fill: Int, stroke: Int, radiusDp: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(fill)
            setStroke(maxOf(1, dp(1)), stroke)
        }

    private fun panelWidth(): Int {
        val screen = resources.displayMetrics.widthPixels
        return min(dp(620), screen - dp(56)).coerceAtLeast(dp(320))
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()

    // ---------------------------------------------------------------------
    // Rendering
    // ---------------------------------------------------------------------

    private fun startLoop(holder: SurfaceHolder) {
        val active = session ?: return
        if (active.error != null || loop != null) return
        val newLoop = RenderLoop(active, holder) { message ->
            runOnUiThread { showFatal(message) }
        }
        if (overlayMode != OverlayMode.HIDDEN) newLoop.setPaused(true)
        loop = newLoop.also { it.start() }
    }

    private fun stopLoop() {
        val current = loop ?: return
        loop = null
        current.stopLoop()
        current.join(900)
    }

    private fun showFatal(message: String) {
        fatalError = true
        stopLoop()
        errorView?.let {
            it.text = "$message\n\nBack exits"
            it.visibility = View.VISIBLE
        }
    }

    @Suppress("DEPRECATION")
    private fun hideSystemBars() {
        window.setDecorFitsSystemWindows(false)
        val controller = window.insetsController ?: return
        controller.hide(WindowInsets.Type.systemBars())
        controller.systemBarsBehavior =
            android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private class PlayerSurface(context: Context) : SurfaceView(context), SurfaceHolder.Callback {
        var onSurfaceReady: ((SurfaceHolder) -> Unit)? = null
        var onSurfaceGone: (() -> Unit)? = null

        init {
            holder.addCallback(this)
        }

        override fun surfaceCreated(holder: SurfaceHolder) {
            onSurfaceReady?.invoke(holder)
        }

        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            onSurfaceReady?.invoke(holder)
        }

        override fun surfaceDestroyed(holder: SurfaceHolder) {
            onSurfaceGone?.invoke()
        }
    }

    private class RenderLoop(
        private val session: EmbeddedSession,
        private val holder: SurfaceHolder,
        private val onFatal: (String) -> Unit,
    ) : Thread("Astra-Libretro") {

        @Volatile
        private var running = true

        @Volatile
        private var paused = false

        private val frameBytes = ByteBuffer.allocateDirect(MAX_WIDTH * MAX_HEIGHT * 4)
        private val paint = Paint().apply {
            isFilterBitmap = true
            isAntiAlias = false
        }

        fun stopLoop() {
            running = false
            interrupt()
        }

        fun setPaused(value: Boolean) {
            paused = value
        }

        override fun run() {
            val fps = session.fps.takeIf { it in 20f..120f } ?: 60f
            val frameNanos = (1_000_000_000.0 / fps).toLong().coerceIn(8_000_000L, 40_000_000L)
            var nextFrame = System.nanoTime()
            var bitmap: Bitmap? = null
            var width = 0
            var height = 0
            try {
                while (running) {
                    if (paused) {
                        nextFrame = System.nanoTime()
                        LockSupport.parkNanos(16_000_000L)
                        continue
                    }
                    session.pushInput()
                    val packed = session.render(frameBytes)
                    if (packed != 0) {
                        val frameWidth = (packed ushr 16) and 0xFFFF
                        val frameHeight = packed and 0xFFFF
                        if (frameWidth in 1..MAX_WIDTH && frameHeight in 1..MAX_HEIGHT) {
                            if (bitmap == null || width != frameWidth || height != frameHeight) {
                                bitmap?.recycle()
                                bitmap = Bitmap.createBitmap(
                                    frameWidth,
                                    frameHeight,
                                    Bitmap.Config.ARGB_8888,
                                )
                                width = frameWidth
                                height = frameHeight
                            }
                            frameBytes.rewind()
                            bitmap.copyPixelsFromBuffer(frameBytes)
                            present(bitmap)
                        }
                    }
                    nextFrame += frameNanos
                    val wait = nextFrame - System.nanoTime()
                    if (wait > 0L) {
                        LockSupport.parkNanos(wait)
                    } else if (-wait > frameNanos * 3) {
                        nextFrame = System.nanoTime()
                    }
                }
            } catch (error: Throwable) {
                if (running) onFatal(error.message ?: "The core stopped unexpectedly")
            } finally {
                bitmap?.recycle()
            }
        }

        private fun present(bitmap: Bitmap) {
            val canvas = holder.lockCanvas() ?: return
            try {
                canvas.drawColor(Color.BLACK)
                val scale = min(
                    canvas.width.toFloat() / bitmap.width,
                    canvas.height.toFloat() / bitmap.height,
                )
                val drawWidth = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
                val drawHeight = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
                val left = (canvas.width - drawWidth) / 2
                val top = (canvas.height - drawHeight) / 2
                canvas.drawBitmap(
                    bitmap,
                    null,
                    Rect(left, top, left + drawWidth, top + drawHeight),
                    paint,
                )
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }
    }

    companion object {
        private const val EXTRA_ROM_URI = "embedded_rom_uri"
        private const val EXTRA_ROM_TREE_URI = "embedded_rom_tree_uri"
        private const val EXTRA_TITLE = "embedded_title"
        private const val EXTRA_GAME_ID = "embedded_game_id"
        private const val EXTRA_CORE_ID = "embedded_core_id"
        private const val EXTRA_CORE_LIBRARY_PATH = "embedded_core_library_path"
        private const val EXTRA_CORE_NAME = "embedded_core_name"
        private const val MAX_WIDTH = 2048
        private const val MAX_HEIGHT = 1024

        fun start(context: Context, game: Game, core: EmbeddedCore): String? {
            val rom = game.romUri ?: return "This game has no ROM file"
            val intent = Intent(context, EmbeddedPlayerActivity::class.java).apply {
                putExtra(EXTRA_ROM_URI, rom)
                putExtra(EXTRA_ROM_TREE_URI, game.romTreeUri)
                putExtra(EXTRA_TITLE, game.title)
                putExtra(EXTRA_GAME_ID, game.id)
                putExtra(EXTRA_CORE_ID, core.id)
                putExtra(EXTRA_CORE_LIBRARY_PATH, core.libraryPathOverride)
                putExtra(EXTRA_CORE_NAME, core.name)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(intent)
                null
            } catch (error: Exception) {
                error.message ?: "Could not open the embedded player"
            }
        }
    }
}
