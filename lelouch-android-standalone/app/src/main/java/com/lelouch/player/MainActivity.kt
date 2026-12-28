package com.lelouch.player

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.lelouch.core.data.sync.SyncState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lelouch.core.designsystem.LelouchBackground
import com.lelouch.core.designsystem.LelouchCyanAccent
import com.lelouch.core.designsystem.LelouchTheme
import com.lelouch.core.designsystem.LelouchTvTheme
import com.lelouch.core.designsystem.components.LelouchRedLoadingScreen
import com.lelouch.core.model.SourceConfig
import com.lelouch.core.model.SourceType
import com.lelouch.core.network.diagnostics.IptvDiagnostics
import com.lelouch.core.network.dns.LelouchDnsManager
import com.lelouch.feature.mobile.MobileHomeScreen
import com.lelouch.feature.mobile.MobileLoginScreen
import com.lelouch.feature.tv.TvHomeScreen
import com.lelouch.feature.tv.TvLoginScreen
import com.lelouch.player.bootstrap.SourceBootstrapState
import com.lelouch.player.bootstrap.SourceBootstrapViewModel
import com.lelouch.feature.tv.components.TvBootstrapRecoveryScreen
import com.lelouch.feature.tv.components.TvAdminPanelModal
import com.lelouch.player.security.ReleaseIntegrityGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    /**
     * FASE 40 · Picture-in-Picture.
     *
     * El modo y la salida del usuario son callbacks del sistema, así que el estado vive aquí y
     * Compose solo lo observa. [isPlaybackActive] lo mantiene [MobileHomeScreen] mientras haya
     * un stream abierto, para no abrir una ventana flotante vacía.
     */
    private var isInPictureInPicture by mutableStateOf(false)
    private var isPlaybackActive = false
    private var isHardwareVoiceSearchRequested by mutableStateOf(false)

    private val pipSupported: Boolean
        get() = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O

    override fun onCreate(savedInstanceState: Bundle?) {
        ReleaseIntegrityGuard.verifyOrTerminate(this)
        super.onCreate(savedInstanceState)

        val app = LelouchApplication.instance
        val hardwareIsTv = isAndroidTvDevice()
        val uiModePrefs = getSharedPreferences("lelouch_ui_mode", Context.MODE_PRIVATE)

        setContent {
            var uiModeOverride by remember {
                mutableStateOf(uiModePrefs.getString("ui_mode_override", "AUTO") ?: "AUTO")
            }
            DisposableEffect(uiModePrefs) {
                val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
                    if (key == "ui_mode_override") {
                        uiModeOverride = prefs.getString("ui_mode_override", "AUTO") ?: "AUTO"
                    }
                }
                uiModePrefs.registerOnSharedPreferenceChangeListener(listener)
                onDispose { uiModePrefs.unregisterOnSharedPreferenceChangeListener(listener) }
            }
            val isTv = when (uiModeOverride) {
                "TV" -> true
                "MOBILE" -> false
                else -> hardwareIsTv
            }
            LaunchedEffect(isTv, hardwareIsTv) {
                if (!hardwareIsTv) {
                    requestedOrientation = if (isTv) {
                        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                    val win = window
                    if (isTv) {
                        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(win, false)
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                            win.attributes = win.attributes.apply {
                                layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                            }
                        }
                        androidx.core.view.WindowCompat.getInsetsController(win, win.decorView).apply {
                            hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        }
                    } else {
                        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(win, true)
                        androidx.core.view.WindowCompat.getInsetsController(win, win.decorView)
                            .show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                    }
                }
            }
            // ── Puerta de Licencia Standalone (código de acceso + límite de dispositivos) ──
            var licenseChecking by remember { mutableStateOf(true) }
            var licenseAuthorized by remember { mutableStateOf(false) }
            var licenseError by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(Unit) {
                when (val check = com.lelouch.core.network.license.StandaloneLicenseVerifier.verifySavedOnStartup(this@MainActivity)) {
                    is com.lelouch.core.network.license.LicenseCheckResult.Authorized -> {
                        licenseAuthorized = true
                        licenseError = null
                    }
                    is com.lelouch.core.network.license.LicenseCheckResult.Denied -> {
                        licenseAuthorized = false
                        licenseError = check.message.takeIf { it.isNotBlank() }
                    }
                }
                licenseChecking = false
            }

            if (licenseChecking) {
                LelouchTheme {
                    androidx.compose.material3.Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = androidx.compose.ui.graphics.Color(0xFF0A0B10)
                    ) {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) {
                            androidx.compose.foundation.layout.Column(
                                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                            ) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    color = androidx.compose.ui.graphics.Color(0xFFFF5722)
                                )
                                androidx.compose.material3.Text(
                                    text = "Verificando acceso...",
                                    color = androidx.compose.ui.graphics.Color.White,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
                return@setContent
            }

            if (!licenseAuthorized) {
                LelouchTheme {
                    LicenseGateScreen(
                        initialError = licenseError,
                        onAuthorized = {
                            licenseError = null
                            licenseAuthorized = true
                        }
                    )
                }
                return@setContent
            }

            val bootstrapViewModel = remember { SourceBootstrapViewModel(app.authRepository) }
            val bootstrapState by bootstrapViewModel.bootstrapState.collectAsStateWithLifecycle()
            val activeSource by app.authRepository.getActiveSource().collectAsStateWithLifecycle(initialValue = null)
            val syncState by app.syncManager.syncState.collectAsStateWithLifecycle()
            val downloadConsole by app.syncManager.downloadConsole.collectAsStateWithLifecycle()

            var errorMessage by remember { mutableStateOf<String?>(null) }
            var isAddingSource by remember { mutableStateOf(false) }
            var isManualAdminModalVisible by remember { mutableStateOf(false) }
            // FASE 41: fuerza la próxima sincronización de la fuente que se está activando.
            // Antes «🔄 Recargar» activaba y llamaba a onForceSync(), pero ese callback leía
            // `effectiveActiveSource`, que en ese instante todavía era la lista anterior: se
            // recargaba la lista vieja y la nueva quedaba vacía.
            var forceSyncSourceId by remember { mutableStateOf<String?>(null) }

            val syncStatusText = when {
                bootstrapState is SourceBootstrapState.UsingLocalCache -> (bootstrapState as SourceBootstrapState.UsingLocalCache).warning
                syncState is SyncState.Checking -> "Comprobando actualizaciones..."
                syncState is SyncState.UpToDate -> (syncState as SyncState.UpToDate).message
                syncState is SyncState.TtlFresh -> (syncState as SyncState.TtlFresh).message
                syncState is SyncState.OfflineUsingCache -> (syncState as SyncState.OfflineUsingCache).message
                syncState is SyncState.Authenticating -> "Validando credenciales con el servidor..."
                syncState is SyncState.SyncingCategories -> (syncState as SyncState.SyncingCategories).step
                syncState is SyncState.SyncingLive -> "Sincronizando canales en vivo (${(syncState as SyncState.SyncingLive).count} importados)..."
                syncState is SyncState.SyncingMovies -> "Sincronizando películas VOD (${(syncState as SyncState.SyncingMovies).count} importadas)..."
                syncState is SyncState.SyncingSeries -> "Sincronizando series (${(syncState as SyncState.SyncingSeries).count} importadas)..."
                syncState is SyncState.Completed -> "¡Catálogo sincronizado con éxito!"
                syncState is SyncState.Error -> (syncState as SyncState.Error).message
                else -> ""
            }
            val syncProgress = when {
                syncState is SyncState.Completed ||
                    syncState is SyncState.UpToDate ||
                    syncState is SyncState.TtlFresh ||
                    syncState is SyncState.OfflineUsingCache -> 1.0f
                syncState is SyncState.SyncingSeries -> 0.90f
                syncState is SyncState.SyncingMovies -> 0.76f
                syncState is SyncState.SyncingLive -> 0.58f
                syncState is SyncState.SyncingCategories -> 0.42f
                syncState is SyncState.Authenticating -> 0.28f
                syncState is SyncState.Checking -> 0.18f
                bootstrapState is SourceBootstrapState.UsingLocalCache -> 0.85f
                bootstrapState is SourceBootstrapState.Ready -> 0.50f
                else -> 0.12f
            }

            LaunchedEffect(syncState) {
                when (val state = syncState) {
                    is SyncState.Error -> errorMessage = state.message
                    is SyncState.Completed,
                    is SyncState.UpToDate,
                    is SyncState.TtlFresh,
                    is SyncState.Authenticating,
                    is SyncState.SyncingCategories,
                    is SyncState.SyncingLive -> errorMessage = null
                    else -> Unit
                }
            }

            suspend fun runFastDiagnostics(
                source: SourceConfig,
                onProgress: suspend (String) -> Unit
            ): IptvDiagnostics.Report {
                val config = withContext(Dispatchers.IO) {
                    val chDao = app.database.channelDao()
                    val count = chDao.getChannelCount(source.id)
                    val moviesC = app.database.movieDao().getMovieCount(source.id)
                    val seriesC = app.database.seriesDao().getSeriesCount(source.id)
                    val samples = if (count > 0) {
                        listOfNotNull(
                            chDao.getChannelByPosition(source.id, 0)?.streamUrl,
                            if (count > 2) chDao.getChannelByPosition(source.id, count / 2)?.streamUrl else null
                        ).distinct()
                    } else {
                        emptyList()
                    }
                    IptvDiagnostics.Config(
                        serverUrl = source.serverUrl,
                        username = source.username,
                        password = source.password,
                        m3uListUrl = if (source.type == SourceType.M3U) source.serverUrl else null,
                        systemDnsServers = currentDnsServers(),
                        cachedLiveCount = count,
                        cachedMovieCount = moviesC,
                        cachedSeriesCount = seriesC,
                        cachedSampleUrls = samples
                    )
                }
                return app.diagnostics.run(config = config, onProgress = onProgress)
            }

            val allSources by app.authRepository.getAllSources().collectAsStateWithLifecycle(initialValue = emptyList())
            var lastStatusRefreshAt by remember { mutableLongStateOf(0L) }

            fun onRefreshAccountsStatus() {
                val now = System.currentTimeMillis()
                if (now - lastStatusRefreshAt < 10_000L) return
                lastStatusRefreshAt = now
                lifecycleScope.launch {
                    LelouchDnsManager.prewarmHosts(allSources.map { it.serverUrl })
                    app.authRepository.refreshAllSourcesStatus()
                }
            }

            LaunchedEffect(allSources.map { it.id }.sorted().joinToString(",")) {
                if (allSources.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    if (now - lastStatusRefreshAt > 30_000L) {
                        lastStatusRefreshAt = now
                        LelouchDnsManager.prewarmHosts(allSources.map { it.serverUrl })
                        app.authRepository.refreshAllSourcesStatus()
                    }
                }
            }

            fun onLogin(serverUrl: String, user: String, pass: String) {
                errorMessage = null
                val cleanUrl = serverUrl.trim()
                val cleanUser = user.trim()
                val cleanPass = pass.trim()
                if (cleanUrl.isBlank()) {
                    errorMessage = "Ingresa una URL M3U o servidor Xtream válido."
                    return
                }
                // Si solo se ingresó un enlace (M3U o URL Xtream completa), usar detección inteligente
                if (cleanUser.isBlank() && cleanPass.isBlank()) {
                    isAddingSource = true
                    lifecycleScope.launch {
                        try {
                            val authResult = app.authRepository.addSourceFromUrl(cleanUrl, "")
                            authResult.onSuccess { source ->
                                forceSyncSourceId = source.id
                                bootstrapViewModel.onSourceAdded(source)
                            }.onFailure { error ->
                                errorMessage = error.localizedMessage ?: "Error al conectar con el enlace IPTV"
                                isAddingSource = false
                            }
                        } catch (e: Exception) {
                            errorMessage = e.localizedMessage ?: "Error al conectar con el enlace IPTV"
                            isAddingSource = false
                        }
                    }
                    return
                }
                lifecycleScope.launch {
                    val authResult = app.authRepository.validateXtream(cleanUrl, cleanUser, cleanPass)
                    authResult.onSuccess { source ->
                        forceSyncSourceId = source.id
                        bootstrapViewModel.onSourceAdded(source)
                    }.onFailure { error ->
                        errorMessage = error.localizedMessage ?: "Error al conectar con el servidor IPTV"
                    }
                }
            }

            fun onActivateSource(sourceId: String) {
                errorMessage = null
                lifecycleScope.launch {
                    if (activeSource?.id != sourceId) {
                        forceSyncSourceId = sourceId
                    }
                    val activated = app.authRepository.activateSource(sourceId)
                    if (activated == null) {
                        forceSyncSourceId = null
                        errorMessage = "No se pudo activar la lista seleccionada."
                    }
                }
            }

            /**
             * Activa la lista y fuerza su sincronización. Se usa desde el botón «Recargar» de
             * los ajustes móviles, donde antes se activaba una lista y se recargaba otra.
             */
            fun onReloadSource(sourceId: String) {
                errorMessage = null
                lifecycleScope.launch {
                    val alreadyActive = activeSource?.id == sourceId
                    // Se marca ANTES de activar: si se marca después, el flujo de la fuente ya
                    // pudo emitir y LaunchedEffect habría arrancado con force = false.
                    if (!alreadyActive) forceSyncSourceId = sourceId
                    val activated = app.authRepository.activateSource(sourceId)
                    if (activated == null) {
                        forceSyncSourceId = null
                        errorMessage = "No se pudo activar la lista seleccionada."
                        return@launch
                    }
                    if (alreadyActive) {
                        // Misma fuente: LaunchedEffect no se vuelve a ejecutar.
                        val result = app.syncManager.syncAll(
                            sourceId = activated.id,
                            serverUrl = activated.serverUrl,
                            user = activated.username,
                            pass = activated.password,
                            sourceType = activated.type,
                            force = true
                        )
                        result.onFailure { error ->
                            if (error is kotlinx.coroutines.CancellationException) return@onFailure
                            val msg = error.localizedMessage ?: "No se pudo recargar la lista."
                            if (!msg.contains("left the composition", ignoreCase = true) &&
                                !msg.contains("StandaloneCoroutine was cancelled", ignoreCase = true)) {
                                errorMessage = msg
                            }
                        }
                    }
                    // Si la fuente cambia, LaunchedEffect consume la petición forzada.
                }
            }

            fun onDeleteSource(sourceId: String) {
                lifecycleScope.launch {
                    app.authRepository.removeSource(sourceId)
                    // El catálogo de la lista borrada no debe seguir en Room: alimentaba
                    // favoritos y raíles con contenido huérfano.
                    app.purgeSourceData(sourceId)
                    bootstrapViewModel.retry()
                }
            }

            fun onAddSource(serverUrl: String, user: String, pass: String, name: String) {
                errorMessage = null
                lifecycleScope.launch {
                    val authResult = app.authRepository.validateXtream(serverUrl, user, pass, name)
                    authResult.onSuccess { source ->
                        // FASE 35: la fuente ya quedó guardada y activa. No se vuelve a
                        // sincronizar la nube ni se llama a syncAll: el LaunchedEffect de la
                        // pantalla sincroniza el catálogo con su indicador de progreso.
                        forceSyncSourceId = source.id
                        bootstrapViewModel.onSourceAdded(source)
                    }.onFailure { error ->
                        errorMessage = error.localizedMessage ?: "Error al conectar"
                    }
                }
            }

            fun onAddSourceSmart(rawUrl: String, customName: String) {
                if (isAddingSource) return
                errorMessage = null
                isAddingSource = true
                app.syncManager.beginDownloadConsole("Analizando URL...", 5)
                lifecycleScope.launch {
                    try {
                        val trimmed = rawUrl.trim()
                        app.syncManager.appendDownloadConsoleStep(10, "Probando conexión con el servidor...")
                        val connectStart = System.currentTimeMillis()
                        val authResult = app.authRepository.addSourceFromUrl(trimmed, customName)
                        authResult.onSuccess { source ->
                            val elapsedMs = (System.currentTimeMillis() - connectStart).coerceAtLeast(1L)
                            app.syncManager.appendDownloadConsoleStep(15, "Conexión establecida ${elapsedMs}ms")
                            if (source.type == SourceType.XTREAM) {
                                app.syncManager.appendDownloadConsoleStep(20, "Obteniendo información de cuenta...")
                            } else {
                                app.syncManager.appendDownloadConsoleStep(25, "✓ Enlace M3U detectado — preparando descarga...")
                            }
                            forceSyncSourceId = source.id
                            bootstrapViewModel.onSourceAdded(source)
                        }.onFailure { error ->
                            val msg = error.localizedMessage ?: "Error al conectar"
                            errorMessage = msg
                            app.syncManager.failDownloadConsole(msg)
                            isAddingSource = false
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        isAddingSource = false
                        throw e
                    } catch (e: Exception) {
                        val msg = e.localizedMessage ?: "Error inesperado al agregar enlace"
                        errorMessage = msg
                        app.syncManager.failDownloadConsole(msg)
                        isAddingSource = false
                    }
                }
            }

            suspend fun onExtractContent(sourceId: String, categoryNames: Set<String>, type: String): Int {
                // FASE 35: la extracción ya no crea una fuente local, así que no hay nada que
                // recargar aquí; un retry solo mostraría el spinner de arranque sin motivo.
                return app.syncManager.extractChannelsToCustomPlaylist(sourceId, categoryNames)
            }

            fun onSyncCloud() {
                lifecycleScope.launch {
                    bootstrapViewModel.retry()
                }
            }

            val effectiveActiveSource = activeSource ?: when (val bs = bootstrapState) {
                is SourceBootstrapState.Ready -> bs.source
                is SourceBootstrapState.UsingLocalCache -> bs.source
                else -> allSources.firstOrNull()
            }

            val activeChannelCount by (if (effectiveActiveSource != null) app.channelRepository.observeChannelCount(effectiveActiveSource.id) else emptyFlow()).collectAsStateWithLifecycle(initialValue = -1)
            val activeMovieCount by (if (effectiveActiveSource != null) app.vodRepository.observeMovieCount(effectiveActiveSource.id) else emptyFlow()).collectAsStateWithLifecycle(initialValue = -1)
            val activeSeriesCount by (if (effectiveActiveSource != null) app.seriesRepository.observeSeriesCount(effectiveActiveSource.id) else emptyFlow()).collectAsStateWithLifecycle(initialValue = -1)

            val hasAnyLocalCatalog = activeChannelCount > 0 || activeMovieCount > 0 || activeSeriesCount > 0
            var hasEnteredHomeOnce by remember { mutableStateOf(false) }
            var initialSyncFinished by remember { mutableStateOf(false) }

            val bootstrapReady = effectiveActiveSource != null &&
                (bootstrapState is SourceBootstrapState.Ready || bootstrapState is SourceBootstrapState.UsingLocalCache)
            val readyToShowHome = bootstrapReady && (hasEnteredHomeOnce || hasAnyLocalCatalog || initialSyncFinished)
            LaunchedEffect(readyToShowHome) {
                if (readyToShowHome) hasEnteredHomeOnce = true
            }
            val isHomeVisible = readyToShowHome

            fun onForceSync() {
                val src = effectiveActiveSource ?: return
                lifecycleScope.launch {
                    app.syncManager.syncAll(
                        sourceId = src.id,
                        serverUrl = src.serverUrl,
                        user = src.username,
                        pass = src.password,
                        sourceType = src.type,
                        force = true
                    )
                }
            }

            fun onLogout() {
                lifecycleScope.launch {
                    app.authRepository.logout()
                    bootstrapViewModel.retry()
                }
            }

            // ── FASE P0 #5: Arranque inteligente — catálogo local Room primero, sync solo si cambió ──
            LaunchedEffect(effectiveActiveSource?.id) {
                val src = effectiveActiveSource ?: return@LaunchedEffect
                val force = forceSyncSourceId == src.id
                if (force) forceSyncSourceId = null
                if (activeSource == null) {
                    app.authRepository.activateSource(src.id)
                }
                try {
                    val result = app.syncManager.syncAll(
                        sourceId = src.id,
                        serverUrl = src.serverUrl,
                        user = src.username,
                        pass = src.password,
                        sourceType = src.type,
                        force = force
                    )
                    result.onFailure { error ->
                        if (error is kotlinx.coroutines.CancellationException) return@onFailure
                        val msg = error.localizedMessage ?: "No se pudo sincronizar la lista."
                        // El mutex devuelve esto cuando dos pantallas piden la misma fuente a la vez;
                        // y la cancelación ocurre normalmente al cambiar de lista. No son fallos de usuario.
                        if (!msg.contains("ya en curso") &&
                            !msg.contains("left the composition", ignoreCase = true) &&
                            !msg.contains("StandaloneCoroutine was cancelled", ignoreCase = true)) {
                            errorMessage = msg
                            if (isAddingSource) app.syncManager.failDownloadConsole(msg)
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    // Cancelación normal al cambiar de lista o salir de la pantalla
                } catch (e: Exception) {
                    val msg = e.localizedMessage ?: "No se pudo sincronizar la lista."
                    if (!msg.contains("ya en curso") &&
                        !msg.contains("left the composition", ignoreCase = true) &&
                        !msg.contains("StandaloneCoroutine was cancelled", ignoreCase = true)) {
                        errorMessage = msg
                        if (isAddingSource) app.syncManager.failDownloadConsole(msg)
                    }
                } finally {
                    isAddingSource = false
                    initialSyncFinished = true
                }
            }

            // ── Pre-descarga silenciosa diferida: espera a que termine el VOD activo antes de pre-cachear ──
            val sourceIdsKey = allSources.map { it.id }.sorted().joinToString(",")
            LaunchedEffect(sourceIdsKey) {
                val activeId = effectiveActiveSource?.id ?: return@LaunchedEffect
                if (allSources.size > 1) {
                    kotlinx.coroutines.delay(5000)
                    app.syncManager.awaitActiveVodSync()
                    app.syncManager.preCacheSources(activeId, allSources)
                }
            }

            val liveChannels by (if (effectiveActiveSource != null) app.channelRepository.getAllChannels(effectiveActiveSource.id) else kotlinx.coroutines.flow.emptyFlow()).collectAsStateWithLifecycle(initialValue = emptyList())
            val movies by (
                if (effectiveActiveSource != null) {
                    if (isTv) app.vodRepository.getMoviesSample(effectiveActiveSource.id, 500)
                    else app.vodRepository.getAllMovies(effectiveActiveSource.id)
                } else kotlinx.coroutines.flow.emptyFlow()
            ).collectAsStateWithLifecycle(initialValue = emptyList())
            val recentMovies by (if (isTv && effectiveActiveSource != null) app.vodRepository.getRecentlyAddedMovies(effectiveActiveSource.id, 20) else emptyFlow()).collectAsStateWithLifecycle(initialValue = emptyList())
            val seriesList by (
                if (effectiveActiveSource != null) {
                    if (isTv) app.seriesRepository.getSeriesSample(effectiveActiveSource.id, 300)
                    else app.seriesRepository.getAllSeries(effectiveActiveSource.id)
                } else kotlinx.coroutines.flow.emptyFlow()
            ).collectAsStateWithLifecycle(initialValue = emptyList())
            val featuredSeries by (if (isTv && effectiveActiveSource != null) app.seriesRepository.getFeaturedSeries(effectiveActiveSource.id, 20) else emptyFlow()).collectAsStateWithLifecycle(initialValue = emptyList())
            val liveCategories by (if (effectiveActiveSource != null) app.channelRepository.getCategories(effectiveActiveSource.id) else emptyFlow()).collectAsStateWithLifecycle(initialValue = emptyList())
            val vodCategories by (if (effectiveActiveSource != null) app.vodRepository.getCategories(effectiveActiveSource.id) else emptyFlow()).collectAsStateWithLifecycle(initialValue = emptyList())
            val seriesCategories by (if (effectiveActiveSource != null) app.seriesRepository.getCategories(effectiveActiveSource.id) else emptyFlow()).collectAsStateWithLifecycle(initialValue = emptyList())
            val favoriteChannels by app.channelRepository.getFavoriteChannels().collectAsStateWithLifecycle(initialValue = emptyList())
            val favoriteMovies by app.vodRepository.getFavoriteMovies().collectAsStateWithLifecycle(initialValue = emptyList())

            val sourceHealthScores by app.sourceHealthManager.observeScores().collectAsStateWithLifecycle(initialValue = emptyMap())
            val rankedSources = remember(allSources, sourceHealthScores, effectiveActiveSource?.id) {
                app.sourceHealthManager.sortSourcesByHealth(allSources, sourceHealthScores, effectiveActiveSource?.id)
            }
            val enrichHeroTmdbLambda: suspend (title: String, isSeries: Boolean, year: String?) -> com.lelouch.core.model.TmdbHeroMatch? = remember(app) {
                { title, isSeries, year ->
                    val cached = if (isSeries) {
                        app.tmdbMetadataCache.getOrFetchSeries(title)
                    } else {
                        app.tmdbMetadataCache.getOrFetchMovie(title, year)
                    }
                    cached?.let {
                        com.lelouch.core.model.TmdbHeroMatch(
                            backdropUrl = it.backdropUrl,
                            posterUrl = it.posterUrl,
                            overview = it.overview,
                            rating = it.rating,
                            year = it.releaseYear
                        )
                    }
                }
            }
            val recordSourceHealthLambda: (SourceConfig, Boolean, Long) -> Unit = remember(app, lifecycleScope) {
                { src, success, latencyMs ->
                    lifecycleScope.launch {
                        app.sourceHealthManager.recordOutcome(src.id, src.serverUrl, success, latencyMs)
                    }
                }
            }

            if (isTv) {
                LelouchTvTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = LelouchBackground
                    ) {
                        if (isHomeVisible && effectiveActiveSource != null) {
                            TvHomeScreen(
                                activeSource = effectiveActiveSource,
                                allSources = rankedSources,
                                onRecordSourceHealth = recordSourceHealthLambda,
                                onEnrichHeroTmdb = enrichHeroTmdbLambda,
                                liveChannels = liveChannels,
                                channelRepository = app.channelRepository,
                                liveCategories = liveCategories,
                                movies = movies,
                                vodRepository = app.vodRepository,
                                recentMovies = recentMovies,
                                vodCategories = vodCategories,
                                seriesList = seriesList,
                                seriesRepository = app.seriesRepository,
                                featuredSeries = featuredSeries,
                                seriesCategories = seriesCategories,
                                dbChannelCount = activeChannelCount.coerceAtLeast(0),
                                dbMovieCount = activeMovieCount.coerceAtLeast(0),
                                dbSeriesCount = activeSeriesCount.coerceAtLeast(0),
                                favoriteChannels = favoriteChannels,
                                favoriteMovies = favoriteMovies,
                                onToggleFavoriteChannel = { streamId, isFav ->
                                    lifecycleScope.launch { app.channelRepository.toggleFavorite(streamId, isFav) }
                                },
                                onToggleFavoriteMovie = { streamId, isFav ->
                                    lifecycleScope.launch { app.vodRepository.toggleFavorite(streamId, isFav) }
                                },
                                onActivateSource = ::onActivateSource,
                                onDeleteSource = ::onDeleteSource,
                                onAddSource = ::onAddSource,
                                onSyncCloudSources = ::onSyncCloud,
                                onForceSync = ::onForceSync,
                                onRefreshAccountsStatus = ::onRefreshAccountsStatus,
                                onLogout = ::onLogout,
                                syncStateText = syncStatusText,
                                downloadConsole = downloadConsole,
                                playbackHistory = app.playbackHistoryRepository,
                                onRunDiagnostics = { source, onProgress ->
                                    runFastDiagnostics(source, onProgress)
                                },
                                onFetchSeriesDetails = { seriesId ->
                                    app.seriesRepository.getSeriesDetailAndEpisodes(
                                        effectiveActiveSource.serverUrl,
                                        effectiveActiveSource.username,
                                        effectiveActiveSource.password,
                                        seriesId
                                    )
                                },
                                isHardwareVoiceSearch = isHardwareVoiceSearchRequested,
                                onHardwareVoiceSearchConsumed = { isHardwareVoiceSearchRequested = false }
                            )
                        } else {
                            when (val bs = bootstrapState) {
                                is SourceBootstrapState.Loading,
                                is SourceBootstrapState.Ready,
                                is SourceBootstrapState.UsingLocalCache -> {
                                    LelouchRedLoadingScreen(
                                        statusText = if (syncStatusText.isNotBlank()) syncStatusText else "Preparando el contenido...",
                                        progress = syncProgress,
                                        isTv = true
                                    )
                                }
                                else -> {
                                    com.lelouch.feature.tv.TvLoginScreen(
                                        isLoading = isAddingSource,
                                        errorMessage = errorMessage,
                                        syncStatusText = syncStatusText,
                                        savedSources = allSources,
                                        onSelectSavedSource = { src ->
                                            onActivateSource(src.id)
                                            bootstrapViewModel.retry()
                                        },
                                        onLoginClick = ::onLogin
                                    )
                                }
                            }
                        }

                        if (isManualAdminModalVisible) {
                            TvAdminPanelModal(
                                activeSource = effectiveActiveSource,
                                allSources = allSources,
                                onActivateSource = { id ->
                                    onActivateSource(id)
                                    bootstrapViewModel.retry()
                                    isManualAdminModalVisible = false
                                },
                                onDeleteSource = ::onDeleteSource,
                                onAddSource = { url, user, pass, name ->
                                    onAddSource(url, user, pass, name)
                                    isManualAdminModalVisible = false
                                },
                                onSyncCloudSources = {
                                    onSyncCloud()
                                    bootstrapViewModel.retry()
                                },
                                onForceSync = ::onForceSync,
                                onLogout = ::onLogout,
                                onDismiss = { isManualAdminModalVisible = false }
                            )
                        }

                        // Botón rápido para volver a Modo Móvil cuando se previsualiza la interfaz TV en teléfono
                        if (!hardwareIsTv) {
                            androidx.compose.foundation.layout.Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 16.dp, bottom = 14.dp),
                                contentAlignment = androidx.compose.ui.Alignment.BottomStart
                            ) {
                                androidx.compose.material3.Button(
                                    onClick = {
                                        uiModePrefs.edit().putString("ui_mode_override", "MOBILE").apply()
                                    },
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = androidx.compose.ui.graphics.Color(0xDD14161E),
                                        contentColor = androidx.compose.ui.graphics.Color.White
                                    ),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    androidx.compose.material3.Text(
                                        text = "📱 Modo Móvil",
                                        fontSize = 11.sp,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LelouchTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = LelouchBackground
                    ) {
                        if (isHomeVisible && effectiveActiveSource != null) {
                            MobileHomeScreen(
                                activeSource = effectiveActiveSource,
                                allSources = rankedSources,
                                sourceHealthScores = sourceHealthScores,
                                onRecordSourceHealth = recordSourceHealthLambda,
                                onEnrichHeroTmdb = enrichHeroTmdbLambda,
                                liveChannels = liveChannels,
                                liveCategories = liveCategories,
                                movies = movies,
                                vodCategories = vodCategories,
                                seriesList = seriesList,
                                seriesCategories = seriesCategories,
                                favoriteChannels = favoriteChannels,
                                favoriteMovies = favoriteMovies,
                                onToggleFavoriteChannel = { streamId, isFav ->
                                    lifecycleScope.launch { app.channelRepository.toggleFavorite(streamId, isFav) }
                                },
                                onToggleFavoriteMovie = { streamId, isFav ->
                                    lifecycleScope.launch { app.vodRepository.toggleFavorite(streamId, isFav) }
                                },
                                onActivateSource = ::onActivateSource,
                                onDeleteSource = ::onDeleteSource,
                                onAddSource = ::onAddSource,
                                onAddSourceSmart = ::onAddSourceSmart,
                                onExtractContent = ::onExtractContent,
                                onSyncCloudSources = ::onSyncCloud,
                                onForceSync = ::onForceSync,
                                onReloadSource = ::onReloadSource,
                                onRefreshAccountsStatus = ::onRefreshAccountsStatus,
                                onRunDiagnostics = { source, onProgress ->
                                    runFastDiagnostics(source, onProgress)
                                },
                                syncStatusText = errorMessage ?: syncStatusText,
                                syncIsError = errorMessage != null || syncState is SyncState.Error,
                                downloadConsole = downloadConsole,
                                isAddingSource = isAddingSource,
                                onLogout = ::onLogout,
                                playbackHistory = app.playbackHistoryRepository,
                                onFetchSeriesDetails = { seriesId ->
                                    app.seriesRepository.getSeriesDetailAndEpisodes(
                                        effectiveActiveSource.serverUrl,
                                        effectiveActiveSource.username,
                                        effectiveActiveSource.password,
                                        seriesId
                                    )
                                },
                                isInPictureInPicture = isInPictureInPicture,
                                onPlaybackActiveChanged = { active ->
                                    isPlaybackActive = active
                                    // API 31+: el sistema entra solo en PiP al salir (también con
                                    // el gesto de inicio). Antes de eso lo hace onUserLeaveHint.
                                    updatePictureInPictureParams()
                                },
                                onEnterPictureInPicture = ::enterPictureInPicture
                            )
                        } else {
                            when (val bs = bootstrapState) {
                                is SourceBootstrapState.Loading,
                                is SourceBootstrapState.Ready,
                                is SourceBootstrapState.UsingLocalCache -> {
                                    LelouchRedLoadingScreen(
                                        statusText = if (syncStatusText.isNotBlank()) syncStatusText else "Preparando el contenido...",
                                        progress = syncProgress,
                                        isTv = false
                                    )
                                }
                                else -> {
                                    com.lelouch.feature.mobile.MobileLoginScreen(
                                        isLoading = isAddingSource,
                                        errorMessage = errorMessage,
                                        savedSources = allSources,
                                        onSelectSavedSource = { src ->
                                            onActivateSource(src.id)
                                            bootstrapViewModel.retry()
                                        },
                                        onLoginClick = ::onLogin
                                    )
                                }
                            }
                        }
                    }
                }
            }

        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Telemetría segura de teclas del control remoto Xiaomi (sin URLs ni credenciales)
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (isAndroidTvDevice() && (
                event.keyCode == KeyEvent.KEYCODE_SEARCH ||
                event.keyCode == KeyEvent.KEYCODE_VOICE_ASSIST ||
                event.keyCode == KeyEvent.KEYCODE_ASSIST ||
                event.keyCode == 219 ||
                event.keyCode == 231 ||
                event.keyCode == 84
            )) {
                android.util.Log.d("XIAOMI_REMOTE", "Hardware Voice/Search key intercepted: keyCode=${event.keyCode}")
                isHardwareVoiceSearchRequested = true
                return true
            }

            val keyName = when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> "DPAD_UP"
                KeyEvent.KEYCODE_DPAD_DOWN -> "DPAD_DOWN"
                KeyEvent.KEYCODE_DPAD_LEFT -> "DPAD_LEFT"
                KeyEvent.KEYCODE_DPAD_RIGHT -> "DPAD_RIGHT"
                KeyEvent.KEYCODE_DPAD_CENTER -> "DPAD_CENTER"
                KeyEvent.KEYCODE_ENTER -> "ENTER"
                KeyEvent.KEYCODE_NUMPAD_ENTER -> "NUMPAD_ENTER"
                KeyEvent.KEYCODE_BACK -> "BACK"
                KeyEvent.KEYCODE_CHANNEL_UP -> "CHANNEL_UP"
                KeyEvent.KEYCODE_CHANNEL_DOWN -> "CHANNEL_DOWN"
                KeyEvent.KEYCODE_PAGE_UP -> "PAGE_UP"
                KeyEvent.KEYCODE_PAGE_DOWN -> "PAGE_DOWN"
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "MEDIA_PLAY_PAUSE"
                KeyEvent.KEYCODE_MEDIA_PLAY -> "MEDIA_PLAY"
                KeyEvent.KEYCODE_MEDIA_PAUSE -> "MEDIA_PAUSE"
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> "MEDIA_FAST_FORWARD"
                KeyEvent.KEYCODE_MEDIA_REWIND -> "MEDIA_REWIND"
                KeyEvent.KEYCODE_TV -> "TV"
                else -> "KEY_${event.keyCode}"
            }
            android.util.Log.d("XIAOMI_REMOTE", "KeyEvent: keyCode=${event.keyCode} ($keyName), action=ACTION_DOWN, repeat=${event.repeatCount}")
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * FASE 40 · Entra en ventana flotante con proporción 16:9. El vídeo se adapta dentro del
     * recuadro; el resto de la interfaz no se dibuja (ver `MobileHomeScreen`).
     */
    private fun enterPictureInPicture() {
        if (!pipSupported || isInPictureInPicture) return
        runCatching {
            enterPictureInPictureMode(
                android.app.PictureInPictureParams.Builder()
                    .setAspectRatio(android.util.Rational(16, 9))
                    .build()
            )
        }
    }

    /**
     * Mantiene al día los parámetros de PiP. Desde Android 12 el sistema entra solo al salir
     * (`autoEnter`); sin esto, el gesto de inicio no abre la ventana flotante.
     */
    private fun updatePictureInPictureParams() {
        if (!pipSupported) return
        runCatching {
            val builder = android.app.PictureInPictureParams.Builder()
                .setAspectRatio(android.util.Rational(16, 9))
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(isPlaybackActive)
                builder.setSeamlessResizeEnabled(true)
            }
            setPictureInPictureParams(builder.build())
        }
    }

    /** Salir de la app con un stream abierto deja el vídeo flotando (Android 8–11). */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isPlaybackActive) enterPictureInPicture()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPictureInPicture = isInPictureInPictureMode
    }

    override fun onResume() {
        super.onResume()
        if (!isPlaybackActive) {
            val lp = window.attributes
            if (lp.screenBrightness != android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
                lp.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
            }
        }
    }

    /**
     * Servidores DNS que usa la red activa. Se pasan al test para comparar el DNS del router
     * con 1.1.1.1 sin que el módulo de red dependa del contexto de Android.
     */
    private fun currentDnsServers(): List<String> {
        return runCatching {
            val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                ?: return emptyList()
            val network = manager.activeNetwork ?: return emptyList()
            manager.getLinkProperties(network)?.dnsServers
                ?.mapNotNull { it.hostAddress }
                .orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun isAndroidTvDevice(): Boolean {
        val hasLeanback = packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTelevisionMode = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        return hasLeanback || isTelevisionMode
    }
}
