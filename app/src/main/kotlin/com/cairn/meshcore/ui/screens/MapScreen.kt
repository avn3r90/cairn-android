package com.cairn.meshcore.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.cairn.meshcore.data.geo.GeoHelpers
import com.cairn.meshcore.data.local.AppPreferences
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.protocol.ContactType
import com.cairn.meshcore.protocol.MeshCoreConstants
import com.cairn.meshcore.protocol.SelfInfo
import com.cairn.meshcore.ui.theme.CairnRadii
import com.cairn.meshcore.ui.theme.LocalCairnColors
import com.cairn.meshcore.ui.theme.LocalCairnTypography
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.MapTileProviderArray
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.modules.IArchiveFile
import org.osmdroid.tileprovider.modules.MBTilesFileArchive
import org.osmdroid.tileprovider.modules.MapTileFileArchiveProvider
import org.osmdroid.tileprovider.modules.MapTileModuleProviderBase
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File
import java.io.FileInputStream

data class MessageRoutePreview(
    val title: String,
    val pathHex: String,
    val pathHashBytes: Int,
    val peerLat: Double?,
    val peerLon: Double?,
    val readableRoute: String,
    val altPaths: List<String> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    contacts: List<ContactEntity>,
    selfInfo: SelfInfo?,
    prefs: AppPreferences,
    focusedContactKey: String?,
    highlightedRoute: MessageRoutePreview? = null,
    isPolish: Boolean,
    onConsumeFocus: () -> Unit,
    onClearHighlightedRoute: () -> Unit = {},
    onSetTileSource: (String) -> Unit,
    onSetOfflinePath: (String) -> Unit,
    onToggleRoutes: (Boolean) -> Unit,
    onToggleOnlyFavorites: (Boolean) -> Unit,
    onOpenChat: (ContactEntity) -> Unit,
    onToggleFavorite: (ContactEntity) -> Unit,
    onDiscoverPath: (ContactEntity) -> Unit,
    onResetPath: (ContactEntity) -> Unit,
    onTracePath: (ContactEntity?) -> Unit,
    onShareZeroHop: (ContactEntity) -> Unit,
    onRemoveContact: (ContactEntity) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedNode by remember { mutableStateOf<ContactEntity?>(null) }
    var focusSelfBadge by remember { mutableStateOf(false) }
    var showSourceSheet by remember { mutableStateOf(false) }
    var showLabels by remember { mutableStateOf(false) }
    var animSteps by remember { mutableStateOf<List<Pair<GeoPoint, String>>>(emptyList()) }
    var isAnimPlaying by remember(highlightedRoute) { mutableStateOf(highlightedRoute != null) }
    var activeAnimLabel by remember(highlightedRoute) { mutableStateOf("") }
    var selectedRouteIdx by remember(highlightedRoute) { mutableIntStateOf(0) }
    var animSeg by remember(highlightedRoute, selectedRouteIdx) { mutableIntStateOf(0) }
    var animStep by remember(highlightedRoute, selectedRouteIdx) { mutableIntStateOf(0) }
    var animResetNonce by remember(highlightedRoute) { mutableIntStateOf(0) }
    var followPacketCamera by remember(highlightedRoute) { mutableStateOf(false) }
    var routeBoundsPoints by remember(highlightedRoute, selectedRouteIdx) { mutableStateOf<List<GeoPoint>>(emptyList()) }
    val allRouteHexes = remember(highlightedRoute) {
        if (highlightedRoute == null) emptyList()
        else listOf(highlightedRoute.pathHex) + highlightedRoute.altPaths
    }

    val geoContacts = remember(contacts, prefs.mapShowOnlyFavorites) {
        contacts.filter {
            it.latitude != null && it.longitude != null &&
                (!prefs.mapShowOnlyFavorites || (it.flags and MeshCoreConstants.CONTACT_FLAG_FAVORITE) != 0)
        }
    }

    LaunchedEffect(Unit) {
        Configuration.getInstance().userAgentValue = "CairnMeshCoreAndroid/0.0.2"
        Configuration.getInstance().load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
    }

    val mapView = remember {
        MapView(context).apply {
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(12.0)
            val initPoint = if (selfInfo != null && (selfInfo.latitude != 0.0 || selfInfo.longitude != 0.0)) {
                GeoPoint(selfInfo.latitude, selfInfo.longitude)
            } else {
                GeoPoint(49.2850, 19.9610)
            }
            controller.setCenter(initPoint)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            mapView.onDetach()
        }
    }

    // Update tile provider when source or path changes
    LaunchedEffect(prefs.mapTileSource, prefs.offlineTilesPath) {
        applyTileSource(context, mapView, prefs.mapTileSource, prefs.offlineTilesPath)
    }

    // Center on focused contact (or own GPS fix) if requested
    LaunchedEffect(focusedContactKey, contacts, selfInfo) {
        if (focusedContactKey == "SELF") {
            if (selfInfo != null && (selfInfo.latitude != 0.0 || selfInfo.longitude != 0.0)) {
                mapView.controller.animateTo(GeoPoint(selfInfo.latitude, selfInfo.longitude))
                mapView.controller.setZoom(14.5)
                selectedNode = null
                focusSelfBadge = true
            }
            onConsumeFocus()
        } else if (focusedContactKey != null) {
            val target = contacts.firstOrNull { it.publicKeyHex == focusedContactKey }
            if (target?.latitude != null && target.longitude != null) {
                mapView.controller.animateTo(GeoPoint(target.latitude, target.longitude))
                mapView.controller.setZoom(14.5)
                selectedNode = target
                focusSelfBadge = false
            }
            onConsumeFocus()
        }
    }

    // Dedicated overlays for packet route animation (updated smoothly without clearing map)
    val animTrailLine = remember { Polyline() }
    val animPacketMarker = remember(mapView) { Marker(mapView) }

    // Redraw overlays when nodes, routes, or theme colors change
    LaunchedEffect(geoContacts, selfInfo, prefs.mapShowRoutes, highlightedRoute, showLabels, c.themeId, selectedRouteIdx, selectedNode, focusSelfBadge) {
        mapView.overlays.clear()

        val selfPoint = if (selfInfo != null && (selfInfo.latitude != 0.0 || selfInfo.longitude != 0.0)) {
            GeoPoint(selfInfo.latitude, selfInfo.longitude)
        } else null

        val nextAnimSteps = mutableListOf<Pair<GeoPoint, String>>()

        if (highlightedRoute != null) {
            val allRoutePts = mutableListOf<GeoPoint>()
            val activeIdx = selectedRouteIdx.coerceIn(0, (allRouteHexes.size - 1).coerceAtLeast(0))
            val activePathHex = allRouteHexes.getOrNull(activeIdx) ?: highlightedRoute.pathHex

            // Draw non-selected paths first in muted grey
            allRouteHexes.forEachIndexed { idx, otherHex ->
                if (idx == activeIdx) return@forEachIndexed
                val altPts = mutableListOf<GeoPoint>()
                if (highlightedRoute.peerLat != null && highlightedRoute.peerLon != null) {
                    altPts.add(GeoPoint(highlightedRoute.peerLat, highlightedRoute.peerLon))
                }
                GeoHelpers.resolveRawPathHops(
                    pathHex = otherHex,
                    pathHashBytes = highlightedRoute.pathHashBytes,
                    allContacts = contacts,
                    anchorLat = highlightedRoute.peerLat ?: selfPoint?.latitude,
                    anchorLon = highlightedRoute.peerLon ?: selfPoint?.longitude
                ).forEach { (_, hopContact) ->
                    if (hopContact?.latitude != null && hopContact.longitude != null) {
                        val pt = GeoPoint(hopContact.latitude, hopContact.longitude)
                        altPts.add(pt)
                        val altDot = Marker(mapView).apply {
                            position = pt
                            title = hopContact.name
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            icon = createCairnDotDrawable(
                                context = context,
                                fillColor = c.textDim.toArgb(),
                                borderColor = c.surface.toArgb(),
                                sizeDp = 10f
                            )
                        }
                        mapView.overlays.add(altDot)
                    }
                }
                if (selfPoint != null) altPts.add(selfPoint)
                if (altPts.size >= 2) {
                    val altLine = Polyline().apply {
                        setPoints(altPts)
                        outlinePaint.color = c.textDim.copy(alpha = 0.65f).toArgb()
                        outlinePaint.strokeWidth = 5f
                    }
                    mapView.overlays.add(altLine)
                    allRoutePts.addAll(altPts)
                }
            }

            // Draw selected path on top in bright warning/accent color
            val pts = mutableListOf<GeoPoint>()
            if (highlightedRoute.peerLat != null && highlightedRoute.peerLon != null) {
                pts.add(GeoPoint(highlightedRoute.peerLat, highlightedRoute.peerLon))
            }
            val resolvedHops = GeoHelpers.resolveRawPathHops(
                pathHex = activePathHex,
                pathHashBytes = highlightedRoute.pathHashBytes,
                allContacts = contacts,
                anchorLat = highlightedRoute.peerLat ?: selfPoint?.latitude,
                anchorLon = highlightedRoute.peerLon ?: selfPoint?.longitude
            )
            resolvedHops.forEachIndexed { idx, (prefix, hopContact) ->
                if (hopContact?.latitude != null && hopContact.longitude != null) {
                    val hopPt = GeoPoint(hopContact.latitude, hopContact.longitude)
                    pts.add(hopPt)
                    nextAnimSteps.add(hopPt to hopContact.name)
                    val hopMarker = Marker(mapView).apply {
                        position = hopPt
                        title = "${idx + 1}. ${hopContact.name} ($prefix)"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = createCairnNodeDrawable(
                            context = context,
                            label = "#${idx + 1} ${hopContact.name}",
                            bgColor = c.surface.toArgb(),
                            borderColor = c.warn.toArgb(),
                            textColor = c.warn.toArgb()
                        )
                    }
                    mapView.overlays.add(hopMarker)
                }
            }
            if (selfPoint != null) {
                pts.add(selfPoint)
                nextAnimSteps.add(selfPoint to (selfInfo?.nodeName ?: "Companion"))
            }
            if (pts.size >= 2) {
                val hl = Polyline().apply {
                    setPoints(pts)
                    outlinePaint.color = c.warn.copy(alpha = 0.45f).toArgb()
                    outlinePaint.strokeWidth = 8f
                }
                mapView.overlays.add(hl)
                allRoutePts.addAll(pts)
            }
            if (allRoutePts.size >= 2) {
                routeBoundsPoints = allRoutePts.toList()
                if (!followPacketCamera) {
                    mapView.zoomToBoundingBox(BoundingBox.fromGeoPoints(allRoutePts), true, 140)
                }
            } else if (pts.size == 1) {
                routeBoundsPoints = pts.toList()
                mapView.controller.animateTo(pts.first())
                mapView.controller.setZoom(14.0)
            } else {
                routeBoundsPoints = emptyList()
            }
        } else {
            routeBoundsPoints = emptyList()
        }
        animSteps = nextAnimSteps

        if (highlightedRoute == null && prefs.mapShowRoutes && selfPoint != null) {
            geoContacts.forEach { node ->
                val nodePt = GeoPoint(node.latitude!!, node.longitude!!)
                val hops = GeoHelpers.resolvePathHops(node, contacts)
                val polyPoints = mutableListOf(selfPoint)
                hops.forEach { (_, hopContact) ->
                    if (hopContact?.latitude != null && hopContact.longitude != null) {
                        polyPoints.add(GeoPoint(hopContact.latitude, hopContact.longitude))
                    }
                }
                polyPoints.add(nodePt)

                val line = Polyline().apply {
                    setPoints(polyPoints)
                    outlinePaint.color = if (node.outPathLen == 0xFF) {
                        c.textSecondary.copy(alpha = 0.45f).toArgb()
                    } else {
                        c.accent.copy(alpha = 0.85f).toArgb()
                    }
                    outlinePaint.strokeWidth = if (node.outPathLen == 0xFF) 3f else 5f
                }
                mapView.overlays.add(line)
            }
        }

        if (selfPoint != null) {
            val selfMarker = Marker(mapView).apply {
                position = selfPoint
                title = selfInfo?.nodeName ?: "Mój węzeł"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = if (showLabels || highlightedRoute != null || focusSelfBadge) {
                    createCairnNodeDrawable(
                        context = context,
                        label = selfInfo?.nodeName ?: "JA",
                        bgColor = c.surface.toArgb(),
                        borderColor = c.accent.toArgb(),
                        textColor = c.accent.toArgb()
                    )
                } else {
                    createCairnDotDrawable(
                        context = context,
                        fillColor = c.accent.toArgb(),
                        borderColor = c.surface.toArgb(),
                        sizeDp = 18f
                    )
                }
            }
            mapView.overlays.add(selfMarker)
        }

        if (highlightedRoute == null) {
            val orderedContacts = geoContacts.sortedBy { if (it.publicKeyHex == selectedNode?.publicKeyHex) 1 else 0 }
            orderedContacts.forEach { node ->
                val isSelected = selectedNode?.publicKeyHex == node.publicKeyHex
                val type = ContactType.fromCode(node.typeCode)
                val badgeColor = when (type) {
                    ContactType.REPEATER -> c.warn
                    ContactType.ROOM -> c.tabChats
                    ContactType.SENSOR -> c.ok
                    else -> c.tabNodes
                }
                val marker = Marker(mapView).apply {
                    position = GeoPoint(node.latitude!!, node.longitude!!)
                    title = node.name
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = if (showLabels || isSelected) {
                        createCairnNodeDrawable(
                            context = context,
                            label = if (isSelected) node.name.take(24) else node.name.take(12),
                            bgColor = c.surface.toArgb(),
                            borderColor = badgeColor.toArgb(),
                            textColor = if (isSelected) badgeColor.toArgb() else c.textPrimary.toArgb()
                        )
                    } else {
                        createCairnDotDrawable(
                            context = context,
                            fillColor = badgeColor.toArgb(),
                            borderColor = c.surface.toArgb(),
                            sizeDp = 14f
                        )
                    }
                    setOnMarkerClickListener { _, _ ->
                        focusSelfBadge = false
                        selectedNode = node
                        true
                    }
                }
                mapView.overlays.add(marker)
            }
        }

        if (highlightedRoute != null && animSteps.size >= 2) {
            animTrailLine.outlinePaint.color = c.warn.toArgb()
            animTrailLine.outlinePaint.strokeWidth = 10f
            animPacketMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            animPacketMarker.icon = createCairnDotDrawable(
                context = context,
                fillColor = c.warn.toArgb(),
                borderColor = android.graphics.Color.WHITE,
                sizeDp = 18f
            )
            mapView.overlays.add(animTrailLine)
            mapView.overlays.add(animPacketMarker)
        }

        mapView.invalidate()
    }

    // Animate packet travel from first known RPT to companion
    LaunchedEffect(highlightedRoute, animSteps, isAnimPlaying, animResetNonce, followPacketCamera) {
        if (highlightedRoute == null || animSteps.size < 2) return@LaunchedEffect
        val points = animSteps.map { it.first }
        val steps = 26
        val initSeg = animSeg.coerceIn(0, points.lastIndex - 1)
        val initStep = animStep.coerceIn(0, steps)
        val initT = initStep / steps.toFloat()
        val initStart = points[initSeg]
        val initEnd = points[initSeg + 1]
        val initPt = GeoPoint(
            initStart.latitude + (initEnd.latitude - initStart.latitude) * initT,
            initStart.longitude + (initEnd.longitude - initStart.longitude) * initT
        )
        activeAnimLabel = "${animSteps[initSeg].second} → ${animSteps[initSeg + 1].second}"
        animPacketMarker.position = initPt
        animPacketMarker.icon = createCairnNodeDrawable(
            context = context,
            label = "▶ ${animSteps[initSeg].second.take(10)} → ${animSteps[initSeg + 1].second.take(10)}",
            bgColor = c.warn.toArgb(),
            borderColor = android.graphics.Color.WHITE,
            textColor = android.graphics.Color.BLACK
        )
        animTrailLine.setPoints(points.subList(0, initSeg + 1) + initPt)
        if (followPacketCamera) {
            if (mapView.zoomLevelDouble < 12.0) mapView.controller.setZoom(12.5)
            mapView.controller.setCenter(initPt)
        }
        mapView.invalidate()

        while (isAnimPlaying) {
            for (seg in animSeg.coerceIn(0, points.lastIndex - 1) until points.lastIndex) {
                if (!isAnimPlaying) break
                animSeg = seg
                val start = points[seg]
                val end = points[seg + 1]
                val fromName = animSteps[seg].second
                val toName = animSteps[seg + 1].second
                activeAnimLabel = "$fromName → $toName"
                animPacketMarker.icon = createCairnNodeDrawable(
                    context = context,
                    label = "▶ ${fromName.take(10)} → ${toName.take(10)}",
                    bgColor = c.warn.toArgb(),
                    borderColor = android.graphics.Color.WHITE,
                    textColor = android.graphics.Color.BLACK
                )
                val startStep = if (seg == animSeg) animStep.coerceIn(0, steps) else 0
                for (step in startStep..steps) {
                    if (!isAnimPlaying) break
                    animStep = step
                    val tFrac = step / steps.toFloat()
                    val lat = start.latitude + (end.latitude - start.latitude) * tFrac
                    val lon = start.longitude + (end.longitude - start.longitude) * tFrac
                    val curPt = GeoPoint(lat, lon)
                    animPacketMarker.position = curPt
                    animTrailLine.setPoints(points.subList(0, seg + 1) + curPt)
                    if (followPacketCamera) {
                        mapView.controller.setCenter(curPt)
                    }
                    mapView.invalidate()
                    kotlinx.coroutines.delay(38L)
                }
                if (isAnimPlaying) animStep = 0
            }
            if (isAnimPlaying) {
                animSeg = 0
                animStep = 0
                kotlinx.coroutines.delay(850L)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        )

        // Top-left floating status & tile source pill
        val sourceLabel = when (prefs.mapTileSource) {
            "OFFLINE_DIR" -> "Offline PNG"
            "OFFLINE_MBTILES" -> "MBTiles"
            else -> "OSM Online"
        }
        Surface(
            shape = RoundedCornerShape(CairnRadii.sm),
            color = c.surface.copy(alpha = 0.92f),
            border = BorderStroke(1.5.dp, c.tabMap),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(CairnRadii.sm))
                .clickable { showSourceSheet = true }
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    text = "$sourceLabel · ${geoContacts.size} GPS",
                    style = t.labelCaps,
                    color = c.tabMap
                )
                Text(
                    text = if (isPolish) "Zmień źródło mapy" else "Change tile source",
                    style = t.monoData,
                    color = c.textSecondary
                )
            }
        }

        // Top-right floating controls: Routes, Favorites, Fit bounds
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            MapFloatingButton(
                label = if (isPolish) "Trasy" else "Routes",
                active = prefs.mapShowRoutes,
                activeColor = c.accent,
                onClick = { onToggleRoutes(!prefs.mapShowRoutes) }
            )
            MapFloatingButton(
                label = if (isPolish) "Nazwy" else "Labels",
                active = showLabels,
                activeColor = c.tabNodes,
                onClick = { showLabels = !showLabels }
            )
            MapFloatingButton(
                label = "★",
                active = prefs.mapShowOnlyFavorites,
                activeColor = c.warn,
                onClick = { onToggleOnlyFavorites(!prefs.mapShowOnlyFavorites) }
            )
            MapFloatingButton(
                label = if (isPolish) "Dopasuj" else "Fit",
                active = false,
                activeColor = c.tabMap,
                onClick = {
                    val pts = mutableListOf<GeoPoint>()
                    if (selfInfo != null && (selfInfo.latitude != 0.0 || selfInfo.longitude != 0.0)) pts.add(GeoPoint(selfInfo.latitude, selfInfo.longitude))
                    geoContacts.forEach { pts.add(GeoPoint(it.latitude!!, it.longitude!!)) }
                    if (pts.size == 1) {
                        mapView.controller.animateTo(pts.first())
                        mapView.controller.setZoom(14.0)
                    } else if (pts.size > 1) {
                        val box = BoundingBox.fromGeoPoints(pts)
                        mapView.zoomToBoundingBox(box, true, 120)
                    }
                }
            )
        }

        if (highlightedRoute != null) {
            Surface(
                shape = RoundedCornerShape(CairnRadii.sm),
                color = c.surface.copy(alpha = 0.95f),
                border = BorderStroke(1.5.dp, c.warn),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = highlightedRoute.title,
                                style = t.labelCaps,
                                color = c.warn
                            )
                            val activeHex = allRouteHexes.getOrNull(selectedRouteIdx) ?: highlightedRoute.pathHex
                            val activeReadable = remember(activeHex, highlightedRoute.pathHashBytes, contacts) {
                                GeoHelpers.formatRouteReadable(activeHex, highlightedRoute.pathHashBytes, contacts)
                                    .ifBlank { highlightedRoute.readableRoute }
                            }
                            Text(
                                text = activeReadable,
                                style = t.monoData,
                                color = c.textPrimary
                            )
                            if (activeAnimLabel.isNotEmpty()) {
                                Text(
                                    text = "▶ $activeAnimLabel",
                                    style = t.monoData,
                                    color = c.accent
                                )
                            }
                        }
                        Text(
                            text = "✕",
                            style = t.titleCard,
                            color = c.warn,
                            modifier = Modifier
                                .clickable { onClearHighlightedRoute() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MapFloatingButton(
                            label = if (isAnimPlaying) {
                                if (isPolish) "⏸ Pauza" else "⏸ Pause"
                            } else {
                                if (isPolish) "▶ Start" else "▶ Play"
                            },
                            active = isAnimPlaying,
                            activeColor = c.warn,
                            onClick = { isAnimPlaying = !isAnimPlaying }
                        )
                        MapFloatingButton(
                            label = "⏹ Stop",
                            active = false,
                            activeColor = c.danger,
                            onClick = {
                                isAnimPlaying = false
                                animSeg = 0
                                animStep = 0
                                animResetNonce++
                            }
                        )
                        if (animSteps.size >= 2) {
                            MapFloatingButton(
                                label = "⏮",
                                active = false,
                                activeColor = c.tabMap,
                                onClick = {
                                    isAnimPlaying = false
                                    animSeg = (animSeg - 1).coerceAtLeast(0)
                                    animStep = 0
                                    followPacketCamera = true
                                    animResetNonce++
                                }
                            )
                            MapFloatingButton(
                                label = "⏭",
                                active = false,
                                activeColor = c.tabMap,
                                onClick = {
                                    isAnimPlaying = false
                                    animSeg = (animSeg + 1).coerceAtMost((animSteps.lastIndex - 1).coerceAtLeast(0))
                                    animStep = 0
                                    followPacketCamera = true
                                    animResetNonce++
                                }
                            )
                            MapFloatingButton(
                                label = if (isPolish) "Śledź" else "Follow",
                                active = followPacketCamera,
                                activeColor = c.accent,
                                onClick = { followPacketCamera = !followPacketCamera }
                            )
                        }
                        if (routeBoundsPoints.size >= 2) {
                            MapFloatingButton(
                                label = if (isPolish) "Dopasuj" else "Fit",
                                active = !followPacketCamera,
                                activeColor = c.tabMap,
                                onClick = {
                                    followPacketCamera = false
                                    mapView.zoomToBoundingBox(BoundingBox.fromGeoPoints(routeBoundsPoints), true, 140)
                                }
                            )
                        }
                        if (allRouteHexes.size > 1) {
                            allRouteHexes.forEachIndexed { idx, _ ->
                                val label = if (idx == 0) {
                                    if (isPolish) "Główna" else "Main"
                                } else {
                                    "Alt $idx"
                                }
                                MapFloatingButton(
                                    label = label,
                                    active = selectedRouteIdx == idx,
                                    activeColor = c.accent,
                                    onClick = {
                                        selectedRouteIdx = idx
                                        animSeg = 0
                                        animStep = 0
                                        animResetNonce++
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedNode?.let { node ->
        val latest = contacts.firstOrNull { it.publicKeyHex == node.publicKeyHex } ?: node
        NodeDetailSheet(
            node = latest,
            allContacts = contacts,
            selfInfo = selfInfo,
            isPolish = isPolish,
            onDismiss = { selectedNode = null },
            onOpenChat = {
                selectedNode = null
                onOpenChat(latest)
            },
            onShowOnMap = { selectedNode = null },
            onToggleFavorite = { onToggleFavorite(latest) },
            onDiscoverPath = { onDiscoverPath(latest) },
            onResetPath = { onResetPath(latest) },
            onTracePath = { onTracePath(latest) },
            onShareZeroHop = { onShareZeroHop(latest) },
            onShowQr = {},
            onRemove = {
                selectedNode = null
                onRemoveContact(latest)
            }
        )
    }

    if (showSourceSheet) {
        MapTileSourceSheet(
            currentSource = prefs.mapTileSource,
            currentPath = prefs.offlineTilesPath,
            isPolish = isPolish,
            onDismiss = { showSourceSheet = false },
            onSelect = { source, path ->
                onSetTileSource(source)
                onSetOfflinePath(path)
                showSourceSheet = false
            }
        )
    }
}

@Composable
private fun MapFloatingButton(
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    Surface(
        shape = RoundedCornerShape(CairnRadii.sm),
        color = if (active) activeColor.copy(alpha = 0.25f) else c.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.5.dp, if (active) activeColor else c.border),
        modifier = Modifier
            .height(42.dp)
            .clip(RoundedCornerShape(CairnRadii.sm))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = t.labelCaps,
                color = if (active) activeColor else c.textPrimary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapTileSourceSheet(
    currentSource: String,
    currentPath: String,
    isPolish: Boolean,
    onDismiss: () -> Unit,
    onSelect: (String, String) -> Unit
) {
    val c = LocalCairnColors.current
    val t = LocalCairnTypography.current
    var source by remember { mutableStateOf(currentSource) }
    var path by remember { mutableStateOf(currentPath) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        contentColor = c.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isPolish) "Źródło kafelków mapy" else "Map tile source",
                style = t.titlePage,
                color = c.tabMap
            )
            val modes = listOf(
                "OSM_ONLINE" to "OSM Online (bez klucza API)",
                "OFFLINE_DIR" to "Offline katalog {z}/{x}/{y}.png",
                "OFFLINE_MBTILES" to "Offline plik .mbtiles"
            )
            modes.forEach { (id, label) ->
                val active = source == id
                Surface(
                    shape = RoundedCornerShape(CairnRadii.sm),
                    color = if (active) c.tabMap.copy(alpha = 0.18f) else c.surfaceAlt,
                    border = BorderStroke(1.5.dp, if (active) c.tabMap else c.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CairnRadii.sm))
                        .clickable { source = id }
                ) {
                    Text(
                        text = label,
                        style = t.titleCard,
                        color = if (active) c.tabMap else c.textPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (source != "OSM_ONLINE") {
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = {
                        Text(
                            text = if (source == "OFFLINE_MBTILES") {
                                "Ścieżka do pliku .mbtiles (np. /sdcard/Maps/tatry.mbtiles)"
                            } else {
                                "Ścieżka do katalogu {z}/{x}/{y}.png"
                            },
                            style = t.bodySmall
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.tabMap,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                onClick = { onSelect(source, path.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = c.tabMap, contentColor = c.onAccent),
                shape = RoundedCornerShape(CairnRadii.sm),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(if (isPolish) "Zastosuj" else "Apply", style = t.titleCard)
            }
        }
    }
}

private fun applyTileSource(context: Context, mapView: MapView, source: String, path: String) {
    when (source) {
        "OFFLINE_MBTILES" -> {
            val file = File(path)
            if (file.exists() && file.isFile) {
                val archive = MBTilesFileArchive.getDatabaseFileArchive(file)
                val tileSrc = XYTileSource("MBTiles", 0, 19, 256, ".png", arrayOf())
                val provider = MapTileProviderArray(
                    tileSrc,
                    SimpleRegisterReceiver(context),
                    arrayOf(MapTileFileArchiveProvider(SimpleRegisterReceiver(context), tileSrc, arrayOf<IArchiveFile>(archive)))
                )
                mapView.setUseDataConnection(false)
                mapView.tileProvider = provider
                mapView.setTileSource(tileSrc)
                return
            }
        }
        "OFFLINE_DIR" -> {
            val dir = File(path)
            if (dir.exists() && dir.isDirectory) {
                val tileSrc = XYTileSource("OfflineDir", 0, 19, 256, ".png", arrayOf())
                val dirProvider = DirectoryTileModuleProvider(dir)
                val provider = MapTileProviderArray(
                    tileSrc,
                    SimpleRegisterReceiver(context),
                    arrayOf(dirProvider)
                )
                mapView.setUseDataConnection(false)
                mapView.tileProvider = provider
                mapView.setTileSource(tileSrc)
                return
            }
        }
    }
    mapView.setUseDataConnection(true)
    mapView.tileProvider = MapTileProviderBasic(context)
    mapView.setTileSource(TileSourceFactory.MAPNIK)
}

private class DirectoryTileModuleProvider(
    private val rootDir: File
) : MapTileModuleProviderBase(2, 16) {

    override fun getUsesDataConnection(): Boolean = false
    override fun getName(): String = "CairnOfflineDir"
    override fun getThreadGroupName(): String = "cairn-offline-dir"
    override fun getMinimumZoomLevel(): Int = 0
    override fun getMaximumZoomLevel(): Int = 19
    override fun setTileSource(tileSource: ITileSource?) = Unit

    override fun getTileLoader(): TileLoader = object : TileLoader() {
        override fun loadTile(pMapTileIndex: Long): Drawable? {
            val z = MapTileIndex.getZoom(pMapTileIndex)
            val x = MapTileIndex.getX(pMapTileIndex)
            val y = MapTileIndex.getY(pMapTileIndex)
            val file = File(rootDir, "$z/$x/$y.png")
            if (!file.exists()) return null
            return FileInputStream(file).use { input ->
                Drawable.createFromStream(input, file.absolutePath)
            }
        }
    }
}

private fun createCairnNodeDrawable(
    context: Context,
    label: String,
    bgColor: Int,
    borderColor: Int,
    textColor: Int
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = 11f * density
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val padH = 8f * density
    val padV = 4f * density
    val textW = textPaint.measureText(label)
    val w = (textW + padH * 2).toInt().coerceAtLeast((36 * density).toInt())
    val h = (24f * density).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val rect = RectF(1.5f * density, 1.5f * density, w - 1.5f * density, h - 1.5f * density)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }
    canvas.drawRoundRect(rect, 5f * density, 5f * density, bgPaint)
    canvas.drawRoundRect(rect, 5f * density, 5f * density, borderPaint)
    canvas.drawText(label, (w - textW) / 2f, h / 2f + 4f * density, textPaint)
    return BitmapDrawable(context.resources, bmp)
}

private fun createCairnDotDrawable(
    context: Context,
    fillColor: Int,
    borderColor: Int,
    sizeDp: Float
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val px = (sizeDp * density).toInt().coerceAtLeast(16)
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = px / 2f
    val cy = px / 2f
    val r = px / 2f - 2f * density
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
    }
    canvas.drawCircle(cx, cy, r, fillPaint)
    canvas.drawCircle(cx, cy, r, strokePaint)
    return BitmapDrawable(context.resources, bmp)
}
