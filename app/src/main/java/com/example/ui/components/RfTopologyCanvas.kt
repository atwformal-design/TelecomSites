package com.example.ui.components

import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.InterferenceAnalyzer
import com.example.data.InterferenceReport
import com.example.data.InterferenceRisk
import com.example.ui.theme.LocalDarkTheme
import com.example.ui.theme.tr
import com.example.util.LocationHelper

@Composable
fun RfTopologyCanvasCard(
    report: InterferenceReport,
    isEn: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalDarkTheme.current
    var zoom by remember(report.center, report.radiusMeters) { mutableFloatStateOf(1f) }
    var panOffset by remember(report.center, report.radiusMeters) { mutableStateOf(Offset.Zero) }

    val gridColor = if (isDark) Color(0xFF334354) else Color(0xFFBAC7D6)
    val labelArgb = (if (isDark) Color(0xFFB5C4D4) else Color(0xFF47586A)).toArgb()
    val centerColor = if (isDark) Color(0xFF5FA8F0) else Color(0xFF1F6BC1)
    val plannedColor = if (isDark) Color(0xFF38D3F5) else Color(0xFF0077B6)
    val badgeBgColor = if (isDark) Color(0xFF0B1118).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.92f)
    val canvasBg = if (isDark) Color(0xFF111821) else Color(0xFFE7EDF4)

    val textPaint = remember(labelArgb) {
        Paint().apply {
            color = labelArgb
            isAntiAlias = true
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
    }
    val bandPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textSize = 22f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
    }
    val badgeFillPaint = remember(badgeBgColor) {
        Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
            color = badgeBgColor.toArgb()
        }
    }
    val badgeStrokePaint = remember {
        Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
    }
    val pinTextPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.WHITE
            textSize = 22f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("rf_topology_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (report.plannedLink != null) {
                            tr("مسار اللينك وتقاطعات التردد وارتفاع الأنتينا", "Planned Path, Heights & Clearances")
                        } else {
                            tr("خريطة خطوط الربط والرادار", "RF Link Topology Radar")
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = tr(
                            "اسحب أو قرّب لملاحظة الفاصل الرأسي ΔH والترددات فوق الخطوط",
                            "Pinch or drag to inspect vertical clearance ΔH & frequencies"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { zoom = (zoom - 0.35f).coerceAtLeast(0.7f) },
                        modifier = Modifier.testTag("rf_zoom_out")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = tr("تصغير", "Zoom out"),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { zoom = (zoom + 0.35f).coerceAtMost(4.0f) },
                        modifier = Modifier.testTag("rf_zoom_in")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = tr("تكبير", "Zoom in"),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            zoom = 1f
                            panOffset = Offset.Zero
                        },
                        modifier = Modifier.testTag("rf_zoom_reset")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = tr("إعادة ضبط", "Reset view"),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.0f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(canvasBg)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            zoom = (zoom * gestureZoom).coerceIn(0.7f, 4.0f)
                            panOffset += pan
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f + panOffset.x
                    val cy = size.height * 0.5f + panOffset.y
                    val maxPixelRadius = (minOf(size.width, size.height) * 0.44f) * zoom
                    val metersToPx = maxPixelRadius / report.radiusMeters.toFloat().coerceAtLeast(100f)
                    val nc = drawContext.canvas.nativeCanvas

                    // Crosshair axes
                    drawLine(
                        color = gridColor.copy(alpha = 0.55f),
                        start = Offset(cx - maxPixelRadius, cy),
                        end = Offset(cx + maxPixelRadius, cy),
                        strokeWidth = 1.5f
                    )
                    drawLine(
                        color = gridColor.copy(alpha = 0.55f),
                        start = Offset(cx, cy - maxPixelRadius),
                        end = Offset(cx, cy + maxPixelRadius),
                        strokeWidth = 1.5f
                    )

                    // Concentric distance rings
                    val fractions = floatArrayOf(0.25f, 0.5f, 0.75f, 1.0f)
                    val ringDash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    for (frac in fractions) {
                        val rPx = maxPixelRadius * frac
                        drawCircle(
                            color = gridColor.copy(alpha = if (frac == 1.0f) 0.90f else 0.50f),
                            radius = rPx,
                            center = Offset(cx, cy),
                            style = Stroke(
                                width = if (frac == 1.0f) 2.2f else 1.3f,
                                pathEffect = if (frac < 1.0f) ringDash else null
                            )
                        )
                        val distLabel = LocationHelper.formatDistance(report.radiusMeters * frac, isEn)
                        nc.drawText(distLabel, cx, cy + rPx - 6f, textPaint)
                    }

                    // Cardinal compass labels
                    nc.drawText("N", cx, cy - maxPixelRadius + 24f, textPaint)
                    nc.drawText("S", cx, cy + maxPixelRadius - 26f, textPaint)
                    nc.drawText("E", cx + maxPixelRadius - 18f, cy - 8f, textPaint)
                    nc.drawText("W", cx - maxPixelRadius + 18f, cy - 8f, textPaint)

                    // Helper to draw a crisp frequency/height pill right above a line midpoint
                    fun drawBadgeAbove(label: String, x: Float, y: Float, strokeArgb: Int) {
                        if (label.isBlank()) return
                        if (x !in 24f..(size.width - 24f) || y !in 26f..(size.height - 16f)) return
                        val tw = bandPaint.measureText(label)
                        val padX = 10f
                        val halfW = tw * 0.5f + padX
                        val top = y - 34f
                        val bottom = y - 8f
                        badgeStrokePaint.color = strokeArgb
                        bandPaint.color = strokeArgb
                        nc.drawRoundRect(x - halfW, top, x + halfW, bottom, 8f, 8f, badgeFillPaint)
                        nc.drawRoundRect(x - halfW, top, x + halfW, bottom, 8f, 8f, badgeStrokePaint)
                        nc.drawText(label, x, bottom - 6f, bandPaint)
                    }

                    // 1. Draw existing microwave link lines first
                    val dashedHigh = PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f)
                    val dashedMed = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    for (hop in report.nearbyLinks) {
                        val link = hop.link
                        if (!link.hasSiteACoords || !link.hasSiteBCoords) continue
                        val (axM, ayM) = InterferenceAnalyzer.projectToLocalMeters(
                            report.center, link.siteALat!!, link.siteALng!!
                        )
                        val (bxM, byM) = InterferenceAnalyzer.projectToLocalMeters(
                            report.center, link.siteBLat!!, link.siteBLng!!
                        )
                        val pA = Offset(cx + (axM * metersToPx).toFloat(), cy - (ayM * metersToPx).toFloat())
                        val pB = Offset(cx + (bxM * metersToPx).toFloat(), cy - (byM * metersToPx).toFloat())

                        val lineColor = when {
                            hop.crossesPlannedLink -> hop.riskLevel.color
                            hop.nearPlannedLink -> InterferenceRisk.MEDIUM.color
                            else -> hop.riskLevel.color
                        }
                        val strokeW = when {
                            hop.crossesPlannedLink -> 6.5f
                            hop.riskLevel == InterferenceRisk.HIGH -> 5.2f
                            hop.riskLevel == InterferenceRisk.MEDIUM -> 4.2f
                            else -> 3.4f
                        }
                        drawLine(
                            color = lineColor.copy(alpha = if (hop.crossesPlannedLink) 0.96f else 0.85f),
                            start = pA,
                            end = pB,
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round,
                            pathEffect = when {
                                hop.crossesPlannedLink -> dashedHigh
                                hop.riskLevel == InterferenceRisk.HIGH -> dashedHigh
                                hop.riskLevel == InterferenceRisk.MEDIUM -> dashedMed
                                else -> null
                            }
                        )

                        drawCircle(color = lineColor, radius = 6.5f, center = pA)
                        drawCircle(color = lineColor, radius = 6.5f, center = pB)

                        // Frequency and height badge directly ABOVE the line midpoint
                        val freqText = link.formattedFrequencyDisplay()
                        val heightText = link.formattedHeightsDisplay()
                        val badgeLabel = when {
                            freqText.isNotBlank() && heightText.isNotBlank() -> "$freqText ($heightText)"
                            freqText.isNotBlank() -> freqText
                            heightText.isNotBlank() -> heightText
                            else -> ""
                        }
                        if (badgeLabel.isNotBlank()) {
                            val mx = (pA.x + pB.x) * 0.5f
                            val my = (pA.y + pB.y) * 0.5f
                            drawBadgeAbove(badgeLabel, mx, my, lineColor.toArgb())
                        }
                    }

                    // 2. Draw nearby site nodes
                    for (node in report.nearbySites) {
                        val (sxM, syM) = InterferenceAnalyzer.projectToLocalMeters(
                            report.center, node.site.latitude!!, node.site.longitude!!
                        )
                        val pt = Offset(cx + (sxM * metersToPx).toFloat(), cy - (syM * metersToPx).toFloat())
                        val opColor = node.site.operatorEnum.brandColor

                        if (node.isCoLocated) {
                            drawCircle(
                                color = InterferenceRisk.MEDIUM.color.copy(alpha = 0.35f),
                                radius = 17f,
                                center = pt,
                                style = Stroke(width = 2.5f)
                            )
                        }
                        drawCircle(color = Color.White, radius = 9.5f, center = pt)
                        drawCircle(color = opColor, radius = 7.0f, center = pt)
                    }

                    // 3. Draw proposed A ↔ B link path on top if present
                    val planned = report.plannedLink
                    if (planned != null) {
                        val (paM, paY) = InterferenceAnalyzer.projectToLocalMeters(
                            report.center, planned.pointA.latitude, planned.pointA.longitude
                        )
                        val (pbM, pbY) = InterferenceAnalyzer.projectToLocalMeters(
                            report.center, planned.pointB.latitude, planned.pointB.longitude
                        )
                        val pA = Offset(cx + (paM * metersToPx).toFloat(), cy - (paY * metersToPx).toFloat())
                        val pB = Offset(cx + (pbM * metersToPx).toFloat(), cy - (pbY * metersToPx).toFloat())

                        // Soft glow halo
                        drawLine(
                            color = plannedColor.copy(alpha = 0.28f),
                            start = pA,
                            end = pB,
                            strokeWidth = 14f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = plannedColor,
                            start = pA,
                            end = pB,
                            strokeWidth = 6.5f,
                            cap = StrokeCap.Round
                        )

                        // Draw crossing points with bold X markers and vertical clearance badges (ΔH)
                        for (cd in planned.crossingDetailsList) {
                            val (ixM, iyM) = cd.localMeters
                            val hit = Offset(cx + (ixM * metersToPx).toFloat(), cy - (iyM * metersToPx).toFloat())
                            val markerColor = when (cd.freqConflictType) {
                                "EXACT_COCHANNEL", "BAND_MATCH" -> InterferenceRisk.HIGH.color
                                "ADJACENT" -> InterferenceRisk.MEDIUM.color
                                else -> InterferenceRisk.LOW.color
                            }
                            drawCircle(color = Color.White, radius = 13f, center = hit)
                            drawCircle(color = markerColor, radius = 10.5f, center = hit)
                            val d = 5.2f
                            drawLine(Color.White, Offset(hit.x - d, hit.y - d), Offset(hit.x + d, hit.y + d), strokeWidth = 3.2f, cap = StrokeCap.Round)
                            drawLine(Color.White, Offset(hit.x + d, hit.y - d), Offset(hit.x - d, hit.y + d), strokeWidth = 3.2f, cap = StrokeCap.Round)

                            drawBadgeAbove(cd.clearanceLabel, hit.x, hit.y - 18f, markerColor.toArgb())
                        }

                        // Endpoint pins A and B
                        drawCircle(color = Color.White, radius = 18f, center = pA)
                        drawCircle(color = plannedColor, radius = 14.5f, center = pA)
                        nc.drawText("A", pA.x, pA.y + 8f, pinTextPaint)

                        drawCircle(color = Color.White, radius = 18f, center = pB)
                        drawCircle(color = plannedColor, radius = 14.5f, center = pB)
                        nc.drawText("B", pB.x, pB.y + 8f, pinTextPaint)

                        // Planned path distance & azimuth badge above midpoint
                        val mx = (pA.x + pB.x) * 0.5f
                        val my = (pA.y + pB.y) * 0.5f
                        val heightsText = if (planned.plannedHeightA != null || planned.plannedHeightB != null) {
                            " (A:${planned.plannedHeightA?.toInt() ?: 30}m B:${planned.plannedHeightB?.toInt() ?: 30}m)"
                        } else ""
                        val pathLabel = "${LocationHelper.formatDistance(planned.distanceMeters, isEn)} • ${planned.azimuthAB.toInt()}°$heightsText"
                        drawBadgeAbove(pathLabel, mx, my + 48f, plannedColor.toArgb())
                    } else {
                        // Draw center marker
                        drawCircle(
                            color = centerColor.copy(alpha = 0.22f),
                            radius = 22f,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 10.5f,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = centerColor,
                            radius = 7.5f,
                            center = Offset(cx, cy)
                        )
                    }
                }
            }
        }
    }
}
