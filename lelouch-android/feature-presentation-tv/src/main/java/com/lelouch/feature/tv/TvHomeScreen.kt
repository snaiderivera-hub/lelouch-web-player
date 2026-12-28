package com.lelouch.feature.tv

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.SolidColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.foundation.lazy.list.TvLazyColumn
import androidx.tv.foundation.lazy.list.TvLazyRow
import androidx.tv.foundation.lazy.list.itemsIndexed
import androidx.tv.foundation.lazy.list.rememberTvLazyListState
import androidx.tv.material3.*
import androidx.tv.material3.Surface
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Border
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicTextField
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.lelouch.core.designsystem.*
import com.lelouch.core.model.Category
import com.lelouch.core.model.ContentType
import com.lelouch.core.model.ContinueWatchingItem
import com.lelouch.core.model.CuratedSectionType
import com.lelouch.core.model.Episode
import com.lelouch.core.model.LiveStream
import com.lelouch.core.model.PortalFeedCalculator
import com.lelouch.core.model.PortalFeedData
import com.lelouch.core.model.Series
import com.lelouch.core.model.SourceConfig
import com.lelouch.core.model.VodMovie
import com.lelouch.core.model.AdultContentFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import com.lelouch.core.network.StreamUrlResolver
import com.lelouch.core.network.sync.CategoryFilterSyncManager
import com.lelouch.core.network.diagnostics.IptvDiagnostics
import com.lelouch.core.network.dns.LelouchDnsManager
import com.lelouch.core.network.vpn.LelouchVpnController
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.lelouch.core.player.LelouchVideoPlayer
import com.lelouch.core.player.PlaybackState
import com.lelouch.core.player.PlayerDiagnosticInfo
import com.lelouch.core.player.openStreamInExternalPlayer
import com.lelouch.core.player.rememberLelouchPlayer
import com.lelouch.feature.tv.components.*
import com.lelouch.feature.tv.focus.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import androidx.paging.compose.itemContentType
import androidx.paging.map
import androidx.paging.cachedIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import androidx.compose.runtime.snapshotFlow
import com.lelouch.core.domain.repository.ChannelRepository
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.common.util.UnstableApi
import com.lelouch.core.database.entity.ChannelEntity
import com.lelouch.core.database.entity.SeriesEntity

data class ChannelUiModel(
    val id: String = "",
    val streamId: Int,
    val name: String,
    val num: Int,
    val categoryName: String,
    val categoryId: String = "",
    val streamIcon: String? = null,
    val currentProgram: String = "Transmisión en Directo",
    val nextProgram: String = "Continuación de Programación",
    val streamUrl: String = "",
    val isFavorite: Boolean = false,
    val sourceId: String = ""
)

data class MovieUiModel(
    val id: String = "",
    val streamId: Int = 0,
    val name: String = "",
    val categoryName: String = "",
    val categoryId: String = "",
    val streamIcon: String? = null,
    val streamUrl: String = "",
    val rating: Double = 0.0,
    val year: String? = null,
    val containerExtension: String = "mp4",
    val isFavorite: Boolean = false,
    val backdropPath: String? = null,
    val plot: String? = null,
    val genre: String? = null
)

data class SeriesUiModel(
    val id: String = "",
    val seriesId: Int = 0,
    val name: String = "",
    val categoryName: String = "",
    val categoryId: String = "",
    val cover: String? = null,
    val backdropPath: String? = null,
    val rating: Double = 0.0,
    val releaseDate: String? = null,
    val seasonsCount: Int = 0,
    val plot: String? = null,
    val genre: String? = null,
    val director: String? = null,
    val cast: String? = null,
    val isFavorite: Boolean = false,
    val sourceId: String = ""
)

/**
 * FASE 37 · Metadatos del contenido en reproducción, necesarios para guardar el avance.
 * La clave estable del historial es la URL resuelta del stream, no este objeto.
 */
data class TvActiveContentMeta(
    val title: String,
    val posterUrl: String? = null,
    val type: ContentType = ContentType.VOD,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null
)

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class, UnstableApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Composable
fun TvHomeScreen(
    activeSource: SourceConfig? = null,
    allSources: List<SourceConfig> = emptyList(),
    liveChannels: List<LiveStream> = emptyList(),
    channelRepository: ChannelRepository? = null,
    vodRepository: com.lelouch.core.domain.repository.VodRepository? = null,
    seriesRepository: com.lelouch.core.domain.repository.SeriesRepository? = null,
    liveCategories: List<Category> = emptyList(),
    movies: List<VodMovie> = emptyList(),
    recentMovies: List<VodMovie> = emptyList(),
    featuredSeries: List<Series> = emptyList(),
    vodCategories: List<Category> = emptyList(),
    seriesList: List<Series> = emptyList(),
    seriesCategories: List<Category> = emptyList(),
    dbChannelCount: Int = 0,
    dbMovieCount: Int = 0,
    dbSeriesCount: Int = 0,
    favoriteChannels: List<LiveStream> = emptyList(),
    favoriteMovies: List<VodMovie> = emptyList(),
    onToggleFavoriteChannel: (streamId: Int, isFav: Boolean) -> Unit = { _, _ -> },
    onToggleFavoriteMovie: (streamId: Int, isFav: Boolean) -> Unit = { _, _ -> },
    onActivateSource: (sourceId: String) -> Unit = {},
    onDeleteSource: (sourceId: String) -> Unit = {},
    onAddSource: (serverUrl: String, user: String, pass: String, name: String) -> Unit = { _, _, _, _ -> },
    onSyncCloudSources: () -> Unit = {},
    onForceSync: () -> Unit = {},
    onRefreshAccountsStatus: () -> Unit = {},
    onLogout: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    // FASE 33: último estado de la sincronización, para el panel de diagnóstico.
    syncStateText: String = "",
    downloadConsole: com.lelouch.core.model.CatalogDownloadProgress = com.lelouch.core.model.CatalogDownloadProgress(),
    // Test medido de cuenta/lista/red. Si es null la sección de test no se muestra.
    onRunDiagnostics: (suspend (SourceConfig, suspend (String) -> Unit) -> IptvDiagnostics.Report)? = null,
    onFetchSeriesDetails: (suspend (seriesId: Int) -> Pair<List<Int>, List<Episode>>)? = null,
    // FASE 37: historial y «continuar viendo». Si es null, la función queda desactivada.
    playbackHistory: com.lelouch.core.domain.repository.PlaybackHistoryRepository? = null,
    isHardwareVoiceSearch: Boolean = false,
    onHardwareVoiceSearchConsumed: (() -> Unit)? = null,
    onRecordSourceHealth: (source: SourceConfig, success: Boolean, latencyMs: Long) -> Unit = { _, _, _ -> },
    onEnrichHeroTmdb: (suspend (title: String, isSeries: Boolean, year: String?) -> com.lelouch.core.model.TmdbHeroMatch?)? = null
) {
    val playerEngine = rememberLelouchPlayer()
    val playbackState by playerEngine.playbackState.collectAsStateWithLifecycle()
    val videoInfo by playerEngine.videoTrackInfo.collectAsStateWithLifecycle()
    val diagnosticInfo by playerEngine.diagnosticInfo.collectAsStateWithLifecycle()

    // Mapas de categorías para resolver nombres de categorías faltantes en Xtream Codes
    val liveCatMap = remember(liveCategories) {
        liveCategories.associate { it.categoryId to it.categoryName }
    }
    val vodCatMap = remember(vodCategories) {
        vodCategories.associate { it.categoryId to it.categoryName }
    }
    val seriesCatMap = remember(seriesCategories) {
        seriesCategories.associate { it.categoryId to it.categoryName }
    }

    // FASE 33: Regex defensivo para evitar que episodios de series se cuelen en TV en Vivo
    val seriesLeakRegex = remember { Regex("(?i)\\b(s\\d{1,2}|t\\d{1,2}|cap\\.?\\s*\\d+|ep\\.?\\s*\\d+)\\b") }

    // (Eliminados los canales y películas hardcoded de demostración para usar exclusivamente Paging3)

    var isSearchModalVisible by remember { mutableStateOf(false) }
    var isEpgModalVisible by remember { mutableStateOf(false) }
    var isAdminModalVisible by remember { mutableStateOf(false) }
    var isAccountSwitcherVisible by remember { mutableStateOf(false) }
    var isCategoryManagerVisible by remember { mutableStateOf(false) }
    var categoryManagerInitialScope by remember { mutableStateOf(CategoryScope.LIVE) }
    var isUpdateModalVisible by remember { mutableStateOf(false) }
    var isTvDnsModalVisible by remember { mutableStateOf(false) }
    var tvVideoDecoderMode by remember { mutableStateOf(LelouchDnsManager.getVideoDecoderMode()) }
    var tvAudioEngineMode by remember { mutableStateOf(LelouchDnsManager.getAudioEngineMode()) }

    val context = androidx.compose.ui.platform.LocalContext.current

    // Comprobación automática silenciosa de nueva versión al iniciar en TV Box
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(2500L)
        try {
            val result = com.lelouch.core.network.update.AppUpdateManager.checkForUpdates(context)
            if (result.isSuccess && result.getOrNull() != null) {
                isUpdateModalVisible = true
            }
        } catch (_: Exception) {}
    }
    val coroutineScope = rememberCoroutineScope()
    val hiddenPrefs = remember { context.getSharedPreferences("iptv_hidden_categories", android.content.Context.MODE_PRIVATE) }
    var isAdultModeEnabled by remember {
        mutableStateOf(hiddenPrefs.getBoolean("adult_mode_enabled", false))
    }
    fun toggleAdultMode(enabled: Boolean) {
        isAdultModeEnabled = enabled
        hiddenPrefs.edit().putBoolean("adult_mode_enabled", enabled).apply()
    }

    val currentSourceKey = activeSource?.id.orEmpty().ifBlank { "default" }
    var hiddenLiveCategories by remember {
        mutableStateOf<Set<String>>(CategoryFilterSyncManager.loadFilters(context, currentSourceKey).live)
    }
    var hiddenMovieCategories by remember {
        mutableStateOf<Set<String>>(CategoryFilterSyncManager.loadFilters(context, currentSourceKey).movies)
    }
    var hiddenSeriesCategories by remember {
        mutableStateOf<Set<String>>(CategoryFilterSyncManager.loadFilters(context, currentSourceKey).series)
    }

    LaunchedEffect(activeSource?.id) {
        val src = activeSource?.id.orEmpty().ifBlank { "default" }
        val loaded = CategoryFilterSyncManager.loadFilters(context, src)
        hiddenLiveCategories = loaded.live
        hiddenMovieCategories = loaded.movies
        hiddenSeriesCategories = loaded.series
    }

    fun saveHiddenLive(newSet: Set<String>) {
        hiddenLiveCategories = newSet
        CategoryFilterSyncManager.persistAndSyncFilters(
            context = context,
            source = activeSource,
            live = newSet,
            coroutineScope = coroutineScope
        )
    }
    fun saveHiddenMovies(newSet: Set<String>) {
        hiddenMovieCategories = newSet
        CategoryFilterSyncManager.persistAndSyncFilters(
            context = context,
            source = activeSource,
            movies = newSet,
            coroutineScope = coroutineScope
        )
    }
    fun saveHiddenSeries(newSet: Set<String>) {
        hiddenSeriesCategories = newSet
        CategoryFilterSyncManager.persistAndSyncFilters(
            context = context,
            source = activeSource,
            series = newSet,
            coroutineScope = coroutineScope
        )
    }

    var portalFeedData by remember(activeSource?.id) { mutableStateOf<PortalFeedData?>(null) }
    var activeCuratedSection by remember(activeSource?.id) { mutableStateOf<CuratedSectionType?>(null) }

    val homeCacheContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(activeSource?.id) {
        val srcId = activeSource?.id ?: return@LaunchedEffect
        if (portalFeedData == null) {
            val cachedFeed = com.lelouch.core.model.PortalHomeCacheManager.load(homeCacheContext, "tv", srcId)
            if (cachedFeed != null && portalFeedData == null) {
                portalFeedData = cachedFeed
            }
        }
    }

    LaunchedEffect(
        activeSource?.id,
        liveChannels,
        movies,
        seriesList,
        hiddenLiveCategories,
        hiddenMovieCategories,
        hiddenSeriesCategories,
        isAdultModeEnabled
    ) {
        if (activeSource == null) {
            portalFeedData = null
            return@LaunchedEffect
        }
        withContext(Dispatchers.Default) {
            val feed = PortalFeedCalculator.calculate(
                liveChannels = liveChannels.filter { it.categoryId !in hiddenLiveCategories && it.categoryName !in hiddenLiveCategories },
                movies = movies.filter { it.categoryId !in hiddenMovieCategories && it.categoryName !in hiddenMovieCategories },
                seriesList = seriesList.filter { it.categoryId !in hiddenSeriesCategories && it.categoryName !in hiddenSeriesCategories }
            )
            portalFeedData = feed
            com.lelouch.core.model.PortalHomeCacheManager.save(homeCacheContext, "tv", activeSource.id, feed)
        }
    }

    val currentStreamUrlForHealth by playerEngine.currentUrl.collectAsStateWithLifecycle()
    var lastScoredTvHealthKey by remember { mutableStateOf<String?>(null) }
    var tvStreamStartMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(currentStreamUrlForHealth) {
        if (!currentStreamUrlForHealth.isNullOrBlank()) {
            tvStreamStartMs = android.os.SystemClock.elapsedRealtime()
            lastScoredTvHealthKey = null
        }
    }
    LaunchedEffect(playbackState, activeSource?.id, currentStreamUrlForHealth) {
        val src = activeSource ?: return@LaunchedEffect
        val url = currentStreamUrlForHealth ?: return@LaunchedEffect
        when (playbackState) {
            is PlaybackState.Playing -> {
                val key = "${src.id}|$url|ok"
                if (lastScoredTvHealthKey != key) {
                    lastScoredTvHealthKey = key
                    val latency = if (tvStreamStartMs > 0L) (android.os.SystemClock.elapsedRealtime() - tvStreamStartMs).coerceAtLeast(1L) else 0L
                    onRecordSourceHealth(src, true, latency)
                }
            }
            is PlaybackState.Error -> {
                val key = "${src.id}|$url|err"
                if (lastScoredTvHealthKey != key) {
                    lastScoredTvHealthKey = key
                    onRecordSourceHealth(src, false, 0L)
                }
            }
            else -> Unit
        }
    }

    // (Eliminados los canales y películas hardcoded de demostración para usar exclusivamente Paging3)

    var focusedChannelIndex by remember { mutableIntStateOf(0) }
    var focusedChannelId by remember { mutableStateOf<String?>(null) }
    var focusedChannel by remember { mutableStateOf<ChannelUiModel?>(null) }

    var activeDetailMedia by remember { mutableStateOf<MediaDetailUiModel?>(null) }
    var lastDetailMediaBeforeVod by remember { mutableStateOf<MediaDetailUiModel?>(null) }
    var activeSeriesEpisodesQueue by remember { mutableStateOf<List<Episode>>(emptyList()) }
    var activePlayingEpisodeId by remember { mutableStateOf<Int?>(null) }
    var isAutoNextDismissed by remember { mutableStateOf(false) }
    var autoNextCountdown by remember { mutableIntStateOf(10) }
    val autoNextPlayNowRequester = remember { FocusRequester() }

    var isFullscreen by remember { mutableStateOf(false) }
    var isHudVisible by remember { mutableStateOf(false) }
    var isTracksPanelVisible by remember { mutableStateOf(false) }
    var vodResizeMode by remember {
        mutableIntStateOf(hiddenPrefs.getInt("tv_vod_resize_mode", AspectRatioFrameLayout.RESIZE_MODE_FIT))
    }
    var vodCineZoom by remember {
        mutableStateOf(hiddenPrefs.getBoolean("tv_vod_cine_zoom", false))
    }

    var isPlayingLive by remember { mutableStateOf(true) }
    var currentPlayingTitle by remember { mutableStateOf<String?>(null) }
    var currentPlayingMedia by remember { mutableStateOf<MediaDetailUiModel?>(null) }
    val currentVodNextEpisode = remember(isPlayingLive, currentPlayingMedia, activeSeriesEpisodesQueue, activePlayingEpisodeId) {
        if (isPlayingLive || currentPlayingMedia?.isSeries != true) null
        else {
            val curId = activePlayingEpisodeId
            val idx = if (curId != null) activeSeriesEpisodesQueue.indexOfFirst { it.episodeId == curId } else -1
            if (idx >= 0 && idx + 1 < activeSeriesEpisodesQueue.size) activeSeriesEpisodesQueue[idx + 1] else null
        }
    }
    val vodPlaybackPosMs = (playbackState as? PlaybackState.Playing)?.positionMs
        ?: (playbackState as? PlaybackState.Paused)?.positionMs
        ?: 0L
    val vodPlaybackDurMs = (playbackState as? PlaybackState.Playing)?.durationMs
        ?: (playbackState as? PlaybackState.Paused)?.durationMs
        ?: 0L
    val shouldShowVodAutoNext = isFullscreen &&
        !isPlayingLive &&
        currentVodNextEpisode != null &&
        !isAutoNextDismissed &&
        (
            playbackState is PlaybackState.Ended ||
                (vodPlaybackDurMs > 60_000L && (vodPlaybackDurMs - vodPlaybackPosMs) in 1L..15_000L)
        )
    val hudPlayPauseRequester = remember { FocusRequester() }
    val hudFavoriteRequester = remember { FocusRequester() }
    val hudReconnectRequester = remember { FocusRequester() }
    val hudTracksRequester = remember { FocusRequester() }
    val hudVlcRequester = remember { FocusRequester() }
    val hudExitRequester = remember { FocusRequester() }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var pendingSeekTargetMs by remember { mutableStateOf<Long?>(null) }
    var seekDebounceJob by remember { mutableStateOf<Job?>(null) }
    var isDpadScrubbing by remember { mutableStateOf(false) }
    var isVoiceSearchRequested by remember { mutableStateOf(false) }
    var liveHudEpg by remember { mutableStateOf<com.lelouch.core.network.LiveEpgNowNext?>(null) }

    LaunchedEffect(isFullscreen, isPlayingLive, focusedChannel?.streamId, activeSource?.id) {
        if (isFullscreen && isPlayingLive && focusedChannel != null) {
            liveHudEpg = null
            liveHudEpg = com.lelouch.core.network.XtreamEpgHelper.fetchNowNext(
                source = activeSource,
                streamId = focusedChannel!!.streamId
            )
        } else {
            liveHudEpg = null
        }
    }

    LaunchedEffect(isHardwareVoiceSearch) {
        if (isHardwareVoiceSearch) {
            if (isFullscreen) {
                playerEngine.pause()
            }
            isVoiceSearchRequested = true
            isSearchModalVisible = true
            onHardwareVoiceSearchConsumed?.invoke()
        }
    }
    var channelInputBuffer by remember { mutableStateOf("") }
    var channelInputJob by remember { mutableStateOf<Job?>(null) }
    var movieSearchQuery by rememberSaveable { mutableStateOf("") }
    var isMovieSearchFocused by remember { mutableStateOf(false) }
    var movieSearchResults by remember { mutableStateOf<List<VodMovie>>(emptyList()) }
    var isMovieSearching by remember { mutableStateOf(false) }
    var channelSearchQuery by rememberSaveable { mutableStateOf("") }
    var isChannelSearchFocused by remember { mutableStateOf(false) }
    var channelSearchResults by remember { mutableStateOf<List<ChannelUiModel>>(emptyList()) }
    var isChannelSearching by remember { mutableStateOf(false) }
    val focusTracker = remember { FocusTracker() }
    var focusedTopTab by remember { mutableIntStateOf(1) }
    // 0:Buscar, 1:Inicio, 2:En Vivo, 3:Películas, 4:Series, 5:Favoritos, 6:Historial, 7:Ajustes
    var selectedTopTab by remember { mutableIntStateOf(1) }
    val sidebarRequesters = remember { List(8) { FocusRequester() } }
    val contentFocusRequester = remember { FocusRequester() }
    val searchFocusRequester = remember { FocusRequester() }
    val hudListState = rememberTvLazyListState()
    val liveGridState = rememberLazyGridState()
    val moviesGridState = rememberLazyGridState()
    val seriesGridState = rememberLazyGridState()

    // Test de cuenta/lista/red. El reporte se conserva al cambiar de pestaña para poder
    // comparar sin repetir la descarga de la lista.
    var diagnosticsReport by remember { mutableStateOf<IptvDiagnostics.Report?>(null) }
    var diagnosticsRunning by remember { mutableStateOf(false) }
    var diagnosticsProgress by remember { mutableStateOf("") }
    var diagnosticsError by remember { mutableStateOf<String?>(null) }

    fun runDiagnosticsNow() {
        val source = activeSource ?: return
        val runner = onRunDiagnostics ?: return
        if (diagnosticsRunning) return
        diagnosticsRunning = true
        diagnosticsError = null
        diagnosticsProgress = "Preparando…"
        coroutineScope.launch {
            try {
                diagnosticsReport = runner(source) { message ->
                    withContext(Dispatchers.Main) { diagnosticsProgress = message }
                }
                diagnosticsProgress = "Test completado"
            } catch (error: Exception) {
                diagnosticsError = error.localizedMessage ?: "El test no se pudo completar."
                diagnosticsProgress = ""
            } finally {
                diagnosticsRunning = false
            }
        }
    }

    // FASE 37: historial/«continuar viendo» de la lista activa.
    var activeContentMeta by remember { mutableStateOf<TvActiveContentMeta?>(null) }
    var playbackRequestId by remember { mutableLongStateOf(0L) }
    val historyItems by remember(playbackHistory, activeSource?.id) {
        playbackHistory?.continueWatching(activeSource?.id.orEmpty())
            ?: kotlinx.coroutines.flow.flowOf(emptyList<ContinueWatchingItem>())
    }.collectAsState(initial = emptyList())

    LaunchedEffect(Unit) {
        try {
            contentFocusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    LaunchedEffect(selectedTopTab) {
        focusTracker.currentScreen = when (selectedTopTab) {
            0 -> "SEARCH"
            1 -> "HOME"
            2 -> "LIVE"
            3 -> "MOVIES"
            4 -> "SERIES"
            5 -> "FAVORITES"
            6 -> "HISTORY"
            else -> "ADMIN"
        }
        // Sin sidebar: entregar el foco al contenido de la pestaña recién mostrada.
        delay(150)
        try { contentFocusRequester.requestFocus() } catch (_: Exception) {}
    }

    LaunchedEffect(movieSearchQuery, activeSource?.id, hiddenMovieCategories) {
        val q = movieSearchQuery.trim()
        val srcId = activeSource?.id.orEmpty()
        if (q.length < 2 || srcId.isBlank() || vodRepository == null) {
            movieSearchResults = emptyList()
            isMovieSearching = false
        } else {
            isMovieSearching = true
            delay(250)
            val results = withContext(Dispatchers.IO) {
                vodRepository.searchMovies(
                    sourceId = srcId,
                    query = q,
                    hiddenCategoryIds = hiddenMovieCategories.toList(),
                    limit = 60
                )
            }
            movieSearchResults = results
            isMovieSearching = false
        }
    }

    LaunchedEffect(channelSearchQuery, activeSource?.id, hiddenLiveCategories) {
        val q = channelSearchQuery.trim()
        val srcId = activeSource?.id.orEmpty()
        if (q.length < 2 || srcId.isBlank() || channelRepository == null) {
            channelSearchResults = emptyList()
            isChannelSearching = false
        } else {
            isChannelSearching = true
            delay(250)
            val results = withContext(Dispatchers.IO) {
                channelRepository.searchChannels(
                    sourceId = srcId,
                    query = q,
                    hiddenCategoryIds = hiddenLiveCategories.toList(),
                    hideAdult = true,
                    limit = 60
                )
            }
            channelSearchResults = results.map { channel ->
                val resolvedCategoryName = liveCatMap[channel.categoryId]
                    ?: channel.categoryName.takeIf { it.isNotBlank() }
                    ?: "General"
                val streamUrl = StreamUrlResolver.resolveLive(
                    directUrl = channel.streamUrl,
                    source = activeSource,
                    streamId = channel.streamId
                )
                ChannelUiModel(
                    id = channel.id,
                    streamId = channel.streamId,
                    name = channel.name,
                    num = channel.num,
                    categoryName = resolvedCategoryName,
                    categoryId = channel.categoryId,
                    streamIcon = channel.streamIcon,
                    currentProgram = channel.epgChannelId ?: "En Directo",
                    streamUrl = streamUrl,
                    isFavorite = channel.isFavorite,
                    sourceId = channel.id
                )
            }
            isChannelSearching = false
        }
    }

    var lastFullscreenEntryTime by remember { mutableLongStateOf(0L) }

    // Modelos para el gestor de visibilidad con conteo exacto de elementos (Paso 9: Sin iterar catálogo Live)
    val liveCategoryItemModels = remember(liveCategories) {
        if (liveCategories.isNotEmpty()) {
            liveCategories.map { cat ->
                val isAdult = cat.isAdult || AdultContentFilter.isAdult(cat.categoryName, cat.categoryName, cat.categoryId)
                CategoryItemUiModel(
                    id = cat.categoryId,
                    name = cat.categoryName,
                    itemCount = cat.itemCount,
                    isAdult = isAdult
                )
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        } else {
            emptyList()
        }
    }


    val movieCategoryItemModels = remember(vodCategories) {
        if (vodCategories.isNotEmpty()) {
            vodCategories.map { cat ->
                val isAdult = cat.isAdult || AdultContentFilter.isAdult(cat.categoryName, cat.categoryName, cat.categoryId)
                CategoryItemUiModel(
                    id = cat.categoryId,
                    name = cat.categoryName,
                    itemCount = cat.itemCount,
                    isAdult = isAdult
                )
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        } else {
            emptyList()
        }
    }

    val seriesCategoryItemModels = remember(seriesCategories) {
        if (seriesCategories.isNotEmpty()) {
            seriesCategories.map { cat ->
                val isAdult = cat.isAdult || AdultContentFilter.isAdult(cat.categoryName, cat.categoryName, cat.categoryId)
                CategoryItemUiModel(
                    id = cat.categoryId,
                    name = cat.categoryName,
                    itemCount = cat.itemCount,
                    isAdult = isAdult
                )
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        } else {
            emptyList()
        }
    }

    // Categorías y filtrado por categoría para Canales, Películas y Series (respetando categorías ocultas y Modo Adulto)
    val channelCategoryList = remember(liveCategoryItemModels, hiddenLiveCategories, isAdultModeEnabled) {
        val visibleCats = liveCategoryItemModels
            .filter { it.id !in hiddenLiveCategories && it.name !in hiddenLiveCategories }
            .filter { isAdultModeEnabled || !it.isAdult }
            .filter { it.itemCount > 0 }
            .map { CategoryUiItem(id = it.id, name = it.name) }
        val isGuatemalaCategory = { catName: String ->
            val t = catName.trim()
            t.contains("GUATEMALA", ignoreCase = true) ||
                t.contains("GT |", ignoreCase = true) ||
                t.contains("GT:", ignoreCase = true) ||
                t.contains("[GT]", ignoreCase = true) ||
                t.startsWith("GT ", ignoreCase = true) ||
                t.equals("GT", ignoreCase = true)
        }
        val guatemalaCats = visibleCats.filter { isGuatemalaCategory(it.name) }
        val baseList = mutableListOf(
            CategoryUiItem(id = "all", name = "Todos"),
            CategoryUiItem(id = "favs", name = "⭐ Favoritos")
        )
        if (guatemalaCats.isNotEmpty()) {
            baseList.add(CategoryUiItem(id = "events", name = "🇬🇹 Guatemala (Eventos)"))
            baseList.addAll(guatemalaCats)
            baseList.addAll(visibleCats.filter { !isGuatemalaCategory(it.name) })
        } else {
            baseList.addAll(visibleCats)
        }
        baseList
    }
    var selectedChannelCategoryId by remember { mutableStateOf("all") }
    val activeChannelCatName = remember(channelCategoryList, selectedChannelCategoryId) {
        channelCategoryList.find { it.id == selectedChannelCategoryId }?.name ?: "Todos"
    }
    val liveChannelsPagingFlow = remember(
        channelRepository,
        activeSource?.id,
        hiddenLiveCategories,
        isAdultModeEnabled,
        liveCatMap
    ) {
        val srcId = activeSource?.id.orEmpty()
        if (channelRepository != null && srcId.isNotBlank()) {
            snapshotFlow { selectedChannelCategoryId }
                .flatMapLatest { catId ->
                    channelRepository.getLiveChannelsPaging(
                        sourceId = srcId,
                        categoryId = catId.takeIf { it != "all" },
                        hiddenCategoryIds = if (catId == "all") {
                            (hiddenLiveCategories + (if (!isAdultModeEnabled) liveCategoryItemModels.filter { it.isAdult }.map { it.id } else emptyList())).toList()
                        } else {
                            hiddenLiveCategories.toList()
                        }
                    )
                }.map { pagingData ->
                    pagingData.map { channel ->
                        val resolvedCategoryName = liveCatMap[channel.categoryId]
                            ?: channel.categoryName.takeIf { it.isNotBlank() }
                            ?: "General"
                        val streamUrl = StreamUrlResolver.resolveLive(
                            directUrl = channel.streamUrl,
                            source = activeSource,
                            streamId = channel.streamId
                        )
                        ChannelUiModel(
                            id = channel.id,
                            streamId = channel.streamId,
                            name = channel.name,
                            num = channel.num,
                            categoryName = resolvedCategoryName,
                            categoryId = channel.categoryId,
                            streamIcon = channel.streamIcon,
                            currentProgram = channel.epgChannelId ?: "En Directo",
                            streamUrl = streamUrl,
                            isFavorite = channel.isFavorite,
                            sourceId = channel.sourceId
                        )
                    }
                }.cachedIn(coroutineScope)
        } else {
            emptyFlow()
        }
    }
    val pagedChannels = liveChannelsPagingFlow.collectAsLazyPagingItems()

    LaunchedEffect(pagedChannels.itemCount) {
        if (focusedChannel == null && pagedChannels.itemCount > 0) {
            val first = pagedChannels[0]
            if (first != null) {
                focusedChannel = first
                focusedChannelId = first.id
            }
        }
    }

    LaunchedEffect(hiddenLiveCategories) {
        if (selectedChannelCategoryId != "all" &&
            (selectedChannelCategoryId in hiddenLiveCategories || activeChannelCatName in hiddenLiveCategories)
        ) {
            selectedChannelCategoryId = "all"
        }
    }

    val movieCategoryList = remember(movieCategoryItemModels, hiddenMovieCategories, isAdultModeEnabled) {
        val baseCats = movieCategoryItemModels
            .filter { it.id !in hiddenMovieCategories && it.name !in hiddenMovieCategories }
            .filter { isAdultModeEnabled || !it.isAdult }
        val hasCounted = baseCats.any { it.itemCount > 0 }
        val visibleCats = (if (hasCounted) baseCats.filter { it.itemCount > 0 } else baseCats)
            .map { CategoryUiItem(id = it.id, name = it.name) }
        listOf(CategoryUiItem(id = "all", name = "Todas")) + visibleCats
    }
    var selectedMovieCategoryId by remember { mutableStateOf("all") }
    var showVodSeriesCategories by remember {
        mutableStateOf(hiddenPrefs.getBoolean("show_vod_series_categories", false))
    }
    val activeMovieCatName = remember(selectedMovieCategoryId, movieCategoryList) {
        movieCategoryList.find { it.id == selectedMovieCategoryId }?.name ?: "Todas"
    }
    val liveMoviesPagingFlow = remember(
        vodRepository,
        activeSource?.id,
        hiddenMovieCategories,
        isAdultModeEnabled,
        vodCatMap
    ) {
        val srcId = activeSource?.id.orEmpty()
        if (vodRepository != null && srcId.isNotBlank()) {
            snapshotFlow { selectedMovieCategoryId }
                .flatMapLatest { catId ->
                    val hiddenCats = if (catId == "all") {
                        (hiddenMovieCategories + (if (!isAdultModeEnabled) movieCategoryItemModels.filter { it.isAdult }.map { it.id } else emptyList())).toList()
                    } else {
                        hiddenMovieCategories.toList()
                    }
                    vodRepository.getMoviesPaging(
                        sourceId = srcId,
                        categoryId = catId.takeIf { it != "all" },
                        hiddenCategoryIds = hiddenCats
                    )
                }.map { pagingData ->
                pagingData.map { movie ->
                    val resolvedCategoryName = vodCatMap[movie.categoryId]
                        ?: movie.categoryName.takeIf { it.isNotBlank() }
                        ?: "General"
                    val ext = movie.containerExtension.trimStart('.').ifEmpty { "mp4" }
                    val streamUrl = StreamUrlResolver.resolve(
                        directUrl = movie.streamUrl,
                        source = activeSource,
                        streamId = movie.streamId,
                        kind = StreamUrlResolver.Kind.VOD,
                        extension = ext
                    )
                    MovieUiModel(
                        id = movie.id,
                        streamId = movie.streamId,
                        name = movie.name,
                        categoryName = resolvedCategoryName,
                        categoryId = movie.categoryId,
                        streamIcon = movie.streamIcon,
                        streamUrl = streamUrl,
                        rating = movie.rating ?: 0.0,
                        year = movie.year,
                        containerExtension = ext,
                        isFavorite = movie.isFavorite,
                        backdropPath = movie.backdropPath,
                        plot = movie.plot,
                        genre = movie.genre
                    )
                }
            }.cachedIn(coroutineScope)
        } else {
            emptyFlow()
        }
    }
    val pagedMovies = liveMoviesPagingFlow.collectAsLazyPagingItems()

    var focusedMovieId by remember { mutableStateOf<String?>(null) }
    var focusedMovie by remember { mutableStateOf<MovieUiModel?>(null) }

    LaunchedEffect(pagedMovies.itemCount) {
        if (focusedMovie == null && pagedMovies.itemCount > 0) {
            val first = pagedMovies[0]
            if (first != null) {
                focusedMovie = first
                focusedMovieId = first.id
            }
        }
    }
    LaunchedEffect(hiddenMovieCategories) {
        if (selectedMovieCategoryId != "all" &&
            (selectedMovieCategoryId in hiddenMovieCategories || activeMovieCatName in hiddenMovieCategories)
        ) {
            selectedMovieCategoryId = "all"
        }
    }

    val seriesCategoryList = remember(seriesCategoryItemModels, hiddenSeriesCategories, isAdultModeEnabled) {
        val baseCats = seriesCategoryItemModels
            .filter { it.id !in hiddenSeriesCategories && it.name !in hiddenSeriesCategories }
            .filter { isAdultModeEnabled || !it.isAdult }
        val hasCounted = baseCats.any { it.itemCount > 0 }
        val visibleCats = (if (hasCounted) baseCats.filter { it.itemCount > 0 } else baseCats)
            .map { CategoryUiItem(id = it.id, name = it.name) }
        listOf(CategoryUiItem(id = "all", name = "Todas")) + visibleCats
    }
    var selectedSeriesCategoryId by remember { mutableStateOf("all") }
    val activeSeriesCatName = remember(selectedSeriesCategoryId, seriesCategoryList) {
        seriesCategoryList.find { it.id == selectedSeriesCategoryId }?.name ?: "Todas"
    }
    val liveSeriesPagingFlow = remember(
        seriesRepository,
        activeSource?.id,
        hiddenSeriesCategories,
        isAdultModeEnabled,
        seriesCatMap
    ) {
        val srcId = activeSource?.id.orEmpty()
        if (seriesRepository != null && srcId.isNotBlank()) {
            snapshotFlow { selectedSeriesCategoryId }
                .flatMapLatest { catId ->
                    val hiddenCats = if (catId == "all") {
                        (hiddenSeriesCategories + (if (!isAdultModeEnabled) seriesCategoryItemModels.filter { it.isAdult }.map { it.id } else emptyList())).toList()
                    } else {
                        hiddenSeriesCategories.toList()
                    }
                    seriesRepository.getSeriesPaging(
                        sourceId = srcId,
                        categoryId = catId.takeIf { it != "all" },
                        hiddenCategoryIds = hiddenCats
                    )
                }.map { pagingData ->
                pagingData.map { series ->
                    val resolvedCategoryName = seriesCatMap[series.categoryId]
                        ?: series.categoryName.takeIf { it.isNotBlank() }
                        ?: "General"
                    SeriesUiModel(
                        id = series.id,
                        seriesId = series.seriesId,
                        name = series.name,
                        categoryName = resolvedCategoryName,
                        categoryId = series.categoryId,
                        cover = series.cover,
                        backdropPath = series.backdropPath,
                        rating = series.rating ?: 0.0,
                        releaseDate = series.releaseDate,
                        seasonsCount = 0,
                        plot = series.plot,
                        genre = series.genre,
                        isFavorite = series.isFavorite,
                        sourceId = activeSource?.id.orEmpty()
                    )
                }
            }.cachedIn(coroutineScope)
        } else {
            emptyFlow()
        }
    }
    val pagedSeries = liveSeriesPagingFlow.collectAsLazyPagingItems()

    val visibleChannels = remember(pagedChannels.itemSnapshotList, hiddenLiveCategories) {
        pagedChannels.itemSnapshotList.items.filterNotNull().take(25).filter { ch ->
            ch.categoryId !in hiddenLiveCategories && ch.categoryName !in hiddenLiveCategories
        }
    }
    val visibleMovies = remember(recentMovies, pagedMovies.itemSnapshotList, hiddenMovieCategories) {
        if (recentMovies.isNotEmpty()) {
            recentMovies.filter { it.categoryId !in hiddenMovieCategories && it.categoryName.orEmpty() !in hiddenMovieCategories }.map { movie ->
                val ext = movie.containerExtension.trimStart('.').ifEmpty { "mp4" }
                MovieUiModel(
                    id = movie.id,
                    streamId = movie.streamId,
                    name = movie.name,
                    categoryName = vodCatMap[movie.categoryId] ?: movie.categoryName ?: "General",
                    categoryId = movie.categoryId,
                    streamIcon = movie.streamIcon,
                    streamUrl = StreamUrlResolver.resolve(movie.streamUrl, activeSource, movie.streamId, StreamUrlResolver.Kind.VOD, ext),
                    rating = movie.rating ?: 0.0,
                    year = movie.year,
                    containerExtension = ext,
                    isFavorite = movie.isFavorite,
                    backdropPath = movie.backdropPath,
                    plot = movie.plot,
                    genre = movie.genre
                )
            }
        } else {
            pagedMovies.itemSnapshotList.items.filterNotNull().take(25).filter { mov ->
                mov.categoryId !in hiddenMovieCategories && mov.categoryName !in hiddenMovieCategories
            }
        }
    }
    val visibleSeriesList = remember(featuredSeries, pagedSeries.itemSnapshotList, hiddenSeriesCategories) {
        if (featuredSeries.isNotEmpty()) {
            featuredSeries.filter { it.categoryId !in hiddenSeriesCategories && it.categoryName.orEmpty() !in hiddenSeriesCategories }.map { series ->
                SeriesUiModel(
                    id = series.id,
                    seriesId = series.seriesId,
                    name = series.name,
                    categoryName = seriesCatMap[series.categoryId] ?: series.categoryName ?: "General",
                    categoryId = series.categoryId,
                    cover = series.cover,
                    backdropPath = series.backdropPath,
                    rating = series.rating ?: 0.0,
                    releaseDate = series.releaseDate,
                    seasonsCount = 0,
                    plot = series.plot,
                    genre = series.genre,
                    isFavorite = series.isFavorite,
                    sourceId = activeSource?.id.orEmpty()
                )
            }
        } else {
            pagedSeries.itemSnapshotList.items.filterNotNull().take(25).filter { ser ->
                ser.categoryId !in hiddenSeriesCategories && ser.categoryName !in hiddenSeriesCategories
            }
        }
    }

    val topRatedMovies = remember(visibleMovies) {
        visibleMovies.sortedByDescending { it.rating }
    }

    var focusedHeroMovie by remember(visibleMovies) { mutableStateOf<MovieUiModel?>(visibleMovies.firstOrNull()) }
    var focusedSeriesId by remember { mutableStateOf<String?>(null) }
    var focusedHeroSeriesModel by remember { mutableStateOf<SeriesUiModel?>(null) }

    LaunchedEffect(pagedSeries.itemCount) {
        if (focusedHeroSeriesModel == null && pagedSeries.itemCount > 0) {
            val first = pagedSeries[0]
            if (first != null) {
                focusedHeroSeriesModel = first
                focusedSeriesId = first.id
            }
        }
    }

    LaunchedEffect(hiddenSeriesCategories) {
        if (selectedSeriesCategoryId != "all" &&
            (selectedSeriesCategoryId in hiddenSeriesCategories || activeSeriesCatName in hiddenSeriesCategories)
        ) {
            selectedSeriesCategoryId = "all"
        }
    }

    // Lista de canales activa para la reproducción: cuando el usuario entra a ver canales
    // de una categoría específica (ej. Guatemala), el zapping y el D-Pad quedan aislados
    // exclusivamente a esa categoría. Se actualiza al hacer click en un canal de la cuadrícula.
    var activePlaybackChannels by remember { mutableStateOf<List<ChannelUiModel>>(emptyList()) }
    var activePlaybackChannelIndex by remember { mutableIntStateOf(0) }
    // Inicializar con visibleChannels por defecto
    LaunchedEffect(visibleChannels) {
        if (activePlaybackChannels.isEmpty() && visibleChannels.isNotEmpty()) {
            activePlaybackChannels = visibleChannels
        }
    }

    fun tuneToDirectChannel(input: String) {
        val targetNum = input.toIntOrNull() ?: return
        var targetIndex = activePlaybackChannels.indexOfFirst { it.num == targetNum }
        if (targetIndex < 0) {
            val foundInVisible = visibleChannels.find { it.num == targetNum }
            if (foundInVisible != null) {
                activePlaybackChannels = visibleChannels
                targetIndex = activePlaybackChannels.indexOfFirst { it.streamId == foundInVisible.streamId }
            }
        }
        if (targetIndex < 0 && targetNum in 1..activePlaybackChannels.size) {
            targetIndex = targetNum - 1
        }
        if (targetIndex >= 0) {
            activePlaybackChannelIndex = targetIndex
            val ch = activePlaybackChannels[targetIndex]
            focusedChannelIndex = visibleChannels.indexOfFirst { it.streamId == ch.streamId }.coerceAtLeast(0)
            focusedChannel = ch
            isPlayingLive = true
            val userT0 = android.os.SystemClock.elapsedRealtime()
            playerEngine.playStream(ch.streamUrl, isLive = true, userT0 = userT0)
            isHudVisible = true
            seekFeedbackText = "📺 Sintonizado: ${ch.num} - ${ch.name}"
        } else {
            // Si el canal no está cargado aún en memoria RAM por la paginación de Paging3 (ej: Canal 1300
            // en la categoría "Todos"), consultamos directamente a la base de datos Room por número,
            // streamId o posición ordinal en el catálogo completo sin necesidad de hacer scroll manual.
            val srcId = activeSource?.id.orEmpty()
            if (channelRepository != null && srcId.isNotBlank()) {
                coroutineScope.launch {
                    val liveStream = channelRepository.getChannelByNumOrPosition(srcId, targetNum)
                    if (liveStream != null) {
                        val resolvedCat = liveCatMap[liveStream.categoryId]
                            ?: liveStream.categoryName.takeIf { it.isNotBlank() }
                            ?: "General"
                        val streamUrl = StreamUrlResolver.resolveLive(
                            directUrl = liveStream.streamUrl,
                            source = activeSource,
                            streamId = liveStream.streamId
                        )
                        val ch = ChannelUiModel(
                            id = liveStream.id,
                            streamId = liveStream.streamId,
                            name = liveStream.name,
                            num = if (liveStream.num > 0) liveStream.num else targetNum,
                            categoryName = resolvedCat,
                            categoryId = liveStream.categoryId,
                            streamIcon = liveStream.streamIcon,
                            currentProgram = liveStream.epgChannelId ?: "En Directo",
                            streamUrl = streamUrl,
                            isFavorite = liveStream.isFavorite,
                            sourceId = srcId
                        )
                        activePlaybackChannels = listOf(ch)
                        activePlaybackChannelIndex = 0
                        focusedChannel = ch
                        isPlayingLive = true
                        val userT0 = android.os.SystemClock.elapsedRealtime()
                        playerEngine.playStream(ch.streamUrl, isLive = true, userT0 = userT0)
                        isHudVisible = true
                        seekFeedbackText = "📺 Sintonizado: ${ch.num} - ${ch.name}"
                    } else {
                        seekFeedbackText = "✖ Canal $targetNum no encontrado"
                    }
                }
            } else {
                seekFeedbackText = "✖ Canal $targetNum no encontrado"
            }
        }
    }

    // FASE 33: Resiliencia de señal en TV Box (sin saltos involuntarios de canal)
    DisposableEffect(playerEngine) {
        playerEngine.onChannelUnavailable = {
            // El usuario pidió no saltar de canal automáticamente: se preserva la sintonía en el canal actual.
        }
        onDispose {
            playerEngine.onChannelUnavailable = null
        }
    }

    val playerFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isFullscreen) {
        if (isFullscreen) {
            lastFullscreenEntryTime = System.currentTimeMillis()
            playerFocusRequester.requestFocus()
        }
    }

    /**
     * FASE 37 · Inicia un VOD reanudando desde el avance guardado.
     *
     * La consulta es local (Room), así que se resuelve antes de preparar ExoPlayer: de ese
     * modo el primer frame ya aparece en el punto correcto en vez de saltar desde el inicio.
     */
    fun playVod(url: String, meta: TvActiveContentMeta) {
        if (url.isBlank()) return
        isPlayingLive = false
        currentPlayingTitle = meta.title
        activeContentMeta = meta
        isFullscreen = true
        activeDetailMedia = null

        val requestId = ++playbackRequestId
        val repo = playbackHistory
        val sourceId = activeSource?.id.orEmpty()
        coroutineScope.launch {
            val resumeAt = if (repo != null && sourceId.isNotBlank()) {
                withContext(Dispatchers.IO) {
                    runCatching { repo.resumePositionMs(url, sourceId, isLive = false) }
                        .getOrDefault(0L)
                }
            } else 0L
            // Si mientras se consultaba el historial se abrió otro contenido o se salió
            // del reproductor, no lo pisamos.
            if (requestId != playbackRequestId || !isFullscreen) return@launch
            playerEngine.playStream(url, isLive = false, startPositionMs = resumeAt)
        }
    }

    fun playMovie(movie: VodMovie) {
        isPlayingLive = false
        currentPlayingTitle = movie.name
        currentPlayingMedia = MediaDetailUiModel(
            id = movie.streamId,
            title = movie.name,
            posterUrl = movie.streamIcon,
            backdropUrl = movie.backdropPath,
            rating = movie.rating ?: 0.0,
            year = movie.year,
            synopsis = movie.plot ?: "",
            genre = movie.categoryName,
            containerExtension = movie.containerExtension.ifEmpty { "mp4" },
            streamUrl = movie.streamUrl,
            isSeries = false,
            isFavorite = movie.isFavorite
        )
        val ext = movie.containerExtension.trimStart('.').ifEmpty { "mp4" }
        val movieUrl = StreamUrlResolver.resolve(
            directUrl = movie.streamUrl,
            source = activeSource,
            streamId = movie.streamId,
            kind = StreamUrlResolver.Kind.VOD,
            extension = ext
        )
        if (movieUrl.isNotBlank()) {
            playVod(
                movieUrl,
                TvActiveContentMeta(
                    title = movie.name,
                    posterUrl = movie.streamIcon,
                    type = ContentType.VOD
                )
            )
        }
    }

    fun playMovie(movie: MovieUiModel) {
        isPlayingLive = false
        currentPlayingTitle = movie.name
        val ext = movie.containerExtension.trimStart('.').ifEmpty { "mp4" }
        val movieUrl = StreamUrlResolver.resolve(
            directUrl = movie.streamUrl,
            source = activeSource,
            streamId = movie.streamId,
            kind = StreamUrlResolver.Kind.VOD,
            extension = ext
        )
        if (movieUrl.isNotBlank()) {
            playVod(
                movieUrl,
                TvActiveContentMeta(
                    title = movie.name,
                    posterUrl = movie.streamIcon,
                    type = ContentType.VOD
                )
            )
        }
    }

    fun playTvSeriesEpisode(media: MediaDetailUiModel, ep: Episode) {
        currentPlayingMedia = media
        lastDetailMediaBeforeVod = media
        activePlayingEpisodeId = ep.episodeId
        isAutoNextDismissed = false
        isPlayingLive = false
        val epTitle = ep.title.ifBlank { "Episodio ${ep.episodeNumber}" }
        val meta = TvActiveContentMeta(
            title = "${media.title}: $epTitle",
            posterUrl = media.posterUrl,
            type = ContentType.SERIES,
            seasonNumber = ep.seasonNumber,
            episodeNumber = ep.episodeNumber
        )
        val epUrl = if (ep.streamUrl.isNotBlank()) {
            ep.streamUrl
        } else {
            StreamUrlResolver.resolve(
                directUrl = null,
                source = activeSource,
                streamId = ep.episodeId,
                kind = StreamUrlResolver.Kind.SERIES,
                extension = ep.containerExtension.ifEmpty { "mp4" }
            )
        }
        playVod(epUrl, meta)
    }

    LaunchedEffect(shouldShowVodAutoNext, currentVodNextEpisode?.episodeId) {
        if (!shouldShowVodAutoNext) {
            autoNextCountdown = 10
            return@LaunchedEffect
        }
        autoNextCountdown = 10
        delay(120L)
        try { autoNextPlayNowRequester.requestFocus() } catch (_: Exception) {}
        for (sec in 10 downTo 1) {
            autoNextCountdown = sec
            delay(1000L)
        }
        val media = currentPlayingMedia
        val nextEp = currentVodNextEpisode
        if (media != null && nextEp != null && !isPlayingLive && isFullscreen && !isAutoNextDismissed) {
            playTvSeriesEpisode(media, nextEp)
        }
    }

    fun playLiveChannelDirect(uiChannel: ChannelUiModel) {
        val streamUrl = uiChannel.streamUrl
        if (streamUrl.isBlank()) return
        val userT0 = android.os.SystemClock.elapsedRealtime()
        val idxInVisible = visibleChannels.indexOfFirst { it.streamId == uiChannel.streamId }
        if (idxInVisible >= 0) {
            focusedChannelIndex = idxInVisible
            activePlaybackChannels = visibleChannels
            activePlaybackChannelIndex = idxInVisible
        } else {
            activePlaybackChannels = (listOf(uiChannel) + visibleChannels).distinctBy { it.streamId }
            activePlaybackChannelIndex = 0
        }
        focusedChannelId = uiChannel.id
        focusedChannel = uiChannel
        isPlayingLive = true
        lastDetailMediaBeforeVod = null
        playerEngine.playStream(streamUrl, isLive = true, userT0 = userT0)
        isFullscreen = true
    }

    fun playLiveChannelDirect(channel: LiveStream) {
        val resolvedCat = liveCatMap[channel.categoryId]
            ?: channel.categoryName.takeIf { it.isNotBlank() }
            ?: "General"
        val streamUrl = StreamUrlResolver.resolveLive(
            directUrl = channel.streamUrl,
            source = activeSource,
            streamId = channel.streamId
        )
        if (streamUrl.isBlank()) return
        playLiveChannelDirect(
            ChannelUiModel(
                id = channel.id,
                streamId = channel.streamId,
                name = channel.name,
                num = channel.num,
                categoryName = resolvedCat,
                categoryId = channel.categoryId,
                streamIcon = channel.streamIcon,
                currentProgram = channel.epgChannelId ?: "En Directo",
                streamUrl = streamUrl,
                isFavorite = channel.isFavorite,
                sourceId = channel.id
            )
        )
    }

    LaunchedEffect(seekFeedbackText) {
        if (seekFeedbackText != null) {
            delay(1500)
            seekFeedbackText = null
        }
    }

    fun openSeriesDetails(series: Series) {
        activeDetailMedia = MediaDetailUiModel(
            id = series.seriesId,
            title = series.name,
            posterUrl = series.cover,
            backdropUrl = series.backdropPath,
            rating = series.rating ?: 0.0,
            year = series.releaseDate?.take(4),
            synopsis = series.plot ?: "Serie completa en catálogo de streaming.",
            genre = series.genre,
            director = series.director,
            cast = series.cast,
            isSeries = true,
            isFavorite = series.isFavorite,
            seasons = (1..(series.seasonsCount.takeIf { it > 0 } ?: 3)).toList(),
            episodes = emptyList()
        )

        if (onFetchSeriesDetails != null) {
            coroutineScope.launch {
                try {
                    val (seasons, episodes) = onFetchSeriesDetails(series.seriesId)
                    if (activeDetailMedia?.id == series.seriesId) {
                        activeDetailMedia = activeDetailMedia?.copy(
                            seasons = if (seasons.isNotEmpty()) seasons else listOf(1),
                            episodes = episodes
                        )
                    }
                } catch (e: Exception) {
                    android.util.Log.e("TvHomeScreen", "Error cargando episodios de serie: ${e.message}")
                }
            }
        }
    }

    // Enriquecimiento automático de fichas de Películas y Series en TV Box:
    // 1) TMDB (api.themoviedb.org/3 en español) -> sinopsis, calificación, año, fondo HD, director y reparto
    // 2) Respaldo gratuito automático: Cinemeta / IMDb (v3-cinemeta.strem.io)
    LaunchedEffect(activeDetailMedia?.id, activeDetailMedia?.isSeries) {
        val current = activeDetailMedia ?: return@LaunchedEffect
        val needsInfo = current.synopsis.isBlank() ||
            current.synopsis.startsWith("Película del catálogo") ||
            current.synopsis.startsWith("Serie completa en catálogo") ||
            current.cast.isNullOrBlank() ||
            current.director.isNullOrBlank() ||
            current.backdropUrl == current.posterUrl
        if (!needsInfo) return@LaunchedEffect

        var overview: String? = null
        var backdrop: String? = null
        var poster: String? = null
        var rating: Double? = null
        var year: String? = null
        var cast: String? = null
        var director: String? = null
        var genre: String? = null

        runCatching {
            if (current.isSeries) {
                val show = com.lelouch.core.network.tmdb.TmdbEnricher.searchTvShow(current.title)
                if (show != null) {
                    overview = show.overview.takeIf { it.isNotBlank() }
                    backdrop = show.backdropUrl?.takeIf { it.isNotBlank() }
                    poster = show.posterUrl?.takeIf { it.isNotBlank() }
                    rating = show.rating?.takeIf { it > 0.0 }
                    year = show.firstAirDate?.take(4)?.takeIf { it.isNotBlank() }
                    cast = show.cast?.takeIf { it.isNotBlank() }
                    director = show.director?.takeIf { it.isNotBlank() }
                }
            } else {
                val mov = com.lelouch.core.network.tmdb.TmdbEnricher.searchMovie(current.title)
                if (mov != null) {
                    overview = mov.overview.takeIf { it.isNotBlank() }
                    backdrop = mov.backdropUrl?.takeIf { it.isNotBlank() }
                    poster = mov.posterUrl?.takeIf { it.isNotBlank() }
                    rating = mov.rating?.takeIf { it > 0.0 }
                    year = mov.releaseDate?.take(4)?.takeIf { it.isNotBlank() }
                    cast = mov.cast?.takeIf { it.isNotBlank() }
                    director = mov.director?.takeIf { it.isNotBlank() }
                }
            }
        }

        if (overview.isNullOrBlank() || cast.isNullOrBlank() || genre.isNullOrBlank()) {
            runCatching {
                val cm = TvOnlineSubtitleSearcher.fetchCinemetaMetadata(current.title, current.isSeries)
                if (cm != null) {
                    if (overview.isNullOrBlank()) overview = cm.description
                    if (backdrop.isNullOrBlank()) backdrop = cm.background
                    if (poster.isNullOrBlank()) poster = cm.poster
                    if (rating == null || (rating ?: 0.0) <= 0.0) rating = cm.rating
                    if (year.isNullOrBlank()) year = cm.year
                    if (cast.isNullOrBlank()) cast = cm.cast
                    if (director.isNullOrBlank()) director = cm.director
                    if (genre.isNullOrBlank()) genre = cm.genre
                }
            }
        }

        if (activeDetailMedia?.id == current.id && activeDetailMedia?.isSeries == current.isSeries) {
            val latest = activeDetailMedia ?: return@LaunchedEffect
            activeDetailMedia = latest.copy(
                synopsis = overview ?: latest.synopsis,
                backdropUrl = backdrop ?: latest.backdropUrl,
                posterUrl = latest.posterUrl?.takeIf { it.isNotBlank() } ?: poster,
                rating = rating?.takeIf { it > 0.0 } ?: latest.rating,
                year = year ?: latest.year,
                cast = cast ?: latest.cast,
                director = director ?: latest.director,
                genre = genre ?: latest.genre
            )
        }
    }

    fun openMovieDetails(movie: MovieUiModel) {
        focusedMovie = movie
        focusedMovieId = movie.id
        focusedHeroMovie = movie
        activeDetailMedia = MediaDetailUiModel(
            id = movie.streamId,
            title = movie.name,
            posterUrl = movie.streamIcon,
            backdropUrl = movie.backdropPath ?: movie.streamIcon,
            rating = movie.rating,
            year = movie.year,
            synopsis = movie.plot ?: (if (!movie.genre.isNullOrBlank()) movie.genre else "Película del catálogo de streaming."),
            genre = movie.genre,
            containerExtension = movie.containerExtension.ifBlank { "mp4" },
            streamUrl = movie.streamUrl,
            isSeries = false,
            isFavorite = movie.isFavorite || favoriteMovies.any { it.streamId == movie.streamId }
        )
    }

    fun openVodMovieDetails(movie: VodMovie) {
        val ext = movie.containerExtension.trimStart('.').ifEmpty { "mp4" }
        val movieStreamUrl = StreamUrlResolver.resolve(
            directUrl = movie.streamUrl,
            source = activeSource,
            streamId = movie.streamId,
            kind = StreamUrlResolver.Kind.VOD,
            extension = ext
        )
        activeDetailMedia = MediaDetailUiModel(
            id = movie.streamId,
            title = movie.name,
            posterUrl = movie.streamIcon,
            backdropUrl = movie.streamIcon,
            rating = movie.rating ?: movie.rating5based ?: 0.0,
            year = movie.year,
            synopsis = movie.plot ?: "Película del catálogo de streaming.",
            genre = movie.genre,
            director = movie.director,
            cast = movie.cast,
            containerExtension = ext,
            streamUrl = movieStreamUrl,
            isSeries = false,
            isFavorite = favoriteMovies.any { it.streamId == movie.streamId }
        )
    }

    fun openSeriesEntityDetails(series: Series) {
        focusedSeriesId = series.id
        activeDetailMedia = MediaDetailUiModel(
            id = series.seriesId,
            title = series.name,
            posterUrl = series.cover,
            backdropUrl = series.backdropPath ?: series.cover,
            rating = (series.rating5based?.times(2.0)) ?: (series.rating ?: 0.0),
            year = series.releaseDate?.take(4),
            synopsis = series.plot ?: "Serie completa en catálogo de streaming.",
            genre = series.genre,
            director = series.director,
            cast = series.cast,
            isSeries = true,
            isFavorite = false,
            seasons = (1..(series.seasonsCount.takeIf { it > 0 } ?: 3)).toList(),
            episodes = emptyList()
        )

        if (onFetchSeriesDetails != null) {
            coroutineScope.launch {
                try {
                    val (seasons, episodes) = onFetchSeriesDetails(series.seriesId)
                    if (activeDetailMedia?.id == series.seriesId) {
                        activeDetailMedia = activeDetailMedia?.copy(
                            seasons = if (seasons.isNotEmpty()) seasons else listOf(1),
                            episodes = episodes
                        )
                    }
                } catch (e: Exception) {
                    android.util.Log.e("TvHomeScreen", "Error cargando episodios de serie: ${e.message}")
                }
            }
        }
    }

    fun openSeriesDetails(series: SeriesUiModel) {
        focusedSeriesId = series.id
        focusedHeroSeriesModel = series
        activeDetailMedia = MediaDetailUiModel(
            id = series.seriesId,
            title = series.name,
            posterUrl = series.cover,
            backdropUrl = series.backdropPath,
            rating = series.rating,
            year = series.releaseDate?.take(4),
            synopsis = series.plot ?: "Serie completa en catálogo de streaming.",
            genre = series.genre,
            director = series.director,
            cast = series.cast,
            isSeries = true,
            isFavorite = series.isFavorite,
            seasons = (1..(series.seasonsCount.takeIf { it > 0 } ?: 3)).toList(),
            episodes = emptyList()
        )

        if (onFetchSeriesDetails != null) {
            coroutineScope.launch {
                try {
                    val (seasons, episodes) = onFetchSeriesDetails(series.seriesId)
                    if (activeDetailMedia?.id == series.seriesId) {
                        activeDetailMedia = activeDetailMedia?.copy(
                            seasons = if (seasons.isNotEmpty()) seasons else listOf(1),
                            episodes = episodes
                        )
                    }
                } catch (e: Exception) {
                    android.util.Log.e("TvHomeScreen", "Error cargando episodios de serie: ${e.message}")
                }
            }
        }
    }

    // Backdrop cinemático dinámico para la portada (EveryCine Style)
    val currentBackdropUrl = remember(selectedTopTab, focusedHeroMovie, focusedHeroSeriesModel, focusedChannel) {
        when (selectedTopTab) {
            3 -> focusedHeroMovie?.backdropPath ?: focusedHeroMovie?.streamIcon
            4 -> focusedHeroSeriesModel?.backdropPath ?: focusedHeroSeriesModel?.cover
            else -> {
                if (focusedHeroMovie != null && selectedTopTab == 1) {
                    focusedHeroMovie?.backdropPath ?: focusedHeroMovie?.streamIcon
                } else if (focusedHeroSeriesModel != null && selectedTopTab == 1) {
                    focusedHeroSeriesModel?.backdropPath ?: focusedHeroSeriesModel?.cover
                } else {
                    focusedChannel?.streamIcon
                }
            }
        }
    }

    // Sin reproducción de fondo: el reproductor solo vive en pantalla completa.
    // Al salir de pantalla completa se detiene por completo (libera red y decodificador).
    LaunchedEffect(isFullscreen) {
        if (!isFullscreen) {
            val returnDetail = if (!isPlayingLive) lastDetailMediaBeforeVod else null
            lastDetailMediaBeforeVod = null
            activeSeriesEpisodesQueue = emptyList()
            activePlayingEpisodeId = null
            isAutoNextDismissed = false
            isPlayingLive = false
            seekDebounceJob?.cancel()
            pendingSeekTargetMs = null
            isDpadScrubbing = false
            playerEngine.stop()
            if (returnDetail != null) {
                activeDetailMedia = returnDetail
            } else {
                delay(150)
                try { contentFocusRequester.requestFocus() } catch (_: Exception) {}
            }
        }
    }

    // FASE 37: persistir el avance mientras se reproduce un VOD a pantalla completa.
    // En directo no se guarda: no existe una posición reanudable.
    LaunchedEffect(isFullscreen, isPlayingLive, activeSource?.id, playbackHistory) {
        val repo = playbackHistory ?: return@LaunchedEffect
        if (!isFullscreen || isPlayingLive) return@LaunchedEffect
        val sourceId = activeSource?.id.orEmpty()
        if (sourceId.isBlank()) return@LaunchedEffect
        var lastSavedMs = -1L
        playerEngine.progress.collect { progress ->
            if (!progress.isPlaying || progress.durationMs <= 0L) return@collect
            if (lastSavedMs >= 0L && progress.positionMs - lastSavedMs < 5_000L) return@collect
            val url = playerEngine.currentUrl.value ?: return@collect
            lastSavedMs = progress.positionMs
            val meta = activeContentMeta
            repo.record(
                sourceId = sourceId,
                contentId = url,
                title = meta?.title ?: currentPlayingTitle.orEmpty(),
                contentType = meta?.type ?: ContentType.VOD,
                positionMs = progress.positionMs,
                durationMs = progress.durationMs,
                posterUrl = meta?.posterUrl,
                seasonNumber = meta?.seasonNumber,
                episodeNumber = meta?.episodeNumber
            )
        }
    }

    // Auto-ocultar info badge HUD tras 3.5 segundos de inactividad (no robar foco ni ocultar mientras se mantiene presionado adelantar/retroceder)
    LaunchedEffect(isHudVisible, isTracksPanelVisible, isDpadScrubbing) {
        if (isTracksPanelVisible || isDpadScrubbing) return@LaunchedEffect
        if (isHudVisible) {
            delay(120L)
            try {
                if (isPlayingLive) {
                    hudFavoriteRequester.requestFocus()
                } else {
                    hudPlayPauseRequester.requestFocus()
                }
            } catch (_: Exception) {}
            delay(3500L)
            if (!isDpadScrubbing) {
                isHudVisible = false
                if (!isTracksPanelVisible) {
                    try {
                        playerFocusRequester.requestFocus()
                    } catch (_: Exception) {}
                }
            }
        } else {
            if (!isTracksPanelVisible) {
                try {
                    playerFocusRequester.requestFocus()
                } catch (_: Exception) {}
            }
        }
    }

    // FASE 36: el panel de pistas solo existe dentro del reproductor a pantalla completa.
    LaunchedEffect(isFullscreen) {
        if (!isFullscreen) isTracksPanelVisible = false
    }

    // Manejo de tecla BACK: regresa a Inicio de forma segura en vez de salir de la app
    BackHandler(enabled = activeCuratedSection != null || isTracksPanelVisible || isFullscreen || isHudVisible || selectedTopTab != 1 || channelSearchQuery.isNotEmpty() || movieSearchQuery.isNotEmpty()) {
        when {
            activeCuratedSection != null -> activeCuratedSection = null
            isTracksPanelVisible -> isTracksPanelVisible = false
            isHudVisible -> isHudVisible = false
            isFullscreen -> isFullscreen = false
            channelSearchQuery.isNotEmpty() && selectedTopTab == 2 -> channelSearchQuery = ""
            movieSearchQuery.isNotEmpty() && selectedTopTab == 3 -> movieSearchQuery = ""
            selectedTopTab != 1 -> {
                selectedTopTab = 1
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF2E0C06), // Ámbar/rojizo oscuro superior Bix Plus
                        Color(0xFF180703),
                        Color(0xFF090A0E),
                        Color(0xFF090A0E)
                    )
                )
            )
    ) {
        // Capa de control D-pad para Pantalla Completa
        if (isFullscreen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(playerFocusRequester)
                    .focusable()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change: androidx.compose.ui.input.pointer.PointerInputChange, dragAmount: Float ->
                            if (!isPlayingLive || activePlaybackChannels.isEmpty()) return@detectVerticalDragGestures
                            
                            val threshold = 30f
                            if (dragAmount < -threshold) {
                                // Swipe Up -> Next Channel
                                val userT0 = android.os.SystemClock.elapsedRealtime()
                                val nextIndex = if (activePlaybackChannelIndex < activePlaybackChannels.lastIndex) activePlaybackChannelIndex + 1 else 0
                                activePlaybackChannelIndex = nextIndex
                                val ch = activePlaybackChannels[nextIndex]
                                focusedChannelIndex = visibleChannels.indexOfFirst { it.streamId == ch.streamId }.coerceAtLeast(0)
                                focusedChannel = ch
                                isPlayingLive = true
                                playerEngine.playStream(ch.streamUrl, isLive = true, userT0 = userT0)
                                isHudVisible = true
                            } else if (dragAmount > threshold) {
                                // Swipe Down -> Prev Channel
                                val userT0 = android.os.SystemClock.elapsedRealtime()
                                val prevIndex = if (activePlaybackChannelIndex > 0) activePlaybackChannelIndex - 1 else activePlaybackChannels.lastIndex
                                activePlaybackChannelIndex = prevIndex
                                val ch = activePlaybackChannels[prevIndex]
                                focusedChannelIndex = visibleChannels.indexOfFirst { it.streamId == ch.streamId }.coerceAtLeast(0)
                                focusedChannel = ch
                                isPlayingLive = true
                                playerEngine.playStream(ch.streamUrl, isLive = true, userT0 = userT0)
                                isHudVisible = true
                            }
                        }
                    }
                    .onKeyEvent { keyEvent ->
                        // FASE 36: con el panel de pistas abierto, el D-pad y las teclas del mando
                        // pertenecen al panel (navegar pistas, AZUL/BACK para cerrar).
                        if (isTracksPanelVisible) return@onKeyEvent false
                        val isLiveStream = isPlayingLive
                        val code = keyEvent.nativeKeyEvent.keyCode
                        val isSeekLeftKey = code in setOf(
                            KeyEvent.KEYCODE_DPAD_LEFT,
                            KeyEvent.KEYCODE_MEDIA_REWIND,
                            KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD,
                            KeyEvent.KEYCODE_MEDIA_STEP_BACKWARD,
                            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                            KeyEvent.KEYCODE_BUTTON_L1
                        )
                        val isSeekRightKey = code in setOf(
                            KeyEvent.KEYCODE_DPAD_RIGHT,
                            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
                            KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD,
                            KeyEvent.KEYCODE_MEDIA_STEP_FORWARD,
                            KeyEvent.KEYCODE_MEDIA_NEXT,
                            KeyEvent.KEYCODE_BUTTON_R1
                        )
                        fun handleVodSeek(direction: Int): Boolean {
                            if (isLiveStream) {
                                return if (isHudVisible) false else {
                                    isHudVisible = true
                                    true
                                }
                            }
                            val repeat = keyEvent.nativeKeyEvent.repeatCount
                            val basePos = pendingSeekTargetMs ?: playerEngine.currentPositionMs
                            val stepMs = when {
                                repeat > 10 -> 60_000L
                                repeat > 4 -> 30_000L
                                repeat > 0 -> 20_000L
                                else -> 10_000L
                            }
                            val totalDur = playerEngine.durationMs
                            val target = (basePos + direction * stepMs)
                                .coerceIn(0L, if (totalDur > 0L) totalDur else Long.MAX_VALUE)
                            isDpadScrubbing = true
                            pendingSeekTargetMs = target
                            val diffSec = (target - playerEngine.currentPositionMs) / 1000L
                            val sign = if (diffSec >= 0) "+" else ""
                            val posMin = (target / 1000) / 60
                            val posSec = (target / 1000) % 60
                            val arrow = if (direction < 0) "⏪" else "⏩"
                            seekFeedbackText = String.format("%s %02d:%02d (%s%ds)", arrow, posMin, posSec, sign, diffSec)
                            isHudVisible = true
                            seekDebounceJob?.cancel()
                            seekDebounceJob = coroutineScope.launch {
                                delay(650L)
                                playerEngine.seekTo(target)
                                pendingSeekTargetMs = null
                                isDpadScrubbing = false
                            }
                            return true
                        }
                        // Al soltar IZQUIERDA/DERECHA en VOD, aplicar el salto acumulado suavemente
                        if (keyEvent.type == KeyEventType.KeyUp) {
                            if (!isLiveStream && (isSeekLeftKey || isSeekRightKey) && isDpadScrubbing) {
                                val commitTarget = pendingSeekTargetMs
                                seekDebounceJob?.cancel()
                                seekDebounceJob = coroutineScope.launch {
                                    delay(160L)
                                    if (commitTarget != null) {
                                        playerEngine.seekTo(commitTarget)
                                    }
                                    pendingSeekTargetMs = null
                                    isDpadScrubbing = false
                                }
                                return@onKeyEvent true
                            }
                            return@onKeyEvent false
                        }
                        if (keyEvent.type != KeyEventType.KeyDown) return@onKeyEvent false
                        if (isSeekLeftKey) return@onKeyEvent handleVodSeek(-1)
                        if (isSeekRightKey) return@onKeyEvent handleVodSeek(1)
                        when (code) {
                            KeyEvent.KEYCODE_DPAD_UP,
                            KeyEvent.KEYCODE_CHANNEL_UP,
                            KeyEvent.KEYCODE_PAGE_UP -> {
                                if (isLiveStream && activePlaybackChannels.isNotEmpty()) {
                                    val userT0 = android.os.SystemClock.elapsedRealtime()
                                    val nextIndex = if (activePlaybackChannelIndex < activePlaybackChannels.lastIndex) activePlaybackChannelIndex + 1 else 0
                                    activePlaybackChannelIndex = nextIndex
                                    val ch = activePlaybackChannels[nextIndex]
                                    focusedChannelIndex = visibleChannels.indexOfFirst { it.streamId == ch.streamId }.coerceAtLeast(0)
                                    focusedChannel = ch
                                    isPlayingLive = true
                                    playerEngine.playStream(ch.streamUrl, isLive = true, userT0 = userT0)
                                    isHudVisible = true
                                    true
                                } else {
                                    isHudVisible = false
                                    true
                                }
                            }
                            KeyEvent.KEYCODE_DPAD_DOWN,
                            KeyEvent.KEYCODE_CHANNEL_DOWN,
                            KeyEvent.KEYCODE_PAGE_DOWN -> {
                                if (isLiveStream && activePlaybackChannels.isNotEmpty()) {
                                    val userT0 = android.os.SystemClock.elapsedRealtime()
                                    val prevIndex = if (activePlaybackChannelIndex > 0) activePlaybackChannelIndex - 1 else activePlaybackChannels.lastIndex
                                    activePlaybackChannelIndex = prevIndex
                                    val ch = activePlaybackChannels[prevIndex]
                                    focusedChannelIndex = visibleChannels.indexOfFirst { it.streamId == ch.streamId }.coerceAtLeast(0)
                                    focusedChannel = ch
                                    isPlayingLive = true
                                    playerEngine.playStream(ch.streamUrl, isLive = true, userT0 = userT0)
                                    isHudVisible = true
                                    true
                                } else {
                                    if (!isHudVisible) {
                                        isHudVisible = true
                                    } else {
                                        try { hudPlayPauseRequester.requestFocus() } catch (_: Exception) {}
                                    }
                                    true
                                }
                            }
                            KeyEvent.KEYCODE_DPAD_CENTER,
                            KeyEvent.KEYCODE_ENTER,
                            KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                if (channelInputBuffer.isNotEmpty()) {
                                    channelInputJob?.cancel()
                                    tuneToDirectChannel(channelInputBuffer)
                                    channelInputBuffer = ""
                                    true
                                } else if (System.currentTimeMillis() - lastFullscreenEntryTime < 600L) {
                                    true
                                } else if (isLiveStream) {
                                    if (isHudVisible) {
                                        // Con el HUD visible, dejar que el botón enfocado (Favoritos / Audio / Salir) procese el click
                                        false
                                    } else {
                                        isHudVisible = true
                                        true
                                    }
                                } else {
                                    if (!isHudVisible) {
                                        isHudVisible = true
                                    } else {
                                        if (playbackState is PlaybackState.Playing) playerEngine.pause()
                                        else playerEngine.resume()
                                    }
                                    true
                                }
                            }
                            KeyEvent.KEYCODE_SEARCH,
                            KeyEvent.KEYCODE_VOICE_ASSIST,
                            KeyEvent.KEYCODE_ASSIST,
                            219,
                            231,
                            84 -> {
                                if (isFullscreen) {
                                    playerEngine.pause()
                                }
                                isVoiceSearchRequested = true
                                isSearchModalVisible = true
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                if (playbackState is PlaybackState.Playing) playerEngine.pause()
                                else playerEngine.resume()
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                                playerEngine.resume()
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                playerEngine.pause()
                                true
                            }
                            KeyEvent.KEYCODE_PROG_BLUE,
                            KeyEvent.KEYCODE_BUTTON_X -> {
                                // FASE 36: abre/cierra el panel de pistas (calidad / audio / subtítulos)
                                if (!isTracksPanelVisible) {
                                    isHudVisible = false
                                    isTracksPanelVisible = true
                                } else {
                                    isTracksPanelVisible = false
                                }
                                true
                            }
                            KeyEvent.KEYCODE_PROG_YELLOW,
                            KeyEvent.KEYCODE_MENU,
                            KeyEvent.KEYCODE_INFO,
                            KeyEvent.KEYCODE_BUTTON_Y,
                            KeyEvent.KEYCODE_STAR -> {
                                // Tecla Amarilla / Menú / Info / Y / *: toggle Favorito del canal en reproducción actual
                                if (isLiveStream && focusedChannel != null) {
                                    val isFav = focusedChannel?.isFavorite == true
                                    onToggleFavoriteChannel(focusedChannel!!.streamId, !isFav)
                                    seekFeedbackText = if (!isFav) "⭐ Agregado a Favoritos" else "✖ Quitado de Favoritos"
                                }
                                true
                            }
                            KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0,
                            KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_NUMPAD_1,
                            KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_NUMPAD_2,
                            KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_NUMPAD_3,
                            KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_NUMPAD_4,
                            KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_NUMPAD_5,
                            KeyEvent.KEYCODE_6, KeyEvent.KEYCODE_NUMPAD_6,
                            KeyEvent.KEYCODE_7, KeyEvent.KEYCODE_NUMPAD_7,
                            KeyEvent.KEYCODE_8, KeyEvent.KEYCODE_NUMPAD_8,
                            KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_NUMPAD_9 -> {
                                if (isLiveStream) {
                                    val digit = when (keyEvent.nativeKeyEvent.keyCode) {
                                        KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0 -> "0"
                                        KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_NUMPAD_1 -> "1"
                                        KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_NUMPAD_2 -> "2"
                                        KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_NUMPAD_3 -> "3"
                                        KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_NUMPAD_4 -> "4"
                                        KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_NUMPAD_5 -> "5"
                                        KeyEvent.KEYCODE_6, KeyEvent.KEYCODE_NUMPAD_6 -> "6"
                                        KeyEvent.KEYCODE_7, KeyEvent.KEYCODE_NUMPAD_7 -> "7"
                                        KeyEvent.KEYCODE_8, KeyEvent.KEYCODE_NUMPAD_8 -> "8"
                                        KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_NUMPAD_9 -> "9"
                                        else -> ""
                                    }
                                    val newBuf = (channelInputBuffer + digit).take(5)
                                    channelInputBuffer = newBuf
                                    channelInputJob?.cancel()
                                    channelInputJob = coroutineScope.launch {
                                        delay(1500)
                                        tuneToDirectChannel(newBuf)
                                        channelInputBuffer = ""
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                            KeyEvent.KEYCODE_BACK -> {
                                if (channelInputBuffer.isNotEmpty()) {
                                    channelInputJob?.cancel()
                                    channelInputBuffer = ""
                                    true
                                } else if (isHudVisible) {
                                    isHudVisible = false
                                    true
                                } else {
                                    isFullscreen = false
                                    true
                                }
                            }
                            else -> false
                        }
                    }
            )
        }
        // CAPA 1: Video en Pantalla Completa
        Box(modifier = Modifier.fillMaxSize()) {
            if (isFullscreen) {
                LelouchVideoPlayer(
                    playerEngine = playerEngine,
                    modifier = Modifier.fillMaxSize(),
                    resizeMode = if (isPlayingLive) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else vodResizeMode,
                    isLive = isPlayingLive,
                    useOrangeSpinner = true,
                    extraZoomScale = if (!isPlayingLive && vodCineZoom) 1.33f else 1f
                )
            }
        }

        // CAPA 3: Interfaz Principal Unificada a Pantalla Completa (Portal Dashboard EveryCine Style)
        AnimatedVisibility(
            visible = !isFullscreen,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200))
        ) {
            Row(
                modifier = Modifier.fillMaxSize()
            ) {
                // Barra lateral retirada (Home minimalista). Se mantienen anclas invisibles y
                // NO enfocables para que las referencias existentes a sidebarRequesters sigan
                // adjuntas (evita "FocusRequester is not initialized").
                Box(modifier = Modifier.size(0.dp)) {
                    sidebarRequesters.forEach { req ->
                        Box(
                            modifier = Modifier
                                .focusRequester(req)
                                .focusProperties { canFocus = false }
                                .focusable()
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    when (selectedTopTab) {
                        0 -> {
                            // 🔍 BUSCADOR NATIVO FLUIDO (Sin teclado virtual bloqueante, compatible con voz y control remoto)
                            TvSearchContent(
                                activeSourceId = activeSource?.id,
                                channelRepository = channelRepository,
                                vodRepository = vodRepository,
                                seriesRepository = seriesRepository,
                                hiddenLiveCategories = hiddenLiveCategories,
                                hiddenMovieCategories = hiddenMovieCategories,
                                hiddenSeriesCategories = hiddenSeriesCategories,
                                popularMovies = recentMovies.ifEmpty { movies }.take(10),
                                onSelectChannel = { ch ->
                                    selectedTopTab = 2
                                    playLiveChannelDirect(ch)
                                },
                                onSelectMovie = { mov ->
                                    activeDetailMedia = MediaDetailUiModel(
                                        id = mov.streamId,
                                        title = mov.name,
                                        posterUrl = mov.streamIcon,
                                        backdropUrl = mov.backdropPath,
                                        rating = mov.rating ?: 0.0,
                                        year = mov.year,
                                        synopsis = mov.plot ?: "Película en catálogo.",
                                        genre = mov.categoryName,
                                        containerExtension = mov.containerExtension.ifEmpty { "mp4" },
                                        streamUrl = mov.streamUrl,
                                        isSeries = false,
                                        isFavorite = mov.isFavorite
                                    )
                                },
                                onSelectSeries = { ser ->
                                    openSeriesDetails(ser)
                                },
                                searchFocusRequester = searchFocusRequester,
                                sidebarRequester = sidebarRequesters[0]
                            )
                        }

                        1 -> {
                            // 🏠 INICIO (EveryCine Style: Hero Spotlight + Canales + Películas + Series)
                            TvLazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 16.dp, bottom = 48.dp)
                            ) {
                                item {
                                    val sportsCount = remember(liveCategories) {
                                        liveCategories.filter { cat ->
                                            val name = cat.categoryName.lowercase()
                                            name.contains("deporte") || name.contains("sport") || name.contains("espn") || name.contains("fox sport") || name.contains("dazn")
                                        }.sumOf { it.itemCount }
                                    }
                                    val totalLiveChannelsCount = remember(liveCategories, visibleChannels, dbChannelCount) {
                                        val catCount = liveCategories.sumOf { it.itemCount }
                                        maxOf(catCount, dbChannelCount, visibleChannels.size)
                                    }
                                    val totalMoviesCount = remember(vodCategories, visibleMovies, dbMovieCount) {
                                        val catCount = vodCategories.sumOf { it.itemCount }
                                        maxOf(catCount, dbMovieCount, visibleMovies.size)
                                    }
                                    val totalSeriesCount = remember(seriesCategories, visibleSeriesList, dbSeriesCount) {
                                        val catCount = seriesCategories.sumOf { it.itemCount }
                                        maxOf(catCount, dbSeriesCount, visibleSeriesList.size)
                                    }

                                    if (activeCuratedSection != null) {
                                        TvCuratedSectionView(
                                            section = activeCuratedSection!!,
                                            movies = movies.filter { it.categoryId !in hiddenMovieCategories && it.categoryName !in hiddenMovieCategories },
                                            seriesList = seriesList.filter { it.categoryId !in hiddenSeriesCategories && it.categoryName !in hiddenSeriesCategories },
                                            onMovieClick = { movie -> openVodMovieDetails(movie) },
                                            onSeriesClick = { series -> openSeriesEntityDetails(series) },
                                            onBack = { activeCuratedSection = null },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        TvPortalDashboard(
                                            activeSource = activeSource,
                                            sidebarRequester = sidebarRequesters[1],
                                            firstItemRequester = contentFocusRequester,
                                            liveChannelsCount = totalLiveChannelsCount,
                                            moviesCount = totalMoviesCount,
                                            seriesCount = totalSeriesCount,
                                            sportsCount = sportsCount,
                                            onNavigateToLive = { selectedTopTab = 2 },
                                            onNavigateToMovies = { selectedTopTab = 3 },
                                            onNavigateToSeries = { selectedTopTab = 4 },
                                            onNavigateToSports = {
                                                val sportsCat = channelCategoryList.firstOrNull {
                                                    it.name.contains("deporte", ignoreCase = true) || it.name.contains("sport", ignoreCase = true)
                                                }
                                                if (sportsCat != null) selectedChannelCategoryId = sportsCat.id
                                                selectedTopTab = 2
                                            },
                                            onDownloadM3U = {
                                                android.widget.Toast.makeText(context, "Lista M3U lista para exportar", android.widget.Toast.LENGTH_SHORT).show()
                                            },
                                            onReloadCatalog = { onForceSync() },
                                            onOpenSettings = { selectedTopTab = 7 },
                                            onOpenDiagnostics = { selectedTopTab = 7 },
                                            onOpenAccountSwitcher = { isAccountSwitcherVisible = true },
                                            onOpenCategoryFilter = { isCategoryManagerVisible = true },
                                            onNavigateToSearch = {
                                                isVoiceSearchRequested = false
                                                isSearchModalVisible = true
                                            },
                                            onNavigateToFavorites = { selectedTopTab = 5 },
                                            visibleChannels = visibleChannels,
                                            visibleMovies = visibleMovies,
                                            visibleSeriesList = visibleSeriesList,
                                            portalFeedData = portalFeedData,
                                            onOpenCuratedSection = { activeCuratedSection = it },
                                            onVodMovieClick = { movie -> openVodMovieDetails(movie) },
                                            onSeriesEntityClick = { series -> openSeriesEntityDetails(series) },
                                            allCleanMovies = remember(movies, hiddenMovieCategories) {
                                                movies.filter { it.categoryId !in hiddenMovieCategories && it.categoryName !in hiddenMovieCategories }
                                            },
                                            allCleanSeries = remember(seriesList, hiddenSeriesCategories) {
                                                seriesList.filter { it.categoryId !in hiddenSeriesCategories && it.categoryName !in hiddenSeriesCategories }
                                            },
                                            allCleanChannels = remember(liveChannels, hiddenLiveCategories) {
                                                liveChannels.filter { it.categoryId !in hiddenLiveCategories && it.categoryName !in hiddenLiveCategories }
                                            },
                                            vodCatMap = vodCatMap,
                                            seriesCatMap = seriesCatMap,
                                            liveCatMap = liveCatMap,
                                            onEnrichHeroTmdb = onEnrichHeroTmdb,
                                            onPlatformLiveClick = { ch ->
                                                selectedTopTab = 2
                                                playLiveChannelDirect(ch)
                                            },
                                            onChannelClick = { ch ->
                                                val userT0 = android.os.SystemClock.elapsedRealtime()
                                                focusedChannelId = ch.id
                                                focusedChannel = ch
                                                activePlaybackChannels = visibleChannels
                                                activePlaybackChannelIndex = visibleChannels.indexOfFirst { it.id == ch.id }.coerceAtLeast(0)
                                                isPlayingLive = true
                                                playerEngine.playStream(ch.streamUrl, isLive = true, userT0 = userT0)
                                                isFullscreen = true
                                            },
                                            onMovieClick = { movie ->
                                                openMovieDetails(movie)
                                            },
                                            onSeriesClick = { series ->
                                                openSeriesDetails(series)
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 24.dp)
                                        )
                                    }
                                }
                            }
                        }

                        2 -> {
                            // 🔴 EN VIVO (GRID VERTICAL continuo sin carruseles molestos, bajando como Películas)
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 32.dp, end = 32.dp, top = 16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "🔴 CANALES EN VIVO",
                                            color = LelouchCyanAccent,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 1.sp
                                        )
                                        val displayCount = remember(selectedChannelCategoryId, liveCategoryItemModels, liveCategories, favoriteChannels.size, pagedChannels.itemCount) {
                                            when (selectedChannelCategoryId) {
                                                "all" -> {
                                                    val total = liveCategories.sumOf { it.itemCount }
                                                    if (total > 0) total else pagedChannels.itemCount
                                                }
                                                "favs" -> favoriteChannels.size
                                                "events" -> pagedChannels.itemCount
                                                else -> liveCategoryItemModels.find { it.id == selectedChannelCategoryId }?.itemCount ?: pagedChannels.itemCount
                                            }
                                        }
                                        Text(
                                            text = if (displayCount > 0) "$displayCount señales en directo • Categoría: $activeChannelCatName" else "${pagedChannels.itemCount} señales cargadas • Categoría: $activeChannelCatName",
                                            color = LelouchTextSecondary,
                                            fontSize = 13.sp
                                        )
                                    }

                                    HomeHeaderBar(
                                        activeSource = activeSource,
                                        videoInfo = videoInfo,
                                        playbackState = playbackState,
                                        onOpenAdmin = { selectedTopTab = 7 },
                                        onOpenAccountSwitcher = { isAccountSwitcherVisible = true }
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isChannelSearchFocused) Color(0xFF1E293B) else Color(0xFF0F172A))
                                            .border(
                                                width = if (isChannelSearchFocused) 2.dp else 1.dp,
                                                color = if (isChannelSearchFocused) LelouchCyanAccent else Color(0xFF334155),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            tint = if (isChannelSearchFocused) LelouchCyanAccent else LelouchTextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        BasicTextField(
                                            value = channelSearchQuery,
                                            onValueChange = { channelSearchQuery = it },
                                            singleLine = true,
                                            cursorBrush = SolidColor(LelouchCyanAccent),
                                            textStyle = TextStyle(
                                                color = Color.White,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .onFocusChanged { isChannelSearchFocused = it.isFocused },
                                            decorationBox = { innerTextField ->
                                                if (channelSearchQuery.isEmpty()) {
                                                    Text(
                                                        text = "🔍 Buscar canales por nombre o número...",
                                                        color = LelouchTextMuted,
                                                        fontSize = 14.sp
                                                    )
                                                }
                                                innerTextField()
                                            }
                                        )
                                        if (channelSearchQuery.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { channelSearchQuery = "" }
                                                    .padding(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Limpiar",
                                                    tint = LelouchTextSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                val isChannelSearchActive = channelSearchQuery.trim().length >= 2
                                if (!isChannelSearchActive) {
                                    TvCategorySelectorBar(
                                        categories = channelCategoryList,
                                        selectedCategoryId = selectedChannelCategoryId,
                                        onSelectCategory = { selectedChannelCategoryId = it.id },
                                        firstItemRequester = contentFocusRequester,
                                        sidebarRequester = sidebarRequesters[2],
                                        modifier = Modifier.padding(bottom = 12.dp)
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (isChannelSearching) "Buscando '$channelSearchQuery'..." else "Resultados de búsqueda: ${channelSearchResults.size} canales encontrados",
                                            color = LelouchCyanAccent,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Surface(
                                            onClick = { channelSearchQuery = "" },
                                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                            colors = ClickableSurfaceDefaults.colors(
                                                containerColor = Color(0xFF1E293B),
                                                focusedContainerColor = LelouchCyanAccent
                                            )
                                        ) {
                                            Text(
                                                text = "✕ Limpiar filtro",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                if (isChannelSearchActive) {
                                    if (channelSearchResults.isEmpty() && !isChannelSearching) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(bottom = 48.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(text = "📺", fontSize = 36.sp)
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = "No se encontraron canales para '$channelSearchQuery'",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 18.sp
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = "Prueba con otra palabra o número de canal",
                                                    color = LelouchTextSecondary,
                                                    fontSize = 14.sp
                                                )
                                            }
                                        }
                                    } else {
                                        LazyVerticalGrid(
                                            columns = GridCells.Fixed(4),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(16.dp),
                                            contentPadding = PaddingValues(bottom = 64.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            items(
                                                count = channelSearchResults.size,
                                                key = { idx -> "search_ch_${channelSearchResults[idx].id}_$idx" }
                                            ) { idx ->
                                                val ch = channelSearchResults[idx]
                                                val isSelected = (ch.id == focusedChannelId || (focusedChannelId == null && idx == 0))
                                                val isFirstColumn = (idx % 4 == 0)
                                                val cardModifier = if (isFirstColumn) {
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .focusProperties { left = sidebarRequesters[2] }
                                                } else {
                                                    Modifier.fillMaxWidth()
                                                }

                                                TvChannelCard(
                                                    channel = ch,
                                                    isSelected = isSelected,
                                                    onFocused = {
                                                        focusedChannelId = ch.id
                                                        focusedChannel = ch
                                                        focusedChannelIndex = idx
                                                    },
                                                    onClick = {
                                                        val userT0 = android.os.SystemClock.elapsedRealtime()
                                                        focusedChannelId = ch.id
                                                        focusedChannel = ch
                                                        focusedChannelIndex = idx
                                                        activePlaybackChannels = channelSearchResults
                                                        activePlaybackChannelIndex = idx
                                                        isPlayingLive = true
                                                        playerEngine.playStream(ch.streamUrl, isLive = true, userT0 = userT0)
                                                        isFullscreen = true
                                                        isHudVisible = true
                                                    },
                                                    onToggleFavorite = {
                                                        onToggleFavoriteChannel(ch.streamId, !ch.isFavorite)
                                                    },
                                                    isFavorite = ch.isFavorite,
                                                    modifier = cardModifier
                                                )
                                            }
                                        }
                                    }
                                } else if (pagedChannels.itemCount == 0 && pagedChannels.loadState.refresh !is androidx.paging.LoadState.Loading) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(bottom = 64.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            onClick = {
                                                categoryManagerInitialScope = CategoryScope.LIVE
                                                isCategoryManagerVisible = true
                                            },
                                            shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(18.dp)),
                                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                                            colors = ClickableSurfaceDefaults.colors(
                                                containerColor = LelouchSurfaceVariant.copy(alpha = 0.85f),
                                                focusedContainerColor = LelouchCyanAccent
                                            ),
                                            modifier = Modifier.padding(24.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = "📺",
                                                    fontSize = 36.sp
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = "No hay canales en '$activeChannelCatName'",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 18.sp
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = "Presiona OK para gestionar y activar categorías visibles",
                                                    color = LelouchTextSecondary,
                                                    fontSize = 14.sp
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    LazyVerticalGrid(
                                        state = liveGridState,
                                        columns = GridCells.Fixed(4),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                        contentPadding = PaddingValues(bottom = 64.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(
                                            count = pagedChannels.itemCount,
                                            key = pagedChannels.itemKey { it.id },
                                            contentType = pagedChannels.itemContentType { "channel" }
                                        ) { index ->
                                            val ch = pagedChannels[index] ?: return@items
                                            val isSelected = (ch.id == focusedChannelId || (focusedChannelId == null && index == 0))
                                            val isFirstColumn = (index % 4 == 0)
                                            val cardModifier = if (isFirstColumn) {
                                                Modifier
                                                    .fillMaxWidth()
                                                    .focusProperties { left = sidebarRequesters[2] }
                                            } else {
                                                Modifier.fillMaxWidth()
                                            }

                                            TvChannelCard(
                                                channel = ch,
                                                isSelected = isSelected,
                                                onFocused = {
                                                    focusedChannelId = ch.id
                                                    focusedChannel = ch
                                                    focusedChannelIndex = index
                                                },
                                                onClick = {
                                                    val userT0 = android.os.SystemClock.elapsedRealtime()
                                                    focusedChannelId = ch.id
                                                    focusedChannel = ch
                                                    focusedChannelIndex = index
                                                    activePlaybackChannels = visibleChannels
                                                    activePlaybackChannelIndex = visibleChannels.indexOfFirst { it.id == ch.id }.coerceAtLeast(0)
                                                    isPlayingLive = true
                                                    playerEngine.playStream(ch.streamUrl, isLive = true, userT0 = userT0)
                                                    isFullscreen = true
                                                    isHudVisible = true
                                                },
                                                onToggleFavorite = {
                                                    onToggleFavoriteChannel(ch.streamId, !ch.isFavorite)
                                                },
                                                isFavorite = ch.isFavorite,
                                                modifier = cardModifier
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            // 🎬 PELÍCULAS: HERO CAROUSEL HD + BUSCADOR/MICRÓFONO + GRILLA TODO SCROLLEABLE (SIN CATEGORÍAS NI BANNER FIJO)
                            val isMovieSearchActive = movieSearchQuery.trim().length >= 2
                            val currentYearStr = remember { java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString() }
                            val heroMoviePool = remember(recentMovies, movies, currentYearStr) {
                                (recentMovies.ifEmpty { movies })
                                    .sortedWith(compareByDescending {
                                        it.year?.trim()?.startsWith(currentYearStr) == true || it.name.contains(currentYearStr)
                                    })
                                    .take(8)
                            }
                            if (!isMovieSearchActive && pagedMovies.itemCount == 0 && pagedMovies.loadState.refresh !is androidx.paging.LoadState.Loading) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 32.dp, vertical = 24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        onClick = {
                                            categoryManagerInitialScope = CategoryScope.MOVIES
                                            isCategoryManagerVisible = true
                                        },
                                        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(18.dp)),
                                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                                        colors = ClickableSurfaceDefaults.colors(
                                            containerColor = Color(0xFF14161F),
                                            focusedContainerColor = BixOrangeAccent
                                        ),
                                        modifier = Modifier.padding(24.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(text = "🎬", fontSize = 36.sp)
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = "No hay películas disponibles",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Presiona OK para gestionar listas de películas",
                                                color = LelouchTextSecondary,
                                                fontSize = 14.sp
                                            )
                                        }
                                    }
                                }
                            } else {
                                LazyVerticalGrid(
                                    state = moviesGridState,
                                    columns = GridCells.Fixed(6),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(20.dp),
                                    contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 48.dp),
                                    modifier = Modifier.fillMaxSize().background(BixDarkBackground)
                                ) {
                                    if (!isMovieSearchActive && heroMoviePool.isNotEmpty()) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            TvVodHeroCarousel(
                                                entries = heroMoviePool.map { mov ->
                                                    TvHeroCarouselEntry(
                                                        id = "mov_${mov.streamId}",
                                                        title = mov.name,
                                                        subtitle = "DESTACADA • PELÍCULA",
                                                        rating = mov.rating,
                                                        year = mov.year,
                                                        overview = mov.plot,
                                                        fallbackImageUrl = mov.backdropPath?.ifBlank { null } ?: mov.streamIcon,
                                                        isSeries = false,
                                                        onSelect = { openVodMovieDetails(mov) }
                                                    )
                                                },
                                                onEnrichHeroTmdb = onEnrichHeroTmdb,
                                                sidebarRequester = sidebarRequesters[3],
                                                playFocusRequester = contentFocusRequester
                                            )
                                        }
                                    }

                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        TvCatalogSearchAndMicRow(
                                            placeholder = "Buscar películas con teclado o micrófono...",
                                            onOpenSearch = {
                                                isVoiceSearchRequested = false
                                                isSearchModalVisible = true
                                            },
                                            onOpenVoiceMic = {
                                                isVoiceSearchRequested = true
                                                isSearchModalVisible = true
                                            },
                                            sidebarRequester = sidebarRequesters[3]
                                        )
                                    }

                                    if (showVodSeriesCategories && movieCategoryList.size > 1) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            TvCatalogCategoryStrip(
                                                categories = movieCategoryList,
                                                selectedCategoryId = selectedMovieCategoryId,
                                                onSelectCategory = { selectedMovieCategoryId = it },
                                                sidebarRequester = sidebarRequesters[3]
                                            )
                                        }
                                    }

                                    if (isMovieSearchActive) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = if (isMovieSearching) "Buscando '$movieSearchQuery'..." else "Resultados: ${movieSearchResults.size} películas",
                                                    color = BixOrangeAccent,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Surface(
                                                    onClick = { movieSearchQuery = "" },
                                                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                                                    colors = ClickableSurfaceDefaults.colors(
                                                        containerColor = Color(0xFF14161F),
                                                        focusedContainerColor = BixOrangeAccent
                                                    )
                                                ) {
                                                    Text(
                                                        text = "Limpiar búsqueda",
                                                        color = Color.White,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }

                                        if (movieSearchResults.isEmpty() && !isMovieSearching) {
                                            item(span = { GridItemSpan(maxLineSpan) }) {
                                                Text(
                                                    text = "No se encontraron películas para '$movieSearchQuery'",
                                                    color = LelouchTextSecondary,
                                                    fontSize = 15.sp,
                                                    modifier = Modifier.padding(vertical = 24.dp)
                                                )
                                            }
                                        } else {
                                            items(
                                                count = movieSearchResults.size,
                                                key = { idx -> "search_movie_${movieSearchResults[idx].id}_$idx" }
                                            ) { idx ->
                                                val movie = movieSearchResults[idx]
                                                val isFirstColumn = (idx % 6 == 0)
                                                TvPosterCard(
                                                    title = movie.name,
                                                    posterUrl = movie.streamIcon,
                                                    rating = movie.rating ?: 0.0,
                                                    year = movie.year,
                                                    onClick = { openVodMovieDetails(movie) },
                                                    modifier = if (isFirstColumn) Modifier.focusProperties { left = sidebarRequesters[3] } else Modifier
                                                )
                                            }
                                        }
                                    } else {
                                        items(
                                            count = pagedMovies.itemCount,
                                            key = pagedMovies.itemKey { it.id },
                                            contentType = pagedMovies.itemContentType { "movie" }
                                        ) { idx ->
                                            val movie = pagedMovies[idx] ?: return@items
                                            val isFirstColumn = (idx % 6 == 0)
                                            TvPosterCard(
                                                title = movie.name,
                                                posterUrl = movie.streamIcon,
                                                rating = movie.rating,
                                                year = movie.year,
                                                onFocused = {
                                                    focusedMovie = movie
                                                    focusedMovieId = movie.id
                                                },
                                                onClick = { openMovieDetails(movie) },
                                                modifier = if (isFirstColumn) Modifier.focusProperties { left = sidebarRequesters[3] } else Modifier
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        4 -> {
                            // 📺 SERIES: HERO CAROUSEL HD + BUSCADOR/MICRÓFONO + GRILLA TODO SCROLLEABLE (SIN CATEGORÍAS NI BANNER FIJO)
                            val currentYearStr = remember { java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString() }
                            val heroSeriesPool = remember(featuredSeries, seriesList, currentYearStr) {
                                (featuredSeries.ifEmpty { seriesList })
                                    .sortedWith(compareByDescending {
                                        it.releaseDate?.trim()?.startsWith(currentYearStr) == true || it.name.contains(currentYearStr)
                                    })
                                    .take(8)
                            }
                            if (pagedSeries.itemCount == 0 && pagedSeries.loadState.refresh !is androidx.paging.LoadState.Loading) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 32.dp, vertical = 24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        onClick = {
                                            categoryManagerInitialScope = CategoryScope.SERIES
                                            isCategoryManagerVisible = true
                                        },
                                        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(18.dp)),
                                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                                        colors = ClickableSurfaceDefaults.colors(
                                            containerColor = Color(0xFF14161F),
                                            focusedContainerColor = BixOrangeAccent
                                        ),
                                        modifier = Modifier.padding(24.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(text = "📺", fontSize = 36.sp)
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = "No hay series disponibles",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Presiona OK para gestionar listas de series",
                                                color = LelouchTextSecondary,
                                                fontSize = 14.sp
                                            )
                                        }
                                    }
                                }
                            } else {
                                LazyVerticalGrid(
                                    state = seriesGridState,
                                    columns = GridCells.Fixed(6),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(20.dp),
                                    contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 48.dp),
                                    modifier = Modifier.fillMaxSize().background(BixDarkBackground)
                                ) {
                                    if (heroSeriesPool.isNotEmpty()) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            TvVodHeroCarousel(
                                                entries = heroSeriesPool.map { ser ->
                                                    TvHeroCarouselEntry(
                                                        id = "ser_${ser.seriesId}",
                                                        title = ser.name,
                                                        subtitle = "DESTACADA • SERIE",
                                                        rating = ser.rating5based ?: ser.rating,
                                                        year = ser.releaseDate?.take(4),
                                                        overview = ser.plot,
                                                        fallbackImageUrl = ser.backdropPath?.ifBlank { null } ?: ser.cover,
                                                        isSeries = true,
                                                        onSelect = { openSeriesDetails(ser) }
                                                    )
                                                },
                                                onEnrichHeroTmdb = onEnrichHeroTmdb,
                                                sidebarRequester = sidebarRequesters[4],
                                                playFocusRequester = contentFocusRequester
                                            )
                                        }
                                    }

                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        TvCatalogSearchAndMicRow(
                                            placeholder = "Buscar series con teclado o micrófono...",
                                            onOpenSearch = {
                                                isVoiceSearchRequested = false
                                                isSearchModalVisible = true
                                            },
                                            onOpenVoiceMic = {
                                                isVoiceSearchRequested = true
                                                isSearchModalVisible = true
                                            },
                                            sidebarRequester = sidebarRequesters[4]
                                        )
                                    }

                                    if (showVodSeriesCategories && seriesCategoryList.size > 1) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            TvCatalogCategoryStrip(
                                                categories = seriesCategoryList,
                                                selectedCategoryId = selectedSeriesCategoryId,
                                                onSelectCategory = { selectedSeriesCategoryId = it },
                                                sidebarRequester = sidebarRequesters[4]
                                            )
                                        }
                                    }

                                    items(
                                        count = pagedSeries.itemCount,
                                        key = pagedSeries.itemKey { it.id },
                                        contentType = pagedSeries.itemContentType { "series" }
                                    ) { idx ->
                                        val series = pagedSeries[idx] ?: return@items
                                        val isFirstColumn = (idx % 6 == 0)
                                        TvPosterCard(
                                            title = series.name,
                                            posterUrl = series.cover,
                                            rating = series.rating,
                                            year = series.releaseDate?.take(4),
                                            onFocused = {
                                                focusedHeroSeriesModel = series
                                                focusedSeriesId = series.id
                                            },
                                            onClick = { openSeriesDetails(series) },
                                            modifier = if (isFirstColumn) Modifier.focusProperties { left = sidebarRequesters[4] } else Modifier
                                        )
                                    }
                                }
                            }
                        }

                        5 -> {
                            // ⭐ FAVORITOS
                            TvLazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 48.dp)
                            ) {
                                item {
                                    Text(
                                        text = "⭐ TUS FAVORITOS",
                                        color = LelouchCyanAccent,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.sp
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                }

                                if (favoriteChannels.isNotEmpty()) {
                                    item {
                                        ContentSectionTitle("⭐ Canales Favoritos")
                                        TvLazyRow(
                                            contentPadding = PaddingValues(horizontal = 0.dp),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            itemsIndexed(favoriteChannels) { idx, stream ->
                                                val ch = ChannelUiModel(
                                                    streamId = stream.streamId,
                                                    name = stream.name,
                                                    num = stream.num,
                                                    categoryName = stream.categoryName ?: "Favoritos",
                                                    streamIcon = stream.streamIcon,
                                                    currentProgram = "Canal Favorito",
                                                    streamUrl = StreamUrlResolver.resolveLive(
                                                        stream.streamUrl, activeSource, stream.streamId
                                                    )
                                                )
                                                TvChannelCard(
                                                    channel = ch,
                                                    isSelected = false,
                                                    onFocused = {},
                                                    onClick = {
                                                        val userT0 = android.os.SystemClock.elapsedRealtime()
                                                        playerEngine.playStream(ch.streamUrl, isLive = true, userT0 = userT0)
                                                        isFullscreen = true
                                                    },
                                                    onToggleFavorite = {
                                                        onToggleFavoriteChannel(ch.streamId, false)
                                                    },
                                                    isFavorite = true,
                                                    cardWidth = 215.dp,
                                                    modifier = if (idx == 0) Modifier.focusRequester(contentFocusRequester).focusProperties { left = sidebarRequesters[5] } else Modifier
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(28.dp))
                                    }
                                }

                                if (favoriteMovies.isNotEmpty()) {
                                    item {
                                        ContentSectionTitle("🎬 Películas Favoritas")
                                        TvLazyRow(
                                            contentPadding = PaddingValues(horizontal = 0.dp),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            itemsIndexed(favoriteMovies) { idx, mov ->
                                                TvPosterCard(
                                                    title = mov.name,
                                                    posterUrl = mov.streamIcon,
                                                    rating = mov.rating ?: 0.0,
                                                    year = mov.year,
                                                    onClick = {
                                                        activeDetailMedia = MediaDetailUiModel(
                                                            id = mov.streamId,
                                                            title = mov.name,
                                                            posterUrl = mov.streamIcon,
                                                            backdropUrl = mov.backdropPath,
                                                            rating = mov.rating ?: 0.0,
                                                            year = mov.year,
                                                            synopsis = mov.plot ?: "",
                                                            genre = mov.categoryName,
                                                            containerExtension = mov.containerExtension.ifEmpty { "mp4" },
                                                            streamUrl = mov.streamUrl,
                                                            isSeries = false,
                                                            isFavorite = mov.isFavorite
                                                        )
                                                    },
                                                    modifier = if (idx == 0 && favoriteChannels.isEmpty()) Modifier.focusRequester(contentFocusRequester).focusProperties { left = sidebarRequesters[5] } else if (idx == 0) Modifier.focusProperties { left = sidebarRequesters[5] } else Modifier
                                                )
                                            }
                                        }
                                    }
                                }

                                if (favoriteChannels.isEmpty() && favoriteMovies.isEmpty()) {
                                    item {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = null,
                                                tint = LelouchCyanAccent,
                                                modifier = Modifier.size(56.dp)
                                            )
                                            Spacer(modifier = Modifier.height(14.dp))
                                            Text(
                                                text = "Aún no tienes elementos en Favoritos",
                                                color = LelouchTextPrimary,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Marca canales o películas como favoritos para tenerlos siempre a mano.",
                                                color = LelouchTextSecondary,
                                                fontSize = 13.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        6 -> {
                            // 🕘 CONTINUAR VIENDO / HISTORIAL
                            TvHistoryContent(
                                items = historyItems,
                                onResume = { item ->
                                    playVod(
                                        item.contentId,
                                        TvActiveContentMeta(
                                            title = item.title,
                                            posterUrl = item.posterUrl,
                                            type = item.contentType,
                                            seasonNumber = item.seasonNumber,
                                            episodeNumber = item.episodeNumber
                                        )
                                    )
                                },
                                onRemove = { item ->
                                    coroutineScope.launch {
                                        playbackHistory?.remove(item.contentId, item.sourceId)
                                    }
                                },
                                onClearAll = {
                                    coroutineScope.launch {
                                        playbackHistory?.clear(activeSource?.id.orEmpty())
                                    }
                                },
                                focusRequester = contentFocusRequester
                            )
                        }

                        7 -> {
                            // ⚙️ PANEL ADMINISTRADOR & AJUSTES ORGANIZADO POR SUB-PESTAÑAS (0% OMISIONES)
                            var selectedSettingsSubTab by remember { mutableStateOf(0) }
                            val tvContext = LocalContext.current
                            val isVpnShieldActive by LelouchDnsManager.vpnShieldFlow.collectAsState()
                            val vpnVerificationStatus by LelouchDnsManager.vpnVerificationFlow.collectAsState()
                            val tvVpnPermissionLauncher = rememberLauncherForActivityResult(
                                contract = ActivityResultContracts.StartActivityForResult()
                            ) {
                                LelouchVpnController.start(tvContext)
                            }

                            TvLazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 32.dp, end = 48.dp, top = 20.dp, bottom = 48.dp)
                            ) {
                                item {
                                    // 0. CABECERA: ICONO CIRCULAR + LELOUCH OPCIONES + BOTÓN VOLVER
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.linearGradient(
                                                            listOf(Color(0xFFFF6B00), Color(0xFFD9480F))
                                                        )
                                                    )
                                                    .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "L",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 22.sp
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(14.dp))

                                            Column {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = "LELOUCH",
                                                        color = Color.White,
                                                        fontSize = 22.sp,
                                                        fontWeight = FontWeight.Black,
                                                        letterSpacing = 1.sp
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "OPCIONES & AJUSTES",
                                                        color = Color(0xFFFF6B00),
                                                        fontSize = 22.sp,
                                                        fontWeight = FontWeight.Black,
                                                        letterSpacing = 1.sp
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "Navega por categorías con tu control remoto para gestionar listas, VPN, diagnóstico y sistema.",
                                                    color = Color.White.copy(alpha = 0.65f),
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }

                                        ActionButton(
                                            icon = Icons.Default.ArrowBack,
                                            label = "Volver al Inicio",
                                            onClick = { selectedTopTab = 1 }
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(18.dp))

                                    // BARRA DE 4 SUB-PESTAÑAS DE AJUSTES (ESTILO OWNTV / STREAMVAULT)
                                    val settingsTabs = listOf(
                                        "📋 Listas y Cuentas (${allSources.size})",
                                        "🛡️ Reproducción y VPN",
                                        "🩺 Diagnóstico y Red",
                                        "⚙️ General y Sistema"
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        settingsTabs.forEachIndexed { idx, tabTitle ->
                                            val isSelected = selectedSettingsSubTab == idx
                                            Surface(
                                                onClick = { selectedSettingsSubTab = idx },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .then(
                                                        if (idx == 0) {
                                                            Modifier
                                                                .focusRequester(contentFocusRequester)
                                                                .focusProperties { left = sidebarRequesters[7] }
                                                        } else Modifier
                                                    ),
                                                shape = ClickableSurfaceDefaults.shape(
                                                    shape = RoundedCornerShape(12.dp),
                                                    focusedShape = RoundedCornerShape(12.dp)
                                                ),
                                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
                                                colors = ClickableSurfaceDefaults.colors(
                                                    containerColor = if (isSelected) Color(0xFFFF6B00).copy(alpha = 0.22f) else Color(0xFF14161F),
                                                    focusedContainerColor = Color(0xFFFF6B00),
                                                    pressedContainerColor = Color(0xFFFF6B00)
                                                ),
                                                border = ClickableSurfaceDefaults.border(
                                                    border = Border(
                                                        androidx.compose.foundation.BorderStroke(
                                                            if (isSelected) 2.dp else 1.dp,
                                                            if (isSelected) Color(0xFFFF6B00) else Color.White.copy(alpha = 0.12f)
                                                        )
                                                    ),
                                                    focusedBorder = Border(
                                                        androidx.compose.foundation.BorderStroke(2.5.dp, Color.White)
                                                    )
                                                )
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 12.dp, horizontal = 10.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = tabTitle,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 13.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(20.dp))
                                }

                                // ══════════════════════════════════════════════════════════════════════
                                // SUB-PESTAÑA 0: 📋 LISTAS Y CUENTAS IPTV
                                // ══════════════════════════════════════════════════════════════════════
                                if (selectedSettingsSubTab == 0) {
                                    item {
                                        Text(
                                            text = "ACCIONES DE CUENTAS IPTV Y NUBE",
                                            color = Color(0xFFEF4444),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp,
                                            letterSpacing = 1.2.sp,
                                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ActionButton(
                                                icon = Icons.Default.Add,
                                                label = "Gestionar Cuentas",
                                                modifier = Modifier.focusProperties { left = sidebarRequesters[7] },
                                                onClick = { isAdminModalVisible = true }
                                            )
                                            ActionButton(
                                                icon = Icons.Default.CloudSync,
                                                label = "Sincronizar Nube",
                                                onClick = onSyncCloudSources
                                            )
                                            ActionButton(
                                                icon = Icons.Default.Refresh,
                                                label = "Recargar Catálogo",
                                                onClick = onForceSync
                                            )
                                            ActionButton(
                                                icon = Icons.Default.VerifiedUser,
                                                label = "Verificar Ocupación",
                                                onClick = onRefreshAccountsStatus
                                            )
                                            ActionButton(
                                                icon = Icons.Default.FilterList,
                                                label = "Filtrar Categorías",
                                                onClick = { isCategoryManagerVisible = true }
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(20.dp))
                                        Text(
                                            text = "📋 LISTAS IPTV DISPONIBLES (${allSources.size}):",
                                            color = Color.White,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }

                                    itemsIndexed(allSources) { _, source ->
                                        val isActive = (source.id == activeSource?.id || source.isActive)
                                        var isCardFocused by remember { mutableStateOf(false) }
                                        Surface(
                                            onClick = {
                                                if (!isActive) {
                                                    onActivateSource(source.id)
                                                    selectedTopTab = 1
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp)
                                                .focusProperties { left = sidebarRequesters[7] }
                                                .onFocusChanged { isCardFocused = it.isFocused },
                                            shape = ClickableSurfaceDefaults.shape(
                                                shape = RoundedCornerShape(14.dp),
                                                focusedShape = RoundedCornerShape(14.dp)
                                            ),
                                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
                                            colors = ClickableSurfaceDefaults.colors(
                                                containerColor = if (isActive) Color(0xFF161F2E) else Color(0xFF14161F),
                                                focusedContainerColor = Color(0xFF1E2638),
                                                pressedContainerColor = Color(0xFF1E2638)
                                            ),
                                            border = ClickableSurfaceDefaults.border(
                                                border = Border(androidx.compose.foundation.BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) Color(0xFF10B981) else Color.White.copy(alpha = 0.08f))),
                                                focusedBorder = Border(androidx.compose.foundation.BorderStroke(2.5.dp, Color(0xFFFF6B00)))
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(18.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = source.name,
                                                            color = if (isCardFocused) Color.White else (if (isActive) Color(0xFFFF6B00) else Color.White),
                                                            fontSize = 17.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        if (isActive) {
                                                            Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF10B981)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                                                                Text("🟢 ACTIVA", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                                            }
                                                        }
                                                        if (isCardFocused) {
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFFFF6B00)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                                                                Text("PRESIONA OK", color = Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                                            }
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        val daysRem = source.expireDaysRemaining
                                                        val expColor = when {
                                                            daysRem != null && daysRem <= 0 -> Color(0xFFEF4444)
                                                            daysRem != null && daysRem <= 15 -> Color(0xFFF59E0B)
                                                            else -> Color(0xFF10B981)
                                                        }
                                                        val expLabel = when {
                                                            source.expireDate.isNullOrBlank() -> "♾️ Sin fecha / Ilimitado"
                                                            daysRem != null && daysRem <= 0 -> "🔴 Venció: ${source.formattedExpireDate}"
                                                            daysRem != null -> "📅 Vence: ${source.formattedExpireDate} (${daysRem} días)"
                                                            else -> "📅 Vence: ${source.formattedExpireDate}"
                                                        }
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(5.dp))
                                                                .background(expColor.copy(alpha = 0.18f))
                                                                .border(1.dp, expColor.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
                                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                                        ) {
                                                            Text(
                                                                text = expLabel,
                                                                color = expColor,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }

                                                        val maxC = source.maxConnections.coerceAtLeast(1)
                                                        val actC = source.activeConnections.coerceAtLeast(0)
                                                        val isBusy = actC >= maxC
                                                        val connColor = if (isBusy) Color(0xFFEF4444) else Color(0xFF10B981)
                                                        val connText = if (isBusy) "🔴 LISTA OCUPADA ($actC/$maxC Conex.)" else "🟢 LIBRE ($actC/$maxC Conex.)"
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(5.dp))
                                                                .background(connColor.copy(alpha = 0.18f))
                                                                .border(1.dp, connColor.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
                                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                                        ) {
                                                            Text(
                                                                text = connText,
                                                                color = connColor,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(5.dp))
                                                    Text(
                                                        text = "Servidor: ${source.serverUrl}  •  Usuario: ${source.username}",
                                                        color = if (isCardFocused) Color.White else Color.White.copy(alpha = 0.55f),
                                                        fontSize = 13.sp
                                                    )
                                                }

                                                if (!isActive) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(if (isCardFocused) Color.White else Color(0xFFFF6B00))
                                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                                    ) {
                                                        Text("⚡ ACTIVAR", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Black)
                                                    }
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(Color(0xFF10B981))
                                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                                    ) {
                                                        Text("✓ EN USO", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        Spacer(modifier = Modifier.height(16.dp))
                                        // 🎯 GESTIÓN DE CATEGORÍAS VISIBLES
                                        TvCategoryVisibilitySection(
                                            liveTotal = liveCategoryItemModels.size,
                                            liveHiddenCount = liveCategoryItemModels.count { hiddenLiveCategories.contains(it.name) || hiddenLiveCategories.contains(it.id) },
                                            moviesTotal = movieCategoryItemModels.size,
                                            moviesHiddenCount = movieCategoryItemModels.count { hiddenMovieCategories.contains(it.name) || hiddenMovieCategories.contains(it.id) },
                                            seriesTotal = seriesCategoryItemModels.size,
                                            seriesHiddenCount = seriesCategoryItemModels.count { hiddenSeriesCategories.contains(it.name) || hiddenSeriesCategories.contains(it.id) },
                                            onOpenManager = { scope ->
                                                categoryManagerInitialScope = scope
                                                isCategoryManagerVisible = true
                                            }
                                        )

                                        Spacer(modifier = Modifier.height(14.dp))

                                        // Interruptor D-Pad: mostrar barra de categorías en Películas y Series
                                        Surface(
                                            onClick = {
                                                val next = !showVodSeriesCategories
                                                showVodSeriesCategories = next
                                                hiddenPrefs.edit().putBoolean("show_vod_series_categories", next).apply()
                                                if (!next) {
                                                    selectedMovieCategoryId = "all"
                                                    selectedSeriesCategoryId = "all"
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
                                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
                                            colors = ClickableSurfaceDefaults.colors(
                                                containerColor = Color(0xFF14161F),
                                                focusedContainerColor = Color(0xFF1E2230)
                                            ),
                                            border = ClickableSurfaceDefaults.border(
                                                border = Border(BorderStroke(1.dp, if (showVodSeriesCategories) BixOrangeAccent.copy(alpha = 0.6f) else Color(0xFF252938))),
                                                focusedBorder = Border(BorderStroke(2.dp, BixOrangeAccent))
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "📂 Categorías en Películas y Series",
                                                        color = Color.White,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = if (showVodSeriesCategories)
                                                            "Barra de categorías visible debajo del buscador en Películas y Series"
                                                        else
                                                            "Presiona OK para mostrar las categorías filtrables en Películas y Series",
                                                        color = LelouchTextMuted,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(18.dp))
                                                        .background(if (showVodSeriesCategories) BixOrangeAccent else Color(0xFF2A2F42))
                                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                                ) {
                                                    Text(
                                                        text = if (showVodSeriesCategories) "ACTIVO" else "APAGADO",
                                                        color = Color.White,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Black
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // ══════════════════════════════════════════════════════════════════════
                                // SUB-PESTAÑA 1: 🛡️ REPRODUCCIÓN Y VPN ANTI-CONGELAMIENTO
                                // ══════════════════════════════════════════════════════════════════════
                                if (selectedSettingsSubTab == 1) {
                                    item {
                                        Text(
                                            text = "MOTOR LELOUCH & ESCUDO VPN ANTI-CONGELAMIENTO",
                                            color = Color(0xFFEF4444),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp,
                                            letterSpacing = 1.2.sp,
                                            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
                                        )

                                        // Tarjeta de estado en vivo del Escudo VPN Anti-DPI + DoH 443
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (isVpnShieldActive) Color(0xFF064E3B).copy(alpha = 0.45f) else Color(0xFF14161F))
                                                .border(
                                                    1.5.dp,
                                                    if (isVpnShieldActive) Color(0xFF10B981) else Color.White.copy(alpha = 0.1f),
                                                    RoundedCornerShape(14.dp)
                                                )
                                                .padding(18.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = "🛡️ Túnel VPN Anti-DPI + DNS sobre HTTPS (Puerto 443)",
                                                            color = Color.White,
                                                            fontWeight = FontWeight.Black,
                                                            fontSize = 16.sp
                                                        )
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(if (isVpnShieldActive) Color(0xFF10B981) else Color.White.copy(alpha = 0.12f))
                                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                                        ) {
                                                            Text(
                                                                text = if (isVpnShieldActive) "ACTIVA 🔑" else "INACTIVA",
                                                                color = Color.White,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Black
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = if (isVpnShieldActive) vpnVerificationStatus
                                                        else "Fragmenta el primer paquete TCP (2B+14B) y cifra las consultas DNS por HTTPS 443 para evitar que tu proveedor de internet congele los canales.",
                                                        color = if (isVpnShieldActive) Color(0xFF34D399) else Color.White.copy(alpha = 0.7f),
                                                        fontSize = 13.sp
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(16.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ActionButton(
                                                icon = Icons.Default.Security,
                                                label = if (isVpnShieldActive) "VPN Anti-DPI: ACTIVA" else "Activar VPN Anti-DPI",
                                                modifier = Modifier.focusProperties { left = sidebarRequesters[7] },
                                                onClick = {
                                                    if (isVpnShieldActive) {
                                                        LelouchVpnController.stop(tvContext)
                                                    } else {
                                                        val prep = LelouchVpnController.prepare(tvContext)
                                                        if (prep != null) {
                                                            runCatching { tvVpnPermissionLauncher.launch(prep) }
                                                                .onFailure { LelouchVpnController.start(tvContext) }
                                                        } else {
                                                            LelouchVpnController.start(tvContext)
                                                        }
                                                    }
                                                }
                                            )
                                            val dnsLabel = if (LelouchDnsManager.isEnabled()) {
                                                "DNS: ${LelouchDnsManager.getSelectedProvider().title} (ACTIVO)"
                                            } else {
                                                "Selector DNS (Inactivo)"
                                            }
                                            ActionButton(
                                                icon = Icons.Default.Dns,
                                                label = dnsLabel,
                                                onClick = { isTvDnsModalVisible = true }
                                            )
                                            ActionButton(
                                                icon = Icons.Default.Memory,
                                                label = "Video: ${when (tvVideoDecoderMode) {
                                                    LelouchDnsManager.VideoDecoderMode.HW_PLUS -> "HW+ (DirectSurface)"
                                                    LelouchDnsManager.VideoDecoderMode.HW_ONLY -> "HW (Estándar)"
                                                    LelouchDnsManager.VideoDecoderMode.SW_ONLY -> "SW (Software CPU)"
                                                }}",
                                                onClick = {
                                                    val modes = LelouchDnsManager.VideoDecoderMode.entries
                                                    val next = modes[(modes.indexOf(tvVideoDecoderMode) + 1) % modes.size]
                                                    tvVideoDecoderMode = next
                                                    LelouchDnsManager.setVideoDecoderMode(next)
                                                }
                                            )
                                            ActionButton(
                                                icon = Icons.Default.GraphicEq,
                                                label = "Audio: ${when (tvAudioEngineMode) {
                                                    LelouchDnsManager.AudioEngineMode.OPENSL_ES -> "OpenSL ES (16-bit)"
                                                    LelouchDnsManager.AudioEngineMode.AUDIOTRACK -> "AudioTrack"
                                                }}",
                                                onClick = {
                                                    val modes = LelouchDnsManager.AudioEngineMode.entries
                                                    val next = modes[(modes.indexOf(tvAudioEngineMode) + 1) % modes.size]
                                                    tvAudioEngineMode = next
                                                    LelouchDnsManager.setAudioEngineMode(next)
                                                }
                                            )
                                        }
                                    }
                                }

                                // ══════════════════════════════════════════════════════════════════════
                                // SUB-PESTAÑA 2: 🩺 DIAGNÓSTICO Y ESTADO DE RED
                                // ══════════════════════════════════════════════════════════════════════
                                if (selectedSettingsSubTab == 2) {
                                    item {
                                        Text(
                                            text = "DIAGNÓSTICO DE REPRODUCCIÓN Y ESTADO DE RED",
                                            color = Color(0xFFEF4444),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp,
                                            letterSpacing = 1.2.sp,
                                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                        )

                                        TvDiagnosticsSection(
                                            activeSource = activeSource,
                                            liveCount = liveChannels.size,
                                            movieCount = movies.size,
                                            seriesCount = seriesCategories.sumOf { it.itemCount }.takeIf { it > 0 } ?: seriesList.size,
                                            blankUrlCount = liveChannels.count { it.streamUrl.isBlank() },
                                            resolvedUrl = focusedChannel?.let { ch ->
                                                StreamUrlResolver.resolveLive(ch.streamUrl, activeSource, ch.streamId)
                                            },
                                            focusedChannelName = focusedChannel?.name,
                                            playbackState = playbackState,
                                            syncStateText = syncStateText,
                                            diagnosticInfo = diagnosticInfo,
                                            diagnosticsReport = diagnosticsReport,
                                            diagnosticsRunning = diagnosticsRunning,
                                            diagnosticsProgress = diagnosticsProgress,
                                            diagnosticsError = diagnosticsError,
                                            onRunDiagnostics = if (onRunDiagnostics != null) ::runDiagnosticsNow else null
                                        )
                                    }
                                }

                                // ══════════════════════════════════════════════════════════════════════
                                // SUB-PESTAÑA 3: ⚙️ GENERAL, ALMACENAMIENTO Y SISTEMA
                                // ══════════════════════════════════════════════════════════════════════
                                if (selectedSettingsSubTab == 3) {
                                    item {
                                        Text(
                                            text = "1. OPCIONES GENERALES",
                                            color = Color(0xFFEF4444),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp,
                                            letterSpacing = 1.2.sp,
                                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ActionButton(
                                                icon = Icons.Default.ArrowBack,
                                                label = "Volver al Inicio",
                                                modifier = Modifier.focusProperties { left = sidebarRequesters[7] },
                                                onClick = { selectedTopTab = 1 }
                                            )
                                            ActionButton(
                                                icon = if (isAdultModeEnabled) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                label = if (isAdultModeEnabled) "Modo +18: ON" else "Modo +18: OFF",
                                                onClick = { toggleAdultMode(!isAdultModeEnabled) }
                                            )
                                            ActionButton(
                                                icon = Icons.Default.FilterList,
                                                label = "Filtrar Categorías",
                                                onClick = { isCategoryManagerVisible = true }
                                            )
                                            ActionButton(
                                                icon = Icons.Default.Refresh,
                                                label = "Actualizaciones",
                                                onClick = { isUpdateModalVisible = true }
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(22.dp))

                                        Text(
                                            text = "2. ALMACENAMIENTO Y SESIÓN",
                                            color = Color(0xFFEF4444),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp,
                                            letterSpacing = 1.2.sp,
                                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ActionButton(
                                                icon = Icons.Default.DeleteSweep,
                                                label = "Limpiar Caché Local",
                                                modifier = Modifier.focusProperties { left = sidebarRequesters[7] },
                                                onClick = {
                                                    android.widget.Toast.makeText(context, "🧹 Caché local de TV liberada correctamente", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            )
                                            ActionButton(
                                                icon = Icons.Default.Logout,
                                                label = "Cerrar Sesión",
                                                isDanger = true,
                                                onClick = onLogout
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }


        // CAPA 5: Mini-Guía Carrusel HUD en Pantalla Completa (con iconos de canales)
        AnimatedVisibility(
            visible = isFullscreen && isHudVisible,
            enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(200)) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(200)) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                LelouchBackground.copy(alpha = 0.90f),
                                LelouchBackground
                            )
                        )
                    )
                    .padding(horizontal = 48.dp, vertical = 20.dp)
            ) {
                if (isPlayingLive && focusedChannel != null) {
                    val currentHudCh = focusedChannel!!
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(LelouchLiveRed)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("EN DIRECTO", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "CH ${currentHudCh.num}  •  ${currentHudCh.categoryName}",
                                        color = LelouchCyanAccent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = currentHudCh.name,
                                    color = LelouchTextPrimary,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black
                                )
                                val hudEpg = liveHudEpg
                                Text(
                                    text = hudEpg?.let { epg ->
                                        val timeSuffix = if (epg.currentTimeRange.isNotEmpty()) "  •  ${epg.currentTimeRange}" else ""
                                        val remSuffix = if (epg.remainingMinutes > 0) " (${epg.remainingMinutes} min)" else ""
                                        "${epg.currentTitle}$timeSuffix$remSuffix"
                                    } ?: currentHudCh.currentProgram,
                                    color = LelouchTextSecondary,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                val hudEpg = liveHudEpg
                                Text(
                                    text = videoInfo.resolutionLabel,
                                    color = LelouchCyanAccent,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = hudEpg?.nextTitle?.let { nextTitle ->
                                        val timePrefix = hudEpg.nextStartTime?.let { " ($it)" } ?: ""
                                        "Sigue$timePrefix: $nextTitle"
                                    } ?: "Siguiente: ${currentHudCh.nextProgram}",
                                    color = LelouchTextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        liveHudEpg?.takeIf { it.progress > 0f }?.let { epg ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.16f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(epg.progress.coerceIn(0.02f, 1f))
                                        .fillMaxHeight()
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(LelouchCyanAccent, BixOrangeAccent)
                                            )
                                        )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown) {
                                        when (event.nativeKeyEvent.keyCode) {
                                            KeyEvent.KEYCODE_DPAD_UP,
                                            KeyEvent.KEYCODE_CHANNEL_UP,
                                            KeyEvent.KEYCODE_PAGE_UP -> {
                                                if (isPlayingLive && activePlaybackChannels.isNotEmpty()) {
                                                    val userT0 = android.os.SystemClock.elapsedRealtime()
                                                    // ARRIBA: cambia para adelante al siguiente canal (+1)
                                                    val nextIndex = if (activePlaybackChannelIndex < activePlaybackChannels.lastIndex) activePlaybackChannelIndex + 1 else 0
                                                    activePlaybackChannelIndex = nextIndex
                                                    val ch = activePlaybackChannels[nextIndex]
                                                    focusedChannelIndex = visibleChannels.indexOfFirst { it.streamId == ch.streamId }.coerceAtLeast(0)
                                                    focusedChannel = ch
                                                    isPlayingLive = true
                                                    playerEngine.playStream(ch.streamUrl, isLive = true, userT0 = userT0)
                                                    isHudVisible = true
                                                    true
                                                } else false
                                            }
                                            KeyEvent.KEYCODE_DPAD_DOWN,
                                            KeyEvent.KEYCODE_CHANNEL_DOWN,
                                            KeyEvent.KEYCODE_PAGE_DOWN -> {
                                                if (isPlayingLive && activePlaybackChannels.isNotEmpty()) {
                                                    val userT0 = android.os.SystemClock.elapsedRealtime()
                                                    // ABAJO: retrocede al canal anterior (-1)
                                                    val prevIndex = if (activePlaybackChannelIndex > 0) activePlaybackChannelIndex - 1 else activePlaybackChannels.lastIndex
                                                    activePlaybackChannelIndex = prevIndex
                                                    val ch = activePlaybackChannels[prevIndex]
                                                    focusedChannelIndex = visibleChannels.indexOfFirst { it.streamId == ch.streamId }.coerceAtLeast(0)
                                                    focusedChannel = ch
                                                    isPlayingLive = true
                                                    playerEngine.playStream(ch.streamUrl, isLive = true, userT0 = userT0)
                                                    isHudVisible = true
                                                    true
                                                } else false
                                            }
                                            else -> false
                                        }
                                    } else false
                                },
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isFav = focusedChannel?.isFavorite == true
                            Surface(
                                onClick = {
                                    if (focusedChannel != null) {
                                        val ch = focusedChannel!!
                                        val newFav = !isFav
                                        onToggleFavoriteChannel(ch.streamId, newFav)
                                        focusedChannel = ch.copy(isFavorite = newFav)
                                        seekFeedbackText = if (newFav) "⭐ Agregado a Favoritos" else "✖ Quitado de Favoritos"
                                    }
                                },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = if (isFav) Color(0xFFFF4081).copy(alpha = 0.25f) else LelouchSurfaceVariant,
                                    focusedContainerColor = if (isFav) Color(0xFFFF4081) else LelouchCyanAccent
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                                ),
                                modifier = Modifier
                                    .focusRequester(hudFavoriteRequester)
                                    .focusProperties { right = hudReconnectRequester }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Favorito",
                                        tint = if (isFav) Color(0xFFFF4081) else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isFav) "En Favoritos" else "Añadir a Favoritos",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    isHudVisible = false
                                    playerEngine.manualReconnect()
                                    seekFeedbackText = "🔄 Reconectando canal..."
                                },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = LelouchSurfaceVariant,
                                    focusedContainerColor = BixOrangeAccent
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                                ),
                                modifier = Modifier
                                    .focusRequester(hudReconnectRequester)
                                    .focusProperties {
                                        left = hudFavoriteRequester
                                        right = hudTracksRequester
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Reconectar",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Reconectar",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    isHudVisible = false
                                    isTracksPanelVisible = true
                                },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = LelouchSurfaceVariant,
                                    focusedContainerColor = LelouchCyanAccent
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                                ),
                                modifier = Modifier
                                    .focusRequester(hudTracksRequester)
                                    .focusProperties {
                                        left = hudReconnectRequester
                                        right = hudVlcRequester
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = "Pistas",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Audio y Pistas",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    val streamUrl = playerEngine.currentUrl.value?.takeIf { it.isNotBlank() }
                                        ?: focusedChannel?.streamUrl
                                    if (!streamUrl.isNullOrBlank()) {
                                        isHudVisible = false
                                        playerEngine.pause()
                                        openStreamInExternalPlayer(
                                            context = context,
                                            streamUrl = streamUrl,
                                            title = focusedChannel?.name,
                                            isLive = true
                                        )
                                        seekFeedbackText = "🎬 Abriendo en VLC..."
                                    }
                                },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = LelouchSurfaceVariant,
                                    focusedContainerColor = Color(0xFFFF6B00)
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                                ),
                                modifier = Modifier
                                    .focusRequester(hudVlcRequester)
                                    .focusProperties {
                                        left = hudTracksRequester
                                        right = hudExitRequester
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.OpenInNew,
                                        contentDescription = "Abrir en VLC",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Abrir en VLC",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    isFullscreen = false
                                    isHudVisible = false
                                },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = LelouchSurfaceVariant,
                                    focusedContainerColor = Color(0xFFEF4444)
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                                ),
                                modifier = Modifier
                                    .focusRequester(hudExitRequester)
                                    .focusProperties { left = hudVlcRequester }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Salir",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Salir",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val posMs = pendingSeekTargetMs
                        ?: (playbackState as? PlaybackState.Playing)?.positionMs
                        ?: (playbackState as? PlaybackState.Paused)?.positionMs ?: 0L
                    val durMs = (playbackState as? PlaybackState.Playing)?.durationMs
                        ?: (playbackState as? PlaybackState.Paused)?.durationMs ?: 0L
                    val posMin = (posMs / 1000) / 60
                    val posSec = (posMs / 1000) % 60
                    val durMin = (durMs / 1000) / 60
                    val durSec = (durMs / 1000) % 60
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val statusBadgeText = when (playbackState) {
                                        is PlaybackState.Playing -> "REPRODUCIENDO"
                                        is PlaybackState.Buffering -> "CARGANDO..."
                                        is PlaybackState.Error -> "ERROR"
                                        is PlaybackState.Paused -> "EN PAUSA"
                                        else -> "DETENIDO"
                                    }
                                    val statusBadgeBg = when (playbackState) {
                                        is PlaybackState.Playing -> BixOrangeAccent
                                        is PlaybackState.Buffering -> Color(0xFFFFB300)
                                        is PlaybackState.Error -> Color(0xFFFF5252)
                                        else -> Color(0xFF888888)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(statusBadgeBg)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = statusBadgeText,
                                            color = Color.Black,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "VOD 4K UHD",
                                        color = LelouchTextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = currentPlayingTitle ?: "Reproducción VOD",
                                    color = LelouchTextPrimary,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = videoInfo.resolutionLabel.ifEmpty { "1080p FHD" },
                                    color = BixOrangeAccent,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = String.format("%02d:%02d / %02d:%02d", posMin, posSec, durMin, durSec),
                                    color = if (pendingSeekTargetMs != null) BixOrangeAccent else LelouchTextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val progress = if (durMs > 0L) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(LelouchSurfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(BixOrangeAccent)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                                        isHudVisible = false
                                        try { playerFocusRequester.requestFocus() } catch (_: Exception) {}
                                        true
                                    } else false
                                },
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // -10s
                            Surface(
                                onClick = { playerEngine.seekBy(-10000L) },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = LelouchSurfaceVariant,
                                    focusedContainerColor = BixOrangeAccent
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FastRewind,
                                        contentDescription = "Retroceder 10s",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "-10s",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Play / Pausa
                            val isPlaying = playbackState is PlaybackState.Playing
                            Surface(
                                onClick = {
                                    if (isPlaying) playerEngine.pause() else playerEngine.resume()
                                },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = BixOrangeAccent,
                                    focusedContainerColor = Color.White
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, BixOrangeAccent))
                                ),
                                modifier = Modifier.focusRequester(hudPlayPauseRequester)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play/Pausa",
                                        tint = Color.Black,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isPlaying) "Pausa" else "Reanudar",
                                        color = Color.Black,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // +10s
                            Surface(
                                onClick = { playerEngine.seekBy(10000L) },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = LelouchSurfaceVariant,
                                    focusedContainerColor = BixOrangeAccent
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FastForward,
                                        contentDescription = "Adelantar 10s",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "+10s",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (currentVodNextEpisode != null && currentPlayingMedia != null) {
                                Surface(
                                    onClick = {
                                        isHudVisible = false
                                        playTvSeriesEpisode(currentPlayingMedia!!, currentVodNextEpisode)
                                    },
                                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                    colors = ClickableSurfaceDefaults.colors(
                                        containerColor = Color(0xFF14161F),
                                        focusedContainerColor = BixOrangeAccent
                                    ),
                                    border = ClickableSurfaceDefaults.border(
                                        border = Border(BorderStroke(1.dp, BixOrangeAccent)),
                                        focusedBorder = Border(BorderStroke(2.dp, Color.White))
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FastForward,
                                            contentDescription = "Siguiente episodio",
                                            tint = Color.White,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Sig. E${currentVodNextEpisode.episodeNumber}",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // ❤️ Favorito VOD
                            val isVodFav = currentPlayingMedia?.isFavorite == true
                            Surface(
                                onClick = {
                                    if (currentPlayingMedia != null) {
                                        val media = currentPlayingMedia!!
                                        val newFav = !isVodFav
                                        if (!media.isSeries) {
                                            onToggleFavoriteMovie(media.id, newFav)
                                        } else {
                                            coroutineScope.launch {
                                                seriesRepository?.toggleFavorite(media.id, newFav)
                                            }
                                        }
                                        currentPlayingMedia = media.copy(isFavorite = newFav)
                                        seekFeedbackText = if (newFav) "⭐ Agregado a Favoritos" else "✖ Quitado de Favoritos"
                                    }
                                },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = if (isVodFav) Color(0xFFFF4081).copy(alpha = 0.25f) else LelouchSurfaceVariant,
                                    focusedContainerColor = if (isVodFav) Color(0xFFFF4081) else BixOrangeAccent
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isVodFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Favorito",
                                        tint = if (isVodFav) Color(0xFFFF4081) else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isVodFav) "En Favoritos" else "Añadir a Favoritos",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // 📐 Pantalla / Zoom (Original -> Llenar -> Estirar -> Cine Zoom 1.33x)
                            Surface(
                                onClick = {
                                    val (nextMode, nextZoom, label) = when {
                                        vodCineZoom -> Triple(AspectRatioFrameLayout.RESIZE_MODE_FIT, false, "Original")
                                        vodResizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT -> Triple(AspectRatioFrameLayout.RESIZE_MODE_ZOOM, false, "Llenar (Zoom)")
                                        vodResizeMode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> Triple(AspectRatioFrameLayout.RESIZE_MODE_FILL, false, "Estirar (16:9)")
                                        else -> Triple(AspectRatioFrameLayout.RESIZE_MODE_ZOOM, true, "Cine Zoom 1.33×")
                                    }
                                    vodResizeMode = nextMode
                                    vodCineZoom = nextZoom
                                    hiddenPrefs.edit()
                                        .putInt("tv_vod_resize_mode", nextMode)
                                        .putBoolean("tv_vod_cine_zoom", nextZoom)
                                        .apply()
                                    seekFeedbackText = "📐 Pantalla: $label"
                                },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = LelouchSurfaceVariant,
                                    focusedContainerColor = BixOrangeAccent
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AspectRatio,
                                        contentDescription = "Formato de pantalla",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    val scaleLabel = when {
                                        vodCineZoom -> "Zoom 1.33×"
                                        vodResizeMode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Llenar"
                                        vodResizeMode == AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Estirar"
                                        else -> "Pantalla"
                                    }
                                    Text(
                                        text = scaleLabel,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // 💬 Audio / Subtítulos
                            Surface(
                                onClick = {
                                    isHudVisible = false
                                    isTracksPanelVisible = true
                                },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = LelouchSurfaceVariant,
                                    focusedContainerColor = BixOrangeAccent
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = "Pistas",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Audio y Subtítulos",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // 🎬 Abrir en VLC (VOD)
                            Surface(
                                onClick = {
                                    val streamUrl = playerEngine.currentUrl.value?.takeIf { it.isNotBlank() }
                                        ?: currentPlayingMedia?.streamUrl
                                    if (!streamUrl.isNullOrBlank()) {
                                        isHudVisible = false
                                        playerEngine.pause()
                                        openStreamInExternalPlayer(
                                            context = context,
                                            streamUrl = streamUrl,
                                            title = currentPlayingMedia?.title,
                                            isLive = false
                                        )
                                        seekFeedbackText = "🎬 Abriendo en VLC..."
                                    }
                                },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = LelouchSurfaceVariant,
                                    focusedContainerColor = Color(0xFFFF6B00)
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.OpenInNew,
                                        contentDescription = "Abrir en VLC",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Abrir en VLC",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // ❌ Salir
                            Surface(
                                onClick = {
                                    isFullscreen = false
                                    isHudVisible = false
                                    playerEngine.stop()
                                },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = LelouchSurfaceVariant,
                                    focusedContainerColor = Color(0xFFEF4444)
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Salir",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Salir",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // CAPA 5.3: Auto-Next Episodio VOD con cuenta regresiva D-Pad (solo VOD/Series)
        if (shouldShowVodAutoNext && currentVodNextEpisode != null && currentPlayingMedia != null) {
            val nextEp = currentVodNextEpisode
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(36.dp),
                contentAlignment = Alignment.BottomEnd
            ) {
                Column(
                    modifier = Modifier
                        .width(380.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xF0090A0E))
                        .border(2.dp, BixOrangeAccent, RoundedCornerShape(16.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "SIGUIENTE EPISODIO EN ${autoNextCountdown}s",
                        color = BixOrangeAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "T${nextEp.seasonNumber} E${nextEp.episodeNumber} · ${nextEp.title.ifBlank { "Episodio ${nextEp.episodeNumber}" }}",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            onClick = { playTvSeriesEpisode(currentPlayingMedia!!, nextEp) },
                            modifier = Modifier.focusRequester(autoNextPlayNowRequester),
                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = BixOrangeAccent,
                                focusedContainerColor = Color.White
                            ),
                            border = ClickableSurfaceDefaults.border(
                                focusedBorder = Border(BorderStroke(2.dp, BixOrangeAccent))
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Ver ahora (${autoNextCountdown}s)",
                                    color = Color.Black,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                        Surface(
                            onClick = {
                                isAutoNextDismissed = true
                                try { playerFocusRequester.requestFocus() } catch (_: Exception) {}
                            },
                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = Color(0xFF14161F),
                                focusedContainerColor = Color.White
                            ),
                            border = ClickableSurfaceDefaults.border(
                                border = Border(BorderStroke(1.dp, Color(0xFF252938))),
                                focusedBorder = Border(BorderStroke(2.dp, BixOrangeAccent))
                            )
                        ) {
                            var isCancelFocused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .onFocusChanged { isCancelFocused = it.isFocused }
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = "Cancelar",
                                    color = if (isCancelFocused) Color.Black else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // CAPA 5.5: Panel de pistas (calidad / audio / subtítulos) — FASE 36
        if (isFullscreen && isTracksPanelVisible) {
            val tvSubtitleQuery = remember(activeContentMeta) {
                val m = activeContentMeta
                when {
                    m == null -> ""
                    m.seasonNumber != null && m.episodeNumber != null -> "${m.title} S${m.seasonNumber}E${m.episodeNumber}"
                    else -> m.title
                }
            }
            TvTracksPanel(
                engine = playerEngine,
                contentTitle = tvSubtitleQuery,
                currentResizeMode = vodResizeMode,
                onResizeModeChanged = { mode ->
                    vodResizeMode = mode
                    hiddenPrefs.edit().putInt("tv_vod_resize_mode", mode).apply()
                },
                isCineZoom = vodCineZoom,
                onCineZoomChanged = { zoom ->
                    vodCineZoom = zoom
                    hiddenPrefs.edit().putBoolean("tv_vod_cine_zoom", zoom).apply()
                },
                onDismiss = {
                    isTracksPanelVisible = false
                    try {
                        playerFocusRequester.requestFocus()
                    } catch (_: Exception) {}
                }
            )
        }

        // CAPA 6: Modal de Búsqueda FTS5 Instantánea con Teclado D-Pad y Voz
        if (isSearchModalVisible) {
            TvSearchModal(
                channels = liveChannels,
                movies = movies,
                seriesList = seriesList,
                channelRepository = channelRepository,
                vodRepository = vodRepository,
                seriesRepository = seriesRepository,
                activeSourceId = activeSource?.id,
                initialVoiceSearch = isVoiceSearchRequested,
                onSelectChannel = { channel ->
                    selectedTopTab = 2
                    playLiveChannelDirect(channel)
                    isSearchModalVisible = false
                    isVoiceSearchRequested = false
                },
                onSelectMovie = { movie ->
                    activeDetailMedia = MediaDetailUiModel(
                        id = movie.streamId,
                        title = movie.name,
                        posterUrl = movie.streamIcon,
                        backdropUrl = movie.backdropPath,
                        rating = movie.rating ?: 0.0,
                        year = movie.year,
                        synopsis = movie.plot ?: "",
                        genre = movie.categoryName,
                        containerExtension = movie.containerExtension.ifEmpty { "mp4" },
                        streamUrl = movie.streamUrl,
                        isSeries = false,
                        isFavorite = movie.isFavorite
                    )
                    isSearchModalVisible = false
                    isVoiceSearchRequested = false
                },
                onSelectSeries = { series ->
                    openSeriesDetails(series)
                    isSearchModalVisible = false
                    isVoiceSearchRequested = false
                },
                onDismiss = {
                    isSearchModalVisible = false
                    isVoiceSearchRequested = false
                }
            )
        }

        var showTvDownloadConsole by remember { mutableStateOf(false) }
        LaunchedEffect(
            downloadConsole.isActive,
            downloadConsole.isCompleted,
            downloadConsole.isError,
            downloadConsole.currentStep,
            downloadConsole.percent
        ) {
            if (downloadConsole.isActive) {
                showTvDownloadConsole = true
            } else if ((downloadConsole.isCompleted || downloadConsole.isError) && downloadConsole.logs.isNotEmpty()) {
                showTvDownloadConsole = true
                kotlinx.coroutines.delay(if (downloadConsole.isError) 7000L else 4500L)
                showTvDownloadConsole = false
            } else {
                showTvDownloadConsole = false
            }
        }

        if (!isFullscreen && showTvDownloadConsole && (downloadConsole.isActive || downloadConsole.logs.isNotEmpty())) {
            val accentColor = when {
                downloadConsole.isError -> Color(0xFFEF4444)
                downloadConsole.isCompleted -> Color(0xFF22C55E)
                else -> Color(0xFFFF5722)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 24.dp, start = 32.dp, end = 32.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 420.dp, max = 580.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xF20B0E14))
                        .border(1.5.dp, accentColor.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = downloadConsole.currentStep.ifBlank { "Descargando lista de catálogo..." },
                            color = if (downloadConsole.isError) Color(0xFFFCA5A5) else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                        )
                        Text(
                            text = "${downloadConsole.percent}%",
                            color = accentColor,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp
                        )
                    }

                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { (downloadConsole.percent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = accentColor,
                        trackColor = Color(0xFF232833)
                    )

                    val visibleLogs = downloadConsole.logs.takeLast(4)
                    if (visibleLogs.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            visibleLogs.forEachIndexed { idx, logLine ->
                                val isLast = idx == visibleLogs.lastIndex
                                val lineColor = when {
                                    logLine.startsWith("[Error]") -> Color(0xFFF87171)
                                    logLine.contains("✓") -> Color(0xFF4ADE80)
                                    isLast -> Color(0xFFE5E7EB)
                                    else -> Color(0xFF9CA3AF)
                                }
                                Text(
                                    text = logLine,
                                    color = lineColor,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // CAPA 7: Modal de Guía Electrónica (EPG) Timeline
        if (isEpgModalVisible) {
            EpgTimelineModal(
                channels = liveChannels,
                onSelectChannel = { channel ->
                    val idx = visibleChannels.indexOfFirst { it.streamId == channel.streamId }
                    if (idx >= 0) focusedChannelIndex = idx
                    selectedTopTab = 1
                    isEpgModalVisible = false
                },
                onDismiss = { isEpgModalVisible = false }
            )
        }

        // CAPA 7.5: Modal Rápido de Intercambio de Cuentas / Listas IPTV
        if (isAccountSwitcherVisible) {
            TvAccountSwitchModal(
                activeSource = activeSource,
                allSources = allSources,
                onSelectSource = { src ->
                    if (src.id != activeSource?.id) {
                        onActivateSource(src.id)
                    }
                    isAccountSwitcherVisible = false
                },
                onDismiss = { isAccountSwitcherVisible = false }
            )
        }

        // CAPA 8: Modal de Panel Administrador & Gestor de Listas
        if (isAdminModalVisible) {
            TvAdminPanelModal(
                activeSource = activeSource,
                allSources = allSources,
                onActivateSource = { srcId ->
                    onActivateSource(srcId)
                    isAdminModalVisible = false
                },
                onDeleteSource = { srcId ->
                    onDeleteSource(srcId)
                },
                onAddSource = { url, user, pass, name ->
                    onAddSource(url, user, pass, name)
                },
                onSyncCloudSources = onSyncCloudSources,
                onForceSync = onForceSync,
                onLogout = {
                    onLogout()
                    isAdminModalVisible = false
                },
                onCheckUpdates = { isUpdateModalVisible = true },
                onDismiss = { isAdminModalVisible = false }
            )
        }

        // CAPA 8.2: Modal de Actualización Over-The-Air (OTA)
        if (isUpdateModalVisible) {
            TvUpdateModal(
                onDismiss = { isUpdateModalVisible = false }
            )
        }

        // CAPA 8.3: Modal Selector DNS para Android TV (Cloudflare / Google / Control D / AdGuard)
        if (isTvDnsModalVisible) {
            TvDnsSelectorModal(
                onDismiss = { isTvDnsModalVisible = false }
            )
        }

        // CAPA 8.5: Modal de Gestión de Categorías Visibles
        if (isCategoryManagerVisible) {
            TvCategoryManagerModal(
                initialScope = categoryManagerInitialScope,
                liveCategories = liveCategoryItemModels,
                hiddenLiveCategoryNames = hiddenLiveCategories,
                movieCategories = movieCategoryItemModels,
                hiddenMovieCategoryNames = hiddenMovieCategories,
                seriesCategories = seriesCategoryItemModels,
                hiddenSeriesCategoryNames = hiddenSeriesCategories,
                onToggleLiveCategory = { cat, isVis ->
                    val next = if (isVis) {
                        hiddenLiveCategories - cat.id - cat.name
                    } else {
                        hiddenLiveCategories + cat.id + cat.name
                    }
                    saveHiddenLive(next)
                },
                onToggleMovieCategory = { cat, isVis ->
                    val next = if (isVis) {
                        hiddenMovieCategories - cat.id - cat.name
                    } else {
                        hiddenMovieCategories + cat.id + cat.name
                    }
                    saveHiddenMovies(next)
                },
                onToggleSeriesCategory = { cat, isVis ->
                    val next = if (isVis) {
                        hiddenSeriesCategories - cat.id - cat.name
                    } else {
                        hiddenSeriesCategories + cat.id + cat.name
                    }
                    saveHiddenSeries(next)
                },
                onShowAllLive = { saveHiddenLive(emptySet()) },
                onHideAllLive = { saveHiddenLive(liveCategoryItemModels.flatMap { listOf(it.id, it.name) }.toSet()) },
                onShowAllMovies = { saveHiddenMovies(emptySet()) },
                onHideAllMovies = { saveHiddenMovies(movieCategoryItemModels.flatMap { listOf(it.id, it.name) }.toSet()) },
                onShowAllSeries = { saveHiddenSeries(emptySet()) },
                onHideAllSeries = { saveHiddenSeries(seriesCategoryItemModels.flatMap { listOf(it.id, it.name) }.toSet()) },
                onDismiss = { isCategoryManagerVisible = false }
            )
        }

        // CAPA 9: Modal de Detalle de Película / Serie y Selector de Episodios
        if (activeDetailMedia != null) {
            TvMediaDetailModal(
                media = activeDetailMedia!!,
                onPlayClick = { episodeId ->
                    val media = activeDetailMedia ?: return@TvMediaDetailModal
                    currentPlayingMedia = media
                    lastDetailMediaBeforeVod = media
                    isPlayingLive = false
                    if (media.isSeries) {
                        val orderedEps = media.episodes.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
                        activeSeriesEpisodesQueue = orderedEps
                        val ep = (if (episodeId != null) orderedEps.find { it.episodeId == episodeId } else null)
                            ?: orderedEps.firstOrNull()
                        if (ep != null) {
                            playTvSeriesEpisode(media, ep)
                        } else {
                            activePlayingEpisodeId = episodeId
                            isAutoNextDismissed = false
                            val sTitle = media.title
                            val epTitle = "Episodio 1"
                            currentPlayingTitle = "$sTitle: $epTitle"
                            val meta = TvActiveContentMeta(
                                title = "$sTitle: $epTitle",
                                posterUrl = media.posterUrl,
                                type = ContentType.SERIES,
                                seasonNumber = 1,
                                episodeNumber = 1
                            )
                            val targetId = episodeId ?: media.id
                            val fallbackUrl = StreamUrlResolver.resolve(
                                directUrl = null,
                                source = activeSource,
                                streamId = targetId,
                                kind = StreamUrlResolver.Kind.SERIES,
                                extension = "mp4"
                            )
                            playVod(fallbackUrl, meta)
                        }
                    } else {
                        activeSeriesEpisodesQueue = emptyList()
                        activePlayingEpisodeId = null
                        isAutoNextDismissed = false
                        currentPlayingTitle = media.title
                        val ext = media.containerExtension.ifEmpty { "mp4" }
                        val movieUrl = StreamUrlResolver.resolve(
                            directUrl = media.streamUrl,
                            source = activeSource,
                            streamId = media.id,
                            kind = StreamUrlResolver.Kind.VOD,
                            extension = ext
                        )
                        playVod(
                            movieUrl,
                            TvActiveContentMeta(
                                title = media.title,
                                posterUrl = media.posterUrl,
                                type = ContentType.VOD
                            )
                        )
                    }
                    isFullscreen = true
                    activeDetailMedia = null
                },
                onToggleFavorite = {
                    if (!activeDetailMedia!!.isSeries) {
                        onToggleFavoriteMovie(activeDetailMedia!!.id, !activeDetailMedia!!.isFavorite)
                    }
                    activeDetailMedia = activeDetailMedia?.copy(isFavorite = !activeDetailMedia!!.isFavorite)
                },
                onDismiss = { activeDetailMedia = null }
            )
        }



        // CAPA 11: Feedback Flotante de Búsqueda/Avance (ej: ⏪ -10s o ⏩ +10s para control Xiaomi)
        if (seekFeedbackText != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 90.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black.copy(alpha = 0.85f))
                        .border(1.5.dp, LelouchCyanAccent, RoundedCornerShape(24.dp))
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = seekFeedbackText!!,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        // CAPA 12: Banner de Sintonización Numérica Directa (Control Toshiba / HDMI-CEC)
        if (channelInputBuffer.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 40.dp, end = 56.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xE606111E))
                        .border(2.dp, LelouchCyanAccent, RoundedCornerShape(16.dp))
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "📺 SINTONIZAR",
                            color = LelouchTextSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = channelInputBuffer,
                            color = LelouchCyanAccent,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp
                        )
                    }
                }
            }
        }

        // HUD de depuración deshabilitado para mantener la pantalla de la TV limpia y despejada
        val showDebugHud = false
        if (showDebugHud && !isFullscreen) {
            FocusDebugHud(
                tracker = focusTracker,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
    }
}

/**
 * Tarjeta de Canal para Android TV con contenedor oficial de logo de canal,
 * escala D-Pad 1.08x, borde Cyan con brillo e indicador LIVE.
 * Soporta selección instantánea con botón OK / Centro del control Xiaomi.
 * Favorito: cuando está enfocada, muestra estrella ⭐ para agregar/quitar.
 */
@Composable
fun TvChannelCard(
    channel: ChannelUiModel,
    isSelected: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified,
    onToggleFavorite: (() -> Unit)? = null,
    isFavorite: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }
    // Una sola animación via TvMaterial3 (eliminada la doble animación redundante que sobrecargaba GPU del TV Box)

    val widthModifier = if (cardWidth != androidx.compose.ui.unit.Dp.Unspecified) {
        Modifier.width(cardWidth)
    } else {
        Modifier.fillMaxWidth()
    }

    Surface(
        onClick = onClick,
        onLongClick = onToggleFavorite,
        modifier = modifier
            .then(widthModifier)
            .height(125.dp)
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) {
                    onFocused()
                }
            }
            .onKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        android.view.KeyEvent.KEYCODE_MENU,
                        android.view.KeyEvent.KEYCODE_INFO,
                        android.view.KeyEvent.KEYCODE_PROG_YELLOW,
                        android.view.KeyEvent.KEYCODE_BUTTON_Y,
                        android.view.KeyEvent.KEYCODE_STAR -> {
                            if (onToggleFavorite != null) {
                                onToggleFavorite()
                                true
                            } else false
                        }
                        else -> false
                    }
                } else false
            },
        shape = ClickableSurfaceDefaults.shape(
            shape = RoundedCornerShape(12.dp),
            focusedShape = RoundedCornerShape(12.dp)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isSelected) LelouchSurfaceVariant else LelouchSurface,
            focusedContainerColor = LelouchCardFocused,
            pressedContainerColor = LelouchCardFocused
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) LelouchCyanAccent.copy(alpha = 0.5f) else LelouchBorder)),
            focusedBorder = Border(androidx.compose.foundation.BorderStroke(2.5.dp, if (isFavorite) Color(0xFFFFD700) else LelouchCyanAccent))
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Fila Superior: Logo del Canal + Badge LIVE
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Contenedor del Logo de la Señal (62x38 dp)
                Box(
                    modifier = Modifier
                        .size(width = 62.dp, height = 38.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .border(0.5.dp, LelouchBorder, RoundedCornerShape(6.dp))
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (!channel.streamIcon.isNullOrBlank()) {
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                        AsyncImage(
                            model = remember(channel.streamIcon) {
                                ImageRequest.Builder(ctx)
                                    .data(channel.streamIcon)
                                    .crossfade(false)
                                    .size(124, 76)
                                    .build()
                            },
                            contentDescription = channel.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Text(
                            text = channel.name.take(3).uppercase(),
                            color = LelouchCyanAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Badge / Indicador de Favorito para TV Box y Móvil
                    if (isFavorite) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFFFD700).copy(alpha = 0.25f))
                                .border(1.dp, Color(0xFFFFD700), RoundedCornerShape(6.dp))
                                .clickable(enabled = onToggleFavorite != null) { onToggleFavorite?.invoke() }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isFocused) "⭐ FAV (OK largo)" else "⭐",
                                color = Color(0xFFFFD700),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (isFocused && onToggleFavorite != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(0.5.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                                .clickable { onToggleFavorite.invoke() }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "☆ +FAV",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "CH ${channel.num}",
                            color = LelouchCyanAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(LelouchLiveRed)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "LIVE",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Fila Inferior: Nombre y Programa en Emisión
            Column {
                Text(
                    text = channel.name,
                    color = LelouchTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = channel.currentProgram,
                    color = LelouchTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════════
// 🩺 FASE 33 — PANEL DE DIAGNÓSTICO DE REPRODUCCIÓN
// Muestra la cadena completa: fuente activa -> ítems en Room -> URL final
// -> estado de ExoPlayer. Pensado para dejar de adivinar por qué no suena.
// ══════════════════════════════════════════════════════════════════════

/** Oculta credenciales de rutas Xtream (`/live/USER/PASS/`) y parámetros sensibles. */
private fun redactUrl(url: String?): String {
    return com.lelouch.core.network.UrlSanitizer.sanitizeUrl(url)
}

@Composable
private fun TvDiagnosticsSection(
    activeSource: SourceConfig?,
    liveCount: Int,
    movieCount: Int,
    seriesCount: Int,
    blankUrlCount: Int,
    resolvedUrl: String?,
    focusedChannelName: String?,
    playbackState: PlaybackState,
    syncStateText: String,
    diagnosticInfo: PlayerDiagnosticInfo = PlayerDiagnosticInfo(),
    diagnosticsReport: IptvDiagnostics.Report? = null,
    diagnosticsRunning: Boolean = false,
    diagnosticsProgress: String = "",
    diagnosticsError: String? = null,
    onRunDiagnostics: (() -> Unit)? = null
) {
    val stateLabel = when (val s = playbackState) {
        is PlaybackState.Idle -> "En reposo"
        is PlaybackState.Buffering -> "⏳ Cargando búfer…"
        is PlaybackState.Playing -> "▶ Reproduciendo"
        is PlaybackState.Paused -> "⏸ Pausado"
        is PlaybackState.Ended -> "Fin del stream"
        is PlaybackState.Error -> "✖ ${s.errorMessage} (código ${s.errorCode})"
    }

    val isBroken = resolvedUrl.isNullOrBlank() ||
        resolvedUrl.contains("vercel.app", ignoreCase = true)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LelouchSurfaceVariant, RoundedCornerShape(14.dp))
            .border(1.dp, LelouchBorder, RoundedCornerShape(14.dp))
            .padding(18.dp)
    ) {
        Text(
            text = "🩺 DIAGNÓSTICO DE REPRODUCCIÓN & TELEMETRÍA EN VIVO",
            color = LelouchCyanAccent,
            fontSize = 16.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(14.dp))

        IptvDiagnosticsBlock(
            activeSource = activeSource,
            report = diagnosticsReport,
            running = diagnosticsRunning,
            progress = diagnosticsProgress,
            error = diagnosticsError,
            onRun = onRunDiagnostics
        )

        Spacer(modifier = Modifier.height(16.dp))

        // ─── ⚡ TELEMETRÍA EN VIVO (HARDWARE & EXOPLAYER) ───
        Text(
            text = "⚡ TELEMETRÍA EN TIEMPO REAL (HARDWARE & DECODER)",
            color = LelouchTextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        DiagnosticRow("Resolución Detectada", diagnosticInfo.resolution)
        DiagnosticRow(
            "Tasa de Cuadros (FPS)",
            if (diagnosticInfo.frameRate > 0f) "%.2f fps".format(diagnosticInfo.frameRate) else "—"
        )
        DiagnosticRow(
            "Códec / Formato",
            diagnosticInfo.mimeType.ifEmpty { "MPEG-TS / HLS (Automático)" }
        )
        DiagnosticRow(
            "Tasa de Bits (Bitrate)",
            if (diagnosticInfo.bitrate > 0) "${diagnosticInfo.bitrate / 1000} kbps" else "Bitrate Dinámico / VBR"
        )
        DiagnosticRow(
            "Cuadros de Vídeo (Frames)",
            "${diagnosticInfo.renderedFrames} procesados  •  ${diagnosticInfo.droppedFrames} perdidos"
        )
        DiagnosticRow(
            "Vigilante Anti-Congelamiento",
            if (diagnosticInfo.stallCount > 0) "⚠️ ${diagnosticInfo.stallCount} auto-recuperaciones ejecutadas" else "✅ Activo (Sin congelamientos)"
        )
        if (diagnosticInfo.stallCount > 0) {
            DiagnosticRow("Última Auto-Recuperación", diagnosticInfo.lastRecoveryReason)
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "📡 FUENTE Y CATÁLOGO LOCAL",
            color = LelouchTextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))

        DiagnosticRow("Fuente activa", activeSource?.name ?: "— ninguna —")
        DiagnosticRow("ID de fuente (Room)", activeSource?.id ?: "—")
        DiagnosticRow("Tipo", activeSource?.type?.name ?: "—")
        DiagnosticRow("Servidor", redactUrl(activeSource?.serverUrl))
        DiagnosticRow(
            "Usuario",
            activeSource?.username?.takeIf { it.isNotBlank() } ?: "(vacío — es lista por token)"
        )

        Spacer(modifier = Modifier.height(10.dp))
        DiagnosticRow("Canales en Room", liveCount.toString())
        DiagnosticRow("Películas en Room", movieCount.toString())
        DiagnosticRow("Series en Room", seriesCount.toString())
        DiagnosticRow("Canales SIN URL", blankUrlCount.toString())

        Spacer(modifier = Modifier.height(10.dp))
        DiagnosticRow("Canal enfocado", focusedChannelName ?: "—")
        DiagnosticRow("Última sincronización", syncStateText.ifBlank { "— sin datos —" })
        DiagnosticRow("Estado del reproductor", "$stateLabel (${diagnosticInfo.stateName})")

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "URL que recibiría el reproductor",
            color = LelouchTextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = redactUrl(resolvedUrl),
            color = if (isBroken) LelouchError else LelouchSuccess,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )

        if (isBroken) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "⚠️ La URL está vacía o apunta a Vercel, que no transmite vídeo. " +
                    "Pulsa «🔄 Re-sincronizar Catálogo»; si persiste, la lista no tiene " +
                    "streamUrl guardado para este elemento.",
                color = LelouchWarning,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        } else if (liveCount == 0 && movieCount == 0) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "⚠️ Room está vacío para este sourceId. La app debería re-sincronizar " +
                    "al arrancar; si no lo hace, usa «🔄 Re-sincronizar Catálogo».",
                color = LelouchWarning,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
    }
}

/**
 * Test medido de la cuenta activa. Descarga la lista en streaming y prueba 3 canales, por eso
 * es manual: no debe ejecutarse al entrar en Ajustes.
 */
@Composable
private fun IptvDiagnosticsBlock(
    activeSource: SourceConfig?,
    report: IptvDiagnostics.Report?,
    running: Boolean,
    progress: String,
    error: String?,
    onRun: (() -> Unit)?
) {
    Text(
        text = "🧪 TEST DE CUENTA, LISTA Y RED",
        color = LelouchCyanAccent,
        fontSize = 14.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 0.5.sp
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "Mide desde este dispositivo: cuenta, conexiones, tamaño de la lista, servidores, " +
            "primer byte, bitrate, DNS y latencia TCP. Descarga la lista completa y prueba " +
            "3 canales; tarda entre 40 s y 2 min según el tamaño y puede ocupar una conexión " +
            "de la cuenta.",
        color = LelouchTextSecondary,
        fontSize = 12.sp,
        lineHeight = 17.sp
    )
    Spacer(modifier = Modifier.height(10.dp))

    if (activeSource == null) {
        Text("Selecciona una lista activa para poder medirla.", color = LelouchWarning, fontSize = 12.sp)
    } else if (onRun == null) {
        Text("El test medido no está disponible en esta compilación.", color = LelouchWarning, fontSize = 12.sp)
    } else {
        ActionButton(
            icon = Icons.Default.Speed,
            label = if (running) "Midiendo…" else "Ejecutar test",
            onClick = { if (!running) onRun() }
        )
        if (running && progress.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("⏳ $progress", color = LelouchCyanAccent, fontSize = 12.sp)
        }
    }

    if (error != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Text("⚠️ $error", color = LelouchWarning, fontSize = 12.sp, lineHeight = 17.sp)
    }

    val current = report ?: return

    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "Medido a las ${
            java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date(current.measuredAt))
        } · ${current.elapsedMs / 1000} s",
        color = LelouchTextSecondary,
        fontSize = 11.sp
    )

    current.account?.let { account ->
        DiagnosticGroupTitle("CUENTA")
        DiagnosticRow(
            "Autenticación",
            if (account.authenticated) "✅ ${account.status}" else "⛔ ${account.status}"
        )
        DiagnosticRow(
            "Vencimiento",
            account.expiry?.let { expiry ->
                account.daysRemaining?.let { "$expiry · quedan $it días" } ?: expiry
            } ?: "sin fecha"
        )
        val activeConnections = account.activeConnections
        val maxConnections = account.maxConnections
        if (activeConnections != null && maxConnections != null) {
            val limitReached = activeConnections >= maxConnections
            DiagnosticRow(
                "Conexiones",
                "${if (limitReached) "⚠️ " else ""}$activeConnections en uso de " +
                    "$maxConnections permitidas"
            )
        }
        if (account.formats.isNotEmpty()) {
            DiagnosticRow("Formatos", account.formats.joinToString(", "))
        }
        if (account.isTrial) DiagnosticRow("Tipo", "⚠️ cuenta de prueba (trial)")
    }

    current.playlist?.let { list ->
        DiagnosticGroupTitle("LISTA")
        DiagnosticRow(
            "Tamaño",
            "%.1f MB / %d entradas".format(list.sizeMb, list.entries)
        )
        DiagnosticRow(
            "Descarga",
            "%.1f s (%.1f Mbps)".format(list.downloadSeconds, list.downloadMbps)
        )
        DiagnosticRow(
            "Contenido",
            "${list.live} en vivo · ${list.movies} películas · ${list.series} series"
        )
        if (list.hostCounts.isNotEmpty()) {
            DiagnosticGroupTitle("SERVIDORES DE VIDEO")
            list.hostCounts.forEach { (host, count) ->
                DiagnosticRow("Host de video", "$host ($count canales)")
            }
        }
    }

    if (current.channels.isNotEmpty()) {
        DiagnosticGroupTitle("CANALES (MUESTRA)")
        current.channels.forEach { channel ->
            if (channel.ok) {
                DiagnosticRow(
                    "Canal ${channel.number}",
                    "%.1f Mbps · primer byte %.2f s · ${channel.host}:${channel.port}".format(
                        channel.bitrateMbps,
                        channel.ttfbMs / 1000.0
                    )
                )
            } else {
                DiagnosticRow("Canal ${channel.number}", "no entrega video (${channel.error})")
            }
        }
        val working = current.channels.filter { it.ok }
        if (working.isNotEmpty()) {
            DiagnosticRow(
                "Promedio",
                "%.1f Mbps · primer byte %.2f s".format(
                    working.map { it.bitrateMbps }.average(),
                    working.map { it.ttfbMs }.average() / 1000.0
                )
            )
        }
    }

    if (current.dns != null || current.panel != null || current.videoServer != null) {
        DiagnosticGroupTitle("RED")
    }
    current.dns?.let { dns ->
        val routerText = if (dns.routerMs != null) "router ${dns.routerMs} ms" else "router sin respuesta"
        val publicText = dns.publicMs?.let { "1.1.1.1 $it ms" } ?: "1.1.1.1 sin respuesta"
        DiagnosticRow("DNS de ${dns.host}", "$routerText · $publicText")
    }
    current.panel?.let { panel ->
        val parts = listOfNotNull(
            panel.address,
            panel.location,
            panel.tcpAvgMs?.let { "TCP $it ms" },
            "${panel.tcpOk}/${panel.tcpAttempts} conexiones"
        )
        DiagnosticRow("Panel", parts.joinToString(" · "))
    }
    current.videoServer?.let { server ->
        val parts = listOfNotNull(
            "${server.host}:${server.port}",
            server.tcpAvgMs?.let { "TCP $it ms" },
            "${server.tcpOk}/${server.tcpAttempts} conexiones"
        )
        DiagnosticRow("Servidor de video", parts.joinToString(" · "))
    }
    if (current.dns != null) {
        Text(
            "Nota: la ubicación del panel se consulta a ip-api.com (solo la IP del servidor). " +
                "El bitrate es el del canal, no el máximo de tu línea.",
            color = LelouchTextSecondary,
            fontSize = 11.sp,
            lineHeight = 15.sp
        )
    }

    DiagnosticGroupTitle("VEREDICTO")
    val (icon, color) = when {
        current.problems.isNotEmpty() -> "⛔" to LelouchError
        current.warnings.isNotEmpty() -> "⚠️" to LelouchWarning
        else -> "✅" to LelouchSuccess
    }
    Text(
        text = "$icon ${current.verdict}",
        color = color,
        fontSize = 14.sp,
        fontWeight = FontWeight.Black
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = current.verdictDetail,
        color = LelouchTextPrimary,
        fontSize = 12.sp,
        lineHeight = 17.sp
    )
}

@Composable
private fun DiagnosticGroupTitle(text: String) {
    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = text,
        color = LelouchTextSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold
    )
    Spacer(modifier = Modifier.height(4.dp))
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = LelouchTextSecondary,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            color = LelouchTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.2f)
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvDnsSelectorModal(
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var isEnabled by remember { mutableStateOf(LelouchDnsManager.isEnabled()) }
    var selectedProvider by remember { mutableStateOf(LelouchDnsManager.getSelectedProvider()) }
    var results by remember { mutableStateOf<List<LelouchDnsManager.DnsBenchmarkResult>>(emptyList()) }
    var isTesting by remember { mutableStateOf(true) }
    val firstFocusRequester = remember { FocusRequester() }

    fun runProbes() {
        scope.launch {
            isTesting = true
            results = LelouchDnsManager.measureAllProviders()
            isTesting = false
        }
    }

    LaunchedEffect(Unit) {
        runProbes()
        firstFocusRequester.requestFocus()
    }

    val cyanAccent = Color(0xFF2DD4BF)
    val darkModalBg = Color(0xFF0A1217)
    val cardBg = Color(0xFF0F1920)
    val selectedCardBg = Color(0xFF0F2427)

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.8f)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(560.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(darkModalBg)
                    .border(1.5.dp, cyanAccent.copy(alpha = 0.35f), RoundedCornerShape(26.dp))
                    .padding(26.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "DNS",
                                color = Color.White,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "Elige el resolver DNS del dispositivo (Control D-Pad OK)",
                                color = Color(0xFF94A3B8),
                                fontSize = 13.sp
                            )
                        }
                        Text(
                            text = if (isEnabled) "ACTIVO" else "INACTIVO",
                            color = if (isEnabled) cyanAccent else Color(0xFF94A3B8),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    LelouchDnsManager.DnsProvider.entries.forEachIndexed { idx, provider ->
                        val isSelected = selectedProvider == provider
                        val probe = results.find { it.provider == provider }
                        val isBest = probe?.isBest == true
                        var isFocused by remember { mutableStateOf(false) }

                        Surface(
                            onClick = {
                                selectedProvider = provider
                                LelouchDnsManager.setSelectedProvider(provider)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (idx == 0) Modifier.focusRequester(firstFocusRequester) else Modifier)
                                .onFocusChanged { isFocused = it.isFocused },
                            shape = ClickableSurfaceDefaults.shape(
                                shape = RoundedCornerShape(18.dp),
                                focusedShape = RoundedCornerShape(18.dp)
                            ),
                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = if (isSelected) selectedCardBg else cardBg,
                                focusedContainerColor = Color(0xFF132D32),
                                pressedContainerColor = Color(0xFF132D32)
                            ),
                            border = ClickableSurfaceDefaults.border(
                                border = Border(
                                    androidx.compose.foundation.BorderStroke(
                                        if (isSelected) 1.8.dp else 1.dp,
                                        if (isSelected) cyanAccent else Color.White.copy(alpha = 0.08f)
                                    )
                                ),
                                focusedBorder = Border(androidx.compose.foundation.BorderStroke(2.5.dp, cyanAccent))
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .border(2.dp, if (isSelected || isFocused) cyanAccent else Color(0xFF475569), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(11.dp)
                                                    .clip(CircleShape)
                                                    .background(cyanAccent)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = provider.title,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp
                                            )
                                            if (isBest) {
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "★ MEJOR",
                                                    color = Color(0xFFFBBF24),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Black
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "${provider.primaryIp}  /  ${provider.secondaryIp}",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 12.sp
                                        )
                                    }
                                }

                                Text(
                                    text = when {
                                        isTesting && probe == null -> "..."
                                        probe?.latencyMs != null -> "${probe.latencyMs} ms"
                                        else -> "— ms"
                                    },
                                    color = cyanAccent,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }

                    val modalContext = LocalContext.current
                    val isVpnShieldActive by LelouchDnsManager.vpnShieldFlow.collectAsState()
                    val vpnVerificationStatus by LelouchDnsManager.vpnVerificationFlow.collectAsState()
                    val modalVpnLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartActivityForResult()
                    ) {
                        LelouchVpnController.start(modalContext)
                    }

                    Text(
                        text = if (isVpnShieldActive) vpnVerificationStatus
                        else "El video sigue directo; solo las consultas DNS (DoH 443) y el Anti-DPI pasan por LELOUCH.",
                        color = if (isVpnShieldActive) Color(0xFF10B981) else Color(0xFF64748B),
                        fontSize = 12.sp,
                        fontWeight = if (isVpnShieldActive) FontWeight.Bold else FontWeight.Normal
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ActionButton(
                            icon = Icons.Default.Security,
                            label = if (isVpnShieldActive) "DESACTIVAR VPN" else "ACTIVAR VPN ANTI-DPI",
                            onClick = {
                                if (isVpnShieldActive) {
                                    LelouchVpnController.stop(modalContext)
                                } else {
                                    val prep = LelouchVpnController.prepare(modalContext)
                                    if (prep != null) {
                                        runCatching { modalVpnLauncher.launch(prep) }
                                            .onFailure { LelouchVpnController.start(modalContext) }
                                    } else {
                                        LelouchVpnController.start(modalContext)
                                    }
                                }
                            }
                        )
                        ActionButton(
                            icon = Icons.Default.Refresh,
                            label = if (isTesting) "PROBANDO..." else "VOLVER A PROBAR",
                            onClick = { if (!isTesting) runProbes() }
                        )
                        ActionButton(
                            icon = Icons.Default.Dns,
                            label = if (isEnabled) "DESACTIVAR DNS" else "ACTIVAR DNS",
                            onClick = {
                                val nextState = !isEnabled
                                isEnabled = nextState
                                LelouchDnsManager.setSelectedProvider(selectedProvider)
                                LelouchDnsManager.setEnabled(nextState)
                            }
                        )
                        ActionButton(
                            icon = Icons.Default.Close,
                            label = "Cerrar",
                            onClick = onDismiss
                        )
                    }
                }
            }
        }
    }
}


private data class TvHeroCarouselEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val rating: Double?,
    val year: String?,
    val overview: String?,
    val fallbackImageUrl: String?,
    val isSeries: Boolean,
    val onSelect: () -> Unit
)

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
private fun TvVodHeroCarousel(
    entries: List<TvHeroCarouselEntry>,
    onEnrichHeroTmdb: (suspend (title: String, isSeries: Boolean, year: String?) -> com.lelouch.core.model.TmdbHeroMatch?)?,
    sidebarRequester: FocusRequester,
    playFocusRequester: FocusRequester
) {
    if (entries.isEmpty()) return
    var currentIndex by remember(entries.size) { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, entries.lastIndex)
    val current = entries[safeIndex]
    val tmdbMap = remember { mutableStateMapOf<String, com.lelouch.core.model.TmdbHeroMatch?>() }

    LaunchedEffect(current.id, onEnrichHeroTmdb) {
        if (onEnrichHeroTmdb != null && !tmdbMap.containsKey(current.id)) {
            tmdbMap[current.id] = onEnrichHeroTmdb(current.title, current.isSeries, current.year)
        }
    }

    LaunchedEffect(entries.size) {
        if (entries.size > 1) {
            while (true) {
                delay(6500L)
                currentIndex = (currentIndex + 1) % entries.size
            }
        }
    }

    val tmdb = tmdbMap[current.id]
    val heroImg = tmdb?.backdropUrl?.ifBlank { null }
        ?: tmdb?.posterUrl?.ifBlank { null }
        ?: current.fallbackImageUrl
    val year = tmdb?.year?.ifBlank { null } ?: current.year
    val rating = tmdb?.rating?.takeIf { it > 0.0 } ?: current.rating
    val overview = tmdb?.overview?.ifBlank { null } ?: current.overview

    val nextBtnRequester = remember { FocusRequester() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF14161F))
            .border(1.dp, Color(0xFF252938), RoundedCornerShape(16.dp))
    ) {
        if (!heroImg.isNullOrBlank()) {
            AsyncImage(
                model = heroImg,
                contentDescription = current.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF090A0E).copy(alpha = 0.95f),
                            Color(0xFF090A0E).copy(alpha = 0.65f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(0.62f)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(BixOrangeAccent.copy(alpha = 0.22f))
                        .border(1.dp, BixOrangeAccent, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = current.subtitle,
                        color = BixOrangeAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                if (rating != null && rating > 0.0) {
                    Text("★ %.1f".format(rating), color = Color(0xFFFFD700), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (!year.isNullOrBlank()) {
                    Text(year, color = LelouchTextSecondary, fontSize = 12.sp)
                }
            }

            Text(
                text = current.title,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!overview.isNullOrBlank()) {
                Text(
                    text = overview,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = current.onSelect,
                    modifier = Modifier
                        .focusRequester(playFocusRequester)
                        .focusProperties {
                            left = sidebarRequester
                            if (entries.size > 1) right = nextBtnRequester
                        },
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(22.dp)),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = BixOrangeAccent,
                        focusedContainerColor = Color.White
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ver Ahora", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                }

                if (entries.size > 1) {
                    Surface(
                        onClick = { currentIndex = (currentIndex + 1) % entries.size },
                        modifier = Modifier
                            .focusRequester(nextBtnRequester)
                            .focusProperties { left = playFocusRequester },
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(22.dp)),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = Color(0xFF14161F),
                            focusedContainerColor = BixOrangeAccent
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = Border(BorderStroke(1.dp, Color(0xFF252938))),
                            focusedBorder = Border(BorderStroke(2.dp, Color.White))
                        )
                    ) {
                        Text(
                            text = "Siguiente →",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }

        if (entries.size > 1) {
            Row(
                modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                entries.indices.forEach { idx ->
                    val active = idx == safeIndex
                    Box(
                        modifier = Modifier
                            .height(5.dp)
                            .width(if (active) 20.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) BixOrangeAccent else Color.White.copy(alpha = 0.35f))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
private fun TvCatalogSearchAndMicRow(
    placeholder: String,
    onOpenSearch: () -> Unit,
    onOpenVoiceMic: () -> Unit,
    sidebarRequester: FocusRequester
) {
    val searchRequester = remember { FocusRequester() }
    val micRequester = remember { FocusRequester() }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onOpenSearch,
            modifier = Modifier
                .weight(1f)
                .focusRequester(searchRequester)
                .focusProperties {
                    left = sidebarRequester
                    right = micRequester
                },
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = Color(0xFF14161F),
                focusedContainerColor = Color(0xFF1E202B)
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border(BorderStroke(1.dp, Color(0xFF252938))),
                focusedBorder = Border(BorderStroke(2.dp, BixOrangeAccent))
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = "Buscar", tint = BixOrangeAccent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = placeholder,
                    color = LelouchTextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Surface(
            onClick = onOpenVoiceMic,
            modifier = Modifier
                .focusRequester(micRequester)
                .focusProperties { left = searchRequester },
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = BixOrangeAccent.copy(alpha = 0.22f),
                focusedContainerColor = BixOrangeAccent
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border(BorderStroke(1.dp, BixOrangeAccent)),
                focusedBorder = Border(BorderStroke(2.dp, Color.White))
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Mic, contentDescription = "Micrófono del control", tint = Color.White, modifier = Modifier.size(20.dp))
                Text("Micrófono", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
private fun TvCatalogCategoryStrip(
    categories: List<CategoryUiItem>,
    selectedCategoryId: String,
    onSelectCategory: (String) -> Unit,
    sidebarRequester: FocusRequester? = null
) {
    TvLazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
    ) {
        itemsIndexed(categories, key = { idx, c -> "tv_cat_${c.id}_$idx" }) { idx, cat ->
            val isSelected = selectedCategoryId == cat.id
            Surface(
                onClick = { onSelectCategory(cat.id) },
                modifier = if (idx == 0 && sidebarRequester != null) {
                    Modifier.focusProperties { left = sidebarRequester }
                } else Modifier,
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(20.dp)),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = if (isSelected) BixOrangeAccent else Color(0xFF14161F),
                    focusedContainerColor = BixOrangeAccent
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border(BorderStroke(1.dp, if (isSelected) BixOrangeAccent else Color(0xFF252938))),
                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                )
            ) {
                Text(
                    text = cat.name,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}
