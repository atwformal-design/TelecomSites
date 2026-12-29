package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.BestNetworkAnalysis
import com.example.data.LastImportInfo
import com.example.data.SiteMergePreview
import com.example.data.SiteMergeResult
import com.example.data.SiteStatus
import com.example.data.SitesRepository
import com.example.data.SmartLocationParser
import com.example.data.SortOrder
import com.example.data.TelecomOperator
import com.example.data.TelecomSiteEntity
import com.example.data.VisitLogEntity
import com.example.util.BackupManager
import com.example.util.DeviceGeoPoint
import com.example.util.LocationHelper
import com.example.util.PhotoStorageHelper
import com.example.util.SearchNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ExportFormat { CSV, JSON, KML }

data class OperatorCounts(
    val total: Int = 0,
    val etisalat: Int = 0,
    val vodafone: Int = 0,
    val orange: Int = 0,
    val we: Int = 0,
    val favorites: Int = 0,
    val routeCount: Int = 0
) {
    fun forOperator(operator: TelecomOperator): Int = when (operator) {
        TelecomOperator.ETISALAT -> etisalat
        TelecomOperator.VODAFONE -> vodafone
        TelecomOperator.ORANGE -> orange
        TelecomOperator.WE -> we
    }
}

private data class FilterState(
    val selectedOperator: TelecomOperator? = null,
    val selectedGovernorate: String? = null,
    val selectedStatus: SiteStatus? = null,
    val favoritesOnly: Boolean = false,
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.NEWEST
)

private data class SearchResultBundle(
    val filteredSites: List<TelecomSiteEntity> = emptyList(),
    val totalMatchCount: Int = 0,
    val hasMoreMatches: Boolean = false,
    val distanceMap: Map<Long, Double> = emptyMap(),
    val pastedPoint: DeviceGeoPoint? = null
)

data class SitesUiState(
    val allSites: List<TelecomSiteEntity> = emptyList(),
    val filteredSites: List<TelecomSiteEntity> = emptyList(),
    val recentSites: List<TelecomSiteEntity> = emptyList(),
    val favoriteSites: List<TelecomSiteEntity> = emptyList(),
    val routeSites: List<TelecomSiteEntity> = emptyList(),
    val availableGovernorates: List<String> = emptyList(),
    val distanceMap: Map<Long, Double> = emptyMap(),
    val userLocation: DeviceGeoPoint? = null,
    val counts: OperatorCounts = OperatorCounts(),
    val selectedOperator: TelecomOperator? = null,
    val selectedGovernorate: String? = null,
    val selectedStatus: SiteStatus? = null,
    val favoritesOnly: Boolean = false,
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val lastImportInfo: LastImportInfo? = null,
    val pendingMergePreview: SiteMergePreview? = null,
    val pastedSearchPoint: DeviceGeoPoint? = null,
    val bestNetworkAnalysis: BestNetworkAnalysis? = null,
    val hasAnySites: Boolean = true,
    val totalMatchCount: Int = 0,
    val hasMoreMatches: Boolean = false,
    val isLoading: Boolean = true
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SitesViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = SitesRepository(
        dao = db.telecomSiteDao(),
        visitLogDao = db.visitLogDao(),
        appContext = application.applicationContext,
        database = db
    )

    private val filterState = MutableStateFlow(FilterState())
    private val debouncedQuery = filterState
        .map { it.searchQuery }
        .distinctUntilChanged()
        .debounce { q -> if (q.isBlank()) 0L else 65L }
    private val userLocation = MutableStateFlow<DeviceGeoPoint?>(null)
    private val pendingMergePreview = MutableStateFlow<SiteMergePreview?>(null)
    private val bestNetworkAnalysis = MutableStateFlow<BestNetworkAnalysis?>(null)
    private val dataVersion = MutableStateFlow(0)

    private var lastBestNetworkCenter: DeviceGeoPoint? = null
    private var lastBestNetworkVersion: Int = -1

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.seedFromBundledAssetsIfNeeded()
            dataVersion.value++
        }
        viewModelScope.launch(Dispatchers.IO) {
            userLocation.value = LocationHelper.getBestLastKnownLocation(getApplication())
        }
    }

    private val hasAnySitesFlow: Flow<Boolean> = repository.hasAnySites.distinctUntilChanged()

    private val searchBundleFlow: Flow<SearchResultBundle> = combine(
        filterState.map { it.copy(searchQuery = "") }.distinctUntilChanged(),
        debouncedQuery,
        userLocation,
        dataVersion
    ) { filtersNoQuery, query, location, ver ->
        SearchTrigger(filtersNoQuery, query, location, ver)
    }.flatMapLatest { trigger ->
        kotlinx.coroutines.flow.flow {
            val filtersNoQuery = trigger.filtersNoQuery
            val query = trigger.query
            val location = trigger.location

            val pastedPoint = rememberPastedPoint(query)
            val referencePoint = pastedPoint ?: location
            val isTextSearchActive = pastedPoint == null && SearchNormalizer.tokenize(query).isNotEmpty()
            val isNearestMode = pastedPoint != null || filtersNoQuery.sortOrder == SortOrder.NEAREST

            val shouldFetchSites = (isTextSearchActive && filtersNoQuery.selectedOperator != null) ||
                isNearestMode ||
                (filtersNoQuery.selectedGovernorate != null) ||
                (filtersNoQuery.selectedStatus != null) ||
                filtersNoQuery.favoritesOnly

            if (!shouldFetchSites) {
                emit(SearchResultBundle(pastedPoint = pastedPoint))
                return@flow
            }

            if (pastedPoint != null || (isNearestMode && !isTextSearchActive)) {
                if (referencePoint == null) {
                    emit(SearchResultBundle(pastedPoint = pastedPoint))
                    return@flow
                }
                val limit = if (pastedPoint != null) 25 else MAX_SEARCH_SUGGESTIONS
                val (sites, distances) = repository.findNearestSitesFast(
                    center = referencePoint,
                    operator = filtersNoQuery.selectedOperator,
                    limit = limit
                )
                emit(
                    SearchResultBundle(
                        filteredSites = sites,
                        totalMatchCount = sites.size,
                        hasMoreMatches = false,
                        distanceMap = distances,
                        pastedPoint = pastedPoint
                    )
                )
            } else {
                val res = repository.querySitesFastNoCount(
                    operator = filtersNoQuery.selectedOperator,
                    governorate = filtersNoQuery.selectedGovernorate,
                    status = filtersNoQuery.selectedStatus,
                    favoritesOnly = filtersNoQuery.favoritesOnly,
                    searchQuery = query,
                    sortOrder = filtersNoQuery.sortOrder,
                    limit = MAX_SEARCH_SUGGESTIONS
                )
                val distMap = if (referencePoint != null && res.items.isNotEmpty()) {
                    val map = HashMap<Long, Double>(res.items.size)
                    for (site in res.items) {
                        val sLat = site.latitude ?: continue
                        val sLng = site.longitude ?: continue
                        map[site.id] = LocationHelper.distanceMeters(
                            referencePoint.latitude,
                            referencePoint.longitude,
                            sLat,
                            sLng
                        )
                    }
                    map
                } else {
                    emptyMap()
                }
                emit(
                    SearchResultBundle(
                        filteredSites = res.items,
                        totalMatchCount = res.items.size,
                        hasMoreMatches = res.hasMore,
                        distanceMap = distMap,
                        pastedPoint = pastedPoint
                    )
                )
            }
        }
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    private data class SearchTrigger(
        val filtersNoQuery: FilterState,
        val query: String,
        val location: DeviceGeoPoint?,
        val version: Int
    )

    val uiState: StateFlow<SitesUiState> = combine(
        searchBundleFlow,
        hasAnySitesFlow,
        filterState,
        bestNetworkAnalysis,
        pendingMergePreview
    ) { bundle, hasAny, filters, bestNet, merge ->
        SitesUiState(
            filteredSites = bundle.filteredSites,
            distanceMap = bundle.distanceMap,
            userLocation = userLocation.value,
            selectedOperator = filters.selectedOperator,
            selectedGovernorate = filters.selectedGovernorate,
            selectedStatus = filters.selectedStatus,
            favoritesOnly = filters.favoritesOnly,
            searchQuery = filters.searchQuery,
            sortOrder = filters.sortOrder,
            lastImportInfo = repository.lastImportInfo.value,
            pendingMergePreview = merge,
            pastedSearchPoint = bundle.pastedPoint,
            bestNetworkAnalysis = bestNet,
            hasAnySites = hasAny,
            totalMatchCount = bundle.totalMatchCount,
            hasMoreMatches = bundle.hasMoreMatches,
            isLoading = false
        )
    }.distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SitesUiState()
        )

    fun refreshBestNetworkIfNeeded() {
        val loc = userLocation.value ?: return
        val ver = dataVersion.value
        val prev = lastBestNetworkCenter
        if (prev != null && lastBestNetworkVersion == ver) {
            val moved = LocationHelper.distanceMeters(prev.latitude, prev.longitude, loc.latitude, loc.longitude)
            if (moved < 100.0 && bestNetworkAnalysis.value != null) return
        }
        lastBestNetworkCenter = loc
        lastBestNetworkVersion = ver
        viewModelScope.launch {
            bestNetworkAnalysis.value = repository.findBestNetworkAnalysisFast(
                center = loc,
                isFromPastedPoint = false
            )
        }
    }

    fun observeSiteById(id: Long): Flow<TelecomSiteEntity?> = repository.observeSiteById(id)

    suspend fun findCoLocatedSites(site: TelecomSiteEntity): List<Pair<TelecomSiteEntity, Double>> =
        repository.findCoLocatedSites(site)

    fun observeVisitsForSite(siteId: Long): Flow<List<VisitLogEntity>> =
        repository.observeVisitsForSite(siteId)

    fun selectOperator(operator: TelecomOperator?) {
        filterState.value = filterState.value.copy(selectedOperator = operator)
    }

    fun selectGovernorate(gov: String?) {
        filterState.value = filterState.value.copy(selectedGovernorate = gov)
    }

    fun selectStatus(status: SiteStatus?) {
        filterState.value = filterState.value.copy(selectedStatus = status)
    }

    fun toggleFavoritesFilter() {
        filterState.value = filterState.value.copy(favoritesOnly = !filterState.value.favoritesOnly)
    }

    fun updateSearchQuery(query: String) {
        filterState.value = filterState.value.copy(searchQuery = query)
    }

    fun updateSortOrder(order: SortOrder) {
        filterState.value = filterState.value.copy(sortOrder = order)
        if (order == SortOrder.NEAREST) {
            refreshUserLocation(silent = false)
        }
    }

    fun refreshUserLocation(silent: Boolean = false) {
        viewModelScope.launch {
            val loc = LocationHelper.getCurrentOrBestLocation(getApplication())
            userLocation.value = loc
            if (!silent) {
                if (loc == null) {
                    _events.emit("تأكد من تفعيل GPS ومنح صلاحية الموقع لحساب المسافات")
                } else {
                    _events.emit("تم تحديث موقعك وترتيب المسافات")
                }
            }
        }
    }

    fun clearFilters() {
        filterState.value = FilterState(sortOrder = filterState.value.sortOrder)
    }

    fun saveSite(site: TelecomSiteEntity) {
        viewModelScope.launch {
            val isNew = site.id == 0L
            if (isNew) {
                val duplicate = repository.findDuplicateFor(site)
                if (duplicate != null) {
                    _events.emit("الموقع ده موجود بالفعل (${duplicate.name}) — لم يتم تكراره")
                    return@launch
                }
            }
            repository.saveSite(site)
            dataVersion.value++
            _events.emit(if (isNew) "تم حفظ الموقع بنجاح" else "تم تحديث الموقع بنجاح")
        }
    }

    fun deleteSite(site: TelecomSiteEntity) {
        viewModelScope.launch {
            repository.deleteSite(site)
            dataVersion.value++
            _events.emit("تم حذف الموقع")
        }
    }

    fun toggleFavorite(site: TelecomSiteEntity) {
        viewModelScope.launch {
            repository.setFavorite(site.id, !site.isFavorite)
        }
    }

    fun markSiteOpened(site: TelecomSiteEntity) {
        viewModelScope.launch {
            repository.markOpened(site.id)
        }
    }

    fun toggleTodayRoute(site: TelecomSiteEntity) {
        viewModelScope.launch {
            val adding = !site.inTodayRoute
            repository.toggleTodayRoute(site)
            _events.emit(if (adding) "تمت إضافة الموقع لقائمة شغل النهاردة" else "تمت إزالة الموقع من قائمة اليوم")
        }
    }

    fun moveRouteItem(index: Int, moveUp: Boolean) {
        viewModelScope.launch {
            repository.moveRouteItem(uiState.value.routeSites, index, moveUp)
        }
    }

    fun toggleVisitedToday(site: TelecomSiteEntity) {
        viewModelScope.launch {
            val marking = !site.visitedToday
            repository.toggleVisitedToday(site)
            if (marking) _events.emit("تم تسجيل زيارة الموقع")
        }
    }

    fun clearTodayRoute() {
        viewModelScope.launch {
            repository.clearTodayRoute()
            _events.emit("تمت إعادة ضبط قائمة اليوم")
        }
    }

    fun optimizeTodayRoute() {
        viewModelScope.launch {
            refreshUserLocation(silent = true)
            val ok = repository.optimizeTodayRoute(uiState.value.routeSites, userLocation.value)
            if (ok) {
                val hint = if (userLocation.value != null) "بدءاً من موقعك الحالي" else "بدءاً من أول موقع"
                _events.emit("تم ترتيب خط سير اليوم بالأقرب ($hint)")
            } else {
                _events.emit("أضف موقعين بإحداثيات على الأقل للترتيب التلقائي")
            }
        }
    }

    fun exportFullBackupZip(uri: Uri) {
        viewModelScope.launch {
            val sites = repository.getAllSitesSnapshot()
            if (sites.isEmpty()) {
                _events.emit("لا توجد مواقع لإنشاء نسخة احتياطية")
                return@launch
            }
            val visits = repository.getAllVisitsSnapshot()
            val result = BackupManager.exportFullBackupZip(getApplication(), uri, sites, visits)
            result.onSuccess { photosCount ->
                _events.emit("تم حفظ النسخة الكاملة: ${sites.size} موقع • ${visits.size} زيارة • $photosCount صورة")
            }.onFailure {
                _events.emit("تعذر إنشاء النسخة الاحتياطية")
            }
        }
    }

    fun restoreFullBackupZip(uri: Uri) {
        viewModelScope.launch {
            val parsed = BackupManager.readFullBackupZip(getApplication(), uri)
            parsed.onSuccess { (sites, visits, photosCount) ->
                val (addedSites, restoredVisits) = repository.restoreBackupArchive(sites, visits)
                dataVersion.value++
                _events.emit("تمت الاستعادة: +$addedSites موقع جديد • $restoredVisits زيارة • $photosCount صورة")
            }.onFailure { err ->
                _events.emit(err.message?.take(60) ?: "ملف النسخة الاحتياطية غير صالح")
            }
        }
    }

    private fun rememberPastedPoint(raw: String): DeviceGeoPoint? {
        val trimmed = raw.trim()
        if (trimmed.length < 7) return null
        val looksLikeCoordsOrUrl = trimmed.contains("http", ignoreCase = true) ||
            trimmed.contains("geo:", ignoreCase = true) ||
            (trimmed.any { it == ',' || it == ';' || it == '،' } && trimmed.count { it == '.' || it == '٫' } >= 2)
        if (!looksLikeCoordsOrUrl) return null
        val parsed = SmartLocationParser.parseSingleInput(trimmed)
        val lat = parsed.latitude ?: return null
        val lng = parsed.longitude ?: return null
        return DeviceGeoPoint(lat, lng)
    }

    fun addVisitLog(siteId: Long, summary: String, statusAfter: SiteStatus) {
        viewModelScope.launch {
            repository.addVisitLog(siteId, summary, statusAfter)
            _events.emit("تم تسجيل الزيارة في السجل")
        }
    }

    fun deleteVisitLog(visitId: Long) {
        viewModelScope.launch {
            repository.deleteVisitLog(visitId)
        }
    }

    fun addPhotoFromUri(site: TelecomSiteEntity, uri: Uri) {
        viewModelScope.launch {
            val savedPath = PhotoStorageHelper.copyPickerImageToInternal(getApplication(), uri)
            if (savedPath == null) {
                _events.emit("تعذر حفظ الصورة المختارة")
                return@launch
            }
            repository.addPhotoPath(site, savedPath)
            _events.emit("تمت إضافة صورة الموقع أوفلاين")
        }
    }

    fun removePhoto(site: TelecomSiteEntity, path: String) {
        viewModelScope.launch {
            repository.removePhotoPath(site, path)
            _events.emit("تم حذف الصورة")
        }
    }

    fun previewBulkText(rawText: String, defaultOperator: TelecomOperator) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.Default) {
                SmartLocationParser.parseBulkContent(rawText, defaultOperator)
            }
            if (parsed.sites.isEmpty()) {
                _events.emit("لم يتم العثور على مواقع صالحة للاستيراد")
                return@launch
            }
            pendingMergePreview.value = repository.previewMerge(
                incomingSites = parsed.sites,
                skippedInvalidCount = parsed.skippedCount,
                sourceLabel = "لصق قائمة نصية"
            )
        }
    }

    fun previewImportFromUri(uri: Uri, defaultOperator: TelecomOperator) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val displayName = resolveFileName(app, uri)
            val parsed = withContext(Dispatchers.IO) {
                val mime = app.contentResolver.getType(uri).orEmpty().lowercase()
                val pathHint = displayName.lowercase()
                val isKmz = pathHint.endsWith(".kmz") || mime.contains("kmz") || mime.contains("zip")
                val isKml = pathHint.endsWith(".kml")

                when {
                    isKmz -> runCatching {
                        app.contentResolver.openInputStream(uri)?.use { stream ->
                            SmartLocationParser.parseKmzStream(stream, defaultOperator)
                        }
                    }.getOrNull()
                    isKml -> runCatching {
                        app.contentResolver.openInputStream(uri)?.use { stream ->
                            SmartLocationParser.parseKmlStream(stream, defaultOperator)
                        }
                    }.getOrNull()
                    else -> {
                        val bytes = runCatching {
                            app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        }.getOrNull() ?: return@withContext null

                        val isZipHeader = bytes.size >= 4 &&
                            bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

                        if (isZipHeader) {
                            SmartLocationParser.parseKmzStream(bytes.inputStream(), defaultOperator)
                        } else {
                            SmartLocationParser.parseBulkContent(
                                bytes.toString(Charsets.UTF_8),
                                defaultOperator
                            )
                        }
                    }
                }
            }

            if (parsed == null) {
                _events.emit("تعذر قراءة الملف المختار")
                return@launch
            }
            if (parsed.sites.isEmpty()) {
                _events.emit("لم يتم العثور على مواقع صالحة داخل الملف")
                return@launch
            }

            pendingMergePreview.value = repository.previewMerge(
                incomingSites = parsed.sites,
                skippedInvalidCount = parsed.skippedCount,
                sourceLabel = displayName.ifBlank { "ملف مستورد" }
            )
        }
    }

    fun confirmMergePreview(applyCoordUpdates: Boolean) {
        val preview = pendingMergePreview.value ?: return
        pendingMergePreview.value = null
        viewModelScope.launch {
            val result = repository.applyMergePreview(preview, applyCoordUpdates)
            dataVersion.value++
            _events.emit(formatMergeMessage(result))
        }
    }

    fun dismissMergePreview() {
        pendingMergePreview.value = null
    }

    fun exportToUri(uri: Uri, format: ExportFormat, filteredOnly: Boolean) {
        viewModelScope.launch {
            val sites = if (filteredOnly) uiState.value.filteredSites else repository.getAllSitesSnapshot()
            if (sites.isEmpty()) {
                _events.emit("لا توجد مواقع للتصدير")
                return@launch
            }
            val content = withContext(Dispatchers.Default) {
                when (format) {
                    ExportFormat.CSV -> SmartLocationParser.exportToCsv(sites)
                    ExportFormat.JSON -> SmartLocationParser.exportToJson(sites)
                    ExportFormat.KML -> SmartLocationParser.exportToKml(sites)
                }
            }
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver
                        .openOutputStream(uri)
                        ?.use { stream ->
                            stream.write(content.toByteArray(Charsets.UTF_8))
                            stream.flush()
                        }
                }.isSuccess
            }
            val label = format.name
            _events.emit(if (ok) "تم تصدير ${sites.size} موقع بصيغة $label" else "حدث خطأ أثناء حفظ الملف")
        }
    }

    fun clearAllSites() {
        viewModelScope.launch {
            repository.deleteAll()
            dataVersion.value++
            _events.emit("تم مسح جميع المواقع")
        }
    }

    private fun formatMergeMessage(result: SiteMergeResult): String {
        val parts = mutableListOf<String>()
        if (result.addedCount > 0) parts.add("جديد: ${result.addedCount}")
        if (result.updatedCoordsCount > 0) parts.add("تم تحديث إحداثيات: ${result.updatedCoordsCount}")
        if (result.duplicateCount > 0) parts.add("مكرر تم تجاهله: ${result.duplicateCount}")
        if (result.skippedInvalidCount > 0) parts.add("غير صالح: ${result.skippedInvalidCount}")
        return if (parts.isEmpty()) "لا توجد تغييرات" else parts.joinToString(" • ")
    }

    private fun resolveFileName(app: Application, uri: Uri): String {
        return runCatching {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull() ?: uri.lastPathSegment.orEmpty()
    }

    companion object {
        private const val MAX_SEARCH_SUGGESTIONS = 50
    }
}
