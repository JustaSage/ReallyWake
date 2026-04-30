package com.justasage.reallywake.ui.alarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justasage.reallywake.R
import com.justasage.reallywake.alarm.AlarmRuleHost
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * RINGING screen with the suspend-rule mounted. The big clock + Snooze +
 * Dismiss are always visible; the suspend rule lives as the bottom card so
 * the user must complete it before the service goes silent.
 */
@Composable
fun RingingRuleScreen(
    suspendHost: AlarmRuleHost?,
    snoozeMinutes: Int,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val timeText = remember(now) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(now))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(PaddingValues(horizontal = 24.dp, vertical = 24.dp)),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(id = R.string.ringing_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = timeText,
                fontSize = 80.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        if (suspendHost != null) {
            // The suspend rule UI — same renderer as the dismiss screen.
            // The host's outcome flow is observed by AlarmViewModel which
            // calls onSuspend() automatically when satisfied.
            SuspendRuleHostBody(host = suspendHost)
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onSnooze,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text(stringResource(id = R.string.ringing_snooze, snoozeMinutes))
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(id = R.string.ringing_dismiss),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun SuspendRuleHostBody(host: AlarmRuleHost) {
    val rootState by host.rootState.collectAsState()
    val isSatisfied = rootState is ConditionState.Satisfied
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(
                id = if (isSatisfied) R.string.suspended_all_satisfied
                else R.string.ringing_slide_to_suspend,
            ),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(12.dp))
        // Re-uses the existing rule-tree renderer, just bound to the suspend host.
        RuleTreeView(host = host)
    }
}
