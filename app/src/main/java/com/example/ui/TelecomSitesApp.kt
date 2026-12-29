package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.SettingsInputAntenna
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.SortOrder
import com.example.data.TelecomSiteEntity
import com.example.ui.screens.InterferenceToolScreen
import com.example.ui.screens.MicrowaveLinksScreen
import com.example.ui.screens.OfficeBulkPasteSheet
import com.example.ui.screens.OfficeEditorSheet
import com.example.ui.screens.OfficesDirectoryScreen
import com.example.ui.screens.SiteDetailSheet
import com.example.ui.screens.SitesListScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.LocalDarkTheme
import com.example.util.AppLanguage
import com.example.util.AppThemeMode
import com.example.util.LocationHelper
import com.example.util.MapLauncher
import com.example.util.PhotoStorageHelper
import kotlinx.coroutines.launch

private enum class AppTab(
    val route: String,
    val arabicLabel: String,
    val englishLabel: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    SITES("sites", "المواقع", "Sites", Icons.Filled.CellTower, Icons.Outlined.CellTower),
    MICROWAVE("microwave", "اللينكات", "Links", Icons.Filled.SettingsInputAntenna, Icons.Outlined.SettingsInputAntenna),
    ANALYZE("analyze", "التحليل", "Analyze", Icons.Filled.Radar, Icons.Outlined.Radar),
    OFFICES("offices", "المكاتب", "Offices", Icons.Filled.Business, Icons.Outlined.Business),
    TOOLS("tools", "الإعدادات", "Settings", Icons.Filled.Tune, Icons.Outlined.Tune);

    fun label(isEnglish: Boolean): String = if (isEnglish) englishLabel else arabicLabel
}

@Composable
fun TelecomSitesApp(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    uiScale: Float = 1.0f,
    onUiScaleChange: (Float) -> Unit = {},
    language: AppLanguage = AppLanguage.AR,
    onLanguageChange: (AppLanguage) -> Unit = {},
    appLockEnabled: Boolean = false,
    onToggleAppLock: (Boolean) -> Unit = {},
    onLockNow: () -> Unit = {},
    viewModel: SitesViewModel = viewModel(),
    microwaveViewModel: MicrowaveLinksViewModel = viewModel(),
    interferenceViewModel: InterferenceViewModel = viewModel(),
    officesViewModel: OfficesViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val officesUiState by officesViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = LocalDarkTheme.current
    val isEn = language.isEnglish

    var currentTab by rememberSaveable { mutableStateOf(AppTab.SITES) }
    var detailSiteId by remember { mutableStateOf<Long?>(null) }

    val detailSiteFlow = remember(detailSiteId) {
        detailSiteId?.let { id -> viewModel.observeSiteById(id) }
    }
    val detailSite = detailSiteFlow?.collectAsStateWithLifecycle(initialValue = null)?.value

    var showLocationDeniedDialog by remember { mutableStateOf(false) }
    var pendingGpsForLinkA by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms.values.any { it }
        if (granted) {
            if (pendingGpsForLinkA) {
                pendingGpsForLinkA = false
                interferenceViewModel.useGpsForLinkA()
            } else if (currentTab == AppTab.ANALYZE) {
                interferenceViewModel.refreshGpsLocation(silent = false)
            } else {
                viewModel.refreshUserLocation(silent = false)
            }
        } else {
            pendingGpsForLinkA = false
            showLocationDeniedDialog = true
        }
    }

    val requestNearestOrLocation: () -> Unit = remember {
        {
            val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (hasFine || hasCoarse) {
                viewModel.refreshUserLocation(silent = false)
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }

    val requestRfGpsLocation: () -> Unit = remember {
        {
            val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (hasFine || hasCoarse) {
                interferenceViewModel.refreshGpsLocation(silent = false)
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }

    val requestRfLinkAGps: () -> Unit = remember {
        {
            val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (hasFine || hasCoarse) {
                interferenceViewModel.useGpsForLinkA()
            } else {
                pendingGpsForLinkA = true
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }

    // Events flow for Toast / Snackbar messages
    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        officesViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val handleCopy: (TelecomSiteEntity) -> Unit = remember(context) {
        { site -> MapLauncher.copySiteCoordinatesOrUrl(context, site) }
    }
    val handleShare: (TelecomSiteEntity) -> Unit = remember(context) {
        { site ->
            val shareText = buildString {
                append(site.siteCode.ifBlank { site.name })
                append(" (").append(site.operatorEnum.displayName(isEn)).append(")")
                if (site.hasCoordinates) append("\n").append(site.formattedCoordinates())
                if (site.mapsUrl.isNotBlank()) append("\n").append(site.mapsUrl)
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            context.startActivity(Intent.createChooser(intent, "مشاركة بيانات الموقع"))
        }
    }

    val handleNoOpSite: (TelecomSiteEntity) -> Unit = remember { {} }
    val handleNoOpUnit: () -> Unit = remember { {} }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            currentTab = tab
                            if (tab == AppTab.SITES && uiState.sortOrder == SortOrder.NEAREST && uiState.userLocation == null) {
                                requestNearestOrLocation()
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label(isEn)
                            )
                        },
                        label = {
                            Text(
                                text = tab.label(isEn),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.testTag("nav_tab_${tab.route}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val contentModifier = Modifier.fillMaxSize()
                    when (currentTab) {
                        AppTab.SITES -> {
                            SitesListScreen(
                                uiState = uiState,
                                onSearchChange = viewModel::updateSearchQuery,
                                onSelectOperator = viewModel::selectOperator,
                                onSelectGovernorate = viewModel::selectGovernorate,
                                onSelectStatus = viewModel::selectStatus,
                                onToggleFavoritesOnly = viewModel::toggleFavoritesFilter,
                                onSelectSortOrder = viewModel::updateSortOrder,
                                onRequestNearestSort = requestNearestOrLocation,
                                onClearFilters = viewModel::clearFilters,
                                onOpenDetails = { detailSiteId = it.id },
                                onOpenLocation = { MapLauncher.openSiteLocation(context, it) },
                                onDirections = { MapLauncher.openDirections(context, it) },
                                onCallGuard = { MapLauncher.dialPhone(context, it) },
                                onWhatsApp = { site, phone, role -> MapLauncher.openWhatsAppForSite(context, phone, site, role) },
                                appLockEnabled = appLockEnabled,
                                onLockNow = onLockNow,
                                onToggleThemeQuick = {
                                    val next = when (themeMode) {
                                        AppThemeMode.SYSTEM -> AppThemeMode.DARK
                                        AppThemeMode.DARK -> AppThemeMode.LIGHT
                                        AppThemeMode.LIGHT -> AppThemeMode.SYSTEM
                                    }
                                    onThemeModeChange(next)
                                },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onToggleRoute = viewModel::toggleTodayRoute,
                                onCopy = handleCopy,
                                onShare = handleShare,
                                onEdit = handleNoOpSite,
                                onAddClick = handleNoOpUnit,
                                onImportClick = handleNoOpUnit,
                                modifier = contentModifier
                            )
                        }

                        AppTab.MICROWAVE -> {
                            LaunchedEffect(Unit) { microwaveViewModel.ensureLoaded() }
                            val mwUiState by microwaveViewModel.uiState.collectAsStateWithLifecycle()
                            MicrowaveLinksScreen(
                                uiState = mwUiState,
                                onSelectOperator = microwaveViewModel::selectOperator,
                                onSearchChange = microwaveViewModel::updateSearchQuery,
                                modifier = contentModifier
                            )
                        }

                        AppTab.ANALYZE -> {
                            LaunchedEffect(Unit) { interferenceViewModel.ensureInitialized() }
                            val rfUiState by interferenceViewModel.uiState.collectAsStateWithLifecycle()
                            InterferenceToolScreen(
                                uiState = rfUiState,
                                onSetMode = interferenceViewModel::setMode,
                                onSelectOperator = interferenceViewModel::selectOperator,
                                onSelectRadius = interferenceViewModel::selectRadius,
                                onCustomLocationChange = interferenceViewModel::updateCustomLocationInput,
                                onApplyCustomLocation = interferenceViewModel::applyCustomLocation,
                                onLinkAInputChange = interferenceViewModel::updateLinkAInput,
                                onLinkBInputChange = interferenceViewModel::updateLinkBInput,
                                onUseGpsForLinkA = requestRfLinkAGps,
                                onAnalyzePlannedLink = interferenceViewModel::analyzePlannedLink,
                                onRequestGpsLocation = requestRfGpsLocation,
                                onOpenSite = { detailSiteId = it.id },
                                modifier = contentModifier
                            )
                        }

                        AppTab.OFFICES -> {
                            OfficesDirectoryScreen(
                                uiState = officesUiState,
                                onSelectCategory = officesViewModel::selectCategory,
                                onSearchQueryChange = officesViewModel::updateSearchQuery,
                                onAddNewContact = officesViewModel::openEditorForNew,
                                onEditContact = officesViewModel::openEditorForEdit,
                                onDeleteContact = officesViewModel::deleteContact,
                                onOpenBulkPaste = officesViewModel::openBulkPasteDialog,
                                modifier = contentModifier
                            )
                        }

                        AppTab.TOOLS -> {
                            LaunchedEffect(uiState.userLocation) { viewModel.refreshBestNetworkIfNeeded() }
                            ToolsScreen(
                                uiState = uiState,
                                themeMode = themeMode,
                                onThemeModeChange = onThemeModeChange,
                                uiScale = uiScale,
                                onUiScaleChange = onUiScaleChange,
                                language = language,
                                onLanguageChange = onLanguageChange,
                                appLockEnabled = appLockEnabled,
                                onToggleAppLock = onToggleAppLock,
                                onLockNow = onLockNow,
                                onRequestLocation = requestNearestOrLocation,
                                onOpenSite = { detailSiteId = it.id },
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }
    }

    // Site Detail & Visit Log Sheet
    detailSite?.let { site ->
        val siteDistance = remember(site.id, uiState.userLocation) {
            uiState.userLocation?.let { loc ->
                if (site.hasCoordinates) LocationHelper.distanceMeters(loc.latitude, loc.longitude, site.latitude!!, site.longitude!!)
                else null
            }
        }
        SiteDetailSheet(
            site = site,
            distanceMeters = siteDistance,
            visitsFlow = viewModel.observeVisitsForSite(site.id),
            onDismiss = { detailSiteId = null },
            onOpenLocation = { MapLauncher.openSiteLocation(context, site) },
            onDirections = { MapLauncher.openDirections(context, site) },
            onCallGuard = { MapLauncher.dialPhone(context, it) },
            onWhatsApp = { phone, role -> MapLauncher.openWhatsAppForSite(context, phone, site, role) },
            onSelectCoLocated = { detailSiteId = it.id },
            onToggleRoute = { viewModel.toggleTodayRoute(site) },
            onCopy = { handleCopy(site) },
            onShare = { handleShare(site) },
            onEdit = { handleNoOpSite(site) },
            onAddPhotoUri = { uri ->
                viewModel.addPhotoFromUri(site, uri)
            },
            onRemovePhoto = { photoPath ->
                viewModel.removePhoto(site, photoPath)
            },
            onAddVisitLog = { summary, statusAfter ->
                viewModel.addVisitLog(site.id, summary, statusAfter)
            },
            onDeleteVisitLog = { logId ->
                viewModel.deleteVisitLog(logId)
            }
        )
    }

    // Office Editor Sheet & Bulk Paste Sheet
    if (officesUiState.isEditorOpen && officesUiState.editingContact != null) {
        OfficeEditorSheet(
            initialContact = officesUiState.editingContact!!,
            onSave = officesViewModel::saveContact,
            onDismiss = officesViewModel::closeEditor
        )
    }

    if (officesUiState.isBulkPasteOpen) {
        OfficeBulkPasteSheet(
            onImport = officesViewModel::bulkImportFrontFilter,
            onDismiss = officesViewModel::closeBulkPasteDialog
        )
    }

    // Location Permission Denied Dialog
    if (showLocationDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showLocationDeniedDialog = false },
            title = { Text(text = "صلاحية الموقع غير ممررة") },
            text = {
                Text(
                    text = "لإيجاد الأقرب وحساب المسافات وتحديد موقعك الدقيق على الخريطة، يُرجى منح صلاحية GPS من إعدادات الجهاز."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLocationDeniedDialog = false
                        MapLauncher.openAppSettings(context)
                    }
                ) {
                    Text(text = "فتح الإعدادات")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocationDeniedDialog = false }) {
                    Text(text = "إلغاء")
                }
            }
        )
    }
}
