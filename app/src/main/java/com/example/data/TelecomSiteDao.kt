package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

data class SiteGeoProjection(
    val id: Long,
    val operator: String,
    val siteStatus: String,
    val latitude: Double,
    val longitude: Double,
    val siteCode: String,
    val name: String
)

data class SiteIndexRow(
    val id: Long,
    val siteCode: String,
    val name: String,
    val governorate: String,
    val area: String,
    val notes: String
)

@Dao
interface TelecomSiteDao {
    @Query("SELECT * FROM telecom_sites ORDER BY updatedAt DESC")
    fun observeAllSites(): Flow<List<TelecomSiteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM telecom_sites LIMIT 1)")
    fun observeHasAnySites(): Flow<Boolean>

    @Query("SELECT COUNT(*) FROM telecom_sites")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT operator, COUNT(*) AS count FROM telecom_sites GROUP BY operator")
    fun observeOperatorCounts(): Flow<List<OperatorCountRow>>

    @Query("SELECT COUNT(*) FROM telecom_sites WHERE isFavorite = 1")
    fun observeFavoritesCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM telecom_sites WHERE inTodayRoute = 1")
    fun observeRouteCount(): Flow<Int>

    @Query("SELECT * FROM telecom_sites WHERE id = :id LIMIT 1")
    fun observeSiteById(id: Long): Flow<TelecomSiteEntity?>

    @Query("SELECT * FROM telecom_sites WHERE lastOpenedAt > 0 ORDER BY lastOpenedAt DESC LIMIT 10")
    fun observeRecentSites(): Flow<List<TelecomSiteEntity>>

    @Query("SELECT * FROM telecom_sites WHERE isFavorite = 1 ORDER BY updatedAt DESC")
    fun observeFavoriteSites(): Flow<List<TelecomSiteEntity>>

    @Query("SELECT * FROM telecom_sites WHERE inTodayRoute = 1 ORDER BY routeOrder ASC, id ASC")
    fun observeRouteSites(): Flow<List<TelecomSiteEntity>>

    @Query("SELECT DISTINCT governorate FROM telecom_sites WHERE governorate != '' ORDER BY governorate ASC")
    fun observeGovernorates(): Flow<List<String>>

    @RawQuery(observedEntities = [TelecomSiteEntity::class])
    suspend fun querySitesRaw(query: SupportSQLiteQuery): List<TelecomSiteEntity>

    @RawQuery(observedEntities = [TelecomSiteEntity::class])
    suspend fun countSitesRaw(query: SupportSQLiteQuery): Int

    @Query(
        """
        SELECT id, operator, siteStatus, latitude, longitude, siteCode, name
        FROM telecom_sites
        WHERE latitude IS NOT NULL AND longitude IS NOT NULL
          AND latitude BETWEEN -90.0 AND 90.0
          AND longitude BETWEEN -180.0 AND 180.0
        """
    )
    suspend fun getGeoProjections(): List<SiteGeoProjection>

    @Query(
        """
        SELECT * FROM telecom_sites
        WHERE id != :excludeId
          AND latitude IS NOT NULL AND longitude IS NOT NULL
          AND latitude BETWEEN :minLat AND :maxLat
          AND longitude BETWEEN :minLng AND :maxLng
        """
    )
    suspend fun findNearbyCandidates(
        excludeId: Long,
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double
    ): List<TelecomSiteEntity>

    @Query(
        """
        SELECT * FROM telecom_sites
        WHERE latitude IS NOT NULL AND longitude IS NOT NULL
          AND latitude BETWEEN :minLat AND :maxLat
          AND longitude BETWEEN :minLng AND :maxLng
        """
    )
    suspend fun findAllSitesInBounds(
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double
    ): List<TelecomSiteEntity>

    @Query(
        """
        SELECT * FROM telecom_sites
        WHERE operator = :operatorId
          AND latitude IS NOT NULL AND longitude IS NOT NULL
          AND latitude BETWEEN :minLat AND :maxLat
          AND longitude BETWEEN :minLng AND :maxLng
        """
    )
    suspend fun findOperatorSitesInBounds(
        operatorId: String,
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double
    ): List<TelecomSiteEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM telecom_sites WHERE searchIndex = '' LIMIT 1)")
    suspend fun hasSiteMissingSearchIndex(): Boolean

    @Query("SELECT id, siteCode, name, governorate, area, notes FROM telecom_sites WHERE searchIndex = '' LIMIT :limit")
    suspend fun getSitesMissingSearchIndex(limit: Int = 1000): List<SiteIndexRow>

    @Query("UPDATE telecom_sites SET searchIndex = :searchIndex WHERE id = :id")
    suspend fun updateSearchIndex(id: Long, searchIndex: String)

    @Transaction
    suspend fun updateSearchIndexesBatch(updates: List<Pair<Long, String>>) {
        for ((id, idx) in updates) {
            updateSearchIndex(id, idx)
        }
    }

    @Query("SELECT * FROM telecom_sites")
    suspend fun getAllSitesSnapshot(): List<TelecomSiteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSite(site: TelecomSiteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSites(sites: List<TelecomSiteEntity>): List<Long>

    @Transaction
    suspend fun insertSitesBatched(sites: List<TelecomSiteEntity>, batchSize: Int = 500) {
        sites.chunked(batchSize).forEach { batch ->
            insertSites(batch)
        }
    }

    @Update
    suspend fun updateSite(site: TelecomSiteEntity)

    @Delete
    suspend fun deleteSite(site: TelecomSiteEntity)

    @Query("UPDATE telecom_sites SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE telecom_sites SET lastOpenedAt = :openedAt WHERE id = :id")
    suspend fun markOpened(id: Long, openedAt: Long)

    @Query("UPDATE telecom_sites SET latitude = :lat, longitude = :lng, mapsUrl = :mapsUrl, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateCoordinates(id: Long, lat: Double?, lng: Double?, mapsUrl: String, updatedAt: Long)

    @Query("UPDATE telecom_sites SET inTodayRoute = :inRoute, routeOrder = :order, visitedToday = :visited WHERE id = :id")
    suspend fun updateRouteState(id: Long, inRoute: Boolean, order: Int, visited: Boolean)

    @Query("UPDATE telecom_sites SET visitedToday = :visited, lastVisitedAt = :visitedAt WHERE id = :id")
    suspend fun markVisited(id: Long, visited: Boolean, visitedAt: Long)

    @Query("UPDATE telecom_sites SET inTodayRoute = 0, visitedToday = 0, routeOrder = 0")
    suspend fun clearTodayRoute()

    @Query("UPDATE telecom_sites SET photoPaths = :photoPaths, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updatePhotos(id: Long, photoPaths: String, updatedAt: Long)

    @Query("SELECT COALESCE(MAX(routeOrder), 0) FROM telecom_sites WHERE inTodayRoute = 1")
    suspend fun maxRouteOrder(): Int

    @Query("DELETE FROM telecom_sites")
    suspend fun deleteAll()
}

@Dao
interface VisitLogDao {
    @Query("SELECT * FROM visit_logs WHERE siteId = :siteId ORDER BY visitedAt DESC")
    fun observeVisitsForSite(siteId: Long): Flow<List<VisitLogEntity>>

    @Query("SELECT * FROM visit_logs ORDER BY visitedAt DESC")
    suspend fun getAllVisitsSnapshot(): List<VisitLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVisit(visit: VisitLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVisits(visits: List<VisitLogEntity>)

    @Query("DELETE FROM visit_logs WHERE id = :visitId")
    suspend fun deleteVisit(visitId: Long)

    @Query("DELETE FROM visit_logs")
    suspend fun deleteAllVisits()
}
