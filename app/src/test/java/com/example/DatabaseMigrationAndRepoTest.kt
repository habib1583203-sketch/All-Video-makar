package com.example

import android.app.Application
import android.net.Uri
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.FREE_TIER_MODEL_NAMES
import com.example.data.config.AppConfigRepository
import com.example.data.config.AppRuntimeConfig
import com.example.data.config.MaintenanceManager
import com.example.data.local.AppDatabase
import com.example.data.local.LocalJsonCodec
import com.example.data.local.LocalJsonCodec.toDomain
import com.example.data.local.LocalJsonCodec.toEntity
import com.example.data.model.AppLanguage
import com.example.data.model.GeneratedPostBundle
import com.example.data.model.MediaSelection
import com.example.data.model.PlatformPostContent
import com.example.data.model.SocialPlatform
import com.example.data.repository.StudioBackupManager
import com.example.data.repository.StudioRepository
import com.example.data.update.GitHubUpdateManager
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseMigrationAndRepoTest {

    private fun sampleBundle(idea: String = "Morning espresso shot"): GeneratedPostBundle {
        val post = PlatformPostContent(
            platform = SocialPlatform.TIKTOK,
            hook = "Wait before pulling your next espresso shot.",
            script = "Warm the portafilter first so temperature stays steady.",
            titleOrCaption = "Quick espresso fix at home",
            hashtags = listOf("#espresso", "#coffeetips"),
            songMood = "warm jazz",
            musicSearchWords = listOf("morning cafe jazz"),
            hookOptions = listOf(
                "Wait before pulling your next espresso shot.",
                "Why sour espresso happens at home",
                "The 5-second step baristas never skip"
            ),
            visualSummary = "Steaming espresso pouring into a glass mug."
        )
        return GeneratedPostBundle(
            createdAtMs = 1_700_000_111_000L,
            primaryPlatform = SocialPlatform.TIKTOK,
            language = AppLanguage.ENGLISH,
            userIdea = idea,
            mediaUriString = "content://media/external/video/media/42",
            mediaDisplayName = "espresso.mp4",
            isVideo = true,
            variantNumber = 1,
            postsByPlatform = mapOf(SocialPlatform.TIKTOK to post)
        )
    }

    @Test
    fun roomMigration_1_to_2_preservesAllUserPostsAndChatsAndCreatesNewTables() {
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val dbName = "migration_v1_v2_test_${System.nanoTime()}.db"
            val dbFile = app.getDatabasePath(dbName)
            dbFile.parentFile?.mkdirs()

            // 1. Create authentic v1 SQLite schema and seed existing user records
            val v1PostsJson = LocalJsonCodec.encodePostsMap(sampleBundle("Existing v1 idea").postsByPlatform)
            val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(app)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `saved_posts` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `createdAtMs` INTEGER NOT NULL,
                                `primaryPlatformId` TEXT NOT NULL,
                                `languageId` TEXT NOT NULL,
                                `userIdea` TEXT NOT NULL,
                                `mediaUriString` TEXT,
                                `mediaDisplayName` TEXT,
                                `isVideo` INTEGER NOT NULL,
                                `variantNumber` INTEGER NOT NULL,
                                `postsJson` TEXT NOT NULL,
                                `rulesJson` TEXT
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `chat_threads` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `title` TEXT NOT NULL,
                                `createdAtMs` INTEGER NOT NULL,
                                `updatedAtMs` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `chat_messages` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `threadId` INTEGER NOT NULL,
                                `isUser` INTEGER NOT NULL,
                                `text` TEXT NOT NULL,
                                `createdAtMs` INTEGER NOT NULL,
                                `sharedContextLabel` TEXT,
                                `pendingChangeField` TEXT,
                                `pendingChangeValue` TEXT,
                                `pendingChangeReason` TEXT,
                                `changeApplied` INTEGER NOT NULL,
                                `changeDismissed` INTEGER NOT NULL,
                                FOREIGN KEY(`threadId`) REFERENCES `chat_threads`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_messages_threadId` ON `chat_messages` (`threadId`)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()

            val rawHelper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
            rawHelper.writableDatabase.apply {
                execSQL(
                    """
                    INSERT INTO saved_posts (id, createdAtMs, primaryPlatformId, languageId, userIdea, mediaUriString, mediaDisplayName, isVideo, variantNumber, postsJson, rulesJson)
                    VALUES (11, 1700000111000, 'tiktok', 'english', 'Existing v1 idea', NULL, NULL, 0, 1, ?, NULL)
                    """.trimIndent(),
                    arrayOf(v1PostsJson)
                )
                execSQL("INSERT INTO chat_threads (id, title, createdAtMs, updatedAtMs) VALUES (5, 'v1 Thread', 1000, 2000)")
                execSQL(
                    """
                    INSERT INTO chat_messages (id, threadId, isUser, text, createdAtMs, sharedContextLabel, pendingChangeField, pendingChangeValue, pendingChangeReason, changeApplied, changeDismissed)
                    VALUES (9, 5, 1, 'How is my hook?', 1500, NULL, NULL, NULL, NULL, 0, 0)
                    """.trimIndent()
                )
            }
            rawHelper.close()

            // 2. Open with Room v2 + MIGRATION_1_2 (Room verifies full schema integrity automatically)
            val migratedDb = Room.databaseBuilder(app, AppDatabase::class.java, dbName)
                .addMigrations(AppDatabase.MIGRATION_1_2)
                .allowMainThreadQueries()
                .build()
            try {
                val restoredPosts = migratedDb.savedPostDao().getAllPostsOnce()
                assertEquals(1, restoredPosts.size)
                assertEquals(11L, restoredPosts.first().id)
                assertEquals("Existing v1 idea", restoredPosts.first().userIdea)
                assertEquals(1700000111000L, restoredPosts.first().updatedAtMs)
                assertEquals("local_only", restoredPosts.first().syncStatus)
                assertEquals(2, restoredPosts.first().schemaVersion)
                assertEquals("Wait before pulling your next espresso shot.", restoredPosts.first().toDomain().postsByPlatform[SocialPlatform.TIKTOK]?.hook)

                val restoredThreads = migratedDb.chatDao().getAllThreadsOnce()
                assertEquals(1, restoredThreads.size)
                assertEquals("v1 Thread", restoredThreads.first().title)
                val restoredMsgs = migratedDb.chatDao().getMessagesForThread(5L)
                assertEquals(1, restoredMsgs.size)
                assertEquals("How is my hook?", restoredMsgs.first().text)
            } finally {
                migratedDb.close()
                app.deleteDatabase(dbName)
            }
        }
    }

    @Test
    fun repositoryAndBackupManager_saveValidateTamperRejectAndRestoreAtomically() {
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val repo = StudioRepository(db)
                val backupMgr = StudioBackupManager(db)

                val mediaSel = MediaSelection(
                    uri = Uri.parse("content://media/external/video/media/42"),
                    displayName = "espresso.mp4",
                    isVideo = true,
                    durationMs = 15_000L,
                    sizeBytes = 4_200_000L
                )

                val savedBundle = repo.saveGeneratedBundleAtomic(
                    bundle = sampleBundle(),
                    targetPlatforms = listOf(SocialPlatform.TIKTOK),
                    nichePresetId = "lifestyle",
                    mediaSelection = mediaSel
                )
                assertTrue(savedBundle.id > 0L)
                assertEquals(1, db.videoProjectDao().getAllProjectsOnce().size)
                assertEquals(1, db.mediaAssetDao().getAllAssetsOnce().size)
                assertTrue(db.savedPostDao().getAllPostsOnce().first().contentChecksum.isNotBlank())

                // Export snapshot
                val snapshotJson = backupMgr.exportSnapshotJson()
                assertTrue(snapshotJson.contains("checksumSha256"))

                // Tampering payload must fail SHA-256 verification
                val tamperedObj = JSONObject(snapshotJson).apply {
                    put("checksumSha256", "0000deadbeef")
                }
                assertTrue(backupMgr.restoreSnapshotJson(tamperedObj.toString()).isFailure)

                // Wipe and verify clean atomic restore
                repo.deleteAllUserDataAtomic()
                assertEquals(0, db.savedPostDao().countPosts())
                assertEquals(0, db.videoProjectDao().getAllProjectsOnce().size)

                val restoreRes = backupMgr.restoreSnapshotJson(snapshotJson)
                assertTrue(restoreRes.isSuccess)
                val summary = restoreRes.getOrThrow()
                assertEquals(1, summary.restoredPosts)
                assertEquals(1, summary.restoredProjects)
                assertEquals(1, summary.restoredMediaAssets)
                assertEquals("Morning espresso shot", db.savedPostDao().getAllPostsOnce().first().userIdea)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun appConfigRepository_stripsPaidModelsClampsBoundsAndChecksCompatibility() {
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val configRepo = AppConfigRepository(db)
                val remoteJson = """
                    {
                      "configVersion": 3,
                      "minSupportedAppVersion": "H1.0",
                      "minSupportedDbSchema": 2,
                      "modelOrder": ["gemini-2.5-pro", "gemini-3.8-flash", "gpt-4o", "gemini-4-hydrogen"],
                      "maintenanceBanner": "Maintenance notice test",
                      "featureFlags": {
                        "enableVideoAnalysis": true,
                        "maxVideoFrames": 99,
                        "maxIdeaChars": 50
                      }
                    }
                """.trimIndent()

                val applied = configRepo.applyRemoteConfigJson(remoteJson, "unit_test").getOrThrow()
                assertEquals(3, applied.configVersion)
                // Paid/unknown models must be stripped; only verified free-tier Spark models retained
                assertEquals(listOf("gemini-3.8-flash", "gemini-4-hydrogen"), applied.modelOrder)
                // Out-of-range numeric flags must be clamped cleanly
                assertEquals(6, applied.featureFlags.maxVideoFrames)
                assertEquals(500, applied.featureFlags.maxIdeaChars)
                assertTrue(applied.isAppVersionSupported("H1.0"))
                assertTrue(applied.isSchemaSupported(AppDatabase.SCHEMA_VERSION))

                // Reload from DB confirms persistence
                val reloaded = configRepo.loadInitial()
                assertEquals(3, reloaded.configVersion)
                assertEquals(listOf("gemini-3.8-flash", "gemini-4-hydrogen"), reloaded.modelOrder)

                // If config has only invalid models, fallback restores default Spark chain
                assertEquals(
                    FREE_TIER_MODEL_NAMES,
                    AppConfigRepository.sanitizeModelOrder(listOf("gemini-2.5-flash", "unknown"))
                )
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun maintenanceManager_runsIntegrityPrunesStaleCachesAndLogsAndRecordsTelemetry() {
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val sharedDir = File(app.cacheDir, "shared").apply { mkdirs() }
                val staleFile = File(sharedDir, "old_export.txt").apply {
                    writeText("stale")
                    setLastModified(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(5))
                }
                val freshFile = File(sharedDir, "fresh_export.txt").apply {
                    writeText("fresh")
                }

                // Seed > 200 logs to verify pruning
                repeat(210) { i ->
                    db.activityLogDao().insertLog(
                        com.example.data.local.ActivityLogEntity(
                            eventType = "TEST_LOG",
                            category = "test",
                            severity = "info",
                            message = "Entry $i",
                            createdAtMs = 1000L + i
                        )
                    )
                }

                val manager = MaintenanceManager(app, db)
                val diag = manager.runStartupMaintenance(AppRuntimeConfig())

                assertTrue(diag.dbIntegrityOk)
                assertTrue(diag.schemaCompatible)
                assertTrue(diag.prunedCacheFiles >= 1)
                assertFalse(staleFile.exists())
                assertTrue(freshFile.exists())
                // Pruned to 200 + 1 startup maintenance entry
                assertTrue(db.activityLogDao().countLogs() <= 201)

                manager.recordAiSuccess(
                    operation = "generatePostBundle",
                    modelUsed = "gemini-4-hydrogen",
                    fallbackCount = 1,
                    inputChars = 350,
                    outputChars = 1200,
                    latencyMs = 820L
                )
                val telemetry = manager.usageTelemetry.value
                assertEquals(1, telemetry.sessionRequests)
                assertEquals(1, telemetry.sessionFallbacks)
                assertEquals("gemini-4-hydrogen", telemetry.lastModelUsed)
                assertEquals(1200L, telemetry.estimatedOutputChars)

                freshFile.delete()
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun gitHubUpdateManager_validatesApkZipSignature() {
        val mgr = GitHubUpdateManager()
        val tempDir = File(System.getProperty("java.io.tmpdir"), "apk_check_${System.nanoTime()}").apply {
            mkdirs()
        }
        try {
            val badFile = File(tempDir, "corrupt.apk").apply {
                writeBytes("<html>404 Not Found</html>".toByteArray())
            }
            val validFile = File(tempDir, "valid.apk").apply {
                writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00))
            }
            assertFalse(mgr.isValidApkFile(badFile))
            assertTrue(mgr.isValidApkFile(validFile))
            assertFalse(mgr.isValidApkFile(File(tempDir, "missing.apk")))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
