package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.EtisalatContainerDark
import com.example.ui.theme.EtisalatContainerLight
import com.example.ui.theme.EtisalatGreen
import com.example.ui.theme.EtisalatOnContainerDark
import com.example.ui.theme.OrangeContainerDark
import com.example.ui.theme.OrangeContainerLight
import com.example.ui.theme.OrangeElectric
import com.example.ui.theme.OrangeOnContainerDark
import com.example.ui.theme.VodafoneContainerDark
import com.example.ui.theme.VodafoneContainerLight
import com.example.ui.theme.VodafoneOnContainerDark
import com.example.ui.theme.VodafoneRed
import com.example.ui.theme.WeContainerDark
import com.example.ui.theme.WeContainerLight
import com.example.ui.theme.WeOnContainerDark
import com.example.ui.theme.WePurple

enum class TelecomOperator(
    val id: String,
    val arabicName: String,
    val englishName: String,
    val shortBadge: String,
    val searchQuery: String,
    val brandColor: Color,
    val containerLight: Color,
    val containerDark: Color,
    val onContainerLight: Color,
    val onContainerDark: Color
) {
    ETISALAT(
        id = "ETISALAT",
        arabicName = "اتصالات",
        englishName = "Etisalat",
        shortBadge = "e&",
        searchQuery = "اتصالات مصر",
        brandColor = EtisalatGreen,
        containerLight = EtisalatContainerLight,
        containerDark = EtisalatContainerDark,
        onContainerLight = Color(0xFF006D3A),
        onContainerDark = EtisalatOnContainerDark
    ),
    VODAFONE(
        id = "VODAFONE",
        arabicName = "فودافون",
        englishName = "Vodafone",
        shortBadge = "VF",
        searchQuery = "فودافون مصر",
        brandColor = VodafoneRed,
        containerLight = VodafoneContainerLight,
        containerDark = VodafoneContainerDark,
        onContainerLight = Color(0xFFA80000),
        onContainerDark = VodafoneOnContainerDark
    ),
    ORANGE(
        id = "ORANGE",
        arabicName = "أورنج",
        englishName = "Orange",
        shortBadge = "OR",
        searchQuery = "اورنج مصر",
        brandColor = OrangeElectric,
        containerLight = OrangeContainerLight,
        containerDark = OrangeContainerDark,
        onContainerLight = Color(0xFFAD4F00),
        onContainerDark = OrangeOnContainerDark
    ),
    WE(
        id = "WE",
        arabicName = "وي",
        englishName = "WE",
        shortBadge = "WE",
        searchQuery = "وي المصرية للاتصالات",
        brandColor = WePurple,
        containerLight = WeContainerLight,
        containerDark = WeContainerDark,
        onContainerLight = Color(0xFF431C72),
        onContainerDark = WeOnContainerDark
    );

    fun displayName(isEnglish: Boolean): String = if (isEnglish) englishName else arabicName

    companion object {
        private val weArabicTokenRegex = Regex("""(?:^|[\s,;\-|()/\[\]])(?:وي|وى)(?:$|[\s,;\-|()/\[\]])""")
        private val weCodeTokenRegex = Regex("""\b(?:we|te)[\s_-]*\d+\b|\bwe\b""")

        fun fromId(value: String?): TelecomOperator {
            val normalized = value?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.id == normalized }
                ?: detectFromText(value.orEmpty())
                ?: ETISALAT
        }

        fun detectFromText(text: String): TelecomOperator? {
            val lower = text.lowercase()
            return when {
                lower.contains("فودافون") || lower.contains("vodafone") ||
                    Regex("""\bvf[\s_-]*\d*|\bvod\b""").containsMatchIn(lower) -> VODAFONE
                lower.contains("اورنج") || lower.contains("أورنج") || lower.contains("إورنج") ||
                    lower.contains("orange") || lower.contains("mobinil") || lower.contains("موبينيل") ||
                    Regex("""\bor[\s_-]*\d+""").containsMatchIn(lower) -> ORANGE
                lower.contains("المصرية للاتصالات") || lower.contains("المصريه للاتصالات") ||
                    lower.contains("telecom egypt") || lower.contains("te data") ||
                    weArabicTokenRegex.containsMatchIn(lower) ||
                    weCodeTokenRegex.containsMatchIn(lower) -> WE
                lower.contains("اتصالات") || lower.contains("إتصالات") || lower.contains("etisalat") ||
                    lower.contains("e&") || Regex("""\bet[\s_-]*\d+|\be\d{3,}""").containsMatchIn(lower) -> ETISALAT
                else -> null
            }
        }
    }
}

enum class SiteType(val id: String, val arabicLabel: String, val englishLabel: String) {
    TOWER("TOWER", "برج محمول", "Tower"),
    ROOFTOP("ROOFTOP", "رووف توب", "Rooftop"),
    MACRO("MACRO", "ماكرو / ميكرو", "Macro / Micro"),
    BRANCH("BRANCH", "فرع خدمة", "Branch"),
    EXCHANGE("EXCHANGE", "سنترال", "Exchange"),
    OTHER("OTHER", "أخرى", "Other");

    fun displayLabel(isEnglish: Boolean): String = if (isEnglish) englishLabel else arabicLabel

    companion object {
        fun fromId(value: String?): SiteType =
            entries.firstOrNull { it.id == value?.trim()?.uppercase() } ?: TOWER
    }
}

enum class SiteStatus(
    val id: String,
    val arabicLabel: String,
    val englishLabel: String,
    val badgeColor: Color
) {
    ACTIVE("ACTIVE", "شغال", "Active", Color(0xFF00A859)),
    MAINTENANCE("MAINTENANCE", "صيانة", "Maintenance", Color(0xFFF59E0B)),
    DOWN("DOWN", "عطل", "Down", Color(0xFFD32F2F));

    fun displayLabel(isEnglish: Boolean): String = if (isEnglish) englishLabel else arabicLabel

    companion object {
        fun fromId(value: String?): SiteStatus =
            entries.firstOrNull { it.id == value?.trim()?.uppercase() } ?: ACTIVE
    }
}

enum class SortOrder(val arabicLabel: String, val englishLabel: String) {
    NEWEST("الأحدث", "Newest"),
    NEAREST("الأقرب لي", "Nearest"),
    RECENT("آخر فتح", "Recently Opened"),
    FAVORITES("المفضلة أولاً", "Favorites First"),
    NAME("الاسم", "Name");

    fun displayLabel(isEnglish: Boolean): String = if (isEnglish) englishLabel else arabicLabel
}

val EGYPT_GOVERNORATES = listOf(
    "القاهرة",
    "الجيزة",
    "الإسكندرية",
    "القليوبية",
    "الشرقية",
    "الدقهلية",
    "الغربية",
    "المنوفية",
    "البحيرة",
    "كفر الشيخ",
    "دمياط",
    "بورسعيد",
    "الإسماعيلية",
    "السويس",
    "الفيوم",
    "بني سويف",
    "المنيا",
    "أسيوط",
    "سوهاج",
    "قنا",
    "الأقصر",
    "أسوان",
    "البحر الأحمر",
    "مطروح",
    "الوادي الجديد",
    "شمال سيناء",
    "جنوب سيناء"
)

val POWER_SOURCE_PRESETS = listOf(
    "كهرباء عمومية",
    "كهرباء + مولد",
    "مولد فقط",
    "طاقة شمسية",
    "بطاريات فقط",
    "هايبرد (شمس + مولد)"
)

val POWER_SOURCE_PRESETS_EN = listOf(
    "Grid Power",
    "Grid + Generator",
    "Generator Only",
    "Solar Power",
    "Batteries Only",
    "Hybrid (Solar + Gen)"
)
