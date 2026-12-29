package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MicrowaveLinkEntity
import com.example.ui.theme.isEnglish
import com.example.ui.theme.tr
import com.example.util.LocationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MicrowaveLinkDetailSheet(
    link: MicrowaveLinkEntity,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onOpenA: () -> Unit,
    onOpenB: () -> Unit
) {
    val isEn = isEnglish()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = link.displayTitle(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildList {
                            add(link.operatorEnum.displayName(isEn))
                            if (link.linkId.isNotBlank()) add("ID: ${link.linkId}")
                        }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = link.statusEnum.badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = link.statusEnum.displayLabel(isEn),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = link.statusEnum.badgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            DetailRow(
                label = tr("الموقع A (Site A)", "Site A"),
                value = listOf(link.siteACode, link.siteAName).filter { it.isNotBlank() }.joinToString(" - ").ifBlank { "-" }
            )
            if (link.hasSiteACoords) {
                DetailRow(tr("إحداثيات A", "Coords A"), link.formattedCoordsA())
            }
            DetailRow(
                label = tr("الموقع B (Site B)", "Site B"),
                value = listOf(link.siteBCode, link.siteBName).filter { it.isNotBlank() }.joinToString(" - ").ifBlank { "-" }
            )
            if (link.hasSiteBCoords) {
                DetailRow(tr("إحداثيات B", "Coords B"), link.formattedCoordsB())
            }
            link.hopDistanceMeters?.let {
                DetailRow(tr("المسافة (Hop Distance)", "Hop Distance"), LocationHelper.formatDistance(it, isEn))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (link.frequencyBand.isNotBlank()) DetailRow(tr("التردد (Band)", "Frequency Band"), link.frequencyBand)
            if (link.polarization.isNotBlank()) DetailRow(tr("الاستقطاب (Polarization)", "Polarization"), link.polarization)
            if (link.bandwidth.isNotBlank()) DetailRow(tr("عرض النطاق (Bandwidth)", "Bandwidth"), link.bandwidth)
            if (link.dishSize.isNotBlank()) DetailRow(tr("مقاس الطبق (Dish Size)", "Dish Size"), link.dishSize)
            if (link.azimuthAB.isNotBlank() || link.azimuthBA.isNotBlank()) {
                DetailRow(
                    tr("الزاوية (Azimuth)", "Azimuth"),
                    "A→B: ${link.azimuthAB.ifBlank { "-" }}°   •   B→A: ${link.azimuthBA.ifBlank { "-" }}°"
                )
            }
            if (link.capacity.isNotBlank()) DetailRow(tr("السعة (Capacity)", "Capacity"), link.capacity)
            if (link.vendor.isNotBlank()) DetailRow(tr("الشركة المصنعة (Vendor)", "Vendor"), link.vendor)
            if (link.notes.isNotBlank()) DetailRow(tr("ملاحظات", "Notes"), link.notes)

            Spacer(modifier = Modifier.height(4.dp))

            if (link.hasSiteACoords || link.hasSiteBCoords) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (link.hasSiteACoords) {
                        OutlinedButton(
                            onClick = onOpenA,
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr("فتح موقع A", "Open Site A"))
                        }
                    }
                    if (link.hasSiteBCoords) {
                        OutlinedButton(
                            onClick = onOpenB,
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr("فتح موقع B", "Open Site B"))
                        }
                    }
                }
            }

            Button(
                onClick = onCopy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("mw_detail_copy_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(tr("نسخ بيانات اللينك", "Copy Link Details"))
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
