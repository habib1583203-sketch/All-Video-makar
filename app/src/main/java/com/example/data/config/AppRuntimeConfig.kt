package com.example.data.config

import com.example.BuildConfig
import com.example.core.VersionUtils
import com.example.data.ai.FREE_TIER_MODEL_NAMES
import com.example.data.local.AppConfigEntity
import com.example.data.local.AppDatabase
import com.example.data.local.LocalJsonCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class FeatureFlags(
    val enableVideoAnalysis: Boolean = true,
    val enableMultiPlatform: Boolean = true,
    val enableRulesCheck: Boolean = true,
    val enableAiChat: Boolean = true,
    val enableChatContextSharing: Boolean = true,
    val enablePresetTemplates: Boolean = true,
    val enableAutoUpdateCheck: Boolean = true,
    val enableRemoteConfigFetch: Boolean = true,
    val maxVideoFrames: Int = 4,
    val maxIdeaChars: Int = 4000,
    val maxChatMessageChars: Int = 4000,
    val maxChatHistoryTurns: Int = 24
)

data class AppRuntimeConfig(
    val configVersion: Int = 1,
    val minSupportedAppVersion: String = "H1.0",
    val minSupportedDbSchema: Int = 1,
    val featureFlags: FeatureFlags = FeatureFlags(),
    val modelOrder: List<String> = FREE_TIER_MODEL_NAMES,
    val maintenanceBanner: String = "",
    val source: String = "bundled_default",
    val fetchedAtMs: Long = 0L
) {
    fun isAppVersionSupported(currentVersion: String = BuildConfig.VERSION_NAME): Boolean =
        !VersionUtils.isNewer(minSupportedAppVersion, currentVersion)

    fun isSchemaSupported(currentSchema: Int = AppDatabase.SCHEMA_VERSION): Boolean =
        currentSchema >= minSupportedDbSchema
}

class AppConfigRepository(private val db: AppDatabase) {
    private val configDao = db.appConfigDao()
    private val _config = MutableStateFlow(AppRuntimeConfig())
    val config: StateFlow<AppRuntimeConfig> = _config.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun loadInitial(): AppRuntimeConfig = withContext(Dispatchers.IO) {
        val cached = configDao.getConfigOnce()
        val parsed = if (cached != null) entityToDomain(cached) else AppRuntimeConfig()
        _config.value = parsed
        parsed
    }

    suspend fun applyRemoteConfigJson(
        rawJson: String,
        source: String = "remote_https"
    ): Result<AppRuntimeConfig> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(rawJson)
            val parsed = parseSanitizedConfigJson(root, source)
            persistConfig(parsed)
            _config.value = parsed
            parsed
        }
    }

    suspend fun syncOptionalGitHubConfig(owner: String, repo: String): AppRuntimeConfig =
        withContext(Dispatchers.IO) {
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            if (cleanOwner.isBlank() || cleanRepo.isBlank() || !_config.value.featureFlags.enableRemoteConfigFetch) {
                return@withContext _config.value
            }

            runCatching {
                val releaseReq = Request.Builder()
                    .url("https://api.github.com/repos/$cleanOwner/$cleanRepo/releases/latest")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "SocialPostMakerAI/${BuildConfig.VERSION_NAME}")
                    .build()

                val assetUrl = client.newCall(releaseReq).execute().use { res ->
                    if (!res.isSuccessful) return@use null
                    val body = res.body?.string().orEmpty()
                    if (body.isBlank()) return@use null
                    val json = JSONObject(body)
                    if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                        return@use null
                    }
                    val assets = json.optJSONArray("assets") ?: return@use null
                    var matchedUrl: String? = null
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        val url = asset.optString("browser_download_url", "")
                        val size = asset.optLong("size", 0L)
                        if (name.equals("app-config.json", ignoreCase = true) &&
                            url.startsWith("https://") &&
                            size in 1L..256_000L
                        ) {
                            matchedUrl = url
                            break
                        }
                    }
                    matchedUrl
                } ?: return@withContext _config.value

                val cfgReq = Request.Builder()
                    .url(assetUrl)
                    .header("User-Agent", "SocialPostMakerAI/${BuildConfig.VERSION_NAME}")
                    .build()
                val rawJson = client.newCall(cfgReq).execute().use { cfgRes ->
                    if (!cfgRes.isSuccessful) return@use null
                    cfgRes.body?.string()?.takeIf { it.length <= 256_000 }
                } ?: return@withContext _config.value

                applyRemoteConfigJson(rawJson, source = "github_release_config")
                    .getOrDefault(_config.value)
            }.getOrDefault(_config.value)
        }

    private suspend fun persistConfig(runtime: AppRuntimeConfig) {
        val flagsJson = JSONObject().apply {
            put("enableVideoAnalysis", runtime.featureFlags.enableVideoAnalysis)
            put("enableMultiPlatform", runtime.featureFlags.enableMultiPlatform)
            put("enableRulesCheck", runtime.featureFlags.enableRulesCheck)
            put("enableAiChat", runtime.featureFlags.enableAiChat)
            put("enableChatContextSharing", runtime.featureFlags.enableChatContextSharing)
            put("enablePresetTemplates", runtime.featureFlags.enablePresetTemplates)
            put("enableAutoUpdateCheck", runtime.featureFlags.enableAutoUpdateCheck)
            put("enableRemoteConfigFetch", runtime.featureFlags.enableRemoteConfigFetch)
            put("maxVideoFrames", runtime.featureFlags.maxVideoFrames)
            put("maxIdeaChars", runtime.featureFlags.maxIdeaChars)
            put("maxChatMessageChars", runtime.featureFlags.maxChatMessageChars)
            put("maxChatHistoryTurns", runtime.featureFlags.maxChatHistoryTurns)
        }.toString()
        val modelCsv = runtime.modelOrder.joinToString(",")
        val entity = AppConfigEntity(
            configKey = "active_runtime",
            configVersion = runtime.configVersion,
            minSupportedAppVersion = runtime.minSupportedAppVersion,
            minSupportedDbSchema = runtime.minSupportedDbSchema,
            featureFlagsJson = flagsJson,
            modelOrderCsv = modelCsv,
            maintenanceBanner = runtime.maintenanceBanner,
            source = runtime.source,
            fetchedAtMs = runtime.fetchedAtMs,
            checksumSha256 = LocalJsonCodec.sha256("${runtime.configVersion}|$flagsJson|$modelCsv")
        )
        configDao.upsertConfig(entity)
    }

    private fun entityToDomain(entity: AppConfigEntity): AppRuntimeConfig {
        val flagsObj = runCatching { JSONObject(entity.featureFlagsJson) }.getOrNull() ?: JSONObject()
        val sanitizedModels = sanitizeModelOrder(
            entity.modelOrderCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        )
        return AppRuntimeConfig(
            configVersion = entity.configVersion.coerceAtLeast(1),
            minSupportedAppVersion = entity.minSupportedAppVersion.ifBlank { "H1.0" },
            minSupportedDbSchema = entity.minSupportedDbSchema.coerceIn(1, AppDatabase.SCHEMA_VERSION),
            featureFlags = parseFeatureFlags(flagsObj),
            modelOrder = sanitizedModels,
            maintenanceBanner = entity.maintenanceBanner.take(240),
            source = entity.source.ifBlank { "local_cache" },
            fetchedAtMs = entity.fetchedAtMs
        )
    }

    internal fun parseSanitizedConfigJson(root: JSONObject, source: String): AppRuntimeConfig {
        val configVersion = root.optInt("configVersion", 1).coerceAtLeast(1)
        val minAppVersion = root.optString("minSupportedAppVersion", "H1.0").trim().ifBlank { "H1.0" }
        val minSchema = root.optInt("minSupportedDbSchema", 1).coerceAtLeast(1)
        val flagsObj = root.optJSONObject("featureFlags") ?: JSONObject()
        val modelArray = root.optJSONArray("modelOrder")
        val requestedModels = parseStringArray(modelArray)
        val sanitizedModels = sanitizeModelOrder(requestedModels)
        val banner = root.optString("maintenanceBanner", "").trim().take(240)

        return AppRuntimeConfig(
            configVersion = configVersion,
            minSupportedAppVersion = minAppVersion,
            minSupportedDbSchema = minSchema,
            featureFlags = parseFeatureFlags(flagsObj),
            modelOrder = sanitizedModels,
            maintenanceBanner = banner,
            source = source,
            fetchedAtMs = System.currentTimeMillis()
        )
    }

    private fun parseFeatureFlags(obj: JSONObject): FeatureFlags {
        val defaults = FeatureFlags()
        return FeatureFlags(
            enableVideoAnalysis = obj.optBoolean("enableVideoAnalysis", defaults.enableVideoAnalysis),
            enableMultiPlatform = obj.optBoolean("enableMultiPlatform", defaults.enableMultiPlatform),
            enableRulesCheck = obj.optBoolean("enableRulesCheck", defaults.enableRulesCheck),
            enableAiChat = obj.optBoolean("enableAiChat", defaults.enableAiChat),
            enableChatContextSharing = obj.optBoolean("enableChatContextSharing", defaults.enableChatContextSharing),
            enablePresetTemplates = obj.optBoolean("enablePresetTemplates", defaults.enablePresetTemplates),
            enableAutoUpdateCheck = obj.optBoolean("enableAutoUpdateCheck", defaults.enableAutoUpdateCheck),
            enableRemoteConfigFetch = obj.optBoolean("enableRemoteConfigFetch", defaults.enableRemoteConfigFetch),
            maxVideoFrames = obj.optInt("maxVideoFrames", defaults.maxVideoFrames).coerceIn(1, 6),
            maxIdeaChars = obj.optInt("maxIdeaChars", defaults.maxIdeaChars).coerceIn(500, 8000),
            maxChatMessageChars = obj.optInt("maxChatMessageChars", defaults.maxChatMessageChars).coerceIn(500, 8000),
            maxChatHistoryTurns = obj.optInt("maxChatHistoryTurns", defaults.maxChatHistoryTurns).coerceIn(4, 40)
        )
    }

    private fun parseStringArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            arr.optString(i)?.trim()?.takeIf { it.isNotBlank() }
        }
    }

    companion object {
        /**
         * Spark-plan safety guardrail: strictly allowlist verified free-tier Gemini models.
         * Unknown, deprecated, or paid-tier model IDs are automatically stripped.
         */
        fun sanitizeModelOrder(candidates: List<String>): List<String> {
            val allowed = FREE_TIER_MODEL_NAMES.toSet()
            val filtered = candidates.map { it.trim() }.filter { it in allowed }.distinct()
            return filtered.ifEmpty { FREE_TIER_MODEL_NAMES }
        }
    }
}
