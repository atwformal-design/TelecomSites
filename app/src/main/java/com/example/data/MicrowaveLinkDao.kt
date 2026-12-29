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

data class OperatorCountRow(
    val operator: String,
    val count: Int
)

@Dao
interface MicrowaveLinkDao {
    @Query("SELECT * FROM microwave_links ORDER BY updatedAt DESC LIMIT :limit")
    fun observeRecentLinks(limit: Int = 50): Flow<List<MicrowaveLinkEntity>>

    @RawQuery(observedEntities = [MicrowaveLinkEntity::class])
    fun observeLinksRaw(query: SupportSQLiteQuery): Flow<List<MicrowaveLinkEntity>>

    @RawQuery(observedEntities = [MicrowaveLinkEntity::class])
    suspend fun countLinksRaw(query: SupportSQLiteQuery): Int

    @Query("SELECT EXISTS(SELECT 1 FROM microwave_links LIMIT 1)")
    fun observeHasAnyLinks(): Flow<Boolean>

    @Query("SELECT COUNT(*) FROM microwave_links")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT operator, COUNT(*) AS count FROM microwave_links GROUP BY operator")
    fun observeOperatorCounts(): Flow<List<OperatorCountRow>>

    @Query("SELECT * FROM microwave_links WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<MicrowaveLinkEntity?>

    @Query("SELECT * FROM microwave_links ORDER BY updatedAt DESC")
    suspend fun getAllSnapshot(): List<MicrowaveLinkEntity>

    @Query(
        """
        SELECT * FROM microwave_links
        WHERE siteALat IS NOT NULL AND siteALng IS NOT NULL
          AND siteBLat IS NOT NULL AND siteBLng IS NOT NULL
        """
    )
    suspend fun getAllLinksWithCoords(): List<MicrowaveLinkEntity>

    @Query(
        """
        SELECT * FROM microwave_links
        WHERE operator = :operatorId
          AND siteALat IS NOT NULL AND siteALng IS NOT NULL
          AND siteBLat IS NOT NULL AND siteBLng IS NOT NULL
        """
    )
    suspend fun getOperatorLinksWithCoords(operatorId: String): List<MicrowaveLinkEntity>

    @Query(
        """
        SELECT * FROM microwave_links
        WHERE siteALat BETWEEN :minLat AND :maxLat AND siteALng BETWEEN :minLng AND :maxLng
        UNION
        SELECT * FROM microwave_links
        WHERE siteBLat BETWEEN :minLat AND :maxLat AND siteBLng BETWEEN :minLng AND :maxLng
        """
    )
    suspend fun getAllLinksInBounds(
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double
    ): List<MicrowaveLinkEntity>

    @Query(
        """
        SELECT * FROM microwave_links
        WHERE operator = :operatorId
          AND siteALat BETWEEN :minLat AND :maxLat AND siteALng BETWEEN :minLng AND :maxLng
        UNION
        SELECT * FROM microwave_links
        WHERE operator = :operatorId
          AND siteBLat BETWEEN :minLat AND :maxLat AND siteBLng BETWEEN :minLng AND :maxLng
        """
    )
    suspend fun getOperatorLinksInBounds(
        operatorId: String,
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double
    ): List<MicrowaveLinkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLink(link: MicrowaveLinkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinks(links: List<MicrowaveLinkEntity>): List<Long>

    @Transaction
    suspend fun insertLinksBatched(links: List<MicrowaveLinkEntity>, batchSize: Int = 500) {
        links.chunked(batchSize).forEach { chunk ->
            insertLinks(chunk)
        }
    }

    @Update
    suspend fun updateLink(link: MicrowaveLinkEntity)

    @Delete
    suspend fun deleteLink(link: MicrowaveLinkEntity)

    @Query("DELETE FROM microwave_links")
    suspend fun deleteAll()
}
