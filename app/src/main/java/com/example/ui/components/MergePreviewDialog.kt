package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SiteMergePreview
import com.example.ui.theme.EtisalatGreen
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.isEnglish
import com.example.ui.theme.tr

@Composable
fun MergePreviewDialog(
    preview: SiteMergePreview,
    onConfirm: (applyCoordUpdates: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var applyCoordUpdates by remember(preview) { mutableStateOf(true) }
    val isEn = isEnglish()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = tr("معاينة التحديث قبل الدمج", "Preview Update Before Merge"),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr("المصدر: ${preview.sourceLabel}", "Source: ${preview.sourceLabel}"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Summary Metric Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PreviewMetricChip(
                        label = tr("جديد", "New"),
                        count = preview.newSites.size,
                        color = EtisalatGreen,
                        modifier = Modifier.weight(1f)
                    )
                    PreviewMetricChip(
                        label = tr("مكرر", "Duplicate"),
                        count = preview.duplicateCount,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    PreviewMetricChip(
                        label = tr("متغيّر", "Changed"),
                        count = preview.coordUpdates.size,
                        color = SignalAmber,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (preview.skippedInvalidCount > 0) {
                    Text(
                        text = tr(
                            "صفوف غير صالحة تم تخطيها: ${preview.skippedInvalidCount}",
                            "Skipped invalid rows: ${preview.skippedInvalidCount}"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (preview.coordUpdates.isNotEmpty()) {
                    Surface(
                        color = SignalAmber.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Checkbox(
                                    checked = applyCoordUpdates,
                                    onCheckedChange = { applyCoordUpdates = it },
                                    modifier = Modifier.testTag("merge_update_coords_checkbox")
                                )
                                Text(
                                    text = tr(
                                        "تحديث إحداثيات المواقع المتغيرة (${preview.coordUpdates.size})",
                                        "Update changed site coordinates (${preview.coordUpdates.size})"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 120.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(preview.coordUpdates.take(10)) { upd ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.EditLocationAlt,
                                            contentDescription = null,
                                            tint = SignalAmber,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "${upd.operator.displayName(isEn)} • ${upd.siteCode.ifBlank { upd.siteName }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (preview.newSites.isEmpty() && preview.coordUpdates.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = EtisalatGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tr(
                                "كل المواقع في الملف موجودة بالفعل عندك بدون أي تغييرات.",
                                "All sites in this file already exist with no changes."
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddCircleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tr(
                                "ملاحظاتك وصورك والمفضلة لن تتأثر بالدمج.",
                                "Your notes, photos, and favorites won't be affected."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(applyCoordUpdates) },
                enabled = preview.newSites.isNotEmpty() || (applyCoordUpdates && preview.coordUpdates.isNotEmpty()),
                modifier = Modifier.testTag("confirm_merge_button")
            ) {
                Text(tr("تأكيد الدمج", "Confirm Merge"))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_merge_button")
            ) {
                Text(tr("إلغاء", "Cancel"))
            }
        }
    )
}

@Composable
private fun PreviewMetricChip(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.12f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
