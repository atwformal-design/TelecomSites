package com.example.data

import android.content.Context
import androidx.sqlite.db.SimpleSQLiteQuery
import com.example.util.SearchNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.Locale

class OfficesRepository(
    private val dao: OfficeContactDao,
    private val appContext: Context
) {
    fun observeContactsByCategory(category: String): Flow<List<OfficeContactEntity>> =
        dao.observeContactsByCategory(category)

    fun observeFilteredContacts(
        category: String?,
        searchQuery: String
    ): Flow<List<OfficeContactEntity>> {
        val tokens = SearchNormalizer.tokenize(searchQuery)
        val whereParts = mutableListOf<String>()
        val args = mutableListOf<Any>()

        if (!category.isNullOrBlank()) {
            whereParts.add("category = ?")
            args.add(category)
        }

        for (token in tokens) {
            whereParts.add("searchIndex LIKE ? ESCAPE '\\'")
            args.add("%${SearchNormalizer.escapeLikeToken(token)}%")
        }

        val whereSql = if (whereParts.isNotEmpty()) {
            " WHERE " + whereParts.joinToString(" AND ")
        } else ""

        val sql = "SELECT * FROM office_contacts$whereSql ORDER BY isUserCreated DESC, category ASC, name COLLATE NOCASE ASC"
        return dao.observeContactsRaw(SimpleSQLiteQuery(sql, args.toTypedArray()))
    }

    suspend fun saveContact(contact: OfficeContactEntity): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val indexed = contact.copy(
            searchIndex = contact.buildSearchIndex(),
            createdAt = if (contact.id == 0L) now else contact.createdAt,
            updatedAt = now
        )
        if (indexed.id == 0L) {
            dao.insertContact(indexed)
        } else {
            dao.updateContact(indexed)
            indexed.id
        }
    }

    suspend fun deleteContact(contact: OfficeContactEntity) = withContext(Dispatchers.IO) {
        dao.deleteContact(contact)
    }

    suspend fun seedFromBundledAssetIfNeeded() = withContext(Dispatchers.IO) {
        val existing = dao.getAllSnapshot()
        if (existing.isNotEmpty()) return@withContext

        val assetContent = runCatching {
            appContext.assets.open("offices_directory.json").bufferedReader().use { it.readText() }
        }.getOrNull() ?: return@withContext

        val parsed = parseOfficesFromJson(assetContent)
        if (parsed.isNotEmpty()) {
            dao.insertContacts(parsed)
        }
    }

    fun parseOfficesFromJson(raw: String): List<OfficeContactEntity> {
        val clean = raw.trim().removePrefix("\uFEFF")
        if (!clean.startsWith("[")) return emptyList()
        return runCatching {
            val array = JSONArray(clean)
            val list = mutableListOf<OfficeContactEntity>()
            val now = System.currentTimeMillis()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val contact = OfficeContactEntity(
                    category = obj.optString("category", OfficeCategory.OFFICES.id).uppercase(Locale.US),
                    name = obj.optString("name").trim(),
                    role = obj.optString("role").trim(),
                    governorateOrRegion = obj.optString("governorateOrRegion").ifBlank { obj.optString("region") }.trim(),
                    managerName = obj.optString("managerName").ifBlank { obj.optString("manager") }.trim(),
                    phone = obj.optString("phone").trim(),
                    secondaryPhone = obj.optString("secondaryPhone").trim(),
                    shiftWindow = obj.optString("shiftWindow").ifBlank { obj.optString("shift") }.trim(),
                    escalationTier = obj.optString("escalationTier").ifBlank { obj.optString("tier") }.trim(),
                    locationUrlOrCoords = obj.optString("locationUrlOrCoords").ifBlank { obj.optString("location") }.trim(),
                    latitude = obj.optDouble("latitude", Double.NaN).takeIf { !it.isNaN() },
                    longitude = obj.optDouble("longitude", Double.NaN).takeIf { !it.isNaN() },
                    address = obj.optString("address").trim(),
                    notes = obj.optString("notes").trim(),
                    isUserCreated = false,
                    createdAt = now,
                    updatedAt = now
                )
                list.add(contact.copy(searchIndex = contact.buildSearchIndex()))
            }
            list
        }.getOrDefault(emptyList())
    }

    suspend fun bulkImportFrontFilterText(rawText: String): Int = withContext(Dispatchers.IO) {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return@withContext 0

        val now = System.currentTimeMillis()
        val toInsert = mutableListOf<OfficeContactEntity>()

        for (line in lines) {
            val parts = line.split(Regex("""[|,\-\t;]+""")).map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.isEmpty()) continue

            val name = parts.getOrNull(0) ?: "عنصر فرونت فيلتر"
            var phone = ""
            var region = ""
            var role = ""
            var shift = ""

            for (part in parts.drop(1)) {
                val digits = part.filter { it.isDigit() || it == '+' }
                if (digits.length >= 8 && phone.isEmpty()) {
                    phone = part
                } else if (part.contains("شيفت", ignoreCase = true) || part.contains("صباحي", ignoreCase = true) || part.contains("مسائي", ignoreCase = true) || part.contains("ليلي", ignoreCase = true)) {
                    shift = part
                } else if (role.isEmpty()) {
                    role = part
                } else if (region.isEmpty()) {
                    region = part
                }
            }

            val contact = OfficeContactEntity(
                category = OfficeCategory.FRONT_FILTER.id,
                name = name,
                role = role.ifBlank { "فرونت فيلتر" },
                governorateOrRegion = region,
                phone = phone,
                shiftWindow = shift,
                notes = "تمت الإضافة من القائمة السريعة",
                isUserCreated = true,
                createdAt = now,
                updatedAt = now
            )
            toInsert.add(contact.copy(searchIndex = contact.buildSearchIndex()))
        }

        if (toInsert.isNotEmpty()) {
            dao.insertContacts(toInsert)
        }
        toInsert.size
    }
}
