package com.rivocaption.editor

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import android.os.SystemClock
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.ConsentInformation
import com.google.android.ump.UserMessagingPlatform
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.core.content.ContextCompat
import androidx.compose.runtime.livedata.observeAsState
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@UnstableApi
class MainActivity : ComponentActivity() {
    private var adsReady by mutableStateOf(false)
    private var privacyOptionRequired by mutableStateOf(false)
    private var mobileAdsInitialized = false
    private lateinit var playUpdateGate: RivoPlayUpdateGate
    private var interstitial: InterstitialAd? = null
    private var interstitialLoading = false
    private var interstitialLoadedAtElapsedMs = 0L
    private var completedExports = 0
    private var hasShownInterstitialBefore = false
    private var lastInterstitialAtMs = 0L
    private val interstitialPrefs by lazy(LazyThreadSafetyMode.NONE) {
        getSharedPreferences("rivocaption_interstitial_frequency", MODE_PRIVATE)
    }

    override fun attachBaseContext(newBase: Context) {
        // This also scopes native string resources, including About and
        // notification permission UI, to the chosen app language.
        val language = RivoUiLanguageStore.read(newBase)
        val locale = Locale.forLanguageTag(language.code)
        val configuration = Configuration(newBase.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        super.attachBaseContext(newBase.createConfigurationContext(configuration))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the frequency cap across Activity recreation and application restarts.
        completedExports = interstitialPrefs.getInt("exports_since_ad", 0)
            .coerceIn(0, RivoInterstitialPolicy.MAX_TRACKED_EXPORTS)
        lastInterstitialAtMs = interstitialPrefs.getLong("last_ad_shown_ms", 0L)
        // Preserve the history of previous releases which only recorded the last ad time.
        hasShownInterstitialBefore = interstitialPrefs.getBoolean(
            "has_shown_interstitial", lastInterstitialAtMs > 0L
        )
        RivoNotifications.createChannels(this)
        // Register launcher before the activity enters STARTED state.
        val updateLauncher = registerForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult()
        ) { result -> playUpdateGate.onUpdateResult(result.resultCode) }
        playUpdateGate = RivoPlayUpdateGate(this, updateLauncher)
        setContent {
            val uiLanguage = remember { RivoUiLanguageStore.read(this) }
            // Render all in-app screens under one selected UI locale.
            CompositionLocalProvider(
                LocalRivoUiLanguage provides uiLanguage,
                LocalLayoutDirection provides if (uiLanguage == RivoUiLanguage.AR)
                    LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
            RivoCaptionApp(
                uiLanguage = uiLanguage,
                onUiLanguage = { selected ->
                    if (selected != uiLanguage) {
                        RivoUiLanguageStore.write(this, selected)
                        recreate() // All native resources and Compose UI change together.
                    }
                },
                showAds = adsReady,
                privacyOptionRequired = privacyOptionRequired,
                onPrivacyOptions = {
                    UserMessagingPlatform.showPrivacyOptionsForm(this) {
                        val current = UserMessagingPlatform.getConsentInformation(this)
                        privacyOptionRequired =
                            current.privacyOptionsRequirementStatus ==
                                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                        // The existing banner remains governed by UMP as before.
                        adsReady = current.canRequestAds() && mobileAdsInitialized
                        // Never reuse an interstitial cached under revoked consent.
                        if (!current.canRequestAds()) {
                            interstitial = null
                            interstitialLoadedAtElapsedMs = 0L
                        } else if (mobileAdsInitialized) {
                            preloadInterstitial()
                        }
                    }
                },
                onSuccessfulExport = { onVideoExportCompleted() }
            )
            if (playUpdateGate.required) {
                // Google Play decides whether an update exists, not a local
                // version constant. The non-dismissible dialog keeps editing
                // blocked online, but the gate lifts it when offline.
                MaterialTheme {
                    AlertDialog(
                        onDismissRequest = {},
                        title = { Text(ui("RivoCaption update required")) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(ui(playUpdateGate.status))
                                Text(ui("A newer version is available on Google Play. Update it to continue. You can use the app offline."))
                                if (playUpdateGate.updateVersion > 0) {
                                    Text(ui("Google Play version: ") +
                                        playUpdateGate.updateVersion,
                                        style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        },
                        confirmButton = {
                            Button(onClick = { playUpdateGate.updateNow() }) {
                                Text(if (playUpdateGate.immediateAllowed)
                                    "Update now" else "Open Google Play")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { finish() }) { Text(ui("Exit")) }
                        },
                        properties = DialogProperties(
                            dismissOnBackPress = false,
                            dismissOnClickOutside = false
                        )
                    )
                }
            }
            }
        }
        if (BuildConfig.ADMOB_ENABLED) requestAdConsent()
    }

    override fun onStart() {
        super.onStart()
        playUpdateGate.start()
    }

    override fun onResume() {
        super.onResume()
        playUpdateGate.resume()
    }

    override fun onPause() {
        playUpdateGate.pause()
        super.onPause()
    }

    override fun onStop() {
        playUpdateGate.stop()
        super.onStop()
    }

    private fun requestAdConsent() {
        val info = UserMessagingPlatform.getConsentInformation(this)
        val params = ConsentRequestParameters.Builder().build()
        fun refreshUiAndStartIfEligible() {
            privacyOptionRequired =
                info.privacyOptionsRequirementStatus ==
                    ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
            // Render the real ad units only when UMP allows requests.
            adsReady = info.canRequestAds() && mobileAdsInitialized
            if (info.canRequestAds() && !mobileAdsInitialized) {
                mobileAdsInitialized = true
                MobileAds.initialize(this) {
                    runOnUiThread { preloadInterstitial() }
                }
                adsReady = true
            }
        }
        info.requestConsentInfoUpdate(this, params, {
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(this) {
                refreshUiAndStartIfEligible()
            }
            // Allowed for returning users whose valid consent remains usable.
            refreshUiAndStartIfEligible()
        }, {
            // On network errors, serve ads only if UMP already has a valid status.
            refreshUiAndStartIfEligible()
        })
    }

    private fun preloadInterstitial() {
        if (!adsReady || !mobileAdsInitialized ||
            !UserMessagingPlatform.getConsentInformation(this).canRequestAds() ||
            interstitialLoading || BuildConfig.ADMOB_INTERSTITIAL_ID.isBlank()) return

        // AdMob interstitials expire: never reuse an hour-old full-screen ad.
        if (interstitial != null) {
            if (RivoInterstitialPolicy.loadedAdIsFresh(
                    interstitialLoadedAtElapsedMs, SystemClock.elapsedRealtime()
                )) return
            interstitial = null
            interstitialLoadedAtElapsedMs = 0L
        }
        interstitialLoading = true
        InterstitialAd.load(
            this, BuildConfig.ADMOB_INTERSTITIAL_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialLoading = false
                    if (!adsReady ||
                        !UserMessagingPlatform.getConsentInformation(this@MainActivity).canRequestAds()) {
                        interstitial = null
                        interstitialLoadedAtElapsedMs = 0L
                        return
                    }
                    interstitial = ad
                    interstitialLoadedAtElapsedMs = SystemClock.elapsedRealtime()
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialLoading = false
                    interstitial = null
                    interstitialLoadedAtElapsedMs = 0L
                    // Ads are optional; retry on a later successful export, never loop.
                }
            }
        )
    }

    private fun onVideoExportCompleted() {
        // Show only at the natural break AFTER a saved MP4, never on launch or app exit.
        if (!adsReady || !UserMessagingPlatform.getConsentInformation(this).canRequestAds()) return

        completedExports = (completedExports + 1)
            .coerceAtMost(RivoInterstitialPolicy.MAX_TRACKED_EXPORTS)
        interstitialPrefs.edit().putInt("exports_since_ad", completedExports).apply()
        if (!RivoInterstitialPolicy.mayShowAfterExport(
                completedExports, hasShownInterstitialBefore,
                lastInterstitialAtMs, System.currentTimeMillis()
            )) return

        val ad = interstitial
        if (ad == null || !RivoInterstitialPolicy.loadedAdIsFresh(
                interstitialLoadedAtElapsedMs, SystemClock.elapsedRealtime()
            )) {
            interstitial = null
            interstitialLoadedAtElapsedMs = 0L
            preloadInterstitial()
            // A missing ad must never block or delay an exported video.
            return
        }

        // InterstitialAd is one-shot; preload a replacement after dismissal.
        interstitial = null
        interstitialLoadedAtElapsedMs = 0L
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                completedExports = 0
                hasShownInterstitialBefore = true
                lastInterstitialAtMs = System.currentTimeMillis()
                interstitialPrefs.edit()
                    .putBoolean("has_shown_interstitial", true)
                    .putInt("exports_since_ad", 0)
                    .putLong("last_ad_shown_ms", lastInterstitialAtMs)
                    .apply()
            }

            override fun onAdDismissedFullScreenContent() {
                preloadInterstitial()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                // Keep the count if the ad never became visible.
                preloadInterstitial()
            }
        }
        try {
            ad.show(this)
        } catch (_: RuntimeException) {
            preloadInterstitial()
        }
    }
}

private val purple = Color(0xFFB8A0F9)
private val gold = Color(0xFFF7E071)

@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
private fun RivoCaptionApp(
    uiLanguage: RivoUiLanguage,
    onUiLanguage: (RivoUiLanguage) -> Unit,
    showAds: Boolean,
    privacyOptionRequired: Boolean,
    onPrivacyOptions: () -> Unit,
    onSuccessfulExport: () -> Unit
) {
    val context = LocalContext.current
    val store = remember { ProjectStorage(context.applicationContext) }
    val previous = remember { store.load() }
    var videoUri by remember { mutableStateOf(previous?.uri?.takeIf { it.isNotBlank() }?.let(Uri::parse)) }
    val captions = remember {
        mutableStateListOf<Caption>().apply { addAll(previous?.captions.orEmpty()) }
    }
    val originalCaptions = remember {
        mutableStateListOf<Caption>().apply { addAll(previous?.originalCaptions.orEmpty()) }
    }
    var captionStyle by remember {
        mutableStateOf(CaptionStyle.safeFrom(previous?.style))
    }
    var captionAppearance by remember {
        mutableStateOf(previous?.appearance?.sanitized() ?: CaptionAppearance())
    }
    var outputResolution by remember { mutableStateOf(VideoResolution.ORIGINAL) }
    var projectMenu by remember { mutableStateOf(false) }
    var studioTab by remember { mutableStateOf(StudioPanel.AI) }
    var settingsOpen by remember { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }
    var languageMenuOpen by remember { mutableStateOf(false) }
    var previewExpanded by remember { mutableStateOf(false) }
    var translationExpanded by remember { mutableStateOf(false) }
    var seekTargetMs by remember { mutableStateOf<Long?>(null) }
    var recentProjects by remember { mutableStateOf(store.listProjects()) }
    val snackbars = remember { SnackbarHostState() }
    var positionMs by remember { mutableLongStateOf(0L) }
    var editCaption by remember { mutableStateOf<Caption?>(null) }
    var newCaption by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var renderSession by remember { mutableStateOf<Transformer?>(null) }
    var renderActive by remember { mutableStateOf(false) }
    var renderProgress by remember { mutableIntStateOf(0) }
    var renderKnownProgress by remember { mutableStateOf(false) }
    var renderPhase by remember { mutableStateOf("Preparing video") }
    var renderStartedAtMs by remember { mutableLongStateOf(0L) }
    var renderElapsedMs by remember { mutableLongStateOf(0L) }
    var renderEtaMs by remember { mutableStateOf<Long?>(null) }
    var renderSaveJob by remember { mutableStateOf<Job?>(null) }
    var renderRunId by remember { mutableLongStateOf(0L) }
    val scope = rememberCoroutineScope()
    val speechManager = remember { SpeechModelManager(context.applicationContext) }
    val whisperStore = remember { WhisperModelStore(context.applicationContext) }
    val speechBackup = remember { SpeechModelBackup(context.applicationContext) }
    var backupBusy by remember { mutableStateOf(false) }
    var backupPercent by remember { mutableIntStateOf(0) }
    var backupModel by remember { mutableStateOf<SpeechModelSpec?>(null) }
    var speechBusy by remember { mutableStateOf(false) }
    var speechProgress by remember { mutableIntStateOf(0) }
    var speechPhase by remember { mutableStateOf("") }
    var whisperEtaMs by remember { mutableStateOf<Long?>(null) }
    var whisperElapsedMs by remember { mutableLongStateOf(0L) }
    var whisperStartedAtMs by remember { mutableLongStateOf(0L) }
    var speechConsentDialog by remember { mutableStateOf(false) }
    var speechJob by remember { mutableStateOf<Job?>(null) }
    // Whisper runs in a separate foreground process, not in rememberCoroutineScope.
    val taskStore = remember { WhisperTaskStore(context.applicationContext) }
    val checkpointStore = remember { WhisperCheckpointStore(context.applicationContext) }
    var whisperTask by remember { mutableStateOf(taskStore.read()) }
    var exitDuringWhisper by remember { mutableStateOf(false) }
    var cancelWhisperPrompt by remember { mutableStateOf(false) }
    var cancelThenLeave by remember { mutableStateOf(false) }
    var lastAppliedWhisperId by remember { mutableStateOf<String?>(null) }
    val videoWhisperTask = whisperTask?.takeIf {
        it.videoUri == videoUri?.toString()
    }
    fun sendWhisperAction(action: String) {
        val service = Intent(context.applicationContext, WhisperRecognitionService::class.java)
            .setAction(action)
        if (action == WhisperAsrIpc.ACTION_START ||
            action == WhisperAsrIpc.ACTION_RESUME) {
            ContextCompat.startForegroundService(context.applicationContext, service)
        } else context.applicationContext.startService(service)
    }
    fun resumeWhisper() {
        val job = taskStore.read() ?: return
        if (!job.paused() || job.videoUri != videoUri?.toString()) return
        val next = job.copy(state = "QUEUED", phase = "Resuming saved transcription")
        taskStore.save(next)
        whisperTask = next
        speechBusy = true
        status = null // Old model-download notices are irrelevant once Whisper resumes.
        speechPhase = next.phase
        sendWhisperAction(WhisperAsrIpc.ACTION_RESUME)
    }
    fun pauseWhisper() {
        sendWhisperAction(WhisperAsrIpc.ACTION_PAUSE)
    }
    fun cancelWhisper() {
        sendWhisperAction(WhisperAsrIpc.ACTION_CANCEL)
    }
    fun leaveToBackground() {
        (context as? Activity)?.moveTaskToBack(true)
    }
    // Unlike the old Compose-scoped job, this poll reconnects to an in-flight
    // foreground service even after Activity recreation or editor relaunch.
    LaunchedEffect(videoUri) {
        while (true) {
            var latest = taskStore.read()
            // A terminated Android service leaves the last durable state as
            // RUNNING. Detect the missing heartbeat and offer Resume rather
            // than leaving the UI stuck on an eternal progress bar.
            if (latest?.active() == true &&
                System.currentTimeMillis() - latest.updatedAt > 30_000L) {
                val interrupted = latest.copy(state = "INTERRUPTED",
                    phase = "Interrupted by Android. Resume from the saved part.")
                taskStore.save(interrupted)
                latest = interrupted
            }
            if (latest != null) {
                whisperTask = latest
                if (latest.videoUri == videoUri?.toString()) {
                    if (speechJob == null) {
                        speechBusy = latest.active()
                        speechProgress = latest.percent
                        speechPhase = latest.phase
                        whisperEtaMs = latest.remainingMs
                        whisperElapsedMs =
                            (System.currentTimeMillis() - latest.startedAtMs)
                                .coerceAtLeast(0L)
                    }
                    if (latest.state == "COMPLETED" &&
                        latest.id != lastAppliedWhisperId) {
                        val finished = checkpointStore.read(latest.id)
                        if (finished?.complete == true) {
                            // Save to the existing project archive before marking consumed.
                            val cleaned = finished.captions
                            if (cleaned.isNotEmpty()) {
                                store.save(SavedProject(latest.videoUri, cleaned, emptyList(),
                                    captionStyle.name, captionAppearance.sanitized()))
                            }
                            // Whisper can return no segments with a mismatched
                            // language or silent audio. Never silently erase
                            // existing captions in that case.
                            if (cleaned.isNotEmpty()) {
                                captions.clear()
                                originalCaptions.clear()
                                captions.addAll(cleaned)
                            }
                            lastAppliedWhisperId = latest.id
                            taskStore.save(latest.copy(state = "COMPLETED_APPLIED"))
                            whisperTask = taskStore.read()
                            studioTab = StudioPanel.CAPTIONS
                            status = if (cleaned.isEmpty())
                                "Whisper completed but recognized no speech. " +
                                    "Try Auto / Darija or a lighter speech model."
                            else "Transcription recovered and saved · " +
                                cleaned.size + " caption segments"
                        }
                    }
                }
            }
            delay(650L)
        }
    }
    BackHandler(enabled = whisperTask?.active() == true) {
        exitDuringWhisper = true
    }
    var whisperMode by remember { mutableStateOf(true) }
    val transcriptionPrefs = remember(context) {
        context.applicationContext.getSharedPreferences(
            "rivocaption_transcription", android.content.Context.MODE_PRIVATE
        )
    }
    var speechProfile by remember {
        mutableStateOf(
            runCatching {
                SpeechCatalog.profile(
                    transcriptionPrefs.getString("spoken_language", "auto") ?: "auto")
            }.getOrDefault(SpeechCatalog.profile("auto"))
        )
    }
    LaunchedEffect(speechProfile) {
        transcriptionPrefs.edit()
            .putString("spoken_language", speechProfile.code).apply()
    }
    var whisperQuality by remember {
        mutableStateOf(
            runCatching {
                WhisperQuality.valueOf(
                    transcriptionPrefs.getString("whisper_quality", "ACCURATE")
                        ?: "ACCURATE"
                )
            }.getOrDefault(WhisperQuality.ACCURATE)
        )
    }
    LaunchedEffect(whisperQuality) {
        transcriptionPrefs.edit().putString(
            "whisper_quality", whisperQuality.name
        ).apply()
    }
    var whisperPerformance by remember {
        mutableStateOf(WhisperPerformanceOptions(
            skipSilentChunks = transcriptionPrefs.getBoolean("skip_silent_chunks", false),
            adaptiveThreads = transcriptionPrefs.getBoolean("adaptive_threads", false),
            chunkSeconds = transcriptionPrefs.getInt("chunk_seconds", 20).takeIf {
                it == 10 || it == 20 || it == 30
            } ?: 20
        ))
    }
    LaunchedEffect(whisperPerformance) {
        transcriptionPrefs.edit()
            .putBoolean("skip_silent_chunks", whisperPerformance.skipSilentChunks)
            .putBoolean("adaptive_threads", whisperPerformance.adaptiveThreads)
            .putInt("chunk_seconds", whisperPerformance.chunkSeconds)
            .apply()
    }
    var whisperDownloadConsent by remember { mutableStateOf(false) }
    val whisperCompatible = remember(context, whisperQuality) {
        WhisperDevicePolicy.compatible(context, whisperQuality)
    }
    var cloudMode by remember { mutableStateOf(false) }
    var cloudConsentDialog by remember { mutableStateOf(false) }
    var speechMenu by remember { mutableStateOf(false) }
    val workManager = remember(context) { WorkManager.getInstance(context.applicationContext) }
    val selectedModelId = speechProfile.model?.id ?: "no-model-selected"
    val whisperWorkSource = remember(workManager, whisperQuality) {
        workManager.getWorkInfosForUniqueWorkLiveData(
            WhisperModelDownloadWorker.uniqueName(whisperQuality)
        )
    }
    val whisperWorkList by whisperWorkSource.observeAsState(emptyList<WorkInfo>())
    val whisperWork = whisperWorkList.firstOrNull {
        it.state == WorkInfo.State.ENQUEUED ||
            it.state == WorkInfo.State.RUNNING ||
            it.state == WorkInfo.State.BLOCKED
    } ?: whisperWorkList.lastOrNull()
    val whisperDownloading = whisperWork?.state == WorkInfo.State.ENQUEUED ||
        whisperWork?.state == WorkInfo.State.RUNNING ||
        whisperWork?.state == WorkInfo.State.BLOCKED
    val whisperDownloadPercent = whisperWork?.progress
        ?.getInt(WhisperModelDownloadWorker.KEY_PERCENT, 0) ?: 0

    val modelWorkSource = remember(workManager, selectedModelId) {
        workManager.getWorkInfosForUniqueWorkLiveData(
            ModelDownloadWorker.uniqueName(selectedModelId)
        )
    }
    val modelWorkList by modelWorkSource.observeAsState(emptyList<WorkInfo>())
    val modelWork = modelWorkList.firstOrNull {
        it.state == WorkInfo.State.ENQUEUED ||
            it.state == WorkInfo.State.RUNNING ||
            it.state == WorkInfo.State.BLOCKED
    } ?: modelWorkList.lastOrNull()
    val modelDownloadActive = modelWork?.state == WorkInfo.State.ENQUEUED ||
        modelWork?.state == WorkInfo.State.RUNNING ||
        modelWork?.state == WorkInfo.State.BLOCKED
    val modelDownloadProgress = modelWork?.progress
        ?.getInt(ModelDownloadWorker.KEY_PERCENT, 0) ?: 0

    // Live elapsed timer continues even while a Whisper JNI chunk is busy.
    LaunchedEffect(speechBusy, whisperStartedAtMs) {
        if (speechBusy && whisperStartedAtMs > 0L) {
            while (speechBusy) {
                whisperElapsedMs = (SystemClock.elapsedRealtime() -
                    whisperStartedAtMs).coerceAtLeast(0L)
                delay(1_000L)
            }
        }
    }
    val requestDownloadNotificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) status = "Download continues in background; notification may be hidden"
    }


    var translationBusy by remember { mutableStateOf(false) }
    var translationProgress by remember { mutableIntStateOf(0) }
    var translationPhase by remember { mutableStateOf("") }
    var translationConsentDialog by remember { mutableStateOf(false) }
    var translationJob by remember { mutableStateOf<Job?>(null) }
    var sourceLanguage by remember { mutableStateOf(OfflineTranslationEngine.languages[0]) }
    var targetLanguage by remember { mutableStateOf(OfflineTranslationEngine.languages[2]) }
    var sourceDropdown by remember { mutableStateOf(false) }
    var targetDropdown by remember { mutableStateOf(false) }

    val saveModelBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val selected = backupModel
        if (uri != null && selected != null && !backupBusy) {
            backupBusy = true
            backupPercent = 0
            scope.launch {
                try {
                    speechBackup.export(selected, uri) { progress ->
                        scope.launch { backupPercent = progress }
                    }
                    status = "Backup saved outside RivoCaption. Keep the ZIP before changing signing keys."
                } catch (error: Exception) {
                    status = "Model backup failed: " + (error.message ?: "unknown error")
                } finally { backupBusy = false }
            }
        }
    }
    val restoreModelBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && !backupBusy) {
            backupBusy = true
            backupPercent = 0
            scope.launch {
                try {
                    val restored = speechBackup.restore(uri) { progress ->
                        scope.launch { backupPercent = progress }
                    }
                    status = if (restored.exists) {
                        restored.model.label + " is already installed; files kept unchanged."
                    } else {
                        restored.model.label + " restored successfully without downloading."
                    }
                } catch (error: Exception) {
                    status = "Model restore failed: " + (error.message ?: "unknown error")
                } finally { backupBusy = false }
            }
        }
    }

    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val retained = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }.isSuccess
            runCatching {
                store.save(SavedProject(videoUri?.toString().orEmpty(),
                    captions.toList(), originalCaptions.toList(),
                    captionStyle.name, captionAppearance.sanitized()))
            }
            videoUri = uri
            studioTab = StudioPanel.AI
            previewExpanded = false
            seekTargetMs = null
            translationJob?.cancel()
            speechJob?.cancel()
            if (renderActive) {
                renderRunId += 1L
                renderSession?.let { VideoExporter.cancel(it) }
                renderSession = null
                renderSaveJob?.cancel()
                renderSaveJob = null
                renderActive = false
                renderEtaMs = null
                renderKnownProgress = false
            }
            originalCaptions.clear()
            captions.clear()
            positionMs = 0L
            status = if (retained) null else
                "Video opened for this session, but the provider did not grant " +
                "persistent access. Re-select it if unavailable after restarting."
        }
    }
    val importSrt = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val imported = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                    ?.use { SubtitleCodec.importSrt(it.readText()) }.orEmpty()
                if (imported.isEmpty()) error("No valid captions found in the SRT file")
                translationJob?.cancel()
                originalCaptions.clear()
                captions.clear()
                captions.addAll(imported)
                studioTab = StudioPanel.CAPTIONS
                status = "Imported " + imported.size + " captions"
            }.onFailure { status = "Import failed: " + (it.message ?: "unknown reason") }
        }
    }
    val exportSrt = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(SubtitleCodec.exportSrt(captions.toList()).toByteArray(Charsets.UTF_8))
                } ?: error("Could not open destination")
                status = "Subtitles exported successfully"
            }.onFailure { status = "Export failed: " + (it.message ?: "unknown reason") }
        }
    }


    val exportVtt = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/vtt")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(SubtitleCodec.exportVtt(captions.toList()).toByteArray(Charsets.UTF_8))
                } ?: error("Could not open destination")
                status = "WebVTT exported successfully"
            }.onFailure { status = "WebVTT export failed: " + (it.message ?: "unknown error") }
        }
    }
    val exportTxt = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(SubtitleCodec.exportTxt(captions.toList()).toByteArray(Charsets.UTF_8))
                } ?: error("Could not open destination")
                status = "Transcript exported successfully"
            }.onFailure { status = "TXT export failed: " + (it.message ?: "unknown error") }
        }
    }

    val saveCaptionedVideo = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("video/mp4")
    ) { target ->
        val source = videoUri
        if (target != null && source != null && captions.isNotEmpty() && !renderActive) {
            renderRunId += 1L
            val runId = renderRunId
            renderActive = true
            renderKnownProgress = false
            renderProgress = 0
            renderEtaMs = null
            renderPhase = "Preparing video"
            renderStartedAtMs = SystemClock.elapsedRealtime()
            renderElapsedMs = 0L
            status = null
            runCatching {
                renderSession = VideoExporter.start(
                    context = context,
                    sourceUri = source,
                    captions = captions.toList(),
                    style = captionStyle,
                    appearance = captionAppearance.sanitized(),
                    resolution = outputResolution,
                    onComplete = complete@{ file ->
                        // Cancelled/stale renders must never save to a newer destination.
                        if (runId != renderRunId || !renderActive) {
                            file.delete()
                            return@complete
                        }
                        renderSession = null
                        renderPhase = "Saving MP4 to selected folder"
                        renderStartedAtMs = SystemClock.elapsedRealtime()
                        renderElapsedMs = 0L
                        renderKnownProgress = file.length() > 0L
                        renderProgress = 0
                        renderEtaMs = null
                        renderSaveJob = scope.launch(Dispatchers.IO) {
                            val total = file.length().coerceAtLeast(1L)
                            var copied = 0L
                            var lastProgress = -1
                            val outcome = runCatching {
                                context.contentResolver.openOutputStream(target, "w")?.use { output ->
                                    file.inputStream().buffered().use { input ->
                                        val buffer = ByteArray(128 * 1024)
                                        while (true) {
                                            currentCoroutineContext().ensureActive()
                                            val count = input.read(buffer)
                                            if (count == -1) break
                                            if (count == 0) continue
                                            output.write(buffer, 0, count)
                                            copied += count
                                            val step = RenderProgress.transferred(copied, total)
                                            if (step != lastProgress) {
                                                lastProgress = step
                                                withContext(Dispatchers.Main) {
                                                    if (runId == renderRunId && renderActive) {
                                                        renderProgress = step
                                                        renderEtaMs = RenderProgress.estimate(
                                                            step,
                                                            SystemClock.elapsedRealtime() -
                                                                renderStartedAtMs).remainingMs
                                                    }
                                                }
                                            }
                                        }
                                        output.flush()
                                        currentCoroutineContext().ensureActive()
                                    }
                                } ?: error("Cannot open the selected MP4 destination")
                            }
                            file.delete()
                            withContext(Dispatchers.Main) {
                                if (runId == renderRunId && renderActive) {
                                    renderSaveJob = null
                                    renderActive = false
                                    renderKnownProgress = false
                                    renderEtaMs = null
                                    outcome.fold(
                                        onSuccess = {
                                            status = "Captioned MP4 saved successfully"
                                            RivoNotifications.post(
                                                context.applicationContext, 404,
                                                "RivoCaption export complete",
                                                "Your captioned MP4 is ready.")
                                            onSuccessfulExport()
                                        },
                                        onFailure = { error ->
                                            status = if (error is CancellationException)
                                                "MP4 save cancelled. A partial file may remain."
                                            else "MP4 save failed: " +
                                                (error.message ?: "unknown error")
                                        }
                                    )
                                }
                            }
                        }
                    },
                    onFailure = { error ->
                        if (runId == renderRunId && renderActive) {
                            renderSession = null
                            renderActive = false
                            renderKnownProgress = false
                            renderEtaMs = null
                            status = "Video render failed: " +
                                (error.message ?: "unknown error")
                        }
                    }
                )
            }.onFailure { error ->
                if (runId == renderRunId) {
                    renderSession = null
                    renderActive = false
                    renderKnownProgress = false
                    renderEtaMs = null
                    status = "Unable to start export: " + (error.message ?: "unknown error")
                }
            }
        }
    }

    // Media3 reports verified encoder progress only when PROGRESS_STATE_AVAILABLE.
    // Never invent a percentage while Transformer has no measurement.
    LaunchedEffect(renderSession, renderRunId) {
        val session = renderSession ?: return@LaunchedEffect
        val runId = renderRunId
        while (renderActive && renderSession === session && renderRunId == runId) {
            val holder = ProgressHolder()
            val state = session.getProgress(holder)
            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                val next = RenderProgress.estimate(
                    holder.progress,
                    (SystemClock.elapsedRealtime() - renderStartedAtMs).coerceAtLeast(0L))
                renderKnownProgress = true
                renderPhase = "Encoding captioned video"
                renderProgress = next.percent
                renderEtaMs = next.remainingMs
            } else {
                renderKnownProgress = false
                renderPhase = if (state == Transformer.PROGRESS_STATE_UNAVAILABLE)
                    "Rendering video (progress unavailable)"
                else "Preparing video encoder"
                renderEtaMs = null
            }
            delay(500L)
        }
    }
    // A clock remains visible even when the encoder has no progress value.
    LaunchedEffect(renderActive, renderRunId, renderStartedAtMs) {
        if (renderActive && renderStartedAtMs > 0L) {
            while (renderActive) {
                renderElapsedMs =
                    (SystemClock.elapsedRealtime() - renderStartedAtMs).coerceAtLeast(0L)
                delay(1_000L)
            }
        }
    }

    fun beginLocalSpeechRecognition() {
        val source = videoUri ?: return
        val selected = speechProfile
        val model = selected.model ?: return
        if (speechBusy || translationBusy || renderActive) return
        speechBusy = true
        speechProgress = 0
        speechPhase = "Preparing " + selected.title + " speech model"
        speechJob = scope.launch {
            try {
                check(speechManager.installed(model)) {
                    "Download this model in the background before transcribing."
                }
                val dir = speechManager.directory(model)
                speechPhase = "Recognizing words locally"
                speechProgress = 0
                val recognized = OfflineSpeechEngine(context.applicationContext).transcribe(
                    source, dir
                ) { progress -> scope.launch { speechProgress = progress } }
                if (recognized.isNotEmpty() && videoUri == source) {
                    originalCaptions.clear()
                    captions.clear()
                    captions.addAll(TranscriptQuality.captions(recognized))
                    studioTab = StudioPanel.CAPTIONS
                    status = "Generated " + recognized.size +
                        " captions using " + model.label +
                        ". Review dialect words and timing."
                } else {
                    status = if (recognized.isEmpty()) "No speech recognized. Try a clearer video."
                        else "Video changed; recognition results were not applied."
                }
            } catch (cancelled: CancellationException) {
                status = "Speech recognition cancelled"
            } catch (error: Exception) {
                status = "Offline speech recognition failed: " +
                    (error.message ?: "unknown error")
            } finally {
                speechBusy = false
                speechProgress = 0
                speechJob = null
            }
        }
    }


    fun beginWhisperRecognition() {
        val source = videoUri ?: return
        val quality = whisperQuality
        val profile = speechProfile
        if (speechBusy || translationBusy || renderActive) return
        runCatching {
            check(android.os.Build.SUPPORTED_ABIS.contains("arm64-v8a")) {
                "Whisper needs an ARM64 phone. Switch to Vosk on this device."
            }
            check(WhisperDevicePolicy.compatible(context, quality)) {
                WhisperDevicePolicy.requirement(quality)
            }
            check(whisperStore.installed(quality)) {
                "Download the model before starting the transcription"
            }
            val model = whisperStore.file(quality)
            val options = if (quality == WhisperQuality.ULTRA ||
                quality == WhisperQuality.ULTRA_FAST) whisperPerformance
                else WhisperPerformanceOptions()
            // Keep code21 checkpoints valid with all speed opt-ins disabled.
            val checkpointLanguage = if (options.isDefault()) profile.code
                else profile.code + "|" + options.signature
            val id = WhisperCheckpointStore.id(
                source.toString(), model.name, checkpointLanguage)
            val existing = taskStore.read()
            check(existing?.active() != true) {
                "Another transcription is active. Pause or finish it first."
            }
            // Start means a fresh transcription only after the previous job
            // completed. An interrupted or paused job MUST retain its chunks.
            if (existing?.id == id && existing.finished()) {
                checkpointStore.discard(id)
            }
            // Matching video/model/language resumes the saved chunks automatically.
            // A different job gets its own checkpoint without damaging the old one.
            val task = WhisperTaskStore.Task(
                id = id, videoUri = source.toString(),
                modelPath = model.absolutePath, language = profile.code,
                state = "QUEUED", phase = "Preparing transcription",
                skipSilentChunks = options.skipSilentChunks,
                adaptiveThreads = options.adaptiveThreads,
                chunkSeconds = options.chunkSeconds
            )
            taskStore.save(task)
            whisperTask = task
            speechBusy = true
            status = null // Clear stale "model download queued" as transcription starts.
            speechProgress = 0
            speechPhase = task.phase
            whisperEtaMs = null
            whisperElapsedMs = 0L
            whisperStartedAtMs = SystemClock.elapsedRealtime()
            sendWhisperAction(WhisperAsrIpc.ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED) {
                requestDownloadNotificationPermission.launch(
                    Manifest.permission.POST_NOTIFICATIONS
                )
            }
        }.onFailure { error ->
            speechBusy = false
            status = "Whisper cannot start: " + (error.message ?: "unknown error")
        }
    }

    fun beginCloudSpeechRecognition() {
        val source = videoUri ?: return
        val profile = speechProfile
        if (speechBusy || translationBusy || renderActive ||
            BuildConfig.CLOUD_ENDPOINT.isBlank()) return
        speechBusy = true
        speechProgress = 0
        speechPhase = "Uploading selected VIDEO to the private cloud server"
        speechJob = scope.launch {
            try {
                val result = CloudTranscriptionClient.transcribe(
                    context.applicationContext, source, profile
                ) { progress ->
                    scope.launch { speechProgress = progress }
                }
                if (videoUri == source) {
                    originalCaptions.clear()
                    captions.clear()
                    captions.addAll(result)
                    studioTab = StudioPanel.CAPTIONS
                    status = "Cloud transcription generated " + result.size +
                        " subtitle segments. Review the text and timing."
                } else status = "Video changed; cloud results were not applied."
            } catch (cancelled: CancellationException) {
                status = "Cloud upload cancelled"
            } catch (error: Exception) {
                status = "Cloud transcription failed: " +
                    (error.message ?: "unknown error")
            } finally {
                speechBusy = false
                speechProgress = 0
                speechJob = null
            }
        }
    }

    fun startSubtitleTranslation() {
        if (translationBusy || captions.isEmpty()) return
        val visibleBefore = captions.toList()
        val sourceVideo = videoUri
        val originals = originalCaptions.takeIf { it.isNotEmpty() }?.toList() ?: visibleBefore
        translationBusy = true
        translationPhase = "Preparing on-device translation model (Wi-Fi may be required)"
        translationProgress = 0
        translationJob = scope.launch {
            try {
                val translated = OfflineTranslationEngine.translate(
                    source = originals,
                    sourceLanguage = sourceLanguage,
                    targetLanguage = targetLanguage,
                    onModelReady = {
                        translationPhase = "Translating subtitle segments locally"
                    },
                    onProgress = { completed, total ->
                        translationProgress = (completed * 100 / total).coerceIn(0, 100)
                    }
                )
                if (videoUri == sourceVideo && captions.toList() == visibleBefore) {
                    if (originalCaptions.isEmpty()) originalCaptions.addAll(originals)
                    captions.clear()
                    captions.addAll(translated)
                    status = "Translated " + translated.size + " subtitle segments to " +
                        targetLanguage.name + ". Original subtitles are preserved."
                } else {
                    status = "Project changed during translation. No changes were applied."
                }
            } catch (cancelled: CancellationException) {
                status = "Translation cancelled"
            } catch (error: Exception) {
                status = "On-device translation failed: " + (error.message ?: "unknown error") +
                    ". Check Wi-Fi for the first model download."
            } finally {
                translationBusy = false
                translationJob = null
            }
        }
    }

    val snapshot = captions.toList()
    val sourceSnapshot = originalCaptions.toList()
    LaunchedEffect(videoUri, snapshot, sourceSnapshot, captionStyle, captionAppearance) {
        delay(300)
        runCatching {
            store.save(SavedProject(videoUri?.toString().orEmpty(), snapshot, sourceSnapshot,
                captionStyle.name, captionAppearance.sanitized()))
            recentProjects = store.listProjects()
        }.onFailure { status = "Could not save project" }
    }

    LaunchedEffect(status) {
        val message = status ?: return@LaunchedEffect
        snackbars.showSnackbar(RivoUiTranslations.translate(
            RivoUiLanguageStore.read(context), message))
    }

    val scheme = darkColorScheme(
        primary = purple,
        onPrimary = Color(0xFF241044),
        secondary = gold,
        background = Color(0xFF12101A),
        surface = Color(0xFF201B2B),
        surfaceVariant = Color(0xFF373144)
    )
    MaterialExpressiveTheme(colorScheme = scheme, motionScheme = MotionScheme.expressive()) {
        // The selected RivoCaption image lives BEHIND every screen.
        // Content keeps normal opaque/high-contrast cards, video preview and
        // the independently reserved AdMob bottom-bar slot.
        Box(Modifier.fillMaxSize().background(scheme.background)) {
            Image(
                painter = painterResource(R.drawable.rivo_studio_wallpaper),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.68f,
                modifier = Modifier.fillMaxSize()
            )
            Box(Modifier.fillMaxSize().background(Color(0x300C061B)))
            Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbars) },
            topBar = {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(Color(0xFF18131F))
                            .statusBarsPadding()
                            .height(46.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Keep all primary actions reachable on narrow portrait phones.
                        val phoneWidth = LocalConfiguration.current.screenWidthDp
                        Text(ui("RivoCaption"), color = gold,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (phoneWidth < 350) 14.sp else 16.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (phoneWidth >= 425) {
                            Spacer(Modifier.width(7.dp))
                            Text(ui("STUDIO"), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(7.dp))
                        }
                        if (recentProjects.isNotEmpty()) {
                            Box {
                                IconButton(onClick = { projectMenu = true }, modifier = Modifier.size(36.dp)) {
                                    Icon(painterResource(R.drawable.ic_ms_history),
                                        contentDescription = "Recent projects",
                                        tint = Color(0xFFFFE3A0))
                                }
                                DropdownMenu(
                                    expanded = projectMenu,
                                    onDismissRequest = { projectMenu = false }
                                ) {
                                    recentProjects.forEach { project ->
                                        DropdownMenuItem(
                                            text = { Text(project.name, maxLines = 1) },
                                            onClick = {
                                                projectMenu = false
                                                val loaded = store.openProject(project.id)
                                                if (loaded != null) {
                                                    runCatching {
                                                        store.save(SavedProject(
                                                            videoUri?.toString().orEmpty(),
                                                            captions.toList(),
                                                            originalCaptions.toList(),
                                                            captionStyle.name,
                                                            captionAppearance.sanitized()
                                                        ))
                                                    }
                                                    speechJob?.cancel()
                                                    translationJob?.cancel()
                                                    videoUri = Uri.parse(loaded.uri)
                                                    captions.clear()
                                                    captions.addAll(loaded.captions)
                                                    originalCaptions.clear()
                                                    originalCaptions.addAll(loaded.originalCaptions)
                                                    captionStyle = CaptionStyle.safeFrom(loaded.style)
                                                    captionAppearance = loaded.appearance.sanitized()
                                                    seekTargetMs = 0L
                                                    status = "Restored a saved video project"
                                                } else status = "Project could not be restored"
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        Box {
                            TextButton(
                                onClick = { languageMenuOpen = true },
                                modifier = Modifier.width(40.dp).height(34.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text(uiLanguage.shortName,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = gold,
                                    maxLines = 1)
                            }
                            DropdownMenu(
                                expanded = languageMenuOpen,
                                onDismissRequest = { languageMenuOpen = false }
                            ) {
                                RivoUiLanguage.entries.forEach { language ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(if (uiLanguage == RivoUiLanguage.EN)
                                                    language.englishName else language.nativeName,
                                                style = MaterialTheme.typography.bodyMedium)
                                        },
                                        leadingIcon = {
                                            Text(language.shortName,
                                                style = MaterialTheme.typography.labelSmall)
                                        },
                                        onClick = {
                                            languageMenuOpen = false
                                            onUiLanguage(language)
                                        }
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { helpOpen = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(painterResource(R.drawable.ic_ms_help),
                                contentDescription = "Help: guide to all settings",
                                tint = StudioFeatureColors.speech,
                                modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = { settingsOpen = true },
                            modifier = Modifier.size(38.dp)
                                .background(
                                    if (settingsOpen) StudioFeatureColors.settings.copy(alpha = .25f)
                                    else Color.Transparent, RoundedCornerShape(12.dp)
                                )
                        ) {
                            Icon(painterResource(R.drawable.ic_ms_settings),
                                contentDescription = "Studio settings",
                                tint = StudioFeatureColors.settings,
                                modifier = Modifier.size(20.dp))
                        }
                        if (videoUri != null) {
                            IconButton(
                                onClick = { pickVideo.launch(arrayOf("video/*")) },
                                enabled = whisperTask?.active() != true,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(painterResource(R.drawable.ic_ms_folder_open),
                                    contentDescription = "Open another video",
                                    tint = Color(0xFFFFE3A0))
                            }
                        }
                    }
                    HorizontalDivider(color = gold.copy(alpha = .45f), thickness = 1.dp)
                }
            },
            bottomBar = {
                // A permanently separate compact 58dp slot; Scaffold reserves
                // its measured height and system navigation bar insets.
                if (showAds) RivoCaptionBanner()
            },
            floatingActionButton = {
                if (videoUri != null && studioTab == StudioPanel.CAPTIONS) {
                    SmallFloatingActionButton(
                        onClick = { newCaption = true },
                        modifier = Modifier.size(44.dp),
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(painterResource(R.drawable.ic_ms_add),
                            contentDescription = "Add caption",
                            modifier = Modifier.size(20.dp))
                    }
                }
            }
        ) { contentPadding ->
            if (videoUri == null) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(contentPadding).padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(R.drawable.rivo_launcher_foreground),
                        contentDescription = "RivoCaption",
                        modifier = Modifier.size(132.dp)
                    )
                    Spacer(Modifier.height(28.dp))
                    Text(ui("Your creative studio"), style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(ui("Import a video, transcribe speech, style captions and export a polished MP4."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(28.dp))
                    Button(
                        onClick = { pickVideo.launch(arrayOf("video/*")) },
                        modifier = Modifier.fillMaxWidth().height(54.dp)
                    ) {
                        Icon(painterResource(R.drawable.ic_ms_folder_open), contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text(ui("Choose video"))
                    }
                    Spacer(Modifier.height(22.dp))
                    Text(ui("AI models download on demand and continue in the background."),
                        textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize().padding(contentPadding)
                ) {
                    // Allocate a screen-relative preview; the tools remain scrollable below.
                    val previewCap = (
                        maxHeight * when {
                            previewExpanded -> 0.43f
                            studioTab == StudioPanel.AI -> 0.21f
                            else -> 0.27f
                        }
                    ).coerceAtMost(when {
                        previewExpanded -> 340.dp
                        studioTab == StudioPanel.AI -> 148.dp
                        else -> 200.dp
                    }).coerceAtLeast(if (previewExpanded) 150.dp else 110.dp)
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(21.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(ui("PREVIEW"), color = gold,
                            style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.weight(1f))
                        Text(if (previewExpanded) "Compact view" else "Enlarge",
                            modifier = Modifier.clickable {
                                previewExpanded = !previewExpanded
                            }.padding(horizontal = 6.dp, vertical = 3.dp),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelSmall)
                    }
                    StudioVideoPlayer(
                        uri = videoUri!!,
                        captions = captions,
                        style = captionStyle,
                        appearance = captionAppearance.sanitized(),
                        showStyleSample = studioTab == StudioPanel.STYLE,
                        seekToMs = seekTargetMs,
                        maxPreviewHeight = previewCap,
                        onPositionChanged = { positionMs = it },
                        onChangeVideo = {
                            if (whisperTask?.active() == true) {
                                status = "Pause or finish the current transcription before switching videos."
                            } else pickVideo.launch(arrayOf("video/*"))
                        },
                        onLocalCopy = { local ->
                            if (whisperTask?.active() == true) {
                                status = "Transcription is processing this video. " +
                                    "Keep the current source until it finishes."
                            } else {
                                videoUri = local
                                seekTargetMs = null
                                status = "Local video copy saved. Video player reloaded."
                            }
                        }
                    )
                    Spacer(Modifier.height(3.dp))
                    if (studioTab == StudioPanel.CAPTIONS) {
                        StudioTimeline(captions.toList(), positionMs) { time ->
                            seekTargetMs = time
                        }
                        Spacer(Modifier.height(3.dp))
                    }
                    StudioTabBar(studioTab) { studioTab = it }
                    // Always visible, in every Studio tab; not hidden inside the
                    // scrolling AI settings panel. Switching apps never cancels.
                    if (videoWhisperTask != null &&
                        (videoWhisperTask.active() || videoWhisperTask.paused())) {
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (videoWhisperTask.active()) "TRANSCRIBING" else "PAUSED",
                                        color = StudioFeatureColors.speech,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(videoWhisperTask.percent.coerceIn(0, 99).toString() + "%",
                                        style = MaterialTheme.typography.labelMedium)
                                }
                                if (videoWhisperTask.active() &&
                                    videoWhisperTask.partStartedAtMs > 0L &&
                                    videoWhisperTask.percent == 0) {
                                    // Animated, indeterminate bar is NOT a fabricated percent.
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth().height(5.dp)
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        progress = {
                                            videoWhisperTask.percent.coerceIn(0, 99) / 100f
                                        },
                                        modifier = Modifier.fillMaxWidth().height(5.dp)
                                    )
                                }
                                Text(videoWhisperTask.phase,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 2)
                                if (videoWhisperTask.active()) {
                                    val partStarted = videoWhisperTask.partStartedAtMs
                                    val partElapsed = if (partStarted > 0L)
                                        (System.currentTimeMillis() - partStarted).coerceAtLeast(0L)
                                    else 0L
                                    if (partStarted > 0L) {
                                        Text(
                                            "Part " + videoWhisperTask.partIndex + "/" +
                                                videoWhisperTask.partCount + " · Chunk elapsed " +
                                                WhisperProgress.clock(partElapsed) +
                                                " · % updates after a completed part",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2
                                        )
                                    }
                                    Text(
                                        "Session since start " +
                                            WhisperProgress.clock(whisperElapsedMs) +
                                            " · " + (whisperEtaMs?.let {
                                                "≈" + WhisperProgress.clock(it) +
                                                    " remaining (estimated)"
                                            } ?: if (videoWhisperTask.percent > 0)
                                                "Recalculating ETA from completed parts"
                                                else "ETA after first part"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                    if (partStarted > 0L && partElapsed >= 120_000L) {
                                        Text(
                                            "Whisper is taking much longer than real-time. " +
                                                "Pause waits until this part ends. " +
                                                (if (videoWhisperTask.chunkSeconds > 10)
                                                    "Cancel and try 10 sec chunks or Accurate."
                                                 else "You already use 10 sec chunks; " +
                                                    "try the lighter Accurate or Fast model.") +
                                                " Select Auto or Darija for Moroccan speech.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            maxLines = 3
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (videoWhisperTask.active()) {
                                        OutlinedButton(
                                            onClick = { pauseWhisper() },
                                            modifier = Modifier.weight(1f).height(36.dp),
                                            contentPadding = PaddingValues(horizontal = 5.dp)
                                        ) { Text(ui("Pause"), fontSize = 12.sp) }
                                    } else {
                                        Button(
                                            onClick = { resumeWhisper() },
                                            modifier = Modifier.weight(1f).height(36.dp),
                                            contentPadding = PaddingValues(horizontal = 5.dp)
                                        ) { Text(ui("Resume"), fontSize = 12.sp) }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            cancelThenLeave = false
                                            cancelWhisperPrompt = true
                                        },
                                        modifier = Modifier.weight(1f).height(36.dp),
                                        contentPadding = PaddingValues(horizontal = 5.dp)
                                    ) { Text(ui("Cancel"), fontSize = 12.sp) }
                                }
                            }
                        }
                    }
                    if (renderActive) {
                        Surface(
                            modifier = Modifier.fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = RoundedCornerShape(11.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Column(
                                modifier = Modifier.padding(
                                    horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(ui("MP4 EXPORT"),
                                        color = StudioFeatureColors.export,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.weight(1f))
                                    Text(if (renderKnownProgress)
                                            renderProgress.coerceIn(0, 99).toString() + "%"
                                         else "Processing",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary)
                                }
                                if (renderKnownProgress) {
                                    LinearProgressIndicator(
                                        progress = {
                                            renderProgress.coerceIn(0, 99) / 100f
                                        },
                                        modifier = Modifier.fillMaxWidth().height(5.dp)
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth().height(5.dp)
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(renderPhase,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 2)
                                        Text(
                                            "Elapsed " + WhisperProgress.clock(renderElapsedMs) +
                                                " · " + (renderEtaMs?.let {
                                                    "≈" + WhisperProgress.clock(it) +
                                                        " remaining"
                                                } ?: "ETA calculating/unavailable"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            renderRunId += 1L
                                            renderSession?.let { VideoExporter.cancel(it) }
                                            renderSession = null
                                            renderSaveJob?.cancel()
                                            renderSaveJob = null
                                            renderActive = false
                                            renderKnownProgress = false
                                            renderEtaMs = null
                                            status = "MP4 export cancelled. A partial saved file " +
                                                "may need to be deleted."
                                        },
                                        modifier = Modifier.height(38.dp),
                                        contentPadding = PaddingValues(horizontal = 9.dp)
                                    ) { Text(ui("Cancel"), fontSize = 12.sp) }
                                }
                            }
                        }
                    }
                    if (modelDownloadActive && speechProfile.model != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(29.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "Model " + modelDownloadProgress + "%",
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.labelSmall
                            )
                            LinearProgressIndicator(
                                progress = { modelDownloadProgress / 100f },
                                modifier = Modifier.weight(1f).height(4.dp)
                            )
                            TextButton(
                                onClick = {
                                    speechProfile.model?.let {
                                        ModelDownloadWorker.cancel(context.applicationContext, it)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 3.dp),
                                modifier = Modifier.height(28.dp)
                            ) { Text(ui("Pause"), style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 2.dp, end = 2.dp, top = 2.dp,
                            bottom = if (studioTab == StudioPanel.CAPTIONS) 46.dp else 8.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                    if (studioTab == StudioPanel.STYLE) {
                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            StudioCaptionStyleControls(
                                preset = captionStyle,
                                appearance = captionAppearance.sanitized(),
                                onPreset = { chosen ->
                                    captionStyle = chosen
                                    // Changing preset restores its colors, retaining placement and size.
                                    captionAppearance = captionAppearance.resetColors()
                                },
                                onAppearance = { captionAppearance = it.sanitized() }
                            )
                        }
                    }
                    }
                    if (studioTab == StudioPanel.CAPTIONS) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            OutlinedButton(
                                onClick = { importSrt.launch(arrayOf("*/*")) },
                                modifier = Modifier.weight(1f).height(38.dp),
                                 contentPadding = PaddingValues(horizontal = 5.dp)
                            ) {
                                Icon(painterResource(R.drawable.ic_ms_subtitles), contentDescription = null)
                                Spacer(Modifier.width(5.dp))
                                Text(ui("Import SRT"), fontSize = 12.sp, maxLines = 1)
                            }
                            Button(
                                onClick = { exportSrt.launch("RivoCaption.srt") },
                                enabled = captions.isNotEmpty(),
                                modifier = Modifier.weight(1f).height(38.dp),
                                 contentPadding = PaddingValues(horizontal = 5.dp)
                            ) {
                                Icon(painterResource(R.drawable.ic_ms_download), contentDescription = null)
                                Spacer(Modifier.width(5.dp))
                                Text(ui("Export SRT"), fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }

                    }
                    if (studioTab == StudioPanel.EXPORT) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            OutlinedButton(
                                onClick = { exportVtt.launch("RivoCaption.vtt") },
                                enabled = captions.isNotEmpty(),
                                modifier = Modifier.weight(1f).height(38.dp),
                                 contentPadding = PaddingValues(horizontal = 5.dp)
                            ) { Text(ui("Export WebVTT"), fontSize = 12.sp, maxLines = 1) }
                            OutlinedButton(
                                onClick = { exportTxt.launch("RivoCaption.txt") },
                                enabled = captions.isNotEmpty(),
                                modifier = Modifier.weight(1f).height(38.dp),
                                 contentPadding = PaddingValues(horizontal = 5.dp)
                            ) { Text(ui("Export TXT"), fontSize = 12.sp, maxLines = 1) }
                        }
                    }
                    }
                    if (studioTab == StudioPanel.AI) {
                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(ui("AI MODEL & LANGUAGE"),
                                        color = StudioFeatureColors.speech,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.weight(1f))
                                    TextButton(
                                        onClick = { settingsOpen = true },
                                        contentPadding = PaddingValues(horizontal = 6.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Icon(painterResource(R.drawable.ic_ms_settings),
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(ui("Settings"), fontSize = 11.sp)
                                    }
                                }
                                Text(
                                    (if (cloudMode) "Cloud" else
                                        if (whisperMode) "Whisper" else "Vosk") +
                                        "  ·  " + speechProfile.title +
                                        (if (!cloudMode && whisperMode)
                                            "  ·  " + whisperQuality.label else ""),
                                    maxLines = 1,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                if (cloudMode) {
                                    Button(
                                        enabled = BuildConfig.CLOUD_ENDPOINT.isNotBlank() &&
                                            !speechBusy && !renderActive && !translationBusy,
                                        onClick = { cloudConsentDialog = true },
                                        modifier = Modifier.fillMaxWidth().height(40.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioFeatureColors.speech,
                                            contentColor = Color(0xFF1B1026)
                                        )
                                    ) {
                                        Text(
                                            if (BuildConfig.CLOUD_ENDPOINT.isBlank())
                                                "Cloud not configured — use Settings"
                                            else "Transcribe in cloud", fontSize = 12.sp)
                                    }
                                } else if (whisperMode) {
                                    if (!whisperCompatible) {
                                        Text(WhisperDevicePolicy.requirement(whisperQuality),
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodySmall)
                                    }
                                    // One single transcription control surface lives above
                                    // all tabs. Do not repeat Start/Pause/Resume here.
                                    if (videoWhisperTask?.active() != true &&
                                        videoWhisperTask?.paused() != true) {
                                    Button(
                                        modifier = Modifier.fillMaxWidth().height(40.dp),
                                        enabled = !speechBusy && !translationBusy &&
                                            !renderActive && whisperCompatible &&
                                            !whisperDownloading &&
                                            android.os.Build.SUPPORTED_ABIS.contains("arm64-v8a"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioFeatureColors.speech,
                                            contentColor = Color(0xFF1B1026)
                                        ),
                                        onClick = {
                                            if (videoWhisperTask?.paused() == true)
                                                resumeWhisper()
                                            else if (whisperStore.installed(whisperQuality))
                                                beginWhisperRecognition()
                                            else whisperDownloadConsent = true
                                        }
                                    ) {
                                        Icon(painterResource(R.drawable.ic_ms_subtitles),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            when {
                                                videoWhisperTask?.paused() == true ->
                                                    "Resume saved transcription · " +
                                                        videoWhisperTask.percent + "%"
                                                whisperStore.installed(whisperQuality) ->
                                                    "Start transcription"
                                                whisperDownloading -> "Downloading model"
                                                else -> "Download model & transcribe"
                                            }, fontSize = 12.sp, maxLines = 1
                                        )
                                    }
                                    }
                                    if (whisperDownloading) {
                                        LinearProgressIndicator(
                                            progress = {
                                                whisperDownloadPercent.coerceIn(0,100)/100f
                                            }, modifier = Modifier.fillMaxWidth().height(4.dp)
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(ui("Model download · ") + whisperDownloadPercent + "%",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.weight(1f))
                                            TextButton(onClick = {
                                                WhisperModelDownloadWorker.cancel(
                                                    context.applicationContext, whisperQuality)
                                            }, modifier = Modifier.height(28.dp),
                                                contentPadding = PaddingValues(horizontal = 6.dp)
                                            ) { Text(ui("Cancel"), fontSize = 11.sp) }
                                        }
                                    }
                                    if (whisperWork?.state == WorkInfo.State.FAILED) {
                                        Text(
                                            whisperWork?.outputData?.getString("error")
                                                ?: "Model download failed; retry.",
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                } else {
                                    val voskModel = speechProfile.model
                                    Button(
                                        modifier = Modifier.fillMaxWidth().height(40.dp),
                                        enabled = voskModel != null && !speechBusy &&
                                            !translationBusy && !renderActive &&
                                            !modelDownloadActive,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioFeatureColors.speech,
                                            contentColor = Color(0xFF1B1026)
                                        ),
                                        onClick = {
                                            if (voskModel != null) {
                                                if (speechManager.installed(voskModel))
                                                    beginLocalSpeechRecognition()
                                                else speechConsentDialog = true
                                            }
                                        }
                                    ) {
                                        Text(
                                            when {
                                                voskModel == null -> "Select Vosk language in Settings"
                                                speechManager.installed(voskModel) ->
                                                    "Transcribe with Vosk"
                                                else -> "Download Vosk model"
                                            }, maxLines = 1, fontSize = 12.sp
                                        )
                                    }
                                    if (backupBusy) {
                                        LinearProgressIndicator(
                                            progress = { backupPercent/100f },
                                            modifier = Modifier.fillMaxWidth())
                                        Text(ui("Vosk backup ") + backupPercent + "%",
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                // Whisper has the persistent progress card above the tabs.
                                // Cloud and Vosk have no such card and keep local progress.
                                if (speechBusy && (cloudMode || !whisperMode)) {
                                    LinearProgressIndicator(
                                        progress = { speechProgress.coerceIn(0, 99) / 100f },
                                        modifier = Modifier.fillMaxWidth().height(5.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(speechPhase + " · " +
                                                speechProgress.coerceIn(0,99) + "%",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 2)
                                            if (!cloudMode && whisperMode) {
                                                Text(
                                                    "Elapsed " + WhisperProgress.clock(
                                                        whisperElapsedMs) + " · " +
                                                        (whisperEtaMs?.let {
                                                            "≈" + WhisperProgress.clock(it) +
                                                                " remaining"
                                                        } ?: "Estimating remaining time…"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2
                                                )
                                            }
                                        }
                                        if (videoWhisperTask?.active() == true) {
                                            OutlinedButton(
                                                onClick = { pauseWhisper() },
                                                modifier = Modifier.height(34.dp),
                                                contentPadding = PaddingValues(horizontal = 7.dp)
                                            ) { Text(ui("Pause"), fontSize = 11.sp) }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                if (videoWhisperTask?.active() == true) {
                                                    cancelThenLeave = false
                                                    cancelWhisperPrompt = true
                                                } else speechJob?.cancel()
                                            },
                                            modifier = Modifier.height(34.dp),
                                            contentPadding = PaddingValues(horizontal = 7.dp)
                                        ) { Text(ui("Cancel"), fontSize = 11.sp) }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { translationExpanded = !translationExpanded },
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .height(36.dp).padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(painterResource(R.drawable.ic_ms_translate),
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(ui("Translate captions"),
                                    style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.weight(1f))
                                Text(if (translationExpanded) "Hide ▲" else "Show ▼",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    if (translationExpanded) {
                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(ui("ON-DEVICE TRANSLATION"), color = gold,
                                    style = MaterialTheme.typography.labelMedium)
                                Text(ui("Translate existing captions"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold)
                                Text(ui("Subtitle text only; models download once."),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        OutlinedButton(
                                            enabled = !translationBusy,
                                            onClick = { sourceDropdown = true },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text(ui("From: ") + sourceLanguage.name, maxLines = 1) }
                                        DropdownMenu(
                                            expanded = sourceDropdown,
                                            onDismissRequest = { sourceDropdown = false }
                                        ) {
                                            OfflineTranslationEngine.languages.forEach { language ->
                                                DropdownMenuItem(
                                                    text = { Text(language.name) },
                                                    onClick = {
                                                        sourceLanguage = language
                                                        sourceDropdown = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        OutlinedButton(
                                            enabled = !translationBusy,
                                            onClick = { targetDropdown = true },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text(ui("To: ") + targetLanguage.name, maxLines = 1) }
                                        DropdownMenu(
                                            expanded = targetDropdown,
                                            onDismissRequest = { targetDropdown = false }
                                        ) {
                                            OfflineTranslationEngine.languages.forEach { language ->
                                                DropdownMenuItem(
                                                    text = { Text(language.name) },
                                                    onClick = {
                                                        targetLanguage = language
                                                        targetDropdown = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                Button(
                                    enabled = captions.isNotEmpty() && !translationBusy &&
                                        sourceLanguage.code != targetLanguage.code &&
                                        !speechBusy && !renderActive,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { translationConsentDialog = true }
                                ) {
                                    Icon(painterResource(R.drawable.ic_ms_translate),
                                        contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(ui("Translate captions"))
                                }
                                if (originalCaptions.isNotEmpty()) {
                                    TextButton(
                                        enabled = !translationBusy,
                                        onClick = {
                                            translationJob?.cancel()
                                            captions.clear()
                                            captions.addAll(originalCaptions)
                                            originalCaptions.clear()
                                            status = "Original subtitles restored"
                                        }
                                    ) { Text(ui("Restore original subtitles")) }
                                }
                                if (translationBusy) {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    Text(translationPhase + " · " + translationProgress + "%",
                                        style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = { translationJob?.cancel() }) {
                                        Text(ui("Cancel translation"))
                                    }
                                }
                            }
                        }
                    }
                    }
                    }
                    if (studioTab == StudioPanel.EXPORT) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(33.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ui("Output · ") + outputResolution.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioFeatureColors.export)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { settingsOpen = true },
                                modifier = Modifier.height(30.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) { Text(ui("Change in Settings"), fontSize = 11.sp) }
                        }
                    }
                    item {
                        Button(
                            onClick = { saveCaptionedVideo.launch("RivoCaption-captioned.mp4") },
                            enabled = captions.isNotEmpty() && !renderActive,
                            modifier = Modifier.fillMaxWidth().height(44.dp)
                        ) {
                            Icon(painterResource(R.drawable.ic_ms_movie), contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(ui("Export captioned MP4"))
                        }
                        if (renderActive) {
                            Text(ui("Export progress and Cancel are shown above."),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    }
                    if (studioTab == StudioPanel.CAPTIONS) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ui("Captions"), color = StudioFeatureColors.captions,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text(captions.size.toString() + " segments",
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (captions.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = scheme.surfaceVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(ui("Use Add caption or import an SRT file to get started."),
                                    modifier = Modifier.padding(12.dp))
                            }
                        }
                    } else {
                        items(captions.sortedBy { it.startMs }, key = { it.id }) { entry ->
                            Card(
                                onClick = { editCaption = entry },
                                border = BorderStroke(1.dp, scheme.surfaceVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(SubtitleCodec.formatTime(entry.startMs) + " — " +
                                            SubtitleCodec.formatTime(entry.endMs),
                                            color = gold, style = MaterialTheme.typography.labelMedium)
                                        Spacer(Modifier.height(3.dp))
                                        Text(entry.text, style = MaterialTheme.typography.bodyLarge)
                                    }
                                    IconButton(onClick = { editCaption = entry },
                                        modifier = Modifier.size(36.dp)) {
                                        Icon(painterResource(R.drawable.ic_ms_edit), contentDescription = "Edit")
                                    }
                                    IconButton(onClick = {
                                        val deletedIndex = captions.indexOf(entry)
                                        if (deletedIndex >= 0) {
                                            val originalVideo = videoUri
                                            captions.removeAt(deletedIndex)
                                            scope.launch {
                                                val reply = snackbars.showSnackbar(
                                                    message = "Subtitle deleted",
                                                    actionLabel = "Undo",
                                                    withDismissAction = true,
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (reply == SnackbarResult.ActionPerformed &&
                                                    videoUri == originalVideo &&
                                                    captions.none { it.id == entry.id }) {
                                                    captions.add(
                                                        deletedIndex.coerceAtMost(captions.size),
                                                        entry
                                                    )
                                                }
                                            }
                                        }
                                    }, modifier = Modifier.size(36.dp)) {
                                        Icon(painterResource(R.drawable.ic_ms_delete), contentDescription = "Delete")
                                    }
                                }
                            }
                        }
                    }
                    }
                    if (status != null) {
                        item {
                            Text(status.orEmpty(), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                }
                }
            }
        }

        if (exitDuringWhisper) {
            AlertDialog(
                onDismissRequest = { exitDuringWhisper = false },
                title = { Text(ui("Transcription still running")) },
                text = { Text(ui("The completed audio parts are saved. Choose whether ") +
                    "RivoCaption should continue in the background, pause after the " +
                    "current audio part, or cancel the transcription.") },
                confirmButton = {
                    TextButton(onClick = {
                        exitDuringWhisper = false
                        leaveToBackground()
                    }) { Text(ui("Continue in background")) }
                },
                dismissButton = {
                    Column {
                        TextButton(onClick = {
                            exitDuringWhisper = false
                            pauseWhisper()
                            leaveToBackground()
                        }) { Text(ui("Pause and exit")) }
                        TextButton(onClick = {
                            exitDuringWhisper = false
                            cancelThenLeave = true
                            cancelWhisperPrompt = true
                        }) { Text(ui("Cancel transcription")) }
                    }
                }
            )
        }
        if (cancelWhisperPrompt) {
            AlertDialog(
                onDismissRequest = { cancelWhisperPrompt = false },
                title = { Text(ui("Cancel transcription?")) },
                text = { Text(ui("This removes the saved Whisper checkpoint for this ") +
                    "task. Your previously saved projects and subtitles stay safe.") },
                confirmButton = {
                    TextButton(onClick = {
                        cancelWhisperPrompt = false
                        cancelWhisper()
                        if (cancelThenLeave) leaveToBackground()
                    }) { Text(ui("Confirm cancellation")) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        cancelWhisperPrompt = false
                        cancelThenLeave = false
                    }) { Text(ui("Keep transcription")) }
                }
            )
        }
        if (translationConsentDialog) {
            AlertDialog(
                onDismissRequest = { translationConsentDialog = false },
                title = { Text(ui("Translate subtitles on this device?")) },
                text = { Text(ui("ML Kit may download language models (around 30 MB each) over Wi-Fi. ") +
                    "After that, translation runs locally. Existing original subtitles " +
                    "will be kept so you can restore them.") },
                confirmButton = {
                    TextButton(onClick = {
                        translationConsentDialog = false
                        startSubtitleTranslation()
                    }) { Text(ui("Translate")) }
                },
                dismissButton = {
                    TextButton(onClick = { translationConsentDialog = false }) {
                        Text(ui("Cancel"))
                    }
                }
            )
        }
        if (cloudConsentDialog) {
            AlertDialog(
                onDismissRequest = { cloudConsentDialog = false },
                title = { Text(ui("Upload this video to the cloud?")) },
                text = {
                    Text(
                        "This sends the COMPLETE selected video, including sound and " +
                        "images, to your configured HTTPS speech-processing server. " +
                        "The server controls retention and processing. " +
                        "Local recognition does not upload video. Continue?"
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        cloudConsentDialog = false
                        beginCloudSpeechRecognition()
                    }) { Text(ui("Allow this upload")) }
                },
                dismissButton = {
                    TextButton(onClick = { cloudConsentDialog = false }) {
                        Text(ui("Keep video local"))
                    }
                }
            )
        }
        if (helpOpen) {
            StudioHelpSheet(onDismiss = { helpOpen = false })
        }
        if (settingsOpen) {
            StudioSettingsSheet(
                onDismiss = { settingsOpen = false },
                cloudMode = cloudMode, onCloudMode = { cloudMode = it },
                whisperMode = whisperMode, onWhisperMode = { whisperMode = it },
                profile = speechProfile, onProfile = { speechProfile = it },
                quality = whisperQuality, onQuality = { whisperQuality = it },
                performance = whisperPerformance,
                onPerformance = { whisperPerformance = it },
                resolution = outputResolution, onResolution = { outputResolution = it },
                onBackupVosk = {
                    speechProfile.model?.takeIf { speechManager.installed(it) }?.let { model ->
                        backupModel = model
                        saveModelBackup.launch("RivoCaption-" + model.id + ".zip")
                    }
                },
                canBackupVosk = speechProfile.model?.let {
                    speechManager.installed(it)
                } ?: false,
                onRestoreVosk = { restoreModelBackup.launch(arrayOf("*/*")) },
                privacyAvailable = privacyOptionRequired,
                onPrivacyOptions = onPrivacyOptions,
                isBusy = speechBusy || renderActive || translationBusy
            )
        }
        if (whisperDownloadConsent) {
            AlertDialog(
                onDismissRequest = { whisperDownloadConsent = false },
                title = { Text(ui("Download Whisper model in background?")) },
                text = {
                    Text(ui("The selected model requires approximately ") +
                        whisperQuality.approxMb + " MB of mobile data and " +
                        "extra free storage. Wi-Fi is recommended. " +
                        (if (whisperQuality == WhisperQuality.ULTRA ||
                            whisperQuality == WhisperQuality.ULTRA_FAST)
                            "Ultra needs a powerful phone for later transcription. "
                         else "") +
                        "Download continues independently when you leave this screen or " +
                        "lock the phone. Android may pause it under battery or data restrictions; " +
                        "it will resume when conditions allow. After downloading, return to " +
                        "start transcription. Continue?")
                },
                confirmButton = {
                    TextButton(onClick = {
                        whisperDownloadConsent = false
                        WhisperModelDownloadWorker.enqueue(
                            context.applicationContext, whisperQuality
                        )
                        status = "Model download queued in background. " +
                            "You can leave RivoCaption while it downloads."
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                context, Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED) {
                            requestDownloadNotificationPermission.launch(
                                Manifest.permission.POST_NOTIFICATIONS
                            )
                        }
                    }) { Text(ui("Download in background")) }
                },
                dismissButton = {
                    TextButton(onClick = { whisperDownloadConsent = false }) { Text(ui("Cancel")) }
                }
            )
        }
        if (speechConsentDialog) {
            val model = speechProfile.model
            AlertDialog(
                onDismissRequest = { speechConsentDialog = false },
                title = { Text(ui("Download offline speech model?")) },
                text = {
                    Text(ui("Download ") + (model?.label ?: "language model") +
                        " (approximately " + (model?.downloadMb ?: 0) +
                        " MB). You can leave RivoCaption and the model download " +
                        "continues with an Android notification. Interrupted downloads " +
                        "will resume when the network is available. " +
                        "Dialect accuracy may vary.")
                },
                confirmButton = {
                    TextButton(onClick = {
                        speechConsentDialog = false
                        if (model != null) {
                            ModelDownloadWorker.enqueue(context.applicationContext, model)
                            status = "Download queued • it will continue in the background."
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED) {
                                requestDownloadNotificationPermission.launch(
                                    Manifest.permission.POST_NOTIFICATIONS
                                )
                            }
                        }
                    }) { Text(ui("Start background download")) }
                },
                dismissButton = {
                    TextButton(onClick = { speechConsentDialog = false }) {
                        Text(ui("Not now"))
                    }
                }
            )
        }
        if (newCaption || editCaption != null) {
            CaptionDialog(
                caption = editCaption,
                positionMs = positionMs,
                onDismiss = { editCaption = null; newCaption = false },
                onSave = { start, end, text ->
                    val old = editCaption
                    if (old != null) {
                        val i = captions.indexOfFirst { it.id == old.id }
                        if (i >= 0) captions[i] = old.copy(startMs = start, endMs = end, text = text)
                    } else captions.add(Caption(System.nanoTime(), start, end, text))
                    editCaption = null
                    newCaption = false
                    status = null
                }
            )
        }
    }
    }
}


@Composable
private fun CaptionDialog(
    caption: Caption?,
    positionMs: Long,
    onDismiss: () -> Unit,
    onSave: (Long, Long, String) -> Unit
) {
    var text by remember(caption?.id) { mutableStateOf(caption?.text.orEmpty()) }
    var start by remember(caption?.id) {
        mutableStateOf(((caption?.startMs ?: positionMs) / 1000.0).toString())
    }
    var end by remember(caption?.id) {
        mutableStateOf(((caption?.endMs ?: (positionMs + 2000)) / 1000.0).toString())
    }
    val startMs = start.toDoubleOrNull()?.times(1000)?.toLong()
    val endMs = end.toDoubleOrNull()?.times(1000)?.toLong()
    val valid = text.isNotBlank() && startMs != null && endMs != null &&
        startMs >= 0 && endMs > startMs
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (caption == null) "Add caption" else "Edit caption") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = text, onValueChange = { text = it },
                    label = { Text(ui("Caption text")) }, maxLines = 4)
                OutlinedTextField(value = start, onValueChange = { start = it },
                    label = { Text(ui("Start (seconds)")) }, singleLine = true)
                OutlinedTextField(value = end, onValueChange = { end = it },
                    label = { Text(ui("End (seconds)")) }, singleLine = true)
                if (!valid) {
                    Text(ui("Enter text and a valid time range."), color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(enabled = valid, onClick = {
                if (valid && startMs != null && endMs != null) onSave(startMs, endMs, text.trim())
            }) { Text(ui("Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(ui("Cancel")) } }
    )
}
