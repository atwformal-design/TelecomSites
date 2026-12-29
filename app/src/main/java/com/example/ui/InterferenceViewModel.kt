package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.sqlite.db.SimpleSQLiteQuery
import com.example.data.AppDatabase
import com.example.data.InterferenceAnalyzer
import com.example.data.InterferenceReport
import com.example.data.SmartLocationParser
import com.example.data.TelecomOperator
import com.example.util.DeviceGeoPoint
import com.example.util.LocationHelper
import com.example.util.SearchNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos

enum class AnalysisMode { AREA, LINK_PATH }

data class InterferenceUiState(
    val mode: AnalysisMode = AnalysisMode.AREA,
    val selectedOperator: TelecomOperator? = null,
    val radiusMeters: Double = 2000.0,
    val customLocationInput: String = "",
    val activeCenter: DeviceGeoPoint? = null,
    val isManualCenter: Boolean = false,
    val locationError: String? = null,
    // Planned A ↔ B link path state
    val linkAInput: String = "",
    val linkBInput: String = "",
    val resolvedLabelA: String = "",
    val resolvedLabelB: String = "",
    val linkPathError: String? = null,
    val report: InterferenceReport? = null,
    val isAnalyzing: Boolean = false
)

class InterferenceViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val _uiState = MutableStateFlow(InterferenceUiState())
    val uiState: StateFlow<InterferenceUiState> = _uiState.asStateFlow()

    private var initialized = false
    private var analysisJob: Job? = null
    private var lastPlannedA: DeviceGeoPoint? = null
    private var lastPlannedB: DeviceGeoPoint? = null

    fun ensureInitialized() {
        if (initialized) return
        initialized = true
        refreshGpsLocation(silent = true)
    }

    fun setMode(mode: AnalysisMode) {
        if (_uiState.value.mode == mode) return
        _uiState.update { it.copy(mode = mode, linkPathError = null, locationError = null) }
        if (mode == AnalysisMode.AREA) {
            runAnalysis()
        } else if (lastPlannedA != null && lastPlannedB != null) {
            runPlannedLinkAnalysis(
                pointA = lastPlannedA!!,
                labelA = _uiState.value.resolvedLabelA,
                pointB = lastPlannedB!!,
                labelB = _uiState.value.resolvedLabelB
            )
        }
    }

    fun selectOperator(operator: TelecomOperator?) {
        _uiState.update { it.copy(selectedOperator = operator) }
        if (_uiState.value.mode == AnalysisMode.LINK_PATH && lastPlannedA != null && lastPlannedB != null) {
            runPlannedLinkAnalysis(
                pointA = lastPlannedA!!,
                labelA = _uiState.value.resolvedLabelA,
                pointB = lastPlannedB!!,
                labelB = _uiState.value.resolvedLabelB
            )
        } else {
            runAnalysis()
        }
    }

    fun selectRadius(radiusMeters: Double) {
        _uiState.update { it.copy(radiusMeters = radiusMeters) }
        if (_uiState.value.mode == AnalysisMode.AREA) {
            runAnalysis()
        }
    }

    fun updateCustomLocationInput(value: String) {
        _uiState.update { it.copy(customLocationInput = value, locationError = null) }
    }

    fun updateLinkAInput(value: String) {
        _uiState.update { it.copy(linkAInput = value, linkPathError = null) }
    }

    fun updateLinkBInput(value: String) {
        _uiState.update { it.copy(linkBInput = value, linkPathError = null) }
    }

    fun useGpsForLinkA() {
        viewModelScope.launch {
            val loc = LocationHelper.getCurrentOrBestLocation(getApplication())
            if (loc != null) {
                val formatted = "${"%.5f".format(java.util.Locale.US, loc.latitude)}, ${"%.5f".format(java.util.Locale.US, loc.longitude)}"
                _uiState.update {
                    it.copy(
                        linkAInput = formatted,
                        resolvedLabelA = "GPS",
                        linkPathError = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(linkPathError = "تأكد من تفعيل GPS ومنح صلاحية الموقع أو أدخل كود/إحداثيات الموقع A")
                }
            }
        }
    }

    fun analyzePlannedLink() {
        val rawA = _uiState.value.linkAInput.trim()
        val rawB = _uiState.value.linkBInput.trim()
        if (rawA.isEmpty() || rawB.isEmpty()) {
            _uiState.update {
                it.copy(linkPathError = "أدخل موقع اللينك الأول (A) والموقع المقابل (B) — كود موقع أو اسم أو إحداثيات")
            }
            return
        }
        analysisJob?.cancel()
        _uiState.update { it.copy(isAnalyzing = true, linkPathError = null) }
        analysisJob = viewModelScope.launch {
            val (resA, resB) = withContext(Dispatchers.IO) {
                resolvePointOrSite(rawA) to resolvePointOrSite(rawB)
            }
            if (resA == null) {
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        linkPathError = "لم يتم العثور على إحداثيات الموقع الأول (A): $rawA"
                    )
                }
                return@launch
            }
            if (resB == null) {
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        linkPathError = "لم يتم العثور على إحداثيات الموقع المقابل (B): $rawB"
                    )
                }
                return@launch
            }
            lastPlannedA = resA.first
            lastPlannedB = resB.first
            _uiState.update {
                it.copy(
                    resolvedLabelA = resA.second,
                    resolvedLabelB = resB.second,
                    linkPathError = null
                )
            }
            runPlannedLinkAnalysis(resA.first, resA.second, resB.first, resB.second)
        }
    }

    private suspend fun resolvePointOrSite(raw: String): Pair<DeviceGeoPoint, String>? {
        val parsed = SmartLocationParser.parseSingleInput(raw)
        if (parsed.latitude != null && parsed.longitude != null) {
            return DeviceGeoPoint(parsed.latitude, parsed.longitude) to
                "${"%.4f".format(java.util.Locale.US, parsed.latitude)}, ${"%.4f".format(java.util.Locale.US, parsed.longitude)}"
        }
        val norm = SearchNormalizer.normalize(raw)
        if (norm.isEmpty()) return null
        val escaped = SearchNormalizer.escapeLikeToken(norm)

        // Fast exact code or FTS4 lookup first
        val ftsQuery = if (AppDatabase.hasSitesFts) {
            SearchNormalizer.buildFtsMatchQuery(SearchNormalizer.tokenize(norm))
        } else null
        if (ftsQuery != null) {
            val ftsSql = """
                SELECT * FROM telecom_sites
                WHERE latitude IS NOT NULL AND longitude IS NOT NULL
                  AND (siteCode = ? COLLATE NOCASE OR id IN (SELECT docid FROM telecom_sites_fts WHERE telecom_sites_fts MATCH ?))
                ORDER BY CASE
                    WHEN siteCode = ? COLLATE NOCASE THEN 0
                    WHEN siteCode LIKE ? ESCAPE '\' THEN 1
                    ELSE 2 END
                LIMIT 1
            """.trimIndent()
            val ftsMatch = db.telecomSiteDao().querySitesRaw(
                SimpleSQLiteQuery(ftsSql, arrayOf(norm, ftsQuery, norm, "$escaped%"))
            ).firstOrNull()
            if (ftsMatch != null) {
                val label = ftsMatch.siteCode.ifBlank { ftsMatch.name }
                return DeviceGeoPoint(ftsMatch.latitude!!, ftsMatch.longitude!!) to label
            }
        }

        val sql = """
            SELECT * FROM telecom_sites
            WHERE latitude IS NOT NULL AND longitude IS NOT NULL
              AND (siteCode = ? COLLATE NOCASE OR siteCode LIKE ? ESCAPE '\' OR searchIndex LIKE ? ESCAPE '\')
            ORDER BY CASE
                WHEN siteCode = ? COLLATE NOCASE THEN 0
                WHEN siteCode LIKE ? ESCAPE '\' THEN 1
                ELSE 2 END
            LIMIT 1
        """.trimIndent()
        val match = db.telecomSiteDao().querySitesRaw(
            SimpleSQLiteQuery(sql, arrayOf(norm, "$escaped%", "%$escaped%", norm, "$escaped%"))
        ).firstOrNull() ?: return null
        val label = match.siteCode.ifBlank { match.name }
        return DeviceGeoPoint(match.latitude!!, match.longitude!!) to label
    }

    private fun runPlannedLinkAnalysis(
        pointA: DeviceGeoPoint,
        labelA: String,
        pointB: DeviceGeoPoint,
        labelB: String
    ) {
        val op = _uiState.value.selectedOperator
        val midCenter = DeviceGeoPoint(
            latitude = (pointA.latitude + pointB.latitude) * 0.5,
            longitude = (pointA.longitude + pointB.longitude) * 0.5
        )
        val hopDist = LocationHelper.distanceMeters(
            pointA.latitude, pointA.longitude,
            pointB.latitude, pointB.longitude
        )
        val autoRadius = maxOf(1500.0, hopDist * 0.72).coerceAtMost(25_000.0)

        analysisJob?.cancel()
        _uiState.update { it.copy(isAnalyzing = true, activeCenter = midCenter) }

        analysisJob = viewModelScope.launch {
            val report = withContext(Dispatchers.IO) {
                val padMeters = maxOf(1200.0, hopDist * 0.45)
                val cosLat = cos(Math.toRadians(midCenter.latitude)).coerceAtLeast(0.1)
                val dLat = padMeters / 111_000.0
                val dLng = padMeters / (111_000.0 * cosLat)
                val minLat = minOf(pointA.latitude, pointB.latitude) - dLat
                val maxLat = maxOf(pointA.latitude, pointB.latitude) + dLat
                val minLng = minOf(pointA.longitude, pointB.longitude) - dLng
                val maxLng = maxOf(pointA.longitude, pointB.longitude) + dLng

                val sitesInBox = if (op != null) {
                    db.telecomSiteDao().findOperatorSitesInBounds(op.id, minLat, maxLat, minLng, maxLng)
                } else {
                    db.telecomSiteDao().findAllSitesInBounds(minLat, maxLat, minLng, maxLng)
                }

                val linksInBox = if (op != null) {
                    db.microwaveLinkDao().getOperatorLinksInBounds(op.id, minLat, maxLat, minLng, maxLng)
                } else {
                    db.microwaveLinkDao().getAllLinksInBounds(minLat, maxLat, minLng, maxLng)
                }

                withContext(Dispatchers.Default) {
                    InterferenceAnalyzer.analyze(
                        center = midCenter,
                        radiusMeters = autoRadius,
                        selectedOperator = op,
                        sitesInBox = sitesInBox,
                        linksSnapshot = linksInBox,
                        plannedPointA = pointA,
                        plannedPointB = pointB,
                        plannedLabelA = labelA,
                        plannedLabelB = labelB
                    )
                }
            }
            _uiState.update { it.copy(report = report, isAnalyzing = false) }
        }
    }

    fun applyCustomLocation() {
        val raw = _uiState.value.customLocationInput.trim()
        if (raw.isEmpty()) {
            refreshGpsLocation(silent = false)
            return
        }
        val parsed = SmartLocationParser.parseSingleInput(raw)
        val lat = parsed.latitude
        val lng = parsed.longitude
        if (lat == null || lng == null) {
            _uiState.update {
                it.copy(
                    locationError = "لم يتم العثور على إحداثيات صحيحة — جرّب مثلاً 30.0444, 31.2357 أو رابط جوجل ماب"
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                activeCenter = DeviceGeoPoint(lat, lng),
                isManualCenter = true,
                locationError = null
            )
        }
        runAnalysis()
    }

    fun refreshGpsLocation(silent: Boolean = false) {
        viewModelScope.launch {
            val loc = LocationHelper.getCurrentOrBestLocation(getApplication())
            if (loc != null) {
                _uiState.update {
                    it.copy(
                        activeCenter = loc,
                        isManualCenter = false,
                        customLocationInput = "",
                        locationError = null
                    )
                }
                if (_uiState.value.mode == AnalysisMode.AREA) {
                    runAnalysis()
                }
            } else if (!silent) {
                _uiState.update {
                    it.copy(
                        locationError = "تأكد من تفعيل GPS ومنح صلاحية الموقع أو الصق إحداثيات الموقع الجديد يدوياً"
                    )
                }
            }
        }
    }

    fun runAnalysis() {
        val snapshot = _uiState.value
        val center = snapshot.activeCenter ?: return
        val radius = snapshot.radiusMeters
        val op = snapshot.selectedOperator

        analysisJob?.cancel()
        _uiState.update { it.copy(isAnalyzing = true) }

        analysisJob = viewModelScope.launch {
            val report = withContext(Dispatchers.IO) {
                val dLat = radius / 111_000.0
                val cosLat = cos(Math.toRadians(center.latitude)).coerceAtLeast(0.1)
                val dLng = radius / (111_000.0 * cosLat)

                val minLat = center.latitude - dLat
                val maxLat = center.latitude + dLat
                val minLng = center.longitude - dLng
                val maxLng = center.longitude + dLng

                val sitesInBox = if (op != null) {
                    db.telecomSiteDao().findOperatorSitesInBounds(
                        operatorId = op.id,
                        minLat = minLat,
                        maxLat = maxLat,
                        minLng = minLng,
                        maxLng = maxLng
                    )
                } else {
                    db.telecomSiteDao().findAllSitesInBounds(
                        minLat = minLat,
                        maxLat = maxLat,
                        minLng = minLng,
                        maxLng = maxLng
                    )
                }

                // Slightly wider bbox for links so hops crossing the radius are included
                val linkPadLat = (radius * 1.5) / 111_000.0
                val linkPadLng = (radius * 1.5) / (111_000.0 * cosLat)
                val linksWithCoords = if (op != null) {
                    db.microwaveLinkDao().getOperatorLinksInBounds(
                        operatorId = op.id,
                        minLat = center.latitude - linkPadLat,
                        maxLat = center.latitude + linkPadLat,
                        minLng = center.longitude - linkPadLng,
                        maxLng = center.longitude + linkPadLng
                    )
                } else {
                    db.microwaveLinkDao().getAllLinksInBounds(
                        minLat = center.latitude - linkPadLat,
                        maxLat = center.latitude + linkPadLat,
                        minLng = center.longitude - linkPadLng,
                        maxLng = center.longitude + linkPadLng
                    )
                }

                withContext(Dispatchers.Default) {
                    InterferenceAnalyzer.analyze(
                        center = center,
                        radiusMeters = radius,
                        selectedOperator = op,
                        sitesInBox = sitesInBox,
                        linksSnapshot = linksWithCoords
                    )
                }
            }
            _uiState.update { it.copy(report = report, isAnalyzing = false) }
        }
    }
}
