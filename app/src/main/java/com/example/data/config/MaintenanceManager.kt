package com.example.data.config

import android.content.Context
import com.example.BuildConfig
import com.example.data.local.ActivityLogEntity
import com.example.data.local.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class AiUsageTelemetry(
    val sessionRequests: Int = 0,
    val sessionFallbacks: Int = 0,
    val sessionFailures: Int = 0,
    val estimatedInputChars: Long = 0L,
    val estimatedOutputChars: Long = 0L,
    val lastModelUsed: String = "",
    val lastLatencyMs: Long = 0L
)

data class MaintenanceDiagnostics(
    val dbIntegrityOk: Boolean = true,
    val dbIntegrityDetails: String = "pending",
    val schemaVersion: Int = AppDatabase.SCHEMA_VERSION,
    val schemaCompatible: Boolean = true,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val appVersionCompatible: Boolean = true,
    val prunedCacheFiles: Int = 0,
    val checkedAtMs: Long = 0L
)

class MaintenanceManager(
    private val context: Context,
    private val db: AppDatabase
) {
    private val logDao = db.activityLogDao()

    private val _diagnostics = MutableStateFlow(MaintenanceDiagnostics())
    val diagnostics: StateFlow<MaintenanceDiagnostics> = _diagnostics.asStateFlow()

    private val _usageTelemetry = MutableStateFlow(AiUsageTelemetry())
    val usageTelemetry: StateFlow<AiUsageTelemetry> = _usageTelemetry.asStateFlow()

    suspend fun runStartupMaintenance(config: AppRuntimeConfig): MaintenanceDiagnostics =
        withContext(Dispatchers.IO) {
            val (integrityOk, integrityMsg) = runCatching {
                db.openHelper.readableDatabase.query("PRAGMA quick_check").use { cursor ->
                    if (cursor.moveToFirst()) {
                        val value = cursor.getString(0).orEmpty().trim()
                        value.equals("ok", ignoreCase = true) to value
                    } else {
                        true to "ok"
                    }
                }
            }.getOrElse { err ->
                false to (err.localizedMessage ?: "check_failed")
            }

            val prunedShared = pruneOldCacheDir(File(context.cacheDir, "shared"), maxAgeDays = 3)
            val prunedUpdates = pruneOldCacheDir(File(context.cacheDir, "updates"), maxAgeDays = 3)
            val totalPruned = prunedShared + prunedUpdates

            runCatching { logDao.pruneOldLogs(keepCount = 200) }

            val diag = MaintenanceDiagnostics(
                dbIntegrityOk = integrityOk,
                dbIntegrityDetails = integrityMsg,
                schemaVersion = AppDatabase.SCHEMA_VERSION,
                schemaCompatible = config.isSchemaSupported(AppDatabase.SCHEMA_VERSION),
                appVersion = BuildConfig.VERSION_NAME,
                appVersionCompatible = config.isAppVersionSupported(BuildConfig.VERSION_NAME),
                prunedCacheFiles = totalPruned,
                checkedAtMs = System.currentTimeMillis()
            )
            _diagnostics.value = diag

            recordEvent(
                eventType = if (integrityOk) "STARTUP_MAINTENANCE_OK" else "DB_INTEGRITY_WARNING",
                category = "maintenance",
                severity = if (integrityOk) "info" else "warn",
                message = "DB quick_check=$integrityMsg, schema=v${diag.schemaVersion}, pruned=$totalPruned",
                metadata = mapOf(
                    "configVersion" to config.configVersion.toString(),
                    "configSource" to config.source
                )
            )
            diag
        }

    suspend fun recordAiSuccess(
        operation: String,
        modelUsed: String,
        fallbackCount: Int,
        inputChars: Int,
        outputChars: Int,
        latencyMs: Long
    ) {
        val current = _usageTelemetry.value
        _usageTelemetry.value = current.copy(
            sessionRequests = current.sessionRequests + 1,
            sessionFallbacks = current.sessionFallbacks + fallbackCount.coerceAtLeast(0),
            estimatedInputChars = current.estimatedInputChars + inputChars.coerceAtLeast(0),
            estimatedOutputChars = current.estimatedOutputChars + outputChars.coerceAtLeast(0),
            lastModelUsed = modelUsed,
            lastLatencyMs = latencyMs
        )
        recordEvent(
            eventType = "AI_CALL_SUCCESS",
            category = "ai",
            severity = "info",
            message = "$operation completed using $modelUsed (${latencyMs}ms)",
            metadata = mapOf(
                "fallbacks" to fallbackCount.toString(),
                "inputChars" to inputChars.toString(),
                "outputChars" to outputChars.toString()
            )
        )
    }

    suspend fun recordAiFailure(
        operation: String,
        errorType: String,
        fallbackCount: Int
    ) {
        val current = _usageTelemetry.value
        _usageTelemetry.value = current.copy(
            sessionRequests = current.sessionRequests + 1,
            sessionFallbacks = current.sessionFallbacks + fallbackCount.coerceAtLeast(0),
            sessionFailures = current.sessionFailures + 1
        )
        recordEvent(
            eventType = "AI_CALL_FAILED",
            category = "ai",
            severity = "warn",
            message = "$operation failed ($errorType)",
            metadata = mapOf("fallbacks" to fallbackCount.toString())
        )
    }

    suspend fun recordEvent(
        eventType: String,
        category: String,
        severity: String,
        message: String,
        metadata: Map<String, String> = emptyMap()
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val metaJson = JSONObject().apply {
                metadata.forEach { (k, v) -> put(k, v) }
            }.toString()
            logDao.insertLog(
                ActivityLogEntity(
                    eventType = eventType.take(64),
                    category = category.take(32),
                    severity = severity.take(16),
                    message = message.take(240),
                    metadataJson = metaJson,
                    appVersion = BuildConfig.VERSION_NAME,
                    createdAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    private fun pruneOldCacheDir(dir: File, maxAgeDays: Long): Int {
        if (!dir.exists() || !dir.isDirectory) return 0
        val cutoffMs = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(maxAgeDays)
        var removed = 0
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoffMs) {
                if (runCatching { file.delete() }.getOrDefault(false)) {
                    removed++
                }
            }
        }
        return removed
    }
}
