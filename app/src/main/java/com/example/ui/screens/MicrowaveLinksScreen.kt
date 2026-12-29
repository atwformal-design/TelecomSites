package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MicrowaveLinkEntity
import com.example.data.TelecomOperator
import com.example.ui.MicrowaveUiState
import com.example.ui.theme.LocalDarkTheme
import com.example.ui.theme.isEnglish
import com.example.ui.theme.tr
import com.example.util.LocationHelper
import com.example.util.MapLauncher
import com.example.util.SearchNormalizer

private fun resolveMicrowaveGlowColor(operator: TelecomOperator?, isDark: Boolean): Color {
    return when (operator) {
        TelecomOperator.VODAFONE -> if (isDark) Color(0xFFE05E69) else Color(0xFFC43E4A)
        TelecomOperator.ORANGE -> if (isDark) Color(0xFFE68F40) else Color(0xFFCC7324)
        TelecomOperator.ETISALAT -> if (isDark) Color(0xFF3CB882) else Color(0xFF209464)
        TelecomOperator.WE -> if (isDark) Color(0xFF926CD4) else Color(0xFF7048B0)
        null -> if (isDark) Color(0xFF5A97D6) else Color(0xFF3F78B8)
    }
}

@Composable
fun MicrowaveLinksScreen(
    uiState: MicrowaveUiState,
    onSelectOperator: (TelecomOperator?) -> Unit,
    onSearchChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    val isDark = LocalDarkTheme.current

    var detailLink by remember { mutableStateOf<MicrowaveLinkEntity?>(null) }

    val animatedGlow = resolveMicrowaveGlowColor(uiState.selectedOperator, isDark)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Ultra-fast flat header (zero shader overhead)
        val headerShape = RoundedCornerShape(18.dp)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SettingsInputAntenna,
                            contentDescription = null,
                            tint = animatedGlow,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = tr("لينكات المايكرويف", "Microwave Links"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Operator selector pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TelecomOperator.entries.forEach { op ->
                            val selected = uiState.selectedOperator == op
                            val opGlow = resolveMicrowaveGlowColor(op, isDark)
                            val pillShape = RoundedCornerShape(14.dp)
                            Surface(
                                onClick = { onSelectOperator(op) },
                                shape = pillShape,
                                color = if (selected) {
                                    opGlow.copy(alpha = if (isDark) 0.24f else 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.45f else 0.60f)
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) opGlow.copy(alpha = 0.85f)
                                    else opGlow.copy(alpha = if (isDark) 0.28f else 0.24f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("mw_operator_pill_${op.id.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(opGlow)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = op.displayName(isEn),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Search bar
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                text = tr(
                                    "ابحث برقم اللينك، كود/اسم موقع A أو B، التردد أو الـ Vendor...",
                                    "Search link ID, Site A/B, frequency band, or vendor..."
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = animatedGlow
                            )
                        },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchChange("") },
                                    modifier = Modifier.testTag("mw_clear_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Clear,
                                        contentDescription = tr("مسح البحث", "Clear search")
                                    )
                                }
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
                            .testTag("mw_search_input")
                    )
                }
            }

        if (uiState.filteredCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val shownText = if (uiState.hasMore) {
                    "${uiState.links.size}+"
                } else {
                    "${uiState.links.size}"
                }
                Text(
                    text = tr("اللينكات المعروضة: $shownText", "Showing links: $shownText"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (uiState.selectedOperator != null) {
                    Text(
                        text = uiState.selectedOperator.displayName(isEn),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = animatedGlow
                    )
                }
            }
        }

        val hasOperatorAndSearch = uiState.selectedOperator != null && uiState.searchQuery.isNotBlank()

        if (!hasOperatorAndSearch) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = animatedGlow.copy(alpha = 0.15f),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = animatedGlow,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Text(
                            text = if (uiState.selectedOperator == null) {
                                tr("اختر الشركة ثم ابحث", "Select an operator & search")
                            } else {
                                tr(
                                    "ابحث في وصلات ${uiState.selectedOperator.displayName(isEn)}",
                                    "Search ${uiState.selectedOperator.displayName(isEn)} links"
                                )
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (uiState.selectedOperator == null) {
                                tr(
                                    "حدد شركة من الأعلى واكتب رقم اللينك أو كود/اسم الموقع أو التردد للبحث",
                                    "Pick an operator above, then type link ID, site code, name, or frequency"
                                )
                            } else {
                                tr(
                                    "اكتب أي حرف أو رقم كود أو اسم موقع أو تردد لبدء البحث",
                                    "Type any letter or digit by link ID, site code, name, or frequency to search"
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else if (uiState.links.isEmpty()) {
            MicrowaveEmptyState(hasAnyLinks = uiState.hasAnyLinks)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items = uiState.links, key = { it.id }, contentType = { "link" }) { link ->
                    MicrowaveLinkCard(
                        link = link,
                        searchTokens = uiState.activeSearchTokens,
                        isEn = isEn,
                        onClick = { detailLink = link },
                        onCopy = {
                            MapLauncher.copyPlainText(
                                context,
                                "microwave_link",
                                formatMicrowaveLinkSummary(link, isEn),
                                if (isEn) "Link details copied" else "تم نسخ بيانات اللينك"
                            )
                        },
                        onOpenA = {
                            if (link.hasSiteACoords) {
                                MapLauncher.openCoordinates(
                                    context,
                                    link.siteALat!!,
                                    link.siteALng!!,
                                    "${link.siteACode} ${link.siteAName}".trim().ifBlank { "Site A" }
                                )
                            }
                        },
                        onOpenB = {
                            if (link.hasSiteBCoords) {
                                MapLauncher.openCoordinates(
                                    context,
                                    link.siteBLat!!,
                                    link.siteBLng!!,
                                    "${link.siteBCode} ${link.siteBName}".trim().ifBlank { "Site B" }
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    detailLink?.let { current ->
        MicrowaveLinkDetailSheet(
            link = current,
            onDismiss = { detailLink = null },
            onCopy = {
                MapLauncher.copyPlainText(
                    context,
                    "microwave_link",
                    formatMicrowaveLinkSummary(current, isEn),
                    if (isEn) "Link details copied" else "تم نسخ بيانات اللينك"
                )
            },
            onOpenA = {
                if (current.hasSiteACoords) {
                    MapLauncher.openCoordinates(
                        context,
                        current.siteALat!!,
                        current.siteALng!!,
                        "${current.siteACode} ${current.siteAName}".trim().ifBlank { "Site A" }
                    )
                }
            },
            onOpenB = {
                if (current.hasSiteBCoords) {
                    MapLauncher.openCoordinates(
                        context,
                        current.siteBLat!!,
                        current.siteBLng!!,
                        "${current.siteBCode} ${current.siteBName}".trim().ifBlank { "Site B" }
                    )
                }
            }
        )
    }
}

@Composable
private fun MicrowaveLinkCard(
    link: MicrowaveLinkEntity,
    searchTokens: List<String>,
    isEn: Boolean,
    onClick: () -> Unit,
    onCopy: () -> Unit,
    onOpenA: () -> Unit,
    onOpenB: () -> Unit
) {
    val isDark = LocalDarkTheme.current
    val op = link.operatorEnum
    val accent = resolveMicrowaveGlowColor(op, isDark)
    val hopMeters = remember(link.id, link.siteALat, link.siteALng, link.siteBLat, link.siteBLng) {
        link.hopDistanceMeters
    }
    val titleText = remember(link.id, link.siteACode, link.siteAName, link.siteBCode, link.siteBName) {
        link.displayTitle()
    }
    val formattedA = remember(link.id, link.siteALat, link.siteALng) {
        if (link.hasSiteACoords) link.formattedCoordsA() else ""
    }
    val formattedB = remember(link.id, link.siteBLat, link.siteBLng) {
        if (link.hasSiteBCoords) link.formattedCoordsB() else ""
    }

    // Use pre-tokenized searchTokens computed once on Dispatchers.Default in ViewModel
    val matchedSide = remember(link.id, searchTokens) {
        if (searchTokens.isEmpty()) {
            0
        } else {
            val aText = SearchNormalizer.normalize("${link.siteACode} ${link.siteAName}")
            val bText = SearchNormalizer.normalize("${link.siteBCode} ${link.siteBName}")
            val matchA = searchTokens.all { aText.contains(it) }
            val matchB = searchTokens.all { bText.contains(it) }
            when {
                matchA && !matchB -> 1 // User searched Site A -> opposite is Site B
                matchB && !matchA -> 2 // User searched Site B -> opposite is Site A
                else -> 0
            }
        }
    }

    val siteALabel = remember(link.id) {
        listOf(link.siteACode, link.siteAName).filter { it.isNotBlank() }.joinToString(" - ").ifBlank { "Site A" }
    }
    val siteBLabel = remember(link.id) {
        listOf(link.siteBCode, link.siteBName).filter { it.isNotBlank() }.joinToString(" - ").ifBlank { "Site B" }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("mw_link_card_${link.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(color = accent, size = Size(4.dp.toPx(), size.height))
                }
                .padding(start = 15.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = link.statusEnum.badgeColor.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, link.statusEnum.badgeColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = link.statusEnum.displayLabel(isEn),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = link.statusEnum.badgeColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                if (link.linkId.isNotBlank() || hopMeters != null) {
                    val subtitle = remember(link.id, op, hopMeters, isEn) {
                        buildList {
                            add(op.displayName(isEn))
                            if (link.linkId.isNotBlank()) add("ID: ${link.linkId}")
                            if (hopMeters != null) add(LocationHelper.formatDistance(hopMeters, isEn))
                        }.joinToString(" • ")
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Show clear endpoint & opposite-site info (especially helpful when searching by site name/code)
                if (matchedSide == 1 || matchedSide == 2) {
                    val searchedLabel = if (matchedSide == 1) siteALabel else siteBLabel
                    val oppositeLabel = if (matchedSide == 1) siteBLabel else siteALabel
                    val oppositeTag = if (matchedSide == 1) "Site B" else "Site A"
                    val oppositeAz = if (matchedSide == 1) link.azimuthBA else link.azimuthAB
                    val oppositeCoords = if (matchedSide == 1) formattedB else formattedA
                    Text(
                        text = tr("من: $searchedLabel", "From: $searchedLabel"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = if (isDark) 0.14f else 0.08f),
                        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = tr("الموقع المقابل ($oppositeTag)", "Opposite Site ($oppositeTag)"),
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = oppositeLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val peerMeta = buildList {
                                if (oppositeAz.isNotBlank()) add("Az: $oppositeAz°")
                                if (oppositeCoords.isNotBlank()) add(oppositeCoords)
                            }.joinToString(" • ")
                            if (peerMeta.isNotEmpty()) {
                                Text(
                                    text = peerMeta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "A: $siteALabel\nB: $siteBLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val freqDisp = link.formattedFrequencyDisplay()
                val heightsDisp = link.formattedHeightsDisplay()
                val specSummary = remember(link.id, freqDisp, heightsDisp) {
                    buildList {
                        if (freqDisp.isNotBlank()) add(freqDisp)
                        if (heightsDisp.isNotBlank()) add(heightsDisp)
                        if (link.polarization.isNotBlank()) add(link.polarization)
                        if (link.capacity.isNotBlank()) add(link.capacity)
                        if (link.dishSize.isNotBlank()) add(link.dishSize)
                        if (link.vendor.isNotBlank()) add(link.vendor)
                        if (link.azimuthAB.isNotBlank() || link.azimuthBA.isNotBlank()) {
                            add("Az ${link.azimuthAB.ifBlank { "-" }}°/${link.azimuthBA.ifBlank { "-" }}°")
                        }
                    }.joinToString(" • ")
                }
                if (specSummary.isNotEmpty()) {
                    Text(
                        text = specSummary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = accent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (link.hasSiteACoords) {
                        CompactActionPill(
                            label = if (matchedSide == 2) tr("فتح المقابل (A)", "Open Peer (A)") else "Site A",
                            icon = Icons.Filled.LocationOn,
                            tint = accent,
                            onClick = onOpenA,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (link.hasSiteBCoords) {
                        CompactActionPill(
                            label = if (matchedSide == 1) tr("فتح المقابل (B)", "Open Peer (B)") else "Site B",
                            icon = Icons.Filled.LocationOn,
                            tint = accent,
                            onClick = onOpenB,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    CompactActionPill(
                        label = tr("نسخ", "Copy"),
                        icon = Icons.Filled.ContentCopy,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onCopy,
                        modifier = if (!link.hasSiteACoords && !link.hasSiteBCoords) Modifier.weight(1f) else Modifier
                    )
            }
        }
    }
}

@Composable
private fun CompactActionPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier
                .height(36.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MicrowaveEmptyState(hasAnyLinks: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.SettingsInputAntenna,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (hasAnyLinks) {
                tr("لا توجد لينكات مطابقة للبحث", "No matching microwave links")
            } else {
                tr("لا توجد بيانات لينكات محمّلة حالياً", "No microwave link data loaded")
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (hasAnyLinks) {
                tr("جرّب تغيير الشركة أو كلمة البحث", "Try switching operator or search query")
            } else {
                tr(
                    "بيانات اللينكات مدمجة وثابتة للقراءة فقط. ضع ملفات اللينكات داخل مجلد assets بالمشروع لتظهر هنا تلقائياً لجميع الشبكات.",
                    "Microwave link data is bundled and read-only. Place your link files in the project assets folder to display them here automatically."
                )
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

fun formatMicrowaveLinkSummary(link: MicrowaveLinkEntity, isEn: Boolean): String = buildString {
    appendLine("${link.operatorEnum.displayName(isEn)} • ${link.displayTitle()}")
    if (link.linkId.isNotBlank()) appendLine("Link ID: ${link.linkId}")
    if (link.siteAName.isNotBlank() || link.siteACode.isNotBlank()) {
        appendLine("Site A: ${listOf(link.siteACode, link.siteAName).filter { it.isNotBlank() }.joinToString(" - ")}")
    }
    if (link.hasSiteACoords) appendLine("Coords A: ${link.formattedCoordsA()}")
    if (link.siteBName.isNotBlank() || link.siteBCode.isNotBlank()) {
        appendLine("Site B: ${listOf(link.siteBCode, link.siteBName).filter { it.isNotBlank() }.joinToString(" - ")}")
    }
    if (link.hasSiteBCoords) appendLine("Coords B: ${link.formattedCoordsB()}")
    link.hopDistanceMeters?.let { appendLine("Hop Distance: ${LocationHelper.formatDistance(it, isEn)}") }
    if (link.frequencyBand.isNotBlank()) appendLine("Frequency: ${link.frequencyBand}")
    if (link.polarization.isNotBlank()) appendLine("Polarization: ${link.polarization}")
    if (link.bandwidth.isNotBlank()) appendLine("Bandwidth: ${link.bandwidth}")
    if (link.dishSize.isNotBlank()) appendLine("Dish Size: ${link.dishSize}")
    if (link.azimuthAB.isNotBlank() || link.azimuthBA.isNotBlank()) {
        appendLine("Azimuth A→B / B→A: ${link.azimuthAB}° / ${link.azimuthBA}°")
    }
    if (link.capacity.isNotBlank()) appendLine("Capacity: ${link.capacity}")
    if (link.vendor.isNotBlank()) appendLine("Vendor: ${link.vendor}")
    appendLine("Status: ${link.statusEnum.displayLabel(isEn)}")
    if (link.notes.isNotBlank()) appendLine("Notes: ${link.notes}")
}.trim()
