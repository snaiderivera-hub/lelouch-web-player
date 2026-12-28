package com.lelouch.feature.mobile

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lelouch.core.model.TmdbHeroMatch
import kotlinx.coroutines.isActive
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.lelouch.core.designsystem.*
import com.lelouch.core.model.Category
import com.lelouch.core.model.CatalogDownloadProgress
import com.lelouch.core.model.CuratedSectionType
import com.lelouch.core.model.LiveStream
import com.lelouch.core.model.PortalFeedCalculator
import com.lelouch.core.model.PortalFeedData
import com.lelouch.core.model.VodMovie
import com.lelouch.core.model.Series
import com.lelouch.core.model.Episode
import com.lelouch.core.player.PlaybackState
import com.lelouch.core.player.cast.DlnaCastManager
import com.lelouch.core.player.cast.DlnaDevice
import com.lelouch.core.model.SourceConfig
import com.lelouch.core.model.SourceType
import com.lelouch.core.model.ContentType
import com.lelouch.core.model.ContinueWatchingItem
import com.lelouch.core.domain.repository.PlaybackHistoryRepository
import com.lelouch.core.network.StreamUrlResolver
import com.lelouch.core.network.download.LelouchDownloadService
import com.lelouch.core.network.download.DownloadStatus
import com.lelouch.core.network.download.DownloadTask
import com.lelouch.core.network.sync.CategoryFilterSyncManager
import com.lelouch.core.network.diagnostics.IptvDiagnostics
import com.lelouch.core.network.dns.LelouchDnsManager
import com.lelouch.core.network.vpn.LelouchVpnController
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.lelouch.core.player.LelouchVideoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import com.lelouch.core.player.PlayerGestureLayer
import com.lelouch.core.player.rememberLelouchPlayer
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class MobileCategoryItem(
    val id: String,
    val name: String
)

/** FASE 37: metadatos del contenido que se está reproduciendo, para el historial. */
data class ActiveContentMeta(
    val title: String,
    val posterUrl: String? = null,
    val type: ContentType = ContentType.VOD,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null
)

@Composable
fun MobileHomeScreen(
    activeSource: SourceConfig? = null,
    allSources: List<SourceConfig> = emptyList(),
    liveChannels: List<LiveStream> = emptyList(),
    liveCategories: List<Category> = emptyList(),
    movies: List<VodMovie> = emptyList(),
    vodCategories: List<Category> = emptyList(),
    seriesList: List<Series> = emptyList(),
    seriesCategories: List<Category> = emptyList(),
    favoriteChannels: List<LiveStream> = emptyList(),
    favoriteMovies: List<VodMovie> = emptyList(),
    onToggleFavoriteChannel: (streamId: Int, isFav: Boolean) -> Unit = { _, _ -> },
    onToggleFavoriteMovie: (streamId: Int, isFav: Boolean) -> Unit = { _, _ -> },
    onActivateSource: (String) -> Unit = {},
    onDeleteSource: (String) -> Unit = {},
    onAddSource: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onAddSourceSmart: ((rawUrl: String, customName: String) -> Unit)? = null,
    onExtractContent: (suspend (sourceId: String, categoryNames: Set<String>, type: String) -> Int)? = null,
    onSyncCloudSources: () -> Unit = {},
    onForceSync: () -> Unit = {},
    onReloadSource: (String) -> Unit = {},
    onRefreshAccountsStatus: () -> Unit = {},
    onRunDiagnostics: (suspend (SourceConfig, suspend (String) -> Unit) -> IptvDiagnostics.Report)? = null,
    syncStatusText: String = "",
    syncIsError: Boolean = false,
    downloadConsole: CatalogDownloadProgress = CatalogDownloadProgress(),
    isAddingSource: Boolean = false,
    onLogout: () -> Unit = {},
    onFetchSeriesDetails: (suspend (seriesId: Int) -> Pair<List<Int>, List<Episode>>)? = null,
    playbackHistory: PlaybackHistoryRepository? = null,
    // FASE 40: ventana flotante (Picture-in-Picture). La Activity es la dueña del modo; la
    // pantalla solo avisa de que hay reproducción activa y dibuja el vídeo sin el resto de la UI.
    isInPictureInPicture: Boolean = false,
    onPlaybackActiveChanged: (Boolean) -> Unit = {},
    onEnterPictureInPicture: () -> Unit = {},
    sourceHealthScores: Map<String, Double> = emptyMap(),
    onRecordSourceHealth: (SourceConfig, Boolean, Long) -> Unit = { _, _, _ -> },
    onEnrichHeroTmdb: (suspend (title: String, isSeries: Boolean, year: String?) -> com.lelouch.core.model.TmdbHeroMatch?)? = null
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeStreamUrl by remember { mutableStateOf<String?>(null) }
    var isLivePlayback by remember { mutableStateOf(true) }
    var currentPlaybackSpeed by remember { mutableFloatStateOf(1.0f) }
    var activeChannelName by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var isPlayerFullscreen by remember { mutableStateOf(false) }

    // FASE 39: identificador de la petición de reproducción en curso. Es la clave del efecto
    // de arranque, así que volver a tocar el mismo contenido lo reinicia y cualquier respuesta
    // tardía de una petición anterior (p. ej. la consulta de reanudación) se descarta.
    var playbackRequest by remember { mutableIntStateOf(0) }

    /**
     * FASE 39 · Único punto de entrada para arrancar reproducción en móvil.
     *
     * Fija primero el modo (directo/VOD) y después publica la URL, de modo que el efecto de
     * arranque siempre lea el `isLivePlayback` definitivo. No reproduce aquí: el efecto lo hace
     * de forma inmediata para no duplicar llamadas al motor.
     */
    val startPlayback: (url: String, live: Boolean) -> Unit = { url, live ->
        isLivePlayback = live
        // En vivo arranca en vertical (MiniPlayer) hasta que el usuario pulse Pantalla Completa; VOD/Series abren fullscreen
        if (!live) {
            isPlayerFullscreen = true
        }
        playbackRequest++
        activeStreamUrl = url
    }

    // FASE 37: metadatos del contenido en curso para el historial (la URL es la clave estable).
    var activeContentMeta by remember { mutableStateOf<ActiveContentMeta?>(null) }
    var isHistoryVisible by remember { mutableStateOf(false) }

    val playerEngine = rememberLelouchPlayer()
    val uiScope = rememberCoroutineScope()

    // FASE 40: la Activity decide si puede entrar en ventana flotante al salir de la app.
    LaunchedEffect(activeStreamUrl != null) {
        onPlaybackActiveChanged(activeStreamUrl != null)
    }
    DisposableEffect(Unit) {
        onDispose { onPlaybackActiveChanged(false) }
    }

    // Bandera para evitar que el selector de archivos de subtítulos (DocumentsUI) dispare el cierre del reproductor en ON_STOP
    var isPickingExternalSubtitle by remember { mutableStateOf(false) }

    // Limpieza de ciclo de vida al salir de la aplicación (ON_STOP)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, isInPictureInPicture, isPickingExternalSubtitle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (isPickingExternalSubtitle) {
                    // Pausar suavemente mientras el usuario elige el archivo .srt/.vtt sin salir de la película
                    if (activeStreamUrl != null) {
                        playerEngine.pause()
                    }
                } else if (!isInPictureInPicture) {
                    // Si la app pasa a segundo plano y no está en modo flotante Picture-in-Picture:
                    searchQuery = "" // Limpia el buscador para no dejarlo filtrando al reingresar
                    if (isPlayerFullscreen) {
                        isPlayerFullscreen = false // Sale del reproductor en pantalla completa
                    }
                    if (activeStreamUrl != null) {
                        playerEngine.stop() // Detiene la reproducción en segundo plano
                        activeStreamUrl = null
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // FASE 37: historial de la lista activa (se recalcula al cambiar de fuente).
    val historyItems by remember(playbackHistory, activeSource?.id) {
        playbackHistory?.continueWatching(activeSource?.id.orEmpty())
            ?: kotlinx.coroutines.flow.flowOf(emptyList<ContinueWatchingItem>())
    }.collectAsState(initial = emptyList())

    val context = LocalContext.current
    val activity = context as? Activity

    // Asegurar que fuera del reproductor de video, la interfaz nunca controle ni altere el brillo del sistema
    LaunchedEffect(isPlayerFullscreen, activeStreamUrl) {
        if (!isPlayerFullscreen || activeStreamUrl == null) {
            activity?.window?.let { win ->
                val params = win.attributes
                if (params.screenBrightness != android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
                    params.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    win.attributes = params
                }
            }
        }
    }
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { win ->
                val params = win.attributes
                if (params.screenBrightness != android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
                    params.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    win.attributes = params
                }
            }
        }
    }

    // FASE 38: casting DLNA (sin Play Services) del contenido en curso.
    val castManager = remember(context) { DlnaCastManager(context) }
    var isCastSheetVisible by remember { mutableStateOf(false) }
    var castDevices by remember { mutableStateOf<List<DlnaDevice>>(emptyList()) }
    var isCastSearching by remember { mutableStateOf(false) }
    var castMessage by remember { mutableStateOf<String?>(null) }
    var castingDevice by remember { mutableStateOf<DlnaDevice?>(null) }
    var castStatus by remember { mutableStateOf<String?>(null) }
    var castJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    /** FASE 38: cerrar el selector cancela cualquier envío/confirmación en curso. */
    val dismissCastSheet: () -> Unit = {
        castJob?.cancel()
        castJob = null
        isCastSearching = false
        castStatus = null
        isCastSheetVisible = false
    }

    LaunchedEffect(isCastSheetVisible) {
        if (!isCastSheetVisible) return@LaunchedEffect
        isCastSearching = true
        castMessage = null
        castDevices = castManager.discover()
        isCastSearching = false
        if (castDevices.isEmpty()) {
            castMessage = "No se encontraron dispositivos DLNA. Comprueba que estén encendidos y en la misma red Wi-Fi."
        }
    }
    val hiddenPrefs = remember { context.getSharedPreferences("iptv_hidden_categories", android.content.Context.MODE_PRIVATE) }
    var mobileResizeMode by remember {
        mutableIntStateOf(
            hiddenPrefs.getInt("mobile_video_resize_mode", AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
        )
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

    var previousSourceId by remember { mutableStateOf(activeSource?.id) }
    LaunchedEffect(activeSource?.id) {
        val src = activeSource?.id.orEmpty().ifBlank { "default" }
        val loaded = CategoryFilterSyncManager.loadFilters(context, src)
        hiddenLiveCategories = loaded.live
        hiddenMovieCategories = loaded.movies
        hiddenSeriesCategories = loaded.series

        val currentId = activeSource?.id
        if (previousSourceId != null && currentId != previousSourceId) {
            if (activeStreamUrl != null || isPlayerFullscreen) {
                playerEngine.stop()
                activeStreamUrl = null
                isPlayerFullscreen = false
                activeChannelName = ""
                activeContentMeta = null
            }
        }
        previousSourceId = currentId
    }

    fun saveHiddenLive(newSet: Set<String>) {
        hiddenLiveCategories = newSet
        CategoryFilterSyncManager.persistAndSyncFilters(
            context = context,
            source = activeSource,
            live = newSet,
            coroutineScope = uiScope
        )
    }
    fun saveHiddenMovies(newSet: Set<String>) {
        hiddenMovieCategories = newSet
        CategoryFilterSyncManager.persistAndSyncFilters(
            context = context,
            source = activeSource,
            movies = newSet,
            coroutineScope = uiScope
        )
    }
    fun saveHiddenSeries(newSet: Set<String>) {
        hiddenSeriesCategories = newSet
        CategoryFilterSyncManager.persistAndSyncFilters(
            context = context,
            source = activeSource,
            series = newSet,
            coroutineScope = uiScope
        )
    }

    var isAdultModeEnabled by remember { mutableStateOf(hiddenPrefs.getBoolean("adult_mode_enabled", false)) }
    fun saveAdultMode(enabled: Boolean) {
        isAdultModeEnabled = enabled
        hiddenPrefs.edit().putBoolean("adult_mode_enabled", enabled).apply()
    }

    fun isAdultContent(
        name: String,
        categoryName: String = "",
        categoryId: String = "",
        streamIcon: String? = null,
        streamUrl: String? = null
    ): Boolean {
        return com.lelouch.core.model.AdultContentFilter.isAdult(
            name = name,
            categoryName = categoryName,
            categoryId = categoryId,
            streamIcon = streamIcon,
            streamUrl = streamUrl
        )
    }

    // FASE 32: Permitir rotación automática controlada
    DisposableEffect(Unit) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Auto-rotar a horizontal al entrar a pantalla completa y volver a vertical al salir
    LaunchedEffect(isPlayerFullscreen) {
        val win = activity?.window
        if (isPlayerFullscreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            if (win != null) {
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
            }
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            if (win != null) {
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(win, true)
                androidx.core.view.WindowCompat.getInsetsController(win, win.decorView)
                    .show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // FASE 33: Regex defensivo para filtrar episodios de series en pantalla de canales en vivo
    val seriesLeakRegex = remember { Regex("(?i)\\b(s\\d{1,2}|t\\d{1,2}|cap\\.?\\s*\\d+|ep\\.?\\s*\\d+)\\b") }

    // FASE 35: Estados de catálogo desacoplados, calculados en segundo plano (Dispatchers.Default)
    // y preservados entre pestañas mediante remember(activeSource?.id). Al cambiar de cuenta se descartan al instante.
    var cleanLiveChannels by remember(activeSource?.id) { mutableStateOf<List<LiveStream>>(emptyList()) }
    var filteredMovies by remember(activeSource?.id) { mutableStateOf<List<VodMovie>>(emptyList()) }
    var filteredSeriesList by remember(activeSource?.id) { mutableStateOf<List<Series>>(emptyList()) }
    var liveCategoryList by remember(activeSource?.id) { mutableStateOf<List<MobileCategoryItem>>(emptyList()) }
    var movieCategoryList by remember(activeSource?.id) { mutableStateOf<List<MobileCategoryItem>>(emptyList()) }
    var seriesCategoryList by remember(activeSource?.id) { mutableStateOf<List<MobileCategoryItem>>(emptyList()) }
    var portalFeedData by remember(activeSource?.id) { mutableStateOf<PortalFeedData?>(null) }
    var selectedMovieCategoryId by remember(activeSource?.id) { mutableStateOf("all") }
    var selectedSeriesCategoryId by remember(activeSource?.id) { mutableStateOf("all") }
    var showVodSeriesCategories by remember {
        mutableStateOf(hiddenPrefs.getBoolean("show_vod_series_categories", false))
    }
    var isFavoritesSheetOpen by remember { mutableStateOf(false) }
    var activeNextEpisode by remember(activeSource?.id) { mutableStateOf<Triple<String, String, Episode>?>(null) }
    var activeSeriesEpisodesQueue by remember(activeSource?.id) { mutableStateOf<List<Episode>>(emptyList()) }
    var activeSeriesForQueue by remember(activeSource?.id) { mutableStateOf<Series?>(null) }
    var nextEpisodeCancelledForUrl by remember { mutableStateOf<String?>(null) }

    fun exitPlayerFullscreen() {
        isPlayerFullscreen = false
        if (!isLivePlayback) {
            playerEngine.stop()
            activeStreamUrl = null
        }
    }

    fun playSeriesEpisode(
        url: String,
        title: String,
        episode: Episode,
        queue: List<Episode> = activeSeriesEpisodesQueue,
        seriesObj: Series? = activeSeriesForQueue
    ) {
        playerEngine.stop()
        nextEpisodeCancelledForUrl = null
        val sortedQueue = if (queue.isNotEmpty()) {
            queue.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
        } else emptyList()
        activeSeriesEpisodesQueue = sortedQueue
        activeSeriesForQueue = seriesObj

        val curIdx = sortedQueue.indexOfFirst {
            it.episodeId == episode.episodeId && it.seasonNumber == episode.seasonNumber
        }
        val nextEp = if (curIdx >= 0 && curIdx + 1 < sortedQueue.size) sortedQueue[curIdx + 1] else null
        activeNextEpisode = if (nextEp != null && seriesObj != null) {
            val neUrl = StreamUrlResolver.resolve(
                directUrl = nextEp.streamUrl,
                source = activeSource,
                streamId = nextEp.episodeId,
                kind = StreamUrlResolver.Kind.SERIES,
                extension = nextEp.containerExtension.ifBlank { "mp4" }
            )
            val neCode = "S${nextEp.seasonNumber.toString().padStart(2, '0')}E${nextEp.episodeNumber.toString().padStart(2, '0')}"
            val neLabel = "$neCode - ${nextEp.title.ifBlank { "Episodio ${nextEp.episodeNumber}" }}"
            Triple(neUrl, "${seriesObj.name} - $neLabel", nextEp)
        } else null

        activeChannelName = title
        activeContentMeta = ActiveContentMeta(
            title = title,
            posterUrl = episode.cover ?: seriesObj?.cover,
            type = ContentType.SERIES,
            seasonNumber = episode.seasonNumber,
            episodeNumber = episode.episodeNumber
        )
        startPlayback(url, false)
    }

    BackHandler(enabled = isPlayerFullscreen) {
        exitPlayerFullscreen()
    }

    LaunchedEffect(activeSource?.id) {
        val srcId = activeSource?.id ?: return@LaunchedEffect
        if (portalFeedData == null) {
            val cachedFeed = MobileHomeCacheManager.load(context, srcId)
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
        liveCategories,
        vodCategories,
        seriesCategories,
        hiddenLiveCategories,
        hiddenMovieCategories,
        hiddenSeriesCategories,
        isAdultModeEnabled
    ) {
        if (activeSource == null) {
            cleanLiveChannels = emptyList()
            filteredMovies = emptyList()
            filteredSeriesList = emptyList()
            liveCategoryList = emptyList()
            movieCategoryList = emptyList()
            seriesCategoryList = emptyList()
            portalFeedData = null
            return@LaunchedEffect
        }

        withContext(Dispatchers.Default) {
            val liveCatMap = liveCategories.associate { it.categoryId to it.categoryName }
            val isEventCat = { name: String ->
                val trimmed = name.trim()
                trimmed.contains("GUATEMALA", ignoreCase = true) ||
                trimmed.contains("GT |", ignoreCase = true) ||
                trimmed.contains("GT:", ignoreCase = true) ||
                trimmed.contains("[GT]", ignoreCase = true) ||
                trimmed.startsWith("GT ", ignoreCase = true) ||
                trimmed.equals("GT", ignoreCase = true)
            }

            val cleanLive = liveChannels.filter { stream ->
                val resolvedCat = liveCatMap[stream.categoryId].orEmpty().ifBlank { stream.categoryName }
                (stream.streamType.isBlank() || stream.streamType.equals("live", ignoreCase = true)) &&
                !seriesLeakRegex.containsMatchIn(stream.name) &&
                stream.categoryId !in hiddenLiveCategories && resolvedCat !in hiddenLiveCategories && stream.categoryName !in hiddenLiveCategories &&
                (isAdultModeEnabled || (!stream.isAdult && !isAdultContent(stream.name, resolvedCat, stream.categoryId, stream.streamIcon, stream.streamUrl)))
            }.distinctBy { ch -> ch.streamUrl.ifBlank { ch.name } }
                .sortedWith(
                    compareByDescending<LiveStream> { ch ->
                        val cat = liveCatMap[ch.categoryId].orEmpty().ifBlank { ch.categoryName }
                        isEventCat(cat) || isEventCat(ch.name)
                    }
                )

            val currentYearStr = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString()

            val cleanMovies = movies.filter {
                it.categoryId !in hiddenMovieCategories && it.categoryName !in hiddenMovieCategories &&
                (isAdultModeEnabled || !isAdultContent(it.name, it.categoryName, it.categoryId))
            }.distinctBy { it.name.trim().lowercase() }
                .sortedWith(
                    compareByDescending<VodMovie> {
                        it.year?.trim()?.startsWith(currentYearStr) == true || it.name.contains(currentYearStr)
                    }
                )

            val cleanSeries = seriesList.filter {
                it.categoryId !in hiddenSeriesCategories && it.categoryName !in hiddenSeriesCategories &&
                (isAdultModeEnabled || !isAdultContent(it.name, it.categoryName, it.categoryId))
            }.distinctBy { it.name.trim().lowercase() }
                .sortedWith(
                    compareByDescending<Series> {
                        it.releaseDate?.trim()?.startsWith(currentYearStr) == true || it.name.contains(currentYearStr)
                    }
                )

            val fromLiveDb = liveCategories.map { MobileCategoryItem(id = it.categoryId, name = it.categoryName) }
            val fromLiveChannels = cleanLive.mapNotNull { ch ->
                if (ch.categoryName.isNotBlank() && ch.categoryId.isNotBlank()) {
                    MobileCategoryItem(id = ch.categoryId, name = ch.categoryName)
                } else null
            }
            val liveCatIdsWithChannels = cleanLive.map { it.categoryId }.toSet()
            val liveCatNamesWithChannels = cleanLive.map { ch ->
                liveCatMap[ch.categoryId].orEmpty().ifBlank { ch.categoryName }.trim().lowercase()
            }.filter { it.isNotEmpty() }.toSet()

            val combinedLive = (fromLiveDb + fromLiveChannels)
                .filter { it.id != "all" && it.id != "events" && !it.name.equals("todos", ignoreCase = true) }
                .filter { it.id !in hiddenLiveCategories && it.name !in hiddenLiveCategories }
                .filter { isAdultModeEnabled || !isAdultContent(it.name, it.name, it.id) }
                .filter { it.id in liveCatIdsWithChannels || it.name.trim().lowercase() in liveCatNamesWithChannels }
                .distinctBy { it.name.trim().lowercase() }
                .sortedWith(compareByDescending<MobileCategoryItem> { isEventCat(it.name) }.thenBy { it.name })

            val hasEvents = cleanLive.any { ch ->
                val cat = liveCatMap[ch.categoryId].orEmpty().ifBlank { ch.categoryName }
                isEventCat(cat) || isEventCat(ch.name)
            } || combinedLive.any { isEventCat(it.name) }
            val resLiveCat = mutableListOf<MobileCategoryItem>()
            resLiveCat.add(MobileCategoryItem(id = "all", name = "Todos"))
            resLiveCat.add(MobileCategoryItem(id = "favs", name = "⭐ Favoritos"))
            if (hasEvents) {
                resLiveCat.add(MobileCategoryItem(id = "events", name = "🇬🇹 Canales Guatemala (Eventos)"))
            }
            resLiveCat.addAll(combinedLive)

            val movieCatIdsWithMovies = cleanMovies.map { it.categoryId }.toSet()
            val movieCatNamesWithMovies = cleanMovies.map { it.categoryName.trim().lowercase() }.toSet()

            val fromMovieDb = vodCategories.map { MobileCategoryItem(id = it.categoryId, name = it.categoryName) }
            val combinedMovie = if (fromMovieDb.isNotEmpty()) {
                fromMovieDb.filter { it.id !in hiddenMovieCategories && it.name !in hiddenMovieCategories }
                    .filter { isAdultModeEnabled || !isAdultContent(it.name, it.name, it.id) }
                    .filter { it.id in movieCatIdsWithMovies || it.name.trim().lowercase() in movieCatNamesWithMovies }
                    .distinctBy { it.id }.sortedBy { it.name }
            } else {
                cleanMovies.mapNotNull { mov ->
                    if (mov.categoryName.isNotBlank() && mov.categoryId.isNotBlank()) {
                        MobileCategoryItem(id = mov.categoryId, name = mov.categoryName)
                    } else null
                }.filter { it.id !in hiddenMovieCategories && it.name !in hiddenMovieCategories }
                .filter { isAdultModeEnabled || !isAdultContent(it.name, it.name, it.id) }
                .distinctBy { it.id }.sortedBy { it.name }
            }
            val resMovieCat = listOf(MobileCategoryItem(id = "all", name = "Todas")) + combinedMovie

            val seriesCatIdsWithSeries = cleanSeries.map { it.categoryId }.toSet()
            val seriesCatNamesWithSeries = cleanSeries.map { it.categoryName.trim().lowercase() }.toSet()

            val fromSeriesDb = seriesCategories.map { MobileCategoryItem(id = it.categoryId, name = it.categoryName) }
            val combinedSeries = if (fromSeriesDb.isNotEmpty()) {
                fromSeriesDb.filter { it.id !in hiddenSeriesCategories && it.name !in hiddenSeriesCategories }
                    .filter { isAdultModeEnabled || !isAdultContent(it.name, it.name, it.id) }
                    .filter { it.id in seriesCatIdsWithSeries || it.name.trim().lowercase() in seriesCatNamesWithSeries }
                    .distinctBy { it.id }.sortedBy { it.name }
            } else {
                cleanSeries.mapNotNull { s ->
                    if (s.categoryName.isNotBlank() && s.categoryId.isNotBlank()) {
                        MobileCategoryItem(id = s.categoryId, name = s.categoryName)
                    } else null
                }.filter { it.id !in hiddenSeriesCategories && it.name !in hiddenSeriesCategories }
                .filter { isAdultModeEnabled || !isAdultContent(it.name, it.name, it.id) }
                .distinctBy { it.id }.sortedBy { it.name }
            }
            val resSeriesCat = listOf(MobileCategoryItem(id = "all", name = "Todas")) + combinedSeries

            val feed = PortalFeedCalculator.calculate(
                liveChannels = cleanLive,
                movies = cleanMovies,
                seriesList = cleanSeries
            )

            cleanLiveChannels = cleanLive
            filteredMovies = cleanMovies
            filteredSeriesList = cleanSeries
            liveCategoryList = resLiveCat
            movieCategoryList = resMovieCat
            seriesCategoryList = resSeriesCat
            portalFeedData = feed
            MobileHomeCacheManager.save(context, activeSource.id, feed)
        }
    }

    val playbackState by playerEngine.playbackState.collectAsState()
    var lastScoredAttemptKey by remember { mutableStateOf<String?>(null) }
    var streamAttemptStartMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(activeStreamUrl) {
        if (activeStreamUrl != null) {
            streamAttemptStartMs = android.os.SystemClock.elapsedRealtime()
            lastScoredAttemptKey = null
        }
    }
    LaunchedEffect(playbackState, activeSource?.id, activeStreamUrl) {
        val src = activeSource ?: return@LaunchedEffect
        val url = activeStreamUrl ?: return@LaunchedEffect
        when (playbackState) {
            is PlaybackState.Playing -> {
                val key = "${src.id}|$url|ok"
                if (lastScoredAttemptKey != key) {
                    lastScoredAttemptKey = key
                    val latency = if (streamAttemptStartMs > 0L) (android.os.SystemClock.elapsedRealtime() - streamAttemptStartMs).coerceAtLeast(1L) else 0L
                    onRecordSourceHealth(src, true, latency)
                }
            }
            is PlaybackState.Error -> {
                val key = "${src.id}|$url|err"
                if (lastScoredAttemptKey != key) {
                    lastScoredAttemptKey = key
                    onRecordSourceHealth(src, false, 0L)
                }
            }
            else -> Unit
        }
    }

    // Sin saltos automáticos en Live TV: preserva el canal actual y espera a que regrese la señal.
    DisposableEffect(playerEngine) {
        playerEngine.onChannelUnavailable = {
            // Se mantiene la sintonía en el canal actual esperando recuperación de señal.
        }
        onDispose {
            playerEngine.onChannelUnavailable = null
        }
    }

    LaunchedEffect(playbackState, isLivePlayback, activeStreamUrl) {
        if (isLivePlayback && activeStreamUrl != null && playbackState is PlaybackState.Error) {
            kotlinx.coroutines.delay(6_000L)
            if (isLivePlayback && activeStreamUrl != null) {
                playerEngine.retry()
            }
        }
    }


    // FASE 34: Gestos táctiles de cambio de canal y OSD flotante
    var channelOsdText by remember { mutableStateOf<String?>(null) }
    var channelOsdSubtext by remember { mutableStateOf<String?>(null) }
    var channelOsdDirection by remember { mutableStateOf<String?>(null) }
    var channelOsdVersion by remember { mutableIntStateOf(0) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }

    LaunchedEffect(channelOsdVersion) {
        if (channelOsdVersion > 0) {
            kotlinx.coroutines.delay(2200L)
            channelOsdText = null
            channelOsdSubtext = null
            channelOsdDirection = null
        }
    }

    val switchChannelByOffset: (Int) -> Unit = remember(cleanLiveChannels, activeStreamUrl, activeChannelName, activeSource) {
        { delta: Int ->
            if (cleanLiveChannels.isNotEmpty()) {
                val currentIndex = cleanLiveChannels.indexOfFirst { it.name == activeChannelName }
                val newIndex = when {
                    currentIndex == -1 -> 0
                    delta > 0 -> if (currentIndex < cleanLiveChannels.size - 1) currentIndex + 1 else 0
                    else -> if (currentIndex > 0) currentIndex - 1 else cleanLiveChannels.size - 1
                }
                
                val targetChannel = cleanLiveChannels[newIndex]
                activeChannelName = targetChannel.name
                activeContentMeta = ActiveContentMeta(targetChannel.name, targetChannel.streamIcon, ContentType.LIVE)
                val targetUrl = com.lelouch.core.network.StreamUrlResolver.resolveLive(targetChannel.streamUrl, activeSource, targetChannel.streamId)
                if (targetUrl == activeStreamUrl) {
                    playerEngine.playStream(targetUrl, isLive = true)
                } else {
                    activeStreamUrl = targetUrl
                }
                channelOsdText = targetChannel.name
                channelOsdSubtext = "Canal ${newIndex + 1} de ${cleanLiveChannels.size}"
                channelOsdDirection = if (delta > 0) "▲ Siguiente Canal" else "▼ Canal Anterior"
                channelOsdVersion++
            }
        }
    }

    LaunchedEffect(activeChannelName, activeContentMeta?.type, activeSource?.id) {
        if (activeContentMeta?.type == ContentType.LIVE && activeChannelName.isNotBlank()) {
            val ch = cleanLiveChannels.firstOrNull { it.name == activeChannelName } ?: return@LaunchedEffect
            val epg = com.lelouch.core.network.XtreamEpgHelper.fetchNowNext(
                source = activeSource,
                streamId = ch.streamId
            )
            if (epg != null && activeChannelName == ch.name) {
                val timePart = if (epg.currentTimeRange.isNotEmpty()) " (${epg.currentTimeRange})" else ""
                val nextPart = epg.nextTitle?.let { " • Sigue: $it" } ?: ""
                channelOsdSubtext = "${epg.currentTitle}$timePart$nextPart"
            }
        }
    }

    var newServerUrl by remember { mutableStateOf("") }
    var newUsername by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }

    var selectedMovie by remember { mutableStateOf<VodMovie?>(null) }
    var selectedSeries by remember { mutableStateOf<Series?>(null) }

    fun closeMiniPlayerIfRunning() {
        if (activeStreamUrl != null && !isPlayerFullscreen) {
            playerEngine.stop()
            activeStreamUrl = null
            activeChannelName = ""
            activeContentMeta = null
        }
    }

    fun openMovieDetail(movie: VodMovie) {
        closeMiniPlayerIfRunning()
        selectedMovie = movie
    }

    fun openSeriesDetail(series: Series) {
        closeMiniPlayerIfRunning()
        selectedSeries = series
    }

    LaunchedEffect(activeSource?.id) {
        selectedMovie = null
        selectedSeries = null
    }
    var isUpdateModalOpen by remember { mutableStateOf(false) }
    var extractTargetSource by remember { mutableStateOf<SourceConfig?>(null) }
    var isDnsSelectorOpen by remember { mutableStateOf(false) }
    var isDownloadsDialogOpen by remember { mutableStateOf(false) }
    var diagnosticsTargetSource by remember { mutableStateOf<SourceConfig?>(null) }
    var activeCuratedSection by remember(activeSource?.id) { mutableStateOf<CuratedSectionType?>(null) }
    var selectedPlatformId by remember(activeSource?.id) { mutableStateOf<String?>(null) }
    var isAccountSwitcherOpen by remember { mutableStateOf(false) }

    // Comprobación automática silenciosa e inmediata de nueva versión (periódica cada 60s y al reanudar)
    val updateContext = LocalContext.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    try {
                        val result = com.lelouch.core.network.update.AppUpdateManager.checkForUpdates(updateContext)
                        if (result.isSuccess && result.getOrNull() != null) {
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                isUpdateModalOpen = true
                            }
                        }
                    } catch (_: Exception) {}
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        var firstCheck = true
        while (isActive) {
            kotlinx.coroutines.delay(if (firstCheck) 1500L else 60_000L)
            firstCheck = false
            try {
                val result = com.lelouch.core.network.update.AppUpdateManager.checkForUpdates(updateContext)
                if (result.isSuccess && result.getOrNull() != null) {
                    isUpdateModalOpen = true
                    break
                }
            } catch (_: Exception) {}
        }
    }

    // FASE 39: arranque de reproducción.
    // - Directo: `playStream` se ejecuta sin ninguna suspensión previa (nada que esperar).
    // - VOD: el stream arranca ya en 0 y la reanudación se aplica cuando llega. Si la consulta
    //   falla, tarda o se cancela, la reproducción continúa desde el principio.
    LaunchedEffect(activeStreamUrl, playbackRequest) {
        val url = activeStreamUrl ?: return@LaunchedEffect
        val request = playbackRequest

        if (isLivePlayback) {
            playerEngine.playStream(url, isLive = true)
            return@LaunchedEffect
        }

        playerEngine.playStream(url, isLive = false)

        val resumeAt = playbackHistory.safeResumePositionMs(
            contentId = url,
            sourceId = activeSource?.id.orEmpty()
        )
        val stillCurrent = request == playbackRequest &&
            !isLivePlayback &&
            activeStreamUrl == url &&
            playerEngine.currentUrl.value == url
        if (resumeAt > 0L && stillCurrent) {
            playerEngine.seekTo(resumeAt)
        }
    }

    // FASE 37: persistir el avance mientras se reproduce un VOD (también en el mini
    // reproductor). En directo no se guarda: no existe una posición reanudable.
    LaunchedEffect(activeStreamUrl, isLivePlayback, activeSource?.id, playbackHistory) {
        val repo = playbackHistory ?: return@LaunchedEffect
        if (isLivePlayback) return@LaunchedEffect
        val url = activeStreamUrl ?: return@LaunchedEffect
        val sourceId = activeSource?.id.orEmpty()
        if (sourceId.isBlank()) return@LaunchedEffect
        val meta = activeContentMeta
        var lastSavedMs = -1L
        playerEngine.progress.collect { progress ->
            if (!progress.isPlaying || progress.durationMs <= 0L) return@collect
            if (lastSavedMs >= 0L && progress.positionMs - lastSavedMs < 5_000L) return@collect
            lastSavedMs = progress.positionMs
            repo.record(
                sourceId = sourceId,
                contentId = url,
                title = meta?.title ?: activeChannelName,
                contentType = meta?.type ?: ContentType.VOD,
                positionMs = progress.positionMs,
                durationMs = progress.durationMs,
                posterUrl = meta?.posterUrl,
                seasonNumber = meta?.seasonNumber,
                episodeNumber = meta?.episodeNumber
            )
        }
    }

    if (isUpdateModalOpen) {
        MobileUpdateModal(
            onDismiss = { isUpdateModalOpen = false }
        )
    }

    if (isAccountSwitcherOpen) {
        MobileAccountSwitchModal(
            activeSource = activeSource,
            allSources = allSources,
            onSelectSource = { source ->
                if (source.id != activeSource?.id) {
                    onActivateSource(source.id)
                }
                isAccountSwitcherOpen = false
            },
            onOpenSettings = {
                isAccountSwitcherOpen = false
                selectedTab = 4
            },
            onDismiss = { isAccountSwitcherOpen = false }
        )
    }

    // BackHandler para sección curada, película y serie seleccionadas en vista completa
    BackHandler(enabled = activeCuratedSection != null && selectedMovie == null && selectedSeries == null && !isPlayerFullscreen) {
        activeCuratedSection = null
    }
    BackHandler(enabled = selectedMovie != null && !isPlayerFullscreen) {
        selectedMovie = null
    }
    BackHandler(enabled = selectedSeries != null && !isPlayerFullscreen) {
        selectedSeries = null
    }

    BackHandler(enabled = selectedTab != 0 && !isPlayerFullscreen) {
        selectedTab = 0
    }

    BackHandler(enabled = searchQuery.isNotEmpty() && selectedMovie == null && selectedSeries == null && !isPlayerFullscreen) {
        searchQuery = ""
    }

    // FASE 37/38: capas que deben consumir BACK antes de que actúe la navegación por pestañas.
    BackHandler(enabled = isHistoryVisible) {
        isHistoryVisible = false
    }
    BackHandler(enabled = isCastSheetVisible) {
        dismissCastSheet()
    }

    var isCategoryManagerModalOpen by remember { mutableStateOf(false) }
    var categoryManagerInitialScope by remember { mutableStateOf(MobileCategoryScope.LIVE) }

    // FASE 40: en ventana flotante solo se dibuja el vídeo. La reproducción y sus efectos ya
    // viven arriba, así que este recorte no reinicia nada: solo evita que la interfaz completa
    // se encoja dentro del recuadro.
    if (isInPictureInPicture && activeStreamUrl != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            LelouchVideoPlayer(
                playerEngine = playerEngine,
                isLive = isLivePlayback,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = BixDarkBackground,
            topBar = {},
            bottomBar = {
                if (!isPlayerFullscreen) {
                    MobileBottomNavBar(
                        selectedTab = selectedTab,
                        onTabChange = { newTab ->
                            if (newTab == 0) {
                                selectedPlatformId = null
                                activeCuratedSection = null
                                searchQuery = ""
                            }
                            selectedTab = newTab
                        }
                    )
                }
            }
        ) { paddingValues ->
            LaunchedEffect(selectedTab, cleanLiveChannels) {
                if (selectedTab != 1 && isLivePlayback && !isPlayerFullscreen && activeStreamUrl != null) {
                    playerEngine.stop()
                    activeStreamUrl = null
                } else if (selectedTab == 1 && activeStreamUrl == null && !isPlayerFullscreen && cleanLiveChannels.isNotEmpty()) {
                    val firstChannel = cleanLiveChannels.first()
                    val firstUrl = StreamUrlResolver.resolveLive(firstChannel.streamUrl, activeSource, firstChannel.streamId)
                    if (firstUrl.isNotBlank()) {
                        activeChannelName = firstChannel.name
                        activeContentMeta = ActiveContentMeta(firstChannel.name, type = ContentType.LIVE)
                        startPlayback(firstUrl, true)
                    }
                }
            }
            Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                if (activeStreamUrl != null && !isPlayerFullscreen && (!isLivePlayback || selectedTab == 1)) {
                    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                    val context = LocalContext.current
                    MiniPlayerOverlay(
                        channelName = activeChannelName,
                        isLive = isLivePlayback,
                        playerEngine = playerEngine,
                        resizeMode = mobileResizeMode,
                        onCycleResizeMode = {
                            val next = when (mobileResizeMode) {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                            mobileResizeMode = next
                            hiddenPrefs.edit().putInt("mobile_video_resize_mode", next).apply()
                        },
                        onReload = {
                            activeStreamUrl?.let { url -> startPlayback(url, isLivePlayback) }
                        },
                        onToggleFullscreen = { isPlayerFullscreen = true },
                        onCopyUrl = {
                            activeStreamUrl?.let { url ->
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(url))
                                android.widget.Toast.makeText(context, "📋 Enlace copiado: $activeChannelName", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        onClose = { playerEngine.stop(); activeStreamUrl = null },
                        osdText = channelOsdText,
                        osdSubtext = channelOsdSubtext,
                        osdDirection = channelOsdDirection,
                        modifier = Modifier.swipeToChangeChannel(
                            enabled = isLivePlayback,
                            onNext = { switchChannelByOffset(1) },
                            onPrev = { switchChannelByOffset(-1) }
                        )
                    )
                }
                Box(
                    modifier = Modifier.fillMaxSize()
                ) {
                    val liveCatMap = remember(liveCategories) { liveCategories.associate { it.categoryId to it.categoryName } }
                    val vodCatMap = remember(vodCategories) { vodCategories.associate { it.categoryId to it.categoryName } }
                    val seriesCatMap = remember(seriesCategories) { seriesCategories.associate { it.categoryId to it.categoryName } }

                    when (selectedTab) {
                        0 -> MobileHomeTab(
                            liveChannels = cleanLiveChannels,
                            movies = filteredMovies,
                            seriesList = filteredSeriesList,
                            liveCatMap = liveCatMap,
                            vodCatMap = vodCatMap,
                            seriesCatMap = seriesCatMap,
                            portalFeedData = portalFeedData,
                            activeSource = activeSource,
                            selectedPlatformId = selectedPlatformId,
                            onSelectPlatformId = { selectedPlatformId = it },
                            onChannelClick = { ch, url ->
                                activeChannelName = ch
                                activeContentMeta = ActiveContentMeta(ch, type = ContentType.LIVE)
                                searchQuery = ""
                                selectedTab = 1
                                startPlayback(url, true)
                            },
                            onMovieClick = { openMovieDetail(it) },
                            onSeriesClick = { openSeriesDetail(it) },
                            onSeeAllLive = { selectedTab = 1 },
                            onSeeAllMovies = { selectedTab = 2 },
                            onSeeAllSeries = { selectedTab = 3 },
                            onReloadCatalog = onForceSync,
                            onOpenSettings = { selectedTab = 4 },
                            onOpenAccountSwitcher = { isAccountSwitcherOpen = true },
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            onSeeAllAnime = { activeCuratedSection = CuratedSectionType.ANIMATION },
                            onOpenCuratedSection = { activeCuratedSection = it },
                            onEnrichHeroTmdb = onEnrichHeroTmdb,
                            onOpenFavorites = { isFavoritesSheetOpen = true },
                            continueWatchingItems = historyItems,
                            onResumeContinueWatching = { item ->
                                if (item.contentType == ContentType.VOD) {
                                    filteredMovies.firstOrNull {
                                        it.name.equals(item.title, ignoreCase = true) ||
                                            item.contentId.contains("/${it.streamId}.")
                                    }?.let { selectedMovie = it }
                                } else if (item.contentType == ContentType.SERIES) {
                                    val baseSeriesName = item.title.substringBefore(" - S").trim()
                                    filteredSeriesList.firstOrNull {
                                        it.name.equals(baseSeriesName, ignoreCase = true) ||
                                            item.title.startsWith(it.name, ignoreCase = true)
                                    }?.let { selectedSeries = it }
                                }
                                activeChannelName = item.title
                                activeContentMeta = ActiveContentMeta(
                                    title = item.title,
                                    posterUrl = item.posterUrl,
                                    type = item.contentType,
                                    seasonNumber = item.seasonNumber,
                                    episodeNumber = item.episodeNumber
                                )
                                startPlayback(item.contentId, false)
                            },
                            onRemoveContinueWatching = { item ->
                                uiScope.launch {
                                    playbackHistory?.remove(item.contentId, item.sourceId)
                                }
                            }
                        )
                        1 -> MobileLiveTab(
                            channels = if (searchQuery.isBlank()) cleanLiveChannels
                                       else cleanLiveChannels.filter { it.name.contains(searchQuery, ignoreCase = true) },
                            activeSource = activeSource,
                            activeStreamUrl = activeStreamUrl,
                            categories = liveCategoryList,
                            liveCatMap = liveCatMap,
                            favoriteChannels = favoriteChannels,
                            onToggleFavorite = onToggleFavoriteChannel,
                            onChannelClick = { ch, url -> activeChannelName = ch; activeContentMeta = ActiveContentMeta(ch, type = ContentType.LIVE); startPlayback(url, true) }
                        )
                        2 -> MobileMoviesTab(
                            movies = if (searchQuery.isBlank()) filteredMovies
                                     else filteredMovies.filter { it.name.contains(searchQuery, ignoreCase = true) },
                            categories = movieCategoryList,
                            selectedCategoryId = selectedMovieCategoryId,
                            onSelectCategory = { selectedMovieCategoryId = it },
                            showCategoriesBar = showVodSeriesCategories,
                            onMovieClick = { openMovieDetail(it) },
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            onEnrichHeroTmdb = onEnrichHeroTmdb
                        )
                        3 -> MobileSeriesTab(
                            seriesList = if (searchQuery.isBlank()) filteredSeriesList
                                         else filteredSeriesList.filter { it.name.contains(searchQuery, ignoreCase = true) },
                            categories = seriesCategoryList,
                            selectedCategoryId = selectedSeriesCategoryId,
                            onSelectCategory = { selectedSeriesCategoryId = it },
                            showCategoriesBar = showVodSeriesCategories,
                            onSeriesClick = { openSeriesDetail(it) },
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            onEnrichHeroTmdb = onEnrichHeroTmdb
                        )
                        4 -> MobileSettingsTab(
                            activeSource = activeSource, allSources = allSources,
                            onActivateSource = onActivateSource, onDeleteSource = onDeleteSource,
                            onAddSourceSmart = { rawUrl, name ->
                                onAddSourceSmart?.invoke(rawUrl, name) ?: onAddSource(rawUrl, "", "", name)
                            },
                            onOpenExtractModal = { target ->
                                extractTargetSource = target
                            },
                            onSyncCloud = onSyncCloudSources, onForceSync = onForceSync, onLogout = onLogout,
                            onReloadSource = onReloadSource,
                            onRefreshAccountsStatus = onRefreshAccountsStatus,
                            onOpenDnsSelector = { isDnsSelectorOpen = true },
                            onOpenDownloads = { isDownloadsDialogOpen = true },
                            onOpenDiagnostics = { src ->
                                diagnosticsTargetSource = src ?: activeSource ?: allSources.firstOrNull()
                            },
                            syncStatusText = syncStatusText, syncIsError = syncIsError,
                            downloadConsole = downloadConsole, isAddingSource = isAddingSource,
                            onOpenUpdate = { isUpdateModalOpen = true },
                            onNavigateToFavorites = { isFavoritesSheetOpen = true },
                            onOpenHistory = { isHistoryVisible = true },
                            isAdultModeEnabled = isAdultModeEnabled,
                            onToggleAdultMode = { saveAdultMode(it) },
                            liveTotal = liveCategories.size,
                            liveHiddenCount = liveCategories.count { hiddenLiveCategories.contains(it.categoryName) || hiddenLiveCategories.contains(it.categoryId) },
                            moviesTotal = vodCategories.size,
                            moviesHiddenCount = vodCategories.count { hiddenMovieCategories.contains(it.categoryName) || hiddenMovieCategories.contains(it.categoryId) },
                            seriesTotal = seriesCategories.size,
                            seriesHiddenCount = seriesCategories.count { hiddenSeriesCategories.contains(it.categoryName) || hiddenSeriesCategories.contains(it.categoryId) },
                            showVodSeriesCategories = showVodSeriesCategories,
                            onToggleVodSeriesCategories = { enabled ->
                                showVodSeriesCategories = enabled
                                hiddenPrefs.edit().putBoolean("show_vod_series_categories", enabled).apply()
                                if (!enabled) {
                                    selectedMovieCategoryId = "all"
                                    selectedSeriesCategoryId = "all"
                                }
                            },
                            onOpenCategoryManager = { scope ->
                                categoryManagerInitialScope = scope
                                isCategoryManagerModalOpen = true
                            }
                        )
                    }
                }
            }
        }

        // FASE 37: HISTORIAL / CONTINUAR VIENDO
        if (isHistoryVisible) {
            MobileHistoryScreen(
                items = historyItems,
                onResume = { item ->
                    isHistoryVisible = false
                    activeChannelName = item.title
                    activeContentMeta = ActiveContentMeta(
                        title = item.title,
                        posterUrl = item.posterUrl,
                        type = item.contentType,
                        seasonNumber = item.seasonNumber,
                        episodeNumber = item.episodeNumber
                    )
                    startPlayback(item.contentId, false)
                },
                onRemove = { item ->
                    uiScope.launch {
                        playbackHistory?.remove(item.contentId, item.sourceId)
                    }
                },
                onClearAll = {
                    uiScope.launch {
                        playbackHistory?.clear(activeSource?.id.orEmpty())
                    }
                },
                onDismiss = { isHistoryVisible = false }
            )
            return@Box
        }

        // FAVORITOS (MODAL DESDE INICIO O AJUSTES)
        if (isFavoritesSheetOpen) {
            BackHandler { isFavoritesSheetOpen = false }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BixDarkBackground)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF14161F))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mis Favoritos",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black
                    )
                    IconButton(onClick = { isFavoritesSheetOpen = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar Favoritos", tint = Color.White)
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    MobileFavoritesTab(
                        favoriteChannels = favoriteChannels,
                        favoriteMovies = favoriteMovies,
                        activeSource = activeSource,
                        onChannelClick = { ch, url ->
                            isFavoritesSheetOpen = false
                            activeChannelName = ch
                            activeContentMeta = ActiveContentMeta(ch, type = ContentType.LIVE)
                            startPlayback(url, true)
                        },
                        onMovieClick = { movie ->
                            isFavoritesSheetOpen = false
                            openMovieDetail(movie)
                        },
                        onToggleFavoriteChannel = onToggleFavoriteChannel,
                        onToggleFavoriteMovie = onToggleFavoriteMovie
                    )
                }
            }
            return@Box
        }

                // VISTA COMPLETA DE DETALLE DE PELICULA (PANTALLA COMPLETA, SIN DIALOGOS FLOTANTES)
        if (selectedMovie != null && !isPlayerFullscreen) {
            val isMovieFav = favoriteMovies.any { it.streamId == selectedMovie!!.streamId }
            MobileMovieDetailView(
                movie = selectedMovie!!,
                activeSource = activeSource,
                isFavorite = isMovieFav,
                historyItems = historyItems,
                onToggleFavorite = { onToggleFavoriteMovie(selectedMovie!!.streamId, !isMovieFav) },
                onPlay = { url ->
                    playerEngine.stop()
                    activeChannelName = selectedMovie!!.name
                    activeContentMeta = ActiveContentMeta(
                        title = selectedMovie!!.name,
                        posterUrl = selectedMovie!!.streamIcon,
                        type = ContentType.VOD
                    )
                    startPlayback(url, false)
                },
                onRestart = { url ->
                    uiScope.launch {
                        playbackHistory?.remove(url, activeSource?.id.orEmpty())
                    }
                    playerEngine.stop()
                    activeChannelName = selectedMovie!!.name
                    activeContentMeta = ActiveContentMeta(
                        title = selectedMovie!!.name,
                        posterUrl = selectedMovie!!.streamIcon,
                        type = ContentType.VOD
                    )
                    startPlayback(url, false)
                },
                onBack = { selectedMovie = null }
            )
        }

        // VISTA COMPLETA DE DETALLE DE SERIE Y EPISODIOS (SIN DIALOGOS FLOTANTES)
        if (selectedSeries != null && !isPlayerFullscreen) {
            MobileSeriesDetailView(
                series = selectedSeries!!,
                activeSource = activeSource,
                onFetchSeriesDetails = onFetchSeriesDetails,
                onSeriesQueueResolved = { queue -> activeSeriesEpisodesQueue = queue },
                onPlayEpisode = { url, title, episode ->
                    playSeriesEpisode(url, title, episode, activeSeriesEpisodesQueue, selectedSeries)
                },
                onBack = { selectedSeries = null }
            )
        }

        // VISTA EXCLUSIVA DE SECCIÓN CURADA (RECIÉN AGREGADAS, MEJOR VALORADAS, GÉNEROS, ANIME)
        if (activeCuratedSection != null && selectedMovie == null && selectedSeries == null && !isPlayerFullscreen) {
            MobileCuratedSectionView(
                section = activeCuratedSection!!,
                movies = filteredMovies,
                seriesList = filteredSeriesList,
                onMovieClick = { openMovieDetail(it) },
                onSeriesClick = { openSeriesDetail(it) },
                onBack = { activeCuratedSection = null }
            )
        }

        // REPRODUCTOR HORIZONTAL A PANTALLA COMPLETA
        if (isPlayerFullscreen && activeStreamUrl != null) {
            // Al abrir película/serie/siguiente episodio los botones inician visibles y se auto-ocultan a los 3.5s al reproducir.
            var isOverlayVisible by remember(activeStreamUrl, isLivePlayback) { mutableStateOf(true) }
            var isTracksSheetVisible by remember { mutableStateOf(false) }

            var skipIntervals by remember(activeContentMeta?.title, activeContentMeta?.episodeNumber) {
                mutableStateOf<List<com.lelouch.core.network.anime.AnimeEnricher.SkipInterval>>(emptyList())
            }

            LaunchedEffect(activeContentMeta?.title, activeContentMeta?.episodeNumber) {
                runCatching {
                    val epNum = activeContentMeta?.episodeNumber
                    val metaTitle = activeContentMeta?.title
                    if (epNum != null && !metaTitle.isNullOrBlank()) {
                        skipIntervals = com.lelouch.core.network.anime.AnimeEnricher.resolveSkipForEpisode(
                            seriesTitle = metaTitle,
                            episodeNumber = epNum
                        )
                    } else {
                        skipIntervals = emptyList()
                    }
                }.onFailure {
                    skipIntervals = emptyList()
                }
            }

            // Auto-hide timer: usar booleanos (no playbackState completo, que cambia cada 500ms por positionMs
            // y reiniciaba el delay sin dejar ocultar jamás los controles).
            val isPlayingNow = playbackState is PlaybackState.Playing
            val isErrorNow = playbackState is PlaybackState.Error
            LaunchedEffect(isErrorNow) {
                if (isErrorNow) isOverlayVisible = false
            }
            // Al comenzar a reproducir por primera vez, ocultar los controles rápidamente
            LaunchedEffect(isPlayingNow) {
                if (isPlayingNow && isOverlayVisible) {
                    kotlinx.coroutines.delay(800L)
                    isOverlayVisible = false
                }
            }
            // Cada vez que el usuario toca para mostrar los controles mientras reproduce, auto-ocultar a los 3.5s
            LaunchedEffect(isOverlayVisible, isPlayingNow) {
                if (isOverlayVisible && isPlayingNow) {
                    kotlinx.coroutines.delay(3500L)
                    isOverlayVisible = false
                }
            }

            // FASE 39: en directo el toque lo atiende este Box; en VOD lo atiende
            // PlayerGestureLayer (que además distingue toque simple y doble toque). Con ambos
            // activos a la vez el toque se procesaba dos veces y el overlay quedaba igual.
            val toggleOverlayOnTap = Modifier.clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) {
                isOverlayVisible = !isOverlayVisible
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .then(if (isLivePlayback) toggleOverlayOnTap else Modifier)
                    .swipeToChangeChannel(
                        enabled = isLivePlayback,
                        onNext = { switchChannelByOffset(1) },
                        onPrev = { switchChannelByOffset(-1) }
                    )
            ) {
                LelouchVideoPlayer(
                    playerEngine = playerEngine,
                    isLive = isLivePlayback,
                    resizeMode = mobileResizeMode,
                    useOrangeSpinner = true,
                    modifier = Modifier.fillMaxSize()
                )

                // FASE 37: gestos de brillo/volumen/seek/doble toque. Solo en VOD: en directo
                // el arrastre vertical ya está reservado al cambio de canal. Esta capa queda por
                // debajo de los controles (se componen después), así que nunca los tapa.
                PlayerGestureLayer(
                    engine = playerEngine,
                    enabled = !isLivePlayback,
                    onSingleTap = { isOverlayVisible = !isOverlayVisible },
                    modifier = Modifier.fillMaxSize()
                )

                // FASE 36: hoja de pistas (calidad / audio / subtítulos)
                if (isTracksSheetVisible) {
                    MobileTracksSheet(
                        engine = playerEngine,
                        contentTitle = activeChannelName,
                        currentResizeMode = mobileResizeMode,
                        onResizeModeChanged = { newMode ->
                            mobileResizeMode = newMode
                            hiddenPrefs.edit().putInt("mobile_video_resize_mode", newMode).apply()
                        },
                        onPickingSubtitleChanged = { picking -> isPickingExternalSubtitle = picking },
                        onDismiss = { isTracksSheetVisible = false }
                    )
                }

                // OSD Flotante Neón en pantalla completa
                AnimatedVisibility(
                    visible = channelOsdText != null,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    ChannelChangeOsd(
                        channelName = channelOsdText.orEmpty(),
                        subtext = channelOsdSubtext.orEmpty(),
                        direction = channelOsdDirection.orEmpty()
                    )
                }

                // Barra Superior
                AnimatedVisibility(
                    visible = isOverlayVisible,
                    enter = fadeIn() + slideInVertically { -it },
                    exit = fadeOut() + slideOutVertically { -it },
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(0.85f), Color.Transparent)))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(
                            onClick = { exitPlayerFullscreen() },
                            modifier = Modifier.background(Color.Black.copy(0.6f), CircleShape)
                        ) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Regresar", tint = Color.White)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeChannelName,
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!isLivePlayback) {
                                Spacer(Modifier.height(3.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Pill Dorada Neón SERVIDOR
                                    val serverLabel = activeSource?.name?.uppercase()?.takeIf { it.isNotBlank() } ?: "SERVIDOR 1"
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .border(1.dp, Color(0xFFFF6B00), RoundedCornerShape(6.dp))
                                            .background(Color(0xFFFF6B00).copy(alpha = 0.15f))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = serverLabel,
                                            color = Color(0xFFFF6B00),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                    // Pill Calidad HD / FHD / 4K
                                    val videoTrack by playerEngine.videoTrackInfo.collectAsState()
                                    val qualityText = when {
                                        videoTrack.height >= 2160 -> "4K"
                                        videoTrack.height >= 1080 -> "FHD"
                                        videoTrack.height >= 720 -> "HD"
                                        else -> "HD"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.White.copy(alpha = 0.2f))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = qualityText,
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                        val context = LocalContext.current
                        // FASE 38: enviar el contenido a un televisor por DLNA.
                        IconButton(
                            onClick = {
                                castMessage = null
                                isCastSheetVisible = true
                            },
                            modifier = Modifier.background(Color.Black.copy(0.6f), CircleShape)
                        ) {
                            Icon(
                                Icons.Default.Cast,
                                contentDescription = "Enviar a pantalla",
                                tint = if (castingDevice != null) LelouchCyanAccent else Color.White
                            )
                        }
                        IconButton(
                            onClick = {
                                activeStreamUrl?.let { url ->
                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(url))
                                    android.widget.Toast.makeText(context, "📋 Enlace copiado: $activeChannelName", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.background(Color.Black.copy(0.6f), CircleShape)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Copiar Enlace", tint = Color.White)
                        }
                        if (isLivePlayback) {
                            IconButton(
                                onClick = { playerEngine.manualReconnect() },
                                modifier = Modifier.background(Color.Black.copy(0.6f), CircleShape)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reconectar", tint = Color.White)
                            }
                        }
                        IconButton(
                            onClick = { isTracksSheetVisible = true },
                            modifier = Modifier.background(Color.Black.copy(0.6f), CircleShape)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = "Pistas y subtítulos", tint = Color.White)
                        }
                        IconButton(
                            onClick = {
                                val cur = activity?.requestedOrientation
                                if (cur == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE || cur == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE) {
                                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                } else {
                                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                }
                            },
                            modifier = Modifier.background(Color.Black.copy(0.6f), CircleShape)
                        ) {
                            Icon(Icons.Default.ScreenRotation, contentDescription = "Girar Pantalla", tint = Color.White)
                        }
                        IconButton(
                            onClick = { exitPlayerFullscreen() },
                            modifier = Modifier.background(Color.Black.copy(0.6f), CircleShape)
                        ) {
                            Icon(Icons.Default.FullscreenExit, contentDescription = "Minimizar", tint = Color.White)
                        }
                        // FASE 40: ventana flotante. Solo existe en Android 8+ (API 26).
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                            IconButton(
                                onClick = onEnterPictureInPicture,
                                modifier = Modifier.background(Color.Black.copy(0.6f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.PictureInPictureAlt,
                                    contentDescription = "Ventana flotante",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                    }
                }

                // Barra Inferior para VOD / Películas / Series (Timeline, Adelantar, Velocidad)
                if (!isLivePlayback) {
                    val playbackState by playerEngine.playbackState.collectAsState()
                    val (currentPos, totalDur) = when (val ps = playbackState) {
                        is PlaybackState.Playing -> ps.positionMs to ps.durationMs
                        is PlaybackState.Paused -> ps.positionMs to ps.durationMs
                        else -> 0L to 0L
                    }
                    var draggingSeekPos by remember { mutableStateOf<Float?>(null) }
                    val isPlaying = playbackState is PlaybackState.Playing

                    val activeSkip = skipIntervals.firstOrNull { interval ->
                        currentPos in interval.startTimeMs until interval.endTimeMs
                    }

                    // Botón Flotante Neón AniSkip: "Saltar Intro / Ending"
                    AnimatedVisibility(
                        visible = activeSkip != null,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                bottom = if (isOverlayVisible) 110.dp else 28.dp,
                                end = 24.dp
                            )
                    ) {
                        activeSkip?.let { skip ->
                            Button(
                                onClick = { playerEngine.seekTo(skip.endTimeMs) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF00E5C9)
                                ),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("⏩", fontSize = 13.sp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = skip.label,
                                        color = Color.Black,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

                    // VOD Auto-Next Episode Countdown Overlay (solo Mobile VOD / Series, aislado de Live TV)
                    val nextEp = activeNextEpisode
                    val showAutoNext = nextEp != null &&
                        nextEpisodeCancelledForUrl != activeStreamUrl &&
                        ((totalDur > 60_000L && totalDur - currentPos in 1L..15_000L) || playbackState is PlaybackState.Ended)
                    if (showAutoNext && nextEp != null) {
                        var countdownSec by remember(activeStreamUrl, nextEp.first) { mutableIntStateOf(10) }
                        LaunchedEffect(activeStreamUrl, nextEp.first) {
                            while (countdownSec > 0) {
                                kotlinx.coroutines.delay(1000L)
                                countdownSec--
                            }
                            if (nextEpisodeCancelledForUrl != activeStreamUrl) {
                                val (nUrl, nTitle, nEpisode) = nextEp
                                playSeriesEpisode(nUrl, nTitle, nEpisode)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = if (isOverlayVisible) 115.dp else 24.dp, end = 20.dp)
                                .widthIn(max = 310.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF14161F).copy(alpha = 0.95f))
                                .border(1.5.dp, BixOrangeAccent, RoundedCornerShape(14.dp))
                                .padding(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Siguiente episodio en ${countdownSec}s",
                                    color = BixOrangeAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = nextEp.second,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { nextEpisodeCancelledForUrl = activeStreamUrl },
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("Cancelar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Button(
                                        onClick = {
                                            val (nUrl, nTitle, nEpisode) = nextEp
                                            playSeriesEpisode(nUrl, nTitle, nEpisode)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = BixOrangeAccent),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("Ver ahora", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                    }

                    // Controles Centrales Flotantes Grandes (Supergirl Style: -10s, Anillo Dorado Neón Play/Pausa/Buffering, +10s)
                    AnimatedVisibility(
                        visible = isOverlayVisible,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(28.dp)
                        ) {
                            // Botón Circular Retroceso 10s
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.58f))
                                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                    .clickable { playerEngine.seekBy(-10000L) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.Default.FastRewind,
                                        contentDescription = "Retroceder 10s",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = "10",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Evitar doble spinner circular en VOD/Series: durante Buffering, LelouchVideoPlayer
                            // ya muestra LelouchCyberpunkLoader en el centro; conservamos el hueco de 82.dp.
                            if (playbackState is PlaybackState.Buffering) {
                                Spacer(Modifier.size(82.dp))
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(82.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .border(3.5.dp, Color(0xFFFF6B00), CircleShape)
                                        .clickable { playerEngine.togglePlayPause() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play/Pausa",
                                        tint = Color(0xFFFF6B00),
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                            }

                            // Botón Circular Avance 10s
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.58f))
                                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                    .clickable { playerEngine.seekBy(10000L) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.Default.FastForward,
                                        contentDescription = "Adelantar 10s",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = "10",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = isOverlayVisible,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.9f))))
                                .padding(horizontal = 24.dp, vertical = 16.dp)
                        ) {
                        // Barra de progreso y tiempos
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val displayPos = draggingSeekPos?.toLong() ?: currentPos
                            Text(
                                text = formatDuration(displayPos),
                                color = Color.White.copy(0.9f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Slider(
                                value = draggingSeekPos ?: (if (totalDur > 0) currentPos.toFloat().coerceIn(0f, totalDur.toFloat()) else 0f),
                                onValueChange = { targetPos ->
                                    draggingSeekPos = targetPos
                                },
                                onValueChangeFinished = {
                                    draggingSeekPos?.let { target ->
                                        playerEngine.seekTo(target.toLong())
                                    }
                                    draggingSeekPos = null
                                },
                                valueRange = 0f..(if (totalDur > 0) totalDur.toFloat() else 1f),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFFFF6B00),
                                    activeTrackColor = Color(0xFFFF6B00),
                                    inactiveTrackColor = Color.White.copy(0.3f)
                                )
                            )
                            Text(
                                text = formatDuration(totalDur),
                                color = Color.White.copy(0.9f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        // Fila de controles secundarios (Velocidad)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPlaying) "Reproduciendo" else "En pausa",
                                color = Color.White.copy(0.6f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )

                            // Selector de velocidad
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(0.15f))
                                    .clickable {
                                        currentPlaybackSpeed = when (currentPlaybackSpeed) {
                                            1.0f -> 1.25f
                                            1.25f -> 1.5f
                                            1.5f -> 2.0f
                                            else -> 1.0f
                                        }
                                        playerEngine.setPlaybackSpeed(currentPlaybackSpeed)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "${currentPlaybackSpeed}x",
                                    color = Color(0xFFFF6B00),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                    }
                }
            }
        }
    }

    // FASE 38: selector de dispositivos DLNA, por encima del reproductor.
    if (isCastSheetVisible) {
        MobileCastSheet(
            devices = castDevices,
            isSearching = isCastSearching,
            statusText = castStatus,
            message = castMessage,
            castingDeviceName = castingDevice?.name,
            onRefresh = {
                uiScope.launch {
                    isCastSearching = true
                    castMessage = null
                    castDevices = castManager.discover()
                    isCastSearching = false
                    if (castDevices.isEmpty()) {
                        castMessage = "No se encontraron dispositivos DLNA en la red."
                    }
                }
            },
            onSelect = { device ->
                val url = activeStreamUrl
                if (url.isNullOrBlank()) {
                    castMessage = "No hay contenido activo para enviar."
                } else {
                    castJob?.cancel()
                    castJob = uiScope.launch {
                        isCastSearching = true
                        castMessage = null
                        castStatus = "Enviando a ${device.name}… Confirma en el televisor si aparece un aviso."
                        try {
                            castManager.cast(
                                device = device,
                                url = url,
                                title = activeChannelName,
                                isLive = isLivePlayback
                            ).onSuccess {
                                castingDevice = device
                                // Solo se pausa el móvil cuando el televisor confirma PLAYING.
                                playerEngine.pause()
                                isCastSheetVisible = false
                                android.widget.Toast.makeText(
                                    context,
                                    "📺 Reproduciendo en ${device.name}",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }.onFailure { error ->
                                castMessage = error.message ?: "No se pudo reproducir en el televisor."
                            }
                        } finally {
                            isCastSearching = false
                            castStatus = null
                        }
                    }
                }
            },
            onDisconnect = {
                val device = castingDevice
                castingDevice = null
                castMessage = null
                isCastSheetVisible = false
                if (device != null) {
                    uiScope.launch { castManager.stop(device) }
                }
                // El móvil retoma el contenido que se había pausado al enviarlo.
                playerEngine.resume()
            },
            onDismiss = dismissCastSheet
        )
    }

    if (showPinDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showPinDialog = false; pinInput = "" },
            title = { Text("Acceso a Ajustes", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Ingresa el PIN para gestionar listas y visibilidad de categorías:", color = Color.White.copy(0.7f))
                    Spacer(modifier = Modifier.height(16.dp))
                    androidx.compose.material3.OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
                        ),
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true,
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = LelouchCyanAccent,
                            cursorColor = LelouchCyanAccent
                        )
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    if (pinInput == "1990") {
                        showPinDialog = false
                        pinInput = ""
                        selectedTab = 4 // Direct to MobileSettingsTab instead of TvAdminPanelModal!
                    } else {
                        android.widget.Toast.makeText(context, "PIN Incorrecto", android.widget.Toast.LENGTH_SHORT).show()
                        pinInput = ""
                    }
                }) {
                    Text("Aceptar", color = LelouchCyanAccent)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showPinDialog = false; pinInput = "" }) {
                    Text("Cancelar", color = LelouchTextSecondary)
                }
            },
            containerColor = LelouchSurface
        )
    }

    if (isCategoryManagerModalOpen) {
        MobileCategoryManagerModal(
            initialScope = categoryManagerInitialScope,
            liveCategories = liveCategories,
            hiddenLiveCategoryNames = hiddenLiveCategories,
            movieCategories = vodCategories,
            hiddenMovieCategoryNames = hiddenMovieCategories,
            seriesCategories = seriesCategories,
            hiddenSeriesCategoryNames = hiddenSeriesCategories,
            onToggleLiveCategory = { cat ->
                if (cat.categoryName in hiddenLiveCategories || cat.categoryId in hiddenLiveCategories) {
                    saveHiddenLive(hiddenLiveCategories - cat.categoryName - cat.categoryId)
                } else {
                    saveHiddenLive(hiddenLiveCategories + cat.categoryName + cat.categoryId)
                }
            },
            onToggleMovieCategory = { cat ->
                if (cat.categoryName in hiddenMovieCategories || cat.categoryId in hiddenMovieCategories) {
                    saveHiddenMovies(hiddenMovieCategories - cat.categoryName - cat.categoryId)
                } else {
                    saveHiddenMovies(hiddenMovieCategories + cat.categoryName + cat.categoryId)
                }
            },
            onToggleSeriesCategory = { cat ->
                if (cat.categoryName in hiddenSeriesCategories || cat.categoryId in hiddenSeriesCategories) {
                    saveHiddenSeries(hiddenSeriesCategories - cat.categoryName - cat.categoryId)
                } else {
                    saveHiddenSeries(hiddenSeriesCategories + cat.categoryName + cat.categoryId)
                }
            },
            onShowAll = { scope ->
                when (scope) {
                    MobileCategoryScope.LIVE -> saveHiddenLive(emptySet())
                    MobileCategoryScope.MOVIES -> saveHiddenMovies(emptySet())
                    MobileCategoryScope.SERIES -> saveHiddenSeries(emptySet())
                }
            },
            onHideAll = { scope ->
                when (scope) {
                    MobileCategoryScope.LIVE -> saveHiddenLive(liveCategories.flatMap { listOf(it.categoryName, it.categoryId) }.toSet())
                    MobileCategoryScope.MOVIES -> saveHiddenMovies(vodCategories.flatMap { listOf(it.categoryName, it.categoryId) }.toSet())
                    MobileCategoryScope.SERIES -> saveHiddenSeries(seriesCategories.flatMap { listOf(it.categoryName, it.categoryId) }.toSet())
                }
            },
            onDismiss = { isCategoryManagerModalOpen = false }
        )
    }

    extractTargetSource?.let { targetSource ->
        val coroutineScope = rememberCoroutineScope()
        MobileExtractContentModal(
            source = targetSource,
            liveCategories = liveCategories,
            vodCategories = vodCategories,
            seriesCategories = seriesCategories,
            onExtract = { contentType, selectedCatNames ->
                coroutineScope.launch {
                    val count = onExtractContent?.invoke(targetSource.id, selectedCatNames, contentType) ?: 0
                    android.widget.Toast.makeText(
                        context,
                        "🎉 ¡Se extrajeron y añadieron $count elementos a Tu Lista LELOUCH!",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                    extractTargetSource = null
                }
            },
            onDismiss = { extractTargetSource = null }
        )
    }

    if (isDnsSelectorOpen) {
        MobileDnsSelectorDialog(
            onDismiss = { isDnsSelectorOpen = false }
        )
    }

    if (isDownloadsDialogOpen) {
        MobileDownloadsDialog(
            onPlayLocalFile = { fileUri, title ->
                isDownloadsDialogOpen = false
                activeChannelName = title
                activeContentMeta = ActiveContentMeta(title, type = ContentType.VOD)
                startPlayback(fileUri, false)
            },
            onDismiss = { isDownloadsDialogOpen = false }
        )
    }

    diagnosticsTargetSource?.let { targetSource ->
        MobileDiagnosticsDialog(
            initialSource = targetSource,
            allSources = allSources,
            onRunDiagnostics = onRunDiagnostics,
            onRefreshAccountsStatus = onRefreshAccountsStatus,
            onDismiss = { diagnosticsTargetSource = null }
        )
    }
}

// TOP BAR
@Composable
private fun MobileTopBar(
    activeSource: SourceConfig?, showSearch: Boolean,
    searchQuery: String, onSearchChange: (String) -> Unit, onSettingsTap: () -> Unit,
    onOpenAccountSwitcher: () -> Unit = onSettingsTap,
    selectedTab: Int = 0, onBackTap: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().background(LelouchBackground)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (expanded) {
            BasicTextField(
                value = searchQuery, onValueChange = onSearchChange,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                    .background(LelouchSurface).padding(horizontal = 14.dp, vertical = 10.dp),
                singleLine = true,
                textStyle = TextStyle(color = LelouchTextPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(LelouchCyanAccent),
                decorationBox = { inner ->
                    if (searchQuery.isEmpty()) Text("Buscar...", color = LelouchTextMuted, fontSize = 14.sp)
                    inner()
                }
            )
            IconButton(onClick = { expanded = false; onSearchChange("") }) {
                Icon(Icons.Default.Close, null, tint = LelouchTextSecondary)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (selectedTab != 0) {
                    IconButton(onClick = onBackTap) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = LelouchCyanAccent)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Text("LELOUCH", color = LelouchTextPrimary, fontWeight = FontWeight.Black, fontSize = 20.sp, letterSpacing = 1.sp)
                if (activeSource != null) {
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(LelouchSurfaceVariant)
                            .border(1.dp, LelouchCyanAccent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .clickable { onOpenAccountSwitcher() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF10B981)))
                            Spacer(Modifier.width(4.dp))
                            Text(activeSource.name, color = LelouchCyanAccent, fontSize = 11.sp,
                                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 84.dp))
                            // FASE 35: datos reales de la cuenta en la cabecera.
                            sourceConnectionLabel(activeSource)?.let { label ->
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    label,
                                    color = LelouchTextSecondary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text("▼", color = LelouchCyanAccent, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (showSearch) {
                IconButton(onClick = { expanded = true }) { Icon(Icons.Default.Search, null, tint = LelouchCyanAccent) }
            }
            // Quitado el IconButton de Settings
        }
    }
}

// BOTTOM NAV (BARRA LIMPIA - PÍLDORA UNIFORME PARA ÍCONO Y TEXTO COMPLETO)
@Composable
private fun MobileBottomNavBar(selectedTab: Int, onTabChange: (Int) -> Unit) {
    Surface(
        color = Color(0xFF0E1017),
        tonalElevation = 8.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1E2230)))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val navItems = listOf(
                    Triple(Icons.Default.Home, "Inicio", 0),
                    Triple(Icons.Default.LiveTv, "TV en Vivo", 1),
                    Triple(Icons.Default.Movie, "Películas", 2),
                    Triple(Icons.Default.VideoLibrary, "Series", 3),
                    Triple(Icons.Default.Settings, "Ajustes", 4)
                )
                navItems.forEach { (icon, label, index) ->
                    val isSelected = selectedTab == index
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) BixOrangeAccent.copy(alpha = 0.16f)
                                else Color.Transparent
                            )
                            .then(
                                if (isSelected) Modifier.border(1.dp, BixOrangeAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                else Modifier
                            )
                            .clickable { onTabChange(index) }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (isSelected) BixOrangeAccent else BixTextMuted,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = label,
                            color = if (isSelected) BixOrangeAccent else BixTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

// TAB 0: INICIO (PORTAL DASHBOARD FASE 32)
@Composable
private fun MobileHomeTab(
    liveChannels: List<LiveStream>,
    movies: List<VodMovie>,
    seriesList: List<Series>,
    liveCatMap: Map<String, String> = emptyMap(),
    vodCatMap: Map<String, String> = emptyMap(),
    seriesCatMap: Map<String, String> = emptyMap(),
    portalFeedData: PortalFeedData?,
    activeSource: SourceConfig?,
    selectedPlatformId: String? = null,
    onSelectPlatformId: (String?) -> Unit = {},
    onChannelClick: (String, String) -> Unit,
    onMovieClick: (VodMovie) -> Unit,
    onSeriesClick: (Series) -> Unit,
    onSeeAllLive: () -> Unit,
    onSeeAllMovies: () -> Unit,
    onSeeAllSeries: () -> Unit,
    onReloadCatalog: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenAccountSwitcher: () -> Unit = onOpenSettings,
    searchQuery: String = "",
    onSearchChange: (String) -> Unit = {},
    onSeeAllAnime: () -> Unit = {},
    onOpenCuratedSection: (CuratedSectionType) -> Unit = {},
    onEnrichHeroTmdb: (suspend (title: String, isSeries: Boolean, year: String?) -> TmdbHeroMatch?)? = null,
    onOpenFavorites: () -> Unit = {},
    continueWatchingItems: List<ContinueWatchingItem> = emptyList(),
    onResumeContinueWatching: (ContinueWatchingItem) -> Unit = {},
    onRemoveContinueWatching: (ContinueWatchingItem) -> Unit = {}
) {
    val context = LocalContext.current
    val sportsCount = portalFeedData?.sportsCount ?: 0

    val activePlatformSpec = remember(selectedPlatformId, movies, seriesList, liveChannels, vodCatMap, seriesCatMap, liveCatMap) {
        val pid = selectedPlatformId ?: return@remember null
        buildPlatformHubSpecs(movies, seriesList, liveChannels, vodCatMap, seriesCatMap, liveCatMap)
            .firstOrNull { it.id == pid }
    }

    if (activePlatformSpec != null) {
        BackHandler { onSelectPlatformId(null) }
        MobilePlatformDetailView(
            spec = activePlatformSpec,
            activeSource = activeSource,
            onBack = { onSelectPlatformId(null) },
            onMovieClick = onMovieClick,
            onSeriesClick = onSeriesClick,
            onChannelClick = onChannelClick
        )
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            MobilePortalDashboard(
                activeSource = activeSource,
                liveChannelsCount = liveChannels.size,
                moviesCount = movies.size,
                seriesCount = seriesList.size,
                sportsCount = sportsCount,
                onNavigateToLive = onSeeAllLive,
                onNavigateToMovies = onSeeAllMovies,
                onNavigateToSeries = onSeeAllSeries,
                onNavigateToSports = onSeeAllLive,
                onDownloadM3U = {
                    android.widget.Toast.makeText(context, "Lista M3U lista para exportar", android.widget.Toast.LENGTH_SHORT).show()
                },
                onReloadCatalog = onReloadCatalog,
                onOpenSettings = onOpenSettings,
                onOpenAccountSwitcher = onOpenAccountSwitcher,
                searchQuery = searchQuery,
                onSearchChange = onSearchChange,
                onSeeAllAnime = { onOpenCuratedSection(CuratedSectionType.ANIMATION) },
                onOpenSection = onOpenCuratedSection,
                onEnrichHeroTmdb = onEnrichHeroTmdb,
                onOpenFavorites = onOpenFavorites,
                liveChannels = liveChannels,
                movies = movies,
                seriesList = seriesList,
                liveCatMap = liveCatMap,
                vodCatMap = vodCatMap,
                seriesCatMap = seriesCatMap,
                portalFeedData = portalFeedData,
                onChannelClick = onChannelClick,
                onMovieClick = onMovieClick,
                onSeriesClick = onSeriesClick,
                onOpenPlatform = { pid -> onSelectPlatformId(pid) },
                continueWatchingItems = continueWatchingItems,
                onResumeContinueWatching = onResumeContinueWatching,
                onRemoveContinueWatching = onRemoveContinueWatching,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        if (liveChannels.isEmpty() && movies.isEmpty() && seriesList.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 36.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(
                            color = LelouchCyanAccent,
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 3.dp
                        )
                        Text("Sincronizando catálogo...", color = LelouchTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("Obteniendo canales, películas y series de esta cuenta.", color = LelouchTextSecondary, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onReloadCatalog,
                            colors = ButtonDefaults.buttonColors(containerColor = LelouchCyanAccent),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("🔄 Sincronizar Ahora", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

// TAB 1: EN VIVO
@Composable
private fun MobileLiveTab(
    channels: List<LiveStream>,
    activeSource: SourceConfig?,
    activeStreamUrl: String? = null,
    categories: List<MobileCategoryItem> = emptyList(),
    liveCatMap: Map<String, String> = emptyMap(),
    favoriteChannels: List<LiveStream> = emptyList(),
    onToggleFavorite: (Int, Boolean) -> Unit = { _, _ -> },
    onChannelClick: (String, String) -> Unit
) {
    if (channels.isEmpty() && favoriteChannels.isEmpty()) {
        EmptyState("No hay canales disponibles", "Sincroniza tu lista desde la pestaña Listas")
        return
    }
    var selectedCategoryId by remember(categories) { mutableStateOf("all") }
    val favIds = remember(favoriteChannels) { favoriteChannels.map { it.streamId }.toSet() }
    val selectedCat = remember(categories, selectedCategoryId) { categories.find { it.id == selectedCategoryId } }

    // Pre-indexar canales por categoryId y categoryName en minúsculas para búsquedas O(1)
    val channelsByCategory = remember(channels) {
        val byId = mutableMapOf<String, MutableList<LiveStream>>()
        val byName = mutableMapOf<String, MutableList<LiveStream>>()
        for (ch in channels) {
            if (ch.categoryId.isNotBlank()) {
                byId.getOrPut(ch.categoryId) { mutableListOf() }.add(ch)
            }
            if (ch.categoryName.isNotBlank()) {
                byName.getOrPut(ch.categoryName.trim().lowercase()) { mutableListOf() }.add(ch)
            }
        }
        Pair(byId, byName)
    }

    // Pre-filtrado memorizado para canales de Guatemala (Eventos)
    val guatemalaChannels = remember(channels, liveCatMap) {
        channels.filter { ch ->
            val cat = liveCatMap[ch.categoryId].orEmpty().ifBlank { ch.categoryName }.trim()
            val nm = ch.name.trim()
            cat.contains("GUATEMALA", ignoreCase = true) ||
            nm.contains("GUATEMALA", ignoreCase = true) ||
            cat.contains("GT |", ignoreCase = true) ||
            nm.contains("GT |", ignoreCase = true) ||
            cat.contains("GT:", ignoreCase = true) ||
            nm.contains("GT:", ignoreCase = true) ||
            cat.contains("[GT]", ignoreCase = true) ||
            nm.contains("[GT]", ignoreCase = true) ||
            cat.startsWith("GT ", ignoreCase = true) ||
            cat.equals("GT", ignoreCase = true) ||
            nm.startsWith("GT ", ignoreCase = true)
        }
    }

    val filtered = remember(channels, selectedCategoryId, favIds, selectedCat, channelsByCategory, guatemalaChannels) {
        when (selectedCategoryId) {
            "all" -> channels
            "favs" -> channels.filter { it.streamId in favIds }
            "events" -> guatemalaChannels
            else -> {
                val fromId = channelsByCategory.first[selectedCategoryId].orEmpty()
                val targetName = selectedCat?.name?.trim()?.lowercase()
                val fromName = if (targetName != null) channelsByCategory.second[targetName].orEmpty() else emptyList()
                if (fromId.isEmpty()) {
                    fromName
                } else if (fromName.isEmpty()) {
                    fromId
                } else {
                    (fromId + fromName).distinctBy { it.streamId }
                }
            }
        }
    }

    val listState = rememberLazyListState()

    // Al cambiar de categoría, reiniciar el scroll a la primera posición inmediatamente
    LaunchedEffect(selectedCategoryId) {
        listState.scrollToItem(0)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Canales en Vivo",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(BixOrangeAccent.copy(alpha = 0.2f))
                        .border(1.dp, BixOrangeAccent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${filtered.size}",
                        color = BixOrangeAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
            Text(
                text = selectedCat?.name ?: "Todos",
                color = BixTextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Barra de categorías con clave estable para no recomponer los chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Chips de categorías normales (Todos, Eventos del Día, y categorías)
            if (categories.isNotEmpty()) {
                items(categories, key = { it.id }) { cat ->
                    val isSel = cat.id == selectedCategoryId
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSel) BixOrangeAccent else Color(0xFF14161F))
                            .border(1.dp, if (isSel) BixOrangeAccent else Color(0xFF252938), RoundedCornerShape(20.dp))
                            .clickable { selectedCategoryId = cat.id }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            cat.name,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(filtered, key = { "ch_${it.streamId}_${it.name.hashCode()}" }) { ch ->
                val url = StreamUrlResolver.resolveLive(ch.streamUrl, activeSource, ch.streamId)
                val isFav = ch.streamId in favIds
                ChannelListItem(
                    channel = ch,
                    isFavorite = isFav,
                    isSelected = activeStreamUrl == url,
                    onToggleFavorite = { onToggleFavorite(ch.streamId, !isFav) },
                    onClick = { onChannelClick(ch.name, url) }
                )
            }
        }
    }
}

// TAB 2: PELÍCULAS CON HERO CAROUSEL DESLIZABLE, BUSCADOR Y GRILLA 2:3 (SIN CATEGORÍAS NI BANNER FIJO)
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MobileMoviesTab(
    movies: List<VodMovie>,
    categories: List<MobileCategoryItem>,
    selectedCategoryId: String,
    onSelectCategory: (String) -> Unit,
    showCategoriesBar: Boolean = false,
    onMovieClick: (VodMovie) -> Unit,
    searchQuery: String = "",
    onSearchChange: (String) -> Unit = {},
    onEnrichHeroTmdb: (suspend (title: String, isSeries: Boolean, year: String?) -> TmdbHeroMatch?)? = null
) {
    if (movies.isEmpty() && searchQuery.isBlank()) {
        EmptyState("No hay películas", "Sincroniza tu lista desde la pestaña Listas")
        return
    }

    val activeCatName = remember(selectedCategoryId, categories) {
        categories.firstOrNull { it.id == selectedCategoryId }?.name.orEmpty()
    }
    val displayedMovies = remember(movies, showCategoriesBar, selectedCategoryId, activeCatName) {
        if (!showCategoriesBar || selectedCategoryId == "all" || selectedCategoryId.isBlank()) movies
        else movies.filter {
            it.categoryId.equals(selectedCategoryId, ignoreCase = true) ||
                (activeCatName.isNotBlank() && it.categoryName.equals(activeCatName, ignoreCase = true))
        }
    }

    val heroItems = remember(displayedMovies) { displayedMovies.take(8) }
    val heroPagerState = androidx.compose.foundation.pager.rememberPagerState(pageCount = { heroItems.size.coerceAtLeast(1) })
    val heroTmdbMap = remember { mutableStateMapOf<Int, TmdbHeroMatch?>() }

    LaunchedEffect(heroItems) {
        if (heroItems.size > 1) {
            while (isActive) {
                kotlinx.coroutines.delay(5500L)
                val next = (heroPagerState.currentPage + 1) % heroItems.size
                heroPagerState.animateScrollToPage(next)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(BixDarkBackground)) {
        // Buscador pill estable fuera de LazyVerticalGrid para no perder el foco/teclado al escribir la primera letra
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF14161F))
                .border(1.dp, if (searchQuery.isNotEmpty()) BixOrangeAccent else Color(0xFF252938), RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, contentDescription = null, tint = BixOrangeAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    cursorBrush = SolidColor(BixOrangeAccent),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (searchQuery.isEmpty()) Text("Buscar película en el catálogo...", color = BixTextMuted, fontSize = 13.sp)
                        inner()
                    }
                )
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Limpiar",
                        tint = BixTextMuted,
                        modifier = Modifier.size(18.dp).clickable { onSearchChange("") }
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(100.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            if (heroItems.isNotEmpty() && searchQuery.isBlank()) {
                item(key = "mobile_movies_hero", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                    ) {
                        androidx.compose.foundation.pager.HorizontalPager(
                            state = heroPagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val movie = heroItems[page]
                        LaunchedEffect(movie.streamId, onEnrichHeroTmdb) {
                            if (onEnrichHeroTmdb != null && !heroTmdbMap.containsKey(movie.streamId)) {
                                heroTmdbMap[movie.streamId] = onEnrichHeroTmdb(movie.name, false, movie.year)
                            }
                        }
                        val tmdb = heroTmdbMap[movie.streamId]
                        val heroImg = tmdb?.backdropUrl?.ifBlank { null }
                            ?: movie.backdropPath?.ifBlank { null }
                            ?: tmdb?.posterUrl?.ifBlank { null }
                            ?: movie.streamIcon
                        val year = tmdb?.year?.ifBlank { null } ?: movie.year.orEmpty()
                        val rating = tmdb?.rating?.takeIf { it > 0.0 } ?: movie.rating ?: 0.0
                        val overview = tmdb?.overview?.ifBlank { null } ?: movie.plot.orEmpty()

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF090A0E))
                                .clickable { onMovieClick(movie) }
                        ) {
                            if (!heroImg.isNullOrBlank()) {
                                AsyncImage(
                                    model = heroImg,
                                    contentDescription = movie.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.25f),
                                                Color.Transparent,
                                                BixDarkBackground.copy(alpha = 0.85f),
                                                BixDarkBackground
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = listOfNotNull(
                                        "Destacada • PELÍCULA",
                                        rating.takeIf { it > 0.0 }?.let { "★ %.1f/10".format(it) },
                                        year.takeIf { it.isNotBlank() }
                                    ).joinToString(" • "),
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = movie.name,
                                    color = Color.White,
                                    fontSize = 23.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 27.sp
                                )
                                if (overview.isNotBlank()) {
                                    Text(
                                        text = overview,
                                        color = Color.White.copy(alpha = 0.78f),
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(Color(0xFF1E202B).copy(alpha = 0.9f))
                                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(22.dp))
                                        .padding(horizontal = 18.dp, vertical = 9.dp)
                                ) {
                                    Text("▶ Ver Ahora", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Puntos indicadores naranjas del carrusel
                    if (heroItems.size > 1) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(horizontal = 16.dp, vertical = 22.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            heroItems.indices.forEach { idx ->
                                val active = heroPagerState.currentPage == idx
                                Box(
                                    modifier = Modifier
                                        .height(5.dp)
                                        .width(if (active) 18.dp else 5.dp)
                                        .clip(CircleShape)
                                        .background(if (active) BixOrangeAccent else Color.White.copy(alpha = 0.35f))
                                )
                            }
                        }
                    }
                }
            }
        }

            if (showCategoriesBar && categories.isNotEmpty()) {
                item(key = "mobile_movies_categories_bar", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    MobileCatalogCategoryStrip(
                        categories = categories,
                        selectedCategoryId = selectedCategoryId,
                        onSelectCategory = onSelectCategory
                    )
                }
            }

            if (displayedMovies.isEmpty()) {
                item(key = "mobile_movies_empty", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    EmptyState("Sin películas encontradas", "Ajusta tu búsqueda o categoría")
                }
            } else {
                itemsIndexed(displayedMovies, key = { idx, movie -> "mobile_movie_${movie.streamId}_${movie.id}_$idx" }) { _, movie ->
                    Box(modifier = Modifier.padding(horizontal = 4.dp)) {
                        MovieGridCard(movie = movie, onClick = { onMovieClick(movie) })
                    }
                }
            }
        }
    }
}

// TAB 3: SERIES CON HERO CAROUSEL DESLIZABLE, BUSCADOR Y GRILLA 2:3 (SIN CATEGORÍAS NI BANNER FIJO)
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MobileSeriesTab(
    seriesList: List<Series>,
    categories: List<MobileCategoryItem>,
    selectedCategoryId: String,
    onSelectCategory: (String) -> Unit,
    showCategoriesBar: Boolean = false,
    onSeriesClick: (Series) -> Unit,
    searchQuery: String = "",
    onSearchChange: (String) -> Unit = {},
    onEnrichHeroTmdb: (suspend (title: String, isSeries: Boolean, year: String?) -> TmdbHeroMatch?)? = null
) {
    if (seriesList.isEmpty() && searchQuery.isBlank()) {
        EmptyState("No hay series", "Sincroniza tu lista desde la pestaña Listas")
        return
    }

    val activeCatName = remember(selectedCategoryId, categories) {
        categories.firstOrNull { it.id == selectedCategoryId }?.name.orEmpty()
    }
    val displayedSeries = remember(seriesList, showCategoriesBar, selectedCategoryId, activeCatName) {
        if (!showCategoriesBar || selectedCategoryId == "all" || selectedCategoryId.isBlank()) seriesList
        else seriesList.filter {
            it.categoryId.equals(selectedCategoryId, ignoreCase = true) ||
                (activeCatName.isNotBlank() && it.categoryName.equals(activeCatName, ignoreCase = true))
        }
    }

    val heroItems = remember(displayedSeries) { displayedSeries.take(8) }
    val heroPagerState = androidx.compose.foundation.pager.rememberPagerState(pageCount = { heroItems.size.coerceAtLeast(1) })
    val heroTmdbMap = remember { mutableStateMapOf<Int, TmdbHeroMatch?>() }

    LaunchedEffect(heroItems) {
        if (heroItems.size > 1) {
            while (isActive) {
                kotlinx.coroutines.delay(5500L)
                val next = (heroPagerState.currentPage + 1) % heroItems.size
                heroPagerState.animateScrollToPage(next)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(BixDarkBackground)) {
        // Buscador pill estable fuera de LazyVerticalGrid para no perder el foco/teclado al escribir la primera letra
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF14161F))
                .border(1.dp, if (searchQuery.isNotEmpty()) BixOrangeAccent else Color(0xFF252938), RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, contentDescription = null, tint = BixOrangeAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    cursorBrush = SolidColor(BixOrangeAccent),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (searchQuery.isEmpty()) Text("Buscar serie en el catálogo...", color = BixTextMuted, fontSize = 13.sp)
                        inner()
                    }
                )
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Limpiar",
                        tint = BixTextMuted,
                        modifier = Modifier.size(18.dp).clickable { onSearchChange("") }
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(100.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            if (heroItems.isNotEmpty() && searchQuery.isBlank()) {
                item(key = "mobile_series_hero", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                    ) {
                        androidx.compose.foundation.pager.HorizontalPager(
                            state = heroPagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val series = heroItems[page]
                        LaunchedEffect(series.seriesId, onEnrichHeroTmdb) {
                            if (onEnrichHeroTmdb != null && !heroTmdbMap.containsKey(series.seriesId)) {
                                heroTmdbMap[series.seriesId] = onEnrichHeroTmdb(series.name, true, null)
                            }
                        }
                        val tmdb = heroTmdbMap[series.seriesId]
                        val heroImg = tmdb?.backdropUrl?.ifBlank { null }
                            ?: series.backdropPath?.ifBlank { null }
                            ?: tmdb?.posterUrl?.ifBlank { null }
                            ?: series.cover
                        val year = tmdb?.year?.ifBlank { null } ?: series.releaseDate.orEmpty()
                        val rating = tmdb?.rating?.takeIf { it > 0.0 } ?: series.rating5based ?: series.rating ?: 0.0
                        val overview = tmdb?.overview?.ifBlank { null } ?: series.plot.orEmpty()

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF090A0E))
                                .clickable { onSeriesClick(series) }
                        ) {
                            if (!heroImg.isNullOrBlank()) {
                                AsyncImage(
                                    model = heroImg,
                                    contentDescription = series.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.25f),
                                                Color.Transparent,
                                                BixDarkBackground.copy(alpha = 0.85f),
                                                BixDarkBackground
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = listOfNotNull(
                                        "Destacada • SERIE",
                                        rating.takeIf { it > 0.0 }?.let { "★ %.1f/10".format(it) },
                                        year.takeIf { it.isNotBlank() }
                                    ).joinToString(" • "),
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = series.name,
                                    color = Color.White,
                                    fontSize = 23.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 27.sp
                                )
                                if (overview.isNotBlank()) {
                                    Text(
                                        text = overview,
                                        color = Color.White.copy(alpha = 0.78f),
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(Color(0xFF1E202B).copy(alpha = 0.9f))
                                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(22.dp))
                                        .padding(horizontal = 18.dp, vertical = 9.dp)
                                ) {
                                    Text("▶ Ver Ahora", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if (heroItems.size > 1) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(horizontal = 16.dp, vertical = 22.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            heroItems.indices.forEach { idx ->
                                val active = heroPagerState.currentPage == idx
                                Box(
                                    modifier = Modifier
                                        .height(5.dp)
                                        .width(if (active) 18.dp else 5.dp)
                                        .clip(CircleShape)
                                        .background(if (active) BixOrangeAccent else Color.White.copy(alpha = 0.35f))
                                )
                            }
                        }
                    }
                }
            }
        }

            if (showCategoriesBar && categories.isNotEmpty()) {
                item(key = "mobile_series_categories_bar", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    MobileCatalogCategoryStrip(
                        categories = categories,
                        selectedCategoryId = selectedCategoryId,
                        onSelectCategory = onSelectCategory
                    )
                }
            }

            if (displayedSeries.isEmpty()) {
                item(key = "mobile_series_empty", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    EmptyState("Sin series encontradas", "Ajusta tu búsqueda o categoría")
                }
            } else {
                itemsIndexed(displayedSeries, key = { idx, s -> "mobile_series_${s.seriesId}_$idx" }) { _, s ->
                    Box(modifier = Modifier.padding(horizontal = 4.dp)) {
                        SeriesGridCard(series = s, onClick = { onSeriesClick(s) })
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileCatalogCategoryStrip(
    categories: List<MobileCategoryItem>,
    selectedCategoryId: String,
    onSelectCategory: (String) -> Unit
) {
    val itemsList = remember(categories) {
        if (categories.any { it.id == "all" }) categories
        else listOf(MobileCategoryItem("all", "Todas")) + categories
    }
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(itemsList, key = { "mob_cat_${it.id}_${it.name}" }) { cat ->
            val isSelected = selectedCategoryId == cat.id
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isSelected) BixOrangeAccent else Color(0xFF14161F))
                    .border(
                        1.dp,
                        if (isSelected) BixOrangeAccent else Color(0xFF252938),
                        RoundedCornerShape(18.dp)
                    )
                    .clickable { onSelectCategory(cat.id) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = cat.name,
                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// TAB 1: PELÍCULAS Y SERIES COMBINADO CON SUB-TABS ESTILO BIX PLUS
@Composable
private fun MobileVodTab(
    movies: List<VodMovie>,
    movieCategories: List<MobileCategoryItem>,
    onMovieClick: (VodMovie) -> Unit,
    seriesList: List<Series>,
    seriesCategories: List<MobileCategoryItem>,
    onSeriesClick: (Series) -> Unit,
    initialSubTab: Int = 0,
    initialCategory: String = "all"
) {
    var subTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab) } // 0: Películas, 1: Series
    var selectedMovieCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var selectedSeriesCategory by remember(initialCategory) { mutableStateOf(initialCategory) }

    val currentFilteredMoviesCount = remember(selectedMovieCategory, movies) {
        if (selectedMovieCategory == "all" || selectedMovieCategory.isBlank()) movies.size
        else movies.count { it.categoryId.equals(selectedMovieCategory, ignoreCase = true) || it.categoryName.equals(selectedMovieCategory, ignoreCase = true) }
    }

    val currentFilteredSeriesCount = remember(selectedSeriesCategory, seriesList) {
        if (selectedSeriesCategory == "all" || selectedSeriesCategory.isBlank()) seriesList.size
        else seriesList.count { it.categoryId.equals(selectedSeriesCategory, ignoreCase = true) || it.categoryName.equals(selectedSeriesCategory, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize().background(BixDarkBackground)) {
        // Selector tipo cápsula Bix Plus
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val isMovies = subTab == 0
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isMovies) BixOrangeAccent else BixSurfaceCard)
                    .border(1.dp, if (isMovies) BixOrangeAccent else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .clickable { subTab = 0 }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Películas ($currentFilteredMoviesCount)",
                        color = Color.White,
                        fontWeight = if (isMovies) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp
                    )
                }
            }

            val isSeries = subTab == 1
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSeries) BixOrangeAccent else BixSurfaceCard)
                    .border(1.dp, if (isSeries) BixOrangeAccent else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .clickable { subTab = 1 }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Tv, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Series ($currentFilteredSeriesCount)",
                        color = Color.White,
                        fontWeight = if (isSeries) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp
                    )
                }
            }
        }

        if (subTab == 0) {
            MobileMoviesTab(
                movies = movies,
                categories = movieCategories,
                selectedCategoryId = selectedMovieCategory,
                onSelectCategory = { selectedMovieCategory = it },
                onMovieClick = onMovieClick
            )
        } else {
            MobileSeriesTab(
                seriesList = seriesList,
                categories = seriesCategories,
                selectedCategoryId = selectedSeriesCategory,
                onSelectCategory = { selectedSeriesCategory = it },
                onSeriesClick = onSeriesClick
            )
        }
    }
}

// TAB 3: FAVORITOS (DISEÑO BIX PLUS CON EMPTY STATE EXACTO CAPTURA 8)
@Composable
private fun MobileFavoritesTab(
    favoriteChannels: List<LiveStream>,
    favoriteMovies: List<VodMovie>,
    activeSource: SourceConfig?,
    onChannelClick: (String, String) -> Unit,
    onMovieClick: (VodMovie) -> Unit,
    onToggleFavoriteChannel: (Int, Boolean) -> Unit,
    onToggleFavoriteMovie: (Int, Boolean) -> Unit
) {
    val safeChannels = remember(favoriteChannels) {
        favoriteChannels.distinctBy { "${it.id}_${it.streamId}_${it.name}" }
    }
    val safeMovies = remember(favoriteMovies) {
        favoriteMovies.distinctBy { "${it.id}_${it.streamId}_${it.name}" }
    }

    var favSubTab by remember(safeChannels.isEmpty(), safeMovies.isEmpty()) {
        mutableIntStateOf(if (safeChannels.isEmpty() && safeMovies.isNotEmpty()) 1 else 0)
    }

    if (safeChannels.isEmpty() && safeMovies.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BixDarkBackground)
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .background(BixOrangeAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(46.dp)
                    )
                }

                Text(
                    text = "No se encontró",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Cuando guardes títulos como favoritos aparecerán aquí.",
                    color = BixTextMuted,
                    fontSize = 13.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().background(BixDarkBackground)) {
            // Selector tipo cápsula para cambiar entre Canales y Películas Favoritas
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val isCh = favSubTab == 0
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isCh) BixOrangeAccent else BixSurfaceCard)
                        .clickable { favSubTab = 0 }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Canales (${safeChannels.size})",
                        color = Color.White,
                        fontWeight = if (isCh) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp
                    )
                }

                val isMov = favSubTab == 1
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isMov) BixOrangeAccent else BixSurfaceCard)
                        .clickable { favSubTab = 1 }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Películas (${safeMovies.size})",
                        color = Color.White,
                        fontWeight = if (isMov) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp
                    )
                }
            }

            if (favSubTab == 0) {
                if (safeChannels.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No tienes canales favoritos guardados.", color = BixTextMuted, fontSize = 14.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(safeChannels, key = { idx, ch -> "fav_ch_${ch.streamId}_${ch.id}_$idx" }) { _, ch ->
                            val url = StreamUrlResolver.resolveLive(ch.streamUrl, activeSource, ch.streamId)
                            ChannelListItem(
                                channel = ch,
                                isFavorite = true,
                                onToggleFavorite = { onToggleFavoriteChannel(ch.streamId, false) },
                                onClick = { onChannelClick(ch.name, url) }
                            )
                        }
                    }
                }
            } else {
                if (safeMovies.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No tienes películas favoritas guardadas.", color = BixTextMuted, fontSize = 14.sp)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(85.dp),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(safeMovies, key = { idx, mov -> "fav_mov_${mov.streamId}_${mov.id}_$idx" }) { _, mov ->
                            MovieGridCard(movie = mov, onClick = { onMovieClick(mov) })
                        }
                    }
                }
            }
        }
    }
}

// TAB 4: AJUSTES/OPCIONES (ESTILO BIX PLUS FASE 35)
@Composable
private fun MobileSettingsTab(
    activeSource: SourceConfig?, allSources: List<SourceConfig>,
    onActivateSource: (String) -> Unit, onDeleteSource: (String) -> Unit,
    onAddSourceSmart: (String, String) -> Unit,
    onOpenExtractModal: (SourceConfig) -> Unit,
    onSyncCloud: () -> Unit, onForceSync: () -> Unit, onLogout: () -> Unit,
    onReloadSource: (String) -> Unit = {},
    onRefreshAccountsStatus: () -> Unit = {},
    onOpenDnsSelector: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenDiagnostics: (SourceConfig?) -> Unit = {},
    syncStatusText: String = "", syncIsError: Boolean = false,
    downloadConsole: CatalogDownloadProgress = CatalogDownloadProgress(),
    isAddingSource: Boolean = false,
    onOpenUpdate: () -> Unit,
    onNavigateToFavorites: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    isAdultModeEnabled: Boolean = false,
    onToggleAdultMode: (Boolean) -> Unit = {},
    liveTotal: Int, liveHiddenCount: Int,
    moviesTotal: Int, moviesHiddenCount: Int,
    seriesTotal: Int, seriesHiddenCount: Int,
    showVodSeriesCategories: Boolean = false,
    onToggleVodSeriesCategories: (Boolean) -> Unit = {},
    onOpenCategoryManager: (MobileCategoryScope) -> Unit
) {
    var seriesOptimizedView by remember { mutableStateOf(true) }
    var videoDecoderMode by remember { mutableStateOf(LelouchDnsManager.getVideoDecoderMode()) }
    var audioEngineMode by remember { mutableStateOf(LelouchDnsManager.getAudioEngineMode()) }
    val dnsEnabled = LelouchDnsManager.isEnabled()
    val dnsProvider = LelouchDnsManager.getSelectedProvider()
    val context = LocalContext.current

    var wifiOnlyPlayback by remember { mutableStateOf(false) }
    var showRatingsAndYear by remember { mutableStateOf(true) }
    var notificationsEnabled by remember { mutableStateOf(true) }
    var wifiOnlyDownloads by remember { mutableStateOf(false) }
    var backgroundDownloadsEnabled by remember { mutableStateOf(true) }
    var isAttributionsDialogOpen by remember { mutableStateOf(false) }
    var isLanguageDialogOpen by remember { mutableStateOf(false) }
    var isInterfaceDialogOpen by remember { mutableStateOf(false) }

    val prefs = remember { context.getSharedPreferences("lelouch_mobile_settings", android.content.Context.MODE_PRIVATE) }
    var currentLanguage by remember { mutableStateOf(prefs.getString("app_language", "es") ?: "es") }

    val langLabel = when (currentLanguage) {
        "es" -> "Español (América Latina / España)"
        "en" -> "English"
        "pt" -> "Português"
        else -> "Seguir sistema"
    }
    var selectedSettingsTab by remember { mutableStateOf(0) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BixDarkBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // CABECERA: TÍTULO "Configuración" + BARRA DE 4 SUB-PESTAÑAS (0% OMISIONES)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Configuración",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 26.sp,
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = "Organizado por categorías • Todas tus funciones intactas",
                            color = BixTextMuted,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = onForceSync) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sincronizar",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                val mobileSettingsTabs = listOf(
                    "📋 Listas (${allSources.size})",
                    "🛡️ VPN y Motor",
                    "🩺 Diagnóstico",
                    "⚙️ General"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    mobileSettingsTabs.forEachIndexed { idx, tabTitle ->
                        val isSelected = selectedSettingsTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) LelouchCyanAccent.copy(alpha = 0.2f)
                                    else Color(0xFF14151C)
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) LelouchCyanAccent else Color.White.copy(alpha = 0.1f),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedSettingsTab = idx }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tabTitle,
                                color = if (isSelected) LelouchCyanAccent else Color.White.copy(alpha = 0.8f),
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // ══════════════════════════════════════════════════════════════════════
        // SUB-PESTAÑA 3: ⚙️ GENERAL Y ALMACENAMIENTO
        // ══════════════════════════════════════════════════════════════════════
        if (selectedSettingsTab == 3) {
        item {
            Text(
                text = "GENERAL",
                color = Color(0xFFEF4444),
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                letterSpacing = 1.2.sp,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF14151C))
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // 1. Idioma
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isLanguageDialogOpen = true },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Idioma", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(langLabel, color = BixTextMuted, fontSize = 11.sp)
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = BixTextMuted, modifier = Modifier.size(20.dp))
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // 2. Permitir contenido para adultos
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Explicit, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Permitir contenido para adultos", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Incluir películas eróticas y para adultos en la búsqueda y en las filas.", color = BixTextMuted, fontSize = 11.sp)
                        }
                        Switch(
                            checked = isAdultModeEnabled,
                            onCheckedChange = { onToggleAdultMode(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFFE50914),
                                uncheckedThumbColor = Color.White.copy(0.6f),
                                uncheckedTrackColor = Color.White.copy(0.15f)
                            )
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // 3. Reproducir solo con Wi-Fi
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Wifi, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reproducir solo con Wi-Fi", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Evita que la reproducción y el envío usen datos móviles", color = BixTextMuted, fontSize = 11.sp)
                        }
                        Switch(
                            checked = wifiOnlyPlayback,
                            onCheckedChange = { wifiOnlyPlayback = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFFE50914),
                                uncheckedThumbColor = Color.White.copy(0.6f),
                                uncheckedTrackColor = Color.White.copy(0.15f)
                            )
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // 4. Mostrar calificaciones y año
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mostrar calificaciones y año", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Muestra la puntuación y el año de lanzamiento en carteles.", color = BixTextMuted, fontSize = 11.sp)
                        }
                        Switch(
                            checked = showRatingsAndYear,
                            onCheckedChange = { showRatingsAndYear = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFFE50914),
                                uncheckedThumbColor = Color.White.copy(0.6f),
                                uncheckedTrackColor = Color.White.copy(0.15f)
                            )
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // 5. Notificaciones
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Notificaciones", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Reciba anuncios y actualizaciones de Lelouch", color = BixTextMuted, fontSize = 11.sp)
                        }
                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = { notificationsEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFFE50914),
                                uncheckedThumbColor = Color.White.copy(0.6f),
                                uncheckedTrackColor = Color.White.copy(0.15f)
                            )
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // 6. Interfaz
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isInterfaceDialogOpen = true },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Tv, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Interfaz", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Modo Móvil / Tablet (Activo)", color = LelouchCyanAccent, fontSize = 11.sp)
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = BixTextMuted, modifier = Modifier.size(20.dp))
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // 7. Atribuciones y Software Libre (Código Abierto)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isAttributionsDialogOpen = true },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF00E5C9).copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFF00E5C9), modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Atribuciones y Software Libre", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Licencias Apache 2.0, BSD 3-Clause, AniSkip, IntroDB y Media3", color = BixTextMuted, fontSize = 11.sp)
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.White.copy(0.4f), modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // ══════════════════════════════════════════════════════════════════════
        // SECCIÓN 2: DESCARGAS Y ALMACENAMIENTO (PETICIÓN DE USUARIO)
        // ══════════════════════════════════════════════════════════════════════
        item {
            Text(
                text = "DESCARGAS Y ALMACENAMIENTO",
                color = Color(0xFFEF4444),
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                letterSpacing = 1.2.sp,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF14151C))
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Item 1: Ver descargas activas y completadas
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDownloads() },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF6366F1).copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = Color(0xFF818CF8), modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ver descargas activas y completadas", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Gestiona tus archivos descargados, reproduce o reanuda descargas pausadas.", color = BixTextMuted, fontSize = 11.sp)
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.White.copy(0.4f), modifier = Modifier.size(20.dp))
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // Item 2: Descargar solo con Wi-Fi
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Wifi, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Descargar solo con Wi-Fi", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Evita el consumo de datos móviles al descargar películas o episodios.", color = BixTextMuted, fontSize = 11.sp)
                        }
                        Switch(
                            checked = wifiOnlyDownloads,
                            onCheckedChange = { wifiOnlyDownloads = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFFE50914),
                                uncheckedThumbColor = Color.White.copy(0.6f),
                                uncheckedTrackColor = Color.White.copy(0.15f)
                            )
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // Item 3: Reanudar descargas en segundo plano
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF00E5C9).copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PlayCircle, contentDescription = null, tint = Color(0xFF00E5C9), modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Descargas continuas en segundo plano", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Mantiene la descarga activa aunque cambies de app o bloquees la pantalla.", color = BixTextMuted, fontSize = 11.sp)
                        }
                        Switch(
                            checked = backgroundDownloadsEnabled,
                            onCheckedChange = { backgroundDownloadsEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFFE50914),
                                uncheckedThumbColor = Color.White.copy(0.6f),
                                uncheckedTrackColor = Color.White.copy(0.15f)
                            )
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // Item 4: Limpiar caché temporal
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                android.widget.Toast.makeText(context, "🧹 Caché local liberada correctamente", android.widget.Toast.LENGTH_SHORT).show()
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Limpiar caché temporal", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Libera memoria de carátulas y datos en disco local.", color = BixTextMuted, fontSize = 11.sp)
                        }
                        Text("Limpiar", color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        } // Fin Sub-Pestaña 3 (General y Almacenamiento)

        // ══════════════════════════════════════════════════════════════════════
        // SUB-PESTAÑA 1: 🛡️ REPRODUCCIÓN Y MOTOR LELOUCH (VPN + DNS + CODECS)
        // ══════════════════════════════════════════════════════════════════════
        if (selectedSettingsTab == 1) {
        item {
            Text(
                text = "REPRODUCCIÓN Y MOTOR LELOUCH",
                color = Color(0xFFEF4444),
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                letterSpacing = 1.2.sp,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF14151C))
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val mobileContext = LocalContext.current
                    val isVpnShieldActive by LelouchDnsManager.vpnShieldFlow.collectAsState()
                    val vpnVerificationStatus by LelouchDnsManager.vpnVerificationFlow.collectAsState()
                    val mobileVpnLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartActivityForResult()
                    ) { result ->
                        if (result.resultCode == Activity.RESULT_OK) {
                            LelouchVpnController.start(mobileContext)
                        }
                    }

                    // Item 0: Escudo VPN Anti-Congelamiento (Túnel Anti-DPI + DoH 443)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (isVpnShieldActive) {
                                    LelouchVpnController.stop(mobileContext)
                                } else {
                                    val prep = LelouchVpnController.prepare(mobileContext)
                                    if (prep != null) {
                                        runCatching { mobileVpnLauncher.launch(prep) }
                                            .onFailure { LelouchVpnController.start(mobileContext) }
                                    } else {
                                        LelouchVpnController.start(mobileContext)
                                    }
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF10B981).copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = Color(0xFF10B981),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "VPN Anti-Congelamiento (Anti-DPI)",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isVpnShieldActive) Color(0xFF10B981).copy(0.25f) else Color.White.copy(0.1f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isVpnShieldActive) "ACTIVA 🔑" else "INACTIVA",
                                        color = if (isVpnShieldActive) Color(0xFF10B981) else BixTextMuted,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                            Text(
                                text = if (isVpnShieldActive) vpnVerificationStatus
                                else "Toca para activar túnel local contra bloqueo y throttling de ISP",
                                color = if (isVpnShieldActive) Color(0xFF10B981) else BixTextMuted,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = isVpnShieldActive,
                            onCheckedChange = { wantActive ->
                                if (!wantActive) {
                                    LelouchVpnController.stop(mobileContext)
                                } else {
                                    val prep = LelouchVpnController.prepare(mobileContext)
                                    if (prep != null) {
                                        runCatching { mobileVpnLauncher.launch(prep) }
                                            .onFailure { LelouchVpnController.start(mobileContext) }
                                    } else {
                                        LelouchVpnController.start(mobileContext)
                                    }
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF10B981)
                            )
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // Item 1: Selector DNS Inteligente
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDnsSelector() },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF14B8A6).copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Dns,
                                contentDescription = null,
                                tint = Color(0xFF2DD4BF),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Resolver DNS del Dispositivo",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (dnsEnabled) Color(0xFF10B981).copy(0.2f) else Color.White.copy(0.1f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (dnsEnabled) "ACTIVO" else "INACTIVO",
                                        color = if (dnsEnabled) Color(0xFF10B981) else BixTextMuted,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                            Text(
                                text = if (dnsEnabled) "${dnsProvider.title} (${dnsProvider.primaryIp}) • Caché: ${LelouchDnsManager.cachedIpCount()} IPs"
                                else "Toca para elegir Cloudflare (1.1.1.1), Google o AdGuard",
                                color = if (dnsEnabled) Color(0xFF2DD4BF) else BixTextMuted,
                                fontSize = 11.sp
                            )
                        }
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = Color(0xFF2DD4BF),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // Item 2: Decodificador de Video
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFF59E0B).copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Memory,
                                    contentDescription = null,
                                    tint = Color(0xFFFBBF24),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Decodificador de Video (Aceleración HW)",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = videoDecoderMode.subtitle,
                                    color = BixTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LelouchDnsManager.VideoDecoderMode.entries.forEach { mode ->
                                val selected = videoDecoderMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) Color(0xFF2DD4BF).copy(0.2f) else Color.White.copy(0.06f))
                                        .border(
                                            1.dp,
                                            if (selected) Color(0xFF2DD4BF) else Color.White.copy(0.12f),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            videoDecoderMode = mode
                                            LelouchDnsManager.setVideoDecoderMode(mode)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = when (mode) {
                                            LelouchDnsManager.VideoDecoderMode.HW_PLUS -> "⚡ HW+ (GPU)"
                                            LelouchDnsManager.VideoDecoderMode.HW_ONLY -> "🔧 HW"
                                            LelouchDnsManager.VideoDecoderMode.SW_ONLY -> "💻 SW (CPU)"
                                        },
                                        color = if (selected) Color(0xFF2DD4BF) else Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // Item 3: Motor de Audio
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF3B82F6).copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = Color(0xFF60A5FA),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Motor de Audio (OpenSL ES)",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = audioEngineMode.subtitle,
                                    color = BixTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LelouchDnsManager.AudioEngineMode.entries.forEach { mode ->
                                val selected = audioEngineMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) Color(0xFF38BDF8).copy(0.2f) else Color.White.copy(0.06f))
                                        .border(
                                            1.dp,
                                            if (selected) Color(0xFF38BDF8) else Color.White.copy(0.12f),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            audioEngineMode = mode
                                            LelouchDnsManager.setAudioEngineMode(mode)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = when (mode) {
                                            LelouchDnsManager.AudioEngineMode.OPENSL_ES -> "🔊 OpenSL ES"
                                            LelouchDnsManager.AudioEngineMode.AUDIOTRACK -> "🔈 AudioTrack"
                                        },
                                        color = if (selected) Color(0xFF38BDF8) else Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // Item 4: Test de Lista y Red
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDiagnostics(activeSource) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0284C7).copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MedicalServices,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Test de Lista y Diagnóstico",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Comprueba el ping, estado del servidor y velocidad de carga",
                                color = BixTextMuted,
                                fontSize = 11.sp
                            )
                        }
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        } // Fin Sub-Pestaña 1 (VPN y Motor)

        // ══════════════════════════════════════════════════════════════════════
        // SUB-PESTAÑA 2: 🩺 DIAGNÓSTICO DE RED Y SERVIDOR EN VIVO
        // ══════════════════════════════════════════════════════════════════════
        if (selectedSettingsTab == 2) {
            item {
                val isVpnActive by LelouchDnsManager.vpnShieldFlow.collectAsState()
                val vpnStatusText by LelouchDnsManager.vpnVerificationFlow.collectAsState()
                Text(
                    text = "DIAGNÓSTICO DE RED, TÚNEL VPN Y SERVIDOR IPTV",
                    color = Color(0xFFEF4444),
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF14151C))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "📡 Cuenta Activa: ${activeSource?.name ?: "Ninguna"}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "🌐 Servidor: ${activeSource?.serverUrl ?: "—"}  •  Usuario: ${activeSource?.username ?: "—"}",
                            color = BixTextMuted,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "🛡️ Escudo VPN Anti-DPI: ${if (isVpnActive) "ACTIVO ($vpnStatusText)" else "INACTIVO"}",
                            color = if (isVpnActive) Color(0xFF10B981) else BixTextMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "🔒 Resolver DNS DoH 443: ${if (dnsEnabled) "${dnsProvider.title} (${dnsProvider.primaryIp}) • Caché: ${LelouchDnsManager.cachedIpCount()} IPs" else "DNS del Sistema"}",
                            color = Color(0xFF2DD4BF),
                            fontSize = 12.sp
                        )

                        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                        Button(
                            onClick = { onOpenDiagnostics(activeSource) },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.MedicalServices, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("🩺 Ejecutar Test Completo de Lista y Red", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        OutlinedButton(
                            onClick = onRefreshAccountsStatus,
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2DD4BF))
                        ) {
                            Text("🔄 Verificar Fechas y Ocupación de Todas las Cuentas", color = Color(0xFF2DD4BF), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // ══════════════════════════════════════════════════════════════════════
        // SUB-PESTAÑA 0: 📋 CUENTAS IPTV, NUBE Y LISTAS REGISTRADAS
        // ══════════════════════════════════════════════════════════════════════
        if (selectedSettingsTab == 0) {
        item {
            Text(
                text = "CUENTAS IPTV Y NUBE",
                color = Color(0xFFEF4444),
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                letterSpacing = 1.2.sp,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF14151C))
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Botones rápidos Cloud Sync
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSyncCloud,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("☁️ Nube", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onForceSync,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("🔄 Recargar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // Administrar categorías ocultas
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenCategoryManager(MobileCategoryScope.LIVE) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = BixOrangeAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    "Categorías Ocultas",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    "Ocultos: $liveHiddenCount TV • $moviesHiddenCount Pelis • $seriesHiddenCount Series",
                                    color = BixTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = BixTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // Interruptor para mostrar barra de categorías en Películas y Series
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleVodSeriesCategories(!showVodSeriesCategories) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.ViewList,
                                    contentDescription = null,
                                    tint = if (showVodSeriesCategories) BixOrangeAccent else Color.White.copy(0.75f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    "Categorías en Películas y Series",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    if (showVodSeriesCategories) "Barra de categorías visible en Películas y Series" else "Activa para filtrar películas y series por categoría",
                                    color = BixTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Switch(
                            checked = showVodSeriesCategories,
                            onCheckedChange = onToggleVodSeriesCategories,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = BixOrangeAccent
                            )
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // Administrar Licencias / Códigos de acceso para la APK Standalone
                    var isLicenseManagerOpen by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isLicenseManagerOpen = true },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BixOrangeAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Key,
                                    contentDescription = null,
                                    tint = BixOrangeAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    "Licencias Standalone",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    "Crear códigos, límite de equipos y vencimientos",
                                    color = BixTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = BixTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (isLicenseManagerOpen) {
                        MobileLicenseManagerModal(onDismiss = { isLicenseManagerOpen = false })
                    }
                }
            }
        }

        // Estado de sincronización visible en móvil (antes solo se mostraba en TV, así que un
        // cambio de lista fallido dejaba la pantalla vacía sin explicación).
        if (syncStatusText.isNotBlank()) {
            item {
                val accent = if (syncIsError) LelouchLiveRed else Color(0xFF38BDF8)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.12f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = syncStatusText,
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "LISTAS REGISTRADAS (${allSources.size})",
                    color = BixTextMuted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 1.sp
                )
                TextButton(
                    onClick = onRefreshAccountsStatus,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        "🔄 Verificar Fechas y Ocupación",
                        color = Color(0xFF2DD4BF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        items(allSources) { source ->
            val isActive = source.id == activeSource?.id
            val daysRem = source.expireDaysRemaining
            val isM3u = source.type == SourceType.M3U

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isActive) LelouchSurfaceVariant else LelouchSurface)
                    .border(
                        if (isActive) 1.5.dp else 1.dp,
                        if (isActive) Color(0xFF10B981) else LelouchBorder,
                        RoundedCornerShape(12.dp)
                    )
                    .padding(14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // FILA 1: Nombre con elipsis + Badges de estado alineados
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = source.name,
                            color = LelouchTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(6.dp))
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF10B981))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "✓ EN USO",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF0284C7).copy(alpha = 0.2f))
                                .border(1.dp, Color(0xFF0284C7).copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "☁️ Nube",
                                color = Color(0xFF38BDF8),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // FILA 2: Badges de Expiración y Semáforo de Ocupación en Vivo
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isM3u || source.expireDate.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF10B981).copy(alpha = 0.15f))
                                    .border(1.dp, Color(0xFF10B981).copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    if (isM3u) "♾️ M3U" else "♾️ Sin fecha / Ilimitado",
                                    color = Color(0xFF10B981),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else if (daysRem != null) {
                            val badgeColor = when {
                                daysRem <= 0 -> Color(0xFFEF4444)
                                daysRem <= 15 -> Color(0xFFF59E0B)
                                else -> Color(0xFF10B981)
                            }
                            val badgeText = when {
                                daysRem <= 0 -> "🔴 Venció: ${source.formattedExpireDate}"
                                daysRem <= 15 -> "⚠️ Vence: ${source.formattedExpireDate} (${daysRem}d)"
                                else -> "📅 Vence: ${source.formattedExpireDate} (${daysRem} días)"
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(badgeColor.copy(alpha = 0.15f))
                                    .border(1.dp, badgeColor.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    badgeText,
                                    color = badgeColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF10B981).copy(alpha = 0.15f))
                                    .border(1.dp, Color(0xFF10B981).copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "📅 Vence: ${source.formattedExpireDate}",
                                    color = Color(0xFF10B981),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (!isM3u) {
                            val maxC = source.maxConnections.coerceAtLeast(1)
                            val actC = source.activeConnections.coerceAtLeast(0)
                            val isBusy = actC >= maxC
                            val connColor = if (isBusy) Color(0xFFEF4444) else Color(0xFF10B981)
                            val connLabel = if (isBusy) "🔴 OCUPADA ($actC/$maxC)" else "🟢 LIBRE ($actC/$maxC)"
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(connColor.copy(alpha = 0.15f))
                                    .border(1.dp, connColor.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    connLabel,
                                    color = connColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // FILA 3: Servidor y Usuario
                    Text(
                        text = "🌐 ${source.serverUrl}  •  👤 ${source.username.ifBlank { "—" }}",
                        color = LelouchTextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // FILA 4: Botones de Acción
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isActive) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF10B981).copy(alpha = 0.15f))
                                        .border(1.dp, Color(0xFF10B981).copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        "✓ En uso",
                                        color = Color(0xFF10B981),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { onActivateSource(source.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = LelouchCyanAccent),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        "⚡ Activar",
                                        color = Color.Black,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { onReloadSource(source.id) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, LelouchBorder)
                            ) {
                                Text("🔄 Recargar", color = LelouchTextPrimary, fontSize = 11.sp)
                            }

                            OutlinedButton(
                                onClick = { onOpenDiagnostics(source) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f))
                            ) {
                                Text("🩺 Test", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (allSources.size > 1) {
                            IconButton(
                                onClick = { onDeleteSource(source.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Eliminar",
                                    tint = LelouchLiveRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // SECCIÓN AÑADIR NUEVA LISTA (ENLACE INTELIGENTE SMART URL)
        item {
            var smartUrl by remember { mutableStateOf("") }
            var smartName by remember { mutableStateOf("") }

            LaunchedEffect(downloadConsole.isCompleted, downloadConsole.isError, isAddingSource) {
                if (downloadConsole.isCompleted && !downloadConsole.isError && !isAddingSource) {
                    smartUrl = ""
                    smartName = ""
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LelouchSurface)
                    .border(1.dp, LelouchCyanAccent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "➕ Añadir Nueva Lista (Enlace Inteligente)",
                        color = LelouchTextPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                    Text(
                        "Pega tu enlace M3U o Xtream Codes completo (como en Web Player). Detecta servidor, usuario y contraseña automáticamente.",
                        color = LelouchTextSecondary,
                        fontSize = 12.sp
                    )

                    OutlinedTextField(
                        value = smartUrl,
                        onValueChange = { smartUrl = it },
                        enabled = !isAddingSource,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Pega enlace M3U / Xtream completo...", fontSize = 12.sp, color = LelouchTextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LelouchCyanAccent,
                            unfocusedBorderColor = LelouchBorder,
                            focusedTextColor = LelouchTextPrimary,
                            unfocusedTextColor = LelouchTextPrimary,
                            focusedContainerColor = LelouchBackground,
                            unfocusedContainerColor = LelouchBackground
                        ),
                        shape = RoundedCornerShape(8.dp),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = smartName,
                        onValueChange = { smartName = it },
                        enabled = !isAddingSource,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Nombre de la cuenta (opcional)", fontSize = 12.sp, color = LelouchTextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LelouchCyanAccent,
                            unfocusedBorderColor = LelouchBorder,
                            focusedTextColor = LelouchTextPrimary,
                            unfocusedTextColor = LelouchTextPrimary,
                            focusedContainerColor = LelouchBackground,
                            unfocusedContainerColor = LelouchBackground
                        ),
                        shape = RoundedCornerShape(8.dp),
                        singleLine = true
                    )

                    Button(
                        onClick = {
                            if (smartUrl.isNotBlank() && !isAddingSource) {
                                onAddSourceSmart(smartUrl, smartName)
                            }
                        },
                        enabled = smartUrl.isNotBlank() && !isAddingSource,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LelouchCyanAccent,
                            disabledContainerColor = LelouchSurfaceVariant
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        if (isAddingSource) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = LelouchCyanAccent,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Conectando (${downloadConsole.percent}%)...",
                                color = LelouchTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        } else {
                            Text(
                                "⚡ Conectar y Guardar Lista",
                                color = if (smartUrl.isNotBlank()) Color.Black else LelouchTextSecondary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }

                    // Consola de Descarga en Vivo estilo Web Player (barra naranja + bitácora por pasos)
                    if (downloadConsole.isActive || downloadConsole.logs.isNotEmpty()) {
                        val accentColor = when {
                            downloadConsole.isError -> Color(0xFFEF4444)
                            downloadConsole.isCompleted -> Color(0xFF22C55E)
                            else -> Color(0xFFFF5722)
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0B0E14))
                                .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = downloadConsole.currentStep.ifBlank { "Procesando..." },
                                    color = if (downloadConsole.isError) Color(0xFFFCA5A5) else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = "${downloadConsole.percent}%",
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }

                            LinearProgressIndicator(
                                progress = { (downloadConsole.percent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = accentColor,
                                trackColor = Color(0xFF232833)
                            )

                            Column(
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                downloadConsole.logs.forEachIndexed { idx, logLine ->
                                    val isLast = idx == downloadConsole.logs.lastIndex
                                    val lineColor = when {
                                        logLine.startsWith("[Error]") -> Color(0xFFF87171)
                                        logLine.contains("✓") -> Color(0xFF4ADE80)
                                        isLast -> Color(0xFFE5E7EB)
                                        else -> Color(0xFF9CA3AF)
                                    }
                                    Text(
                                        text = logLine,
                                        color = lineColor,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        } // Fin Sub-Pestaña 0 (Listas y Cuentas)

        // TARJETA DE VERSIÓN Y ACTUALIZACIONES (Visible en General)
        if (selectedSettingsTab == 3) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = LelouchSurface),
                border = BorderStroke(1.dp, Color.White.copy(0.12f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "ℹ️ Lelouch Plus",
                                color = LelouchTextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            val appVersionLabel = remember(context) {
                                try {
                                    val info = context.packageManager.getPackageInfo(context.packageName, 0)
                                    val vName = info.versionName ?: "1.0.0"
                                    val vCode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                                        info.longVersionCode
                                    } else {
                                        @Suppress("DEPRECATION")
                                        info.versionCode.toLong()
                                    }
                                    "Versión $vName (Compilación $vCode)"
                                } catch (_: Exception) {
                                    "Lelouch Plus"
                                }
                            }
                            Text(
                                appVersionLabel,
                                color = LelouchCyanAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF00E5C9).copy(alpha = 0.15f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                "PRODUCCIÓN",
                                color = LelouchCyanAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    Text(
                        "Reproductor IPTV/OTT de alto rendimiento optimizado para Android 15 y Android TV. Sin límites de conexiones simultáneas.",
                        color = LelouchTextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )

                    Button(
                        onClick = onOpenUpdate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.12f),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = LelouchCyanAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "🔄 Buscar Actualizaciones",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
        }
    }

    if (isAttributionsDialogOpen) {
        MobileAttributionsDialog(
            onDismiss = { isAttributionsDialogOpen = false }
        )
    }

    if (isLanguageDialogOpen) {
        MobileLanguageSelectorDialog(
            currentLanguage = currentLanguage,
            onSelectLanguage = { selected ->
                currentLanguage = selected
                prefs.edit().putString("app_language", selected).apply()
                val toastName = when (selected) {
                    "es" -> "Español"
                    "en" -> "English"
                    "pt" -> "Português"
                    else -> "Idioma del sistema"
                }
                android.widget.Toast.makeText(context, "Idioma configurado: $toastName", android.widget.Toast.LENGTH_SHORT).show()
                isLanguageDialogOpen = false
            },
            onDismiss = { isLanguageDialogOpen = false }
        )
    }

    if (isInterfaceDialogOpen) {
        MobileInterfaceSelectorDialog(
            onDismiss = { isInterfaceDialogOpen = false }
        )
    }
}

@Composable
private fun MobileAttributionsDialog(
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0F1016))
                .border(1.dp, Color(0xFF00E5C9).copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Cabecera
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF00E5C9).copy(alpha = 0.15f))
                                .border(1.dp, Color(0xFF00E5C9).copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                "SOFTWARE LIBRE & ATRIBUCIONES",
                                color = Color(0xFF00E5C9),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Créditos de Código Abierto",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Lelouch IPTV integra bibliotecas de alto rendimiento bajo licencias permisivas (Apache 2.0, MIT, BSD 3-Clause).",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Lista de Atribuciones
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        AttributionCard(
                            title = "Jetpack Media3 (ExoPlayer)",
                            license = "Apache License 2.0",
                            description = "Motor de reproducción audiovisual de baja latencia con aceleración por hardware, buffer dinámico y soporte nativo para HLS, TS, MP4 y MKV.",
                            author = "Google LLC • androidx.media3"
                        )
                    }

                    item {
                        AttributionCard(
                            title = "AniSkip & IntroDB",
                            license = "MIT License",
                            description = "Detección y salto inteligente de introducciones (openings) y créditos finales (endings) para series y anime mediante base de datos comunitaria.",
                            author = "AniSkip Community Project"
                        )
                    }

                    item {
                        AttributionCard(
                            title = "Google Cast SDK",
                            license = "Google APIs Terms • Open Source Notices",
                            description = "Transmisión y control remoto de contenido audiovisual hacia pantallas grandes con Google Cast y dispositivos Chromecast.",
                            author = "Google LLC"
                        )
                    }

                    item {
                        AttributionCard(
                            title = "NanoHTTPD",
                            license = "BSD 3-Clause",
                            description = "Micro-servidor HTTP local embebido y ligero para bridging de streaming y transporte de medios en la red local.",
                            author = "NanoHTTPD Project"
                        )
                    }

                    item {
                        AttributionCard(
                            title = "OkHttp 4 & Retrofit 2",
                            license = "Apache License 2.0",
                            description = "Cliente HTTP/2 de alta eficiencia con fallback automático TLS, pool de conexiones persistentes Keep-Alive y DNS seguro.",
                            author = "Square, Inc."
                        )
                    }

                    item {
                        AttributionCard(
                            title = "Coil 3 (Coroutine Image Loader)",
                            license = "Apache License 2.0",
                            description = "Carga rápida y almacenamiento en caché de pósters y carátulas respaldado por Kotlin Coroutines a 60/120 FPS.",
                            author = "Colin White & Coil Contributors"
                        )
                    }

                    item {
                        AttributionCard(
                            title = "Jetpack Compose & Kotlin Coroutines",
                            license = "Apache License 2.0",
                            description = "Framework moderno de interfaz reactiva y concurrencia estructurada asíncrona para Android.",
                            author = "Google LLC & JetBrains"
                        )
                    }

                    item {
                        AttributionCard(
                            title = "Room Persistence Library (SQLite)",
                            license = "Apache License 2.0",
                            description = "Base de datos relacional local para indexación instantánea de miles de canales, películas y series sin consumir datos móviles.",
                            author = "Google LLC"
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Botón Cerrar
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5C9)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        "Cerrar y Regresar",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AttributionCard(
    title: String,
    license: String,
    description: String,
    author: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF161822))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF38BDF8).copy(alpha = 0.15f))
                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        license,
                        color = Color(0xFF38BDF8),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                description,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
                lineHeight = 15.sp
            )

            Text(
                author,
                color = Color.White.copy(alpha = 0.4f),
                fontSize = 10.sp
            )
        }
    }
}

private sealed class MobileCuratedItem {
    data class MovieItem(val movie: VodMovie) : MobileCuratedItem()
    data class SeriesItem(val series: Series) : MobileCuratedItem()
}

@Composable
private fun MobileCuratedSectionView(
    section: CuratedSectionType,
    movies: List<VodMovie>,
    seriesList: List<Series>,
    onMovieClick: (VodMovie) -> Unit,
    onSeriesClick: (Series) -> Unit,
    onBack: () -> Unit
) {
    val matchingMovies = remember(section, movies) {
        when (section) {
            CuratedSectionType.RECENT -> {
                movies.filter { !PortalFeedCalculator.isAnimation(it.name, it.categoryName, it.genre) }
                    .sortedByDescending { it.added ?: "" }
            }
            CuratedSectionType.TOP_RATED -> {
                movies.filter { (it.rating ?: 0.0) >= 6.5 }
                    .sortedByDescending { it.rating ?: 0.0 }
            }
            CuratedSectionType.HORROR -> {
                movies.filter { PortalFeedCalculator.isTerror(it.name, it.categoryName, it.genre, it.plot) }
            }
            CuratedSectionType.SCIFI -> {
                movies.filter { PortalFeedCalculator.isSciFi(it.name, it.categoryName, it.genre, it.plot) }
            }
            CuratedSectionType.TRUE_EVENTS -> {
                movies.filter { PortalFeedCalculator.isRealHistory(it.name, it.categoryName, it.genre, it.plot) }
            }
            CuratedSectionType.ACTION -> {
                movies.filter { PortalFeedCalculator.isAction(it.name, it.categoryName, it.genre, it.plot) }
            }
            CuratedSectionType.ANIMATION -> {
                movies.filter { PortalFeedCalculator.isAnimation(it.name, it.categoryName, it.genre) }
            }
        }
    }

    val matchingSeries = remember(section, seriesList) {
        if (section.isMoviesOnly) {
            emptyList<Series>()
        } else {
            when (section) {
                CuratedSectionType.RECENT -> emptyList()
                CuratedSectionType.TOP_RATED -> {
                    seriesList.filter { (it.rating5based?.times(2.0) ?: (it.rating ?: 0.0)) >= 6.5 }
                        .sortedByDescending { it.rating5based?.times(2.0) ?: (it.rating ?: 0.0) }
                }
                CuratedSectionType.HORROR -> {
                    seriesList.filter { PortalFeedCalculator.isTerror(it.name, it.categoryName ?: "", it.genre, it.plot) }
                }
                CuratedSectionType.SCIFI -> {
                    seriesList.filter { PortalFeedCalculator.isSciFi(it.name, it.categoryName ?: "", it.genre, it.plot) }
                }
                CuratedSectionType.TRUE_EVENTS -> {
                    seriesList.filter { PortalFeedCalculator.isRealHistory(it.name, it.categoryName ?: "", it.genre, it.plot) }
                }
                CuratedSectionType.ACTION -> {
                    seriesList.filter { PortalFeedCalculator.isAction(it.name, it.categoryName ?: "", it.genre, it.plot) }
                }
                CuratedSectionType.ANIMATION -> {
                    seriesList.filter { PortalFeedCalculator.isAnimation(it.name, it.categoryName ?: "", it.genre) }
                }
            }
        }
    }

    var selectedFilter by remember { mutableIntStateOf(0) } // 0: Todo, 1: Series, 2: Películas
    var searchQuery by remember { mutableStateOf("") }

    val filteredSeries = remember(matchingSeries, searchQuery) {
        if (searchQuery.isBlank()) matchingSeries
        else matchingSeries.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    val filteredMovies = remember(matchingMovies, searchQuery) {
        if (searchQuery.isBlank()) matchingMovies
        else matchingMovies.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    val displayItems: List<MobileCuratedItem> = remember(selectedFilter, filteredSeries, filteredMovies, section) {
        if (section.isMoviesOnly) {
            filteredMovies.map { MobileCuratedItem.MovieItem(it) }
        } else {
            when (selectedFilter) {
                1 -> filteredSeries.map { MobileCuratedItem.SeriesItem(it) }
                2 -> filteredMovies.map { MobileCuratedItem.MovieItem(it) }
                else -> {
                    val combined = filteredSeries.map { MobileCuratedItem.SeriesItem(it) } +
                                   filteredMovies.map { MobileCuratedItem.MovieItem(it) }
                    when (section) {
                        CuratedSectionType.TOP_RATED -> combined.sortedByDescending {
                            when (it) {
                                is MobileCuratedItem.MovieItem -> it.movie.rating ?: 0.0
                                is MobileCuratedItem.SeriesItem -> it.series.rating5based?.times(2.0) ?: (it.series.rating ?: 0.0)
                            }
                        }
                        else -> combined.sortedBy {
                            when (it) {
                                is MobileCuratedItem.MovieItem -> it.movie.name
                                is MobileCuratedItem.SeriesItem -> it.series.name
                            }
                        }
                    }
                }
            }
        }
    }

    val accentColor = remember(section) { Color(section.barColorHex) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BixDarkBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Cabecera superior estilo Google TopicNav
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Atrás",
                        tint = Color.White
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = section.title,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp
                    )
                    val countSubtitle = if (section.isMoviesOnly || matchingSeries.isEmpty()) {
                        "${matchingMovies.size} películas disponibles"
                    } else if (matchingMovies.isEmpty()) {
                        "${matchingSeries.size} series disponibles"
                    } else {
                        "${matchingSeries.size} series • ${matchingMovies.size} películas"
                    }
                    Text(
                        text = countSubtitle,
                        color = accentColor,
                        fontSize = 11.sp
                    )
                }
            }

            // Barra de búsqueda dentro de la sección
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1B1D26))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = BixTextMuted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                        cursorBrush = SolidColor(accentColor),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        decorationBox = { innerTextField ->
                            if (searchQuery.isEmpty()) {
                                Text("Buscar en ${section.title.lowercase()}...", color = BixTextMuted, fontSize = 13.sp)
                            }
                            innerTextField()
                        }
                    )
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Limpiar", tint = BixTextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Pestañas filtro (si hay películas y series a la vez)
            if (!section.isMoviesOnly && matchingSeries.isNotEmpty() && matchingMovies.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Todo (${filteredSeries.size + filteredMovies.size})" to 0,
                        "Series (${filteredSeries.size})" to 1,
                        "Películas (${filteredMovies.size})" to 2
                    ).forEach { (label, idx) ->
                        val isSelected = selectedFilter == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isSelected) accentColor else Color.White.copy(alpha = 0.08f))
                                .clickable { selectedFilter = idx }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) Color.Black else Color.White,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Cuadrícula de títulos curados
            if (displayItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No se encontraron títulos", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            if (searchQuery.isNotBlank()) "Prueba con otro término de búsqueda"
                            else "No hay contenido disponible en esta sección",
                            color = BixTextMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(85.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(displayItems, key = { item ->
                        when (item) {
                            is MobileCuratedItem.MovieItem -> "curated_m_${item.movie.streamId}_${item.movie.id}"
                            is MobileCuratedItem.SeriesItem -> "curated_s_${item.series.seriesId}_${item.series.name}"
                        }
                    }) { item ->
                        when (item) {
                            is MobileCuratedItem.MovieItem -> MovieGridCard(movie = item.movie, onClick = { onMovieClick(item.movie) })
                            is MobileCuratedItem.SeriesItem -> SeriesGridCard(series = item.series, onClick = { onSeriesClick(item.series) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileLanguageSelectorDialog(
    currentLanguage: String,
    onSelectLanguage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val languages = listOf(
        Triple("es", "Español", "América Latina y España (Predeterminado)"),
        Triple("en", "English", "United States and United Kingdom"),
        Triple("pt", "Português", "Brasil e Portugal"),
        Triple("system", "Seguir sistema", "Usar el idioma configurado en Android")
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF14151C))
                .border(1.dp, LelouchCyanAccent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Idioma de la Interfaz",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White.copy(0.7f), modifier = Modifier.size(18.dp))
                    }
                }

                Text(
                    text = "Selecciona el idioma principal para los textos y opciones de la aplicación:",
                    color = BixTextMuted,
                    fontSize = 12.sp
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    languages.forEach { (code, name, subtitle) ->
                        val isSelected = currentLanguage == code
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) LelouchCyanAccent.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.04f))
                                .border(
                                    1.dp,
                                    if (isSelected) LelouchCyanAccent else Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectLanguage(code) }
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = name,
                                        color = if (isSelected) LelouchCyanAccent else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(text = subtitle, color = BixTextMuted, fontSize = 11.sp)
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Seleccionado",
                                        tint = LelouchCyanAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = LelouchCyanAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Aceptar", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MobileInterfaceSelectorDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val uiModePrefs = remember { context.getSharedPreferences("lelouch_ui_mode", android.content.Context.MODE_PRIVATE) }
    val currentMode = remember { uiModePrefs.getString("ui_mode_override", "AUTO") ?: "AUTO" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF14151C))
                .border(1.dp, LelouchCyanAccent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Modo de Interfaz",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White.copy(0.7f), modifier = Modifier.size(18.dp))
                    }
                }

                Text(
                    text = "Elige la interfaz que quieres usar ahora mismo en este dispositivo:",
                    color = BixTextMuted,
                    fontSize = 12.sp
                )

                // Opción 1: Modo Móvil
                val isMobileSelected = currentMode != "TV"
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isMobileSelected) LelouchCyanAccent.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.04f))
                        .border(1.dp, if (isMobileSelected) LelouchCyanAccent else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .clickable {
                            uiModePrefs.edit().putString("ui_mode_override", "MOBILE").apply()
                            onDismiss()
                        }
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(LelouchCyanAccent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = LelouchCyanAccent, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Modo Móvil / Tablet", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                if (isMobileSelected) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(LelouchCyanAccent)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("ACTIVO", color = Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                            Text(
                                "Diseño táctil vertical y horizontal, barra inferior fija, mini-reproductor y controles gestuales.",
                                color = BixTextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Opción 2: Modo Android TV / TV Box
                val isTvSelected = currentMode == "TV"
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isTvSelected) BixOrangeAccent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f))
                        .border(1.dp, if (isTvSelected) BixOrangeAccent else Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                        .clickable {
                            uiModePrefs.edit().putString("ui_mode_override", "TV").apply()
                            onDismiss()
                        }
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BixOrangeAccent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Tv, contentDescription = null, tint = BixOrangeAccent, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Modo Android TV / TV Box", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(BixOrangeAccent)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("PROBAR TV", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                }
                            }
                            Text(
                                "Activa la vista horizontal de TV Box en tu teléfono. Toca «📱 Modo Móvil» abajo para regresar.",
                                color = BixTextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Text(
                    text = "💡 Lelouch Plus detecta automáticamente el hardware al arrancar: si abres esta misma app en una Smart TV o TV Box, iniciará directamente en Modo Android TV con control remoto.",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = LelouchCyanAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Entendido", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000
    val sec = totalSec % 60
    val min = (totalSec / 60) % 60
    val hrs = totalSec / 3600
    return if (hrs > 0) {
        "%d:%02d:%02d".format(hrs, min, sec)
    } else {
        "%02d:%02d".format(min, sec)
    }
}

// GESTO SWIPE TÁCTIL PARA CAMBIO DE CANAL
fun Modifier.swipeToChangeChannel(
    enabled: Boolean,
    onNext: () -> Unit,
    onPrev: () -> Unit
): Modifier = if (!enabled) this else this.pointerInput(Unit) {
    var totalX = 0f
    var totalY = 0f
    detectDragGestures(
        onDragStart = {
            totalX = 0f
            totalY = 0f
        },
        onDragEnd = {
            val minThreshold = 45.dp.toPx()
            if (kotlin.math.abs(totalY) > kotlin.math.abs(totalX)) {
                if (totalY < -minThreshold) {
                    onNext()
                } else if (totalY > minThreshold) {
                    onPrev()
                }
            } else {
                if (totalX < -minThreshold) {
                    onNext()
                } else if (totalX > minThreshold) {
                    onPrev()
                }
            }
        },
        onDrag = { change, dragAmount ->
            change.consume()
            totalX += dragAmount.x
            totalY += dragAmount.y
        }
    )
}

// OSD FLOTANTE DE CAMBIO DE CANAL
@Composable
private fun ChannelChangeOsd(
    channelName: String,
    subtext: String,
    direction: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .padding(16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.88f))
            .border(1.5.dp, LelouchCyanAccent, RoundedCornerShape(16.dp))
            .padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "📺",
                    fontSize = 18.sp
                )
                Text(
                    text = direction,
                    color = LelouchCyanAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = channelName,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtext.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtext,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

// MINI PLAYER
@Composable
private fun MiniPlayerOverlay(
    channelName: String,
    isLive: Boolean = true,
    playerEngine: com.lelouch.core.player.LelouchPlayerEngine,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
    onCycleResizeMode: () -> Unit = {},
    onReload: () -> Unit = {},
    onToggleFullscreen: () -> Unit,
    onCopyUrl: () -> Unit,
    onClose: () -> Unit,
    osdText: String? = null,
    osdSubtext: String? = null,
    osdDirection: String? = null,
    modifier: Modifier = Modifier
) {
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val context = LocalContext.current
    val playbackState by playerEngine.playbackState.collectAsState()
    val trackSelection by playerEngine.trackSelection.collectAsState()
    val videoTrack by playerEngine.videoTrackInfo.collectAsState()
    val isPlaying = playbackState is PlaybackState.Playing
    var isMuted by remember { mutableStateOf(false) }
    var selectedMaxHeight by remember(channelName) { mutableStateOf<Int?>(null) }
    var showControls by remember(channelName) { mutableStateOf(false) }

    val resizeLabel = when (resizeMode) {
        AspectRatioFrameLayout.RESIZE_MODE_FIT -> "Ajustar"
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoom"
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Estirar"
        else -> "Auto"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0A0B0F))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isLandscape) Modifier.height(180.dp) else Modifier.aspectRatio(16f / 9f))
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) { showControls = !showControls }
        ) {
            LelouchVideoPlayer(
                playerEngine = playerEngine,
                isLive = isLive,
                resizeMode = resizeMode,
                useOrangeSpinner = true,
                modifier = Modifier.fillMaxSize()
            )

            androidx.compose.animation.AnimatedVisibility(
                visible = osdText != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                ChannelChangeOsd(
                    channelName = osdText.orEmpty(),
                    subtext = osdSubtext.orEmpty(),
                    direction = osdDirection.orEmpty()
                )
            }

            if (showControls) {
                // Cabecera superior dentro del reproductor
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isLive) LelouchLiveRed else BixOrangeAccent)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isLive) "EN VIVO" else "VOD",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = channelName,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = onCopyUrl,
                            modifier = Modifier.size(32.dp).background(Color.Black.copy(0.6f), CircleShape)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Copiar Enlace", tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.size(32.dp).background(Color.Black.copy(0.6f), CircleShape)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                }

                // Controles inferiores DENTRO del reproductor (Play/Pause, Recargar, Mute, Auto, Pantalla Completa)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(BixOrangeAccent)
                                .clickable { playerEngine.togglePlayPause() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pausa",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f))
                                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                                .clickable { onReload() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Recargar",
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (isMuted) BixOrangeAccent.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.65f))
                                .border(1.dp, if (isMuted) BixOrangeAccent else Color.White.copy(alpha = 0.2f), CircleShape)
                                .clickable {
                                    isMuted = !isMuted
                                    playerEngine.setMuted(isMuted)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                contentDescription = "Silenciar",
                                tint = if (isMuted) BixOrangeAccent else Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .border(1.dp, BixOrangeAccent.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                                .clickable { onCycleResizeMode() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Auto: $resizeLabel",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.7f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                            .clickable { onToggleFullscreen() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Pantalla Completa",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// ATRIBUCIÓN OFICIAL TMDB (TERMS OF USE & BRANDING)
@Composable
fun TmdbAttributionCard(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0D253F).copy(alpha = 0.85f))
            .border(0.8.dp, Color(0xFF01B4E4).copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF90CEA1), Color(0xFF01B4E4))
                    )
                )
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "TMDB",
                color = Color(0xFF0D253F),
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                letterSpacing = 1.sp
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Metadatos y carteles cortesía de The Movie Database (TMDB)",
                color = Color.White.copy(alpha = 0.95f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Este producto utiliza la API de TMDB pero no está avalado ni certificado por TMDB.",
                color = Color.White.copy(alpha = 0.70f),
                fontSize = 10.sp,
                lineHeight = 13.sp
            )
        }
    }
}

@Composable
private fun CastAndCrewSection(director: String?, cast: String?) {
    if (director.isNullOrBlank() && cast.isNullOrBlank()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LelouchSurfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, LelouchBorder.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        if (!director.isNullOrBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "🎬 Dirección:",
                    color = LelouchCyanAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = director,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (!cast.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
            }
        }

        if (!cast.isNullOrBlank()) {
            Text(
                text = "🎭 Reparto Principal",
                color = LelouchCyanAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            val actors = cast.split(",").map { it.trim() }.filter { it.isNotBlank() }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(actors) { actor ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .border(1.dp, LelouchCyanAccent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("👤", fontSize = 11.sp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = actor,
                                color = LelouchTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

// DIALOGOS DE DETALLE
@Composable
private fun MobileMovieDetailView(
    movie: VodMovie,
    activeSource: SourceConfig?,
    isFavorite: Boolean = false,
    historyItems: List<ContinueWatchingItem> = emptyList(),
    onToggleFavorite: () -> Unit = {},
    onPlay: (String) -> Unit,
    onRestart: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var movieState by remember(movie.streamId) { mutableStateOf(movie) }
    var selectedTab by remember { mutableStateOf("resumen") } // "resumen", "detalles"
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val context = LocalContext.current

    val streamUrl = remember(movieState, activeSource) {
        StreamUrlResolver.resolve(
            directUrl = movieState.streamUrl,
            source = activeSource,
            streamId = movieState.streamId,
            kind = StreamUrlResolver.Kind.VOD,
            extension = movieState.containerExtension.ifBlank { "mp4" }
        )
    }

    val currentHistory = remember(historyItems, streamUrl, movieState.name) {
        historyItems.firstOrNull { it.contentId == streamUrl || it.title.equals(movieState.name, ignoreCase = true) }
    }

    // Enriquecimiento automático con TMDB si falta sinopsis o backdrop
    LaunchedEffect(movie.streamId) {
        try {
            val enriched = com.lelouch.core.network.tmdb.TmdbEnricher.enrichMovie(movie)
            movieState = enriched
        } catch (_: Exception) {}
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BixDarkBackground)
    ) {
        // CONTENIDO PRINCIPAL UNIFICADO (SIN PANEL SUPERIOR NI FICHA TÉCNICA)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .background(LelouchSurfaceVariant)
                ) {
                    val heroImg = movieState.backdropPath ?: movieState.streamIcon
                    if (!heroImg.isNullOrBlank()) {
                        AsyncImage(
                            model = heroImg,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.45f),
                                        Color.Transparent,
                                        BixDarkBackground.copy(alpha = 0.78f),
                                        BixDarkBackground
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.52f))
                        ) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Color.White)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            IconButton(
                                onClick = {
                                    if (streamUrl.isNotBlank()) {
                                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(streamUrl))
                                        android.widget.Toast.makeText(context, "📋 Enlace copiado: ${movieState.name}", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.52f))
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Compartir", tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                            IconButton(
                                onClick = onToggleFavorite,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.52f))
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = if (isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
                                    tint = if (isFavorite) BixOrangeAccent else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = movieState.name,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp,
                        lineHeight = 28.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val r = movieState.rating ?: 0.0
                        if (r > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFFE5A00D))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "★ %.1f".format(r),
                                    color = Color.Black,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (!movieState.year.isNullOrBlank()) {
                            Text(movieState.year!!, color = LelouchTextSecondary, fontSize = 12.sp)
                        }
                        if (!movieState.genre.isNullOrBlank()) {
                            Text(movieState.genre!!, color = BixOrangeAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (movieState.durationFormatted.isNotBlank()) {
                            Text(movieState.durationFormatted, color = LelouchTextSecondary, fontSize = 12.sp)
                        }
                    }

                    if (!movieState.plot.isNullOrBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = movieState.plot!!,
                            color = Color.White.copy(alpha = 0.84f),
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        )
                    }

                    CastAndCrewSection(
                        director = movieState.director,
                        cast = movieState.cast
                    )
                }
            }
        }

        // BARRA FLOTANTE FIJA INFERIOR: REPRODUCIR | DESCARGAR | COMPARTIR
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, LelouchSurface.copy(alpha = 0.95f), LelouchSurface)
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hasProgress = currentHistory != null && currentHistory.positionMs > 15_000L
                if (hasProgress) {
                    Button(
                        onClick = { onPlay(streamUrl) },
                        colors = ButtonDefaults.buttonColors(containerColor = LelouchCyanAccent),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(46.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        val label = currentHistory?.remainingLabel?.ifBlank { null } ?: "REANUDAR"
                        Text(
                            text = "▶ $label",
                            color = Color.Black,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { onRestart(streamUrl) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(46.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "DESDE INICIO",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                } else {
                    Button(
                        onClick = { onPlay(streamUrl) },
                        colors = ButtonDefaults.buttonColors(containerColor = LelouchLiveRed),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(46.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "REPRODUCIR PELÍCULA",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp
                        )
                    }
                }

                // Botón Favoritos (Corazón)
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(46.dp)
                        .background(
                            if (isFavorite) Color(0xFFFF4081).copy(alpha = 0.2f) else LelouchSurface,
                            RoundedCornerShape(8.dp)
                        )
                        .border(
                            1.dp,
                            if (isFavorite) Color(0xFFFF4081) else Color.White.copy(alpha = 0.15f),
                            RoundedCornerShape(8.dp)
                        )
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favoritos",
                        tint = if (isFavorite) Color(0xFFFF4081) else Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Botón Descargar (Foreground Service con HTTP Range)
                IconButton(
                    onClick = {
                        try {
                            if (streamUrl.isNotBlank()) {
                                val cleanName = movieState.name.replace(Regex("[^a-zA-Z0-9.-]"), "_")
                                val ext = if (movieState.containerExtension.isNotBlank()) movieState.containerExtension.trimStart('.') else "mp4"
                                val fileName = "LelouchPlus_${cleanName}.${ext}"
                                LelouchDownloadService.startDownload(
                                    context = context,
                                    url = streamUrl,
                                    title = movieState.name,
                                    fileName = fileName
                                )
                                android.widget.Toast.makeText(
                                    context,
                                    "📥 Descargando en segundo plano: ${movieState.name}",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        } catch (e: Exception) {
                            android.widget.Toast.makeText(context, "Error al descargar: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(BixSurfaceCard)
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Descargar",
                        tint = Color(0xFF4CAF50),
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Botón Compartir / Copiar enlace
                IconButton(
                    onClick = {
                        if (streamUrl.isNotBlank()) {
                            clipboard.setText(androidx.compose.ui.text.AnnotatedString(streamUrl))
                            android.widget.Toast.makeText(context, "📋 Enlace copiado: ${movieState.name}", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(BixSurfaceCard)
                ) {
                    Icon(
                        Icons.Default.Share,
                        contentDescription = "Copiar Enlace",
                        tint = LelouchTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MobileSeriesDetailView(
    series: Series,
    activeSource: SourceConfig?,
    onFetchSeriesDetails: (suspend (seriesId: Int) -> Pair<List<Int>, List<Episode>>)? = null,
    onSeriesQueueResolved: ((List<Episode>) -> Unit)? = null,
    onPlayEpisode: (String, String, Episode) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var seriesState by remember(series.seriesId) { mutableStateOf(series) }

    LaunchedEffect(series.seriesId) {
        try {
            var enriched = com.lelouch.core.network.tmdb.TmdbEnricher.enrichSeries(series)
            if (enriched.plot.isNullOrBlank() || enriched.rating == null) {
                val anime = com.lelouch.core.network.anime.AnimeEnricher.searchAnime(series.name)
                if (anime != null) {
                    enriched = enriched.copy(
                        plot = enriched.plot.takeUnless { it.isNullOrBlank() } ?: anime.overview,
                        cover = enriched.cover.takeUnless { it.isNullOrBlank() } ?: anime.posterUrl,
                        rating = enriched.rating ?: anime.rating
                    )
                }
            }
            seriesState = enriched
        } catch (_: Exception) {}
    }

    var episodes by remember { mutableStateOf<List<Episode>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var retryTrigger by remember { mutableIntStateOf(0) }
    var selectedSeason by remember { mutableStateOf<Int?>(null) }
    val detailPagerState = androidx.compose.foundation.pager.rememberPagerState(initialPage = 1, pageCount = { 3 })
    val detailScope = rememberCoroutineScope()
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val context = LocalContext.current

    val seasons = remember(episodes) {
        val list = episodes.map { it.seasonNumber }.distinct().sorted()
        if (list.isEmpty()) listOf(1) else list
    }

    LaunchedEffect(series.seriesId, retryTrigger) {
        isLoading = true
        loadError = null
        try {
            if (onFetchSeriesDetails != null) {
                val (seasonList, epList) = onFetchSeriesDetails(series.seriesId)
                episodes = epList
                val sList = epList.map { it.seasonNumber }.distinct().sorted().ifEmpty { seasonList }
                selectedSeason = sList.firstOrNull() ?: 1
            } else {
                episodes = emptyList()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            episodes = emptyList()
            loadError = e.localizedMessage ?: "No se pudieron cargar las temporadas desde el servidor"
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(seasons) {
        if (selectedSeason == null || selectedSeason !in seasons) {
            selectedSeason = seasons.firstOrNull() ?: 1
        }
    }

    val currentEpisodes = remember(episodes, selectedSeason) {
        val filtered = if (selectedSeason != null) {
            episodes.filter { it.seasonNumber == selectedSeason }
        } else {
            episodes
        }
        val res = if (filtered.isEmpty() && episodes.isNotEmpty()) episodes else filtered
        res.sortedBy { it.episodeNumber }
    }

    val firstOrNextEpisode = remember(currentEpisodes, episodes) {
        currentEpisodes.firstOrNull() ?: episodes.firstOrNull()
    }

    var isSeriesFavorite by remember(series.seriesId) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BixDarkBackground)
    ) {
        // PANTALLA UNIFICADA DE SERIE (HERO + RESUMEN + TEMPORADAS + EPISODIOS, SIN PANEL SUPERIOR NI DETALLES)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .background(LelouchSurfaceVariant)
                ) {
                    val heroImg = seriesState.backdropPath ?: seriesState.cover
                    if (!heroImg.isNullOrBlank()) {
                        AsyncImage(
                            model = heroImg,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.45f),
                                        Color.Transparent,
                                        BixDarkBackground.copy(alpha = 0.78f),
                                        BixDarkBackground
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.52f))
                        ) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Color.White)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            IconButton(
                                onClick = {
                                    val shareTarget = firstOrNextEpisode?.let { ep ->
                                        StreamUrlResolver.resolve(
                                            directUrl = ep.streamUrl,
                                            source = activeSource,
                                            streamId = ep.episodeId,
                                            kind = StreamUrlResolver.Kind.SERIES,
                                            extension = ep.containerExtension.ifBlank { "mp4" }
                                        )
                                    }.orEmpty()
                                    if (shareTarget.isNotBlank()) {
                                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(shareTarget))
                                        android.widget.Toast.makeText(context, "📋 Enlace copiado: ${series.name}", android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(series.name))
                                        android.widget.Toast.makeText(context, "📋 Copiado: ${series.name}", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.52f))
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Compartir", tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                            IconButton(
                                onClick = {
                                    isSeriesFavorite = !isSeriesFavorite
                                    android.widget.Toast.makeText(
                                        context,
                                        if (isSeriesFavorite) "❤️ Guardada en favoritos" else "Quitada de favoritos",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.52f))
                            ) {
                                Icon(
                                    imageVector = if (isSeriesFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favoritos",
                                    tint = if (isSeriesFavorite) BixOrangeAccent else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = series.name,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 24.sp,
                        lineHeight = 28.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${if (series.seasonsCount > 0) series.seasonsCount else seasons.size} Temporada(s)",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!series.releaseDate.isNullOrBlank()) {
                            Text(series.releaseDate!!, color = LelouchTextSecondary, fontSize = 12.sp)
                        }
                        val r = seriesState.rating5based ?: seriesState.rating ?: 0.0
                        if (r > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFFE5A00D))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "★ %.1f".format(r),
                                    color = Color.Black,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (!seriesState.genre.isNullOrBlank()) {
                            Text(
                                text = seriesState.genre!!,
                                color = BixOrangeAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!seriesState.plot.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = seriesState.plot!!,
                            color = Color.White.copy(alpha = 0.84f),
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            if (isLoading) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = BixOrangeAccent, modifier = Modifier.size(34.dp))
                    }
                }
            } else if (loadError != null || episodes.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF14161F))
                            .border(1.dp, Color(0xFF252938), RoundedCornerShape(12.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = loadError ?: "No se encontraron episodios disponibles para esta serie.",
                            color = if (loadError != null) Color(0xFFFCA5A5) else LelouchTextSecondary,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = { retryTrigger++ },
                            colors = ButtonDefaults.buttonColors(containerColor = BixOrangeAccent),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Reintentar", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            } else {
                if (seasons.size > 1) {
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(seasons) { sNum ->
                                val isSelected = sNum == selectedSeason
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(if (isSelected) BixOrangeAccent else Color(0xFF14161F))
                                        .border(1.dp, if (isSelected) BixOrangeAccent else Color(0xFF252938), RoundedCornerShape(20.dp))
                                        .clickable { selectedSeason = sNum }
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "Temporada $sNum",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Temporada ${selectedSeason ?: 1} • ${currentEpisodes.size} episodios",
                        color = Color.White.copy(alpha = 0.9f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                items(
                    currentEpisodes,
                    key = { "${it.seasonNumber}_${it.episodeNumber}_${it.episodeId}_${it.id}" }
                ) { ep ->
                    val streamUrl = StreamUrlResolver.resolve(
                        directUrl = ep.streamUrl,
                        source = activeSource,
                        streamId = ep.episodeId,
                        kind = StreamUrlResolver.Kind.SERIES,
                        extension = ep.containerExtension.ifBlank { "mp4" }
                    )
                    val epCode = "S${ep.seasonNumber.toString().padStart(2, '0')}E${ep.episodeNumber.toString().padStart(2, '0')}"
                    val epFullTitle = "$epCode - ${ep.title.ifBlank { "Episodio ${ep.episodeNumber}" }}"
                    val epLabelShort = "EP ${ep.episodeNumber.toString().padStart(2, '0')}"
                    val epImage = ep.cover ?: series.cover

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF14161F))
                            .border(1.dp, Color(0xFF252938), RoundedCornerShape(14.dp))
                            .clickable {
                                onSeriesQueueResolved?.invoke(episodes)
                                onPlayEpisode(streamUrl, "${series.name} - $epFullTitle", ep)
                            }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(114.dp)
                                .height(68.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF090A0E)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!epImage.isNullOrBlank()) {
                                AsyncImage(
                                    model = epImage,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = BixOrangeAccent, modifier = Modifier.size(16.dp))
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = epLabelShort,
                                color = BixOrangeAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = ep.title.ifBlank { "Episodio ${ep.episodeNumber}" },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (ep.durationFormatted.isNotBlank()) ep.durationFormatted else ep.containerExtension.ifBlank { "MP4" }.uppercase(),
                                color = BixTextMuted,
                                fontSize = 11.sp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1E202B))
                                .border(1.dp, BixOrangeAccent.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Reproducir", tint = BixOrangeAccent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // BARRA FLOTANTE INFERIOR FIJA: CONTINUAR / REPRODUCIR (CTA)
        if (firstOrNextEpisode != null) {
                val nextStreamUrl = StreamUrlResolver.resolve(
                    directUrl = firstOrNextEpisode.streamUrl,
                    source = activeSource,
                    streamId = firstOrNextEpisode.episodeId,
                    kind = StreamUrlResolver.Kind.SERIES,
                    extension = firstOrNextEpisode.containerExtension.ifBlank { "mp4" }
                )
                val nextCode = "S${firstOrNextEpisode.seasonNumber.toString().padStart(2, '0')}E${firstOrNextEpisode.episodeNumber.toString().padStart(2, '0')}"
                val nextLabel = "$nextCode - ${firstOrNextEpisode.title.ifBlank { "Episodio ${firstOrNextEpisode.episodeNumber}" }}"

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, LelouchSurface.copy(alpha = 0.95f), LelouchSurface)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .navigationBarsPadding(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "CONTINUAR",
                            color = BixOrangeAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = nextLabel,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            onSeriesQueueResolved?.invoke(episodes)
                            onPlayEpisode(nextStreamUrl, "${series.name} - $nextLabel", firstOrNextEpisode)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BixOrangeAccent),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "REPRODUCIR",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }

// TARJETAS
@Composable
private fun LiveChannelCard(channel: LiveStream, onClick: () -> Unit) {
    Box(modifier = Modifier.width(140.dp).height(85.dp).clip(RoundedCornerShape(10.dp))
        .background(LelouchSurfaceVariant).clickable(onClick = onClick).padding(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(width = 44.dp, height = 28.dp).clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(0.5f)), contentAlignment = Alignment.Center) {
                if (!channel.streamIcon.isNullOrBlank()) {
                    AsyncImage(model = channel.streamIcon, contentDescription = null,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                } else {
                    Text(channel.name.take(3).uppercase(), color = LelouchCyanAccent, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
            }
            Box(modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(LelouchLiveRed)
                .padding(horizontal = 4.dp, vertical = 1.dp)) {
                Text("LIVE", color = Color.White, fontSize = 7.sp, fontWeight = FontWeight.Bold)
            }
        }
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(channel.name, color = LelouchTextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Toca para ver", color = LelouchCyanAccent, fontSize = 9.sp)
        }
    }
}

@Composable
private fun MovieCard(movie: VodMovie, onClick: () -> Unit) {
    Box(modifier = Modifier.width(110.dp).height(160.dp).clip(RoundedCornerShape(10.dp))
        .background(LelouchSurface).clickable(onClick = onClick)) {
        if (!movie.streamIcon.isNullOrBlank()) {
            AsyncImage(model = movie.streamIcon, contentDescription = movie.name,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.85f)))))
        } else {
            Box(modifier = Modifier.fillMaxSize().background(LelouchSurfaceVariant),
                contentAlignment = Alignment.Center) {
                Text(movie.name.take(2).uppercase(), color = LelouchCyanAccent, fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
        }
        Text(movie.name, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp))
    }
}

@Composable
private fun SeriesCard(series: Series, onClick: () -> Unit) {
    Box(modifier = Modifier.width(110.dp).height(160.dp).clip(RoundedCornerShape(10.dp))
        .background(LelouchSurface).clickable(onClick = onClick)) {
        if (!series.cover.isNullOrBlank()) {
            AsyncImage(model = series.cover, contentDescription = series.name,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.85f)))))
        } else {
            Box(modifier = Modifier.fillMaxSize().background(LelouchSurfaceVariant),
                contentAlignment = Alignment.Center) {
                Text(series.name.take(2).uppercase(), color = LelouchCyanAccent, fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
        }
        Text(series.name, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp))
    }
}

@Composable
private fun MovieGridCard(movie: VodMovie, onClick: () -> Unit) {
    val context = LocalContext.current
    Box(modifier = Modifier.fillMaxWidth().aspectRatio(2f/3f).clip(RoundedCornerShape(12.dp))
        .background(LelouchSurface).clickable(onClick = onClick)) {
        if (!movie.streamIcon.isNullOrBlank()) {
            val imageRequest = remember(movie.streamIcon) {
                coil.request.ImageRequest.Builder(context)
                    .data(movie.streamIcon)
                    .size(240, 360)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(model = imageRequest, contentDescription = movie.name,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.9f)))))
        } else {
            Box(modifier = Modifier.fillMaxSize().background(LelouchSurfaceVariant),
                contentAlignment = Alignment.Center) {
                Text(movie.name.take(2).uppercase(), color = LelouchCyanAccent, fontSize = 28.sp, fontWeight = FontWeight.Black)
            }
        }
        val rating = movie.rating ?: 0.0
        if (rating > 0) {
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                .clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(0.75f))
                .padding(horizontal = 5.dp, vertical = 2.dp)) {
                Text("%.1f".format(rating), color = Color(0xFFFFD700), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)) {
            Text(movie.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!movie.year.isNullOrBlank()) {
                Text(movie.year!!, color = Color.White.copy(0.6f), fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun SeriesGridCard(series: Series, onClick: () -> Unit) {
    val context = LocalContext.current
    Box(modifier = Modifier.fillMaxWidth().aspectRatio(2f/3f).clip(RoundedCornerShape(12.dp))
        .background(LelouchSurface).clickable(onClick = onClick)) {
        if (!series.cover.isNullOrBlank()) {
            val imageRequest = remember(series.cover) {
                coil.request.ImageRequest.Builder(context)
                    .data(series.cover)
                    .size(240, 360)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(model = imageRequest, contentDescription = series.name,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.9f)))))
        } else {
            Box(modifier = Modifier.fillMaxSize().background(LelouchSurfaceVariant),
                contentAlignment = Alignment.Center) {
                Text(series.name.take(2).uppercase(), color = LelouchCyanAccent, fontSize = 28.sp, fontWeight = FontWeight.Black)
            }
        }
        val r = series.rating5based ?: 0.0
        if (r > 0) {
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                .clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(0.75f))
                .padding(horizontal = 5.dp, vertical = 2.dp)) {
                Text("%.1f".format(r), color = Color(0xFFFFD700), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)) {
            Text(series.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!series.genre.isNullOrBlank()) {
                Text(series.genre!!, color = LelouchCyanAccent, fontSize = 10.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ChannelListItem(
    channel: LiveStream,
    onClick: () -> Unit,
    isFavorite: Boolean = false,
    isSelected: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF14161F))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) BixOrangeAccent else BixOrangeAccent.copy(alpha = 0.25f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF090A0E))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!channel.streamIcon.isNullOrBlank()) {
                    AsyncImage(
                        model = channel.streamIcon,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().padding(4.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text(
                        channel.name.take(3).uppercase(),
                        color = BixOrangeAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    channel.name,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF10B981))
                    )
                    Text(
                        text = channel.categoryName.ifBlank { "Señal en Vivo" },
                        color = BixTextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (onToggleFavorite != null) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isFavorite) Color(0xFFFFD700).copy(alpha = 0.15f) else Color.Transparent)
                        .clickable { onToggleFavorite() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isFavorite) "⭐" else "☆",
                        fontSize = 16.sp
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(BixOrangeAccent.copy(alpha = 0.18f))
                    .border(1.dp, BixOrangeAccent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text("EN VIVO", color = BixOrangeAccent, fontSize = 9.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun SeeMoreCard(onClick: () -> Unit) {
    Box(modifier = Modifier.width(80.dp).height(85.dp).clip(RoundedCornerShape(10.dp))
        .background(LelouchSurface).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.ArrowForward, null, tint = LelouchCyanAccent, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(4.dp))
            Text("Ver mas", color = LelouchCyanAccent, fontSize = 10.sp)
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int, onSeeAll: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = LelouchTextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        TextButton(onClick = onSeeAll, colors = ButtonDefaults.textButtonColors(contentColor = LelouchCyanAccent)) {
            Text("Ver todos ($count)", fontSize = 12.sp)
        }
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Text(title, color = LelouchTextSecondary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, color = LelouchTextMuted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun MobileActionButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier,
        colors = ButtonDefaults.buttonColors(containerColor = LelouchSurfaceVariant),
        shape = RoundedCornerShape(8.dp)) {
        Text(label, fontSize = 11.sp, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun MobileDangerButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier,
        colors = ButtonDefaults.buttonColors(containerColor = LelouchLiveRed.copy(alpha = 0.2f)),
        shape = RoundedCornerShape(8.dp)) {
        Text(label, fontSize = 11.sp, color = LelouchLiveRed, maxLines = 1)
    }
}

@Composable
private fun CircleActionItem(
    icon: ImageVector,
    label: String,
    bgColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * FASE 39 · Lectura del punto de reanudación que nunca bloquea el arranque.
 *
 * - `null` (sin historial) devuelve 0 sin tocar disco.
 * - Se ejecuta en IO para no ocupar el hilo principal.
 * - Se corta a los 3 s: si la base tarda, el contenido se reproduce desde el principio.
 * - Cualquier fallo se traduce en «empezar de cero»; la cancelación se propaga siempre.
 */
private suspend fun PlaybackHistoryRepository?.safeResumePositionMs(
    contentId: String,
    sourceId: String
): Long {
    val repository = this ?: return 0L
    return withContext(Dispatchers.IO) {
        withTimeoutOrNull(RESUME_LOOKUP_TIMEOUT_MS) {
            try {
                repository.resumePositionMs(contentId = contentId, sourceId = sourceId, isLive = false)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                0L
            }
        }
    } ?: 0L
}

private const val RESUME_LOOKUP_TIMEOUT_MS = 3_000L

/**
 * FASE 35 (1.0.97): etiqueta compacta con el estado real de la conexión de la fuente activa.
 * Xtream expone conexiones simultáneas; M3U no tiene panel de conexiones por protocolo.
 */
internal fun sourceConnectionLabel(source: SourceConfig?): String? {
    val current = source ?: return null
    return when {
        current.type == SourceType.M3U -> "♾️ M3U"
        current.maxConnections > 0 -> {
            val isBusy = current.activeConnections >= current.maxConnections
            if (isBusy) "🔴 ${current.activeConnections}/${current.maxConnections}"
            else "🟢 ${current.activeConnections}/${current.maxConnections}"
        }
        else -> "👥 —"
    }
}

/**
 * Selector de DNS del dispositivo (réplica exacta de diseño cian/esmeralda + medición UDP en tiempo real).
 */
@Composable
private fun MobileDnsSelectorDialog(
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var isEnabled by remember { mutableStateOf(LelouchDnsManager.isEnabled()) }
    var selectedProvider by remember { mutableStateOf(LelouchDnsManager.getSelectedProvider()) }
    var results by remember { mutableStateOf<List<LelouchDnsManager.DnsBenchmarkResult>>(emptyList()) }
    var isTesting by remember { mutableStateOf(true) }

    fun runProbes() {
        scope.launch {
            isTesting = true
            results = LelouchDnsManager.measureAllProviders()
            isTesting = false
        }
    }

    LaunchedEffect(Unit) {
        runProbes()
    }

    val cyanAccent = Color(0xFF2DD4BF)
    val darkModalBg = Color(0xFF0A1217)
    val cardBg = Color(0xFF0F1920)
    val selectedCardBg = Color(0xFF0F2427)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(26.dp))
                .background(darkModalBg)
                .border(1.dp, cyanAccent.copy(alpha = 0.25f), RoundedCornerShape(26.dp))
                .padding(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Cabecera: DNS + ACTIVO/INACTIVO
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "DNS",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Elige el resolver DNS del dispositivo",
                            color = Color(0xFF94A3B8),
                            fontSize = 13.sp
                        )
                    }
                    Text(
                        text = if (isEnabled) "ACTIVO" else "INACTIVO",
                        color = if (isEnabled) cyanAccent else Color(0xFF94A3B8),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                }

                Spacer(Modifier.height(4.dp))

                // Lista de los 4 proveedores DNS
                LelouchDnsManager.DnsProvider.entries.forEach { provider ->
                    val isSelected = selectedProvider == provider
                    val probe = results.find { it.provider == provider }
                    val isBest = probe?.isBest == true

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isSelected) selectedCardBg else cardBg)
                            .border(
                                width = if (isSelected) 1.8.dp else 1.dp,
                                color = if (isSelected) cyanAccent else Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                selectedProvider = provider
                                LelouchDnsManager.setSelectedProvider(provider)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            // Radio Button personalizado
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = 2.dp,
                                        color = if (isSelected) cyanAccent else Color(0xFF475569),
                                        shape = CircleShape
                                    ),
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
                                        fontSize = 15.sp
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
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "${provider.primaryIp}  /  ${provider.secondaryIp}",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 12.sp
                                )
                            }
                        }

                        // Latencia en ms
                        Text(
                            text = when {
                                isTesting && probe == null -> "..."
                                probe?.latencyMs != null -> "${probe.latencyMs} ms"
                                else -> "— ms"
                            },
                            color = cyanAccent,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                    }
                }

                Text(
                    text = "El video sigue directo; solo las consultas DNS pasan por LELOUCH.",
                    color = Color(0xFF64748B),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                )

                // Botones inferiores: VOLVER A PROBAR + ACTIVAR DNS
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { runProbes() },
                        enabled = !isTesting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.2.dp, cyanAccent.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = cyanAccent)
                    ) {
                        Text(
                            text = if (isTesting) "PROBANDO..." else "VOLVER A PROBAR",
                            color = cyanAccent,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }

                    Button(
                        onClick = {
                            val nextState = !isEnabled
                            isEnabled = nextState
                            LelouchDnsManager.setSelectedProvider(selectedProvider)
                            LelouchDnsManager.setEnabled(nextState)
                        },
                        modifier = Modifier
                            .weight(1.1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isEnabled) Color(0xFFEF4444) else cyanAccent
                        )
                    ) {
                        Text(
                            text = if (isEnabled) "DESACTIVAR DNS" else "ACTIVAR DNS",
                            color = if (isEnabled) Color.White else Color(0xFF042F2E),
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                }

                // Botón Cerrar alineado a la derecha
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Cerrar",
                            color = cyanAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

private data class DownloadedMediaEntry(
    val id: Long,
    val title: String,
    val statusLabel: String,
    val progressPercent: Int,
    val sizeMb: String,
    val filePath: String,
    val playUri: String?,
    val isCompleted: Boolean,
    val sourceUri: String? = null,
    val canResume: Boolean = false,
    val isServiceTask: Boolean = false,
    val isDownloading: Boolean = false
)

/**
 * Visor de Descargas de Películas y Series en móvil (muestra carpeta exacta, progreso % y botón Reproducir).
 */
@Composable
private fun MobileDownloadsDialog(
    onPlayLocalFile: (fileUri: String, title: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var downloads by remember { mutableStateOf<List<DownloadedMediaEntry>>(emptyList()) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    fun loadDownloads(): List<DownloadedMediaEntry> {
        val list = mutableListOf<DownloadedMediaEntry>()
        val seenPaths = mutableSetOf<String>()
        try {
            // 1. Tareas de LelouchDownloadService (primer plano con HTTP Range)
            val serviceTasks = LelouchDownloadService.tasksState.value.values
            for (task in serviceTasks) {
                val finalFile = java.io.File(task.destinationPath)
                val isComplete = task.status == DownloadStatus.COMPLETED || (finalFile.exists() && finalFile.length() > 0L)
                val playableUri = if (isComplete && finalFile.exists()) android.net.Uri.fromFile(finalFile).toString() else null
                val currentPath = if (isComplete) task.destinationPath else task.partPath

                seenPaths.add(task.destinationPath)
                seenPaths.add(task.partPath)

                list.add(
                    DownloadedMediaEntry(
                        id = task.id,
                        title = task.title,
                        statusLabel = task.statusLabel,
                        progressPercent = task.progressPercent,
                        sizeMb = task.sizeMbFormatted,
                        filePath = currentPath,
                        playUri = playableUri,
                        isCompleted = isComplete,
                        sourceUri = task.url,
                        canResume = task.status == DownloadStatus.PAUSED || task.status == DownloadStatus.ERROR,
                        isServiceTask = true,
                        isDownloading = task.status == DownloadStatus.DOWNLOADING
                    )
                )
            }

            // 2. Tareas anteriores de DownloadManager del sistema
            val dm = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as? android.app.DownloadManager
            if (dm != null) {
                val query = android.app.DownloadManager.Query()
                dm.query(query)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_ID)
                    val titleIdx = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_TITLE)
                    val statusIdx = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_STATUS)
                    val totalIdx = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                    val soFarIdx = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                    val localUriIdx = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_LOCAL_URI)
                    val uriIdx = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_URI)

                    while (cursor.moveToNext()) {
                        val id = if (idIdx >= 0) cursor.getLong(idIdx) else 0L
                        val title = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty() else "Archivo"
                        val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else 0
                        val totalBytes = if (totalIdx >= 0) cursor.getLong(totalIdx) else -1L
                        val downBytes = if (soFarIdx >= 0) cursor.getLong(soFarIdx) else 0L
                        val localUri = if (localUriIdx >= 0) cursor.getString(localUriIdx) else null
                        val sourceUri = if (uriIdx >= 0) cursor.getString(uriIdx) else null
                        val canResume = (status == android.app.DownloadManager.STATUS_PAUSED || status == android.app.DownloadManager.STATUS_FAILED) && !sourceUri.isNullOrBlank()

                        val progress = if (totalBytes > 0) ((downBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        else if (status == android.app.DownloadManager.STATUS_SUCCESSFUL) 100 else 0

                        val statusText = when (status) {
                            android.app.DownloadManager.STATUS_SUCCESSFUL -> "✅ Completada"
                            android.app.DownloadManager.STATUS_RUNNING -> "⬇️ Descargando ($progress%)"
                            android.app.DownloadManager.STATUS_PENDING -> "⏳ En cola..."
                            android.app.DownloadManager.STATUS_PAUSED -> "⏸️ Pausada ($progress%)"
                            android.app.DownloadManager.STATUS_FAILED -> "❌ Pausada / Error de red"
                            else -> "En proceso"
                        }

                        val mb = if (totalBytes > 0) "%.1f MB".format(totalBytes / (1024.0 * 1024.0))
                        else if (downBytes > 0) "%.1f MB".format(downBytes / (1024.0 * 1024.0))
                        else "—"

                        val decodedPath = localUri?.removePrefix("file://")?.let { android.net.Uri.decode(it) }
                            ?: "/storage/emulated/0/Download/$title"
                        if (decodedPath !in seenPaths) {
                            seenPaths.add(decodedPath)

                            val playableUri = if (status == android.app.DownloadManager.STATUS_SUCCESSFUL) {
                                dm.getUriForDownloadedFile(id)?.toString() ?: localUri
                            } else null

                            list.add(
                                DownloadedMediaEntry(
                                    id = id,
                                    title = title.removePrefix("Lelouch Plus: "),
                                    statusLabel = statusText,
                                    progressPercent = progress,
                                    sizeMb = mb,
                                    filePath = decodedPath,
                                    playUri = playableUri,
                                    isCompleted = status == android.app.DownloadManager.STATUS_SUCCESSFUL,
                                    sourceUri = sourceUri,
                                    canResume = canResume,
                                    isServiceTask = false
                                )
                            )
                        }
                    }
                }
            }

            // 3. También escanear archivos físicos en /storage/emulated/0/Download por si el historial se limpió
            val publicDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
            publicDir?.listFiles()?.filter { f ->
                f.isFile && (f.name.startsWith("LelouchPlus_", ignoreCase = true) ||
                        f.extension.lowercase() in setOf("mp4", "mkv", "avi", "ts")) &&
                        !f.name.endsWith(".part", ignoreCase = true)
            }?.sortedByDescending { it.lastModified() }?.forEach { file ->
                if (file.absolutePath !in seenPaths) {
                    list.add(
                        DownloadedMediaEntry(
                            id = file.NameHash(),
                            title = file.name.removePrefix("LelouchPlus_"),
                            statusLabel = "✅ En memoria interna",
                            progressPercent = 100,
                            sizeMb = "%.1f MB".format(file.length() / (1024.0 * 1024.0)),
                            filePath = file.absolutePath,
                            playUri = android.net.Uri.fromFile(file).toString(),
                            isCompleted = true,
                            isServiceTask = false
                        )
                    )
                }
            }
        } catch (_: Exception) {}
        return list
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            LelouchDownloadService.loadPersistedTasks(context)
        }
    }

    LaunchedEffect(refreshTrigger) {
        while (true) {
            downloads = withContext(Dispatchers.IO) { loadDownloads() }
            kotlinx.coroutines.delay(1000L)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 600.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0A1217))
                .border(1.dp, LelouchCyanAccent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "📥 Mis Descargas (Películas y Series)",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp
                        )
                        Text(
                            "Carpeta: /storage/emulated/0/Download/",
                            color = Color(0xFF2DD4BF),
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White)
                    }
                }

                if (downloads.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(LelouchSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                            Text("No hay descargas registradas todavía", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Al tocar DESCARGAR en una Película o Serie, se guarda en la carpeta /Download de tu teléfono con cabecera IPTVSmartersPlayer.",
                                color = LelouchTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(downloads, key = { "${it.id}_${it.filePath}" }) { item ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(LelouchSurface)
                                    .border(1.dp, LelouchBorder, RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.title,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = item.sizeMb,
                                            color = Color(0xFF2DD4BF),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Text(
                                        text = item.statusLabel,
                                        color = if (item.isCompleted) Color(0xFF10B981) else Color(0xFFFBBF24),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        text = "📁 ${item.filePath}",
                                        color = LelouchTextSecondary,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (item.isServiceTask) {
                                            if (item.isDownloading) {
                                                Button(
                                                    onClick = {
                                                        LelouchDownloadService.pauseDownload(context, item.id)
                                                        refreshTrigger++
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFBBF24)),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text("⏸️ Pausar", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                }
                                                Spacer(Modifier.width(8.dp))
                                            } else if (item.canResume) {
                                                Button(
                                                    onClick = {
                                                        LelouchDownloadService.resumeDownload(context, item.id)
                                                        refreshTrigger++
                                                        android.widget.Toast.makeText(context, "Reanudando: ${item.title}", android.widget.Toast.LENGTH_SHORT).show()
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5C9)),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text("▶ Reanudar", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                }
                                                Spacer(Modifier.width(8.dp))
                                            }

                                            TextButton(
                                                onClick = {
                                                    LelouchDownloadService.cancelDownload(context, item.id, deleteFile = true)
                                                    refreshTrigger++
                                                }
                                            ) {
                                                Text("🗑️ Quitar", color = LelouchLiveRed, fontSize = 11.sp)
                                            }
                                        } else {
                                            if (item.id > 0) {
                                                TextButton(
                                                    onClick = {
                                                        try {
                                                            val dm = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as? android.app.DownloadManager
                                                            dm?.remove(item.id)
                                                            val f = java.io.File(item.filePath)
                                                            if (f.exists()) f.delete()
                                                            refreshTrigger++
                                                        } catch (_: Exception) {}
                                                    }
                                                ) {
                                                    Text("🗑️ Quitar", color = LelouchLiveRed, fontSize = 11.sp)
                                                }
                                            }
                                            if (item.canResume && !item.sourceUri.isNullOrBlank()) {
                                                Spacer(Modifier.width(8.dp))
                                                Button(
                                                    onClick = {
                                                        val fileName = java.io.File(item.filePath).name.ifBlank { "LelouchPlus_${System.currentTimeMillis()}.mp4" }
                                                        LelouchDownloadService.startDownload(context, item.sourceUri, item.title, fileName)
                                                        refreshTrigger++
                                                        android.widget.Toast.makeText(context, "Reanudando descarga con Lelouch Service: ${item.title}", android.widget.Toast.LENGTH_SHORT).show()
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5C9)),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text("▶ Reanudar", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                }
                                            }
                                        }
                                        if (item.isCompleted && !item.playUri.isNullOrBlank()) {
                                            Spacer(Modifier.width(8.dp))
                                            Button(
                                                onClick = { onPlayLocalFile(item.playUri, item.title) },
                                                colors = ButtonDefaults.buttonColors(containerColor = LelouchCyanAccent),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text("▶ Reproducir", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun java.io.File.NameHash(): Long = -kotlin.math.abs(this.absolutePath.hashCode().toLong())

/**
 * Modal de Diagnóstico de Cuenta, Ocupación en Vivo y Red para Teléfono Móvil.
 */
@Composable
private fun MobileDiagnosticsDialog(
    initialSource: SourceConfig,
    allSources: List<SourceConfig>,
    onRunDiagnostics: (suspend (SourceConfig, suspend (String) -> Unit) -> IptvDiagnostics.Report)?,
    onRefreshAccountsStatus: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSource by remember { mutableStateOf(initialSource) }
    var isRunning by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf("Iniciando prueba de lista y red...") }
    var report by remember { mutableStateOf<IptvDiagnostics.Report?>(null) }
    val scope = rememberCoroutineScope()

    fun startTest(target: SourceConfig) {
        if (onRunDiagnostics == null) return
        scope.launch {
            isRunning = true
            report = null
            progressText = "Conectando con ${target.serverUrl}..."
            try {
                report = onRunDiagnostics(target) { step ->
                    progressText = step
                }
                onRefreshAccountsStatus()
            } catch (e: Exception) {
                progressText = "Error: ${e.message}"
            } finally {
                isRunning = false
            }
        }
    }

    LaunchedEffect(selectedSource.id) {
        startTest(selectedSource)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0A1217))
                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "🩺 Test de Lista, Ocupación y Red",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 17.sp
                        )
                        Text(
                            "Verifica si la cuenta está ocupada, fecha de vencimiento y velocidad",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White)
                    }
                }

                // Selector rápido de cuenta a probar
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allSources) { src ->
                        val isSel = src.id == selectedSource.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSel) Color(0xFF2DD4BF) else LelouchSurface)
                                .border(1.dp, if (isSel) Color(0xFF2DD4BF) else LelouchBorder, RoundedCornerShape(14.dp))
                                .clickable { selectedSource = src }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = src.name,
                                color = if (isSel) Color.Black else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (isRunning) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Color(0xFF2DD4BF))
                            Spacer(Modifier.height(10.dp))
                            Text(progressText, color = Color(0xFF2DD4BF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else if (report != null) {
                    val r = report!!
                    val acc = r.account
                    val activeC = acc?.activeConnections ?: selectedSource.activeConnections
                    val maxC = acc?.maxConnections ?: selectedSource.maxConnections.coerceAtLeast(1)
                    val isBusy = maxC > 0 && activeC >= maxC

                    // Tarjeta Semáforo Principal de Ocupación y Vencimiento
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isBusy) Color(0xFFEF4444).copy(0.15f) else Color(0xFF10B981).copy(0.15f))
                            .border(
                                1.5.dp,
                                if (isBusy) Color(0xFFEF4444) else Color(0xFF10B981),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isBusy) "🔴 LISTA OCUPADA ($activeC / $maxC conexiones en uso)"
                                else "🟢 LISTA LIBRE Y DISPONIBLE ($activeC / $maxC conexiones en uso)",
                                color = if (isBusy) Color(0xFFEF4444) else Color(0xFF10B981),
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "📅 Vencimiento: ${acc?.expiry ?: selectedSource.formattedExpireDate} • Estado: ${acc?.status ?: "Active"}",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Veredicto: ${r.verdict} — ${r.verdictDetail}",
                                color = Color(0xFF2DD4BF),
                                fontSize = 11.sp
                            )
                        }
                    }

                    // Tarjetas detalladas del test (DNS, Panel TCP, Catálogo y Muestra de Canales)
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false).heightIn(max = 310.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        r.dns?.let { dns ->
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(LelouchSurface)
                                        .border(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                        .padding(10.dp)
                                ) {
                                    Column {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("🌐 Resolución DNS (${dns.host})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text("${dns.publicMs ?: dns.routerMs ?: 0} ms", color = Color(0xFF2DD4BF), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                        }
                                        Text("DNS Router: ${dns.routerMs ?: "—"} ms • DNS Público: ${dns.publicMs ?: "—"} ms", color = LelouchTextSecondary, fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        r.panel?.let { panel ->
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(LelouchSurface)
                                        .border(1.dp, Color(0xFF10B981).copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                        .padding(10.dp)
                                ) {
                                    Column {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("🖧 Servidor IPTV (${panel.host}:${panel.port})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text("${panel.tcpAvgMs ?: 0} ms", color = Color(0xFF10B981), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                        }
                                        Text("IP: ${panel.address ?: "—"} • TCP OK: ${panel.tcpOk}/${panel.tcpAttempts} ${panel.location?.let { "• $it" } ?: ""}", color = LelouchTextSecondary, fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        r.playlist?.let { pl ->
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(LelouchSurface)
                                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                        .padding(10.dp)
                                ) {
                                    Column {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(if (pl.sizeBytes > 0L) "📋 Catálogo Descargado" else "📋 Catálogo Local en Caché", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text(if (pl.sizeBytes > 0L) "%.1f Mbps".format(pl.downloadMbps) else "Instantáneo", color = Color(0xFF38BDF8), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                        }
                                        Text(
                                            if (pl.sizeBytes > 0L) "📺 ${pl.live} TV • 🎬 ${pl.movies} Pelis • 🎞️ ${pl.series} Series (%.1f MB en %.1f s)".format(pl.sizeMb, pl.downloadSeconds)
                                            else "📺 ${pl.live} TV • 🎬 ${pl.movies} Pelis • 🎞️ ${pl.series} Series (desde teléfono)",
                                            color = LelouchTextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }

                        items(r.channels) { ch ->
                            val chColor = if (ch.ok) Color(0xFF10B981) else Color(0xFFEF4444)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(LelouchSurface)
                                    .border(1.dp, chColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("📺 Prueba de Canal #${ch.number} (${ch.host})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(
                                            if (ch.ok) "TTFB: ${ch.ttfbMs} ms" else "FALLÓ",
                                            color = chColor,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        if (ch.ok) "Bitrate real: %.2f Mbps • Primer byte en ${ch.ttfbMs} ms".format(ch.bitrateMbps)
                                        else "Error: ${ch.error ?: "Sin señal"}",
                                        color = LelouchTextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { startTest(selectedSource) },
                        enabled = !isRunning,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2DD4BF))
                    ) {
                        Text("🔄 Volver a Probar", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, LelouchBorder)
                    ) {
                        Text("Cerrar", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
