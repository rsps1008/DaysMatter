package com.rsps1008.daysmatter

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.core.content.ContextCompat
import androidx.core.app.ActivityCompat
import com.rsps1008.daysmatter.ui.DayMatterApp
import com.rsps1008.daysmatter.ui.DayMatterTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rsps1008.daysmatter.data.DayMatterRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.rsps1008.daysmatter.widget.DayMatterWidgetProvider
import com.rsps1008.daysmatter.ui.UiText

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DayMatterTheme {
                Surface {
                    NotificationPermissionGate {
                        DayMatterApp()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                DayMatterRepository.awaitLoaded()
                if (!remindersRestored) {
                    DayMatterRepository.refreshReminders()
                    remindersRestored = true
                }
                DayMatterWidgetProvider.refreshToNearestAndUpdate(applicationContext)
            }.onFailure { android.util.Log.e("DayMatter", "Could not refresh events", it) }
        }
    }

    @Composable
    private fun NotificationPermissionGate(content: @Composable () -> Unit) {
        val context = LocalContext.current
        val prefs = remember(context) {
            context.getSharedPreferences("daymatter_permission_state", MODE_PRIVATE)
        }
        val events by DayMatterRepository.events.collectAsStateWithLifecycle()
        val hasReminders = events.any { it.enableReminder && it.reminderTime != null }
        var showSettingsDialog by rememberSaveable { mutableStateOf(false) }

        val launcher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !granted) {
                val requestedBefore = prefs.getBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, false)
                if (requestedBefore && !ActivityCompat.shouldShowRequestPermissionRationale(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    )
                ) {
                    showSettingsDialog = true
                }
            }
        }

        fun requestNotificationPermissionIfNeeded() {
            if (!hasReminders || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (granted) {
                showSettingsDialog = false
                return
            }

            val requestedBefore = prefs.getBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, false)
            if (!requestedBefore) {
                prefs.edit().putBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, true).apply()
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else if (ActivityCompat.shouldShowRequestPermissionRationale(
                    this@MainActivity,
                    Manifest.permission.POST_NOTIFICATIONS
                )
            ) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                showSettingsDialog = true
            }
        }

        LaunchedEffect(hasReminders) {
            requestNotificationPermissionIfNeeded()
        }

        content()

        if (showSettingsDialog && hasReminders) {
            AlertDialog(
                onDismissRequest = { showSettingsDialog = false },
                title = { Text(UiText.notificationPermission()) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(UiText.notificationPermissionLine1())
                        Text(UiText.notificationPermissionLine2())
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        showSettingsDialog = false
                        val packageName = context.packageName
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                        }
                        runCatching {
                            context.startActivity(intent)
                        }.getOrElse {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = android.net.Uri.fromParts("package", packageName, null)
                                }
                            )
                        }
                    }) {
                        Text(UiText.openSettings())
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSettingsDialog = false }) {
                        Text(UiText.cancel())
                    }
                }
            )
        }
    }

    companion object {
        @Volatile private var remindersRestored = false
        private const val KEY_NOTIFICATION_PERMISSION_REQUESTED = "notification_permission_requested"
    }
}
