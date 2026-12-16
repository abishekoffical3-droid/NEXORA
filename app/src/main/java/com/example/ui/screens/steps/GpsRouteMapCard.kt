package com.example.ui.screens.steps

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GlassCard
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraSuccessGreen
import com.example.ui.theme.NexoraWarningAmber
import com.example.util.GpsRunTracker
import com.example.util.QuickSettingsTilePrompter
import com.example.util.RouteGeoPoint
import java.util.Locale

@Composable
fun GpsRouteMapAndTilesCard(
    currentStepsToday: Int
) {
    val context = LocalContext.current
    val gpsTracker = remember(context) { GpsRunTracker.getInstance(context) }
    val gpsState by gpsTracker.state.collectAsState()

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            gpsTracker.startGpsRun(currentStepsToday)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Hybrid GPS + Offline Route Map Card
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gps_route_map_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0EA5E9).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = "GPS Run Route",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Live GPS Run & Route Map",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            )
                            Text(
                                text = gpsState.gpsFixStatus,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = if (gpsState.isTrackingGps) NexoraSuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }

                    Text(
                        text = String.format(Locale.US, "%.2f km", gpsState.gpsDistanceKm),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF38BDF8)
                    )
                }

                // Offline-capable Route Polyline Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0B1120))
                ) {
                    RoutePolylineCanvas(points = gpsState.routePoints)

                    if (gpsState.routePoints.size < 2) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8).copy(alpha = 0.6f),
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (gpsState.isTrackingGps) "Acquiring GPS path... walk/run outdoors"
                                else "Start GPS Run for exact map distance & stride calibration",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    // Offline Stride & Speed pill
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "Stride: %.2fm", gpsState.calibratedStrideMeters),
                            fontSize = 10.sp,
                            color = NexoraPurpleHighlight,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = String.format(Locale.US, "Speed: %.1f km/h", gpsState.lastSpeedKmh),
                            fontSize = 10.sp,
                            color = NexoraWarningAmber,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (gpsState.isTrackingGps) {
                                gpsTracker.stopGpsRun()
                            } else if (gpsTracker.hasLocationPermission()) {
                                gpsTracker.startGpsRun(currentStepsToday)
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (gpsState.isTrackingGps) NexoraErrorRed else Color(0xFF0EA5E9),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("toggle_gps_run_btn")
                    ) {
                        Icon(
                            imageVector = if (gpsState.isTrackingGps) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (gpsState.isTrackingGps) "Stop GPS Run" else "Start GPS Run",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = { gpsTracker.clearTodayRoute() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(46.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset route", modifier = Modifier.size(16.dp))
                    }

                    val lastPt = gpsState.routePoints.lastOrNull()
                    if (lastPt != null) {
                        OutlinedButton(
                            onClick = {
                                val geoUri = Uri.parse("geo:${lastPt.latitude},${lastPt.longitude}?q=${lastPt.latitude},${lastPt.longitude}(NEXORA+Run)")
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, geoUri)) }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(46.dp)
                        ) {
                            Icon(Icons.Default.Map, contentDescription = "Open in Maps", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Top Pull-Down Quick Settings Tiles Card (Phone status-bar extension)
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_settings_tiles_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = NexoraPurpleHighlight,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Phone Top Quick Settings Tiles",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        )
                        Text(
                            text = "Start Step Counter or 25m Focus Timer from your Wi-Fi/Bluetooth pull-down panel — without opening NEXORA!",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { QuickSettingsTilePrompter.requestAddStepTile(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("pin_qs_steps_tile_btn")
                    ) {
                        Text("Add Steps Tile", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }

                    OutlinedButton(
                        onClick = { QuickSettingsTilePrompter.requestAddFocusTile(context) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("pin_qs_focus_tile_btn")
                    ) {
                        Text("Add Focus Tile", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutePolylineCanvas(points: List<RouteGeoPoint>) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val gridColor = Color(0xFF1E293B)
        val stepX = size.width / 8f
        val stepY = size.height / 5f
        for (i in 1..7) {
            drawLine(gridColor, Offset(i * stepX, 0f), Offset(i * stepX, size.height), strokeWidth = 1.dp.toPx())
        }
        for (j in 1..4) {
            drawLine(gridColor, Offset(0f, j * stepY), Offset(size.width, j * stepY), strokeWidth = 1.dp.toPx())
        }

        if (points.size < 2) return@Canvas

        val minLat = points.minOf { it.latitude }
        val maxLat = points.maxOf { it.latitude }
        val minLng = points.minOf { it.longitude }
        val maxLng = points.maxOf { it.longitude }
        val latSpan = (maxLat - minLat).coerceAtLeast(0.0002)
        val lngSpan = (maxLng - minLng).coerceAtLeast(0.0002)
        val pad = 22.dp.toPx()
        val drawW = (size.width - pad * 2).coerceAtLeast(10f)
        val drawH = (size.height - pad * 2).coerceAtLeast(10f)

        fun toOffset(p: RouteGeoPoint): Offset {
            val x = pad + (((p.longitude - minLng) / lngSpan).toFloat() * drawW)
            val y = pad + ((1f - ((p.latitude - minLat) / latSpan).toFloat()) * drawH)
            return Offset(x, y)
        }

        val path = Path()
        val first = toOffset(points.first())
        path.moveTo(first.x, first.y)
        points.drop(1).forEach { pt ->
            val o = toOffset(pt)
            path.lineTo(o.x, o.y)
        }

        drawPath(
            path = path,
            color = Color(0xFF38BDF8),
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val last = toOffset(points.last())
        drawCircle(color = NexoraSuccessGreen, radius = 6.dp.toPx(), center = first)
        drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.35f), radius = 12.dp.toPx(), center = last)
        drawCircle(color = Color.White, radius = 5.dp.toPx(), center = last)
    }
}
