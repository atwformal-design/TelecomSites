package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "visit_logs",
    foreignKeys = [
        ForeignKey(
            entity = TelecomSiteEntity::class,
            parentColumns = ["id"],
            childColumns = ["siteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["siteId"])]
)
data class VisitLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val siteId: Long,
    val visitedAt: Long = System.currentTimeMillis(),
    val summary: String = "",
    val statusAfter: String = SiteStatus.ACTIVE.id
) {
    val statusEnum: SiteStatus
        get() = SiteStatus.fromId(statusAfter)
}
