package com.astradeck

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.astradeck.data.AppGraph
import com.astradeck.emulation.ControllerInputMonitor
import com.astradeck.ui.AstraApp
import com.astradeck.ui.DeckShortcuts

class MainActivity : ComponentActivity() {
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            AstraApp()
        }
    }

    override fun onResume() {
        super.onResume()
        // The hand-off protocol ends a recorded emulator launch when Astra
        // returns to the front. The repository only targets the package it
        // launched and asks Android to reclaim its background process.
        AppGraph.get(this).sessions.onFrontendResumed()
    }

    override fun onPause() {
        super.onPause()
        // A button released while another activity is in front never reaches
        // this window, so drop held state instead of leaving a key stuck in
        // the Controller Lab readout.
        ControllerInputMonitor.releaseTransient()
    }

    /**
     * LB/RB are handled before Compose so tab switching works even while no
     * Compose node holds focus. The Odin 2 Portal's built-in pad reports them
     * as [KeyEvent.KEYCODE_BUTTON_L1] and [KeyEvent.KEYCODE_BUTTON_R1].
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Every key that reaches the shell feeds the Controller Lab readout.
        ControllerInputMonitor.onKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_BUTTON_L1 -> {
                    DeckShortcuts.cycleTabs(-1)
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_R1 -> {
                    DeckShortcuts.cycleTabs(1)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /** Analog stick, hat and trigger axes feed the Controller Lab readout. */
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        ControllerInputMonitor.onMotionEvent(event)
        return super.dispatchGenericMotionEvent(event)
    }
}
