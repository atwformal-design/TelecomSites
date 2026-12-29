package com.example.util

/**
 * Single-pass Arabic/English/digit normalizer shared by Room search indexes
 * and query execution so searches stay instant without per-row allocations.
 */
object SearchNormalizer {

    fun normalize(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        var lastWasSpace = true
        for (i in raw.indices) {
            val ch = raw[i].lowercaseChar()
            val mapped = when (ch) {
                // Strip Arabic diacritics & tatweel
                in '\u064B'..'\u065F', '\u0670', '\u0640' -> continue
                // Normalize Arabic letter variants
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ة' -> 'ه'
                'ى', 'ئ' -> 'ي'
                'ؤ' -> 'و'
                // Normalize Arabic-Indic & Persian digits to ASCII digits
                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                else -> ch
            }
            if (mapped.isWhitespace()) {
                if (!lastWasSpace) {
                    sb.append(' ')
                    lastWasSpace = true
                }
            } else {
                sb.append(mapped)
                lastWasSpace = false
            }
        }
        return sb.toString().trim()
    }

    fun tokenize(query: String): List<String> {
        val norm = normalize(query)
        if (norm.isEmpty()) return emptyList()
        return norm.split(' ')
    }

    /**
     * Builds a safe SQLite FTS4 MATCH prefix query ("tok1* tok2*") when every token
     * is alphanumeric/Arabic with length >= 2 and not an FTS reserved keyword.
     * Returns null when caller should use LIKE fallback.
     */
    fun buildFtsMatchQuery(tokens: List<String>): String? {
        if (tokens.isEmpty()) return null
        val sb = StringBuilder(tokens.size * 10)
        for (token in tokens) {
            if (token.length < 2) return null
            if (token == "and" || token == "or" || token == "not" || token == "near") return null
            for (i in token.indices) {
                if (!token[i].isLetterOrDigit()) return null
            }
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(token).append('*')
        }
        return sb.toString()
    }

    /**
     * Builds the pre-normalized SQLite search index strictly from site code,
     * site name, address (governorate + area), and description/notes.
     */
    fun buildSiteSearchIndex(
        siteCode: String,
        name: String,
        governorate: String,
        area: String,
        notes: String
    ): String {
        val parts = StringBuilder(
            siteCode.length + name.length + governorate.length + area.length + notes.length + 8
        )
        if (siteCode.isNotBlank()) parts.append(siteCode).append(' ')
        if (name.isNotBlank()) parts.append(name).append(' ')
        if (governorate.isNotBlank()) parts.append(governorate).append(' ')
        if (area.isNotBlank()) parts.append(area).append(' ')
        if (notes.isNotBlank()) parts.append(notes)
        return normalize(parts.toString())
    }

    fun buildLinkSearchIndex(
        linkId: String,
        siteACode: String,
        siteAName: String,
        siteBCode: String,
        siteBName: String,
        frequencyBand: String,
        vendor: String,
        capacity: String,
        notes: String
    ): String {
        val combined = buildString(128) {
            if (linkId.isNotBlank()) append(linkId).append(' ')
            if (siteACode.isNotBlank()) append(siteACode).append(' ')
            if (siteAName.isNotBlank()) append(siteAName).append(' ')
            if (siteBCode.isNotBlank()) append(siteBCode).append(' ')
            if (siteBName.isNotBlank()) append(siteBName).append(' ')
            if (frequencyBand.isNotBlank()) append(frequencyBand).append(' ')
            if (vendor.isNotBlank()) append(vendor).append(' ')
            if (capacity.isNotBlank()) append(capacity).append(' ')
            if (notes.isNotBlank()) append(notes)
        }
        return normalize(combined)
    }

    /** Escapes SQLite LIKE wildcards when binding with ESCAPE '\'. */
    fun escapeLikeToken(token: String): String {
        if (!token.contains('\\') && !token.contains('%') && !token.contains('_')) return token
        return buildString(token.length + 4) {
            for (ch in token) {
                if (ch == '\\' || ch == '%' || ch == '_') append('\\')
                append(ch)
            }
        }
    }
}
