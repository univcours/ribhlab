package com.ribhlab.rivotalk

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Local UI signal: replay the simple guide from Help without navigation hacks. */
object GuideBridge21 {
    var replayCounter by mutableIntStateOf(0)
        private set

    fun replay() { replayCounter += 1 }
}

/**
 * Three small, translated onboarding steps. Display once per install or after
 * this guide is introduced in an app upgrade. No network/account needed.
 * Never interrupt an active Bluetooth radio session.
 */
@Composable
fun RivoWelcome21(
    activity: ComponentActivity,
    content: @Composable () -> Unit
) {
    val prefs = remember(activity) {
        activity.getSharedPreferences("rivotalk-onboarding", 0)
    }
    var show by remember { mutableStateOf(!prefs.getBoolean("welcome21_completed", false)) }
    var step by remember { mutableIntStateOf(0) }
    val replay = GuideBridge21.replayCounter
    val engine = remember(activity) { SessionHolder.get(activity) }
    val radio by engine.state.collectAsState()

    LaunchedEffect(replay) {
        if (replay > 0) {
            step = 0
            show = true
        }
    }

    fun finish() {
        show = false
        prefs.edit().putBoolean("welcome21_completed", true).apply()
    }

    content()

    if (show && radio.role == "idle") {
        BackHandler { finish() }
        val headings = listOf(
            R.string.welcome21_step1_title,
            R.string.welcome21_step2_title,
            R.string.welcome21_step3_title
        )
        val bodies = listOf(
            R.string.welcome21_step1_body,
            R.string.welcome21_step2_body,
            R.string.welcome21_step3_body
        )
        val icons = listOf(
            Icons.Rounded.Radio,
            Icons.Rounded.BluetoothSearching,
            Icons.Rounded.Mic
        )
        AlertDialog(
            onDismissRequest = { finish() },
            icon = {
                Icon(icons[step], contentDescription = null)
            },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.welcome21_step_count, step + 1, 3),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        stringResource(headings[step]),
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(bodies[step]),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Start
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.welcome21_offline),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (step < 2) step++ else finish()
                }) {
                    Text(stringResource(
                        if (step == 2) R.string.welcome21_start
                        else R.string.welcome21_next
                    ))
                }
            },
            dismissButton = {
                TextButton(onClick = { finish() }) {
                    Text(stringResource(R.string.welcome21_skip))
                }
            }
        )
    }
}
