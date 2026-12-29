package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.util.SearchNormalizer

enum class OfficeCategory(val id: String, val arabicLabel: String, val englishLabel: String) {
    OFFICES("OFFICES", "المكاتب", "Offices"),
    L1_SHIFT("L1_SHIFT", "شيفت L1", "L1 Shift"),
    NOC("NOC", "النوك", "NOC"),
    FRONT_FILTER("FRONT_FILTER", "الفرونت فيلتر", "Front Filter");

    fun label(isEnglish: Boolean): String = if (isEnglish) englishLabel else arabicLabel

    companion object {
        fun fromId(raw: String?): OfficeCategory =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: OFFICES
    }
}

@Entity(
    tableName = "office_contacts",
    indices = [
        Index(value = ["category"]),
        Index(value = ["governorateOrRegion"]),
        Index(value = ["searchIndex"])
    ]
)
data class OfficeContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val category: String = OfficeCategory.OFFICES.id,
    val name: String = "",
    val role: String = "",
    val governorateOrRegion: String = "",
    val managerName: String = "",
    val phone: String = "",
    val secondaryPhone: String = "",
    val shiftWindow: String = "",
    val escalationTier: String = "",
    val locationUrlOrCoords: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val address: String = "",
    val notes: String = "",
    val isUserCreated: Boolean = false,
    val searchIndex: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val categoryEnum: OfficeCategory
        get() = OfficeCategory.fromId(category)

    val hasCoordinates: Boolean
        get() = latitude != null && longitude != null &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0

    val hasLocationData: Boolean
        get() = hasCoordinates || locationUrlOrCoords.isNotBlank()

    fun buildSearchIndex(): String {
        val raw = "$name $role $governorateOrRegion $managerName $phone $secondaryPhone $shiftWindow $escalationTier $address $notes"
        return SearchNormalizer.normalize(raw)
    }
}
