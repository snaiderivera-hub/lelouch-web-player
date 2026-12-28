package com.lelouch.feature.tv.components

import android.content.Intent
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.tv.foundation.lazy.list.TvLazyColumn
import androidx.tv.foundation.lazy.list.items
import com.lelouch.core.designsystem.BixOrangeAccent
import com.lelouch.core.designsystem.LelouchBorder
import com.lelouch.core.designsystem.LelouchCardFocused
import com.lelouch.core.designsystem.LelouchCyanAccent
import com.lelouch.core.designsystem.LelouchSurface
import com.lelouch.core.designsystem.LelouchSurfaceVariant
import com.lelouch.core.designsystem.LelouchTextMuted
import com.lelouch.core.designsystem.LelouchTextPrimary
import com.lelouch.core.designsystem.LelouchTextSecondary
import com.lelouch.core.player.AUTO_VIDEO_TRACK_ID
import com.lelouch.core.player.LelouchPlayerEngine
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

/**
 * FASE 36 & 37 · Panel de pistas y formato de pantalla para Android TV (D-pad).
 *
 * Utiliza [TvLazyColumn] nativo de Android TV para garantizar un desplazamiento fluido
 * y retención inquebrantable de foco con el control remoto (no pierde el cursor al bajar).
 */
@Composable
fun TvTracksPanel(
    engine: LelouchPlayerEngine,
    contentTitle: String = "",
    currentResizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT,
    onResizeModeChanged: ((Int) -> Unit)? = null,
    isCineZoom: Boolean = false,
    onCineZoomChanged: ((Boolean) -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by engine.trackSelection.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val firstRowFocus = remember { FocusRequester() }
    val coroutineScope = rememberCoroutineScope()

    var onlineExpanded by remember { mutableStateOf(false) }
    var onlineLoading by remember { mutableStateOf(false) }
    var onlineApplyingId by remember { mutableStateOf<String?>(null) }
    var onlineResolvedTitle by remember { mutableStateOf<String?>(null) }
    var onlineResults by remember { mutableStateOf<List<TvOnlineSubtitleResult>>(emptyList()) }
    var onlineError by remember { mutableStateOf<String?>(null) }

    fun triggerTvOnlineSearch() {
        val q = contentTitle.trim()
        if (q.length < 2) {
            onlineError = "No se detectó título para buscar subtítulos."
            return
        }
        onlineLoading = true
        onlineError = null
        coroutineScope.launch {
            val (resolved, list) = TvOnlineSubtitleSearcher.search(q)
            onlineResolvedTitle = resolved
            onlineResults = list
            onlineLoading = false
            if (list.isEmpty()) {
                onlineError = "No se encontraron subtítulos online para «${TvOnlineSubtitleSearcher.cleanTitleForSearch(q)}»."
            }
        }
    }

    // Selector de archivo local para subtítulos externos (copiado seguro a cacheDir).
    val subtitlePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "subtitulo.srt"
                context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                        }
                    }
                }
                val ext = displayName.substringAfterLast('.', "srt").lowercase()
                val safeExt = if (ext in listOf("srt", "vtt", "ass", "ssa", "ttml", "xml")) ext else "srt"
                val cacheFile = java.io.File(context.cacheDir, "tv_ext_sub_${System.currentTimeMillis()}.$safeExt")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    cacheFile.outputStream().use { output -> input.copyTo(output) }
                }
                val cleanLabel = displayName.substringBeforeLast('.').ifBlank { "Subtítulo externo" }
                engine.addExternalSubtitle(
                    uri = android.net.Uri.fromFile(cacheFile).toString(),
                    label = cleanLabel
                )
                engine.resume()
                android.widget.Toast.makeText(context, "Subtítulo cargado: $cleanLabel", android.widget.Toast.LENGTH_SHORT).show()
                onDismiss()
            } catch (_: Exception) {
                android.widget.Toast.makeText(context, "No se pudo cargar el subtítulo", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    BackHandler { onDismiss() }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(100L)
        try {
            firstRowFocus.requestFocus()
        } catch (_: Exception) {}
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .onKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_PROG_BLUE,
                    KeyEvent.KEYCODE_BUTTON_X,
                    KeyEvent.KEYCODE_BACK -> {
                        onDismiss()
                        true
                    }
                    else -> false
                }
            },
        contentAlignment = Alignment.CenterEnd
    ) {
        Box(
            modifier = Modifier
                .width(490.dp)
                .fillMaxHeight()
                .background(Color(0xF5090A0E))
                .border(width = 1.dp, color = BixOrangeAccent.copy(alpha = 0.5f))
        ) {
            TvLazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                contentPadding = PaddingValues(top = 22.dp, bottom = 28.dp)
            ) {
                // ── CABECERA ──
                item {
                    Text(
                        text = "CONFIGURACIÓN DE REPRODUCCIÓN",
                        color = BixOrangeAccent,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Formato de pantalla · Calidad · Audio · Subtítulos",
                        color = LelouchTextMuted,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                }

                // ── SECCIÓN 1: MODO DE PANTALLA (FORMATO) ──
                item {
                    SectionTitle("Modo de Pantalla")
                }
                item {
                    TrackRow(
                        title = "Ajustar (Original)",
                        subtitle = "Proporción original con barras si corresponde",
                        isSelected = !isCineZoom && currentResizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT,
                        focusRequester = firstRowFocus,
                        isFirstItem = true,
                        onClick = {
                            onCineZoomChanged?.invoke(false)
                            onResizeModeChanged?.invoke(AspectRatioFrameLayout.RESIZE_MODE_FIT)
                        }
                    )
                }
                item {
                    TrackRow(
                        title = "Llenar Pantalla (Zoom)",
                        subtitle = "Recorte suave para videos 21:9 nativos",
                        isSelected = !isCineZoom && currentResizeMode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                        onClick = {
                            onCineZoomChanged?.invoke(false)
                            onResizeModeChanged?.invoke(AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
                        }
                    )
                }
                item {
                    TrackRow(
                        title = "Estirar a Pantalla Completa (16:9)",
                        subtitle = "Estira al 100% del alto y ancho de la pantalla",
                        isSelected = !isCineZoom && currentResizeMode == AspectRatioFrameLayout.RESIZE_MODE_FILL,
                        onClick = {
                            onCineZoomChanged?.invoke(false)
                            onResizeModeChanged?.invoke(AspectRatioFrameLayout.RESIZE_MODE_FILL)
                        }
                    )
                }
                item {
                    TrackRow(
                        title = "Cine Zoom (1.33×)",
                        subtitle = "Elimina franjas negras grabadas en películas 16:9",
                        isSelected = isCineZoom,
                        onClick = {
                            onResizeModeChanged?.invoke(AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
                            onCineZoomChanged?.invoke(true)
                        }
                    )
                }

                // ── SECCIÓN 2: CALIDAD DE VIDEO ──
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    SectionTitle("Calidad de video")
                }
                item {
                    TrackRow(
                        title = "Auto (adaptativo)",
                        subtitle = "Ajusta la resolución al ancho de banda disponible",
                        isSelected = state.autoVideoSelected,
                        onClick = { engine.selectVideoTrack(AUTO_VIDEO_TRACK_ID) }
                    )
                }
                items(state.video) { track ->
                    TrackRow(
                        title = track.label,
                        subtitle = track.secondaryLabel,
                        isSelected = !state.autoVideoSelected && track.isSelected,
                        onClick = { engine.selectVideoTrack(track.id) }
                    )
                }
                if (state.video.isEmpty()) {
                    item {
                        EmptyHint("El stream no declara variantes de video seleccionables.")
                    }
                }

                // ── SECCIÓN 3: PISTAS DE AUDIO ──
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    SectionTitle("Audio / Idioma")
                }
                if (state.audio.isNotEmpty()) {
                    items(state.audio) { track ->
                        TrackRow(
                            title = track.label,
                            subtitle = track.secondaryLabel,
                            isSelected = track.isSelected,
                            onClick = { engine.selectAudioTrack(track.id) }
                        )
                    }
                } else {
                    item {
                        TrackRow(
                            title = "Pista Principal (Original / Estéreo)",
                            subtitle = "Pista de audio nativa predeterminada del stream",
                            isSelected = true,
                            onClick = {}
                        )
                    }
                }

                // ── SECCIÓN 4: SUBTÍTULOS ──
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    SectionTitle("Subtítulos")
                }
                item {
                    TrackRow(
                        title = "Desactivados",
                        subtitle = null,
                        isSelected = !state.subtitlesEnabled,
                        onClick = { engine.selectSubtitleTrack(null) }
                    )
                }
                items(state.subtitles) { track ->
                    TrackRow(
                        title = track.label,
                        subtitle = track.secondaryLabel,
                        isSelected = state.subtitlesEnabled && track.isSelected,
                        onClick = { engine.selectSubtitleTrack(track.id) }
                    )
                }
                item {
                    val cleanHint = remember(contentTitle) {
                        TvOnlineSubtitleSearcher.cleanTitleForSearch(contentTitle).ifBlank { "este título" }
                    }
                    TrackRow(
                        title = if (onlineLoading) "🔍 Buscando subtítulos online…" else "🔍 Buscar subtítulos online…",
                        subtitle = "OpenSubtitles (Español/Inglés) para $cleanHint",
                        isSelected = onlineExpanded,
                        onClick = {
                            onlineExpanded = !onlineExpanded
                            if (onlineExpanded && onlineResults.isEmpty() && !onlineLoading) {
                                triggerTvOnlineSearch()
                            }
                        }
                    )
                }
                if (onlineExpanded) {
                    if (onlineLoading) {
                        item {
                            EmptyHint("Buscando subtítulos en OpenSubtitles…")
                        }
                    }
                    onlineResolvedTitle?.let { resolved ->
                        if (onlineResults.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Resultados para: $resolved (${onlineResults.size})",
                                    color = BixOrangeAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                    onlineError?.let { err ->
                        item {
                            EmptyHint(err)
                        }
                    }
                    items(onlineResults) { item ->
                        val isDownloadingThis = onlineApplyingId == item.id
                        TrackRow(
                            title = if (isDownloadingThis) "Descargando y aplicando…" else "${item.langLabel} · ${item.releaseName.take(34)}",
                            subtitle = if (item.releaseName.length > 34) item.releaseName else "OpenSubtitles (.srt UTF-8)",
                            isSelected = isDownloadingThis,
                            onClick = {
                                if (onlineApplyingId != null) return@TrackRow
                                onlineApplyingId = item.id
                                coroutineScope.launch {
                                    val file = TvOnlineSubtitleSearcher.downloadToCache(context, item)
                                    onlineApplyingId = null
                                    if (file != null) {
                                        engine.addExternalSubtitle(
                                            uri = android.net.Uri.fromFile(file).toString(),
                                            label = "${item.langLabel} · ${item.releaseName.take(24)}",
                                            language = item.langCode
                                        )
                                        engine.resume()
                                        android.widget.Toast.makeText(
                                            context,
                                            "Subtítulo activado (${item.langLabel})",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                        onDismiss()
                                    } else {
                                        android.widget.Toast.makeText(
                                            context,
                                            "No se pudo descargar ese subtítulo, prueba otro",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        )
                    }
                }
                item {
                    TrackRow(
                        title = "Cargar archivo externo…",
                        subtitle = ".srt · .vtt · .ass · .ttml",
                        isSelected = false,
                        onClick = {
                            subtitlePicker.launch(
                                arrayOf(
                                    "application/x-subrip",
                                    "text/vtt",
                                    "text/plain",
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        }
                    )
                }
                if (state.subtitles.isEmpty()) {
                    item {
                        EmptyHint("Este contenido no incluye subtítulos embebidos; puedes cargar uno externo.")
                    }
                }

                // ── SECCIÓN 5: BOTÓN DE CIERRE (BLINDAJE DE FOCO) ──
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                    TrackRow(
                        title = "✕ CERRAR PANEL",
                        subtitle = "Volver a la reproducción",
                        isSelected = false,
                        isLastItem = true,
                        onClick = { onDismiss() }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "BACK o AZUL: cerrar panel",
                        color = LelouchTextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        color = LelouchTextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
        color = LelouchTextMuted,
        fontSize = 12.sp,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
    )
}

/**
 * Fila enfocable optimizada para D-pad con retención estricta de límites.
 * El foco se dibuja con borde blanco brillante y fondo cian elevado.
 */
@Composable
private fun TrackRow(
    title: String,
    subtitle: String?,
    isSelected: Boolean,
    focusRequester: FocusRequester? = null,
    isFirstItem: Boolean = false,
    isLastItem: Boolean = false,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused }
            .onKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onKeyEvent false
                val code = keyEvent.nativeKeyEvent.keyCode
                when {
                    isFirstItem && code == KeyEvent.KEYCODE_DPAD_UP -> true
                    isLastItem && code == KeyEvent.KEYCODE_DPAD_DOWN -> true
                    code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT -> true
                    else -> false
                }
            }
            .clickable { onClick() }
            .background(
                color = when {
                    isFocused -> BixOrangeAccent
                    isSelected -> Color(0xFF14161F)
                    else -> Color.Transparent
                },
                shape = RoundedCornerShape(9.dp)
            )
            .border(
                width = if (isFocused) 2.5.dp else 1.dp,
                color = when {
                    isFocused -> Color.White
                    isSelected -> BixOrangeAccent.copy(alpha = 0.7f)
                    else -> Color(0xFF252938)
                },
                shape = RoundedCornerShape(9.dp)
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(
                    color = when {
                        isFocused -> Color.Black
                        isSelected -> BixOrangeAccent
                        else -> Color(0xFF252938)
                    },
                    shape = CircleShape
                )
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                color = when {
                    isFocused -> Color.Black
                    isSelected -> Color.White
                    else -> LelouchTextSecondary
                },
                fontSize = 15.sp,
                fontWeight = if (isFocused || isSelected) FontWeight.Bold else FontWeight.Medium
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = if (isFocused) Color.Black.copy(alpha = 0.8f) else LelouchTextMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}
