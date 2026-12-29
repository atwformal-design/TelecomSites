package com.example.data

import android.content.Context
import androidx.sqlite.db.SimpleSQLiteQuery
import com.example.util.SearchNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.Locale
import java.util.zip.ZipInputStream

class MicrowaveLinksRepository(
    private val dao: MicrowaveLinkDao,
    private val appContext: Context
) {
    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    val hasAnyLinks: Flow<Boolean> = dao.observeHasAnyLinks()
    val totalCount: Flow<Int> = dao.observeTotalCount()
    val operatorCounts: Flow<List<OperatorCountRow>> = dao.observeOperatorCounts()

    fun observeById(id: Long): Flow<MicrowaveLinkEntity?> = dao.observeById(id)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeFilteredLinks(
        operator: TelecomOperator?,
        searchQuery: String,
        limit: Int = 50
    ): Flow<List<MicrowaveLinkEntity>> {
        val tokens = SearchNormalizer.tokenize(searchQuery)
        val ftsQuery = if (AppDatabase.hasLinksFts) SearchNormalizer.buildFtsMatchQuery(tokens) else null
        if (ftsQuery == null) {
            val (sql, args) = buildFilterQuery(
                selectClause = "SELECT * FROM microwave_links",
                operator = operator,
                searchQuery = searchQuery,
                limit = limit,
                includeOrder = true,
                ftsMatchQuery = null
            )
            return dao.observeLinksRaw(SimpleSQLiteQuery(sql, args.toTypedArray()))
        }
        val (ftsSql, ftsArgs) = buildFilterQuery(
            selectClause = "SELECT * FROM microwave_links",
            operator = operator,
            searchQuery = searchQuery,
            limit = limit,
            includeOrder = true,
            ftsMatchQuery = ftsQuery
        )
        return dao.observeLinksRaw(SimpleSQLiteQuery(ftsSql, ftsArgs.toTypedArray())).flatMapLatest { rows ->
            if (rows.isNotEmpty()) {
                flowOf(rows)
            } else {
                val (likeSql, likeArgs) = buildFilterQuery(
                    selectClause = "SELECT * FROM microwave_links",
                    operator = operator,
                    searchQuery = searchQuery,
                    limit = limit,
                    includeOrder = true,
                    ftsMatchQuery = null
                )
                dao.observeLinksRaw(SimpleSQLiteQuery(likeSql, likeArgs.toTypedArray()))
            }
        }
    }

    suspend fun countFilteredLinks(
        operator: TelecomOperator?,
        searchQuery: String
    ): Int = withContext(Dispatchers.IO) {
        val (sql, args) = buildFilterQuery(
            selectClause = "SELECT COUNT(*) FROM microwave_links",
            operator = operator,
            searchQuery = searchQuery,
            limit = null,
            includeOrder = false
        )
        dao.countLinksRaw(SimpleSQLiteQuery(sql, args.toTypedArray()))
    }

    suspend fun saveLink(link: MicrowaveLinkEntity): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val indexed = link.copy(
            searchIndex = SearchNormalizer.buildLinkSearchIndex(
                linkId = link.linkId,
                siteACode = link.siteACode,
                siteAName = link.siteAName,
                siteBCode = link.siteBCode,
                siteBName = link.siteBName,
                frequencyBand = link.frequencyBand,
                vendor = link.vendor,
                capacity = link.capacity,
                notes = link.notes
            ),
            createdAt = if (link.id == 0L) now else link.createdAt,
            updatedAt = now
        )
        if (indexed.id == 0L) {
            dao.insertLink(indexed)
        } else {
            dao.updateLink(indexed)
            indexed.id
        }
    }

    suspend fun deleteLink(link: MicrowaveLinkEntity) = withContext(Dispatchers.IO) {
        dao.deleteLink(link)
    }

    suspend fun getAllSnapshot(): List<MicrowaveLinkEntity> = withContext(Dispatchers.IO) {
        dao.getAllSnapshot()
    }

    suspend fun importLinks(incoming: List<MicrowaveLinkEntity>): Int = withContext(Dispatchers.IO) {
        if (incoming.isEmpty()) return@withContext 0
        val existing = dao.getAllSnapshot()
        val seenKeys = HashSet<String>(existing.size * 2)
        existing.forEach { seenKeys.add(dedupKey(it)) }

        val toInsert = ArrayList<MicrowaveLinkEntity>(incoming.size)
        val now = System.currentTimeMillis()
        for (raw in incoming) {
            val key = dedupKey(raw)
            if (key in seenKeys) continue
            seenKeys.add(key)
            toInsert.add(
                raw.copy(
                    id = 0L,
                    searchIndex = SearchNormalizer.buildLinkSearchIndex(
                        linkId = raw.linkId,
                        siteACode = raw.siteACode,
                        siteAName = raw.siteAName,
                        siteBCode = raw.siteBCode,
                        siteBName = raw.siteBName,
                        frequencyBand = raw.frequencyBand,
                        vendor = raw.vendor,
                        capacity = raw.capacity,
                        notes = raw.notes
                    ),
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        if (toInsert.isNotEmpty()) {
            dao.insertLinksBatched(toInsert)
        }
        toInsert.size
    }

    /**
     * Automatically loads any bundled microwave link files placed in assets/
     * (filenames containing "microwave" or "link" / "links"). Never generates mock links.
     */
    suspend fun seedFromBundledAssetsIfNeeded() = withContext(Dispatchers.IO) {
        // Skip slow runtime JSON/CSV/KML parsing when a pre-built Room DB is bundled.
        if (AppDatabase.hasPrebuiltAssetDb(appContext)) return@withContext

        val assetFiles = runCatching { appContext.assets.list("").orEmpty().toList() }
            .getOrDefault(emptyList())
            .filter { name ->
                val lower = name.lowercase(Locale.US)
                (lower.contains("microwave") || lower.contains("mw_") || lower.contains("link")) &&
                    (lower.endsWith(".json") || lower.endsWith(".csv") || lower.endsWith(".kml") || lower.endsWith(".kmz") || lower.endsWith(".txt"))
            }
            .sorted()

        if (assetFiles.isEmpty()) return@withContext

        val pkgUpdateTime = runCatching {
            appContext.packageManager.getPackageInfo(appContext.packageName, 0).lastUpdateTime
        }.getOrDefault(0L)
        val signature = assetFiles.joinToString("|") { name ->
            val len = runCatching { appContext.assets.openFd(name).use { it.length } }.getOrDefault(-1L)
            if (len >= 0L) "$name:$len" else "$name:t$pkgUpdateTime"
        }
        if (prefs.getString(KEY_MW_ASSETS_SIG, null) == signature) return@withContext

        val parsedAll = mutableListOf<MicrowaveLinkEntity>()
        for (fileName in assetFiles) {
            val lower = fileName.lowercase(Locale.US)
            val defaultOp = TelecomOperator.detectFromText(fileName) ?: TelecomOperator.ETISALAT
            val parsed = when {
                lower.endsWith(".json") -> runCatching {
                    val text = appContext.assets.open(fileName).bufferedReader().use { it.readText() }
                    parseLinksFromJson(text, defaultOp)
                }.getOrDefault(emptyList())
                lower.endsWith(".csv") || lower.endsWith(".txt") -> runCatching {
                    val text = appContext.assets.open(fileName).bufferedReader().use { it.readText() }
                    parseLinksFromCsv(text, defaultOp)
                }.getOrDefault(emptyList())
                lower.endsWith(".kmz") -> runCatching {
                    appContext.assets.open(fileName).use { stream ->
                        parseLinksFromKmz(stream, defaultOp)
                    }
                }.getOrDefault(emptyList())
                lower.endsWith(".kml") -> runCatching {
                    appContext.assets.open(fileName).use { stream ->
                        parseLinksFromKml(stream, defaultOp)
                    }
                }.getOrDefault(emptyList())
                else -> emptyList()
            }
            parsedAll.addAll(parsed)
        }

        if (parsedAll.isNotEmpty()) {
            importLinks(parsedAll)
        }
        prefs.edit().putString(KEY_MW_ASSETS_SIG, signature).apply()
    }

    fun parseLinksFromJson(raw: String, defaultOp: TelecomOperator): List<MicrowaveLinkEntity> {
        val clean = raw.trim().removePrefix("\uFEFF")
        if (!clean.startsWith("[")) return emptyList()
        return runCatching {
            val array = JSONArray(clean)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val opRaw = obj.optString("operator").ifBlank { obj.optString("network") }
                    val op = TelecomOperator.detectFromText(opRaw) ?: defaultOp
                    add(
                        MicrowaveLinkEntity(
                            linkId = obj.optString("linkId").ifBlank { obj.optString("id") }.trim(),
                            operator = op.id,
                            siteACode = obj.optString("siteACode").ifBlank { obj.optString("site_a_code") }.trim(),
                            siteAName = obj.optString("siteAName").ifBlank { obj.optString("site_a_name") }.trim(),
                            siteALat = obj.optDouble("siteALat", Double.NaN).takeIf { !it.isNaN() },
                            siteALng = obj.optDouble("siteALng", Double.NaN).takeIf { !it.isNaN() },
                            siteBCode = obj.optString("siteBCode").ifBlank { obj.optString("site_b_code") }.trim(),
                            siteBName = obj.optString("siteBName").ifBlank { obj.optString("site_b_name") }.trim(),
                            siteBLat = obj.optDouble("siteBLat", Double.NaN).takeIf { !it.isNaN() },
                            siteBLng = obj.optDouble("siteBLng", Double.NaN).takeIf { !it.isNaN() },
                            frequencyBand = obj.optString("frequencyBand").ifBlank { obj.optString("band") }.trim(),
                            polarization = obj.optString("polarization").trim(),
                            bandwidth = obj.optString("bandwidth").trim(),
                            dishSize = obj.optString("dishSize").ifBlank { obj.optString("dish") }.trim(),
                            azimuthAB = obj.optString("azimuthAB").ifBlank { obj.optString("azimuth") }.trim(),
                            azimuthBA = obj.optString("azimuthBA").trim(),
                            capacity = obj.optString("capacity").trim(),
                            vendor = obj.optString("vendor").trim(),
                            status = SiteStatus.fromId(obj.optString("status")).id,
                            notes = obj.optString("notes").trim()
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun parseLinksFromCsv(raw: String, defaultOp: TelecomOperator): List<MicrowaveLinkEntity> {
        val lines = raw.removePrefix("\uFEFF").lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()
        val result = mutableListOf<MicrowaveLinkEntity>()
        for ((idx, line) in lines.withIndex()) {
            val lower = line.lowercase(Locale.US)
            if (idx == 0 && (lower.contains("link_id") || lower.contains("site_a") || lower.contains("frequency"))) {
                continue
            }
            val delimiter = when {
                line.contains('\t') -> '\t'
                line.contains(';') -> ';'
                else -> ','
            }
            val cols = line.split(delimiter).map { it.trim().trim('"') }
            if (cols.size < 3) continue
            val op = cols.getOrNull(1)?.let { TelecomOperator.detectFromText(it) } ?: defaultOp
            result.add(
                MicrowaveLinkEntity(
                    linkId = cols.getOrNull(0).orEmpty(),
                    operator = op.id,
                    siteACode = cols.getOrNull(2).orEmpty(),
                    siteAName = cols.getOrNull(3).orEmpty(),
                    siteALat = cols.getOrNull(4)?.toDoubleOrNull(),
                    siteALng = cols.getOrNull(5)?.toDoubleOrNull(),
                    siteBCode = cols.getOrNull(6).orEmpty(),
                    siteBName = cols.getOrNull(7).orEmpty(),
                    siteBLat = cols.getOrNull(8)?.toDoubleOrNull(),
                    siteBLng = cols.getOrNull(9)?.toDoubleOrNull(),
                    frequencyBand = cols.getOrNull(10).orEmpty(),
                    polarization = cols.getOrNull(11).orEmpty(),
                    bandwidth = cols.getOrNull(12).orEmpty(),
                    dishSize = cols.getOrNull(13).orEmpty(),
                    azimuthAB = cols.getOrNull(14).orEmpty(),
                    azimuthBA = cols.getOrNull(15).orEmpty(),
                    capacity = cols.getOrNull(16).orEmpty(),
                    vendor = cols.getOrNull(17).orEmpty(),
                    status = SiteStatus.fromId(cols.getOrNull(18)).id,
                    notes = cols.getOrNull(19).orEmpty()
                )
            )
        }
        return result
    }

    fun parseLinksFromKmz(inputStream: java.io.InputStream, defaultOp: TelecomOperator): List<MicrowaveLinkEntity> {
        val out = mutableListOf<MicrowaveLinkEntity>()
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".kml", ignoreCase = true)) {
                    out.addAll(parseLinksFromKml(zip, defaultOp, closeStream = false))
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return out
    }

    fun parseLinksFromKml(
        inputStream: java.io.InputStream,
        defaultOp: TelecomOperator,
        closeStream: Boolean = true
    ): List<MicrowaveLinkEntity> {
        val links = mutableListOf<MicrowaveLinkEntity>()
        try {
            val parser = android.util.Xml.newPullParser()
            parser.setFeature(org.xmlpull.v1.XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(inputStream, "UTF-8")

            var inPlacemark = false
            var inLineString = false
            var currentTag = ""
            var name = ""
            var desc = ""
            var lineCoords = ""

            var event = parser.eventType
            while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                when (event) {
                    org.xmlpull.v1.XmlPullParser.START_TAG -> {
                        val tag = parser.name?.lowercase(Locale.US).orEmpty()
                        currentTag = tag
                        when (tag) {
                            "placemark" -> {
                                inPlacemark = true
                                inLineString = false
                                name = ""
                                desc = ""
                                lineCoords = ""
                            }
                            "linestring" -> if (inPlacemark) inLineString = true
                        }
                    }
                    org.xmlpull.v1.XmlPullParser.TEXT -> {
                        if (inPlacemark) {
                            val text = parser.text?.trim().orEmpty()
                            if (text.isNotEmpty()) {
                                when (currentTag) {
                                    "name" -> name = if (name.isEmpty()) text else "$name $text"
                                    "description" -> desc = if (desc.isEmpty()) text else "$desc $text"
                                    "coordinates" -> if (inLineString) {
                                        lineCoords = if (lineCoords.isEmpty()) text else "$lineCoords $text"
                                    }
                                }
                            }
                        }
                    }
                    org.xmlpull.v1.XmlPullParser.END_TAG -> {
                        val tag = parser.name?.lowercase(Locale.US).orEmpty()
                        if (tag == "placemark" && inPlacemark && lineCoords.isNotBlank()) {
                            val pts = lineCoords.split(whitespaceRegex)
                                .mapNotNull { tuple ->
                                    val p = tuple.split(',')
                                    if (p.size >= 2) {
                                        val lng = p[0].toDoubleOrNull()
                                        val lat = p[1].toDoubleOrNull()
                                        if (lat != null && lng != null && SmartLocationParser.isValidCoordPair(lat, lng)) {
                                            lat to lng
                                        } else null
                                    } else null
                                }
                            if (pts.size >= 2) {
                                val first = pts.first()
                                val last = pts.last()
                                val splitTitle = name.split("↔", "->", "<->", " - ", " to ", ignoreCase = true)
                                    .map { it.trim() }.filter { it.isNotEmpty() }
                                val op = TelecomOperator.detectFromText("$name $desc") ?: defaultOp
                                links.add(
                                    MicrowaveLinkEntity(
                                        linkId = name.take(40),
                                        operator = op.id,
                                        siteAName = splitTitle.getOrNull(0).orEmpty().ifBlank { "Site A" },
                                        siteALat = first.first,
                                        siteALng = first.second,
                                        siteBName = splitTitle.getOrNull(1).orEmpty().ifBlank { "Site B" },
                                        siteBLat = last.first,
                                        siteBLng = last.second,
                                        notes = desc.take(240)
                                    )
                                )
                            }
                            inPlacemark = false
                        } else if (tag == "linestring") {
                            inLineString = false
                        }
                        currentTag = ""
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        } finally {
            if (closeStream) runCatching { inputStream.close() }
        }
        return links
    }

    private fun buildFilterQuery(
        selectClause: String,
        operator: TelecomOperator?,
        searchQuery: String,
        limit: Int?,
        includeOrder: Boolean,
        ftsMatchQuery: String? = null
    ): Pair<String, List<Any>> {
        val whereParts = mutableListOf<String>()
        val args = mutableListOf<Any>()
        if (operator != null) {
            whereParts.add("operator = ?")
            args.add(operator.id)
        }
        if (ftsMatchQuery != null) {
            whereParts.add("id IN (SELECT docid FROM microwave_links_fts WHERE microwave_links_fts MATCH ?)")
            args.add(ftsMatchQuery)
        } else {
            val tokens = SearchNormalizer.tokenize(searchQuery)
            for (token in tokens) {
                whereParts.add("searchIndex LIKE ? ESCAPE '\\'")
                args.add("%${SearchNormalizer.escapeLikeToken(token)}%")
            }
        }
        val sb = StringBuilder(selectClause)
        if (whereParts.isNotEmpty()) {
            sb.append(" WHERE ").append(whereParts.joinToString(" AND "))
        }
        if (includeOrder) {
            sb.append(" ORDER BY updatedAt DESC")
        }
        if (limit != null) {
            sb.append(" LIMIT ").append(limit)
        }
        return sb.toString() to args
    }

    private fun dedupKey(link: MicrowaveLinkEntity): String {
        val idNorm = link.linkId.trim().uppercase(Locale.US)
        if (idNorm.isNotEmpty()) return "${link.operator}|ID|$idNorm"
        val a = link.siteACode.ifBlank { link.siteAName }.trim().uppercase(Locale.US)
        val b = link.siteBCode.ifBlank { link.siteBName }.trim().uppercase(Locale.US)
        val pair = if (a <= b) "$a|$b" else "$b|$a"
        return "${link.operator}|AB|$pair|${link.frequencyBand.trim().uppercase(Locale.US)}"
    }

    companion object {
        private const val PREFS_NAME = "telecom_sites_prefs"
        private const val KEY_MW_ASSETS_SIG = "microwave_assets_signature"
        private val whitespaceRegex = Regex("\\s+")
    }
}
