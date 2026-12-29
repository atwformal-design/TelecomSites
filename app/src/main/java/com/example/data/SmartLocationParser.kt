package com.example.data

import android.util.Xml
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.io.StringReader
import java.util.Locale
import java.util.zip.ZipInputStream

data class ParsedLocationResult(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val mapsUrl: String = "",
    val detectedOperator: TelecomOperator? = null,
    val suggestedName: String = "",
    val suggestedCode: String = ""
) {
    val isValid: Boolean
        get() = (latitude != null && longitude != null) || mapsUrl.isNotBlank()
}

data class BulkImportResult(
    val sites: List<TelecomSiteEntity>,
    val skippedCount: Int
)

object SmartLocationParser {

    private val urlRegex = Regex("""https?://[^\s,;"'<>()]+""", RegexOption.IGNORE_CASE)
    private val atCoordsRegex = Regex("""@(-?\d{1,2}\.\d+),(-?\d{1,3}\.\d+)""")
    private val queryCoordsRegex = Regex(
        """[?&](?:q|ll|query|destination|daddr|saddr|center)=(?:loc:)?(-?\d{1,2}\.\d+)(?:%2C|,|\s+)\s*(-?\d{1,3}\.\d+)""",
        RegexOption.IGNORE_CASE
    )
    private val bangCoordsRegex = Regex("""!3d(-?\d{1,2}\.\d+)!4d(-?\d{1,3}\.\d+)""")
    private val geoUriRegex = Regex("""geo:(-?\d{1,2}\.\d+),(-?\d{1,3}\.\d+)""", RegexOption.IGNORE_CASE)
    private val decimalPairRegex = Regex("""(-?\d{1,2}\.\d{3,})\s*[,;\s/]\s*(-?\d{1,3}\.\d{3,})""")
    private val dmsPairRegex = Regex(
        """(\d{1,2})[°\s]+(\d{1,2})['′\s]+(\d{1,2}(?:\.\d+)?)["″\s]*([NSns])[\s,;]+(\d{1,3})[°\s]+(\d{1,2})['′\s]+(\d{1,2}(?:\.\d+)?)["″\s]*([EWew])"""
    )
    private val siteCodeRegex = Regex("""\b([A-Za-z]{1,4}[-_]?\d{3,6}[A-Za-z]?)\b""")
    private val whitespaceSplitRegex = Regex("""\s+""")
    private val htmlTagRegex = Regex("""<[^>]*>""")

    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> sb.append((ch - '٠' + '0'.code).toChar())
                in '۰'..'۹' -> sb.append((ch - '۰' + '0'.code).toChar())
                '٫' -> sb.append('.')
                '،' -> sb.append(',')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun isValidCoordPair(lat: Double, lng: Double): Boolean {
        return lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)
    }

    fun parseSingleInput(rawInput: String): ParsedLocationResult {
        val normalized = normalizeDigits(rawInput).trim()
        if (normalized.isEmpty()) return ParsedLocationResult()

        val extractedUrl = urlRegex.find(normalized)?.value?.trimEnd('.', ',', ';', ')', ']') ?: ""
        val detectedOp = TelecomOperator.detectFromText(normalized)
        val detectedCode = extractSiteCode(normalized, extractedUrl)

        var lat: Double? = null
        var lng: Double? = null

        val matchers = listOf(
            bangCoordsRegex,
            queryCoordsRegex,
            atCoordsRegex,
            geoUriRegex
        )
        for (regex in matchers) {
            val match = regex.find(normalized)
            if (match != null) {
                val candLat = match.groupValues[1].toDoubleOrNull()
                val candLng = match.groupValues[2].toDoubleOrNull()
                if (candLat != null && candLng != null && isValidCoordPair(candLat, candLng)) {
                    lat = candLat
                    lng = candLng
                    break
                }
            }
        }

        if (lat == null || lng == null) {
            val dmsMatch = dmsPairRegex.find(normalized)
            if (dmsMatch != null) {
                val candLat = dmsToDecimal(
                    dmsMatch.groupValues[1].toDouble(),
                    dmsMatch.groupValues[2].toDouble(),
                    dmsMatch.groupValues[3].toDouble(),
                    dmsMatch.groupValues[4]
                )
                val candLng = dmsToDecimal(
                    dmsMatch.groupValues[5].toDouble(),
                    dmsMatch.groupValues[6].toDouble(),
                    dmsMatch.groupValues[7].toDouble(),
                    dmsMatch.groupValues[8]
                )
                if (isValidCoordPair(candLat, candLng)) {
                    lat = candLat
                    lng = candLng
                }
            }
        }

        if (lat == null || lng == null) {
            val decMatch = decimalPairRegex.find(normalized)
            if (decMatch != null) {
                var candLat = decMatch.groupValues[1].toDoubleOrNull()
                var candLng = decMatch.groupValues[2].toDoubleOrNull()
                if (candLat != null && candLng != null) {
                    // Auto-correct if Egypt lng,lat pasted in reverse order
                    if (candLat in 24.0..37.5 && candLng in 21.5..32.0 && candLat > 32.0) {
                        val tmp = candLat
                        candLat = candLng
                        candLng = tmp
                    }
                    if (isValidCoordPair(candLat, candLng)) {
                        lat = candLat
                        lng = candLng
                    }
                }
            }
        }

        val suggestedName = normalized
            .replace(extractedUrl, "")
            .replace(decimalPairRegex, "")
            .replace(dmsPairRegex, "")
            .replace(geoUriRegex, "")
            .replace(Regex("""[|,;]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(80)

        return ParsedLocationResult(
            latitude = lat,
            longitude = lng,
            mapsUrl = extractedUrl,
            detectedOperator = detectedOp,
            suggestedName = if (suggestedName.length >= 2) suggestedName else "",
            suggestedCode = detectedCode
        )
    }

    private fun extractSiteCode(text: String, url: String): String {
        val withoutUrl = if (url.isNotEmpty()) text.replace(url, " ") else text
        val match = siteCodeRegex.find(withoutUrl) ?: return ""
        val candidate = match.groupValues[1].uppercase(Locale.US)
        if (candidate.startsWith("HTTP") || candidate.startsWith("GOO") || candidate.startsWith("MAPS")) {
            return ""
        }
        return candidate
    }

    private fun dmsToDecimal(deg: Double, min: Double, sec: Double, dir: String): Double {
        var dec = deg + (min / 60.0) + (sec / 3600.0)
        if (dir.equals("S", true) || dir.equals("W", true)) {
            dec = -dec
        }
        return dec
    }

    /**
     * Reads a KMZ archive stream and parses every embedded .kml file inside it.
     */
    fun parseKmzStream(
        inputStream: InputStream,
        defaultOperator: TelecomOperator,
        strictOperator: Boolean = false
    ): BulkImportResult {
        val allSites = mutableListOf<TelecomSiteEntity>()
        var totalSkipped = 0
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".kml", ignoreCase = true)) {
                    val parsed = parseKmlStream(zip, defaultOperator, strictOperator, closeStream = false)
                    allSites.addAll(parsed.sites)
                    totalSkipped += parsed.skippedCount
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return BulkImportResult(allSites, totalSkipped)
    }

    fun parseBulkContent(
        rawText: String,
        defaultOperator: TelecomOperator,
        strictOperator: Boolean = false
    ): BulkImportResult {
        val trimmed = rawText.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty()) return BulkImportResult(emptyList(), 0)

        if (trimmed.startsWith("[")) {
            return parseJsonSites(trimmed, defaultOperator, strictOperator)
        }

        if (trimmed.contains("<kml", ignoreCase = true) || trimmed.contains("<Placemark", ignoreCase = true)) {
            return parseKmlSitesStreaming(trimmed, defaultOperator, strictOperator)
        }

        return parseDelimitedOrFreeText(trimmed, defaultOperator, strictOperator)
    }

    fun parseJsonSites(
        jsonText: String,
        defaultOperator: TelecomOperator = TelecomOperator.ETISALAT,
        strictOperator: Boolean = false
    ): BulkImportResult {
        return try {
            val array = JSONArray(jsonText.removePrefix("\uFEFF"))
            val now = System.currentTimeMillis()
            val sites = mutableListOf<TelecomSiteEntity>()
            var skipped = 0
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val name = obj.optString("name").ifBlank { obj.optString("siteName") }.trim()
                val code = obj.optString("siteCode").ifBlank { obj.optString("code") }.trim()
                val opRaw = obj.optString("operator").ifBlank { obj.optString("network") }
                val operator = if (strictOperator) {
                    defaultOperator
                } else {
                    TelecomOperator.detectFromText(opRaw)
                        ?: TelecomOperator.fromId(opRaw.ifBlank { "$code $name" })
                }
                val lat = obj.optDouble("latitude", Double.NaN)
                    .takeIf { !it.isNaN() }
                    ?: obj.optDouble("lat", Double.NaN).takeIf { !it.isNaN() }
                val lng = obj.optDouble("longitude", Double.NaN)
                    .takeIf { !it.isNaN() }
                    ?: obj.optDouble("lng", Double.NaN).takeIf { !it.isNaN() }
                val mapsUrl = obj.optString("mapsUrl").ifBlank { obj.optString("url") }.trim()
                val validCoords = lat != null && lng != null && isValidCoordPair(lat, lng)

                if (!validCoords && mapsUrl.isBlank()) {
                    skipped++
                    continue
                }
                val resolvedName = name.ifBlank { code.ifBlank { "موقع ${operator.arabicName}" } }
                sites.add(
                    TelecomSiteEntity(
                        siteCode = code,
                        name = resolvedName,
                        operator = operator.id,
                        siteType = SiteType.fromId(obj.optString("siteType")).id,
                        siteStatus = SiteStatus.fromId(obj.optString("siteStatus").ifBlank { obj.optString("status") }).id,
                        governorate = obj.optString("governorate").trim(),
                        area = obj.optString("area").trim(),
                        latitude = if (validCoords) lat else null,
                        longitude = if (validCoords) lng else null,
                        mapsUrl = mapsUrl,
                        guardName = obj.optString("guardName").trim(),
                        guardPhone = obj.optString("guardPhone").trim(),
                        retentionName = obj.optString("retentionName").trim(),
                        retentionPhone = obj.optString("retentionPhone").trim(),
                        socName = obj.optString("socName").trim(),
                        socPhone = obj.optString("socPhone").trim(),
                        keyLocation = obj.optString("keyLocation").trim(),
                        accessHours = obj.optString("accessHours").trim(),
                        accessWarning = obj.optString("accessWarning").trim(),
                        powerSource = obj.optString("powerSource").trim(),
                        meterNumber = obj.optString("meterNumber").trim(),
                        lockCode = obj.optString("lockCode").trim(),
                        emergencyNotes = obj.optString("emergencyNotes").trim(),
                        notes = obj.optString("notes").trim(),
                        isFavorite = obj.optBoolean("isFavorite", false),
                        createdAt = now + i,
                        updatedAt = now + i
                    )
                )
            }
            BulkImportResult(sites, skipped)
        } catch (_: Exception) {
            BulkImportResult(emptyList(), 1)
        }
    }

    fun parseKmlStream(
        inputStream: InputStream,
        defaultOperator: TelecomOperator,
        strictOperator: Boolean = false,
        closeStream: Boolean = true
    ): BulkImportResult {
        val parser = Xml.newPullParser()
        return try {
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(inputStream.buffered(64 * 1024), "UTF-8")
            parseKmlWithPullParser(parser, defaultOperator, strictOperator)
        } catch (_: Exception) {
            BulkImportResult(emptyList(), 1)
        } finally {
            if (closeStream) runCatching { inputStream.close() }
        }
    }

    /**
     * Streaming XmlPullParser for KML files. Handles large files (thousands of Placemarks),
     * nested <Folder> names (to inherit operator or governorate), and <ExtendedData>/<SimpleData>.
     */
    fun parseKmlSitesStreaming(
        kmlText: String,
        defaultOperator: TelecomOperator,
        strictOperator: Boolean = false
    ): BulkImportResult {
        return try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(kmlText.removePrefix("\uFEFF")))
            parseKmlWithPullParser(parser, defaultOperator, strictOperator)
        } catch (_: Exception) {
            BulkImportResult(emptyList(), 1)
        }
    }

    private fun parseKmlWithPullParser(
        parser: XmlPullParser,
        defaultOperator: TelecomOperator,
        strictOperator: Boolean
    ): BulkImportResult {
        val now = System.currentTimeMillis()
        val sites = mutableListOf<TelecomSiteEntity>()
        var skipped = 0

        try {

            val folderNames = ArrayDeque<String>()
            var inFolder = false
            var inPlacemark = false
            var waitingForFolderName = false
            var currentTag = ""
            var currentDataKey = ""

            var pmName = ""
            var pmDesc = ""
            var pmCoords = ""
            val extendedData = mutableMapOf<String, String>()

            var eventType = parser.eventType
            var index = 0

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name?.lowercase(Locale.US).orEmpty()
                        currentTag = tag
                        when (tag) {
                            "folder" -> {
                                inFolder = true
                                waitingForFolderName = true
                                folderNames.addLast("")
                            }
                            "placemark" -> {
                                inPlacemark = true
                                pmName = ""
                                pmDesc = ""
                                pmCoords = ""
                                extendedData.clear()
                            }
                            "data", "simpledata" -> {
                                if (inPlacemark) {
                                    currentDataKey = parser.getAttributeValue(null, "name")
                                        ?.trim()?.lowercase(Locale.US).orEmpty()
                                }
                            }
                        }
                    }

                    XmlPullParser.TEXT -> {
                        val text = parser.text?.trim().orEmpty()
                        if (text.isNotEmpty()) {
                            if (inPlacemark) {
                                when (currentTag) {
                                    "name" -> if (pmName.isEmpty()) pmName = text else pmName += " $text"
                                    "description" -> pmDesc = if (pmDesc.isEmpty()) text else "$pmDesc $text"
                                    "coordinates" -> pmCoords = if (pmCoords.isEmpty()) text else "$pmCoords $text"
                                    "value", "simpledata" -> {
                                        if (currentDataKey.isNotEmpty()) {
                                            val prev = extendedData[currentDataKey].orEmpty()
                                            extendedData[currentDataKey] = if (prev.isEmpty()) text else "$prev $text"
                                        }
                                    }
                                }
                            } else if (inFolder && waitingForFolderName && currentTag == "name") {
                                if (folderNames.isNotEmpty()) {
                                    folderNames.removeLast()
                                    folderNames.addLast(text)
                                }
                                waitingForFolderName = false
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        val tag = parser.name?.lowercase(Locale.US).orEmpty()
                        when (tag) {
                            "placemark" -> {
                                if (inPlacemark) {
                                    val folderContext = folderNames.filter { it.isNotBlank() }.joinToString(" ")
                                    val coordsPair = parseKmlCoordinateToken(pmCoords)
                                    val cleanName = stripHtml(pmName).trim()
                                    val cleanDesc = stripHtml(pmDesc).trim()

                                    if (coordsPair == null) {
                                        // Check if description contains a Google Maps URL or lat,lng fallback
                                        val fallbackParsed = parseSingleInput("$cleanDesc $cleanName")
                                        if (!fallbackParsed.isValid) {
                                            skipped++
                                        } else {
                                            val site = buildKmlSite(
                                                index = index++,
                                                now = now,
                                                cleanName = cleanName,
                                                cleanDesc = cleanDesc,
                                                folderContext = folderContext,
                                                extendedData = extendedData,
                                                lat = fallbackParsed.latitude,
                                                lng = fallbackParsed.longitude,
                                                mapsUrl = fallbackParsed.mapsUrl,
                                                defaultOperator = defaultOperator,
                                                strictOperator = strictOperator
                                            )
                                            sites.add(site)
                                        }
                                    } else {
                                        val site = buildKmlSite(
                                            index = index++,
                                            now = now,
                                            cleanName = cleanName,
                                            cleanDesc = cleanDesc,
                                            folderContext = folderContext,
                                            extendedData = extendedData,
                                            lat = coordsPair.first,
                                            lng = coordsPair.second,
                                            mapsUrl = "",
                                            defaultOperator = defaultOperator,
                                            strictOperator = strictOperator
                                        )
                                        sites.add(site)
                                    }
                                    inPlacemark = false
                                }
                            }
                            "folder" -> {
                                if (folderNames.isNotEmpty()) folderNames.removeLast()
                                inFolder = folderNames.isNotEmpty()
                                waitingForFolderName = false
                            }
                            "data", "simpledata" -> {
                                currentDataKey = ""
                            }
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Exception) {
            return BulkImportResult(sites, skipped + if (sites.isEmpty()) 1 else 0)
        }

        return BulkImportResult(sites, skipped)
    }

    private fun parseKmlCoordinateToken(raw: String): Pair<Double, Double>? {
        val cleaned = normalizeDigits(raw).trim()
        if (cleaned.isEmpty()) return null
        val firstTuple = cleaned.split(whitespaceSplitRegex, limit = 2).firstOrNull() ?: return null
        val parts = firstTuple.split(",")
        if (parts.size < 2) return null
        // KML order is strictly longitude,latitude[,altitude]
        val lng = parts[0].trim().toDoubleOrNull() ?: return null
        val lat = parts[1].trim().toDoubleOrNull() ?: return null
        return if (isValidCoordPair(lat, lng)) lat to lng else null
    }

    private fun buildKmlSite(
        index: Int,
        now: Long,
        cleanName: String,
        cleanDesc: String,
        folderContext: String,
        extendedData: Map<String, String>,
        lat: Double?,
        lng: Double?,
        mapsUrl: String,
        defaultOperator: TelecomOperator,
        strictOperator: Boolean
    ): TelecomSiteEntity {
        val extCode = extendedData.firstValue("site_code", "sitecode", "site_id", "siteid", "code", "id")
        val extOp = extendedData.firstValue("operator", "network", "carrier", "company", "الشبكة")
        val extStatus = extendedData.firstValue("status", "site_status", "الحالة")
        val extGov = extendedData.firstValue("governorate", "gov", "city", "المحافظة")
        val extArea = extendedData.firstValue("area", "region", "district", "address", "المنطقة", "العنوان")
        val extGuardName = extendedData.firstValue("guard_name", "guard", "الغفير", "الحارس", "حارس")
        val extGuardPhone = extendedData.firstValue("guard_phone", "phone", "mobile", "رقم الغفير", "رقم الحارس")
        val extRetentionName = extendedData.firstValue("retention_name", "retention", "negotiator", "الريتنشن", "ريتنشن", "المفاوض")
        val extRetentionPhone = extendedData.firstValue("retention_phone", "negotiator_phone", "رقم الريتنشن", "رقم المفاوض")
        val extSocName = extendedData.firstValue("soc_name", "soc", "السوك", "سوك")
        val extSocPhone = extendedData.firstValue("soc_phone", "رقم السوك")
        val extPowerSource = extendedData.firstValue("power_source", "power", "التغذية", "مصدر التغذية", "مصدر الطاقة")
        val extMeterNumber = extendedData.firstValue("meter_number", "meter", "العداد", "رقم العداد")
        val extLockCode = extendedData.firstValue("lock_code", "lock", "كود القفل")
        val extEmergency = extendedData.firstValue("emergency_notes", "emergency", "طوارئ", "ملاحظات الطوارئ")
        val extNotes = extendedData.firstValue("notes", "note", "comment", "ملاحظات")

        val operator = if (strictOperator) {
            defaultOperator
        } else {
            TelecomOperator.detectFromText("$extOp $cleanName $cleanDesc $folderContext") ?: defaultOperator
        }

        val code = extCode.ifBlank { extractSiteCode("$cleanName $cleanDesc", "") }
        val gov = extGov.ifBlank {
            EGYPT_GOVERNORATES.firstOrNull { g ->
                folderContext.contains(g) || cleanDesc.contains(g) || cleanName.contains(g)
            }.orEmpty()
        }
        val notesCombined = listOf(extNotes, cleanDesc)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" | ")
            .take(300)

        return TelecomSiteEntity(
            siteCode = code,
            name = cleanName.ifBlank { code.ifBlank { "موقع ${operator.arabicName} ${index + 1}" } }.take(120),
            operator = operator.id,
            siteType = SiteType.TOWER.id,
            siteStatus = SiteStatus.fromId(extStatus).id,
            governorate = gov,
            area = extArea,
            latitude = lat,
            longitude = lng,
            mapsUrl = mapsUrl,
            guardName = extGuardName,
            guardPhone = extGuardPhone,
            retentionName = extRetentionName,
            retentionPhone = extRetentionPhone,
            socName = extSocName,
            socPhone = extSocPhone,
            powerSource = extPowerSource,
            meterNumber = extMeterNumber,
            lockCode = extLockCode,
            emergencyNotes = extEmergency,
            notes = notesCombined,
            createdAt = now + index,
            updatedAt = now + index
        )
    }

    private fun Map<String, String>.firstValue(vararg keys: String): String {
        for (k in keys) {
            val v = this[k]?.trim().orEmpty()
            if (v.isNotEmpty()) return v
        }
        return ""
    }

    private fun parseDelimitedOrFreeText(
        rawText: String,
        defaultOperator: TelecomOperator,
        strictOperator: Boolean = false
    ): BulkImportResult {
        val now = System.currentTimeMillis()
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val sites = mutableListOf<TelecomSiteEntity>()
        var skipped = 0

        for ((index, line) in lines.withIndex()) {
            val lowerLine = line.lowercase()
            if (index == 0 && (lowerLine.contains("latitude") || lowerLine.contains("site_code") || lowerLine.contains("خط العرض"))) {
                continue
            }
            val parsed = parseSingleInput(line)
            if (!parsed.isValid) {
                skipped++
                continue
            }
            val delimiter = when {
                line.contains('\t') -> '\t'
                line.contains(';') -> ';'
                line.contains(',') -> ','
                else -> null
            }
            val fields = delimiter?.let { d -> splitCsvLine(normalizeDigits(line), d) }.orEmpty()
            val op = if (strictOperator) defaultOperator else (parsed.detectedOperator ?: defaultOperator)

            var code = parsed.suggestedCode
            var name = ""
            var governorate = ""
            var area = ""
            var notes = ""

            for (field in fields) {
                val f = field.trim()
                if (f.isEmpty()) continue
                if (urlRegex.containsMatchIn(f)) continue
                if (f.toDoubleOrNull() != null && (f.contains('.') || f.length > 6)) continue
                if (TelecomOperator.detectFromText(f) != null && f.length <= 15) continue
                when {
                    code.isEmpty() && siteCodeRegex.matches(f) -> code = f.uppercase(Locale.US)
                    name.isEmpty() -> name = f
                    governorate.isEmpty() && EGYPT_GOVERNORATES.any { f.contains(it) } -> governorate = f
                    area.isEmpty() -> area = f
                    notes.isEmpty() -> notes = f
                }
            }

            if (name.isBlank()) {
                name = parsed.suggestedName
                    .ifBlank { code }
                    .ifBlank { "موقع ${op.arabicName} ${index + 1}" }
            }

            sites.add(
                TelecomSiteEntity(
                    siteCode = code,
                    name = name.take(100),
                    operator = op.id,
                    siteType = SiteType.TOWER.id,
                    governorate = governorate,
                    area = area,
                    latitude = parsed.latitude,
                    longitude = parsed.longitude,
                    mapsUrl = parsed.mapsUrl,
                    notes = notes.take(250),
                    createdAt = now + index,
                    updatedAt = now + index
                )
            )
        }
        return BulkImportResult(sites, skipped)
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        result.add(current.toString().trim())
        return result
    }

    private fun stripHtml(value: String): String {
        if (!value.contains('<') && !value.contains("  ")) return value.trim()
        return value.replace(htmlTagRegex, " ").replace(whitespaceSplitRegex, " ").trim()
    }

    fun exportToJson(sites: List<TelecomSiteEntity>): String {
        val array = JSONArray()
        for (site in sites) {
            val obj = JSONObject()
            obj.put("siteCode", site.siteCode)
            obj.put("name", site.name)
            obj.put("operator", site.operator)
            obj.put("siteType", site.siteType)
            obj.put("siteStatus", site.siteStatus)
            obj.put("governorate", site.governorate)
            obj.put("area", site.area)
            if (site.latitude != null) obj.put("latitude", site.latitude)
            if (site.longitude != null) obj.put("longitude", site.longitude)
            obj.put("mapsUrl", site.mapsUrl)
            obj.put("guardName", site.guardName)
            obj.put("guardPhone", site.guardPhone)
            obj.put("retentionName", site.retentionName)
            obj.put("retentionPhone", site.retentionPhone)
            obj.put("socName", site.socName)
            obj.put("socPhone", site.socPhone)
            obj.put("keyLocation", site.keyLocation)
            obj.put("accessHours", site.accessHours)
            obj.put("accessWarning", site.accessWarning)
            obj.put("powerSource", site.powerSource)
            obj.put("meterNumber", site.meterNumber)
            obj.put("lockCode", site.lockCode)
            obj.put("emergencyNotes", site.emergencyNotes)
            obj.put("notes", site.notes)
            obj.put("isFavorite", site.isFavorite)
            array.put(obj)
        }
        return array.toString(2)
    }

    fun exportToCsv(sites: List<TelecomSiteEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("site_code,name,operator,status,site_type,governorate,area,latitude,longitude,maps_url,retention_name,retention_phone,guard_name,guard_phone,soc_name,soc_phone,power_source,meter_number,lock_code,emergency_notes,key_location,access_hours,access_warning,notes")
        for (s in sites) {
            val row = listOf(
                s.siteCode,
                s.name,
                s.operatorEnum.arabicName,
                s.statusEnum.arabicLabel,
                s.siteTypeEnum.arabicLabel,
                s.governorate,
                s.area,
                s.latitude?.let { String.format(Locale.US, "%.6f", it) }.orEmpty(),
                s.longitude?.let { String.format(Locale.US, "%.6f", it) }.orEmpty(),
                s.mapsUrl,
                s.retentionName,
                s.retentionPhone,
                s.guardName,
                s.guardPhone,
                s.socName,
                s.socPhone,
                s.powerSource,
                s.meterNumber,
                s.lockCode,
                s.emergencyNotes,
                s.keyLocation,
                s.accessHours,
                s.accessWarning,
                s.notes
            ).joinToString(",") { escapeCsv(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    /**
     * Generates color-coded Google Earth KML 2.2 grouped into <Folder>s per operator.
     * KML colors use aabbggrr hex order.
     */
    fun exportToKml(sites: List<TelecomSiteEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<kml xmlns="http://www.opengis.net/kml/2.2">""")
        sb.appendLine("  <Document>")
        sb.appendLine("    <name>مواقع الشبكات - اتصالات وفودافون وأورنج ووي</name>")
        sb.appendLine("    <Style id=\"etisalatStyle\"><IconStyle><color>ff59a800</color><scale>1.1</scale><Icon><href>http://maps.google.com/mapfiles/kml/paddle/grn-blank.png</href></Icon></IconStyle></Style>")
        sb.appendLine("    <Style id=\"vodafoneStyle\"><IconStyle><color>ff0000e6</color><scale>1.1</scale><Icon><href>http://maps.google.com/mapfiles/kml/paddle/red-blank.png</href></Icon></IconStyle></Style>")
        sb.appendLine("    <Style id=\"orangeStyle\"><IconStyle><color>ff0079ff</color><scale>1.1</scale><Icon><href>http://maps.google.com/mapfiles/kml/paddle/orange-blank.png</href></Icon></IconStyle></Style>")
        sb.appendLine("    <Style id=\"weStyle\"><IconStyle><color>ff912d5c</color><scale>1.1</scale><Icon><href>http://maps.google.com/mapfiles/kml/paddle/purple-blank.png</href></Icon></IconStyle></Style>")

        for (operator in TelecomOperator.entries) {
            val opSites = sites.filter { it.operatorEnum == operator && it.hasCoordinates }
            if (opSites.isEmpty()) continue
            val styleId = when (operator) {
                TelecomOperator.ETISALAT -> "#etisalatStyle"
                TelecomOperator.VODAFONE -> "#vodafoneStyle"
                TelecomOperator.ORANGE -> "#orangeStyle"
                TelecomOperator.WE -> "#weStyle"
            }
            sb.appendLine("    <Folder>")
            sb.appendLine("      <name>${xmlEscape(operator.arabicName)} (${opSites.size})</name>")
            for (site in opSites) {
                val title = if (site.siteCode.isNotBlank()) "${site.siteCode} - ${site.name}" else site.name
                val desc = buildString {
                    appendLine("الشبكة: ${operator.arabicName}")
                    appendLine("الحالة: ${site.statusEnum.arabicLabel}")
                    if (site.governorate.isNotBlank()) appendLine("المحافظة: ${site.governorate}")
                    if (site.area.isNotBlank()) appendLine("المنطقة: ${site.area}")
                    if (site.retentionName.isNotBlank() || site.retentionPhone.isNotBlank()) {
                        appendLine("الريتنشن / المفاوض: ${site.retentionName} ${site.retentionPhone}".trim())
                    }
                    if (operator == TelecomOperator.ETISALAT) {
                        if (site.guardName.isNotBlank() || site.guardPhone.isNotBlank()) {
                            appendLine("الحارس: ${site.guardName} ${site.guardPhone}".trim())
                        }
                    } else if (site.socName.isNotBlank() || site.socPhone.isNotBlank()) {
                        appendLine("السوك (SOC): ${site.socName} ${site.socPhone}".trim())
                    }
                    if (site.powerSource.isNotBlank()) appendLine("التغذية: ${site.powerSource}")
                    if (site.meterNumber.isNotBlank()) appendLine("العداد: ${site.meterNumber}")
                    if (site.lockCode.isNotBlank()) appendLine("كود القفل: ${site.lockCode}")
                    if (site.keyLocation.isNotBlank()) appendLine("المفتاح: ${site.keyLocation}")
                    if (site.emergencyNotes.isNotBlank()) appendLine("طوارئ: ${site.emergencyNotes}")
                    if (site.accessWarning.isNotBlank()) appendLine("تنبيه: ${site.accessWarning}")
                    if (site.notes.isNotBlank()) appendLine("ملاحظات: ${site.notes}")
                }.trim()

                sb.appendLine("      <Placemark>")
                sb.appendLine("        <name>${xmlEscape(title)}</name>")
                sb.appendLine("        <styleUrl>$styleId</styleUrl>")
                sb.appendLine("        <description>${xmlEscape(desc)}</description>")
                sb.appendLine("        <ExtendedData>")
                sb.appendLine("          <Data name=\"site_code\"><value>${xmlEscape(site.siteCode)}</value></Data>")
                sb.appendLine("          <Data name=\"operator\"><value>${xmlEscape(operator.id)}</value></Data>")
                sb.appendLine("          <Data name=\"status\"><value>${xmlEscape(site.siteStatus)}</value></Data>")
                sb.appendLine("          <Data name=\"governorate\"><value>${xmlEscape(site.governorate)}</value></Data>")
                sb.appendLine("          <Data name=\"area\"><value>${xmlEscape(site.area)}</value></Data>")
                if (site.retentionName.isNotBlank()) {
                    sb.appendLine("          <Data name=\"retention_name\"><value>${xmlEscape(site.retentionName)}</value></Data>")
                }
                if (site.retentionPhone.isNotBlank()) {
                    sb.appendLine("          <Data name=\"retention_phone\"><value>${xmlEscape(site.retentionPhone)}</value></Data>")
                }
                if (site.guardName.isNotBlank()) {
                    sb.appendLine("          <Data name=\"guard_name\"><value>${xmlEscape(site.guardName)}</value></Data>")
                }
                if (site.guardPhone.isNotBlank()) {
                    sb.appendLine("          <Data name=\"guard_phone\"><value>${xmlEscape(site.guardPhone)}</value></Data>")
                }
                if (site.socName.isNotBlank()) {
                    sb.appendLine("          <Data name=\"soc_name\"><value>${xmlEscape(site.socName)}</value></Data>")
                }
                if (site.socPhone.isNotBlank()) {
                    sb.appendLine("          <Data name=\"soc_phone\"><value>${xmlEscape(site.socPhone)}</value></Data>")
                }
                if (site.powerSource.isNotBlank()) {
                    sb.appendLine("          <Data name=\"power_source\"><value>${xmlEscape(site.powerSource)}</value></Data>")
                }
                if (site.meterNumber.isNotBlank()) {
                    sb.appendLine("          <Data name=\"meter_number\"><value>${xmlEscape(site.meterNumber)}</value></Data>")
                }
                if (site.lockCode.isNotBlank()) {
                    sb.appendLine("          <Data name=\"lock_code\"><value>${xmlEscape(site.lockCode)}</value></Data>")
                }
                if (site.emergencyNotes.isNotBlank()) {
                    sb.appendLine("          <Data name=\"emergency_notes\"><value>${xmlEscape(site.emergencyNotes)}</value></Data>")
                }
                sb.appendLine("        </ExtendedData>")
                sb.appendLine("        <Point>")
                sb.appendLine(
                    String.format(
                        Locale.US,
                        "          <coordinates>%.6f,%.6f,0</coordinates>",
                        site.longitude,
                        site.latitude
                    )
                )
                sb.appendLine("        </Point>")
                sb.appendLine("      </Placemark>")
            }
            sb.appendLine("    </Folder>")
        }

        sb.appendLine("  </Document>")
        sb.appendLine("</kml>")
        return sb.toString()
    }

    private fun xmlEscape(value: String): String =
        value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
