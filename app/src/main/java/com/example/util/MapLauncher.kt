package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.R
import com.example.data.TelecomOperator
import com.example.data.TelecomSiteEntity
import java.util.Locale

object MapLauncher {

    private const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"

    fun openSiteLocation(context: Context, site: TelecomSiteEntity): Boolean {
        if (!site.hasLocationData) {
            Toast.makeText(context, R.string.msg_no_location_data, Toast.LENGTH_SHORT).show()
            return false
        }

        // Prefer exact coordinates with labeled pin inside Google Maps
        if (site.hasCoordinates) {
            val lat = site.latitude!!
            val lng = site.longitude!!
            val label = buildLabel(site)
            val geoUri = Uri.parse(
                String.format(
                    Locale.US,
                    "geo:%.6f,%.6f?q=%.6f,%.6f(%s)",
                    lat,
                    lng,
                    lat,
                    lng,
                    Uri.encode(label)
                )
            )
            if (tryStartViewIntent(context, geoUri, GOOGLE_MAPS_PACKAGE)) return true
            if (tryStartViewIntent(context, geoUri, null)) return true

            val webUri = Uri.parse(
                String.format(Locale.US, "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f", lat, lng)
            )
            if (tryStartViewIntent(context, webUri, null)) return true
        }

        // Fallback to saved direct/short maps URL
        if (site.mapsUrl.isNotBlank()) {
            val urlUri = runCatching { Uri.parse(site.mapsUrl.trim()) }.getOrNull()
            if (urlUri != null) {
                if (tryStartViewIntent(context, urlUri, GOOGLE_MAPS_PACKAGE)) return true
                if (tryStartViewIntent(context, urlUri, null)) return true
            }
        }

        Toast.makeText(context, R.string.msg_map_error, Toast.LENGTH_SHORT).show()
        return false
    }

    fun openDirections(context: Context, site: TelecomSiteEntity): Boolean {
        if (!site.hasLocationData) {
            Toast.makeText(context, R.string.msg_no_location_data, Toast.LENGTH_SHORT).show()
            return false
        }

        if (site.hasCoordinates) {
            val lat = site.latitude!!
            val lng = site.longitude!!
            val navUri = Uri.parse(String.format(Locale.US, "google.navigation:q=%.6f,%.6f", lat, lng))
            if (tryStartViewIntent(context, navUri, GOOGLE_MAPS_PACKAGE)) return true

            val dirWebUri = Uri.parse(
                String.format(
                    Locale.US,
                    "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f",
                    lat,
                    lng
                )
            )
            if (tryStartViewIntent(context, dirWebUri, null)) return true
        }

        return openSiteLocation(context, site)
    }

    fun searchNearbyOperator(context: Context, operator: TelecomOperator): Boolean {
        val encoded = Uri.encode(operator.searchQuery)
        val geoUri = Uri.parse("geo:0,0?q=$encoded")
        if (tryStartViewIntent(context, geoUri, GOOGLE_MAPS_PACKAGE)) return true
        if (tryStartViewIntent(context, geoUri, null)) return true

        val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded")
        if (tryStartViewIntent(context, webUri, null)) return true

        Toast.makeText(context, R.string.msg_map_error, Toast.LENGTH_SHORT).show()
        return false
    }

    fun copySiteCoordinatesOrUrl(context: Context, site: TelecomSiteEntity) {
        val text = if (site.hasCoordinates) {
            site.formattedCoordinates()
        } else {
            site.mapsUrl
        }
        if (text.isBlank()) {
            Toast.makeText(context, R.string.msg_no_location_data, Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("site_location", text))
        val msg = if (site.hasCoordinates) R.string.msg_coords_copied else R.string.msg_link_copied
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    fun openCoordinates(context: Context, lat: Double, lng: Double, label: String): Boolean {
        val geoUri = Uri.parse(
            String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)", lat, lng, lat, lng, Uri.encode(label.take(60)))
        )
        if (tryStartViewIntent(context, geoUri, GOOGLE_MAPS_PACKAGE)) return true
        if (tryStartViewIntent(context, geoUri, null)) return true
        val webUri = Uri.parse(
            String.format(Locale.US, "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f", lat, lng)
        )
        if (tryStartViewIntent(context, webUri, null)) return true
        Toast.makeText(context, R.string.msg_map_error, Toast.LENGTH_SHORT).show()
        return false
    }

    fun copyPlainText(context: Context, label: String, text: String, toastMessage: String) {
        if (text.isBlank()) return
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
        }
    }

    fun openAppSettings(context: Context) {
        runCatching {
            val intent = Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "تعذر فتح إعدادات التطبيق", Toast.LENGTH_SHORT).show()
        }
    }

    fun openExternalUrl(context: Context, rawUrl: String): Boolean {
        val clean = rawUrl.trim()
        if (!clean.startsWith("https://", ignoreCase = true) &&
            !clean.startsWith("http://", ignoreCase = true)
        ) {
            Toast.makeText(context, "الرابط غير صالح", Toast.LENGTH_SHORT).show()
            return false
        }
        val uri = runCatching { Uri.parse(clean) }.getOrNull() ?: return false
        if (tryStartViewIntent(context, uri, null)) return true
        Toast.makeText(context, "تعذر فتح الرابط الخارجي", Toast.LENGTH_SHORT).show()
        return false
    }

    fun dialPhone(context: Context, phone: String) {
        val cleaned = phone.trim().filter { it.isDigit() || it == '+' }
        if (cleaned.isEmpty()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "تعذر فتح تطبيق الاتصال", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Normalizes Egyptian phone numbers (e.g. 010xxxxxxx -> 2010xxxxxxx) and opens WhatsApp
     * with a prefilled Arabic message including the site code, name, and Google Maps link.
     */
    fun openWhatsAppForSite(
        context: Context,
        phone: String,
        site: TelecomSiteEntity,
        roleLabel: String = "الريتنشن"
    ) {
        val waNumber = formatWhatsAppNumber(phone)
        if (waNumber.isEmpty()) {
            Toast.makeText(context, "رقم الواتساب غير صالح", Toast.LENGTH_SHORT).show()
            return
        }
        val locationLink = when {
            site.hasCoordinates -> String.format(
                Locale.US,
                "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f",
                site.latitude,
                site.longitude
            )
            else -> site.mapsUrl
        }
        val codePart = if (site.siteCode.isNotBlank()) " [${site.siteCode}]" else ""
        val message = buildString {
            appendLine("السلام عليكم، بخصوص موقع ${site.operatorEnum.arabicName}:")
            appendLine("${site.name}$codePart")
            if (site.area.isNotBlank() || site.governorate.isNotBlank()) {
                appendLine(listOf(site.area, site.governorate).filter { it.isNotBlank() }.joinToString(" - "))
            }
            if (locationLink.isNotBlank()) {
                appendLine("الموقع: $locationLink")
            }
            append(
                if (roleLabel.contains("الحارس")) "محتاجين ننسق لفتح الموقع لو سمحت."
                else "بخصوص تنسيق الدخول / تحديث الموقع."
            )
        }.trim()

        val waUri = Uri.parse("https://wa.me/$waNumber?text=${Uri.encode(message)}")
        if (tryStartViewIntent(context, waUri, "com.whatsapp")) return
        if (tryStartViewIntent(context, waUri, "com.whatsapp.w4b")) return
        if (tryStartViewIntent(context, waUri, null)) return
        Toast.makeText(context, "تطبيق واتساب غير مثبت على الجهاز", Toast.LENGTH_SHORT).show()
    }

    private fun formatWhatsAppNumber(rawPhone: String): String {
        val digits = rawPhone.trim().filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return when {
            digits.startsWith("00") -> digits.drop(2)
            digits.startsWith("20") && digits.length >= 11 -> digits
            digits.startsWith("0") && digits.length == 11 -> "2$digits"
            digits.length == 10 && digits.startsWith("1") -> "20$digits"
            else -> digits
        }
    }

    /**
     * Opens multiple stops from Today's Route in Google Maps as a single driving route.
     * Google Maps URLs support up to 1 destination + 9 waypoints cleanly.
     */
    fun openMultiStopRoute(context: Context, sites: List<TelecomSiteEntity>): Boolean {
        val routed = sites.filter { !it.visitedToday && it.hasCoordinates }
            .ifEmpty { sites.filter { it.hasCoordinates } }
        if (routed.isEmpty()) {
            Toast.makeText(context, "لا توجد مواقع بإحداثيات في قائمة اليوم", Toast.LENGTH_SHORT).show()
            return false
        }
        if (routed.size == 1) {
            return openDirections(context, routed.first())
        }
        val capped = routed.take(10)
        val destination = capped.last()
        val waypoints = capped.dropLast(1)
            .joinToString("|") { String.format(Locale.US, "%.6f,%.6f", it.latitude, it.longitude) }
        val url = String.format(
            Locale.US,
            "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f&waypoints=%s&travelmode=driving",
            destination.latitude,
            destination.longitude,
            Uri.encode(waypoints)
        )
        val uri = Uri.parse(url)
        if (tryStartViewIntent(context, uri, GOOGLE_MAPS_PACKAGE)) return true
        if (tryStartViewIntent(context, uri, null)) return true
        Toast.makeText(context, R.string.msg_map_error, Toast.LENGTH_SHORT).show()
        return false
    }

    fun shareSite(context: Context, site: TelecomSiteEntity) {
        val locationLine = when {
            site.hasCoordinates -> String.format(
                Locale.US,
                "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f",
                site.latitude,
                site.longitude
            )
            else -> site.mapsUrl
        }
        val body = buildString {
            append("${site.operatorEnum.arabicName}")
            if (site.siteCode.isNotBlank()) append(" • ${site.siteCode}")
            append(" (${site.statusEnum.arabicLabel})")
            appendLine()
            appendLine(site.name)
            if (site.governorate.isNotBlank() || site.area.isNotBlank()) {
                appendLine(listOf(site.governorate, site.area).filter { it.isNotBlank() }.joinToString(" - "))
            }
            if (locationLine.isNotBlank()) {
                appendLine(locationLine)
            }
            if (site.retentionName.isNotBlank() || site.retentionPhone.isNotBlank()) {
                appendLine("الريتنشن / المفاوض: ${listOf(site.retentionName, site.retentionPhone).filter { it.isNotBlank() }.joinToString(" - ")}")
            }
            if (site.operatorEnum == TelecomOperator.ETISALAT) {
                if (site.guardName.isNotBlank() || site.guardPhone.isNotBlank()) {
                    appendLine("الحارس: ${listOf(site.guardName, site.guardPhone).filter { it.isNotBlank() }.joinToString(" - ")}")
                }
            } else if (site.socName.isNotBlank() || site.socPhone.isNotBlank()) {
                appendLine("السوك (SOC): ${listOf(site.socName, site.socPhone).filter { it.isNotBlank() }.joinToString(" - ")}")
            }
            if (site.powerSource.isNotBlank()) {
                appendLine("مصدر التغذية: ${site.powerSource}")
            }
            if (site.meterNumber.isNotBlank()) {
                appendLine("رقم العداد: ${site.meterNumber}")
            }
            if (site.lockCode.isNotBlank()) {
                appendLine("كود القفل: ${site.lockCode}")
            }
            if (site.keyLocation.isNotBlank()) {
                appendLine("المفتاح: ${site.keyLocation}")
            }
            if (site.emergencyNotes.isNotBlank()) {
                appendLine("طوارئ / سلامة: ${site.emergencyNotes}")
            }
            if (site.accessWarning.isNotBlank()) {
                appendLine("تنبيه: ${site.accessWarning}")
            }
            if (site.notes.isNotBlank()) {
                appendLine("ملاحظات: ${site.notes}")
            }
        }.trim()

        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, body)
            }
            val chooser = Intent.createChooser(sendIntent, context.getString(R.string.action_share)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure {
            Toast.makeText(context, "تعذر فتح المشاركة", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareAllSitesText(context: Context, sites: List<TelecomSiteEntity>) {
        if (sites.isEmpty()) return
        val body = sites.joinToString("\n\n") { site ->
            val link = when {
                site.hasCoordinates -> String.format(
                    Locale.US,
                    "https://maps.google.com/?q=%.6f,%.6f",
                    site.latitude,
                    site.longitude
                )
                else -> site.mapsUrl
            }
            listOfNotNull(
                "${site.operatorEnum.arabicName}${if (site.siteCode.isNotBlank()) " [${site.siteCode}]" else ""} - ${site.name}",
                link.takeIf { it.isNotBlank() }
            ).joinToString("\n")
        }
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, body)
            }
            val chooser = Intent.createChooser(sendIntent, context.getString(R.string.tools_share_all)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure {
            Toast.makeText(context, "تعذر فتح المشاركة", Toast.LENGTH_SHORT).show()
        }
    }

    private fun buildLabel(site: TelecomSiteEntity): String {
        val codePrefix = if (site.siteCode.isNotBlank()) "${site.siteCode} " else ""
        return "${site.operatorEnum.arabicName} $codePrefix${site.name}".trim().take(60)
    }

    private fun tryStartViewIntent(context: Context, uri: Uri, targetPackage: String?): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!targetPackage.isNullOrBlank()) {
                setPackage(targetPackage)
            }
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
