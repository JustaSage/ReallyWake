package com.justasage.reallywake.ui.geofence

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.location.Location
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.justasage.reallywake.R
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

/**
 * Map-backed lat/lng/radius picker. The map view is an [AndroidView] hosting
 * an osmdroid [MapView]; user state lives in Compose so the marker can be
 * dragged or typed. Returns the chosen lat/lng/radius on save.
 *
 * No GMS / no Google Maps — F-Droid clean. Tiles come from the public
 * OpenStreetMap server using the package id as user-agent.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeofenceMapPicker(
    initialLat: Double,
    initialLng: Double,
    initialRadiusM: Float,
    initialMustEnter: Boolean,
    onSave: (lat: Double, lng: Double, radiusM: Float, mustEnter: Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var lat by remember { mutableDoubleStateOf(initialLat) }
    var lng by remember { mutableDoubleStateOf(initialLng) }
    var radius by remember { mutableFloatStateOf(initialRadiusM) }
    var mustEnter by remember { mutableStateOf(initialMustEnter) }
    var mapRef by remember { mutableStateOf<MapView?>(null) }
    var markerRef by remember { mutableStateOf<Marker?>(null) }
    var polygonRef by remember { mutableStateOf<Polygon?>(null) }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { perms ->
        if (perms.values.any { it }) {
            useDeviceLocation(context) { loc ->
                lat = loc.latitude
                lng = loc.longitude
                mapRef?.controller?.animateTo(GeoPoint(lat, lng))
                refreshOverlay(markerRef, polygonRef, lat, lng, radius)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(id = R.string.geofence_picker_title)) },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    FilledTonalButton(onClick = { onSave(lat, lng, radius, mustEnter) }) {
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
        Column(
            modifier = Modifier.padding(padding).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        MapView(ctx).also { map ->
                            map.setTileSource(TileSourceFactory.MAPNIK)
                            map.setMultiTouchControls(true)
                            map.controller.setZoom(16.0)
                            map.controller.setCenter(GeoPoint(lat, lng))

                            val marker = Marker(map).apply {
                                position = GeoPoint(lat, lng)
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                isDraggable = true
                                setOnMarkerDragListener(object : Marker.OnMarkerDragListener {
                                    override fun onMarkerDrag(m: Marker?) = Unit
                                    override fun onMarkerDragEnd(m: Marker?) {
                                        m?.position?.let {
                                            lat = it.latitude
                                            lng = it.longitude
                                            refreshOverlay(markerRef, polygonRef, lat, lng, radius)
                                        }
                                    }
                                    override fun onMarkerDragStart(m: Marker?) = Unit
                                })
                            }
                            map.overlays += marker

                            val polygon = Polygon().apply {
                                fillPaint.color = AndroidColor.argb(64, 60, 110, 255)
                                outlinePaint.color = AndroidColor.argb(255, 30, 80, 220)
                                outlinePaint.strokeWidth = 4f
                                points = circlePoints(lat, lng, radius.toDouble())
                            }
                            map.overlays += polygon

                            mapRef = map
                            markerRef = marker
                            polygonRef = polygon
                        }
                    },
                    update = { map ->
                        refreshOverlay(markerRef, polygonRef, lat, lng, radius)
                        map.invalidate()
                    },
                )
                IconButton(
                    onClick = {
                        locationLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp),
                ) {
                    Icon(Icons.Filled.MyLocation, contentDescription = stringResource(id = R.string.geofence_use_my_location))
                }
            }

            ElevatedCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = "%.5f".format(lat),
                            onValueChange = { it.toDoubleOrNull()?.let { v -> lat = v } },
                            label = { Text(stringResource(id = R.string.geofence_lat)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = "%.5f".format(lng),
                            onValueChange = { it.toDoubleOrNull()?.let { v -> lng = v } },
                            label = { Text(stringResource(id = R.string.geofence_lng)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        stringResource(id = R.string.geofence_radius_label, radius.toInt()),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Slider(
                        value = radius,
                        onValueChange = { radius = it },
                        valueRange = 20f..1000f,
                        steps = 0,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = mustEnter,
                            onClick = { mustEnter = true },
                            label = { Text(stringResource(id = R.string.geofence_must_enter)) },
                        )
                        FilterChip(
                            selected = !mustEnter,
                            onClick = { mustEnter = false },
                            label = { Text(stringResource(id = R.string.geofence_must_leave)) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        DisposableEffect(Unit) {
            onDispose { mapRef?.onDetach() }
        }
        // Keep the marker / polygon synchronised when typed values change.
        LaunchedEffect(lat, lng, radius) {
            refreshOverlay(markerRef, polygonRef, lat, lng, radius)
            mapRef?.invalidate()
        }
        // Suppress unused warning for scope (kept for future async hooks).
        @Suppress("UNUSED_VARIABLE") val s = scope
    }
}

private fun refreshOverlay(marker: Marker?, polygon: Polygon?, lat: Double, lng: Double, radius: Float) {
    val center = GeoPoint(lat, lng)
    marker?.position = center
    polygon?.points = circlePoints(lat, lng, radius.toDouble())
}

/** Approximation: 64-segment polyline encircling [centerLat, centerLng] at [radiusM]. */
private fun circlePoints(centerLat: Double, centerLng: Double, radiusM: Double, segments: Int = 64): List<GeoPoint> {
    val earthR = 6_371_000.0
    val angularR = radiusM / earthR
    val centerLatRad = Math.toRadians(centerLat)
    val centerLngRad = Math.toRadians(centerLng)
    return (0..segments).map { i ->
        val bearing = 2 * Math.PI * i / segments
        val sinLat = Math.sin(centerLatRad) * Math.cos(angularR) +
            Math.cos(centerLatRad) * Math.sin(angularR) * Math.cos(bearing)
        val lat = Math.asin(sinLat)
        val lng = centerLngRad + Math.atan2(
            Math.sin(bearing) * Math.sin(angularR) * Math.cos(centerLatRad),
            Math.cos(angularR) - Math.sin(centerLatRad) * sinLat,
        )
        GeoPoint(Math.toDegrees(lat), Math.toDegrees(lng))
    }
}

private fun useDeviceLocation(context: Context, callback: (Location) -> Unit) {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        != PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        != PackageManager.PERMISSION_GRANTED
    ) return
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        ?: return
    @Suppress("MissingPermission")
    lm.getLastKnownLocation(provider)?.let(callback)
}
