package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.TelecomSiteEntity
import com.example.data.VisitLogEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupRestoreResult(
    val restoredSites: Int,
    val restoredVisits: Int,
    val restoredPhotos: Int
)

/**
 * Full offline backup archive (.zip) containing:
 *  - backup.json (all telecom sites + visit logs + photo filenames)
 *  - photos/<filename> (every existing local site photo)
 */
object BackupManager {

    private const val BACKUP_JSON_ENTRY = "backup.json"
    private const val PHOTOS_ENTRY_PREFIX = "photos/"
    private const val PHOTOS_DIR = "site_photos"

    suspend fun exportFullBackupZip(
        context: Context,
        uri: Uri,
        sites: List<TelecomSiteEntity>,
        visits: List<VisitLogEntity>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val photoFiles = mutableMapOf<String, File>()
            val sitesArray = JSONArray()

            for (site in sites) {
                val obj = JSONObject()
                obj.put("id", site.id)
                obj.put("siteCode", site.siteCode)
                obj.put("name", site.name)
                obj.put("operator", site.operator)
                obj.put("siteType", site.siteType)
                obj.put("governorate", site.governorate)
                obj.put("area", site.area)
                if (site.latitude != null) obj.put("latitude", site.latitude)
                if (site.longitude != null) obj.put("longitude", site.longitude)
                obj.put("mapsUrl", site.mapsUrl)
                obj.put("notes", site.notes)
                obj.put("isFavorite", site.isFavorite)
                obj.put("lastOpenedAt", site.lastOpenedAt)
                obj.put("createdAt", site.createdAt)
                obj.put("updatedAt", site.updatedAt)
                obj.put("guardName", site.guardName)
                obj.put("guardPhone", site.guardPhone)
                obj.put("retentionName", site.retentionName)
                obj.put("retentionPhone", site.retentionPhone)
                obj.put("socName", site.socName)
                obj.put("socPhone", site.socPhone)
                obj.put("keyLocation", site.keyLocation)
                obj.put("accessHours", site.accessHours)
                obj.put("accessWarning", site.accessWarning)
                obj.put("siteStatus", site.siteStatus)
                obj.put("inTodayRoute", site.inTodayRoute)
                obj.put("routeOrder", site.routeOrder)
                obj.put("visitedToday", site.visitedToday)
                obj.put("lastVisitedAt", site.lastVisitedAt)
                obj.put("powerSource", site.powerSource)
                obj.put("meterNumber", site.meterNumber)
                obj.put("lockCode", site.lockCode)
                obj.put("emergencyNotes", site.emergencyNotes)

                val photoNamesArray = JSONArray()
                site.photoList.forEach { path ->
                    val file = File(path)
                    if (file.exists() && file.isFile) {
                        photoFiles[file.name] = file
                        photoNamesArray.put(file.name)
                    }
                }
                obj.put("photoFiles", photoNamesArray)
                sitesArray.put(obj)
            }

            val visitsArray = JSONArray()
            for (v in visits) {
                visitsArray.put(
                    JSONObject().apply {
                        put("siteId", v.siteId)
                        put("visitedAt", v.visitedAt)
                        put("summary", v.summary)
                        put("statusAfter", v.statusAfter)
                    }
                )
            }

            val root = JSONObject().apply {
                put("backupVersion", 4)
                put("exportedAt", System.currentTimeMillis())
                put("sites", sitesArray)
                put("visits", visitsArray)
            }

            val outStream = context.contentResolver.openOutputStream(uri)
                ?: error("Unable to open backup destination")
            ZipOutputStream(outStream.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(BACKUP_JSON_ENTRY))
                zip.write(root.toString(2).toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                for ((name, file) in photoFiles) {
                    zip.putNextEntry(ZipEntry("$PHOTOS_ENTRY_PREFIX$name"))
                    file.inputStream().use { input -> input.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            photoFiles.size
        }
    }

    suspend fun readFullBackupZip(
        context: Context,
        uri: Uri
    ): Result<Triple<List<TelecomSiteEntity>, List<VisitLogEntity>, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val photosDir = File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }
            var jsonContent: String? = null
            val restoredPhotoMap = mutableMapOf<String, String>()

            val inputStream = context.contentResolver.openInputStream(uri)
                ?: error("Unable to open backup file")

            ZipInputStream(inputStream.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val safeName = entry.name.replace('\\', '/')
                        when {
                            safeName == BACKUP_JSON_ENTRY || safeName.endsWith("/$BACKUP_JSON_ENTRY") -> {
                                jsonContent = zip.readBytes().toString(Charsets.UTF_8)
                            }
                            safeName.startsWith(PHOTOS_ENTRY_PREFIX) -> {
                                val fileName = File(safeName).name
                                // Guard against zip-slip paths
                                if (fileName.isNotBlank() && !fileName.contains("..")) {
                                    val dest = File(photosDir, fileName)
                                    FileOutputStream(dest).use { out -> zip.copyTo(out) }
                                    restoredPhotoMap[fileName] = dest.absolutePath
                                }
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            val rawJson = jsonContent ?: error("ملف النسخة الاحتياطية لا يحتوي على backup.json")
            val root = JSONObject(rawJson)
            val sitesArr = root.optJSONArray("sites") ?: JSONArray()
            val visitsArr = root.optJSONArray("visits") ?: JSONArray()

            val sites = mutableListOf<TelecomSiteEntity>()
            for (i in 0 until sitesArr.length()) {
                val obj = sitesArr.optJSONObject(i) ?: continue
                val photos = buildList {
                    val arr = obj.optJSONArray("photoFiles")
                    if (arr != null) {
                        for (j in 0 until arr.length()) {
                            val fname = arr.optString(j).trim()
                            val path = restoredPhotoMap[fname]
                                ?: File(photosDir, fname).takeIf { it.exists() }?.absolutePath
                            if (!path.isNullOrBlank()) add(path)
                        }
                    }
                }.joinToString("\n")

                val lat = obj.optDouble("latitude", Double.NaN).takeIf { !it.isNaN() }
                val lng = obj.optDouble("longitude", Double.NaN).takeIf { !it.isNaN() }

                sites.add(
                    TelecomSiteEntity(
                        id = obj.optLong("id", 0L),
                        siteCode = obj.optString("siteCode"),
                        name = obj.optString("name"),
                        operator = obj.optString("operator"),
                        siteType = obj.optString("siteType"),
                        governorate = obj.optString("governorate"),
                        area = obj.optString("area"),
                        latitude = lat,
                        longitude = lng,
                        mapsUrl = obj.optString("mapsUrl"),
                        notes = obj.optString("notes"),
                        isFavorite = obj.optBoolean("isFavorite", false),
                        lastOpenedAt = obj.optLong("lastOpenedAt", 0L),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        guardName = obj.optString("guardName"),
                        guardPhone = obj.optString("guardPhone"),
                        retentionName = obj.optString("retentionName"),
                        retentionPhone = obj.optString("retentionPhone"),
                        socName = obj.optString("socName"),
                        socPhone = obj.optString("socPhone"),
                        keyLocation = obj.optString("keyLocation"),
                        accessHours = obj.optString("accessHours"),
                        accessWarning = obj.optString("accessWarning"),
                        siteStatus = obj.optString("siteStatus", "ACTIVE"),
                        inTodayRoute = obj.optBoolean("inTodayRoute", false),
                        routeOrder = obj.optInt("routeOrder", 0),
                        visitedToday = obj.optBoolean("visitedToday", false),
                        lastVisitedAt = obj.optLong("lastVisitedAt", 0L),
                        photoPaths = photos,
                        powerSource = obj.optString("powerSource"),
                        meterNumber = obj.optString("meterNumber"),
                        lockCode = obj.optString("lockCode"),
                        emergencyNotes = obj.optString("emergencyNotes")
                    )
                )
            }

            val visits = mutableListOf<VisitLogEntity>()
            for (i in 0 until visitsArr.length()) {
                val obj = visitsArr.optJSONObject(i) ?: continue
                val siteId = obj.optLong("siteId", 0L)
                if (siteId > 0L) {
                    visits.add(
                        VisitLogEntity(
                            siteId = siteId,
                            visitedAt = obj.optLong("visitedAt", System.currentTimeMillis()),
                            summary = obj.optString("summary"),
                            statusAfter = obj.optString("statusAfter", "ACTIVE")
                        )
                    )
                }
            }

            Triple(sites, visits, restoredPhotoMap.size)
        }
    }
}
