package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TelecomSiteEntity::class, VisitLogEntity::class, MicrowaveLinkEntity::class, OfficeContactEntity::class],
    version = 8,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun telecomSiteDao(): TelecomSiteDao
    abstract fun visitLogDao(): VisitLogDao
    abstract fun microwaveLinkDao(): MicrowaveLinkDao
    abstract fun officeContactDao(): OfficeContactDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN guardName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN guardPhone TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN keyLocation TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN accessHours TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN accessWarning TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN siteStatus TEXT NOT NULL DEFAULT 'ACTIVE'")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN inTodayRoute INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN routeOrder INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN visitedToday INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN lastVisitedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN photoPaths TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_telecom_sites_inTodayRoute ON telecom_sites(inTodayRoute)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_telecom_sites_governorate ON telecom_sites(governorate)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS visit_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        siteId INTEGER NOT NULL,
                        visitedAt INTEGER NOT NULL,
                        summary TEXT NOT NULL,
                        statusAfter TEXT NOT NULL,
                        FOREIGN KEY(siteId) REFERENCES telecom_sites(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_visit_logs_siteId ON visit_logs(siteId)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN retentionName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN retentionPhone TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN socName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN socPhone TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN powerSource TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN meterNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN lockCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN emergencyNotes TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE telecom_sites ADD COLUMN searchIndex TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS microwave_links (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        linkId TEXT NOT NULL,
                        operator TEXT NOT NULL,
                        siteACode TEXT NOT NULL,
                        siteAName TEXT NOT NULL,
                        siteALat REAL,
                        siteALng REAL,
                        siteBCode TEXT NOT NULL,
                        siteBName TEXT NOT NULL,
                        siteBLat REAL,
                        siteBLng REAL,
                        frequencyBand TEXT NOT NULL,
                        polarization TEXT NOT NULL,
                        bandwidth TEXT NOT NULL,
                        dishSize TEXT NOT NULL,
                        azimuthAB TEXT NOT NULL,
                        azimuthBA TEXT NOT NULL,
                        capacity TEXT NOT NULL,
                        vendor TEXT NOT NULL,
                        status TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        searchIndex TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_microwave_links_operator ON microwave_links(operator)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_microwave_links_linkId ON microwave_links(linkId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_microwave_links_siteACode ON microwave_links(siteACode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_microwave_links_siteBCode ON microwave_links(siteBCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_microwave_links_status ON microwave_links(status)")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_telecom_sites_operator_latitude_longitude ON telecom_sites(operator, latitude, longitude)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_telecom_sites_latitude_longitude ON telecom_sites(latitude, longitude)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_microwave_links_operator_siteALat_siteALng_siteBLat_siteBLng ON microwave_links(operator, siteALat, siteALng, siteBLat, siteBLng)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_microwave_links_siteALat_siteALng_siteBLat_siteBLng ON microwave_links(siteALat, siteALng, siteBLat, siteBLng)")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_telecom_sites_operator_updatedAt ON telecom_sites(operator, updatedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_microwave_links_operator_updatedAt ON microwave_links(operator, updatedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_microwave_links_operator_siteBLat_siteBLng ON microwave_links(operator, siteBLat, siteBLng)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_microwave_links_siteBLat_siteBLng ON microwave_links(siteBLat, siteBLng)")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE microwave_links ADD COLUMN txFrequency TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE microwave_links ADD COLUMN rxFrequency TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE microwave_links ADD COLUMN channel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE microwave_links ADD COLUMN antennaHeightA REAL")
                db.execSQL("ALTER TABLE microwave_links ADD COLUMN antennaHeightB REAL")
                db.execSQL("ALTER TABLE microwave_links ADD COLUMN groundElevA REAL")
                db.execSQL("ALTER TABLE microwave_links ADD COLUMN groundElevB REAL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS office_contacts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        category TEXT NOT NULL,
                        name TEXT NOT NULL,
                        role TEXT NOT NULL,
                        governorateOrRegion TEXT NOT NULL,
                        managerName TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        secondaryPhone TEXT NOT NULL,
                        shiftWindow TEXT NOT NULL,
                        escalationTier TEXT NOT NULL,
                        locationUrlOrCoords TEXT NOT NULL,
                        latitude REAL,
                        longitude REAL,
                        address TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        isUserCreated INTEGER NOT NULL DEFAULT 0,
                        searchIndex TEXT NOT NULL DEFAULT '',
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_office_contacts_category ON office_contacts(category)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_office_contacts_governorateOrRegion ON office_contacts(governorateOrRegion)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_office_contacts_searchIndex ON office_contacts(searchIndex)")
            }
        }

        const val PREBUILT_DB_ASSET_PATH = "databases/telecom_sites.db"

        @Volatile
        var isUsingPrebuiltDb: Boolean = false
            private set

        @Volatile
        var hasSitesFts: Boolean = false
            private set

        @Volatile
        var hasLinksFts: Boolean = false
            private set

        fun hasPrebuiltAssetDb(context: Context): Boolean {
            return runCatching {
                context.assets.open(PREBUILT_DB_ASSET_PATH).use { true }
            }.getOrDefault(false)
        }

        private fun hasTable(db: SupportSQLiteDatabase, tableName: String): Boolean {
            return runCatching {
                db.query("SELECT 1 FROM sqlite_master WHERE name = ? LIMIT 1", arrayOf(tableName)).use { cursor ->
                    cursor.moveToFirst()
                }
            }.getOrDefault(false)
        }

        private fun ensureFts4Tables(db: SupportSQLiteDatabase) {
            // Sites FTS4 (external content, API 24+ unicode61 tokenizer)
            hasSitesFts = runCatching {
                if (!hasTable(db, "telecom_sites_fts")) {
                    db.execSQL(
                        "CREATE VIRTUAL TABLE IF NOT EXISTS telecom_sites_fts USING fts4(content='telecom_sites', searchIndex, tokenize=unicode61)"
                    )
                    db.execSQL(
                        """
                        CREATE TRIGGER IF NOT EXISTS trg_sites_ai AFTER INSERT ON telecom_sites BEGIN
                            INSERT INTO telecom_sites_fts(docid, searchIndex) VALUES (new.id, new.searchIndex);
                        END
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TRIGGER IF NOT EXISTS trg_sites_ad AFTER DELETE ON telecom_sites BEGIN
                            DELETE FROM telecom_sites_fts WHERE docid = old.id;
                        END
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TRIGGER IF NOT EXISTS trg_sites_au AFTER UPDATE OF searchIndex ON telecom_sites BEGIN
                            DELETE FROM telecom_sites_fts WHERE docid = old.id;
                            INSERT INTO telecom_sites_fts(docid, searchIndex) VALUES (new.id, new.searchIndex);
                        END
                        """.trimIndent()
                    )
                    db.execSQL("INSERT INTO telecom_sites_fts(telecom_sites_fts) VALUES('rebuild')")
                }
                true
            }.getOrDefault(false)

            // Microwave Links FTS4 (external content, API 24+ unicode61 tokenizer)
            hasLinksFts = runCatching {
                if (!hasTable(db, "microwave_links_fts")) {
                    db.execSQL(
                        "CREATE VIRTUAL TABLE IF NOT EXISTS microwave_links_fts USING fts4(content='microwave_links', searchIndex, tokenize=unicode61)"
                    )
                    db.execSQL(
                        """
                        CREATE TRIGGER IF NOT EXISTS trg_links_ai AFTER INSERT ON microwave_links BEGIN
                            INSERT INTO microwave_links_fts(docid, searchIndex) VALUES (new.id, new.searchIndex);
                        END
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TRIGGER IF NOT EXISTS trg_links_ad AFTER DELETE ON microwave_links BEGIN
                            DELETE FROM microwave_links_fts WHERE docid = old.id;
                        END
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TRIGGER IF NOT EXISTS trg_links_au AFTER UPDATE OF searchIndex ON microwave_links BEGIN
                            DELETE FROM microwave_links_fts WHERE docid = old.id;
                            INSERT INTO microwave_links_fts(docid, searchIndex) VALUES (new.id, new.searchIndex);
                        END
                        """.trimIndent()
                    )
                    db.execSQL("INSERT INTO microwave_links_fts(microwave_links_fts) VALUES('rebuild')")
                }
                true
            }.getOrDefault(false)
        }

        private val SPEED_PRAGMAS_CALLBACK = object : RoomDatabase.Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                runCatching { db.execSQL("PRAGMA synchronous = NORMAL") }
                runCatching { db.execSQL("PRAGMA temp_store = MEMORY") }
                runCatching { db.execSQL("PRAGMA cache_size = -32000") }
                runCatching { db.execSQL("PRAGMA mmap_size = 134217728") }
                ensureFts4Tables(db)
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: run {
                    val appCtx = context.applicationContext
                    val builder = Room.databaseBuilder(
                        appCtx,
                        AppDatabase::class.java,
                        "telecom_sites.db"
                    ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                        .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                        .addCallback(SPEED_PRAGMAS_CALLBACK)

                    if (hasPrebuiltAssetDb(appCtx)) {
                        isUsingPrebuiltDb = true
                        builder.createFromAsset(PREBUILT_DB_ASSET_PATH)
                    } else {
                        isUsingPrebuiltDb = false
                    }

                    builder.build().also { instance = it }
                }
            }
        }
    }
}
