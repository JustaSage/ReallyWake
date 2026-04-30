package com.justasage.reallywake.alarm

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import android.nfc.NfcAdapter
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.justasage.reallywake.ui.alarm.RingingRuleScreen
import com.justasage.reallywake.ui.alarm.SuspendedRuleScreen
import com.justasage.reallywake.ui.theme.ReallyWakeTheme

class AlarmRingingActivity : FragmentActivity() {

    private val viewModel: AlarmViewModel by viewModels()
    private var nfcAdapter: NfcAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        (getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)
            ?.requestDismissKeyguard(this, null)

        nfcAdapter = NfcDispatch.adapter(this)
        handleNfcIntent(intent)
        bindAlarmIdFromIntent(intent)

        enableEdgeToEdge()
        setContent {
            ReallyWakeTheme {
                AlarmRingingRoot(
                    vm = viewModel,
                    onFinished = { finishAndRemoveTask() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Foreground dispatch routes any tag tap to onNewIntent rather than to
        // the system tag intent handler. Safe to call repeatedly. Wrapped in a
        // try/catch because some OEM ROMs throw SecurityException even when
        // the NFC permission is declared (e.g. NFC service unavailable, user
        // disabled NFC for the app). Crashing the alarm here would be terrible
        // — better to silently skip foreground-dispatch and let a normal NFC
        // tap fall through to the system handler.
        runCatching {
            nfcAdapter?.enableForegroundDispatch(
                this,
                NfcDispatch.pendingIntent(this),
                NfcDispatch.intentFilters(),
                null,
            )
        }
    }

    override fun onPause() {
        super.onPause()
        runCatching { nfcAdapter?.disableForegroundDispatch(this) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNfcIntent(intent)
        bindAlarmIdFromIntent(intent)
    }

    private fun handleNfcIntent(intent: Intent?) {
        intent ?: return
        val uidHex = NfcDispatch.extractTagUidHex(intent) ?: return
        viewModel.ruleHost.value?.root?.let { NfcDispatch.dispatchToNfcLeaves(it, uidHex) }
    }

    private fun bindAlarmIdFromIntent(intent: Intent?) {
        val id = intent?.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L) ?: -1L
        if (id != -1L) viewModel.bindAlarmId(id)
    }
}

@Composable
private fun AlarmRingingRoot(vm: AlarmViewModel, onFinished: () -> Unit) {
    val state by vm.alarmState.collectAsState()
    val outcome by vm.outcome.collectAsState()
    val ruleHost by vm.ruleHost.collectAsState()
    val alarm by vm.alarm.collectAsState()

    BackHandler(enabled = state != AlarmState.DISMISSED) { /* swallow */ }

    LaunchedEffect(state) {
        if (state == AlarmState.DISMISSED || state == AlarmState.IDLE) onFinished()
    }
    LaunchedEffect(state, outcome) {
        when (outcome) {
            AlarmRuleHost.Outcome.Satisfied -> when (state) {
                AlarmState.RINGING -> vm.onSuspend()
                AlarmState.SUSPENDED -> vm.onDismiss()
                else -> Unit
            }
            AlarmRuleHost.Outcome.TimedOut -> when (state) {
                AlarmState.SUSPENDED -> vm.onResume()
                else -> Unit
            }
            AlarmRuleHost.Outcome.Pending -> Unit
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (state) {
            AlarmState.RINGING -> RingingRuleScreen(
                suspendHost = ruleHost,
                snoozeMinutes = alarm?.snoozeMinutes ?: 5,
                onSnooze = { vm.onSnooze() },
                onDismiss = { vm.onDismiss() },
            )
            AlarmState.SUSPENDED -> {
                val host = ruleHost
                if (host == null) {
                    Box(Modifier.fillMaxSize())
                } else {
                    SuspendedRuleScreen(host = host, onDismissNow = { vm.onDismiss() })
                }
            }
            AlarmState.IDLE,
            AlarmState.DISMISSED -> Box(Modifier.fillMaxSize())
        }
    }
}
