package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.util.LocationHelper
import java.util.Locale

@Entity(
    tableName = "microwave_links",
    indices = [
        Index(value = ["operator"]),
        Index(value = ["linkId"]),
        Index(value = ["siteACode"]),
        Index(value = ["siteBCode"]),
        Index(value = ["status"]),
        Index(value = ["operator", "siteALat", "siteALng", "siteBLat", "siteBLng"]),
        Index(value = ["siteALat", "siteALng", "siteBLat", "siteBLng"]),
        Index(value = ["operator", "updatedAt"]),
        Index(value = ["operator", "siteBLat", "siteBLng"]),
        Index(value = ["siteBLat", "siteBLng"])
    ]
)
data class MicrowaveLinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val linkId: String = "",
    val operator: String = TelecomOperator.ETISALAT.id,
    val siteACode: String = "",
    val siteAName: String = "",
    val siteALat: Double? = null,
    val siteALng: Double? = null,
    val siteBCode: String = "",
    val siteBName: String = "",
    val siteBLat: Double? = null,
    val siteBLng: Double? = null,
    val frequencyBand: String = "",
    val txFrequency: String = "",
    val rxFrequency: String = "",
    val channel: String = "",
    val antennaHeightA: Double? = null,
    val antennaHeightB: Double? = null,
    val groundElevA: Double? = null,
    val groundElevB: Double? = null,
    val polarization: String = "",
    val bandwidth: String = "",
    val dishSize: String = "",
    val azimuthAB: String = "",
    val azimuthBA: String = "",
    val capacity: String = "",
    val vendor: String = "",
    val status: String = SiteStatus.ACTIVE.id,
    val notes: String = "",
    val searchIndex: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val operatorEnum: TelecomOperator
        get() = TelecomOperator.fromId(operator)

    val statusEnum: SiteStatus
        get() = SiteStatus.fromId(status)

    val hasSiteACoords: Boolean
        get() = siteALat != null && siteALng != null &&
            siteALat in -90.0..90.0 && siteALng in -180.0..180.0

    val hasSiteBCoords: Boolean
        get() = siteBLat != null && siteBLng != null &&
            siteBLat in -90.0..90.0 && siteBLng in -180.0..180.0

    val hopDistanceMeters: Double?
        get() = if (hasSiteACoords && hasSiteBCoords) {
            LocationHelper.distanceMeters(siteALat!!, siteALng!!, siteBLat!!, siteBLng!!)
        } else null

    fun formattedFrequencyDisplay(): String {
        val baseBand = frequencyBand.ifBlank { "MW" }
        val txRx = when {
            txFrequency.isNotBlank() && rxFrequency.isNotBlank() -> "$txFrequency/$rxFrequency"
            txFrequency.isNotBlank() -> txFrequency
            rxFrequency.isNotBlank() -> rxFrequency
            else -> ""
        }
        return if (txRx.isNotBlank()) "$baseBand • $txRx" else baseBand
    }

    fun formattedHeightsDisplay(): String {
        val hA = antennaHeightA?.let { "${it.toInt()}m" }
        val hB = antennaHeightB?.let { "${it.toInt()}m" }
        return when {
            hA != null && hB != null -> "A:$hA B:$hB"
            hA != null -> "A:$hA"
            hB != null -> "B:$hB"
            else -> ""
        }
    }

    fun displayTitle(): String {
        val left = siteACode.ifBlank { siteAName }.ifBlank { "A" }
        val right = siteBCode.ifBlank { siteBName }.ifBlank { "B" }
        return "$left ↔ $right"
    }

    fun formattedCoordsA(): String {
        val lat = siteALat ?: return ""
        val lng = siteALng ?: return ""
        return String.format(Locale.US, "%.5f, %.5f", lat, lng)
    }

    fun formattedCoordsB(): String {
        val lat = siteBLat ?: return ""
        val lng = siteBLng ?: return ""
        return String.format(Locale.US, "%.5f, %.5f", lat, lng)
    }
}

val MW_FREQUENCY_BANDS = listOf(
    "6 GHz", "7 GHz", "8 GHz", "11 GHz", "13 GHz", "15 GHz",
    "18 GHz", "23 GHz", "26 GHz", "38 GHz", "80 GHz (E-Band)"
)

val MW_POLARIZATIONS = listOf("V", "H", "V+H (XPIC)")

val MW_BANDWIDTHS = listOf("7 MHz", "14 MHz", "28 MHz", "56 MHz", "112 MHz", "250 MHz", "500 MHz", "1000 MHz")

val MW_DISH_SIZES = listOf("0.3m", "0.6m", "0.9m", "1.2m", "1.8m", "2.4m")

val MW_VENDORS = listOf("Huawei", "Ericsson", "Nokia", "NEC", "Ceragon", "ZTE", "Aviat")
