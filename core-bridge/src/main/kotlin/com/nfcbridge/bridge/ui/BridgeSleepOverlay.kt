package com.nfcbridge.bridge.ui

import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.nfcbridge.ui.components.OledSleepCanvas

internal data class SleepWindowSnapshot(
    val statusBarColor: Int,
    val navigationBarColor: Int,
    val screenBrightness: Float,
    val hadKeepScreenOn: Boolean,
    val hadLayoutInScreen: Boolean,
    val cutoutMode: Int,
    val systemBarsBehavior: Int
)

@Suppress("DEPRECATION")
internal fun applySleepWindowImmersiveState(
    window: Window,
    coverFullScreen: Boolean
): SleepWindowSnapshot {
    val attrs = window.attributes
    val hadKeepScreenOn = (attrs.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
    val hadLayoutInScreen = (attrs.flags and WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN) != 0
    val cutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        attrs.layoutInDisplayCutoutMode
    } else {
        0
    }
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    val saved = SleepWindowSnapshot(
        statusBarColor = window.statusBarColor,
        navigationBarColor = window.navigationBarColor,
        screenBrightness = attrs.screenBrightness,
        hadKeepScreenOn = hadKeepScreenOn,
        hadLayoutInScreen = hadLayoutInScreen,
        cutoutMode = cutoutMode,
        systemBarsBehavior = controller.systemBarsBehavior
    )

    window.statusBarColor = android.graphics.Color.BLACK
    window.navigationBarColor = android.graphics.Color.BLACK
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    if (coverFullScreen) {
        window.addFlags(
            WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        )
    }
    window.attributes = window.attributes.apply {
        screenBrightness = 0.01f
        if (coverFullScreen) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }
    controller.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
    return saved
}

@Suppress("DEPRECATION")
internal fun restoreSleepWindowState(window: Window, saved: SleepWindowSnapshot) {
    window.statusBarColor = saved.statusBarColor
    window.navigationBarColor = saved.navigationBarColor
    if (!saved.hadKeepScreenOn) {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    if (!saved.hadLayoutInScreen) {
        window.clearFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
    }
    window.attributes = window.attributes.apply {
        screenBrightness = saved.screenBrightness
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = saved.cutoutMode
        }
    }
    WindowInsetsControllerCompat(window, window.decorView).apply {
        systemBarsBehavior = saved.systemBarsBehavior
        show(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
internal fun SleepModeDialogOverlay(
    pcName: String,
    pureBlackOled: Boolean,
    onDismissRequest: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window

        DisposableEffect(dialogWindow) {
            if (dialogWindow != null) {
                dialogWindow.setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                dialogWindow.setBackgroundDrawable(ColorDrawable(android.graphics.Color.BLACK))
                dialogWindow.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
                applySleepWindowImmersiveState(dialogWindow, coverFullScreen = true)
            }
            onDispose {}
        }

        OledSleepCanvas(
            onDismissRequest = onDismissRequest,
            pcName = pcName,
            pureBlackOled = pureBlackOled
        )
    }
}
