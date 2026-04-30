package com.justasage.reallywake.ui.alarmedit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import android.Manifest
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Slider
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.justasage.reallywake.R
import com.justasage.reallywake.alarm.AlarmTriggerMode
import com.justasage.reallywake.alarm.CalendarConfig
import com.justasage.reallywake.alarm.CalendarSource
import com.justasage.reallywake.alarm.HolidayPolicy
import com.justasage.reallywake.alarm.HolidayRegion
import com.justasage.reallywake.alarm.IsoWeek
import com.justasage.reallywake.alarm.WeekParity
import com.justasage.reallywake.core.persistence.AlarmEntity
import com.justasage.reallywake.core.rule.RuleNode
import com.justasage.reallywake.core.rule.addChildAt
import com.justasage.reallywake.core.rule.newUuid
import com.justasage.reallywake.core.rule.removeNode
import com.justasage.reallywake.core.rule.replaceNode
import com.justasage.reallywake.core.rule.toggleOp
import com.justasage.reallywake.ui.rule.ConditionPickerSheet
import com.justasage.reallywake.ui.rule.icon
import com.justasage.reallywake.ui.rule.subtitleString
import com.justasage.reallywake.ui.rule.titleString

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditorScreen(
    alarmId: Long?,
    onSaved: () -> Unit,
    onBack: () -> Unit,
    onEditGeofence: (RuleNode.Leaf.Geofence, AlarmEditorViewModel.RuleSection) -> Unit = { _, _ -> },
    vm: AlarmEditorViewModel = viewModel(),
) {
    LaunchedEffect(alarmId) { vm.load(alarmId) }
    val draft by vm.draft.collectAsState()
    val loaded by vm.loaded.collectAsState()
    var pickerTarget by remember { mutableStateOf<PickerTarget?>(null) }
    var showTemplates by remember { mutableStateOf(false) }
    var leafEdit by remember { mutableStateOf<LeafEditTarget?>(null) }
    LaunchedEffect(Unit) {
        com.justasage.reallywake.ui.geofence.GeofencePickerBus.pending.collect { req ->
            if (req != null) {
                vm.applyGeofence(req.section, req.leafId, req.lat, req.lng, req.radiusM, req.mustEnter)
                com.justasage.reallywake.ui.geofence.GeofencePickerBus.consume()
            }
        }
    }

    val isNew = (alarmId == null) || (draft.id == 0L)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(id = if (isNew) R.string.editor_title_new else R.string.editor_title_edit))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(id = R.string.editor_cancel))
                    }
                },
                actions = {
                    IconButton(onClick = { showTemplates = true }) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = stringResource(id = R.string.editor_use_template))
                    }
                    if (!isNew) {
                        IconButton(onClick = { vm.deleteAndExit(onSaved) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = stringResource(id = R.string.editor_delete))
                        }
                    }
                    FilledTonalButton(onClick = { vm.save { onSaved() } }) {
                        Text(stringResource(id = R.string.editor_save))
                    }
                    Spacer(Modifier.width(8.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
    ) { padding ->
        if (!loaded) return@Scaffold
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item("trigger_mode") {
                TriggerModeSection(mode = draft.triggerMode, onChange = vm::setTriggerMode)
            }
            when (draft.triggerMode) {
                AlarmTriggerMode.CALENDAR_EVENT -> item("calendar") {
                    CalendarSection(
                        cfg = draft.calendarConfig ?: CalendarConfig(),
                        onKeyword = vm::setCalendarKeyword,
                        onLead = vm::setCalendarLeadMinutes,
                        onScan = vm::setCalendarScanDays,
                    )
                }
                AlarmTriggerMode.COUNTDOWN -> item("countdown") {
                    CountdownSection(minutes = draft.countdownMinutes, onChange = vm::setCountdownMinutes)
                }
                AlarmTriggerMode.TIME_OF_DAY -> {
                    item("time") { TimeSection(draft = draft, onHour = vm::setHour, onMinute = vm::setMinute) }
                    item("days") { DaysSection(mask = draft.daysOfWeekMask, onToggle = vm::toggleDay) }
                    item("gate") {
                        CalendarGateSection(
                            gate = draft.calendarGate,
                            onEnable = vm::setCalendarGateEnabled,
                            onKeyword = vm::setCalendarGateKeyword,
                        )
                    }
                }
            }
            item("label") { LabelSection(draft = draft, onLabel = vm::setLabel) }
            item("snooze") {
                SnoozeSection(minutes = draft.snoozeMinutes, onChange = vm::setSnoozeMinutes)
            }
            item("parity") {
                WeekParitySection(parity = draft.weekParity, onChange = vm::setWeekParity)
            }
            item("holiday") {
                HolidayPolicySection(
                    policy = draft.holidayPolicy,
                    region = draft.holidayRegion,
                    onPolicy = vm::setHolidayPolicy,
                    onRegion = vm::setHolidayRegion,
                )
            }

            item("suspend_header") {
                Text(
                    stringResource(id = R.string.editor_section_suspend_rule),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                )
            }
            val suspendRoot: RuleNode = draft.suspendRule
                ?: RuleNode.Composite.And(newUuid(), listOf(RuleNode.Leaf.SlideGesture(newUuid())))
            // Protect the lone SlideGesture leaf in the suspend tree from
            // deletion — without it the user has no way to leave RINGING.
            val protectedSuspendLeafId: String? = run {
                val r = suspendRoot
                if (r is RuleNode.Composite.And && r.children.size == 1) {
                    val only = r.children.single()
                    if (only is RuleNode.Leaf.SlideGesture) only.id else null
                } else null
            }
            renderRuleTree(
                node = suspendRoot,
                depth = 0,
                rootId = suspendRoot.id,
                protectedLeafId = protectedSuspendLeafId,
                onChange = { updated -> vm.setRule(AlarmEditorViewModel.RuleSection.SUSPEND, suspendRoot.replaceNode(updated.id, updated)) },
                onAddChild = { compositeId ->
                    pickerTarget = PickerTarget(AlarmEditorViewModel.RuleSection.SUSPEND, compositeId)
                },
                onDelete = { id ->
                    suspendRoot.removeNode(id)?.let { vm.setRule(AlarmEditorViewModel.RuleSection.SUSPEND, it) }
                },
                onEditGeofence = { gf -> onEditGeofence(gf, AlarmEditorViewModel.RuleSection.SUSPEND) },
                onEditLeaf = { leaf -> leafEdit = LeafEditTarget(AlarmEditorViewModel.RuleSection.SUSPEND, leaf) },
            )
            item("suspend_add") {
                OutlinedButton(
                    onClick = { pickerTarget = PickerTarget(AlarmEditorViewModel.RuleSection.SUSPEND, suspendRoot.id) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(id = R.string.editor_add_rule))
                }
            }

            item("dismiss_header") {
                Text(
                    stringResource(id = R.string.editor_section_dismiss_rule),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                )
            }
            val dismissRoot: RuleNode = draft.effectiveDismissRule
                ?: RuleNode.Composite.And(newUuid(), emptyList())
            renderRuleTree(
                node = dismissRoot,
                depth = 0,
                rootId = dismissRoot.id,
                protectedLeafId = null,
                onChange = { updated -> vm.setRule(AlarmEditorViewModel.RuleSection.DISMISS, dismissRoot.replaceNode(updated.id, updated)) },
                onAddChild = { compositeId ->
                    pickerTarget = PickerTarget(AlarmEditorViewModel.RuleSection.DISMISS, compositeId)
                },
                onDelete = { id ->
                    val updated = dismissRoot.removeNode(id)
                    // Empty composite is allowed for dismiss (= auto-dismiss);
                    // if the user just removed the root entirely, persist an
                    // empty And so the load path keeps a stable id.
                    val toPersist = updated ?: RuleNode.Composite.And(newUuid(), emptyList())
                    vm.setRule(AlarmEditorViewModel.RuleSection.DISMISS, toPersist)
                },
                onEditGeofence = { gf -> onEditGeofence(gf, AlarmEditorViewModel.RuleSection.DISMISS) },
                onEditLeaf = { leaf -> leafEdit = LeafEditTarget(AlarmEditorViewModel.RuleSection.DISMISS, leaf) },
            )
            item("dismiss_add") {
                OutlinedButton(
                    onClick = { pickerTarget = PickerTarget(AlarmEditorViewModel.RuleSection.DISMISS, dismissRoot.id) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(id = R.string.editor_add_rule))
                }
            }
        }

        pickerTarget?.let { target ->
            ConditionPickerSheet(
                onPicked = { leaf ->
                    val current = when (target.section) {
                        AlarmEditorViewModel.RuleSection.SUSPEND -> draft.suspendRule
                        AlarmEditorViewModel.RuleSection.DISMISS -> draft.effectiveDismissRule
                    } ?: RuleNode.Composite.And(newUuid(), emptyList())
                    vm.setRule(target.section, current.addChildAt(target.compositeId, leaf))
                    pickerTarget = null
                },
                onDismiss = { pickerTarget = null },
                forSuspend = target.section == AlarmEditorViewModel.RuleSection.SUSPEND,
            )
        }

        if (showTemplates) {
            TemplatePickerSheet(
                onPicked = { template ->
                    vm.applyTemplate(template)
                    showTemplates = false
                },
                onDismiss = { showTemplates = false },
            )
        }

        leafEdit?.let { target ->
            LeafEditorSheet(
                leaf = target.leaf,
                onSave = { updated ->
                    val current = when (target.section) {
                        AlarmEditorViewModel.RuleSection.SUSPEND -> draft.suspendRule
                        AlarmEditorViewModel.RuleSection.DISMISS -> draft.effectiveDismissRule
                    } ?: return@LeafEditorSheet
                    vm.setRule(target.section, current.replaceNode(target.leaf.id, updated))
                    leafEdit = null
                },
                onDismiss = { leafEdit = null },
            )
        }
    }
}

private data class LeafEditTarget(
    val section: AlarmEditorViewModel.RuleSection,
    val leaf: RuleNode.Leaf,
)

private data class PickerTarget(
    val section: AlarmEditorViewModel.RuleSection,
    val compositeId: String,
)

@Composable
private fun TimeSection(draft: AlarmEntity, onHour: (Int) -> Unit, onMinute: (Int) -> Unit) {
    var hourText by rememberSaveable(draft.id) { mutableStateOf(draft.hour.toString().padStart(2, '0')) }
    var minuteText by rememberSaveable(draft.id) { mutableStateOf(draft.minute.toString().padStart(2, '0')) }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(id = R.string.editor_section_time), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = hourText,
                    onValueChange = {
                        hourText = it.filter { ch -> ch.isDigit() }.take(2)
                        hourText.toIntOrNull()?.let(onHour)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text("HH") },
                    singleLine = true,
                    modifier = Modifier.width(96.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(":", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = minuteText,
                    onValueChange = {
                        minuteText = it.filter { ch -> ch.isDigit() }.take(2)
                        minuteText.toIntOrNull()?.let(onMinute)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text("mm") },
                    singleLine = true,
                    modifier = Modifier.width(96.dp),
                )
            }
        }
    }
}

@Composable
private fun LabelSection(draft: AlarmEntity, onLabel: (String) -> Unit) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            OutlinedTextField(
                value = draft.label,
                onValueChange = onLabel,
                label = { Text(stringResource(id = R.string.editor_label_field)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DaysSection(mask: Int, onToggle: (Int) -> Unit) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(id = R.string.editor_section_days), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DayChip(mask, AlarmEntity.DaysOfWeek.SUN, R.string.day_short_sun, onToggle)
                DayChip(mask, AlarmEntity.DaysOfWeek.MON, R.string.day_short_mon, onToggle)
                DayChip(mask, AlarmEntity.DaysOfWeek.TUE, R.string.day_short_tue, onToggle)
                DayChip(mask, AlarmEntity.DaysOfWeek.WED, R.string.day_short_wed, onToggle)
                DayChip(mask, AlarmEntity.DaysOfWeek.THU, R.string.day_short_thu, onToggle)
                DayChip(mask, AlarmEntity.DaysOfWeek.FRI, R.string.day_short_fri, onToggle)
                DayChip(mask, AlarmEntity.DaysOfWeek.SAT, R.string.day_short_sat, onToggle)
            }
            if (mask == 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(id = R.string.editor_one_shot_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DayChip(mask: Int, bit: Int, labelRes: Int, onToggle: (Int) -> Unit) {
    FilterChip(
        selected = mask and bit != 0,
        onClick = { onToggle(bit) },
        label = { Text(stringResource(id = labelRes)) },
    )
}

@Composable
private fun SnoozeSection(minutes: Int, onChange: (Int) -> Unit) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(id = R.string.editor_section_snooze), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 5, 10, 15).forEach { v ->
                    FilterChip(
                        selected = minutes == v,
                        onClick = { onChange(v) },
                        label = { Text(stringResource(id = R.string.editor_snooze_minutes, v)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TriggerModeSection(mode: AlarmTriggerMode, onChange: (AlarmTriggerMode) -> Unit) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(id = R.string.editor_section_trigger_mode), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == AlarmTriggerMode.TIME_OF_DAY,
                    onClick = { onChange(AlarmTriggerMode.TIME_OF_DAY) },
                    label = { Text(stringResource(id = R.string.trigger_mode_time)) },
                )
                FilterChip(
                    selected = mode == AlarmTriggerMode.COUNTDOWN,
                    onClick = { onChange(AlarmTriggerMode.COUNTDOWN) },
                    label = { Text(stringResource(id = R.string.trigger_mode_countdown)) },
                )
                FilterChip(
                    selected = mode == AlarmTriggerMode.CALENDAR_EVENT,
                    onClick = { onChange(AlarmTriggerMode.CALENDAR_EVENT) },
                    label = { Text(stringResource(id = R.string.trigger_mode_calendar)) },
                )
            }
        }
    }
}

@Composable
private fun CountdownSection(minutes: Int, onChange: (Int) -> Unit) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(id = R.string.countdown_section_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(id = R.string.countdown_minutes_label, minutes))
            Slider(
                value = minutes.toFloat(),
                onValueChange = { onChange(it.toInt()) },
                valueRange = 1f..240f,
                steps = 0,
            )
        }
    }
}

@Composable
private fun CalendarGateSection(
    gate: CalendarConfig?,
    onEnable: (Boolean) -> Unit,
    onKeyword: (String) -> Unit,
) {
    val ctx = LocalContext.current
    var hasPermission by remember { mutableStateOf(CalendarSource.hasReadCalendarPermission(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
    }
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(id = R.string.calendar_gate_section_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(id = R.string.calendar_gate_enable),
                    modifier = Modifier.weight(1f),
                )
                androidx.compose.material3.Switch(
                    checked = gate != null,
                    onCheckedChange = { checked ->
                        if (checked && !hasPermission) {
                            launcher.launch(android.Manifest.permission.READ_CALENDAR)
                        }
                        onEnable(checked)
                    },
                )
            }
            if (gate != null) {
                Spacer(Modifier.height(8.dp))
                if (!hasPermission) {
                    Text(stringResource(id = R.string.calendar_no_permission), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    FilledTonalButton(onClick = { launcher.launch(android.Manifest.permission.READ_CALENDAR) }) {
                        Text(stringResource(id = R.string.calendar_grant))
                    }
                } else {
                    OutlinedTextField(
                        value = gate.keyword,
                        onValueChange = onKeyword,
                        label = { Text(stringResource(id = R.string.calendar_gate_keyword)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarSection(
    cfg: CalendarConfig,
    onKeyword: (String) -> Unit,
    onLead: (Int) -> Unit,
    onScan: (Int) -> Unit,
) {
    val ctx = LocalContext.current
    var hasPermission by remember { mutableStateOf(CalendarSource.hasReadCalendarPermission(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
    }
    val nextMatch = remember(cfg, hasPermission) {
        if (!hasPermission) null
        else CalendarSource.nextEventStart(ctx, cfg, System.currentTimeMillis())
    }
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (!hasPermission) {
                Text(stringResource(id = R.string.calendar_no_permission), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(onClick = { launcher.launch(Manifest.permission.READ_CALENDAR) }) {
                    Text(stringResource(id = R.string.calendar_grant))
                }
            } else {
                OutlinedTextField(
                    value = cfg.keyword,
                    onValueChange = onKeyword,
                    label = { Text(stringResource(id = R.string.calendar_keyword)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text(stringResource(id = R.string.calendar_lead_minutes, cfg.leadMinutes))
                Slider(
                    value = cfg.leadMinutes.toFloat(),
                    onValueChange = { onLead(it.toInt()) },
                    valueRange = 0f..120f,
                    steps = 23,
                )
                Spacer(Modifier.height(8.dp))
                Text(stringResource(id = R.string.calendar_scan_days, cfg.scanDays))
                Slider(
                    value = cfg.scanDays.toFloat(),
                    onValueChange = { onScan(it.toInt()) },
                    valueRange = 1f..30f,
                    steps = 28,
                )
                Spacer(Modifier.height(8.dp))
                val previewText = if (nextMatch == null) {
                    stringResource(id = R.string.calendar_no_match)
                } else {
                    val fireAt = nextMatch - cfg.leadMinutes * 60_000L
                    DateFormat.getMediumDateFormat(ctx).format(fireAt) + " " +
                        DateFormat.getTimeFormat(ctx).format(fireAt)
                }
                Text(previewText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun WeekParitySection(parity: WeekParity, onChange: (WeekParity) -> Unit) {
    val now = System.currentTimeMillis()
    val week = IsoWeek.weekOf(now)
    val isOdd = IsoWeek.isOddWeek(now)
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(id = R.string.editor_section_week_parity), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(
                    id = if (isOdd) R.string.week_parity_now_odd else R.string.week_parity_now_even,
                    week,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = parity == WeekParity.ALL,
                    onClick = { onChange(WeekParity.ALL) },
                    label = { Text(stringResource(id = R.string.week_parity_all)) },
                )
                FilterChip(
                    selected = parity == WeekParity.ODD,
                    onClick = { onChange(WeekParity.ODD) },
                    label = { Text(stringResource(id = R.string.week_parity_odd)) },
                )
                FilterChip(
                    selected = parity == WeekParity.EVEN,
                    onClick = { onChange(WeekParity.EVEN) },
                    label = { Text(stringResource(id = R.string.week_parity_even)) },
                )
            }
        }
    }
}

@Composable
private fun HolidayPolicySection(
    policy: HolidayPolicy,
    region: HolidayRegion,
    onPolicy: (HolidayPolicy) -> Unit,
    onRegion: (HolidayRegion) -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(id = R.string.editor_section_holiday), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(id = R.string.holiday_region_label), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = region == HolidayRegion.CN,
                    onClick = { onRegion(HolidayRegion.CN) },
                    label = { Text(stringResource(id = R.string.holiday_region_cn)) },
                )
                FilterChip(
                    selected = region == HolidayRegion.HK,
                    onClick = { onRegion(HolidayRegion.HK) },
                    label = { Text(stringResource(id = R.string.holiday_region_hk)) },
                )
                FilterChip(
                    selected = region == HolidayRegion.TW,
                    onClick = { onRegion(HolidayRegion.TW) },
                    label = { Text(stringResource(id = R.string.holiday_region_tw)) },
                )
            }
            Spacer(Modifier.height(12.dp))
            Column {
                HolidayChoice(R.string.holiday_policy_ignore, policy == HolidayPolicy.IGNORE) { onPolicy(HolidayPolicy.IGNORE) }
                HolidayChoice(R.string.holiday_policy_skip, policy == HolidayPolicy.SKIP_HOLIDAYS) { onPolicy(HolidayPolicy.SKIP_HOLIDAYS) }
                HolidayChoice(R.string.holiday_policy_only, policy == HolidayPolicy.ONLY_HOLIDAYS) { onPolicy(HolidayPolicy.ONLY_HOLIDAYS) }
                HolidayChoice(R.string.holiday_policy_legal_workdays, policy == HolidayPolicy.USE_LEGAL_WORKDAYS) { onPolicy(HolidayPolicy.USE_LEGAL_WORKDAYS) }
            }
        }
    }
}

@Composable
private fun HolidayChoice(labelRes: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        FilterChip(selected = selected, onClick = onClick, label = { Text(stringResource(id = labelRes)) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TemplatePickerSheet(
    onPicked: (AlarmTemplate) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(id = R.string.template_picker_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(12.dp))
            AlarmTemplate.all.forEach { tpl ->
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    onClick = { onPicked(tpl) },
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(stringResource(id = tpl.nameRes), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            stringResource(id = tpl.descRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun LazyListScope.renderRuleTree(
    node: RuleNode,
    depth: Int,
    rootId: String,
    protectedLeafId: String?,
    onChange: (RuleNode) -> Unit,
    onAddChild: (compositeId: String) -> Unit,
    onDelete: (id: String) -> Unit,
    onEditGeofence: (RuleNode.Leaf.Geofence) -> Unit,
    onEditLeaf: (RuleNode.Leaf) -> Unit,
) {
    when (node) {
        is RuleNode.Composite.And, is RuleNode.Composite.Or -> {
            val composite = node as RuleNode.Composite
            item(key = node.id) {
                CompositeCard(
                    isAnd = node is RuleNode.Composite.And,
                    depth = depth,
                    childCount = composite.children.size,
                    onToggleOp = { onChange((node as RuleNode.Composite).toggleOp()) },
                    onAddChild = { onAddChild(node.id) },
                    onDelete = if (node.id != rootId) ({ onDelete(node.id) }) else null,
                )
            }
            composite.children.forEach { child ->
                renderRuleTree(child, depth + 1, rootId, protectedLeafId, onChange, onAddChild, onDelete, onEditGeofence, onEditLeaf)
            }
        }
        is RuleNode.Composite.Not -> {
            // NOT creation has been removed; existing trees still render so
            // legacy users can dismantle them via Unwrap.
            item(key = node.id) {
                NotCard(depth = depth, onUnwrap = { onChange(node.child) }, onDelete = { onDelete(node.id) })
            }
            renderRuleTree(node.child, depth + 1, rootId, protectedLeafId, onChange, onAddChild, onDelete, onEditGeofence, onEditLeaf)
        }
        is RuleNode.Leaf -> item(key = node.id) {
            LeafCard(
                node = node,
                depth = depth,
                onDelete = if (node.id == protectedLeafId) null else ({ onDelete(node.id) }),
                onEdit = { onEditLeaf(node) },
                onEditGeofence = if (node is RuleNode.Leaf.Geofence) {
                    { onEditGeofence(node) }
                } else null,
            )
        }
    }
}

private fun findNode(root: RuleNode, id: String): RuleNode? {
    if (root.id == id) return root
    return when (root) {
        is RuleNode.Composite.And -> root.children.firstNotNullOfOrNull { findNode(it, id) }
        is RuleNode.Composite.Or -> root.children.firstNotNullOfOrNull { findNode(it, id) }
        is RuleNode.Composite.Not -> findNode(root.child, id)
        is RuleNode.Leaf -> null
    }
}

@Composable
private fun CompositeCard(
    isAnd: Boolean,
    depth: Int,
    childCount: Int,
    onToggleOp: () -> Unit,
    onAddChild: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(selected = isAnd, onClick = { if (!isAnd) onToggleOp() }, label = { Text(stringResource(id = R.string.rule_op_and)) })
            FilterChip(selected = !isAnd, onClick = { if (isAnd) onToggleOp() }, label = { Text(stringResource(id = R.string.rule_op_or)) })
            Spacer(Modifier.width(4.dp))
            AssistChip(onClick = {}, enabled = false, label = { Text("$childCount") })
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onAddChild) { Icon(Icons.Filled.Add, contentDescription = null) }
            if (onDelete != null) {
                IconButton(onClick = onDelete) { Icon(Icons.Filled.DeleteOutline, contentDescription = null) }
            }
        }
    }
}

@Composable
private fun NotCard(depth: Int, onUnwrap: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Block, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(id = R.string.rule_op_not), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onUnwrap) { Icon(Icons.Filled.Block, contentDescription = null) }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.DeleteOutline, contentDescription = null) }
        }
    }
}

@Composable
private fun LeafCard(
    node: RuleNode.Leaf,
    depth: Int,
    onDelete: (() -> Unit)?,
    onEdit: () -> Unit,
    onEditGeofence: (() -> Unit)? = null,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp),
        onClick = onEdit,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(node.icon(), contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(node.titleString(), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = node.subtitleString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = stringResource(id = R.string.editor_delete))
                    }
                }
            }
            if (onEditGeofence != null) {
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(onClick = onEditGeofence, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(id = R.string.geofence_edit_on_map))
                }
            }
        }
    }
}
