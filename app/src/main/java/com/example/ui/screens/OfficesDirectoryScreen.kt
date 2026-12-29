package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.OfficeCategory
import com.example.data.OfficeContactEntity
import com.example.ui.OfficesUiState
import com.example.ui.theme.EtisalatGreen
import com.example.ui.theme.LocalDarkTheme
import com.example.ui.theme.isEnglish
import com.example.ui.theme.tr
import com.example.util.MapLauncher

private fun resolveCategoryColor(category: OfficeCategory, isDark: Boolean): Color {
    return when (category) {
        OfficeCategory.OFFICES -> if (isDark) Color(0xFF5FA8F0) else Color(0xFF1F6BC1)
        OfficeCategory.L1_SHIFT -> if (isDark) Color(0xFF3CB882) else Color(0xFF209464)
        OfficeCategory.NOC -> if (isDark) Color(0xFFE68F40) else Color(0xFFCC7324)
        OfficeCategory.FRONT_FILTER -> if (isDark) Color(0xFF926CD4) else Color(0xFF7048B0)
    }
}

@Composable
fun OfficesDirectoryScreen(
    uiState: OfficesUiState,
    onSelectCategory: (OfficeCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddNewContact: (OfficeCategory) -> Unit,
    onEditContact: (OfficeContactEntity) -> Unit,
    onDeleteContact: (OfficeContactEntity) -> Unit,
    onOpenBulkPaste: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isEn = isEnglish()
    val isDark = LocalDarkTheme.current
    val activeColor = resolveCategoryColor(uiState.selectedCategory, isDark)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Flat Header Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.25.dp, activeColor.copy(alpha = if (isDark) 0.55f else 0.45f)),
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
                        imageVector = Icons.Filled.Business,
                        contentDescription = null,
                        tint = activeColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = tr("دليل المكاتب والشفتات", "Offices & Shifts Directory"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Category filter tabs (4 options)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OfficeCategory.entries.forEach { cat ->
                        val selected = uiState.selectedCategory == cat
                        val catColor = resolveCategoryColor(cat, isDark)
                        Surface(
                            onClick = { onSelectCategory(cat) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                catColor.copy(alpha = if (isDark) 0.24f else 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.45f else 0.60f)
                            },
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) catColor else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("office_tab_${cat.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(44.dp)
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cat.label(isEn),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                // Search field
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("office_search_input"),
                    placeholder = {
                        Text(
                            text = tr("ابحث بالاسم أو المنطقة أو الرقم أو الشيفت...", "Search name, region, phone, shift..."),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(imageVector = Icons.Filled.Clear, contentDescription = null)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = activeColor,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }
        }

        // Action Row for Adding & Bulk Pasting (especially for Front Filter & Shifts)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { onAddNewContact(uiState.selectedCategory) },
                shape = RoundedCornerShape(12.dp),
                color = activeColor.copy(alpha = if (isDark) 0.20f else 0.12f),
                border = BorderStroke(1.dp, activeColor.copy(alpha = 0.5f)),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("add_office_contact_button")
            ) {
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = null, tint = activeColor, modifier = Modifier.size(18.dp))
                    Text(
                        text = tr("+ إضافة جهة اتصال", "+ Add Contact"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = activeColor
                    )
                }
            }

            if (uiState.selectedCategory == OfficeCategory.FRONT_FILTER || uiState.selectedCategory == OfficeCategory.L1_SHIFT) {
                Surface(
                    onClick = onOpenBulkPaste,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("bulk_paste_button")
                ) {
                    Row(
                        modifier = Modifier
                            .height(44.dp)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                    ) {
                        Icon(imageVector = Icons.Filled.ContentPaste, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        Text(
                            text = tr("لصق قائمة سريعة", "Paste Quick List"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // List of Contacts
        if (uiState.contactsList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Business,
                        contentDescription = null,
                        tint = activeColor.copy(alpha = 0.5f),
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = tr(
                            "لا توجد عناصر مسجلة في قسم ${uiState.selectedCategory.label(isEn)} حالياً",
                            "No entries found in ${uiState.selectedCategory.label(isEn)} yet"
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = tr(
                            "اضغط زر الإضافة أعلاه لإدراج جهات الاتصال والتحديثات المستمرة للفرونت فيلتر والشفتات.",
                            "Tap the Add button above to add contacts or front filter shift schedules."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.contactsList, key = { it.id }) { item ->
                    OfficeContactCard(
                        contact = item,
                        onEdit = { onEditContact(item) },
                        onDelete = { onDeleteContact(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun OfficeContactCard(
    contact: OfficeContactEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalDarkTheme.current
    val activeColor = resolveCategoryColor(contact.categoryEnum, isDark)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .testTag("office_card_${contact.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = contact.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (contact.role.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = activeColor.copy(alpha = 0.14f),
                                border = BorderStroke(0.8.dp, activeColor.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = contact.role,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = activeColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    val subtitle = buildList {
                        if (contact.governorateOrRegion.isNotBlank()) add(contact.governorateOrRegion)
                        if (contact.shiftWindow.isNotBlank()) add(contact.shiftWindow)
                        if (contact.escalationTier.isNotBlank()) add(contact.escalationTier)
                    }.joinToString(" • ")

                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(imageVector = Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(imageVector = Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (contact.managerName.isNotBlank()) {
                Text(
                    text = tr("مدير المكتب: ${contact.managerName}", "Manager: ${contact.managerName}"),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (contact.address.isNotBlank()) {
                Text(
                    text = contact.address,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }

            if (contact.notes.isNotBlank()) {
                Text(
                    text = contact.notes,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 2
                )
            }

            // Quick Call / WhatsApp / Map Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (contact.phone.isNotBlank()) {
                    Surface(
                        onClick = { MapLauncher.dialPhone(context, contact.phone) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Row(
                            modifier = Modifier
                                .height(40.dp)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(imageVector = Icons.Filled.Call, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = contact.phone,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            val waNum = contact.phone.filter { it.isDigit() || it == '+' }
                            val waText = Uri.encode("مرحباً ${contact.name}")
                            MapLauncher.openExternalUrl(context, "https://wa.me/$waNum?text=$waText")
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = EtisalatGreen.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, EtisalatGreen.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Row(
                            modifier = Modifier
                                .height(40.dp)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(imageVector = Icons.Filled.Send, contentDescription = null, tint = EtisalatGreen, modifier = Modifier.size(16.dp))
                            Text(
                                text = "واتساب",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = EtisalatGreen
                            )
                        }
                    }
                }

                if (contact.hasLocationData) {
                    Surface(
                        onClick = {
                            if (contact.hasCoordinates) {
                                MapLauncher.openCoordinates(context, contact.latitude!!, contact.longitude!!, contact.name)
                            } else if (contact.locationUrlOrCoords.isNotBlank()) {
                                MapLauncher.openExternalUrl(context, contact.locationUrlOrCoords)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = activeColor.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, activeColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Row(
                            modifier = Modifier
                                .height(40.dp)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(imageVector = Icons.Filled.LocationOn, contentDescription = null, tint = activeColor, modifier = Modifier.size(16.dp))
                            Text(
                                text = tr("الموقع", "Location"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = activeColor
                            )
                        }
                    }
                }
            }
        }
    }
}
