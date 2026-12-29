# TelecomSites (مواقع الشبكات والمايكرويف)

تطبيق أندرويد سريع جداً مبني بـ **Kotlin + Jetpack Compose + Room v6 (WAL + فهارس جغرافية)** لإدارة وبحث مواقع الاتصالات (`اتصالات / فودافون / أورنج / وي`) ولينكات المايكرويف وأداة تحليل التداخل وأدلة حل المشاكل الميدانية — للقراءة فقط بدون إضافة أو تعديل من داخل التطبيق.

## التشغيل في Android Studio
1. فك ضغط المشروع وافتح المجلد الجذري في **Android Studio** (إصدار حديث يدعم AGP 9.1 / Gradle 9.3).
2. انتظر انتهاء **Gradle Sync** بالكامل (لا يحتاج المشروع أي مفاتيح API أو إعداد Firebase).
3. اضغط **Run** على جهازك أو المحاكي.

> **ملاحظة:** ملف `local.properties` يتم إنشاؤه تلقائياً بواسطة Android Studio عند فتح المشروع.

---

## وضع قواعد البيانات المدمجة (Read-Only Assets)
ضع ملفات البيانات داخل المجلد:
```
app/src/main/assets/
```
يتعرف التطبيق تلقائياً على الملفات التالية ويدمجها في قاعدة بيانات Room عند أول تشغيل أو بعد تحديث الملف وإعادة التثبيت:

### 1) مواقع الشبكات (`sites.json` أو `etisalat.json` / `vodafone.json` / `orange.json` / `we.json`)
يدعم التطبيق أيضاً `.kml` / `.kmz` / `.csv` / `.txt` لنفس الأسماء (بشرط ألا يحتوي اسم الملف على `microwave` أو `mw_` أو `link` أو `guide`).
> **مهم:** يوجد موقع تجريبي واحد داخل `assets/sites.json` — استبدل الملف ببياناتك الحقيقية وامسح بيانات التطبيق من الجهاز مرة واحدة قبل أول تشغيل بالبيانات الكاملة.

```json
[
  {
    "siteCode": "ET-1234",
    "name": "اسم الموقع",
    "operator": "ETISALAT",
    "siteType": "TOWER",
    "siteStatus": "ACTIVE",
    "governorate": "القاهرة",
    "area": "مدينة نصر",
    "latitude": 30.05661,
    "longitude": 31.33011,
    "mapsUrl": "https://www.google.com/maps/search/?api=1&query=30.056610,31.330110",
    "guardName": "",
    "guardPhone": "",
    "retentionName": "",
    "retentionPhone": "",
    "socName": "",
    "socPhone": "",
    "keyLocation": "",
    "accessHours": "",
    "accessWarning": "",
    "powerSource": "",
    "meterNumber": "",
    "lockCode": "",
    "emergencyNotes": "",
    "notes": ""
  }
]
```
القيم المعتمدة:
- `operator`: `ETISALAT` | `VODAFONE` | `ORANGE` | `WE`
- `siteType`: `TOWER` | `ROOFTOP` | `MACRO` | `BRANCH` | `EXCHANGE` | `OTHER`
- `siteStatus`: `ACTIVE` | `MAINTENANCE` | `DOWN`

### 2) لينكات المايكرويف (`microwave_links.json` أو `etisalat_microwave_links.json`)
أي ملف يحتوي اسمه على `microwave` أو `mw_` أو `link` بصيغة `.json` / `.csv` / `.kml` / `.kmz` يُحمَّل تلقائياً في جدول `microwave_links`.

```json
[
  {
    "linkId": "ET-MW-0001",
    "operator": "ETISALAT",
    "siteACode": "CAI001",
    "siteAName": "Site A",
    "siteALat": 30.05661,
    "siteALng": 31.33011,
    "siteBCode": "CAI002",
    "siteBName": "Site B",
    "siteBLat": 30.06820,
    "siteBLng": 31.34250,
    "frequencyBand": "18 GHz",
    "polarization": "V",
    "bandwidth": "56 MHz",
    "dishSize": "0.6m",
    "azimuthAB": "45",
    "azimuthBA": "225",
    "capacity": "1 Gbps",
    "vendor": "Huawei",
    "status": "ACTIVE",
    "notes": ""
  }
]
```

### 3) أدلة حل المشاكل والروابط الخارجية (`field_guides.json`)
ملفات PDF و Excel و PowerPoint تظل مرفوعة خارجياً على روابط `https://` للحفاظ على حجم التطبيق وسرعته. يمكنك أيضاً وضع رابط JSON أونلاين داخل `REMOTE_MANIFEST_URL` في `FieldGuidesRepository.kt`.
