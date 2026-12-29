package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.OfficeCategory
import com.example.data.OfficeContactEntity
import com.example.ui.theme.tr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficeEditorSheet(
    initialContact: OfficeContactEntity,
    onSave: (OfficeContactEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var category by remember(initialContact) { mutableStateOf(initialContact.categoryEnum) }
    var name by remember(initialContact) { mutableStateOf(initialContact.name) }
    var role by remember(initialContact) { mutableStateOf(initialContact.role) }
    var region by remember(initialContact) { mutableStateOf(initialContact.governorateOrRegion) }
    var managerName by remember(initialContact) { mutableStateOf(initialContact.managerName) }
    var phone by remember(initialContact) { mutableStateOf(initialContact.phone) }
    var secondaryPhone by remember(initialContact) { mutableStateOf(initialContact.secondaryPhone) }
    var shiftWindow by remember(initialContact) { mutableStateOf(initialContact.shiftWindow) }
    var locationUrl by remember(initialContact) { mutableStateOf(initialContact.locationUrlOrCoords) }
    var address by remember(initialContact) { mutableStateOf(initialContact.address) }
    var notes by remember(initialContact) { mutableStateOf(initialContact.notes) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.testTag("office_editor_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initialContact.id == 0L) tr("إضافة جهة اتصال / شيفت جديد", "Add New Office / Shift Contact") else tr("تعديل البيانات", "Edit Contact"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Category Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OfficeCategory.entries.forEach { cat ->
                    val selected = category == cat
                    Surface(
                        onClick = { category = cat },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = cat.label(false),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(tr("الاسم / اسم المكتب / الشيفت", "Name / Office / Shift")) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(tr("رقم الهاتف (الأساسي)", "Primary Phone")) },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text(tr("الدور / الوظيفة", "Role / Position")) },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = region,
                    onValueChange = { region = it },
                    label = { Text(tr("المحافظة / النطاق", "Region / Governorate")) },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = shiftWindow,
                    onValueChange = { shiftWindow = it },
                    label = { Text(tr("مواعيد الشيفت / الوروردية", "Shift Window / Hours")) },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }

            if (category == OfficeCategory.OFFICES) {
                OutlinedTextField(
                    value = managerName,
                    onValueChange = { managerName = it },
                    label = { Text(tr("اسم مدير المكتب", "Manager Name")) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = locationUrl,
                    onValueChange = { locationUrl = it },
                    label = { Text(tr("رابط الموقع الجغرافي / Maps URL", "Google Maps URL / Coords")) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(tr("العنوان التفصيلي", "Full Address")) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(tr("ملاحظات إضافية", "Additional Notes")) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                OutlinedButton(onClick = onDismiss) {
                    Text(tr("إلغاء", "Cancel"))
                }
                Button(
                    onClick = {
                        val updated = initialContact.copy(
                            category = category.id,
                            name = name.trim(),
                            role = role.trim(),
                            governorateOrRegion = region.trim(),
                            managerName = managerName.trim(),
                            phone = phone.trim(),
                            secondaryPhone = secondaryPhone.trim(),
                            shiftWindow = shiftWindow.trim(),
                            locationUrlOrCoords = locationUrl.trim(),
                            address = address.trim(),
                            notes = notes.trim(),
                            isUserCreated = true
                        )
                        onSave(updated)
                    },
                    enabled = name.isNotBlank()
                ) {
                    Text(tr("حفظ", "Save"))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficeBulkPasteSheet(
    onImport: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var textInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.testTag("bulk_paste_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = tr("لصق قائمة الفرونت فيلتر السريعة", "Paste Quick Front Filter List"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = tr(
                    "يمكنك لصق قائمة الأسماء والأرقام والشفتات (كل عنصر في سطر جديد). مثال:\nأحمد علي - 01012345678 - القاهرة - شيفت صباحي",
                    "Paste contact list (one entry per line). Format example:\nAhmed Ali - 01012345678 - Cairo - Morning Shift"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = textInput,
                onValueChange = { textInput = it },
                placeholder = { Text("أدخل النص أو الصق القائمة هنا...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                maxLines = 15
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                OutlinedButton(onClick = onDismiss) {
                    Text(tr("إلغاء", "Cancel"))
                }
                Button(
                    onClick = { onImport(textInput) },
                    enabled = textInput.isNotBlank()
                ) {
                    Text(tr("استيراد وحفظ", "Import & Save"))
                }
            }
        }
    }
}
