package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SiteStatus
import com.example.data.TelecomSiteEntity
import com.example.data.VisitLogEntity
import com.example.ui.components.OperatorBadgePill
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.isEnglish
import com.example.ui.theme.tr
import com.example.util.LocationHelper
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteDetailSheet(
    site: TelecomSiteEntity,
    distanceMeters: Double?,
    coLocatedSites: List<Pair<TelecomSiteEntity, Double>> = emptyList(),
    visitsFlow: Flow<List<VisitLogEntity>>,
    onDismiss: () -> Unit,
    onOpenLocation: () -> Unit,
    onDirections: () -> Unit,
    onCallGuard: (String) -> Unit,
    onWhatsApp: (phone: String, roleLabel: String) -> Unit,
    onSelectCoLocated: (TelecomSiteEntity) -> Unit = {},
    onToggleRoute: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onAddPhotoUri: (android.net.Uri) -> Unit,
    onRemovePhoto: (String) -> Unit,
    onAddVisitLog: (summary: String, statusAfter: SiteStatus) -> Unit,
    onDeleteVisitLog: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val visits by visitsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val isEn = isEnglish()

    val context = LocalContext.current
    var visitNote by remember { mutableStateOf("") }
    var visitStatus by remember(site.siteStatus) { mutableStateOf(site.statusEnum) }
    var previewPhotoPath by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showCameraDeniedDialog by remember { mutableStateOf(false) }

    val legacyGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) onAddPhotoUri(uri)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAddPhotoUri(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraUri
        pendingCameraUri = null
        if (success && captured != null) {
            onAddPhotoUri(captured)
        }
    }

    val launchCameraSafely: () -> Unit = {
        val pair = com.example.util.PhotoStorageHelper.createCameraTempUri(context)
        if (pair == null) {
            Toast.makeText(
                context,
                if (isEn) "Unable to initialize camera storage" else "تعذر تجهيز ملف الكاميرا",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            pendingCameraUri = pair.second
            runCatching { cameraLauncher.launch(pair.second) }.onFailure {
                pendingCameraUri = null
                Toast.makeText(
                    context,
                    if (isEn) "No camera app available" else "لا يوجد تطبيق كاميرا متاح على الجهاز",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraSafely()
        } else {
            showCameraDeniedDialog = true
        }
    }

    val requestCameraPhoto: () -> Unit = {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            launchCameraSafely()
        } else {
            runCatching { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                .onFailure { showCameraDeniedDialog = true }
        }
    }

    val openGallerySafely: () -> Unit = {
        runCatching {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }.onFailure {
            runCatching { legacyGalleryLauncher.launch("image/*") }.onFailure {
                Toast.makeText(
                    context,
                    if (isEn) "Unable to open photo gallery" else "تعذر فتح معرض الصور",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    if (showCameraDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showCameraDeniedDialog = false },
            title = { Text(tr("صلاحية الكاميرا مطلوبة", "Camera Permission Required")) },
            text = {
                Text(
                    tr(
                        "اسمح للتطبيق باستخدام الكاميرا لتصوير الموقع وحفظ الصور أوفلاين بدون أي مشاكل.",
                        "Please allow camera permission so the app can capture and save site photos offline."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showCameraDeniedDialog = false
                    com.example.util.MapLauncher.openAppSettings(context)
                }) {
                    Text(tr("فتح الإعدادات", "Open Settings"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCameraDeniedDialog = false }) {
                    Text(tr("إلغاء", "Cancel"))
                }
            }
        )
    }

    BackHandler { onDismiss() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OperatorBadgePill(site.operatorEnum)
                    StatusBadgePill(site.statusEnum)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = tr("إغلاق", "Close"))
                }
            }

            Text(
                text = site.name,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (site.siteCode.isNotBlank()) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = site.siteCode,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                val locationLabel = listOf(site.governorate, site.area).filter { it.isNotBlank() }.joinToString(" • ")
                if (locationLabel.isNotBlank()) {
                    Text(
                        text = locationLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (distanceMeters != null) {
                    Text(
                        text = "• ${LocationHelper.formatDistance(distanceMeters, isEn)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // Primary instant actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenLocation,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_open_location_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = site.operatorEnum.brandColor,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(tr("افتح اللوكيشن", "Open Location"), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onDirections,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(tr("توجيه", "Directions"))
                }
            }

            // Quick utility row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = site.inTodayRoute,
                    onClick = onToggleRoute,
                    label = { Text(if (site.inTodayRoute) tr("في قائمة اليوم", "In Today's Route") else tr("أضف لقائمة اليوم", "Add to Today")) },
                    leadingIcon = { Icon(Icons.Filled.PlaylistAddCheck, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("detail_route_chip")
                )
                OutlinedButton(onClick = onCopy, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(tr("نسخ", "Copy"))
                }
                OutlinedButton(onClick = onShare, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(tr("مشاركة", "Share"))
                }
            }

            // Warning banner if accessWarning exists
            if (site.accessWarning.isNotBlank()) {
                Surface(
                    color = SignalAmber.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = SignalAmber, modifier = Modifier.size(20.dp))
                        Text(
                            text = site.accessWarning,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Field Access Card (Guard, Key, Hours, Notes)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = tr("بيانات الوصول الميداني", "Field Access Info"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Retention / Negotiator (All Operators): WhatsApp + Call
                    if (site.retentionName.isNotBlank() || site.retentionPhone.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DetailInfoRow(
                                icon = Icons.Filled.Person,
                                label = tr("الريتنشن / المفاوض", "Retention / Negotiator"),
                                value = listOf(site.retentionName, site.retentionPhone).filter { it.isNotBlank() }.joinToString(" • "),
                                modifier = Modifier.weight(1f)
                            )
                            if (site.retentionPhone.isNotBlank()) {
                                Surface(
                                    onClick = { onWhatsApp(site.retentionPhone, if (isEn) "Retention" else "الريتنشن") },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("detail_retention_whatsapp_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF1FA855)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.Chat, contentDescription = tr("واتساب الريتنشن", "Retention WhatsApp"), tint = Color.White, modifier = Modifier.size(16.dp))
                                        Text(tr("واتساب", "WhatsApp"), color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Surface(
                                    onClick = { onCallGuard(site.retentionPhone) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("detail_retention_call_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondary
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Call, contentDescription = tr("اتصال بالريتنشن", "Call Retention"), tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Operator-specific contact: Guard for Etisalat, SOC for Vodafone, Orange & WE (Call ONLY)
                    if (site.operatorEnum == com.example.data.TelecomOperator.ETISALAT) {
                        if (site.guardName.isNotBlank() || site.guardPhone.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DetailInfoRow(
                                    icon = Icons.Filled.Person,
                                    label = tr("الحارس (اتصالات)", "Guard (Etisalat)"),
                                    value = listOf(site.guardName, site.guardPhone).filter { it.isNotBlank() }.joinToString(" • "),
                                    modifier = Modifier.weight(1f)
                                )
                                if (site.guardPhone.isNotBlank()) {
                                    Surface(
                                        onClick = { onWhatsApp(site.guardPhone, if (isEn) "Guard" else "الحارس") },
                                        modifier = Modifier.size(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF1FA855)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Filled.Chat, contentDescription = tr("واتساب الحارس", "Guard WhatsApp"), tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Button(
                                        onClick = { onCallGuard(site.guardPhone) },
                                        modifier = Modifier.height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = site.operatorEnum.brandColor)
                                    ) {
                                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(tr("اتصال", "Call"))
                                    }
                                }
                            }
                        }
                    } else if (site.socName.isNotBlank() || site.socPhone.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            DetailInfoRow(
                                icon = Icons.Filled.Person,
                                label = tr("السوك - SOC (${site.operatorEnum.arabicName})", "SOC (${site.operatorEnum.englishName})"),
                                value = listOf(site.socName, site.socPhone).filter { it.isNotBlank() }.joinToString(" • "),
                                modifier = Modifier.weight(1f)
                            )
                            if (site.socPhone.isNotBlank()) {
                                Button(
                                    onClick = { onCallGuard(site.socPhone) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("detail_soc_call_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = site.operatorEnum.brandColor)
                                ) {
                                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(tr("مكالمة", "Call"))
                                }
                            }
                        }
                    }

                    if (site.keyLocation.isNotBlank()) {
                        DetailInfoRow(Icons.Filled.Key, tr("مكان المفتاح", "Key Location"), site.keyLocation)
                    }
                    if (site.lockCode.isNotBlank()) {
                        DetailInfoRow(Icons.Filled.Lock, tr("كود القفل", "Lock Code"), site.lockCode)
                    }
                    if (site.powerSource.isNotBlank()) {
                        DetailInfoRow(Icons.Filled.Bolt, tr("مصدر التغذية", "Power Source"), site.powerSource)
                    }
                    if (site.meterNumber.isNotBlank()) {
                        DetailInfoRow(Icons.Filled.ElectricMeter, tr("رقم العداد", "Meter Number"), site.meterNumber)
                    }
                    if (site.accessHours.isNotBlank()) {
                        DetailInfoRow(Icons.Filled.Schedule, tr("مواعيد الدخول", "Access Hours"), site.accessHours)
                    }
                    if (site.emergencyNotes.isNotBlank()) {
                        DetailInfoRow(Icons.Filled.HealthAndSafety, tr("ملاحظات الطوارئ والسلامة", "Emergency & Safety"), site.emergencyNotes)
                    }
                    if (site.notes.isNotBlank()) {
                        Text(
                            text = tr("ملاحظات: ${site.notes}", "Notes: ${site.notes}"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val noContacts = site.guardName.isBlank() && site.guardPhone.isBlank() &&
                        site.retentionName.isBlank() && site.retentionPhone.isBlank() &&
                        site.socName.isBlank() && site.socPhone.isBlank()
                    val noTech = site.powerSource.isBlank() && site.meterNumber.isBlank() &&
                        site.lockCode.isBlank() && site.emergencyNotes.isBlank()
                    if (noContacts && noTech && site.keyLocation.isBlank() && site.accessHours.isBlank() && site.notes.isBlank()) {
                        Text(
                            text = tr("لا توجد بيانات وصول إضافية مسجلة لهذا الموقع.", "No additional access info recorded for this site."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Co-location / Sharing Detection Card
            if (coLocatedSites.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CellTower,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tr("مواقع مشتركة / قريبة جداً (${coLocatedSites.size})", "Co-located / Nearby (${coLocatedSites.size})"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        coLocatedSites.forEach { (other, distMeters) ->
                            Surface(
                                onClick = { onSelectCoLocated(other) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = other.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = listOf(other.operatorEnum.displayName(isEn), other.siteCode)
                                                .filter { it.isNotBlank() }.joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = other.operatorEnum.brandColor
                                        )
                                    }
                                    Text(
                                        text = LocationHelper.formatDistance(distMeters, isEn),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Offline Site Photos Section (Camera with runtime permission + safe Photo Picker)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = tr("صور الموقع أوفلاين (${site.photoList.size})", "Offline Photos (${site.photoList.size})"),
                    style = MaterialTheme.typography.titleMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        onClick = requestCameraPhoto,
                        modifier = Modifier.testTag("capture_site_photo_button")
                    ) {
                        Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(tr("تصوير", "Camera"))
                    }
                    TextButton(
                        onClick = openGallerySafely,
                        modifier = Modifier.testTag("add_site_photo_button")
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(tr("المعرض", "Gallery"))
                    }
                }
            }

            if (site.photoList.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    site.photoList.forEach { path ->
                        val bitmap = remember(path) {
                            runCatching {
                                val file = File(path)
                                if (file.exists()) {
                                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                                    BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
                                } else null
                            }.getOrNull()
                        }
                        if (bitmap != null) {
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { previewPhotoPath = path }
                            ) {
                                Image(
                                    bitmap = bitmap,
                                    contentDescription = tr("صورة الموقع", "Site photo"),
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.6f))
                                        .clickable { onRemovePhoto(path) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = tr("حذف الصورة", "Delete photo"),
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Visit Logs Section
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                Text(
                    text = tr("سجل الزيارات (${visits.size})", "Visit Logs (${visits.size})"),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            OutlinedTextField(
                value = visitNote,
                onValueChange = { visitNote = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("visit_note_input"),
                placeholder = { Text(tr("اكتب ملخص الزيارة أو العطل...", "Write visit or fault summary...")) },
                shape = RoundedCornerShape(14.dp),
                singleLine = false,
                maxLines = 2
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SiteStatus.entries.forEach { st ->
                        FilterChip(
                            selected = visitStatus == st,
                            onClick = { visitStatus = st },
                            label = { Text(st.displayLabel(isEn)) }
                        )
                    }
                }
                Button(
                    onClick = {
                        onAddVisitLog(visitNote, visitStatus)
                        visitNote = ""
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_visit_log_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(tr("تسجيل", "Log"))
                }
            }

            visits.forEach { visit ->
                val dateStr = remember(visit.visitedAt) {
                    SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(Date(visit.visitedAt))
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = dateStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                StatusBadgePill(visit.statusEnum)
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = visit.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = { onDeleteVisitLog(visit.id) }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = tr("حذف الزيارة", "Delete visit"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Fullscreen photo preview dialog
    previewPhotoPath?.let { path ->
        val fullBitmap = remember(path) {
            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
        if (fullBitmap != null) {
            Dialog(
                onDismissRequest = { previewPhotoPath = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.92f))
                        .clickable { previewPhotoPath = null },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = fullBitmap,
                        contentDescription = tr("معاينة الصورة", "Photo preview"),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentScale = ContentScale.Fit
                    )
                    IconButton(
                        onClick = { previewPhotoPath = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(24.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = tr("إغلاق", "Close"), tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(18.dp)
        )
        Column {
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
}
