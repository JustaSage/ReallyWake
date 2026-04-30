package com.justasage.reallywake

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.justasage.reallywake.core.rule.RuleNode
import com.justasage.reallywake.ui.alarmedit.AlarmEditorScreen
import com.justasage.reallywake.ui.alarmedit.AlarmEditorViewModel
import com.justasage.reallywake.ui.alarmlist.AlarmListScreen
import com.justasage.reallywake.ui.geofence.GeofenceMapPicker
import com.justasage.reallywake.ui.geofence.GeofencePickerBus
import com.justasage.reallywake.ui.geofence.GeofenceRequest
import com.justasage.reallywake.ui.onboarding.OnboardingPrefs
import com.justasage.reallywake.ui.onboarding.OnboardingScreen
import com.justasage.reallywake.ui.reliability.ReliabilityScreen
import com.justasage.reallywake.ui.theme.ReallyWakeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ReallyWakeTheme {
                ReallyWakeRoot()
            }
        }
    }
}

@Composable
private fun ReallyWakeRoot() {
    val ctx = LocalContext.current
    val onboardingDone by OnboardingPrefs.observeDone(ctx).collectAsState(initial = null)

    when (onboardingDone) {
        null -> Box(Modifier.fillMaxSize())
        false -> OnboardingScreen(
            onFinished = { OnboardingPrefs.markDone(ctx) },
        )
        true -> {
            val nav = rememberNavController()
            // Active geofence-edit context. While non-null, the user is on the
            // map picker after tapping a Geofence leaf in the editor.
            var pendingGeofence by remember {
                mutableStateOf<Triple<String, AlarmEditorViewModel.RuleSection, RuleNode.Leaf.Geofence>?>(null)
            }
            NavHost(navController = nav, startDestination = ROUTE_LIST) {
                composable(ROUTE_LIST) {
                    AlarmListScreen(
                        onAddAlarm = { nav.navigate(EDITOR_NEW) },
                        onEditAlarm = { id -> nav.navigate("$EDITOR_BASE/$id") },
                        onOpenReliability = { nav.navigate(ROUTE_RELIABILITY) },
                    )
                }
                composable(ROUTE_RELIABILITY) {
                    ReliabilityScreen(onBack = { nav.popBackStack() })
                }
                composable(EDITOR_NEW) {
                    AlarmEditorScreen(
                        alarmId = null,
                        onSaved = { nav.popBackStack() },
                        onBack = { nav.popBackStack() },
                        onEditGeofence = { leaf, section ->
                            pendingGeofence = Triple(leaf.id, section, leaf)
                            nav.navigate(ROUTE_GEOFENCE)
                        },
                    )
                }
                composable(
                    route = "$EDITOR_BASE/{$EDITOR_ARG_ID}",
                    arguments = listOf(navArgument(EDITOR_ARG_ID) { type = NavType.LongType }),
                ) { backStack ->
                    val id = backStack.arguments?.getLong(EDITOR_ARG_ID) ?: 0L
                    AlarmEditorScreen(
                        alarmId = id,
                        onSaved = { nav.popBackStack() },
                        onBack = { nav.popBackStack() },
                        onEditGeofence = { leaf, section ->
                            pendingGeofence = Triple(leaf.id, section, leaf)
                            nav.navigate(ROUTE_GEOFENCE)
                        },
                    )
                }
                composable(ROUTE_GEOFENCE) {
                    // Snapshot once on entry. We deliberately don't react to
                    // pendingGeofence becoming null mid-route — the parent
                    // assigns null synchronously before/with popBackStack(),
                    // and a recomposition guard would pop the editor too.
                    val pending = remember { pendingGeofence }
                    if (pending != null) {
                        val (leafId, section, leaf) = pending
                        GeofenceMapPicker(
                            initialLat = if (leaf.lat == 0.0) DEFAULT_LAT else leaf.lat,
                            initialLng = if (leaf.lng == 0.0) DEFAULT_LNG else leaf.lng,
                            initialRadiusM = leaf.radiusM,
                            initialMustEnter = leaf.mustEnter,
                            onSave = { lat, lng, radiusM, mustEnter ->
                                GeofencePickerBus.submit(
                                    GeofenceRequest(leafId, section, lat, lng, radiusM, mustEnter),
                                )
                                pendingGeofence = null
                                nav.popBackStack()
                            },
                            onCancel = {
                                pendingGeofence = null
                                nav.popBackStack()
                            },
                        )
                    }
                }
            }
        }
    }
}

// Beijing default — only used when a fresh Geofence leaf has not been placed yet.
private const val DEFAULT_LAT = 39.9042
private const val DEFAULT_LNG = 116.4074

private const val ROUTE_LIST = "alarms"
private const val ROUTE_RELIABILITY = "reliability"
private const val ROUTE_GEOFENCE = "geofence"
private const val EDITOR_BASE = "editor"
private const val EDITOR_NEW = "editor/new"
private const val EDITOR_ARG_ID = "alarmId"
