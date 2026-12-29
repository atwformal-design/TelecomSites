package com.example.data

import android.content.Context
import androidx.sqlite.db.SimpleSQLiteQuery
import com.example.util.DeviceGeoPoint
import com.example.util.LocationHelper
import com.example.util.PhotoStorageHelper
import com.example.util.SearchNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToLong

data class SiteMergeResult(
    val addedCount: Int,
    val updatedCoordsCount: Int,
    val duplicateCount: Int,
    val skippedInvalidCount: Int
)

data class SiteCoordUpdate(
    val existingId: Long,
    val siteName: String,
    val siteCode: String,
    val operator: TelecomOperator,
    val oldLat: Double?,
    val oldLng: Double?,
    val newLat: Double?,
    val newLng: Double?,
    val newMapsUrl: String
)

data class SiteMergePreview(
    val sourceLabel: String,
    val newSites: List<TelecomSiteEntity>,
    val coordUpdates: List<SiteCoordUpdate>,
    val duplicateCount: Int,
    val skippedInvalidCount: Int
)

data class LastImportInfo(
    val timestampMillis: Long,
    val addedCount: Int,
    val duplicateCount: Int,
    val updatedCount: Int = 0,
    val sourceLabel: String
)

data class FastSearchResult(
    val items: List<TelecomSiteEntity>,
    val hasMore: Boolean
)

class SitesRepository(
    private val dao: TelecomSiteDao,
    private val visitLogDao: VisitLogDao,
    private val appContext: Context,
    private val database: AppDatabase? = null
) {
    val hasAnySites: Flow<Boolean> = dao.observeHasAnySites()
    val totalCount: Flow<Int> = dao.observeTotalCount()
    val operatorCounts: Flow<List<OperatorCountRow>> = dao.observeOperatorCounts()
    val favoritesCount: Flow<Int> = dao.observeFavoritesCount()
    val routeCount: Flow<Int> = dao.observeRouteCount()
    val recentSites: Flow<List<TelecomSiteEntity>> = dao.observeRecentSites()
    val favoriteSites: Flow<List<TelecomSiteEntity>> = dao.observeFavoriteSites()
    val routeSites: Flow<List<TelecomSiteEntity>> = dao.observeRouteSites()
    val governorates: Flow<List<String>> = dao.observeGovernorates()

    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _lastImportInfo = MutableStateFlow(loadLastImportInfo())
    val lastImportInfo: StateFlow<LastImportInfo?> = _lastImportInfo.asStateFlow()

    fun observeSiteById(id: Long): Flow<TelecomSiteEntity?> = dao.observeSiteById(id)

    fun observeVisitsForSite(siteId: Long): Flow<List<VisitLogEntity>> =
        visitLogDao.observeVisitsForSite(siteId)

    suspend fun getGeoProjections(): List<SiteGeoProjection> = withContext(Dispatchers.IO) {
        dao.getGeoProjections()
    }

    suspend fun findCoLocatedSites(
        site: TelecomSiteEntity,
        radiusMeters: Double = 35.0
    ): List<Pair<TelecomSiteEntity, Double>> = withContext(Dispatchers.IO) {
        if (!site.hasCoordinates) return@withContext emptyList()
        val lat = site.latitude!!
        val lng = site.longitude!!
        val dLat = radiusMeters / 111_000.0
        val cosLat = cos(Math.toRadians(lat)).coerceAtLeast(0.1)
        val dLng = radiusMeters / (111_000.0 * cosLat)
        dao.findNearbyCandidates(
            excludeId = site.id,
            minLat = lat - dLat,
            maxLat = lat + dLat,
            minLng = lng - dLng,
            maxLng = lng + dLng
        ).mapNotNull { other ->
            val d = LocationHelper.distanceMeters(lat, lng, other.latitude!!, other.longitude!!)
            if (d <= radiusMeters) other to d else null
        }.sortedBy { it.second }
    }

    suspend fun querySitesFast(
        operator: TelecomOperator?,
        governorate: String?,
        status: SiteStatus?,
        favoritesOnly: Boolean,
        searchQuery: String,
        sortOrder: SortOrder,
        limit: Int? = 50
    ): Pair<List<TelecomSiteEntity>, Int> = withContext(Dispatchers.IO) {
        val whereParts = mutableListOf<String>()
        val args = mutableListOf<Any>()

        if (operator != null) {
            whereParts.add("operator = ?")
            args.add(operator.id)
        }
        if (!governorate.isNullOrBlank()) {
            whereParts.add("governorate = ?")
            args.add(governorate.trim())
        }
        if (status != null) {
            whereParts.add("siteStatus = ?")
            args.add(status.id)
        }
        if (favoritesOnly) {
            whereParts.add("isFavorite = 1")
        }

        val tokens = SearchNormalizer.tokenize(searchQuery)
        for (token in tokens) {
            whereParts.add("searchIndex LIKE ? ESCAPE '\\'")
            args.add("%${SearchNormalizer.escapeLikeToken(token)}%")
        }

        val whereSql = if (whereParts.isNotEmpty()) {
            " WHERE " + whereParts.joinToString(" AND ")
        } else ""

        val total = dao.countSitesRaw(
            SimpleSQLiteQuery("SELECT COUNT(*) FROM telecom_sites$whereSql", args.toTypedArray())
        )
        if (total == 0) return@withContext emptyList<TelecomSiteEntity>() to 0

        val normalizedQuery = SearchNormalizer.normalize(searchQuery)
        val fetchSql = StringBuilder("SELECT * FROM telecom_sites").append(whereSql)
        val fetchArgs = ArrayList<Any>(args)

        if (normalizedQuery.isNotEmpty()) {
            val escaped = SearchNormalizer.escapeLikeToken(normalizedQuery)
            fetchSql.append(" ORDER BY CASE")
            fetchSql.append(" WHEN LOWER(siteCode) = ? THEN 0")
            fetchArgs.add(normalizedQuery)
            fetchSql.append(" WHEN LOWER(siteCode) LIKE ? ESCAPE '\\' THEN 1")
            fetchArgs.add("$escaped%")
            fetchSql.append(" WHEN LOWER(siteCode) LIKE ? ESCAPE '\\' THEN 2")
            fetchArgs.add("%$escaped%")
            fetchSql.append(" WHEN LOWER(name) LIKE ? ESCAPE '\\' THEN 3")
            fetchArgs.add("$escaped%")
            fetchSql.append(" WHEN LOWER(name) LIKE ? ESCAPE '\\' THEN 4")
            fetchArgs.add("%$escaped%")
            fetchSql.append(" ELSE 5 END, updatedAt DESC")
        } else {
            fetchSql.append(
                when (sortOrder) {
                    SortOrder.RECENT -> " ORDER BY lastOpenedAt DESC, updatedAt DESC"
                    SortOrder.FAVORITES -> " ORDER BY isFavorite DESC, updatedAt DESC"
                    SortOrder.NAME -> " ORDER BY name COLLATE NOCASE ASC"
                    SortOrder.NEWEST, SortOrder.NEAREST -> " ORDER BY updatedAt DESC"
                }
            )
        }

        if (limit != null) {
            fetchSql.append(" LIMIT ").append(limit)
        }

        val items = dao.querySitesRaw(SimpleSQLiteQuery(fetchSql.toString(), fetchArgs.toTypedArray()))
        items to total
    }

    /**
     * Single-query fast search: skips SELECT COUNT(*) full-table scan and fetches
     * (limit + 1) rows so UI knows whether more matches exist ("50+").
     */
    suspend fun querySitesFastNoCount(
        operator: TelecomOperator?,
        governorate: String?,
        status: SiteStatus?,
        favoritesOnly: Boolean,
        searchQuery: String,
        sortOrder: SortOrder,
        limit: Int = 50
    ): FastSearchResult = withContext(Dispatchers.IO) {
        val whereParts = ArrayList<String>(4)
        val args = ArrayList<Any>(8)

        if (operator != null) {
            whereParts.add("operator = ?")
            args.add(operator.id)
        }
        if (!governorate.isNullOrBlank()) {
            whereParts.add("governorate = ?")
            args.add(governorate.trim())
        }
        if (status != null) {
            whereParts.add("siteStatus = ?")
            args.add(status.id)
        }
        if (favoritesOnly) {
            whereParts.add("isFavorite = 1")
        }

        val tokens = SearchNormalizer.tokenize(searchQuery)
        val ftsQuery = if (AppDatabase.hasSitesFts) SearchNormalizer.buildFtsMatchQuery(tokens) else null
        val normalizedQuery = SearchNormalizer.normalize(searchQuery)

        suspend fun executeSitesQuery(useFts: Boolean): FastSearchResult {
            val parts = ArrayList<String>(whereParts.size + tokens.size + 1)
            parts.addAll(whereParts)
            val qArgs = ArrayList<Any>(args.size + tokens.size + 4)
            qArgs.addAll(args)

            if (useFts && ftsQuery != null) {
                parts.add("id IN (SELECT docid FROM telecom_sites_fts WHERE telecom_sites_fts MATCH ?)")
                qArgs.add(ftsQuery)
            } else {
                for (token in tokens) {
                    parts.add("searchIndex LIKE ? ESCAPE '\\'")
                    qArgs.add("%${SearchNormalizer.escapeLikeToken(token)}%")
                }
            }

            val fetchSql = StringBuilder("SELECT * FROM telecom_sites")
            if (parts.isNotEmpty()) {
                fetchSql.append(" WHERE ").append(parts.joinToString(" AND "))
            }

            if (normalizedQuery.length >= 2) {
                val escaped = SearchNormalizer.escapeLikeToken(normalizedQuery)
                fetchSql.append(" ORDER BY CASE")
                fetchSql.append(" WHEN siteCode = ? COLLATE NOCASE THEN 0")
                qArgs.add(normalizedQuery)
                fetchSql.append(" WHEN siteCode LIKE ? ESCAPE '\\' THEN 1")
                qArgs.add("$escaped%")
                fetchSql.append(" WHEN name LIKE ? ESCAPE '\\' THEN 2")
                qArgs.add("$escaped%")
                fetchSql.append(" ELSE 3 END, updatedAt DESC")
            } else {
                fetchSql.append(
                    when (sortOrder) {
                        SortOrder.RECENT -> " ORDER BY lastOpenedAt DESC, updatedAt DESC"
                        SortOrder.FAVORITES -> " ORDER BY isFavorite DESC, updatedAt DESC"
                        SortOrder.NAME -> " ORDER BY name COLLATE NOCASE ASC"
                        SortOrder.NEWEST, SortOrder.NEAREST -> " ORDER BY updatedAt DESC"
                    }
                )
            }

            fetchSql.append(" LIMIT ").append(limit + 1)

            val rows = dao.querySitesRaw(SimpleSQLiteQuery(fetchSql.toString(), qArgs.toTypedArray()))
            val hasMore = rows.size > limit
            return FastSearchResult(
                items = if (hasMore) rows.subList(0, limit) else rows,
                hasMore = hasMore
            )
        }

        if (ftsQuery != null) {
            val ftsResult = executeSitesQuery(useFts = true)
            if (ftsResult.items.isNotEmpty()) return@withContext ftsResult
        }
        executeSitesQuery(useFts = false)
    }

    /**
     * Indexed expanding bounding-box Nearest search: only computes Haversine distances
     * for sites inside a small geographic box around [center] instead of the whole DB.
     */
    suspend fun findNearestSitesFast(
        center: DeviceGeoPoint,
        operator: TelecomOperator?,
        limit: Int = 50
    ): Pair<List<TelecomSiteEntity>, Map<Long, Double>> = withContext(Dispatchers.IO) {
        val lat = center.latitude
        val lng = center.longitude
        val cosLat = cos(Math.toRadians(lat)).coerceAtLeast(0.1)
        val radiiKm = doubleArrayOf(5.0, 20.0, 80.0, 300.0)

        var candidates: List<TelecomSiteEntity> = emptyList()
        for (radiusKm in radiiKm) {
            val dLat = radiusKm / 111.0
            val dLng = radiusKm / (111.0 * cosLat)
            val found = if (operator != null) {
                dao.findOperatorSitesInBounds(
                    operatorId = operator.id,
                    minLat = lat - dLat,
                    maxLat = lat + dLat,
                    minLng = lng - dLng,
                    maxLng = lng + dLng
                )
            } else {
                dao.findAllSitesInBounds(
                    minLat = lat - dLat,
                    maxLat = lat + dLat,
                    minLng = lng - dLng,
                    maxLng = lng + dLng
                )
            }
            candidates = found
            if (found.size >= limit) break
        }

        if (candidates.isEmpty()) {
            // Rare fallback when user is very far from all stored sites
            val projections = dao.getGeoProjections()
                .filter { operator == null || it.operator == operator.id }
            if (projections.isEmpty()) return@withContext emptyList<TelecomSiteEntity>() to emptyMap()
            val topPairs = projections
                .map { p -> p.id to LocationHelper.distanceMeters(lat, lng, p.latitude, p.longitude) }
                .sortedBy { it.second }
                .take(limit)
            val ids = topPairs.map { it.first }
            val placeholders = ids.joinToString(",") { "?" }
            val loaded = dao.querySitesRaw(
                SimpleSQLiteQuery("SELECT * FROM telecom_sites WHERE id IN ($placeholders)", ids.toTypedArray())
            ).associateBy { it.id }
            val ordered = ids.mapNotNull { loaded[it] }
            val distMap = HashMap<Long, Double>(topPairs.size)
            topPairs.forEach { (id, d) -> distMap[id] = d }
            return@withContext ordered to distMap
        }

        val scored = ArrayList<Pair<TelecomSiteEntity, Double>>(candidates.size)
        for (site in candidates) {
            val sLat = site.latitude ?: continue
            val sLng = site.longitude ?: continue
            scored.add(site to LocationHelper.distanceMeters(lat, lng, sLat, sLng))
        }
        scored.sortBy { it.second }
        val top = if (scored.size > limit) scored.subList(0, limit) else scored
        val distMap = HashMap<Long, Double>(top.size)
        val sites = ArrayList<TelecomSiteEntity>(top.size)
        for ((site, d) in top) {
            sites.add(site)
            distMap[site.id] = d
        }
        sites to distMap
    }

    /**
     * Fast bounding-box Best Network analysis (10 km max box) — zero full-table allocation.
     */
    suspend fun findBestNetworkAnalysisFast(
        center: DeviceGeoPoint,
        isFromPastedPoint: Boolean = false
    ): BestNetworkAnalysis? = withContext(Dispatchers.IO) {
        val lat = center.latitude
        val lng = center.longitude
        val cosLat = cos(Math.toRadians(lat)).coerceAtLeast(0.1)
        val dLat = 10.0 / 111.0
        val dLng = 10.0 / (111.0 * cosLat)
        val nearby = dao.findAllSitesInBounds(
            minLat = lat - dLat,
            maxLat = lat + dLat,
            minLng = lng - dLng,
            maxLng = lng + dLng
        )
        if (nearby.isEmpty()) return@withContext null
        val distMap = HashMap<Long, Double>(nearby.size)
        for (site in nearby) {
            val sLat = site.latitude ?: continue
            val sLng = site.longitude ?: continue
            distMap[site.id] = LocationHelper.distanceMeters(lat, lng, sLat, sLng)
        }
        BestNetworkAnalyzer.analyze(
            allSites = nearby,
            distanceMap = distMap,
            isFromPastedPoint = isFromPastedPoint
        )
    }

    suspend fun backfillMissingSearchIndexes(forceCheck: Boolean = false) = withContext(Dispatchers.IO) {
        if (!forceCheck && prefs.getBoolean(KEY_SEARCH_INDEX_READY, false)) return@withContext
        if (!dao.hasSiteMissingSearchIndex()) {
            prefs.edit().putBoolean(KEY_SEARCH_INDEX_READY, true).apply()
            return@withContext
        }
        val writableDb = database?.openHelper?.writableDatabase
        while (true) {
            val rows = dao.getSitesMissingSearchIndex(limit = 2000)
            if (rows.isEmpty()) break
            if (writableDb != null) {
                val stmt = writableDb.compileStatement("UPDATE telecom_sites SET searchIndex = ? WHERE id = ?")
                writableDb.beginTransaction()
                try {
                    for (row in rows) {
                        val idx = SearchNormalizer.buildSiteSearchIndex(
                            siteCode = row.siteCode,
                            name = row.name,
                            governorate = row.governorate,
                            area = row.area,
                            notes = row.notes
                        ).ifEmpty { " " }
                        stmt.clearBindings()
                        stmt.bindString(1, idx)
                        stmt.bindLong(2, row.id)
                        stmt.executeUpdateDelete()
                    }
                    writableDb.setTransactionSuccessful()
                } finally {
                    writableDb.endTransaction()
                    runCatching { stmt.close() }
                }
            } else {
                val updates = rows.map { row ->
                    row.id to SearchNormalizer.buildSiteSearchIndex(
                        siteCode = row.siteCode,
                        name = row.name,
                        governorate = row.governorate,
                        area = row.area,
                        notes = row.notes
                    ).ifEmpty { " " }
                }
                dao.updateSearchIndexesBatch(updates)
            }
        }
        prefs.edit().putBoolean(KEY_SEARCH_INDEX_READY, true).apply()
    }

    private fun TelecomSiteEntity.withSearchIndex(): TelecomSiteEntity {
        val idx = SearchNormalizer.buildSiteSearchIndex(
            siteCode = siteCode,
            name = name,
            governorate = governorate,
            area = area,
            notes = notes
        )
        return copy(searchIndex = idx.ifEmpty { " " })
    }

    suspend fun saveSite(site: TelecomSiteEntity): Long {
        val now = System.currentTimeMillis()
        val indexed = site.withSearchIndex()
        return if (indexed.id == 0L) {
            dao.insertSite(indexed.copy(createdAt = now, updatedAt = now))
        } else {
            dao.updateSite(indexed.copy(updatedAt = now))
            indexed.id
        }
    }

    suspend fun findDuplicateFor(candidate: TelecomSiteEntity): TelecomSiteEntity? =
        withContext(Dispatchers.IO) {
            val existing = dao.getAllSitesSnapshot()
            val candidateKeys = buildSiteKeys(candidate)
            existing.firstOrNull { current ->
                if (current.id == candidate.id && candidate.id != 0L) return@firstOrNull false
                buildSiteKeys(current).any { it in candidateKeys }
            }
        }

    suspend fun previewMerge(
        incomingSites: List<TelecomSiteEntity>,
        skippedInvalidCount: Int = 0,
        sourceLabel: String = "استيراد ملف"
    ): SiteMergePreview = withContext(Dispatchers.IO) {
        val existing = dao.getAllSitesSnapshot()
        val byCode = HashMap<String, TelecomSiteEntity>(existing.size * 2 + 16)
        val seenCoordKeys = HashSet<String>(existing.size * 2 + 16)
        val seenUrlKeys = HashSet<String>(existing.size + 16)
        val seenNameKeys = HashSet<String>(existing.size + 16)

        existing.forEach { site ->
            val op = site.operatorEnum.id
            codeKey(op, site.siteCode)?.let { byCode[it] = site }
            coordKey(op, site.latitude, site.longitude)?.let { seenCoordKeys.add(it) }
            urlKey(site.mapsUrl)?.let { seenUrlKeys.add(it) }
            nameKey(op, site.name, site.governorate)?.let { seenNameKeys.add(it) }
        }

        val newSites = mutableListOf<TelecomSiteEntity>()
        val coordUpdates = mutableListOf<SiteCoordUpdate>()
        val queuedUpdateIds = HashSet<Long>()
        var duplicateCount = 0

        for (raw in incomingSites) {
            val candidate = raw.withSearchIndex()
            val op = candidate.operatorEnum.id
            val cKey = codeKey(op, candidate.siteCode)
            val gKey = coordKey(op, candidate.latitude, candidate.longitude)
            val uKey = urlKey(candidate.mapsUrl)
            val nKey = nameKey(op, candidate.name, candidate.governorate)

            val matchedByCode = cKey?.let { byCode[it] }
            if (matchedByCode != null) {
                val movedSignificantly = hasSignificantCoordChange(matchedByCode, candidate)
                if (movedSignificantly && matchedByCode.id !in queuedUpdateIds && matchedByCode.id != 0L) {
                    queuedUpdateIds.add(matchedByCode.id)
                    coordUpdates.add(
                        SiteCoordUpdate(
                            existingId = matchedByCode.id,
                            siteName = matchedByCode.name,
                            siteCode = matchedByCode.siteCode,
                            operator = matchedByCode.operatorEnum,
                            oldLat = matchedByCode.latitude,
                            oldLng = matchedByCode.longitude,
                            newLat = candidate.latitude,
                            newLng = candidate.longitude,
                            newMapsUrl = candidate.mapsUrl.ifBlank { matchedByCode.mapsUrl }
                        )
                    )
                } else {
                    duplicateCount++
                }
                continue
            }

            val isDuplicate =
                (gKey != null && gKey in seenCoordKeys) ||
                (uKey != null && uKey in seenUrlKeys) ||
                (cKey == null && gKey == null && uKey == null && nKey != null && nKey in seenNameKeys)

            if (isDuplicate) {
                duplicateCount++
            } else {
                newSites.add(candidate)
                cKey?.let { byCode[it] = candidate }
                gKey?.let { seenCoordKeys.add(it) }
                uKey?.let { seenUrlKeys.add(it) }
                nKey?.let { seenNameKeys.add(it) }
            }
        }

        SiteMergePreview(
            sourceLabel = sourceLabel,
            newSites = newSites,
            coordUpdates = coordUpdates,
            duplicateCount = duplicateCount,
            skippedInvalidCount = skippedInvalidCount
        )
    }

    suspend fun applyMergePreview(
        preview: SiteMergePreview,
        applyCoordUpdates: Boolean
    ): SiteMergeResult = withContext(Dispatchers.IO) {
        if (preview.newSites.isNotEmpty()) {
            val indexed = preview.newSites.map { site ->
                if (site.searchIndex.isNotEmpty()) site else site.withSearchIndex()
            }
            dao.insertSitesBatched(indexed, batchSize = 500)
        }

        var updatedCount = 0
        if (applyCoordUpdates && preview.coordUpdates.isNotEmpty()) {
            val now = System.currentTimeMillis()
            preview.coordUpdates.forEach { upd ->
                dao.updateCoordinates(
                    id = upd.existingId,
                    lat = upd.newLat,
                    lng = upd.newLng,
                    mapsUrl = upd.newMapsUrl,
                    updatedAt = now
                )
                updatedCount++
            }
        }

        val result = SiteMergeResult(
            addedCount = preview.newSites.size,
            updatedCoordsCount = updatedCount,
            duplicateCount = preview.duplicateCount + if (!applyCoordUpdates) preview.coordUpdates.size else 0,
            skippedInvalidCount = preview.skippedInvalidCount
        )
        recordLastImport(result, preview.sourceLabel)
        result
    }

    suspend fun deleteSite(site: TelecomSiteEntity) = withContext(Dispatchers.IO) {
        site.photoList.forEach { PhotoStorageHelper.deletePhotoFile(it) }
        dao.deleteSite(site)
    }

    suspend fun setFavorite(id: Long, favorite: Boolean) {
        dao.setFavorite(id, favorite)
    }

    suspend fun markOpened(id: Long) {
        dao.markOpened(id, System.currentTimeMillis())
    }

    suspend fun toggleTodayRoute(site: TelecomSiteEntity) = withContext(Dispatchers.IO) {
        if (site.inTodayRoute) {
            dao.updateRouteState(site.id, inRoute = false, order = 0, visited = false)
        } else {
            val nextOrder = dao.maxRouteOrder() + 1
            dao.updateRouteState(site.id, inRoute = true, order = nextOrder, visited = false)
        }
    }

    suspend fun moveRouteItem(routeList: List<TelecomSiteEntity>, index: Int, moveUp: Boolean) =
        withContext(Dispatchers.IO) {
            val target = if (moveUp) index - 1 else index + 1
            if (index !in routeList.indices || target !in routeList.indices) return@withContext
            val mutable = routeList.toMutableList()
            val item = mutable.removeAt(index)
            mutable.add(target, item)
            mutable.forEachIndexed { idx, site ->
                dao.updateRouteState(site.id, inRoute = true, order = idx + 1, visited = site.visitedToday)
            }
        }

    suspend fun toggleVisitedToday(site: TelecomSiteEntity) = withContext(Dispatchers.IO) {
        val nextVisited = !site.visitedToday
        val now = System.currentTimeMillis()
        dao.markVisited(site.id, nextVisited, if (nextVisited) now else site.lastVisitedAt)
        if (nextVisited) {
            visitLogDao.insertVisit(
                VisitLogEntity(
                    siteId = site.id,
                    visitedAt = now,
                    summary = "تمت زيارة الموقع ضمن قائمة اليوم",
                    statusAfter = site.siteStatus
                )
            )
        }
    }

    suspend fun clearTodayRoute() {
        dao.clearTodayRoute()
    }

    suspend fun optimizeTodayRoute(
        routeList: List<TelecomSiteEntity>,
        startLocation: com.example.util.DeviceGeoPoint?
    ): Boolean = withContext(Dispatchers.IO) {
        if (routeList.size <= 1) return@withContext false
        val remaining = routeList.toMutableList()
        val ordered = mutableListOf<TelecomSiteEntity>()

        val visited = remaining.filter { it.visitedToday }
        remaining.removeAll(visited)

        val noCoords = remaining.filter { !it.hasCoordinates }
        remaining.removeAll(noCoords)

        if (remaining.isEmpty()) return@withContext false

        var currentLat = startLocation?.latitude ?: remaining.first().latitude!!
        var currentLng = startLocation?.longitude ?: remaining.first().longitude!!

        if (startLocation == null) {
            val first = remaining.removeAt(0)
            ordered.add(first)
            currentLat = first.latitude!!
            currentLng = first.longitude!!
        }

        while (remaining.isNotEmpty()) {
            val nearest = remaining.minByOrNull { site ->
                LocationHelper.distanceMeters(currentLat, currentLng, site.latitude!!, site.longitude!!)
            } ?: break
            remaining.remove(nearest)
            ordered.add(nearest)
            currentLat = nearest.latitude!!
            currentLng = nearest.longitude!!
        }

        ordered.addAll(noCoords)
        ordered.addAll(visited)

        ordered.forEachIndexed { idx, site ->
            dao.updateRouteState(site.id, inRoute = true, order = idx + 1, visited = site.visitedToday)
        }
        true
    }

    suspend fun getAllSitesSnapshot(): List<TelecomSiteEntity> = withContext(Dispatchers.IO) {
        dao.getAllSitesSnapshot()
    }

    suspend fun getAllVisitsSnapshot(): List<VisitLogEntity> = withContext(Dispatchers.IO) {
        visitLogDao.getAllVisitsSnapshot()
    }

    suspend fun restoreBackupArchive(
        incomingSites: List<TelecomSiteEntity>,
        incomingVisits: List<VisitLogEntity>
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val idRemap = mutableMapOf<Long, Long>()
        var addedSites = 0

        for (site in incomingSites) {
            val oldId = site.id
            val existing = findDuplicateFor(site)
            if (existing != null) {
                idRemap[oldId] = existing.id
                val mergedPhotos = (existing.photoList + site.photoList).distinct().joinToString("\n")
                if (mergedPhotos != existing.photoPaths) {
                    dao.updatePhotos(existing.id, mergedPhotos, System.currentTimeMillis())
                }
            } else {
                val newId = dao.insertSite(site.copy(id = 0L).withSearchIndex())
                idRemap[oldId] = newId
                addedSites++
            }
        }

        val mappedVisits = incomingVisits.mapNotNull { visit ->
            val newSiteId = idRemap[visit.siteId] ?: return@mapNotNull null
            visit.copy(id = 0L, siteId = newSiteId)
        }
        if (mappedVisits.isNotEmpty()) {
            visitLogDao.insertVisits(mappedVisits)
        }
        addedSites to mappedVisits.size
    }

    suspend fun addVisitLog(siteId: Long, summary: String, statusAfter: SiteStatus) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            visitLogDao.insertVisit(
                VisitLogEntity(
                    siteId = siteId,
                    visitedAt = now,
                    summary = summary.trim().ifBlank { "زيارة ميدانية" },
                    statusAfter = statusAfter.id
                )
            )
            dao.markVisited(siteId, visited = true, visitedAt = now)
        }

    suspend fun deleteVisitLog(visitId: Long) {
        visitLogDao.deleteVisit(visitId)
    }

    suspend fun addPhotoPath(site: TelecomSiteEntity, path: String) = withContext(Dispatchers.IO) {
        val updated = (site.photoList + path).distinct().joinToString("\n")
        dao.updatePhotos(site.id, updated, System.currentTimeMillis())
    }

    suspend fun removePhotoPath(site: TelecomSiteEntity, path: String) = withContext(Dispatchers.IO) {
        PhotoStorageHelper.deletePhotoFile(path)
        val updated = site.photoList.filterNot { it == path }.joinToString("\n")
        dao.updatePhotos(site.id, updated, System.currentTimeMillis())
    }

    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        dao.getAllSitesSnapshot().forEach { site ->
            site.photoList.forEach { PhotoStorageHelper.deletePhotoFile(it) }
        }
        dao.deleteAll()
    }

    /**
     * Loads ALL site files (.kml, .kmz, .csv, .json, .txt) from assets/ using streaming
     * parsers and chunked Room transactions. Re-runs automatically whenever the set of
     * bundled asset files changes (e.g., after adding new KML files).
     */
    suspend fun seedFromBundledAssetsIfNeeded() {
        withContext(Dispatchers.IO) {
            // Skip slow runtime JSON/CSV/KML parsing when a pre-built Room DB is bundled.
            if (AppDatabase.hasPrebuiltAssetDb(appContext)) return@withContext

            val assetFiles = runCatching { appContext.assets.list("").orEmpty().toList() }
                .getOrDefault(emptyList())
                .filter { name ->
                    val lower = name.lowercase(Locale.US)
                    val isSupported = lower.endsWith(".kmz") || lower.endsWith(".kml") ||
                        lower.endsWith(".csv") || lower.endsWith(".json") || lower.endsWith(".txt")
                    val isMicrowaveFile = lower.contains("microwave") || lower.contains("mw_") || lower.contains("link")
                    val isGuideFile = lower.contains("guide") || lower.contains("troubleshoot") || lower.contains("sop")
                    isSupported && !isMicrowaveFile && !isGuideFile
                }
                .sorted()

            if (assetFiles.isNotEmpty()) {
                val pkgUpdateTime = runCatching {
                    appContext.packageManager.getPackageInfo(appContext.packageName, 0).lastUpdateTime
                }.getOrDefault(0L)
                val signature = assetFiles.joinToString("|") { name ->
                    val len = runCatching { appContext.assets.openFd(name).use { it.length } }.getOrDefault(-1L)
                    if (len >= 0L) "$name:$len" else "$name:t$pkgUpdateTime"
                }
                val savedSig = prefs.getString(KEY_ASSETS_SIGNATURE, null)
                if (savedSig != signature) {
                    val collected = mutableListOf<TelecomSiteEntity>()
                    var totalSkipped = 0

                    val operatorFileMap = mapOf(
                        "etisalat" to TelecomOperator.ETISALAT,
                        "vodafone" to TelecomOperator.VODAFONE,
                        "orange" to TelecomOperator.ORANGE,
                        "we" to TelecomOperator.WE,
                        "te" to TelecomOperator.WE
                    )

                    for (fileName in assetFiles) {
                        val lower = fileName.lowercase(Locale.US)
                        val matchedOp = operatorFileMap.entries.firstOrNull { lower.startsWith(it.key) }?.value
                            ?: TelecomOperator.detectFromText(lower)
                        val strictOp = matchedOp != null
                        val defaultOp = matchedOp ?: TelecomOperator.ETISALAT

                        val parsed = when {
                            lower.endsWith(".kmz") -> runCatching {
                                appContext.assets.open(fileName).use { stream ->
                                    SmartLocationParser.parseKmzStream(stream, defaultOp, strictOp)
                                }
                            }.getOrNull()

                            lower.endsWith(".kml") -> runCatching {
                                appContext.assets.open(fileName).use { stream ->
                                    SmartLocationParser.parseKmlStream(stream, defaultOp, strictOp)
                                }
                            }.getOrNull()

                            lower.endsWith(".csv") || lower.endsWith(".json") || lower.endsWith(".txt") -> runCatching {
                                val content = appContext.assets.open(fileName).bufferedReader().use { it.readText() }
                                if (content.isNotBlank() && content.trim() != "[]") {
                                    SmartLocationParser.parseBulkContent(content, defaultOp, strictOp)
                                } else null
                            }.getOrNull()

                            else -> null
                        }

                        if (parsed != null) {
                            collected.addAll(parsed.sites)
                            totalSkipped += parsed.skippedCount
                        }
                    }

                    if (collected.isNotEmpty()) {
                        val preview = previewMerge(
                            incomingSites = collected,
                            skippedInvalidCount = totalSkipped,
                            sourceLabel = "قواعد البيانات المدمجة"
                        )
                        applyMergePreview(preview, applyCoordUpdates = false)
                    }
                    prefs.edit()
                        .putString(KEY_ASSETS_SIGNATURE, signature)
                        .putInt(KEY_SEED_VERSION, BUNDLED_DATA_VERSION)
                        .putBoolean(KEY_SEARCH_INDEX_READY, false)
                        .apply()
                }
            }

            // Skips instantly once indexed (cached flag); runs compiled transaction only if needed
            backfillMissingSearchIndexes()
        }
    }

    private fun hasSignificantCoordChange(existing: TelecomSiteEntity, incoming: TelecomSiteEntity): Boolean {
        if (!incoming.hasCoordinates) return false
        if (!existing.hasCoordinates) return true
        val dist = LocationHelper.distanceMeters(
            existing.latitude!!, existing.longitude!!,
            incoming.latitude!!, incoming.longitude!!
        )
        return dist > 15.0
    }

    private fun buildSiteKeys(site: TelecomSiteEntity): List<String> {
        val op = site.operatorEnum.id
        return listOfNotNull(
            codeKey(op, site.siteCode)?.let { "C:$it" },
            coordKey(op, site.latitude, site.longitude)?.let { "G:$it" },
            urlKey(site.mapsUrl)?.let { "U:$it" }
        )
    }

    private fun codeKey(operatorId: String, rawCode: String): String? {
        val normalized = rawCode.trim().uppercase(Locale.US).replace(codeCleanupRegex, "")
        if (normalized.isEmpty()) return null
        return "$operatorId|$normalized"
    }

    private fun coordKey(operatorId: String, lat: Double?, lng: Double?): String? {
        if (lat == null || lng == null || !SmartLocationParser.isValidCoordPair(lat, lng)) return null
        val rLat = (lat * 10000.0).roundToLong()
        val rLng = (lng * 10000.0).roundToLong()
        return "$operatorId|$rLat,$rLng"
    }

    private fun urlKey(rawUrl: String): String? {
        val clean = rawUrl.trim().lowercase(Locale.US).trimEnd('/')
        if (clean.isEmpty()) return null
        return clean
    }

    private fun nameKey(operatorId: String, rawName: String, governorate: String): String? {
        val normalizedName = SearchNormalizer.normalize(rawName)
        if (normalizedName.length < 2) return null
        return "$operatorId|$normalizedName|${SearchNormalizer.normalize(governorate)}"
    }

    private fun recordLastImport(result: SiteMergeResult, sourceLabel: String) {
        val now = System.currentTimeMillis()
        prefs.edit()
            .putLong(KEY_LAST_IMPORT_TIME, now)
            .putInt(KEY_LAST_IMPORT_ADDED, result.addedCount)
            .putInt(KEY_LAST_IMPORT_DUPES, result.duplicateCount)
            .putInt(KEY_LAST_IMPORT_UPDATED, result.updatedCoordsCount)
            .putString(KEY_LAST_IMPORT_SOURCE, sourceLabel)
            .apply()
        _lastImportInfo.value = LastImportInfo(
            timestampMillis = now,
            addedCount = result.addedCount,
            duplicateCount = result.duplicateCount,
            updatedCount = result.updatedCoordsCount,
            sourceLabel = sourceLabel
        )
    }

    private fun loadLastImportInfo(): LastImportInfo? {
        val time = prefs.getLong(KEY_LAST_IMPORT_TIME, 0L)
        if (time <= 0L) return null
        return LastImportInfo(
            timestampMillis = time,
            addedCount = prefs.getInt(KEY_LAST_IMPORT_ADDED, 0),
            duplicateCount = prefs.getInt(KEY_LAST_IMPORT_DUPES, 0),
            updatedCount = prefs.getInt(KEY_LAST_IMPORT_UPDATED, 0),
            sourceLabel = prefs.getString(KEY_LAST_IMPORT_SOURCE, "استيراد ملف").orEmpty()
        )
    }

    companion object {
        private const val PREFS_NAME = "telecom_sites_prefs"
        private const val KEY_SEED_VERSION = "bundled_seed_version"
        private const val KEY_ASSETS_SIGNATURE = "bundled_assets_signature"
        private const val KEY_SEARCH_INDEX_READY = "search_index_ready_v6"
        private const val KEY_LAST_IMPORT_TIME = "last_import_time"
        private const val KEY_LAST_IMPORT_ADDED = "last_import_added"
        private const val KEY_LAST_IMPORT_DUPES = "last_import_dupes"
        private const val KEY_LAST_IMPORT_UPDATED = "last_import_updated"
        private const val KEY_LAST_IMPORT_SOURCE = "last_import_source"
        const val BUNDLED_DATA_VERSION = 3
        private val codeCleanupRegex = Regex("""[\s_-]+""")
    }
}
