package com.justasage.reallywake.ui.alarmlist

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import android.text.format.DateFormat
import com.justasage.reallywake.R
import com.justasage.reallywake.alarm.AlarmScheduler
import com.justasage.reallywake.alarm.AlarmTriggerMode
import com.justasage.reallywake.alarm.AlarmTriggerPlanner
import com.justasage.reallywake.core.persistence.AlarmEntity
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmListScreen(
    onAddAlarm: () -> Unit,
    onEditAlarm: (Long) -> Unit,
    onOpenReliability: () -> Unit = {},
    vm: AlarmListViewModel = viewModel(),
) {
    val context = LocalContext.current
    val alarms by vm.alarms.collectAsState()
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* ignore: notif might just be silent if denied */ }

    val permissionRequired = stringResource(id = R.string.test_alarm_permission_required)

    fun ensurePermissionsThen(action: () -> Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        if (!AlarmScheduler.canScheduleExact(context)) {
            Toast.makeText(context, permissionRequired, Toast.LENGTH_LONG).show()
            AlarmScheduler.openExactAlarmSettings(context)
            return
        }
        action()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(id = R.string.alarm_list_title)) },
                actions = {
                    IconButton(onClick = onOpenReliability) {
                        Icon(Icons.Filled.HealthAndSafety, contentDescription = stringResource(id = R.string.reliability_link))
                    }
                    IconButton(onClick = { ensurePermissionsThen { vm.scheduleTestAlarm() } }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(id = R.string.alarm_list_test_now))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddAlarm,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(id = R.string.alarm_list_add)) },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            )
        },
    ) { padding ->
        if (alarms.isEmpty()) {
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(id = R.string.alarm_list_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            // Single source of truth for "now"; ticks every 30 s so countdowns
            // refresh without each row owning its own coroutine.
            var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) {
                while (true) { delay(30_000L); nowMillis = System.currentTimeMillis() }
            }
            LazyColumn(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(alarms, key = { it.id }) { alarm ->
                    AlarmRow(
                        alarm = alarm,
                        nowMillis = nowMillis,
                        onTap = { onEditAlarm(alarm.id) },
                        onToggle = { enabled -> ensurePermissionsThen { vm.setEnabled(alarm.id, enabled) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun AlarmRow(
    alarm: AlarmEntity,
    nowMillis: Long,
    onTap: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onTap,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val ctx = LocalContext.current
            val nextAt = AlarmTriggerPlanner.nextTriggerAt(ctx, alarm, nowMillis)
            val mode = alarm.triggerMode
            val headlineText = when {
                mode == AlarmTriggerMode.CALENDAR_EVENT && nextAt != null ->
                    DateFormat.getTimeFormat(ctx).format(nextAt)
                mode == AlarmTriggerMode.CALENDAR_EVENT -> "—:—"
                mode == AlarmTriggerMode.COUNTDOWN && nextAt != null ->
                    DateFormat.getTimeFormat(ctx).format(nextAt)
                mode == AlarmTriggerMode.COUNTDOWN -> "—:—"
                else -> stringResource(id = R.string.alarm_time_format, alarm.hour, alarm.minute)
            }
            val secondaryText = when {
                mode == AlarmTriggerMode.CALENDAR_EVENT -> {
                    if (nextAt == null) stringResource(id = R.string.alarm_row_calendar_unset)
                    else stringResource(
                        id = R.string.alarm_row_calendar_label,
                        DateFormat.getMediumDateFormat(ctx).format(nextAt),
                    )
                }
                mode == AlarmTriggerMode.COUNTDOWN -> stringResource(
                    id = R.string.alarm_row_countdown_label,
                    "${alarm.countdownMinutes} min",
                )
                else -> describeDays(alarm.daysOfWeekMask) +
                    if (alarm.calendarGate != null) stringResource(id = R.string.alarm_row_gate_suffix) else ""
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headlineText,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 32.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = alarm.label.ifBlank { stringResource(id = R.string.alarm_label_default) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = countdownText(alarm, nextAt, nowMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Switch(checked = alarm.isEnabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun countdownText(alarm: AlarmEntity, next: Long?, nowMillis: Long): String {
    if (!alarm.isEnabled) return stringResource(id = R.string.alarm_countdown_off)
    if (next == null) return stringResource(id = R.string.alarm_countdown_none)
    val deltaMs = next - nowMillis
    if (deltaMs <= 60_000L) return stringResource(id = R.string.alarm_countdown_soon)
    val totalMin = deltaMs / 60_000L
    val days = totalMin / (60 * 24)
    val hours = (totalMin / 60) % 24
    val minutes = totalMin % 60
    return when {
        days > 0 -> stringResource(id = R.string.alarm_countdown_dhm, days.toInt(), hours.toInt(), minutes.toInt())
        hours > 0 -> stringResource(id = R.string.alarm_countdown_hm, hours.toInt(), minutes.toInt())
        else -> stringResource(id = R.string.alarm_countdown_m, minutes.toInt())
    }
}

@Composable
private fun describeDays(mask: Int): String = when (mask) {
    0 -> stringResource(id = R.string.alarm_days_one_shot)
    AlarmEntity.DaysOfWeek.EVERY_DAY -> stringResource(id = R.string.alarm_days_every_day)
    AlarmEntity.DaysOfWeek.WEEKDAYS -> stringResource(id = R.string.alarm_days_weekdays)
    AlarmEntity.DaysOfWeek.WEEKENDS -> stringResource(id = R.string.alarm_days_weekends)
    else -> dayShortLabels(mask).joinToString(" ")
}

@Composable
private fun dayShortLabels(mask: Int): List<String> {
    val labels = mutableListOf<String>()
    if (mask and AlarmEntity.DaysOfWeek.SUN != 0) labels += stringResource(id = R.string.day_short_sun)
    if (mask and AlarmEntity.DaysOfWeek.MON != 0) labels += stringResource(id = R.string.day_short_mon)
    if (mask and AlarmEntity.DaysOfWeek.TUE != 0) labels += stringResource(id = R.string.day_short_tue)
    if (mask and AlarmEntity.DaysOfWeek.WED != 0) labels += stringResource(id = R.string.day_short_wed)
    if (mask and AlarmEntity.DaysOfWeek.THU != 0) labels += stringResource(id = R.string.day_short_thu)
    if (mask and AlarmEntity.DaysOfWeek.FRI != 0) labels += stringResource(id = R.string.day_short_fri)
    if (mask and AlarmEntity.DaysOfWeek.SAT != 0) labels += stringResource(id = R.string.day_short_sat)
    return labels
}
