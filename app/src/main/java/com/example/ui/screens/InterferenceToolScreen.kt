package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BandUsageStat
import com.example.data.InterferenceAnalyzer
import com.example.data.InterferenceFinding
import com.example.data.InterferenceReport
import com.example.data.InterferenceRisk
import com.example.data.NearbyLinkHop
import com.example.data.NearbySiteNode
import com.example.data.TelecomOperator
import com.example.data.TelecomSiteEntity
import com.example.ui.AnalysisMode
import com.example.ui.InterferenceUiState
import com.example.ui.components.RfTopologyCanvasCard
import com.example.ui.theme.LocalDarkTheme
import com.example.ui.theme.isEnglish
import com.example.ui.theme.tr
import com.example.util.LocationHelper
import java.util.Locale

private fun resolveRfGlowColor(operator: TelecomOperator?, isDark: Boolean): Color {
    return when (operator) {
        TelecomOperator.VODAFONE -> if (isDark) Color(0xFFE05E69) else Color(0xFFC43E4A)
        TelecomOperator.ORANGE -> if (isDark) Color(0xFFE68F40) else Color(0xFFCC7324)
        TelecomOperator.ETISALAT -> if (isDark) Color(0xFF3CB882) else Color(0xFF209464)
        TelecomOperator.WE -> if (isDark) Color(0xFF926CD4) else Color(0xFF7048B0)
        null -> if (isDark) Color(0xFF5A97D6) else Color(0xFF3F78B8)
    }
}

@Composable
fun InterferenceToolScreen(
    uiState: InterferenceUiState,
    onSetMode: (AnalysisMode) -> Unit,
    onSelectOperator: (TelecomOperator?) -> Unit,
    onSelectRadius: (Double) -> Unit,
    onCustomLocationChange: (String) -> Unit,
    onApplyCustomLocation: () -> Unit,
    onLinkAInputChange: (String) -> Unit,
    onLinkBInputChange: (String) -> Unit,
    onUseGpsForLinkA: () -> Unit,
    onAnalyzePlannedLink: () -> Unit,
    onRequestGpsLocation: () -> Unit,
    onOpenSite: (TelecomSiteEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val isEn = isEnglish()
    val isDark = LocalDarkTheme.current

    val animatedGlow = resolveRfGlowColor(uiState.selectedOperator, isDark)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Flat Ambient Header
        item {
            RfToolHeaderCard(
                uiState = uiState,
                animatedGlow = animatedGlow,
                isEn = isEn,
                onSetMode = onSetMode,
                onSelectOperator = onSelectOperator,
                onSelectRadius = onSelectRadius,
                onCustomLocationChange = onCustomLocationChange,
                onApplyCustomLocation = onApplyCustomLocation,
                onLinkAInputChange = onLinkAInputChange,
                onLinkBInputChange = onLinkBInputChange,
                onUseGpsForLinkA = onUseGpsForLinkA,
                onAnalyzePlannedLink = onAnalyzePlannedLink,
                onRequestGpsLocation = onRequestGpsLocation
            )
        }

        if (uiState.isAnalyzing) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = animatedGlow)
                }
            }
        } else if (uiState.mode == AnalysisMode.LINK_PATH && uiState.report?.plannedLink == null) {
            item {
                NoLocationPromptCard(
                    mode = AnalysisMode.LINK_PATH,
                    onRequestGpsLocation = onUseGpsForLinkA
                )
            }
        } else if (uiState.activeCenter == null) {
            item {
                NoLocationPromptCard(
                    mode = AnalysisMode.AREA,
                    onRequestGpsLocation = onRequestGpsLocation
                )
            }
        } else {
            val report = uiState.report
            if (report != null) {
                // Overall Verdict & KPIs
                item {
                    InterferenceVerdictCard(report = report, isEn = isEn)
                }

                // Interactive Topology Radar Canvas with link lines
                item {
                    RfTopologyCanvasCard(report = report, isEn = isEn)
                }

                // Detailed Interference Findings
                item {
                    SectionTitle(
                        text = tr("تحليل التداخل والملاحظات", "Interference Findings")
                    )
                }
                items(report.findings) { finding ->
                    FindingCard(finding = finding, isEn = isEn)
                }

                // Active Frequencies Breakdown
                if (report.bandStats.isNotEmpty()) {
                    item {
                        FrequencyBandsCard(
                            stats = report.bandStats,
                            totalLinks = report.nearbyLinks.size,
                            isEn = isEn
                        )
                    }
                }

                // Active Microwave Links in Range
                if (report.nearbyLinks.isNotEmpty()) {
                    item {
                        SectionTitle(
                            text = tr(
                                "لينكات المايكرويف في النطاق (${report.nearbyLinks.size})",
                                "Microwave Links in Range (${report.nearbyLinks.size})"
                            )
                        )
                    }
                    items(report.nearbyLinks.take(25), key = { "link_${it.link.id}" }) { hop ->
                        NearbyLinkRowCard(hop = hop, isEn = isEn)
                    }
                }

                // Nearby Sites
                if (report.nearbySites.isNotEmpty()) {
                    item {
                        SectionTitle(
                            text = tr(
                                "المواقع القريبة (${report.nearbySites.size})",
                                "Nearby Sites (${report.nearbySites.size})"
                            )
                        )
                    }
                    items(report.nearbySites.take(25), key = { "site_${it.site.id}" }) { node ->
                        NearbySiteRowCard(
                            node = node,
                            isEn = isEn,
                            onClick = { onOpenSite(node.site) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RfToolHeaderCard(
    uiState: InterferenceUiState,
    animatedGlow: Color,
    isEn: Boolean,
    onSetMode: (AnalysisMode) -> Unit,
    onSelectOperator: (TelecomOperator?) -> Unit,
    onSelectRadius: (Double) -> Unit,
    onCustomLocationChange: (String) -> Unit,
    onApplyCustomLocation: () -> Unit,
    onLinkAInputChange: (String) -> Unit,
    onLinkBInputChange: (String) -> Unit,
    onUseGpsForLinkA: () -> Unit,
    onAnalyzePlannedLink: () -> Unit,
    onRequestGpsLocation: () -> Unit
) {
    val isDark = LocalDarkTheme.current
    val headerShape = RoundedCornerShape(18.dp)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = headerShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.25.dp, animatedGlow.copy(alpha = if (isDark) 0.55f else 0.45f)),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Radar,
                            contentDescription = null,
                            tint = animatedGlow,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = tr("تحليل التداخل والموقع", "RF & Interference Check"),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val centerLabel = if (uiState.mode == AnalysisMode.LINK_PATH) {
                                val planned = uiState.report?.plannedLink
                                if (planned != null) {
                                    "${planned.labelA} ↔ ${planned.labelB} • ${LocationHelper.formatDistance(planned.distanceMeters, isEn)}"
                                } else {
                                    tr("أدخل الموقع A والمقابل B لرسم المسار", "Enter Site A and opposite Site B")
                                }
                            } else {
                                uiState.activeCenter?.let {
                                    val src = if (uiState.isManualCenter) tr("موقع مخصص", "Target") else "GPS"
                                    "$src: ${String.format(Locale.US, "%.4f, %.4f", it.latitude, it.longitude)}"
                                } ?: tr("فعّل GPS أو أدخل إحداثيات موقع جديد", "Enable GPS or enter new site coords")
                            }
                            Text(
                                text = centerLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = if (uiState.mode == AnalysisMode.LINK_PATH) onUseGpsForLinkA else onRequestGpsLocation,
                        modifier = Modifier.testTag("rf_gps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = tr("تحديث موقعي الحالي", "Use my current GPS location"),
                            tint = animatedGlow
                        )
                    }
                }

                // Mode Switch: Area Scan vs Planned Link Path (A ↔ B)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val areaSelected = uiState.mode == AnalysisMode.AREA
                    val linkSelected = uiState.mode == AnalysisMode.LINK_PATH
                    Surface(
                        onClick = { onSetMode(AnalysisMode.AREA) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (areaSelected) animatedGlow.copy(alpha = if (isDark) 0.26f else 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            if (areaSelected) 1.5.dp else 1.dp,
                            if (areaSelected) animatedGlow else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rf_mode_area")
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Radar,
                                contentDescription = null,
                                tint = if (areaSelected) animatedGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tr("فحص منطقة", "Area Scan"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (areaSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        onClick = { onSetMode(AnalysisMode.LINK_PATH) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (linkSelected) animatedGlow.copy(alpha = if (isDark) 0.26f else 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            if (linkSelected) 1.5.dp else 1.dp,
                            if (linkSelected) animatedGlow else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rf_mode_link_path")
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SettingsInputAntenna,
                                contentDescription = null,
                                tint = if (linkSelected) animatedGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tr("مسار لينك A↔B", "Link Path A↔B"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (linkSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Operator pills (4 networks, tap active pill again to clear filter)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TelecomOperator.entries.forEach { op ->
                        val selected = uiState.selectedOperator == op
                        val opGlow = resolveRfGlowColor(op, isDark)
                        Surface(
                            onClick = { onSelectOperator(if (selected) null else op) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) opGlow.copy(alpha = if (isDark) 0.24f else 0.16f)
                            else MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.45f else 0.60f),
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) opGlow.copy(alpha = 0.85f)
                                else opGlow.copy(alpha = if (isDark) 0.28f else 0.24f)
                            ),
                            modifier = Modifier.testTag("rf_op_${op.id.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(opGlow)
                                )
                                Text(
                                    text = op.displayName(isEn),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (uiState.mode == AnalysisMode.AREA) {
                    // Target new site coords / URL input
                    OutlinedTextField(
                        value = uiState.customLocationInput,
                        onValueChange = onCustomLocationChange,
                        placeholder = {
                            Text(
                                text = tr(
                                    "أدخل إحداثيات موقع نيو أو رابط ماب للفحص...",
                                    "Paste new site coords or Maps URL to check..."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = onApplyCustomLocation,
                                modifier = Modifier.testTag("rf_apply_coords_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = tr("فحص الموقع", "Analyze location"),
                                    tint = animatedGlow
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = animatedGlow.copy(alpha = 0.72f),
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rf_coords_input")
                    )

                    if (uiState.locationError != null) {
                        Text(
                            text = uiState.locationError,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    // Radius selector chips
                    val radii = listOf(
                        500.0 to tr("500 م", "500 m"),
                        1000.0 to tr("1 كم", "1 km"),
                        2000.0 to tr("2 كم", "2 km"),
                        5000.0 to tr("5 كم", "5 km"),
                        10000.0 to tr("10 كم", "10 km")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        radii.forEach { (value, label) ->
                            FilterChip(
                                selected = uiState.radiusMeters == value,
                                onClick = { onSelectRadius(value) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rf_radius_${value.toInt()}")
                            )
                        }
                    }
                } else {
                    // Planned Link Path (A ↔ B) Inputs
                    OutlinedTextField(
                        value = uiState.linkAInput,
                        onValueChange = onLinkAInputChange,
                        label = { Text(tr("موقع اللينك اللي أنت فيه (A)", "Your Site (A)")) },
                        placeholder = {
                            Text(
                                text = tr("كود الموقع أو اسمه أو إحداثيات / رابط ماب", "Site code, name, coords or Maps URL"),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = onUseGpsForLinkA,
                                modifier = Modifier.testTag("rf_link_a_gps_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MyLocation,
                                    contentDescription = tr("استخدام GPS للموقع A", "Use GPS for Site A"),
                                    tint = animatedGlow
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = animatedGlow.copy(alpha = 0.72f),
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rf_link_a_input")
                    )

                    OutlinedTextField(
                        value = uiState.linkBInput,
                        onValueChange = onLinkBInputChange,
                        label = { Text(tr("موقع اللينك المقابل (B)", "Opposite Site (B)")) },
                        placeholder = {
                            Text(
                                text = tr("كود الموقع المقابل أو اسمه أو إحداثياته", "Opposite site code, name or coords"),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = animatedGlow.copy(alpha = 0.72f),
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rf_link_b_input")
                    )

                    if (uiState.linkPathError != null) {
                        Text(
                            text = uiState.linkPathError,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = onAnalyzePlannedLink,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("rf_analyze_link_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(tr("رسم الخط وفحص التعارض", "Draw Path & Check Conflicts"))
                    }
                }
        }
    }
}

@Composable
private fun InterferenceVerdictCard(report: InterferenceReport, isEn: Boolean) {
    val risk = report.overallRisk
    val planned = report.plannedLink
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rf_verdict_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.25.dp, risk.color.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(risk.color.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (risk == InterferenceRisk.LOW) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = risk.color,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (planned != null) {
                            tr("فحص مسار اللينك (A ↔ B)", "Planned Link Conflict Check")
                        } else {
                            tr("حالة التداخل في الموقع", "Site Interference Status")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = risk.label(isEn),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = risk.color
                    )
                    if (planned != null) {
                        Text(
                            text = "${planned.labelA} ↔ ${planned.labelB} • ${LocationHelper.formatDistance(planned.distanceMeters, isEn)} • ${planned.azimuthAB.toInt()}° / ${planned.azimuthBA.toInt()}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (planned != null) {
                    KpiMiniTile(
                        label = tr("تقاطعات الخط", "Crossings"),
                        value = planned.crossingCount.toString(),
                        accent = if (planned.crossingCount > 0) InterferenceRisk.HIGH.color else null,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniTile(
                        label = tr("قريب/موازي", "Near Path"),
                        value = planned.nearCorridorCount.toString(),
                        accent = if (planned.nearCorridorCount > 0) InterferenceRisk.MEDIUM.color else null,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniTile(
                        label = tr("لينكات", "Links"),
                        value = report.nearbyLinks.size.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniTile(
                        label = tr("مواقع", "Sites"),
                        value = report.nearbySites.size.toString(),
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    KpiMiniTile(
                        label = tr("مواقع قريبة", "Sites"),
                        value = report.nearbySites.size.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniTile(
                        label = tr("متلاصقة", "Co-loc"),
                        value = report.coLocatedPairs.size.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniTile(
                        label = tr("لينكات", "Links"),
                        value = report.nearbyLinks.size.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniTile(
                        label = tr("تقاطعات", "Cross"),
                        value = report.crossingPairs.size.toString(),
                        accent = if (report.crossingPairs.isNotEmpty()) InterferenceRisk.HIGH.color else null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiMiniTile(
    label: String,
    value: String,
    accent: Color? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent ?: MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FindingCard(finding: InterferenceFinding, isEn: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = finding.severity.color.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, finding.severity.color.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (finding.severity == InterferenceRisk.LOW) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = finding.severity.color,
                modifier = Modifier.size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isEn) finding.titleEn else finding.titleAr,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isEn) finding.detailEn else finding.detailAr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FrequencyBandsCard(
    stats: List<BandUsageStat>,
    totalLinks: Int,
    isEn: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = tr("الترددات المستخدمة في النطاق", "Active Frequency Bands"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            val denom = totalLinks.coerceAtLeast(1).toFloat()
            stats.forEach { stat ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stat.band}  •  ${stat.operators.joinToString(", ") { it.shortBadge }}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${stat.count} " + tr("لينك", "hop(s)"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = stat.riskLevel.color
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (stat.count / denom).coerceIn(0.05f, 1f) },
                        color = stat.riskLevel.color,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun NearbyLinkRowCard(hop: NearbyLinkHop, isEn: Boolean) {
    val link = hop.link
    val highlightColor = when {
        hop.crossesPlannedLink -> InterferenceRisk.HIGH.color
        hop.nearPlannedLink -> InterferenceRisk.MEDIUM.color
        else -> hop.riskLevel.color
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (hop.crossesPlannedLink || hop.nearPlannedLink) 1.5.dp else 1.dp,
            color = highlightColor.copy(alpha = if (hop.crossesPlannedLink) 0.72f else 0.42f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.SettingsInputAntenna,
                contentDescription = null,
                tint = highlightColor,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = link.displayTitle(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val info = buildList {
                    add(link.operatorEnum.displayName(isEn))
                    if (link.polarization.isNotBlank()) add(link.polarization)
                    if (hop.crossingCount > 0 && !hop.crossesPlannedLink) {
                        add(tr("تقاطع ×${hop.crossingCount}", "Cross ×${hop.crossingCount}"))
                    }
                }.joinToString(" • ")
                Text(
                    text = info,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (link.frequencyBand.isNotBlank() || hop.crossesPlannedLink || hop.nearPlannedLink) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (link.frequencyBand.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = highlightColor.copy(alpha = 0.14f),
                                border = BorderStroke(0.8.dp, highlightColor.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = link.frequencyBand,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = highlightColor,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    maxLines = 1
                                )
                            }
                        }
                        if (hop.crossesPlannedLink) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = InterferenceRisk.HIGH.color.copy(alpha = 0.14f),
                                border = BorderStroke(0.8.dp, InterferenceRisk.HIGH.color.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = tr("تقاطع مع الخط", "Crosses Path"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = InterferenceRisk.HIGH.color,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    maxLines = 1
                                )
                            }
                        } else if (hop.nearPlannedLink) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = InterferenceRisk.MEDIUM.color.copy(alpha = 0.14f),
                                border = BorderStroke(0.8.dp, InterferenceRisk.MEDIUM.color.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = tr("قريب من الخط", "Near Path"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = InterferenceRisk.MEDIUM.color,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = LocationHelper.formatDistance(hop.distanceToCenterMeters, isEn),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = highlightColor
            )
        }
    }
}

@Composable
private fun NearbySiteRowCard(
    node: NearbySiteNode,
    isEn: Boolean,
    onClick: () -> Unit
) {
    val site = node.site
    val compass = InterferenceAnalyzer.compassLabel(node.bearingDeg)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (node.isCoLocated) InterferenceRisk.MEDIUM.color.copy(alpha = 0.50f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(site.operatorEnum.brandColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CellTower,
                    contentDescription = null,
                    tint = site.operatorEnum.brandColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (site.siteCode.isNotBlank()) "${site.siteCode} • ${site.name}" else site.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = buildList {
                    add(site.operatorEnum.displayName(isEn))
                    add("$compass ${node.bearingDeg.toInt()}°")
                    if (node.isCoLocated) add(tr("متلاصق", "Co-located"))
                }.joinToString(" • ")
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Text(
                text = LocationHelper.formatDistance(node.distanceMeters, isEn),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = site.operatorEnum.brandColor
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp)
    )
}

@Composable
private fun NoLocationPromptCard(
    mode: AnalysisMode,
    onRequestGpsLocation: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (mode == AnalysisMode.LINK_PATH) Icons.Filled.SettingsInputAntenna else Icons.Filled.Radar,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(
                text = if (mode == AnalysisMode.LINK_PATH) {
                    tr("أدخل الموقع A والموقع المقابل B", "Enter Site A and Opposite Site B")
                } else {
                    tr("حدّد مكان الفحص لبدء التحليل", "Set a location to start RF analysis")
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (mode == AnalysisMode.LINK_PATH) {
                    tr(
                        "اكتب كود أو اسم أو إحداثيات موقع اللينك اللي أنت فيه (A) والموقع المقابل (B) واضغط رسم الخط وفحص التعارض عشان تشوف أي خطوط متقاطعة أو قريبة وتردداتها من الشيت فوق كل خط.",
                        "Enter code, name, or coordinates for your site (A) and opposite site (B), then tap Draw Path & Check Conflicts to see crossing or nearby links with their sheet frequency bands above each line."
                    )
                } else {
                    tr(
                        "فعّل GPS لتحليل مكانك الحالي، أو الصق إحداثيات موقع جديد في الأعلى لعرض المواقع القريبة وخطوط المايكرويف والترددات والتداخل المحتمل.",
                        "Enable GPS to analyze where you are, or paste a new site's coordinates above to inspect nearby towers, microwave links, active bands, and interference risks."
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRequestGpsLocation,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("rf_enable_gps_button")
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (mode == AnalysisMode.LINK_PATH) {
                        tr("ملء الموقع A من GPS", "Fill Site A with GPS")
                    } else {
                        tr("استخدام موقعي الحالي (GPS)", "Use My Location (GPS)")
                    }
                )
            }
        }
    }
}
