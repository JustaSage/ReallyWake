package com.justasage.reallywake.ui.reliability

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.justasage.reallywake.R
import com.justasage.reallywake.alarm.AlarmScheduler
import com.justasage.reallywake.ui.onboarding.OemAutoStart

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReliabilityScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(ReliabilityChecks.snapshot(context)) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { state = ReliabilityChecks.snapshot(context) }

    LaunchedEffect(Unit) { state = ReliabilityChecks.snapshot(context) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(id = R.string.reliability_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(id = R.string.reliability_intro), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))

            ReliabilityRow(
                titleRes = R.string.reliability_layer_alarmclock,
                descRes = R.string.reliability_layer_alarmclock_desc,
                ok = true,
                onAction = null,
            )
            ReliabilityRow(
                titleRes = R.string.reliability_layer_exact,
                descRes = R.string.reliability_layer_exact_desc,
                ok = state.exactAlarmGranted,
                actionRes = R.string.onboarding_action_open_settings,
                onAction = {
                    AlarmScheduler.openExactAlarmSettings(context)
                    state = ReliabilityChecks.snapshot(context)
                },
            )
            ReliabilityRow(
                titleRes = R.string.reliability_layer_notif,
                descRes = R.string.reliability_layer_notif_desc,
                ok = state.notifGranted && state.notifChannelEnabled,
                actionRes = R.string.onboarding_action_grant,
                onAction = {
                    if (!state.notifGranted) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        // channel disabled — open the app's notif settings
                        val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(i) }
                    }
                },
            )
            ReliabilityRow(
                titleRes = R.string.reliability_layer_battery,
                descRes = R.string.reliability_layer_battery_desc,
                ok = state.batteryOptIgnored,
                actionRes = R.string.onboarding_action_open_settings,
                onAction = {
                    val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        .setData(Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(i) }
                    state = ReliabilityChecks.snapshot(context)
                },
            )
            ReliabilityRow(
                titleRes = R.string.reliability_layer_boot,
                descRes = R.string.reliability_layer_boot_desc,
                ok = true,
                onAction = null,
            )
            ReliabilityRow(
                titleRes = R.string.reliability_layer_fullscreen,
                descRes = R.string.reliability_layer_fullscreen_desc,
                ok = true,
                onAction = null,
            )
            if (state.oemHostile) {
                ReliabilityRow(
                    titleRes = R.string.reliability_layer_oem,
                    descRes = R.string.reliability_layer_oem_desc,
                    ok = false,
                    actionRes = R.string.onboarding_action_open_settings,
                    onAction = if (state.oemSettingsAvailable) {{
                        OemAutoStart.resolveAutoStartIntent(context)?.let(context::startActivity)
                    }} else null,
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { state = ReliabilityChecks.snapshot(context) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(id = R.string.reliability_refresh))
            }
        }
    }
}

@Composable
private fun ReliabilityRow(
    titleRes: Int,
    descRes: Int,
    ok: Boolean,
    actionRes: Int? = null,
    onAction: (() -> Unit)?,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (ok) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.error,
            )
            Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                Text(stringResource(id = titleRes), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(id = descRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!ok && onAction != null && actionRes != null) {
                Button(onClick = onAction) {
                    Text(stringResource(id = actionRes))
                }
            }
        }
    }
}
