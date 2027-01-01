package com.example.ui.state

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.core.MediaHelper
import com.example.core.PreparedMediaPayload
import com.example.data.ai.AiQuotaException
import com.example.data.ai.FirebaseAiProvider
import com.example.data.ai.SocialAiProvider
import com.example.data.config.AppConfigRepository
import com.example.data.config.AppRuntimeConfig
import com.example.data.config.MaintenanceDiagnostics
import com.example.data.config.MaintenanceManager
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.local.LocalJsonCodec.toDomain
import com.example.data.local.UserSettings
import com.example.data.model.AccentColorOption
import com.example.data.model.AppLanguage
import com.example.data.model.DownloadState
import com.example.data.model.EditableField
import com.example.data.model.GeneratedPostBundle
import com.example.data.model.GenerationState
import com.example.data.model.MediaSelection
import com.example.data.model.PendingFieldChange
import com.example.data.model.PlatformPostContent
import com.example.data.model.RuleIssue
import com.example.data.model.RuleStatus
import com.example.data.model.RulesCheckState
import com.example.data.model.ScreenContextSnapshot
import com.example.data.model.SocialPlatform
import com.example.data.model.ThemeMode
import com.example.data.model.UpdateInfo
import com.example.data.model.VideoNichePreset
import com.example.data.repository.StudioBackupManager
import com.example.data.repository.StudioRepository
import com.example.data.update.GitHubUpdateManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val postDao = db.savedPostDao()
    private val prefs = AppPreferences(application)
    private val updateManager = GitHubUpdateManager()
    internal val repository = StudioRepository(db)
    internal val configRepository = AppConfigRepository(db)
    internal val maintenanceManager = MaintenanceManager(application, db)
    internal val backupManager = StudioBackupManager(db)

    var aiProvider: SocialAiProvider = FirebaseAiProvider(
        modelOrderProvider = { configRepository.config.value.modelOrder },
        onTelemetry = { op, model, fallbacks, inChars, outChars, latencyMs ->
            viewModelScope.launch {
                maintenanceManager.recordAiSuccess(op, model, fallbacks, inChars, outChars, latencyMs)
            }
        }
    )
        private set

    internal fun attachAiProvider(provider: SocialAiProvider) {
        aiProvider = provider
    }

    val runtimeConfig: StateFlow<AppRuntimeConfig> = configRepository.config
    val diagnostics: StateFlow<MaintenanceDiagnostics> = maintenanceManager.diagnostics

    val settings: StateFlow<UserSettings> = prefs.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserSettings()
    )

    private val _savedPosts = MutableStateFlow<List<GeneratedPostBundle>>(emptyList())
    val savedPosts: StateFlow<List<GeneratedPostBundle>> = _savedPosts.asStateFlow()

    private val _selectedPlatform = MutableStateFlow(SocialPlatform.TIKTOK)
    val selectedPlatform: StateFlow<SocialPlatform> = _selectedPlatform.asStateFlow()

    private val _selectedPlatforms = MutableStateFlow<Set<SocialPlatform>>(setOf(SocialPlatform.TIKTOK))
    val selectedPlatforms: StateFlow<Set<SocialPlatform>> = _selectedPlatforms.asStateFlow()

    private val _selectedLanguage = MutableStateFlow(AppLanguage.ENGLISH)
    val selectedLanguage: StateFlow<AppLanguage> = _selectedLanguage.asStateFlow()

    private val _ideaText = MutableStateFlow("")
    val ideaText: StateFlow<String> = _ideaText.asStateFlow()

    private val _selectedMedia = MutableStateFlow<MediaSelection?>(null)
    val selectedMedia: StateFlow<MediaSelection?> = _selectedMedia.asStateFlow()

    private val _activeBundle = MutableStateFlow<GeneratedPostBundle?>(null)
    val activeBundle: StateFlow<GeneratedPostBundle?> = _activeBundle.asStateFlow()

    private val _resultTabPlatform = MutableStateFlow(SocialPlatform.TIKTOK)
    val resultTabPlatform: StateFlow<SocialPlatform> = _resultTabPlatform.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val generationState: StateFlow<GenerationState> = _generationState.asStateFlow()

    private val _rulesCheckState = MutableStateFlow<RulesCheckState>(RulesCheckState.Idle)
    val rulesCheckState: StateFlow<RulesCheckState> = _rulesCheckState.asStateFlow()

    private val _showConsentDialog = MutableStateFlow(false)
    val showConsentDialog: StateFlow<Boolean> = _showConsentDialog.asStateFlow()

    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateInfo: StateFlow<UpdateInfo?> = _updateInfo.asStateFlow()

    private val _updateStatusMessage = MutableStateFlow<String?>(null)
    val updateStatusMessage: StateFlow<String?> = _updateStatusMessage.asStateFlow()

    private val _isCheckingUpdates = MutableStateFlow(false)
    val isCheckingUpdates: StateFlow<Boolean> = _isCheckingUpdates.asStateFlow()

    private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private var generationJob: Job? = null
    private var prewarmedUriString: String? = null
    private var prewarmDeferred: Deferred<PreparedMediaPayload?>? = null
    private var hasSyncedDefaultLanguage = false
    private var hasAutoCheckedUpdates = false
    private var pendingNavigateToResult: (() -> Unit)? = null

    init {
        viewModelScope.launch {
            val loadedConfig = configRepository.loadInitial()
            maintenanceManager.runStartupMaintenance(loadedConfig)
        }
        viewModelScope.launch {
            postDao.observeAllPosts().collect { list ->
                _savedPosts.value = list.map { it.toDomain() }
            }
        }
        viewModelScope.launch {
            prefs.settings.collect { s ->
                if (!hasSyncedDefaultLanguage) {
                    _selectedLanguage.value = s.defaultLanguage
                    hasSyncedDefaultLanguage = true
                }
                repository.syncProfileSettings(s, preferredPlatform = _selectedPlatform.value)
            }
        }
        if (!hasAutoCheckedUpdates && BuildConfig.GITHUB_REPOSITORY.contains("/")) {
            hasAutoCheckedUpdates = true
            checkForUpdates(silent = true)
        }
        refreshConnectivity()
    }

    fun refreshConnectivity() {
        _isOffline.value = !MediaHelper.isNetworkAvailable(getApplication())
    }

    fun selectPlatform(platform: SocialPlatform) {
        _selectedPlatform.value = platform
        _selectedPlatforms.value = setOf(platform)
        _resultTabPlatform.value = platform
    }

    fun togglePlatformSelection(platform: SocialPlatform) {
        val current = _selectedPlatforms.value.toMutableSet()
        if (platform in current) {
            current.remove(platform)
        } else {
            current.add(platform)
        }
        _selectedPlatforms.value = current
        val nextPrimary = if (_selectedPlatform.value in current) {
            _selectedPlatform.value
        } else {
            current.minByOrNull { it.ordinal } ?: platform
        }
        _selectedPlatform.value = nextPrimary
        _resultTabPlatform.value = nextPrimary
    }

    fun toggleSelectAllPlatforms() {
        if (_selectedPlatforms.value.size == SocialPlatform.entries.size) {
            _selectedPlatforms.value = setOf(_selectedPlatform.value)
        } else {
            _selectedPlatforms.value = SocialPlatform.entries.toSet()
        }
    }

    fun selectResultTab(platform: SocialPlatform) {
        _resultTabPlatform.value = platform
    }

    fun selectLanguage(language: AppLanguage) {
        _selectedLanguage.value = language
    }

    fun updateDefaultLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefs.setDefaultLanguage(language)
            _selectedLanguage.value = language
            _snackbarEvents.emit("Default language set to ${language.displayName}")
        }
    }

    fun updateThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            prefs.setThemeMode(themeMode)
        }
    }

    fun updateAccentColor(accentColor: AccentColorOption) {
        viewModelScope.launch {
            prefs.setAccentColor(accentColor)
        }
    }

    fun selectHookOption(platform: SocialPlatform, selectedHook: String) {
        val bundle = _activeBundle.value ?: return
        val current = bundle.postsByPlatform[platform] ?: return
        val clean = selectedHook.trim()
        if (clean.isBlank() || current.hook == clean) return
        val updatedPost = current.copy(hook = clean)
        val updatedMap = bundle.postsByPlatform.toMutableMap().apply {
            put(platform, updatedPost)
        }
        val updatedBundle = bundle.copy(postsByPlatform = updatedMap)
        _activeBundle.value = updatedBundle
        if (updatedBundle.id > 0L) {
            viewModelScope.launch {
                repository.updateSavedPostAtomic(updatedBundle)
            }
        }
    }

    fun updateIdeaText(text: String) {
        val maxChars = configRepository.config.value.featureFlags.maxIdeaChars
        _ideaText.value = text.take(maxChars)
    }

    fun onMediaPicked(uri: Uri) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            runCatching {
                val (name, isVideo, size) = MediaHelper.inspectMediaMeta(context, uri)
                val durationMs = if (isVideo) MediaHelper.getVideoDurationMs(context, uri) else 0L
                val selection = MediaSelection(
                    uri = uri,
                    displayName = name,
                    isVideo = isVideo,
                    durationMs = durationMs,
                    sizeBytes = size
                )
                val mime = StudioRepository.inferMimeType(context, uri, isVideo)
                repository.recordMediaSelection(selection, mimeType = mime)
                selection
            }.onSuccess { selection ->
                _selectedMedia.value = selection
                startMediaPrewarm(selection)
            }.onFailure { err ->
                Log.e(TAG, "Failed to inspect selected media", err)
                _snackbarEvents.emit("Could not read that file. Please try another photo or video.")
            }
        }
    }

    private fun startMediaPrewarm(selection: MediaSelection) {
        val uriKey = selection.uri.toString()
        val allowVideo = configRepository.config.value.featureFlags.enableVideoAnalysis
        if (selection.isVideo && !allowVideo) {
            prewarmDeferred?.cancel()
            prewarmedUriString = null
            prewarmDeferred = null
            return
        }
        prewarmDeferred?.cancel()
        prewarmedUriString = uriKey
        val appContext = getApplication<Application>()
        prewarmDeferred = viewModelScope.async {
            runCatching { MediaHelper.preparePayload(appContext, selection.uri) }.getOrNull()
        }
    }

    fun clearMedia() {
        prewarmDeferred?.cancel()
        prewarmDeferred = null
        prewarmedUriString = null
        _selectedMedia.value = null
    }

    fun dismissConsentDialog() {
        _showConsentDialog.value = false
        pendingNavigateToResult = null
    }

    fun acceptConsentAndContinue() {
        viewModelScope.launch {
            prefs.setAiConsentAccepted(true)
            _showConsentDialog.value = false
            val callback = pendingNavigateToResult
            pendingNavigateToResult = null
            if (callback != null) {
                startGeneration(variantNumber = 1, onSuccess = callback)
            }
        }
    }

    fun requestGenerate(variantNumber: Int = 1, onSuccess: () -> Unit) {
        refreshConnectivity()
        if (_isOffline.value) {
            _generationState.value = GenerationState.Error(
                "You appear to be offline. Connect to the internet to generate with AI."
            )
            return
        }

        if (_selectedPlatforms.value.isEmpty()) {
            _generationState.value = GenerationState.Error(
                "Please select at least one platform to generate for."
            )
            return
        }

        if (_selectedMedia.value == null && _ideaText.value.isBlank()) {
            _generationState.value = GenerationState.Error(
                "Please choose a photo/video or write a short post idea first."
            )
            return
        }

        if (!settings.value.aiConsentAccepted) {
            pendingNavigateToResult = onSuccess
            _showConsentDialog.value = true
            return
        }

        startGeneration(variantNumber = variantNumber, onSuccess = onSuccess)
    }

    private fun startGeneration(variantNumber: Int, onSuccess: () -> Unit) {
        generationJob?.cancel()
        _rulesCheckState.value = RulesCheckState.Idle
        generationJob = viewModelScope.launch {
            _generationState.value = GenerationState.Running("Starting creator engine...", 0.08f)
            try {
                val context = getApplication<Application>()
                val mediaSel = _selectedMedia.value
                val allowVideo = configRepository.config.value.featureFlags.enableVideoAnalysis
                val preparedMedia = if (mediaSel != null && (!mediaSel.isVideo || allowVideo)) {
                    val uriKey = mediaSel.uri.toString()
                    val cached = if (prewarmedUriString == uriKey) prewarmDeferred?.await() else null
                    cached ?: run {
                        _generationState.value = GenerationState.Running(
                            if (mediaSel.isVideo) "Sampling key frames from video..." else "Optimizing photo...",
                            0.16f
                        )
                        MediaHelper.preparePayload(context, mediaSel.uri)
                    }
                } else {
                    null
                }

                val targets = _selectedPlatforms.value
                    .sortedBy { it.ordinal }
                    .ifEmpty { listOf(_selectedPlatform.value) }
                val primary = if (_selectedPlatform.value in targets) _selectedPlatform.value else targets.first()
                val matchedPreset = VideoNichePreset.entries.firstOrNull { it.matchesText(_ideaText.value) }?.id

                val bundle = aiProvider.generatePostBundle(
                    media = preparedMedia,
                    mediaUriString = mediaSel?.uri?.toString(),
                    primaryPlatform = primary,
                    targetPlatforms = targets,
                    language = _selectedLanguage.value,
                    idea = _ideaText.value,
                    variantNumber = variantNumber,
                    onStage = { step, progress ->
                        _generationState.value = GenerationState.Running(step, progress)
                    }
                )

                repository.recordGenerationProject(
                    bundle = bundle,
                    targetPlatforms = targets,
                    nichePresetId = matchedPreset,
                    mediaSelection = mediaSel,
                    preparedMedia = preparedMedia
                )

                _activeBundle.value = bundle
                _resultTabPlatform.value = if (_resultTabPlatform.value in bundle.postsByPlatform) {
                    _resultTabPlatform.value
                } else {
                    bundle.primaryPlatform
                }
                _generationState.value = GenerationState.Idle
                onSuccess()
            } catch (e: CancellationException) {
                _generationState.value = GenerationState.Idle
                throw e
            } catch (e: AiQuotaException) {
                maintenanceManager.recordAiFailure("generatePostBundle", "quota_exceeded", 0)
                _generationState.value = GenerationState.Error(e.message, isQuotaError = true)
            } catch (e: Exception) {
                Log.e(TAG, "Post generation failed", e)
                maintenanceManager.recordAiFailure("generatePostBundle", e.javaClass.simpleName, 0)
                _generationState.value = GenerationState.Error(
                    e.localizedMessage ?: "Generation failed. Please try again."
                )
            }
        }
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        generationJob = null
        _generationState.value = GenerationState.Idle
        viewModelScope.launch { _snackbarEvents.emit("Generation cancelled") }
    }

    fun tryAnotherVersion(onDone: () -> Unit = {}) {
        val current = _activeBundle.value ?: return
        val nextVariant = current.variantNumber + 1
        _selectedPlatforms.value = current.postsByPlatform.keys.ifEmpty { setOf(current.primaryPlatform) }
        _selectedPlatform.value = _resultTabPlatform.value
        if (_ideaText.value.isBlank() && current.userIdea.isNotBlank()) {
            _ideaText.value = current.userIdea
        }
        requestGenerate(variantNumber = nextVariant, onSuccess = onDone)
    }

    fun clearGenerationError() {
        if (_generationState.value is GenerationState.Error) {
            _generationState.value = GenerationState.Idle
        }
    }

    fun clearRulesError() {
        if (_rulesCheckState.value is RulesCheckState.Error) {
            _rulesCheckState.value = RulesCheckState.Idle
        }
    }

    fun saveActivePost() {
        val bundle = _activeBundle.value ?: return
        viewModelScope.launch {
            runCatching {
                val targets = bundle.postsByPlatform.keys.toList().ifEmpty { listOf(bundle.primaryPlatform) }
                val matchedPreset = VideoNichePreset.entries.firstOrNull { it.matchesText(bundle.userIdea) }?.id
                val saved = repository.saveGeneratedBundleAtomic(
                    bundle = bundle,
                    targetPlatforms = targets,
                    nichePresetId = matchedPreset,
                    mediaSelection = _selectedMedia.value
                )
                _activeBundle.value = saved
            }.onSuccess {
                _snackbarEvents.emit("Post saved locally on this device")
            }.onFailure { err ->
                Log.e(TAG, "Failed to save post", err)
                _snackbarEvents.emit("Could not save post.")
            }
        }
    }

    fun openSavedPost(bundle: GeneratedPostBundle) {
        _activeBundle.value = bundle
        _selectedPlatform.value = bundle.primaryPlatform
        _selectedPlatforms.value = bundle.postsByPlatform.keys.ifEmpty { setOf(bundle.primaryPlatform) }
        _resultTabPlatform.value = bundle.primaryPlatform
        _selectedLanguage.value = bundle.language
        _ideaText.value = bundle.userIdea
        _rulesCheckState.value = RulesCheckState.Idle
    }

    fun deleteSavedPost(id: Long) {
        viewModelScope.launch {
            repository.deleteSavedPost(id)
            if (_activeBundle.value?.id == id) {
                _activeBundle.value = null
            }
            _snackbarEvents.emit("Saved post deleted")
        }
    }

    fun runRulesCheck() {
        val bundle = _activeBundle.value ?: return
        val platform = _resultTabPlatform.value
        val content = bundle.postsByPlatform[platform] ?: return

        refreshConnectivity()
        if (_isOffline.value) {
            _rulesCheckState.value = RulesCheckState.Error(
                "You appear to be offline. Connect to the internet to run the rules estimate."
            )
            return
        }

        viewModelScope.launch {
            _rulesCheckState.value = RulesCheckState.Loading
            try {
                val preparedMedia = bundle.mediaUriString?.let { uriStr ->
                    val cached = if (prewarmedUriString == uriStr) prewarmDeferred?.await() else null
                    cached ?: runCatching {
                        MediaHelper.preparePayload(getApplication(), Uri.parse(uriStr))
                    }.getOrNull()
                }
                val result = aiProvider.checkRules(
                    post = content,
                    language = bundle.language,
                    userIdea = bundle.userIdea,
                    media = preparedMedia
                )
                val updated = bundle.copy(rulesCheck = result)
                _activeBundle.value = updated
                if (updated.id > 0L) {
                    repository.updateSavedPostAtomic(updated)
                }
                _rulesCheckState.value = RulesCheckState.Idle
            } catch (e: CancellationException) {
                _rulesCheckState.value = RulesCheckState.Idle
                throw e
            } catch (e: AiQuotaException) {
                maintenanceManager.recordAiFailure("checkRules", "quota_exceeded", 0)
                _rulesCheckState.value = RulesCheckState.Error(e.message, isQuotaError = true)
            } catch (e: Exception) {
                Log.e(TAG, "Rules check failed", e)
                maintenanceManager.recordAiFailure("checkRules", e.javaClass.simpleName, 0)
                _rulesCheckState.value = RulesCheckState.Error(
                    e.localizedMessage ?: "Rules estimate failed. Please try again."
                )
            }
        }
    }

    fun fixIssueWithAi(issue: RuleIssue?) {
        val bundle = _activeBundle.value ?: return
        val rules = bundle.rulesCheck ?: return
        val platform = _resultTabPlatform.value
        val content = bundle.postsByPlatform[platform] ?: return
        val targets = if (issue != null) listOf(issue) else rules.issues.filter { !it.isFixed }
        if (targets.isEmpty()) return

        refreshConnectivity()
        if (_isOffline.value) {
            _rulesCheckState.value = RulesCheckState.Error(
                "You appear to be offline. Connect to the internet to fix with AI."
            )
            return
        }

        viewModelScope.launch {
            _rulesCheckState.value = RulesCheckState.Fixing(issue?.id)
            try {
                val fixedContent = aiProvider.fixIssuesWithAi(
                    post = content,
                    language = bundle.language,
                    issuesToFix = targets
                )
                val fixedIds = targets.map { it.id }.toSet()
                val updatedIssues = rules.issues.map { item ->
                    if (item.id in fixedIds) item.copy(isFixed = true) else item
                }
                val allFixed = updatedIssues.all { it.isFixed }
                val updatedRules = rules.copy(
                    status = if (allFixed) RuleStatus.LOOKS_OK else rules.status,
                    summary = if (allFixed) {
                        "Suggested fixes applied. Re-run check anytime for a fresh estimate."
                    } else {
                        rules.summary
                    },
                    issues = updatedIssues
                )
                val updatedMap = bundle.postsByPlatform.toMutableMap().apply {
                    put(platform, fixedContent)
                }
                val updatedBundle = bundle.copy(
                    postsByPlatform = updatedMap,
                    rulesCheck = updatedRules
                )
                _activeBundle.value = updatedBundle
                if (updatedBundle.id > 0L) {
                    repository.updateSavedPostAtomic(updatedBundle)
                }
                _rulesCheckState.value = RulesCheckState.Idle
                _snackbarEvents.emit("AI updated your ${platform.displayName} draft")
            } catch (e: CancellationException) {
                _rulesCheckState.value = RulesCheckState.Idle
                throw e
            } catch (e: AiQuotaException) {
                maintenanceManager.recordAiFailure("fixIssuesWithAi", "quota_exceeded", 0)
                _rulesCheckState.value = RulesCheckState.Error(e.message, isQuotaError = true)
            } catch (e: Exception) {
                Log.e(TAG, "Fix with AI failed", e)
                maintenanceManager.recordAiFailure("fixIssuesWithAi", e.javaClass.simpleName, 0)
                _rulesCheckState.value = RulesCheckState.Error(
                    e.localizedMessage ?: "Could not apply AI fix."
                )
            }
        }
    }

    fun applyConfirmedAiFieldChange(change: PendingFieldChange): String {
        return when (change.field) {
            EditableField.IDEA -> {
                _ideaText.value = change.newValue
                "Post idea updated"
            }
            EditableField.LANGUAGE -> {
                val lang = when {
                    change.newValue.contains("roman", true) -> AppLanguage.ROMAN_URDU
                    change.newValue.contains("urdu", true) || change.newValue.contains("اردو") -> AppLanguage.URDU
                    else -> AppLanguage.ENGLISH
                }
                _selectedLanguage.value = lang
                "Language switched to ${lang.displayName}"
            }
            EditableField.HOOK,
            EditableField.SCRIPT,
            EditableField.CAPTION,
            EditableField.HASHTAGS -> {
                val bundle = _activeBundle.value
                if (bundle == null) {
                    _ideaText.value = change.newValue
                    "Saved into Post Idea (no generated draft open)"
                } else {
                    val platform = _resultTabPlatform.value
                    val current = bundle.postsByPlatform[platform] ?: return "No active post to edit"
                    val updatedPost = when (change.field) {
                        EditableField.HOOK -> current.copy(hook = change.newValue)
                        EditableField.SCRIPT -> current.copy(script = change.newValue)
                        EditableField.CAPTION -> current.copy(titleOrCaption = change.newValue)
                        EditableField.HASHTAGS -> current.copy(
                            hashtags = change.newValue.split(Regex("[\\s,]+"))
                                .map { it.trim() }
                                .filter { it.isNotBlank() }
                        )
                        EditableField.IDEA, EditableField.LANGUAGE -> current
                    }
                    val updatedMap = bundle.postsByPlatform.toMutableMap().apply {
                        put(platform, updatedPost)
                    }
                    val updatedBundle = bundle.copy(postsByPlatform = updatedMap)
                    _activeBundle.value = updatedBundle
                    if (updatedBundle.id > 0L) {
                        viewModelScope.launch {
                            repository.updateSavedPostAtomic(updatedBundle)
                        }
                    }
                    "${change.field.label} updated for ${platform.displayName}"
                }
            }
        }
    }

    fun buildScreenContext(currentRoute: String): ScreenContextSnapshot {
        val bundle = _activeBundle.value
        val activeTab = _resultTabPlatform.value
        val activeContent: PlatformPostContent? = bundle?.postsByPlatform?.get(activeTab)
        return when (currentRoute) {
            "platform" -> ScreenContextSnapshot(
                screenName = "Platform",
                summary = "Screen: Platform chooser. Selected platforms: ${_selectedPlatforms.value.sortedBy { it.ordinal }.joinToString(", ") { it.displayName }}. Saved posts count: ${_savedPosts.value.size}."
            )
            "upload" -> ScreenContextSnapshot(
                screenName = "Upload",
                summary = "Screen: Upload. Target platforms: ${_selectedPlatforms.value.sortedBy { it.ordinal }.joinToString(", ") { it.displayName }}. Language: ${_selectedLanguage.value.displayName}. Media: ${_selectedMedia.value?.displayName ?: "none"}. Idea: ${_ideaText.value.ifBlank { "empty" }}."
            )
            "result" -> ScreenContextSnapshot(
                screenName = "Result (${activeTab.displayName})",
                summary = buildString {
                    appendLine("Screen: Result tab ${activeTab.displayName} (Language: ${bundle?.language?.displayName ?: _selectedLanguage.value.displayName}).")
                    if (activeContent != null) {
                        appendLine("Hook: ${activeContent.hook}")
                        appendLine("Script: ${activeContent.script}")
                        appendLine("Caption: ${activeContent.titleOrCaption}")
                        appendLine("Hashtags: ${activeContent.hashtags.joinToString(" ")}")
                        appendLine("Music mood: ${activeContent.songMood}")
                    }
                }.trim()
            )
            "rules" -> ScreenContextSnapshot(
                screenName = "Rules Check",
                summary = buildString {
                    val rules = bundle?.rulesCheck
                    appendLine("Screen: Rules Check for ${activeTab.displayName}.")
                    if (rules != null) {
                        appendLine("Status: ${rules.status.label}. Summary: ${rules.summary}")
                        rules.issues.forEach { issue ->
                            appendLine("- [${issue.timestamp}] ${issue.reason} (Rule: ${issue.relatedRule})")
                        }
                    } else {
                        appendLine("No check completed yet.")
                    }
                }.trim()
            )
            else -> ScreenContextSnapshot(
                screenName = "My Posts & Settings",
                summary = "Screen: My Posts & Settings. Saved posts: ${_savedPosts.value.size}. Default language: ${settings.value.defaultLanguage.displayName}."
            )
        }
    }

    fun saveRobotPosition(xFraction: Float, yFraction: Float) {
        viewModelScope.launch {
            prefs.saveRobotPosition(xFraction, yFraction)
        }
    }

    fun checkForUpdates(silent: Boolean = false, onUpdateFound: () -> Unit = {}) {
        val parts = BuildConfig.GITHUB_REPOSITORY.split("/", limit = 2)
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            if (!silent) {
                _updateStatusMessage.value = "Update checks activate automatically in GitHub Actions release builds."
            }
            return
        }
        val owner = parts[0].trim()
        val repo = parts[1].trim()

        refreshConnectivity()
        if (_isOffline.value) {
            if (!silent) {
                _updateStatusMessage.value = "You appear to be offline. Connect to the internet to check for updates."
            }
            return
        }

        viewModelScope.launch {
            _isCheckingUpdates.value = true
            if (!silent) _updateStatusMessage.value = null
            runCatching { configRepository.syncOptionalGitHubConfig(owner, repo) }
            val res = updateManager.checkLatestRelease(owner, repo)
            _isCheckingUpdates.value = false
            res.onSuccess { info ->
                _updateInfo.value = info
                if (info != null) {
                    onUpdateFound()
                }
                if (!silent) {
                    _updateStatusMessage.value = if (info != null) {
                        "Update available: ${info.versionName}"
                    } else {
                        "You're on the latest published version (${BuildConfig.VERSION_NAME})."
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "Update check failed", err)
                if (!silent) {
                    _updateStatusMessage.value = err.localizedMessage ?: "Could not check GitHub releases."
                }
            }
        }
    }

    fun dismissUpdateBanner() {
        _updateInfo.value = null
        _downloadState.value = DownloadState.Idle
    }

    fun startUpdateDownload() {
        val info = _updateInfo.value ?: return
        refreshConnectivity()
        if (_isOffline.value) {
            _downloadState.value = DownloadState.Error(
                "You appear to be offline. Connect to the internet to download the update."
            )
            return
        }
        viewModelScope.launch {
            _downloadState.value = DownloadState.Downloading(0, 0L, info.apkSizeBytes)
            updateManager.downloadApk(getApplication(), info).collect { state ->
                _downloadState.value = state
            }
        }
    }

    fun installDownloadedUpdate(filePath: String) {
        val launched = updateManager.launchInstaller(getApplication(), filePath)
        if (!launched) {
            viewModelScope.launch {
                _snackbarEvents.emit("Allow 'Install unknown apps' in Settings, then tap Install again.")
            }
        }
    }

    fun deleteAllData(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllUserDataAtomic()
            prefs.clearAll()
            _activeBundle.value = null
            _selectedMedia.value = null
            _ideaText.value = ""
            _selectedLanguage.value = AppLanguage.ENGLISH
            _generationState.value = GenerationState.Idle
            _rulesCheckState.value = RulesCheckState.Idle
            _updateInfo.value = null
            _downloadState.value = DownloadState.Idle
            _snackbarEvents.emit("All local data deleted")
            onComplete()
        }
    }
}
