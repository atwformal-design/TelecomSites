package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.EGYPT_GOVERNORATES
import com.example.data.POWER_SOURCE_PRESETS
import com.example.data.POWER_SOURCE_PRESETS_EN
import com.example.data.SiteType
import com.example.data.SmartLocationParser
import com.example.data.TelecomOperator
import com.example.data.TelecomSiteEntity
import com.example.ui.components.containerColor
import com.example.ui.components.onContainerColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.isEnglish
import com.example.ui.theme.tr
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteEditorSheet(
    editingSite: TelecomSiteEntity?,
    onDismiss: () -> Unit,
    onSave: (TelecomSiteEntity) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEn = isEnglish()

    BackHandler { onDismiss() }

    var smartInput by remember { mutableStateOf("") }
    var parseFeedback by remember { mutableStateOf<String?>(null) }
    var parseSuccess by remember { mutableStateOf(false) }

    var selectedOperator by remember(editingSite) {
        mutableStateOf(editingSite?.operatorEnum ?: TelecomOperator.ETISALAT)
    }
    var siteCode by remember(editingSite) { mutableStateOf(editingSite?.siteCode.orEmpty()) }
    var name by remember(editingSite) { mutableStateOf(editingSite?.name.orEmpty()) }
    var siteType by remember(editingSite) {
        mutableStateOf(editingSite?.siteTypeEnum ?: SiteType.TOWER)
    }
    var governorate by remember(editingSite) { mutableStateOf(editingSite?.governorate.orEmpty()) }
    var area by remember(editingSite) { mutableStateOf(editingSite?.area.orEmpty()) }
    var latText by remember(editingSite) {
        mutableStateOf(editingSite?.latitude?.let { String.format(Locale.US, "%.6f", it) }.orEmpty())
    }
    var lngText by remember(editingSite) {
        mutableStateOf(editingSite?.longitude?.let { String.format(Locale.US, "%.6f", it) }.orEmpty())
    }
    var mapsUrl by remember(editingSite) { mutableStateOf(editingSite?.mapsUrl.orEmpty()) }
    var notes by remember(editingSite) { mutableStateOf(editingSite?.notes.orEmpty()) }
    var siteStatus by remember(editingSite) { mutableStateOf(editingSite?.statusEnum ?: com.example.data.SiteStatus.ACTIVE) }
    var guardName by remember(editingSite) { mutableStateOf(editingSite?.guardName.orEmpty()) }
    var guardPhone by remember(editingSite) { mutableStateOf(editingSite?.guardPhone.orEmpty()) }
    var retentionName by remember(editingSite) { mutableStateOf(editingSite?.retentionName.orEmpty()) }
    var retentionPhone by remember(editingSite) { mutableStateOf(editingSite?.retentionPhone.orEmpty()) }
    var socName by remember(editingSite) { mutableStateOf(editingSite?.socName.orEmpty()) }
    var socPhone by remember(editingSite) { mutableStateOf(editingSite?.socPhone.orEmpty()) }
    var keyLocation by remember(editingSite) { mutableStateOf(editingSite?.keyLocation.orEmpty()) }
    var accessHours by remember(editingSite) { mutableStateOf(editingSite?.accessHours.orEmpty()) }
    var accessWarning by remember(editingSite) { mutableStateOf(editingSite?.accessWarning.orEmpty()) }
    var powerSource by remember(editingSite) { mutableStateOf(editingSite?.powerSource.orEmpty()) }
    var meterNumber by remember(editingSite) { mutableStateOf(editingSite?.meterNumber.orEmpty()) }
    var lockCode by remember(editingSite) { mutableStateOf(editingSite?.lockCode.orEmpty()) }
    var emergencyNotes by remember(editingSite) { mutableStateOf(editingSite?.emergencyNotes.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var govMenuExpanded by remember { mutableStateOf(false) }

    fun applySmartParse(raw: String) {
        val parsed = SmartLocationParser.parseSingleInput(raw)
        if (!parsed.isValid) {
            parseSuccess = false
            parseFeedback = context.getString(R.string.msg_smart_parse_failed)
            return
        }
        if (parsed.latitude != null && parsed.longitude != null) {
            latText = String.format(Locale.US, "%.6f", parsed.latitude)
            lngText = String.format(Locale.US, "%.6f", parsed.longitude)
        }
        if (parsed.mapsUrl.isNotBlank()) {
            mapsUrl = parsed.mapsUrl
        }
        if (parsed.detectedOperator != null) {
            selectedOperator = parsed.detectedOperator
        }
        if (siteCode.isBlank() && parsed.suggestedCode.isNotBlank()) {
            siteCode = parsed.suggestedCode
        }
        if (name.isBlank() && parsed.suggestedName.isNotBlank()) {
            name = parsed.suggestedName
        }
        parseSuccess = true
        parseFeedback = context.getString(R.string.msg_smart_parsed)
        validationError = null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sheet Title Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(
                        if (editingSite == null) R.string.form_title_add else R.string.form_title_edit
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("editor_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close)
                    )
                }
            }

            // Smart Link / Coordinates Extractor Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.form_smart_parse_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                if (clipText.isBlank()) {
                                    parseSuccess = false
                                    parseFeedback = context.getString(R.string.msg_clipboard_empty)
                                } else {
                                    smartInput = clipText
                                    applySmartParse(clipText)
                                }
                            },
                            modifier = Modifier.testTag("paste_clipboard_button")
                        ) {
                            Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_paste_clipboard))
                        }
                    }

                    OutlinedTextField(
                        value = smartInput,
                        onValueChange = {
                            smartInput = it
                            if (it.length > 8) applySmartParse(it)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_parse_input"),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.form_smart_parse_hint),
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        maxLines = 2
                    )

                    if (parseFeedback != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (parseSuccess) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = parseFeedback!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (parseSuccess) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Operator Selector Cards (2x2 grid for all 4 operators)
            Text(
                text = stringResource(R.string.form_operator_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TelecomOperator.entries.chunked(2).forEach { rowOps ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowOps.forEach { op ->
                            val selected = selectedOperator == op
                            val bg = if (selected) op.containerColor() else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            val borderColor = if (selected) op.brandColor else Color.Transparent
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(bg)
                                    .border(2.dp, borderColor, RoundedCornerShape(14.dp))
                                    .testTag("editor_operator_${op.id.lowercase()}")
                                    .clickable { selectedOperator = op },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(op.brandColor)
                                    )
                                    Text(
                                        text = op.displayName(isEn),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) op.onContainerColor() else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Site Name & Code
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    validationError = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_name_input"),
                label = { Text(stringResource(R.string.form_site_name_label)) },
                placeholder = { Text(stringResource(R.string.form_site_name_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = siteCode,
                onValueChange = { siteCode = it.uppercase(Locale.US) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_code_input"),
                label = { Text(stringResource(R.string.form_site_code_label)) },
                placeholder = { Text(stringResource(R.string.form_site_code_hint)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                shape = RoundedCornerShape(14.dp)
            )

            // Coordinates Row (LTR numeric inputs)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = {
                            latText = SmartLocationParser.normalizeDigits(it)
                            validationError = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_lat_input"),
                        label = { Text(stringResource(R.string.form_lat_label)) },
                        placeholder = { Text("30.0444") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = {
                            lngText = SmartLocationParser.normalizeDigits(it)
                            validationError = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_lng_input"),
                        label = { Text(stringResource(R.string.form_lng_label)) },
                        placeholder = { Text("31.2357") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            // Direct Maps URL fallback
            OutlinedTextField(
                value = mapsUrl,
                onValueChange = {
                    mapsUrl = it.trim()
                    validationError = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_url_input"),
                label = { Text(stringResource(R.string.form_url_label)) },
                placeholder = { Text("https://maps.app.goo.gl/...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            // Site Type Chips
            Text(
                text = stringResource(R.string.form_site_type_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SiteType.entries.forEach { type ->
                    FilterChip(
                        selected = siteType == type,
                        onClick = { siteType = type },
                        label = { Text(type.displayLabel(isEn)) }
                    )
                }
            }

            // Governorate Dropdown + Area
            ExposedDropdownMenuBox(
                expanded = govMenuExpanded,
                onExpandedChange = { govMenuExpanded = !govMenuExpanded }
            ) {
                OutlinedTextField(
                    value = governorate,
                    onValueChange = { governorate = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable, true),
                    label = { Text(stringResource(R.string.form_governorate_label)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = govMenuExpanded) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                ExposedDropdownMenu(
                    expanded = govMenuExpanded,
                    onDismissRequest = { govMenuExpanded = false }
                ) {
                    EGYPT_GOVERNORATES.forEach { gov ->
                        DropdownMenuItem(
                            text = { Text(gov) },
                            onClick = {
                                governorate = gov
                                govMenuExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = area,
                onValueChange = { area = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.form_area_label)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            // Site Field Status Chips
            Text(
                text = tr("حالة الموقع", "Site Status"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                com.example.data.SiteStatus.entries.forEach { st ->
                    FilterChip(
                        selected = siteStatus == st,
                        onClick = { siteStatus = st },
                        label = { Text(st.displayLabel(isEn)) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(st.badgeColor)
                            )
                        }
                    )
                }
            }

            // Guard & Access Info Section
            Text(
                text = tr("بيانات الوصول الميداني (اختياري)", "Field Access Info (Optional)"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            // Retention / Negotiator (All Operators)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = retentionName,
                    onValueChange = { retentionName = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_retention_name_input"),
                    label = { Text(tr("الريتنشن / المفاوض", "Retention")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = retentionPhone,
                    onValueChange = { retentionPhone = com.example.data.SmartLocationParser.normalizeDigits(it) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_retention_phone_input"),
                    label = { Text(tr("رقم الريتنشن", "Retention Phone")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            // Operator-specific contact: Guard for Etisalat, SOC for Vodafone, Orange & WE
            if (selectedOperator == TelecomOperator.ETISALAT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = guardName,
                        onValueChange = { guardName = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_guard_name_input"),
                        label = { Text(tr("اسم الحارس (اتصالات)", "Guard Name (Etisalat)")) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = guardPhone,
                        onValueChange = { guardPhone = com.example.data.SmartLocationParser.normalizeDigits(it) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_guard_phone_input"),
                        label = { Text(tr("رقم الحارس", "Guard Phone")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = socName,
                        onValueChange = { socName = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_soc_name_input"),
                        label = { Text("SOC (${selectedOperator.displayName(isEn)})") },
                        placeholder = { Text(tr("اسم أو كود السوك", "SOC name or code")) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = socPhone,
                        onValueChange = { socPhone = com.example.data.SmartLocationParser.normalizeDigits(it) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_soc_phone_input"),
                        label = { Text(tr("رقم السوك", "SOC Phone")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }
            OutlinedTextField(
                value = keyLocation,
                onValueChange = { keyLocation = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(tr("مكان المفتاح / كود القفل", "Key Location / Lock Code")) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
            OutlinedTextField(
                value = accessHours,
                onValueChange = { accessHours = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(tr("مواعيد الدخول المسموحة", "Allowed Access Hours")) },
                placeholder = { Text(tr("مثال: يومياً 8 ص - 8 م", "e.g. Daily 8 AM - 8 PM")) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
            OutlinedTextField(
                value = accessWarning,
                onValueChange = { accessWarning = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(tr("تحذيرات الوصول", "Access Warnings")) },
                placeholder = { Text(tr("مثال: سلم حديد خارجي، طريق رملي...", "e.g. Exterior ladder, sandy road...")) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            // Power & Tower Technical Info Section
            Text(
                text = tr("معلومات التغذية والبرج (اختياري)", "Power & Tower Info (Optional)"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val powerPresets = if (isEn) POWER_SOURCE_PRESETS_EN else POWER_SOURCE_PRESETS
                powerPresets.forEach { preset ->
                    FilterChip(
                        selected = powerSource == preset,
                        onClick = { powerSource = if (powerSource == preset) "" else preset },
                        label = { Text(preset) }
                    )
                }
            }
            OutlinedTextField(
                value = powerSource,
                onValueChange = { powerSource = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_power_source_input"),
                label = { Text(tr("مصدر التغذية / الكهرباء", "Power Source")) },
                placeholder = { Text(tr("كهرباء عمومية، مولد، طاقة شمسية...", "Grid, generator, solar...")) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = meterNumber,
                    onValueChange = { meterNumber = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_meter_number_input"),
                    label = { Text(tr("رقم العداد", "Meter Number")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = lockCode,
                    onValueChange = { lockCode = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_lock_code_input"),
                    label = { Text(tr("كود القفل", "Lock Code")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }
            OutlinedTextField(
                value = emergencyNotes,
                onValueChange = { emergencyNotes = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_emergency_notes_input"),
                label = { Text(tr("ملاحظات الطوارئ والسلامة", "Emergency & Safety Notes")) },
                placeholder = { Text(tr("مثال: طفاية حريق، جهد عالي، كاميرات...", "e.g. Fire extinguisher, high voltage...")) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.form_notes_label)) },
                placeholder = { Text(stringResource(R.string.form_notes_hint)) },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp)
            )

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val lat = latText.trim().toDoubleOrNull()
                    val lng = lngText.trim().toDoubleOrNull()
                    val hasValidCoords = lat != null && lng != null && SmartLocationParser.isValidCoordPair(lat, lng)
                    val trimmedName = name.trim().ifBlank { siteCode.trim() }
                    if (trimmedName.isBlank() || (!hasValidCoords && mapsUrl.isBlank())) {
                        validationError = context.getString(R.string.msg_validation_error)
                        return@Button
                    }
                    onSave(
                        TelecomSiteEntity(
                            id = editingSite?.id ?: 0L,
                            siteCode = siteCode.trim(),
                            name = trimmedName,
                            operator = selectedOperator.id,
                            siteType = siteType.id,
                            governorate = governorate.trim(),
                            area = area.trim(),
                            latitude = if (hasValidCoords) lat else null,
                            longitude = if (hasValidCoords) lng else null,
                            mapsUrl = mapsUrl.trim(),
                            notes = notes.trim(),
                            isFavorite = editingSite?.isFavorite ?: false,
                            lastOpenedAt = editingSite?.lastOpenedAt ?: 0L,
                            createdAt = editingSite?.createdAt ?: System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis(),
                            guardName = guardName.trim(),
                            guardPhone = guardPhone.trim(),
                            retentionName = retentionName.trim(),
                            retentionPhone = retentionPhone.trim(),
                            socName = socName.trim(),
                            socPhone = socPhone.trim(),
                            keyLocation = keyLocation.trim(),
                            accessHours = accessHours.trim(),
                            accessWarning = accessWarning.trim(),
                            siteStatus = siteStatus.id,
                            inTodayRoute = editingSite?.inTodayRoute ?: false,
                            routeOrder = editingSite?.routeOrder ?: 0,
                            visitedToday = editingSite?.visitedToday ?: false,
                            lastVisitedAt = editingSite?.lastVisitedAt ?: 0L,
                            photoPaths = editingSite?.photoPaths.orEmpty(),
                            powerSource = powerSource.trim(),
                            meterNumber = meterNumber.trim(),
                            lockCode = lockCode.trim(),
                            emergencyNotes = emergencyNotes.trim()
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("editor_save_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (editingSite == null) R.string.action_save else R.string.action_update
                    ),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
