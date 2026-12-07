package com.example.kanjiunlock

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    // Bumped on resume / permission results so permission status re-checks itself.
    private var tick by mutableIntStateOf(0)

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            KanjiTheme {
                Surface { SettingsScreen(tick) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        tick++
        // Make sure the unlock listener is alive if the user has it switched on.
        if (Prefs.isEnabled(this)) UnlockService.start(this)
    }

    private fun openOverlaySettings() {
        startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        )
    }

    @Composable
    private fun SettingsScreen(tick: Int) {
        val ctx = this
        var enabled by remember { mutableStateOf(Prefs.isEnabled(ctx)) }
        var levels by remember { mutableStateOf(Prefs.levels(ctx)) }
        val overlayOk = remember(tick) { Settings.canDrawOverlays(ctx) }
        val notifOk = remember(tick) {
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        }
        var types by remember { mutableStateOf(Prefs.types(ctx)) }
        val counts = remember { WordRepository.all(ctx).groupingBy { it.level to it.type }.eachCount() }
        // Re-read the status a moment after the screen opens, once the service has had time to start.
        var statusTick by remember { mutableIntStateOf(0) }
        LaunchedEffect(tick) {
            delay(800)
            statusTick++
        }
        val running = remember(tick, statusTick) { UnlockService.running }
        val lastEvent = remember(tick, statusTick) { Prefs.lastEvent(ctx) }

        Column(
            Modifier
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Kanji Unlock", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Every time you unlock your phone, you'll be asked to draw a random kanji from the levels you pick below.",
                style = MaterialTheme.typography.bodyMedium,
            )

            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Prompt on unlock", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (enabled) "On" else "Off",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { want ->
                            if (want && !overlayOk) {
                                openOverlaySettings()
                            } else {
                                enabled = want
                                Prefs.setEnabled(ctx, want)
                                if (want) {
                                    UnlockService.start(ctx)
                                    if (!notifOk && Build.VERSION.SDK_INT >= 33) {
                                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    UnlockService.stop(ctx)
                                }
                            }
                        },
                    )
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Status", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Unlock listener: ${if (running) "running" else "not running"}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Last unlock event: ${lastEvent ?: "none yet"}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            if (!overlayOk) {
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Permission needed: \"Display over other apps\". Android requires it for the prompt to open right after you unlock.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(onClick = { openOverlaySettings() }) { Text("Grant permission") }
                    }
                }
            }

            if (!notifOk && Build.VERSION.SDK_INT >= 33) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Optional: allow notifications so you can see the small \"Kanji Unlock is on\" status notification Android requires.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(onClick = {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }) { Text("Allow notifications") }
                    }
                }
            }

            Text("What to practise", style = MaterialTheme.typography.titleLarge)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    for ((code, label) in listOf(
                        WordRepository.VOCAB to "Vocabulary words",
                        WordRepository.KANJI to "Single kanji",
                    )) {
                        val checked = code in types
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Switch(
                                checked = checked,
                                enabled = !(checked && types.size == 1),
                                onCheckedChange = {
                                    val updated = if (checked) types - code else types + code
                                    types = updated
                                    Prefs.setTypes(ctx, updated)
                                },
                            )
                        }
                    }
                }
            }

            Text("JLPT levels", style = MaterialTheme.typography.titleLarge)
            Text(
                "Only N5 is enabled by default. At least one level must stay on.",
                style = MaterialTheme.typography.bodySmall,
            )

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    for (level in listOf(5, 4, 3, 2, 1)) {
                        val checked = level in levels
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("N$level", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${types.sumOf { counts[level to it] ?: 0 }} entries",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Switch(
                                checked = checked,
                                enabled = !(checked && levels.size == 1),
                                onCheckedChange = {
                                    val updated = if (checked) levels - level else levels + level
                                    levels = updated
                                    Prefs.setLevels(ctx, updated)
                                },
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { if (!OverlayPrompt.show(ctx)) PromptActivity.launch(ctx) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Try the prompt now") }

            Spacer(Modifier.height(4.dp))
            Text(
                "Tip: on some phones (Xiaomi, Oppo, Samsung, etc.) you may also need to set battery usage for this app to \"Unrestricted\" and allow pop-ups while running in the background, or the system can stop the unlock listener.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
