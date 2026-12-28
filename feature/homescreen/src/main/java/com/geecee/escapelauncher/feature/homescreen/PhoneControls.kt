package com.geecee.escapelauncher.feature.homescreen

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private const val EXIT_TAPS = 3
private const val TAP_WINDOW_MS = 800L

/**
 * Lock and Exit sit at the bottom of the home screen. Volume and power are in a
 * panel that opens with a right-to-left swipe from the right edge.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneControls(
    accessibilityEnabled: Boolean,
    onLock: () -> Unit,
    onPowerMenu: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var exitTaps by remember { mutableIntStateOf(0) }
    var lastTap by remember { mutableLongStateOf(0L) }

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    fun open(action: String) {
        try {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            toast("Could not open settings")
        }
    }

    fun changeVolume(direction: Int) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        try {
            audio.adjustSuggestedStreamVolume(direction, AudioManager.STREAM_MUSIC, AudioManager.FLAG_SHOW_UI)
        } catch (e: SecurityException) {
            toast("Turn off Do Not Disturb to change this volume")
        }
    }

    fun needsService(action: () -> Unit) {
        if (accessibilityEnabled) {
            action()
        } else {
            toast("Turn on Escape Launcher in Accessibility")
            open(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        }
    }

    var panelOpen by remember { mutableStateOf(false) }
    BackHandler(enabled = panelOpen) { panelOpen = false }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { content() }

            // Bottom row: Lock and Exit stay on the home screen
            FlowRow(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                TextButton(onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        needsService(onLock)
                    } else {
                        toast("Screen lock needs Android 9 or newer")
                    }
                }) { Text("Lock", color = color) }
                TextButton(onClick = {
                    val now = SystemClock.elapsedRealtime()
                    exitTaps = if (now - lastTap <= TAP_WINDOW_MS) exitTaps + 1 else 1
                    lastTap = now
                    if (exitTaps >= EXIT_TAPS) {
                        exitTaps = 0
                        open(Settings.ACTION_HOME_SETTINGS)
                    } else {
                        toast("Tap ${EXIT_TAPS - exitTaps} more to exit")
                    }
                }) { Text("Exit", color = color) }
            }
        }

        if (panelOpen) {
            // Tap or swipe right anywhere outside the buttons to close
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures(onTap = { panelOpen = false }) }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, amount -> if (amount > 0) panelOpen = false }
                    }
            )
        } else {
            // Right edge handle. Swiping left here opens the panel instead of the apps list.
            // Android only lets an app take over 200dp of an edge from the back gesture.
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .width(40.dp)
                    .height(200.dp)
                    .systemGestureExclusion()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, amount -> if (amount < 0) panelOpen = true }
                    }
            )
        }

        AnimatedVisibility(
            visible = panelOpen,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(end = 8.dp)
            ) {
                TextButton(onClick = { changeVolume(AudioManager.ADJUST_RAISE) }) { Text("Vol +", color = color) }
                TextButton(onClick = { changeVolume(AudioManager.ADJUST_LOWER) }) { Text("Vol -", color = color) }
                TextButton(onClick = {
                    panelOpen = false
                    needsService(onPowerMenu)
                }) { Text("Power", color = color) }
            }
        }
    }
}
