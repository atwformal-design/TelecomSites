package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Locale

@Entity(
    tableName = "telecom_sites",
    indices = [
        Index(value = ["operator"]),
        Index(value = ["siteCode"]),
        Index(value = ["isFavorite"]),
        Index(value = ["inTodayRoute"]),
        Index(value = ["governorate"]),
        Index(value = ["operator", "latitude", "longitude"]),
        Index(value = ["latitude", "longitude"]),
        Index(value = ["operator", "updatedAt"])
    ]
)
data class TelecomSiteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val siteCode: String = "",
    val name: String,
    val operator: String,
    val siteType: String = SiteType.TOWER.id,
    val governorate: String = "",
    val area: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val mapsUrl: String = "",
    val notes: String = "",
    val isFavorite: Boolean = false,
    val lastOpenedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    // Field operations metadata (v2)
    val guardName: String = "",
    val guardPhone: String = "",
    val retentionName: String = "",
    val retentionPhone: String = "",
    val socName: String = "",
    val socPhone: String = "",
    val keyLocation: String = "",
    val accessHours: String = "",
    val accessWarning: String = "",
    val siteStatus: String = SiteStatus.ACTIVE.id,
    val inTodayRoute: Boolean = false,
    val routeOrder: Int = 0,
    val visitedToday: Boolean = false,
    val lastVisitedAt: Long = 0L,
    val photoPaths: String = "",
    // Power & tower technical info (v4)
    val powerSource: String = "",
    val meterNumber: String = "",
    val lockCode: String = "",
    val emergencyNotes: String = "",
    // Pre-normalized Arabic/English/digit search index (v5)
    val searchIndex: String = ""
) {
    val operatorEnum: TelecomOperator
        get() = TelecomOperator.fromId(operator)

    val siteTypeEnum: SiteType
        get() = SiteType.fromId(siteType)

    val statusEnum: SiteStatus
        get() = SiteStatus.fromId(siteStatus)

    val hasCoordinates: Boolean
        get() = latitude != null && longitude != null &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0

    val hasLocationData: Boolean
        get() = hasCoordinates || mapsUrl.isNotBlank()

    val photoList: List<String>
        get() = if (photoPaths.isEmpty()) emptyList()
        else photoPaths.split("\n").mapNotNull { it.trim().takeIf(String::isNotEmpty) }

    fun formattedCoordinates(): String {
        val lat = latitude ?: return ""
        val lng = longitude ?: return ""
        return String.format(Locale.US, "%.5f, %.5f", lat, lng)
    }
}
