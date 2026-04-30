package com.justasage.reallywake.ui.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.justasage.reallywake.R
import com.justasage.reallywake.alarm.AlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val states = remember { OnboardingChecks(context) }
    val notif by states.notifGranted.collectAsStateWithLifecycle()
    val exact by states.exactGranted.collectAsStateWithLifecycle()
    val battery by states.batteryIgnored.collectAsStateWithLifecycle()
    val oem by states.oemDone.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { states.refresh() }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { states.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(id = R.string.onboarding_title)) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(id = R.string.onboarding_intro), style = MaterialTheme.typography.bodyMedium)
            OnboardingRow(
                titleRes = R.string.onboarding_notif_title,
                descRes = R.string.onboarding_notif_desc,
                done = notif,
                actionLabelRes = R.string.onboarding_action_grant,
                onAction = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
            )
            OnboardingRow(
                titleRes = R.string.onboarding_exact_title,
                descRes = R.string.onboarding_exact_desc,
                done = exact,
                actionLabelRes = R.string.onboarding_action_open_settings,
                onAction = { AlarmScheduler.openExactAlarmSettings(context) },
            )
            OnboardingRow(
                titleRes = R.string.onboarding_battery_title,
                descRes = R.string.onboarding_battery_desc,
                done = battery,
                actionLabelRes = R.string.onboarding_action_open_settings,
                onAction = { requestIgnoreBatteryOptimisations(context) },
            )
            if (OemAutoStart.deviceMayKillAlarms()) {
                OnboardingRow(
                    titleRes = R.string.onboarding_oem_title,
                    descRes = R.string.onboarding_oem_desc,
                    done = oem,
                    actionLabelRes = R.string.onboarding_action_open_settings,
                    onAction = {
                        OemAutoStart.resolveAutoStartIntent(context)?.let(context::startActivity)
                        states.markOemDone()
                    },
                )
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onFinished,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(id = R.string.onboarding_finish))
            }
        }
    }
}

@Composable
private fun OnboardingRow(
    titleRes: Int,
    descRes: Int,
    done: Boolean,
    actionLabelRes: Int,
    onAction: () -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(id = titleRes), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    stringResource(id = descRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (done) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = stringResource(id = R.string.onboarding_action_done),
                    tint = MaterialTheme.colorScheme.tertiary,
                )
            } else {
                Button(onClick = onAction) {
                    Text(stringResource(id = actionLabelRes))
                }
            }
        }
    }
}

private fun requestIgnoreBatteryOptimisations(context: Context) {
    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        .setData(Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private class OnboardingChecks(private val context: Context) {
    val notifGranted = MutableStateFlow(false)
    val exactGranted = MutableStateFlow(false)
    val batteryIgnored = MutableStateFlow(false)
    val oemDone = MutableStateFlow(false)

    fun refresh() {
        notifGranted.value =
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        exactGranted.value = AlarmScheduler.canScheduleExact(context)
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        batteryIgnored.value = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    fun markOemDone() { oemDone.value = true }
}
