package com.example.data

import kotlin.math.roundToInt

data class OperatorCoverageScore(
    val operator: TelecomOperator,
    val rank: Int,
    val score: Int,
    val nearestSite: TelecomSiteEntity?,
    val nearestDistanceMeters: Double?,
    val nearbyCount: Int,
    val activeNearbyCount: Int
)

data class BestNetworkAnalysis(
    val radiusKm: Int,
    val rankings: List<OperatorCoverageScore>,
    val best: OperatorCoverageScore,
    val isFromPastedPoint: Boolean
)

/**
 * Computes a real, deterministic ranking of the best telecom network around a given
 * reference point using actual tower distances, local density, and operational status.
 */
object BestNetworkAnalyzer {

    fun analyze(
        allSites: List<TelecomSiteEntity>,
        distanceMap: Map<Long, Double>,
        isFromPastedPoint: Boolean
    ): BestNetworkAnalysis? {
        if (allSites.isEmpty() || distanceMap.isEmpty()) return null

        val sitesWithDistance = allSites.mapNotNull { site ->
            val d = distanceMap[site.id] ?: return@mapNotNull null
            site to d
        }
        if (sitesWithDistance.isEmpty()) return null

        // Pick an adaptive analysis radius so both dense cities and rural roads get meaningful results.
        val countWithin2Km = sitesWithDistance.count { it.second <= 2_000.0 }
        val countWithin5Km = sitesWithDistance.count { it.second <= 5_000.0 }
        val radiusKm = when {
            countWithin2Km >= 4 -> 2
            countWithin5Km >= 2 -> 5
            else -> 10
        }
        val radiusMeters = radiusKm * 1_000.0

        val rawScores = TelecomOperator.entries.map { operator ->
            val opSites = sitesWithDistance
                .filter { it.first.operatorEnum == operator }
                .sortedBy { it.second }

            val nearestPair = opSites.firstOrNull()
            val nearestSite = nearestPair?.first
            val nearestMeters = nearestPair?.second

            val operationalOpSites = opSites.filter { it.first.statusEnum == SiteStatus.ACTIVE }
            val nearestOperationalMeters = operationalOpSites.firstOrNull()?.second ?: nearestMeters

            val nearby = opSites.filter { it.second <= radiusMeters }
            val activeNearby = nearby.filter { it.first.statusEnum == SiteStatus.ACTIVE }

            val computedScore = if (nearestOperationalMeters == null) {
                0
            } else {
                val distKm = nearestOperationalMeters / 1_000.0
                // Proximity component (up to 58 points): decays smoothly with distance
                val proximityPts = 58.0 / (1.0 + distKm * 0.72)

                // Local tower density & handoff stability (up to 32 points, diminishing returns)
                val densityPts = when (activeNearby.size) {
                    0 -> if (nearby.isNotEmpty()) 6.0 else 0.0
                    1 -> 15.0
                    2 -> 23.0
                    3 -> 28.0
                    else -> (30.0 + ((activeNearby.size - 3).coerceAtMost(4) * 0.5)).coerceAtMost(32.0)
                }

                // Operational status bonus (up to 10 points)
                val healthPts = when (nearestSite?.statusEnum) {
                    SiteStatus.ACTIVE -> 10.0
                    SiteStatus.MAINTENANCE -> 4.0
                    SiteStatus.DOWN -> 1.0
                    null -> 0.0
                }

                (proximityPts + densityPts + healthPts).roundToInt().coerceIn(5, 99)
            }

            OperatorCoverageScore(
                operator = operator,
                rank = 0,
                score = computedScore,
                nearestSite = nearestSite,
                nearestDistanceMeters = nearestMeters,
                nearbyCount = nearby.size,
                activeNearbyCount = activeNearby.size
            )
        }

        val sorted = rawScores
            .sortedWith(
                compareByDescending<OperatorCoverageScore> { it.score }
                    .thenByDescending { it.activeNearbyCount }
                    .thenBy { it.nearestDistanceMeters ?: Double.MAX_VALUE }
            )
            .mapIndexed { idx, item -> item.copy(rank = idx + 1) }

        val best = sorted.firstOrNull { it.score > 0 } ?: return null

        return BestNetworkAnalysis(
            radiusKm = radiusKm,
            rankings = sorted,
            best = best,
            isFromPastedPoint = isFromPastedPoint
        )
    }
}
