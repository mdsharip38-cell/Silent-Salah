package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.MosquePlace
import com.example.domain.model.PresetCity
import com.example.ui.components.LocationPickerDialog
import com.example.ui.state.MainUiState
import com.example.ui.state.MosqueUiState
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldLightTint
import com.example.ui.theme.GoldLuminous
import com.example.ui.theme.MintAccent
import com.example.ui.util.Formatters
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MosquesScreen(
    uiState: MainUiState,
    onRefreshGps: () -> Unit,
    onSelectCity: (PresetCity) -> Unit,
    onLoadMosques: (Int) -> Unit,
    onSelectMosque: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val isBn = uiState.settings.isBengali
    val context = LocalContext.current
    var showLocationDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.settings.location.latitude, uiState.settings.location.longitude) {
        if (uiState.mosqueUiState is MosqueUiState.Idle) {
            onLoadMosques(uiState.mosqueRadiusMeters)
        }
    }

    if (showLocationDialog) {
        LocationPickerDialog(
            isBengali = isBn,
            currentLocation = uiState.settings.location,
            onRequestGps = onRefreshGps,
            onSelectCity = onSelectCity,
            onDismiss = { showLocationDialog = false }
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LocationHeaderCard(
                    uiState = uiState,
                    onRefreshGps = onRefreshGps,
                    onOpenLocationPicker = { showLocationDialog = true },
                    onChangeRadius = { radius -> onLoadMosques(radius) }
                )
            }

            when (val mosqueState = uiState.mosqueUiState) {
                MosqueUiState.Idle, MosqueUiState.Loading -> {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = if (isBn) {
                                        "আপনার লোকেশনের আশেপাশের মসজিদ খোঁজা হচ্ছে..."
                                    } else {
                                        "Searching for mosques near your location..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                is MosqueUiState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                            ),
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mosque,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = if (isBn) mosqueState.messageBn else mosqueState.messageEn,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { onLoadMosques(mosqueState.radiusMeters) },
                                        modifier = Modifier.testTag("retry_mosques_button")
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isBn) "আবার চেষ্টা করুন" else "Retry")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            openNearbyMosquesInMaps(
                                                context,
                                                uiState.settings.location.latitude,
                                                uiState.settings.location.longitude
                                            )
                                        },
                                        modifier = Modifier.testTag("error_open_maps_button")
                                    ) {
                                        Icon(Icons.Default.Directions, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isBn) "ম্যাপে দেখুন" else "Open Maps")
                                    }
                                }
                            }
                        }
                    }
                }

                is MosqueUiState.Success -> {
                    item {
                        MosqueRadarCard(
                            mosques = mosqueState.mosques,
                            selectedMosqueId = uiState.selectedMosqueId,
                            radiusMeters = mosqueState.radiusMeters,
                            qiblaBearing = mosqueState.qiblaBearing,
                            isBengali = isBn
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val countText = Formatters.localizeDigits(mosqueState.mosques.size.toString(), isBn)
                            Text(
                                text = if (isBn) "কাছাকাছি মসজিদ ($countText টি)" else "Nearby Mosques (${mosqueState.mosques.size})",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isBn) "দূরত্ব অনুযায়ী সাজানো" else "Sorted by distance",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (mosqueState.mosques.isEmpty()) {
                        item {
                            Card(
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Mosque,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = if (isBn) {
                                            "এই পরিসরের মধ্যে কোনো মসজিদ পাওয়া যায়নি। পরিসর বাড়িয়ে ৫ কিমি করে দেখুন।"
                                        } else {
                                            "No mosques found within this radius. Try expanding to 5 km."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        textAlign = TextAlign.Center
                                    )
                                    if (mosqueState.radiusMeters < 5000) {
                                        Button(
                                            onClick = { onLoadMosques(5000) },
                                            modifier = Modifier.testTag("expand_radius_button")
                                        ) {
                                            Text(if (isBn) "৫ কিমি পরিসরে খুঁজুন" else "Search 5 km Radius")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(mosqueState.mosques, key = { it.id }) { mosque ->
                            MosqueItemCard(
                                mosque = mosque,
                                isSelected = mosque.id == uiState.selectedMosqueId,
                                isBengali = isBn,
                                onSelect = { onSelectMosque(mosque.id) },
                                onDirections = {
                                    val encodedName = Uri.encode(mosque.name)
                                    val geoUri = Uri.parse(
                                        "geo:${mosque.latitude},${mosque.longitude}?q=${mosque.latitude},${mosque.longitude}($encodedName)"
                                    )
                                    val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
                                    if (mapIntent.resolveActivity(context.packageManager) != null) {
                                        context.startActivity(mapIntent)
                                    } else {
                                        val webUri = Uri.parse(
                                            "https://www.openstreetmap.org/?mlat=${mosque.latitude}&mlon=${mosque.longitude}#map=17/${mosque.latitude}/${mosque.longitude}"
                                        )
                                        context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
                                    }
                                }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun LocationHeaderCard(
    uiState: MainUiState,
    onRefreshGps: () -> Unit,
    onOpenLocationPicker: () -> Unit,
    onChangeRadius: (Int) -> Unit
) {
    val isBn = uiState.settings.isBengali
    val loc = uiState.settings.location

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "বর্তমান অবস্থান" else "Current Location",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = loc.displayName(isBn),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onRefreshGps,
                    enabled = !uiState.isRefreshingLocation,
                    modifier = Modifier.testTag("mosques_refresh_gps_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.GpsFixed,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (uiState.isRefreshingLocation) {
                            if (isBn) "খুঁজছে..." else "Locating..."
                        } else {
                            if (isBn) "GPS" else "GPS"
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(1000, 2000, 5000).forEach { radius ->
                    val label = when (radius) {
                        1000 -> if (isBn) "১ কিমি" else "1 km"
                        2000 -> if (isBn) "২ কিমি" else "2 km"
                        else -> if (isBn) "৫ কিমি" else "5 km"
                    }
                    FilterChip(
                        selected = uiState.mosqueRadiusMeters == radius,
                        onClick = { onChangeRadius(radius) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("radius_chip_$radius")
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = if (isBn) "শহর বদলান" else "Change City",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable(onClick = onOpenLocationPicker)
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .testTag("mosques_change_city_link")
                )
            }

            val ctx = LocalContext.current
            OutlinedButton(
                onClick = {
                    openNearbyMosquesInMaps(ctx, loc.latitude, loc.longitude)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("header_open_maps_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Directions,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isBn) "Google Maps-এ কাছাকাছি মসজিদ দেখুন" else "View Nearby Mosques in Google Maps"
                )
            }
        }
    }
}

@Composable
private fun MosqueRadarCard(
    mosques: List<MosquePlace>,
    selectedMosqueId: Long?,
    radiusMeters: Int,
    qiblaBearing: Double,
    isBengali: Boolean
) {
    val selectedMosque = mosques.firstOrNull { it.id == selectedMosqueId } ?: mosques.firstOrNull()

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = EmeraldDeep),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBengali) "মসজিদ রাডার মানচিত্র" else "Nearby Mosque Radar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Explore,
                        contentDescription = null,
                        tint = GoldLuminous,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    val qiblaText = Formatters.formatCardinalDirection(qiblaBearing, isBengali)
                    Text(
                        text = if (isBengali) "কিবলা: $qiblaText" else "Qibla: $qiblaText",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldLuminous
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxRadius = size.minDimension * 0.44f

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF145240), Color(0xFF092A20)),
                            center = center,
                            radius = maxRadius
                        ),
                        radius = maxRadius,
                        center = center
                    )

                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    listOf(0.35f, 0.7f, 1.0f).forEach { factor ->
                        drawCircle(
                            color = EmeraldLightTint.copy(alpha = 0.25f),
                            radius = maxRadius * factor,
                            center = center,
                            style = Stroke(width = 2f, pathEffect = if (factor < 1f) dashEffect else null)
                        )
                    }

                    // Crosshair N-S and E-W
                    drawLine(
                        color = EmeraldLightTint.copy(alpha = 0.18f),
                        start = Offset(center.x, center.y - maxRadius),
                        end = Offset(center.x, center.y + maxRadius),
                        strokeWidth = 1.5f
                    )
                    drawLine(
                        color = EmeraldLightTint.copy(alpha = 0.18f),
                        start = Offset(center.x - maxRadius, center.y),
                        end = Offset(center.x + maxRadius, center.y),
                        strokeWidth = 1.5f
                    )

                    // Qibla golden directional ray
                    val qRad = (qiblaBearing - 90.0) * PI / 180.0
                    val qEnd = Offset(
                        center.x + (maxRadius * 0.92f * cos(qRad)).toFloat(),
                        center.y + (maxRadius * 0.92f * sin(qRad)).toFloat()
                    )
                    drawLine(
                        color = GoldLuminous.copy(alpha = 0.7f),
                        start = center,
                        end = qEnd,
                        strokeWidth = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                    )
                    drawCircle(
                        color = GoldLuminous,
                        radius = 6.dp.toPx(),
                        center = qEnd
                    )

                    // Plot real mosques by bearing & relative distance
                    mosques.take(25).forEach { mosque ->
                        val ratio = (mosque.distanceMeters / radiusMeters.toDouble()).toFloat().coerceIn(0.12f, 0.96f)
                        val angleRad = (mosque.bearingDegrees - 90.0) * PI / 180.0
                        val px = center.x + (maxRadius * ratio * cos(angleRad)).toFloat()
                        val py = center.y + (maxRadius * ratio * sin(angleRad)).toFloat()
                        val isSelected = mosque.id == selectedMosque?.id

                        if (isSelected) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.35f),
                                radius = 14.dp.toPx(),
                                center = Offset(px, py)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 8.dp.toPx(),
                                center = Offset(px, py)
                            )
                        } else {
                            drawCircle(
                                color = MintAccent,
                                radius = 5.5.dp.toPx(),
                                center = Offset(px, py)
                            )
                        }
                    }

                    // User center dot
                    drawCircle(
                        color = Color.White,
                        radius = 6.dp.toPx(),
                        center = center
                    )
                    drawCircle(
                        color = GoldLuminous,
                        radius = 3.5.dp.toPx(),
                        center = center
                    )
                }

                Text(
                    text = if (isBengali) "উ" else "N",
                    color = EmeraldLightTint,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
                Text(
                    text = if (isBengali) "দ" else "S",
                    color = EmeraldLightTint.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
                Text(
                    text = if (isBengali) "পূ" else "E",
                    color = EmeraldLightTint.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
                Text(
                    text = if (isBengali) "প" else "W",
                    color = EmeraldLightTint.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
            }

            if (selectedMosque != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = Color.White.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedMosque.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${Formatters.formatDistance(selectedMosque.distanceMeters, isBengali)} • ${Formatters.formatCardinalDirection(selectedMosque.bearingDegrees, isBengali)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MintAccent
                            )
                        }
                        Text(
                            text = Formatters.formatWalkingMinutes(selectedMosque.distanceMeters, isBengali),
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldLuminous
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MosqueItemCard(
    mosque: MosquePlace,
    isSelected: Boolean,
    isBengali: Boolean,
    onSelect: () -> Unit,
    onDirections: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 3.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("mosque_card_${mosque.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Mosque,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mosque.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!mosque.address.isNullOrBlank()) {
                    Text(
                        text = mosque.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = Formatters.formatDistance(mosque.distanceMeters, isBengali),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "• ${Formatters.formatWalkingMinutes(mosque.distanceMeters, isBengali)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• ${Formatters.formatCardinalDirection(mosque.bearingDegrees, isBengali)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            OutlinedButton(
                onClick = onDirections,
                modifier = Modifier.testTag("mosque_directions_${mosque.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Directions,
                    contentDescription = if (isBengali) "দিকনির্দেশনা" else "Directions",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun openNearbyMosquesInMaps(
    context: android.content.Context,
    latitude: Double,
    longitude: Double
) {
    val geoUri = Uri.parse("geo:$latitude,$longitude?q=mosque")
    val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
    if (mapIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(mapIntent)
    } else {
        val webUri = Uri.parse("https://www.google.com/maps/search/mosque/@$latitude,$longitude,15z")
        context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
    }
}

