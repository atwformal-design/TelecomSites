package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.util.DeviceGeoPoint
import com.example.util.LocationHelper
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

enum class InterferenceRisk(
    val id: String,
    val arabicLabel: String,
    val englishLabel: String,
    val color: Color
) {
    LOW("LOW", "آمن / منخفض", "Low Risk", Color(0xFF1E9B63)),
    MEDIUM("MEDIUM", "تنبيه / متوسط", "Medium Risk", Color(0xFFD98A18)),
    HIGH("HIGH", "تحذير تداخل عالي", "High Risk", Color(0xFFD13C46));

    fun label(isEnglish: Boolean): String = if (isEnglish) englishLabel else arabicLabel
}

data class NearbySiteNode(
    val site: TelecomSiteEntity,
    val distanceMeters: Double,
    val bearingDeg: Double,
    val isCoLocated: Boolean = false
)

data class CoLocatedPair(
    val siteA: TelecomSiteEntity,
    val siteB: TelecomSiteEntity,
    val distanceMeters: Double
)

data class CrossingPointDetails(
    val localMeters: Pair<Double, Double>,
    val tPlanned: Double,
    val tExisting: Double,
    val verticalSepMeters: Double?,
    val fresnelMeters: Double?,
    val isHeightMissing: Boolean,
    val freqConflictType: String, // "EXACT_COCHANNEL", "ADJACENT", "BAND_MATCH", "NONE"
    val clearanceLabel: String
)

data class NearbyLinkHop(
    val link: MicrowaveLinkEntity,
    val distanceToCenterMeters: Double,
    val sameBandCount: Int,
    val crossingCount: Int,
    val nearBearingToCenter: Boolean,
    val riskLevel: InterferenceRisk,
    val crossesPlannedLink: Boolean = false,
    val nearPlannedLink: Boolean = false,
    val crossingDetails: CrossingPointDetails? = null
)

data class PlannedLinkInfo(
    val pointA: DeviceGeoPoint,
    val pointB: DeviceGeoPoint,
    val labelA: String,
    val labelB: String,
    val distanceMeters: Double,
    val azimuthAB: Double,
    val azimuthBA: Double,
    val plannedHeightA: Double? = null,
    val plannedHeightB: Double? = null,
    val plannedFreqGHz: Double? = null,
    val plannedFreqMHz: Double? = null,
    val crossingCount: Int,
    val nearCorridorCount: Int,
    val crossingDetailsList: List<CrossingPointDetails>
)

data class BandUsageStat(
    val band: String,
    val count: Int,
    val operators: Set<TelecomOperator>,
    val riskLevel: InterferenceRisk
)

data class InterferenceFinding(
    val severity: InterferenceRisk,
    val titleAr: String,
    val titleEn: String,
    val detailAr: String,
    val detailEn: String
)

data class InterferenceReport(
    val center: DeviceGeoPoint,
    val radiusMeters: Double,
    val selectedOperator: TelecomOperator?,
    val overallRisk: InterferenceRisk,
    val nearbySites: List<NearbySiteNode>,
    val coLocatedPairs: List<CoLocatedPair>,
    val nearbyLinks: List<NearbyLinkHop>,
    val crossingPairs: List<Pair<MicrowaveLinkEntity, MicrowaveLinkEntity>>,
    val bandStats: List<BandUsageStat>,
    val findings: List<InterferenceFinding>,
    val plannedLink: PlannedLinkInfo? = null
)

/**
 * Enhanced 3D RF & Microwave interference analyzer supporting exact frequency matching,
 * antenna height interpolation, First Fresnel Zone (F1) clearance, and 3D risk scoring.
 */
object InterferenceAnalyzer {

    private const val EARTH_RADIUS_M = 6_371_000.0
    private const val CO_LOCATED_THRESHOLD_M = 120.0
    private const val NEAR_SITE_NEW_THRESHOLD_M = 150.0
    private const val NEAR_BEARING_DEG = 15.0
    private const val PLANNED_CORRIDOR_M = 180.0
    private val bandRegex = Regex("""(\d+(?:\.\d+)?)\s*(GHZ|G)?""", RegexOption.IGNORE_CASE)
    private val numberRegex = Regex("""(\d+(?:\.\d+)?)""")

    /**
     * Parses numeric frequency in GHz and MHz from raw strings.
     * Returns Pair(freqGHz, freqMHz) or Pair(null, null).
     */
    fun parseNumericFrequency(raw: String): Pair<Double?, Double?> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null to null

        val isGHz = trimmed.contains("GHz", ignoreCase = true) || trimmed.contains("G", ignoreCase = true)
        val isMHz = trimmed.contains("MHz", ignoreCase = true) || trimmed.contains("M", ignoreCase = true)

        val match = numberRegex.find(trimmed) ?: return null to null
        val num = match.groupValues[1].toDoubleOrNull() ?: return null to null

        return when {
            isGHz || (num <= 100.0 && !isMHz) -> {
                val ghz = num
                val mhz = num * 1000.0
                ghz to mhz
            }
            isMHz || num > 100.0 -> {
                val mhz = num
                val ghz = num / 1000.0
                ghz to mhz
            }
            else -> null to null
        }
    }

    fun analyze(
        center: DeviceGeoPoint,
        radiusMeters: Double,
        selectedOperator: TelecomOperator?,
        sitesInBox: List<TelecomSiteEntity>,
        linksSnapshot: List<MicrowaveLinkEntity>,
        plannedPointA: DeviceGeoPoint? = null,
        plannedPointB: DeviceGeoPoint? = null,
        plannedLabelA: String = "",
        plannedLabelB: String = "",
        plannedHeightA: Double? = null,
        plannedHeightB: Double? = null,
        plannedFreqInput: String = ""
    ): InterferenceReport {
        val hasPlanned = plannedPointA != null && plannedPointB != null
        val pALocal = if (hasPlanned) projectToLocalMeters(center, plannedPointA!!.latitude, plannedPointA.longitude) else null
        val pBLocal = if (hasPlanned) projectToLocalMeters(center, plannedPointB!!.latitude, plannedPointB.longitude) else null
        val plannedAzAB = if (hasPlanned) bearingDegrees(plannedPointA!!.latitude, plannedPointA.longitude, plannedPointB!!.latitude, plannedPointB.longitude) else 0.0
        val plannedAzBA = if (hasPlanned) bearingDegrees(plannedPointB!!.latitude, plannedPointB.longitude, plannedPointA!!.latitude, plannedPointA.longitude) else 0.0

        val (plannedFreqGHz, plannedFreqMHz) = parseNumericFrequency(plannedFreqInput)

        // 1. Nearby sites within radius
        val nearbyRaw = ArrayList<Pair<TelecomSiteEntity, Double>>()
        for (site in sitesInBox) {
            if (!site.hasCoordinates) continue
            if (selectedOperator != null && site.operatorEnum != selectedOperator) continue
            val d = LocationHelper.distanceMeters(
                center.latitude, center.longitude,
                site.latitude!!, site.longitude!!
            )
            if (d <= radiusMeters) {
                nearbyRaw.add(site to d)
            }
        }
        nearbyRaw.sortBy { it.second }

        // 2. Co-located sites
        val coLocatedPairs = mutableListOf<CoLocatedPair>()
        val coLocatedIds = HashSet<Long>()
        val pairCap = minOf(nearbyRaw.size, 80)
        for (i in 0 until pairCap) {
            val s1 = nearbyRaw[i].first
            for (j in i + 1 until pairCap) {
                val s2 = nearbyRaw[j].first
                val d = LocationHelper.distanceMeters(
                    s1.latitude!!, s1.longitude!!,
                    s2.latitude!!, s2.longitude!!
                )
                if (d <= CO_LOCATED_THRESHOLD_M) {
                    coLocatedPairs.add(CoLocatedPair(s1, s2, d))
                    coLocatedIds.add(s1.id)
                    coLocatedIds.add(s2.id)
                }
            }
        }
        coLocatedPairs.sortBy { it.distanceMeters }

        val nearbySites = nearbyRaw.map { (site, dist) ->
            NearbySiteNode(
                site = site,
                distanceMeters = dist,
                bearingDeg = bearingDegrees(center.latitude, center.longitude, site.latitude!!, site.longitude!!),
                isCoLocated = site.id in coLocatedIds
            )
        }

        // 3. Filter microwave links
        data class ProjectedLink(
            val link: MicrowaveLinkEntity,
            val distToCenter: Double,
            val ax: Double,
            val ay: Double,
            val bx: Double,
            val by: Double,
            val normalizedBand: String
        )

        val projectedLinks = ArrayList<ProjectedLink>()
        for (link in linksSnapshot) {
            if (selectedOperator != null && link.operatorEnum != selectedOperator) continue
            if (!link.hasSiteACoords || !link.hasSiteBCoords) continue

            val (ax, ay) = projectToLocalMeters(center, link.siteALat!!, link.siteALng!!)
            val (bx, by) = projectToLocalMeters(center, link.siteBLat!!, link.siteBLng!!)
            val dist = pointToSegmentDistance(0.0, 0.0, ax, ay, bx, by)
            val hitsPlanned = hasPlanned && pALocal != null && pBLocal != null &&
                segmentsIntersect(pALocal.first, pALocal.second, pBLocal.first, pBLocal.second, ax, ay, bx, by)
            if (dist <= radiusMeters || hitsPlanned) {
                projectedLinks.add(
                    ProjectedLink(
                        link = link,
                        distToCenter = dist,
                        ax = ax,
                        ay = ay,
                        bx = bx,
                        by = by,
                        normalizedBand = normalizeBand(link.frequencyBand)
                    )
                )
            }
        }
        projectedLinks.sortBy { it.distToCenter }

        // 4. Band usage stats
        val bandGroups = projectedLinks
            .filter { it.normalizedBand.isNotEmpty() }
            .groupBy { it.normalizedBand }

        val bandStats = bandGroups.entries
            .map { (band, items) ->
                val risk = when {
                    items.size >= 4 -> InterferenceRisk.HIGH
                    items.size >= 2 -> InterferenceRisk.MEDIUM
                    else -> InterferenceRisk.LOW
                }
                BandUsageStat(
                    band = band,
                    count = items.size,
                    operators = items.map { it.link.operatorEnum }.toSet(),
                    riskLevel = risk
                )
            }
            .sortedByDescending { it.count }

        val bandCountMap = bandGroups.mapValues { it.value.size }

        // 5. Geometric crossings
        val crossingPairs = mutableListOf<Pair<MicrowaveLinkEntity, MicrowaveLinkEntity>>()
        val crossingCounts = HashMap<Long, Int>()
        for (i in projectedLinks.indices) {
            val l1 = projectedLinks[i]
            for (j in i + 1 until projectedLinks.size) {
                val l2 = projectedLinks[j]
                if (shareEndpoint(l1.link, l2.link)) continue
                if (segmentsIntersect(l1.ax, l1.ay, l1.bx, l1.by, l2.ax, l2.ay, l2.bx, l2.by)) {
                    crossingPairs.add(l1.link to l2.link)
                    crossingCounts[l1.link.id] = (crossingCounts[l1.link.id] ?: 0) + 1
                    crossingCounts[l2.link.id] = (crossingCounts[l2.link.id] ?: 0) + 1
                }
            }
        }

        // 6. Per-link analysis & 3D clearance scoring
        val plannedCrossingDetailsList = mutableListOf<CrossingPointDetails>()
        var plannedCrossCount = 0
        var plannedCorridorCount = 0
        val plannedDistMeters = if (hasPlanned) LocationHelper.distanceMeters(
            plannedPointA!!.latitude, plannedPointA.longitude,
            plannedPointB!!.latitude, plannedPointB.longitude
        ) else 0.0

        val nearbyLinks = projectedLinks.map { pl ->
            val sameBand = bandCountMap[pl.normalizedBand] ?: 1
            val crossings = crossingCounts[pl.link.id] ?: 0

            val closePass = pl.distToCenter <= NEAR_SITE_NEW_THRESHOLD_M
            val azimuthOverlap = if (pl.link.hasSiteACoords && pl.link.hasSiteBCoords) {
                val linkBearing = bearingDegrees(pl.link.siteALat!!, pl.link.siteALng!!, pl.link.siteBLat!!, pl.link.siteBLng!!)
                val toCenterBearing = bearingDegrees(pl.link.siteALat, pl.link.siteALng, center.latitude, center.longitude)
                val diff = angleDifference(linkBearing, toCenterBearing)
                val revDiff = angleDifference((linkBearing + 180.0) % 360.0, bearingDegrees(pl.link.siteBLat, pl.link.siteBLng, center.latitude, center.longitude))
                closePass && (diff <= NEAR_BEARING_DEG || revDiff <= NEAR_BEARING_DEG)
            } else false

            var crossesPlanned = false
            var nearPlanned = false
            var crossingDetails: CrossingPointDetails? = null

            if (hasPlanned && pALocal != null && pBLocal != null) {
                val aLat = pl.link.siteALat
                val aLng = pl.link.siteALng
                val bLat = pl.link.siteBLat
                val bLng = pl.link.siteBLng
                if (aLat != null && aLng != null && bLat != null && bLng != null) {
                    val pA = plannedPointA!!
                    val pB = plannedPointB!!
                    val sharesA = sharesCoord(aLat, aLng, pA.latitude, pA.longitude) ||
                        sharesCoord(bLat, bLng, pA.latitude, pA.longitude)
                    val sharesB = sharesCoord(aLat, aLng, pB.latitude, pB.longitude) ||
                        sharesCoord(bLat, bLng, pB.latitude, pB.longitude)
                    val sharesPlannedEndpoint = sharesA || sharesB

                    if (!sharesPlannedEndpoint) {
                        val interResult = computeSegmentIntersectionWithRatios(
                            pALocal.first, pALocal.second, pBLocal.first, pBLocal.second,
                            pl.ax, pl.ay, pl.bx, pl.by
                        )
                        if (interResult != null) {
                            crossesPlanned = true
                            plannedCrossCount++

                            val (pt, tPlanned, tExisting) = interResult

                            // Height calculation
                            val pTotA = (plannedHeightA ?: 30.0)
                            val pTotB = (plannedHeightB ?: 30.0)
                            val plannedHeightAtP = pTotA + tPlanned * (pTotB - pTotA)

                            val exHA = pl.link.antennaHeightA
                            val exHB = pl.link.antennaHeightB
                            val exGEA = pl.link.groundElevA ?: 0.0
                            val exGEB = pl.link.groundElevB ?: 0.0

                            val isHeightMissing = exHA == null && exHB == null
                            val exTotA = (exHA ?: 30.0) + exGEA
                            val exTotB = (exHB ?: 30.0) + exGEB
                            val existingHeightAtP = exTotA + tExisting * (exTotB - exTotA)

                            val verticalSep = if (!isHeightMissing) abs(plannedHeightAtP - existingHeightAtP) else null

                            // Fresnel calculation
                            val d1Km = (tPlanned * plannedDistMeters) / 1000.0
                            val d2Km = ((1.0 - tPlanned) * plannedDistMeters) / 1000.0
                            val totalDKm = plannedDistMeters / 1000.0
                            val evalFreqGHz = plannedFreqGHz ?: parseNumericFrequency(pl.link.txFrequency).first ?: parseNumericFrequency(pl.link.frequencyBand).first ?: 18.0

                            val fresnelM = if (totalDKm > 0.05 && evalFreqGHz > 0) {
                                17.32 * sqrt((d1Km * d2Km) / (evalFreqGHz * totalDKm))
                            } else null

                            // Frequency conflict evaluation
                            val (exTxGHz, exTxMHz) = parseNumericFrequency(pl.link.txFrequency)
                            val (exRxGHz, exRxMHz) = parseNumericFrequency(pl.link.rxFrequency)

                            val freqConflict = when {
                                plannedFreqMHz != null && exTxMHz != null && abs(plannedFreqMHz - exTxMHz) <= 56.0 -> "EXACT_COCHANNEL"
                                plannedFreqMHz != null && exRxMHz != null && abs(plannedFreqMHz - exRxMHz) <= 56.0 -> "EXACT_COCHANNEL"
                                plannedFreqMHz != null && exTxMHz != null && abs(plannedFreqMHz - exTxMHz) <= 150.0 -> "ADJACENT"
                                plannedFreqMHz != null && exRxMHz != null && abs(plannedFreqMHz - exRxMHz) <= 150.0 -> "ADJACENT"
                                pl.normalizedBand.isNotBlank() -> "BAND_MATCH"
                                else -> "NONE"
                            }

                            val clearanceLabel = when {
                                verticalSep != null -> "ΔH ${verticalSep.toInt()}m"
                                else -> "ΔH ?"
                            }

                            crossingDetails = CrossingPointDetails(
                                localMeters = pt,
                                tPlanned = tPlanned,
                                tExisting = tExisting,
                                verticalSepMeters = verticalSep,
                                fresnelMeters = fresnelM,
                                isHeightMissing = isHeightMissing,
                                freqConflictType = freqConflict,
                                clearanceLabel = clearanceLabel
                            )
                            plannedCrossingDetailsList.add(crossingDetails)
                        } else {
                            val dA = pointToSegmentDistance(pl.ax, pl.ay, pALocal.first, pALocal.second, pBLocal.first, pBLocal.second)
                            val dB = pointToSegmentDistance(pl.bx, pl.by, pALocal.first, pALocal.second, pBLocal.first, pBLocal.second)
                            val mx = (pl.ax + pl.bx) * 0.5
                            val my = (pl.ay + pl.by) * 0.5
                            val dM = pointToSegmentDistance(mx, my, pALocal.first, pALocal.second, pBLocal.first, pBLocal.second)
                            if (minOf(dA, dB, dM) <= PLANNED_CORRIDOR_M) {
                                nearPlanned = true
                                plannedCorridorCount++
                            }
                        }
                    } else {
                        val existingAz = bearingDegrees(aLat, aLng, bLat, bLng)
                        val azFromShared = if (sharesA) plannedAzAB else plannedAzBA
                        val sharedPt = if (sharesA) pA else pB
                        val linkFromShared = if (
                            sharesCoord(aLat, aLng, sharedPt.latitude, sharedPt.longitude)
                        ) existingAz else (existingAz + 180.0) % 360.0
                        if (angleDifference(azFromShared, linkFromShared) <= NEAR_BEARING_DEG) {
                            nearPlanned = true
                            plannedCorridorCount++
                        }
                    }
                }
            }

            // 3D Risk level scoring
            val risk = when {
                crossesPlanned -> {
                    val cd = crossingDetails
                    val vSep = cd?.verticalSepMeters
                    val f1 = cd?.fresnelMeters ?: 10.0
                    val isCoChannel = cd?.freqConflictType == "EXACT_COCHANNEL" || cd?.freqConflictType == "BAND_MATCH"
                    when {
                        isCoChannel && (vSep == null || vSep < max(8.0, 0.6 * f1)) -> InterferenceRisk.HIGH
                        cd?.freqConflictType == "ADJACENT" || (vSep != null && vSep < max(15.0, f1)) -> InterferenceRisk.MEDIUM
                        vSep != null && vSep >= max(15.0, f1) -> InterferenceRisk.LOW
                        else -> InterferenceRisk.MEDIUM
                    }
                }
                nearPlanned -> InterferenceRisk.MEDIUM
                crossings > 0 && sameBand >= 2 -> InterferenceRisk.HIGH
                azimuthOverlap && sameBand >= 2 -> InterferenceRisk.HIGH
                sameBand >= 4 -> InterferenceRisk.HIGH
                crossings > 0 || azimuthOverlap || sameBand >= 2 -> InterferenceRisk.MEDIUM
                else -> InterferenceRisk.LOW
            }

            NearbyLinkHop(
                link = pl.link,
                distanceToCenterMeters = pl.distToCenter,
                sameBandCount = sameBand,
                crossingCount = crossings,
                nearBearingToCenter = azimuthOverlap,
                riskLevel = risk,
                crossesPlannedLink = crossesPlanned,
                nearPlannedLink = nearPlanned,
                crossingDetails = crossingDetails
            )
        }.sortedWith(
            compareByDescending<NearbyLinkHop> { it.crossesPlannedLink }
                .thenByDescending { it.nearPlannedLink }
                .thenBy { it.distanceToCenterMeters }
        )

        val plannedLinkInfo = if (hasPlanned) {
            PlannedLinkInfo(
                pointA = plannedPointA!!,
                pointB = plannedPointB!!,
                labelA = plannedLabelA.ifBlank { "Site A" },
                labelB = plannedLabelB.ifBlank { "Site B" },
                distanceMeters = plannedDistMeters,
                azimuthAB = plannedAzAB,
                azimuthBA = plannedAzBA,
                plannedHeightA = plannedHeightA,
                plannedHeightB = plannedHeightB,
                plannedFreqGHz = plannedFreqGHz,
                plannedFreqMHz = plannedFreqMHz,
                crossingCount = plannedCrossCount,
                nearCorridorCount = plannedCorridorCount,
                crossingDetailsList = plannedCrossingDetailsList
            )
        } else null

        // 7. Findings & Human-readable summary
        val findings = mutableListOf<InterferenceFinding>()
        if (plannedLinkInfo != null) {
            val highCrossings = nearbyLinks.filter { it.crossesPlannedLink && it.riskLevel == InterferenceRisk.HIGH }
            val medCrossings = nearbyLinks.filter { it.crossesPlannedLink && it.riskLevel == InterferenceRisk.MEDIUM }
            val lowCrossings = nearbyLinks.filter { it.crossesPlannedLink && it.riskLevel == InterferenceRisk.LOW }

            if (highCrossings.isNotEmpty()) {
                val detailList = highCrossings.joinToString("; ") { hop ->
                    val cd = hop.crossingDetails
                    val txRx = hop.link.formattedFrequencyDisplay()
                    val vSepText = if (cd?.verticalSepMeters != null) "ΔH=${cd.verticalSepMeters.toInt()}m" else "ارتفاع مجهول"
                    "${hop.link.displayTitle()} [$txRx, $vSepText]"
                }
                findings.add(
                    InterferenceFinding(
                        severity = InterferenceRisk.HIGH,
                        titleAr = "تحذير: تقاطع عالي الخطورة مع ${highCrossings.size} لينك قائم!",
                        titleEn = "Warning: High-risk crossing with ${highCrossings.size} existing link(s)!",
                        detailAr = "اللينكات المتقاطعة ذات الخطورة العالية: $detailList — غير التردد أو ارفع الأنتينا لتفادي التداخل.",
                        detailEn = "High risk crossing links: $detailList — change frequency or increase antenna height."
                    )
                )
            }

            if (medCrossings.isNotEmpty()) {
                val detailList = medCrossings.joinToString("; ") { hop ->
                    val cd = hop.crossingDetails
                    val txRx = hop.link.formattedFrequencyDisplay()
                    val vSepText = if (cd?.verticalSepMeters != null) "ΔH=${cd.verticalSepMeters.toInt()}m" else "ارتفاع مجهول"
                    "${hop.link.displayTitle()} [$txRx, $vSepText]"
                }
                findings.add(
                    InterferenceFinding(
                        severity = InterferenceRisk.MEDIUM,
                        titleAr = "تنبيه: تقاطع متوسط الخطورة (${medCrossings.size})",
                        titleEn = "Caution: Moderate crossing risk (${medCrossings.size})",
                        detailAr = "تقاطع مع لينكات مجاورة في التردد أو بفاصل رأسي متوسط: $detailList",
                        detailEn = "Crossings with adjacent frequencies or moderate vertical clearance: $detailList"
                    )
                )
            }

            if (lowCrossings.isNotEmpty()) {
                val detailList = lowCrossings.joinToString("; ") { hop ->
                    val cd = hop.crossingDetails
                    val vSepText = if (cd?.verticalSepMeters != null) "مسافة رأسية آمنة ΔH = ${cd.verticalSepMeters.toInt()} م" else "فاصل تردد آمن"
                    "${hop.link.displayTitle()} ($vSepText)"
                }
                findings.add(
                    InterferenceFinding(
                        severity = InterferenceRisk.LOW,
                        titleAr = "تقاطع آمن بفاصل رأسي/ترددي مناسب (${lowCrossings.size})",
                        titleEn = "Safe crossing with adequate clearance (${lowCrossings.size})",
                        detailAr = "تم التأكد من السلامة: $detailList",
                        detailEn = "Verified safe separation: $detailList"
                    )
                )
            }

            if (plannedCrossCount == 0 && plannedCorridorCount == 0) {
                findings.add(
                    InterferenceFinding(
                        severity = InterferenceRisk.LOW,
                        titleAr = "مسار اللينك واضح وخالٍ تماماً من التقاطعات",
                        titleEn = "Proposed path is completely clear of crossings",
                        detailAr = "لم يتم رصد أي خط مايكرويف يتقاطع أو يوازي المسار المخطط A ↔ B.",
                        detailEn = "No microwave links cross or closely align with the proposed A ↔ B path."
                    )
                )
            }
        }

        val veryCloseSites = nearbySites.filter { it.distanceMeters <= NEAR_SITE_NEW_THRESHOLD_M }
        if (veryCloseSites.isNotEmpty()) {
            findings.add(
                InterferenceFinding(
                    severity = if (veryCloseSites.size >= 2) InterferenceRisk.HIGH else InterferenceRisk.MEDIUM,
                    titleAr = "مواقع قريبة جداً من النقطة (${veryCloseSites.size})",
                    titleEn = "Very close sites detected (${veryCloseSites.size})",
                    detailAr = "يوجد موقع على بُعد أقل من ${NEAR_SITE_NEW_THRESHOLD_M.toInt()} م من نقطة التحليل.",
                    detailEn = "Sites found within ${NEAR_SITE_NEW_THRESHOLD_M.toInt()} m of target point."
                )
            )
        }

        val overall = when {
            findings.any { it.severity == InterferenceRisk.HIGH } -> InterferenceRisk.HIGH
            findings.any { it.severity == InterferenceRisk.MEDIUM } -> InterferenceRisk.MEDIUM
            else -> InterferenceRisk.LOW
        }

        return InterferenceReport(
            center = center,
            radiusMeters = radiusMeters,
            selectedOperator = selectedOperator,
            overallRisk = overall,
            nearbySites = nearbySites,
            coLocatedPairs = coLocatedPairs,
            nearbyLinks = nearbyLinks,
            crossingPairs = crossingPairs,
            bandStats = bandStats,
            findings = findings,
            plannedLink = plannedLinkInfo
        )
    }

    fun projectToLocalMeters(center: DeviceGeoPoint, lat: Double, lng: Double): Pair<Double, Double> {
        val dLat = Math.toRadians(lat - center.latitude)
        val dLng = Math.toRadians(lng - center.longitude)
        val meanLat = Math.toRadians((lat + center.latitude) * 0.5)
        val x = dLng * cos(meanLat) * EARTH_RADIUS_M
        val y = dLat * EARTH_RADIUS_M
        return x to y
    }

    fun bearingDegrees(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLon = Math.toRadians(lng2 - lng1)
        val y = sin(dLon) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLon)
        val deg = Math.toDegrees(atan2(y, x))
        return (deg + 360.0) % 360.0
    }

    fun compassLabel(bearingDeg: Double): String = when {
        bearingDeg < 22.5 || bearingDeg >= 337.5 -> "N"
        bearingDeg < 67.5 -> "NE"
        bearingDeg < 112.5 -> "E"
        bearingDeg < 157.5 -> "SE"
        bearingDeg < 202.5 -> "S"
        bearingDeg < 247.5 -> "SW"
        bearingDeg < 292.5 -> "W"
        else -> "NW"
    }

    private fun normalizeBand(raw: String): String {
        val trimmed = raw.trim().uppercase()
        if (trimmed.isEmpty()) return ""
        val match = bandRegex.find(trimmed)
        return if (match != null) "${match.groupValues[1]} GHz" else trimmed
    }

    private fun angleDifference(a: Double, b: Double): Double {
        val diff = abs(a - b) % 360.0
        return if (diff > 180.0) 360.0 - diff else diff
    }

    private fun pointToSegmentDistance(
        px: Double, py: Double,
        x1: Double, y1: Double,
        x2: Double, y2: Double
    ): Double {
        val dx = x2 - x1
        val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        if (lenSq < 1e-6) return hypot(px - x1, py - y1)
        val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0.0, 1.0)
        return hypot(px - (x1 + t * dx), py - (y1 + t * dy))
    }

    private fun shareEndpoint(a: MicrowaveLinkEntity, b: MicrowaveLinkEntity): Boolean {
        val eps = 0.00035 // ~35m
        val sameAA = a.hasSiteACoords && b.hasSiteACoords &&
            abs(a.siteALat!! - b.siteALat!!) < eps && abs(a.siteALng!! - b.siteALng!!) < eps
        val sameAB = a.hasSiteACoords && b.hasSiteBCoords &&
            abs(a.siteALat!! - b.siteBLat!!) < eps && abs(a.siteALng!! - b.siteBLng!!) < eps
        val sameBA = a.hasSiteBCoords && b.hasSiteACoords &&
            abs(a.siteBLat!! - b.siteALat!!) < eps && abs(a.siteBLng!! - b.siteALng!!) < eps
        val sameBB = a.hasSiteBCoords && b.hasSiteBCoords &&
            abs(a.siteBLat!! - b.siteBLat!!) < eps && abs(a.siteBLng!! - b.siteBLng!!) < eps
        return sameAA || sameAB || sameBA || sameBB
    }

    private fun sharesCoord(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Boolean {
        val eps = 0.00035 // ~35m
        return abs(lat1 - lat2) < eps && abs(lng1 - lng2) < eps
    }

    private fun segmentsIntersect(
        ax: Double, ay: Double, bx: Double, by: Double,
        cx: Double, cy: Double, dx: Double, dy: Double
    ): Boolean {
        fun cross(ox: Double, oy: Double, px: Double, py: Double, qx: Double, qy: Double): Double =
            (px - ox) * (qy - oy) - (py - oy) * (qx - ox)

        val d1 = cross(cx, cy, dx, dy, ax, ay)
        val d2 = cross(cx, cy, dx, dy, bx, by)
        val d3 = cross(ax, ay, bx, by, cx, cy)
        val d4 = cross(ax, ay, bx, by, dx, dy)
        return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) &&
            ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0))
    }

    private fun computeSegmentIntersectionWithRatios(
        ax: Double, ay: Double, bx: Double, by: Double,
        cx: Double, cy: Double, dx: Double, dy: Double
    ): Triple<Pair<Double, Double>, Double, Double>? {
        val denom = (bx - ax) * (dy - cy) - (by - ay) * (dx - cx)
        if (abs(denom) < 1e-9) return null
        val t = ((cx - ax) * (dy - cy) - (cy - ay) * (dx - cx)) / denom
        val u = ((cx - ax) * (by - ay) - (cy - ay) * (bx - ax)) / denom
        if (t in 0.001..0.999 && u in 0.001..0.999) {
            val pt = (ax + t * (bx - ax)) to (ay + t * (by - ay))
            return Triple(pt, t, u)
        }
        return null
    }
}
