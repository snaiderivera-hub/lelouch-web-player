package com.lelouch.feature.mobile

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.ui.AspectRatioFrameLayout
import com.lelouch.core.designsystem.LelouchBorder
import com.lelouch.core.designsystem.LelouchCyanAccent
import com.lelouch.core.designsystem.LelouchSurface
import com.lelouch.core.designsystem.LelouchSurfaceVariant
import com.lelouch.core.designsystem.LelouchTextMuted
import com.lelouch.core.designsystem.LelouchTextPrimary
import com.lelouch.core.designsystem.LelouchTextSecondary
import com.lelouch.core.player.AUTO_VIDEO_TRACK_ID
import com.lelouch.core.player.LelouchPlayerEngine

/**
 * FASE 36 & 37 · Hoja inferior de pistas y formato de pantalla para móvil/tablet.
 *
 * Permite cambiar:
 * 1. Modo de Pantalla (Ajustar / Llenar Zoom / Estirar 16:9)
 * 2. Calidad de video (o Auto)
 * 3. Pista de audio
 * 4. Subtítulos embebidos o externos
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MobileTracksSheet(
    engine: LelouchPlayerEngine,
    contentTitle: String = "",
    currentResizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
    onResizeModeChanged: ((Int) -> Unit)? = null,
    onPickingSubtitleChanged: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val state by engine.trackSelection.collectAsState()
    val videoInfo by engine.videoTrackInfo.collectAsState()
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()

    var showOnlineSearch by remember { mutableStateOf(false) }
    var onlineQuery by remember(contentTitle) {
        mutableStateOf(OnlineSubtitleSearcher.cleanTitleForSearch(contentTitle))
    }
    var onlineLoading by remember { mutableStateOf(false) }
    var onlineApplyingId by remember { mutableStateOf<String?>(null) }
    var onlineResolvedTitle by remember { mutableStateOf<String?>(null) }
    var onlineResults by remember { mutableStateOf<List<OnlineSubtitleResult>>(emptyList()) }
    var onlineError by remember { mutableStateOf<String?>(null) }

    fun triggerOnlineSearch(q: String) {
        if (q.isBlank()) return
        onlineLoading = true
        onlineError = null
        coroutineScope.launch {
            val (resolved, list) = OnlineSubtitleSearcher.search(q)
            onlineResolvedTitle = resolved
            onlineResults = list
            onlineLoading = false
            if (list.isEmpty()) {
                onlineError = "No se encontraron subtítulos para «$q». Prueba con el título en inglés o sin año."
            }
        }
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        onPickingSubtitleChanged(false)
        if (uri != null) {
            try {
                // Copiar a archivo local en cacheDir para evitar SecurityException o URIs content:// sin extensión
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
                val cacheFile = java.io.File(context.cacheDir, "ext_sub_${System.currentTimeMillis()}.$safeExt")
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
            } catch (e: Exception) {
                android.util.Log.e("MobileTracksSheet", "Error cargando subtítulo: ${e.message}", e)
                android.widget.Toast.makeText(context, "No se pudo cargar el subtítulo", android.widget.Toast.LENGTH_SHORT).show()
            }
        } else {
            engine.resume()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LelouchSurface,
        contentColor = LelouchTextPrimary,
        dragHandle = { BottomSheetDefaults.DragHandle(color = LelouchBorder) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "Configuración de Pantalla y Pistas",
                color = LelouchCyanAccent,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(16.dp))

            // ── MODO DE PANTALLA (FORMATO) ──
            MobileSectionTitle("Modo de Pantalla")
            MobileTrackRow(
                title = "Ajustar (Original)",
                subtitle = "Mantiene proporción original con barras",
                isSelected = currentResizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT,
                onClick = { onResizeModeChanged?.invoke(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
            )
            MobileTrackRow(
                title = "Llenar Pantalla (Zoom)",
                subtitle = "Ocupa toda la pantalla recortando bordes suaves",
                isSelected = currentResizeMode == AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                onClick = { onResizeModeChanged?.invoke(AspectRatioFrameLayout.RESIZE_MODE_ZOOM) }
            )
            MobileTrackRow(
                title = "Estirar a Pantalla Completa (16:9)",
                subtitle = "Estira al 100% sin barras negras ni recortes",
                isSelected = currentResizeMode == AspectRatioFrameLayout.RESIZE_MODE_FILL,
                onClick = { onResizeModeChanged?.invoke(AspectRatioFrameLayout.RESIZE_MODE_FILL) }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // ── CALIDAD DE VIDEO ──
            val currentQualitySummary = buildString {
                append("Reproduciendo: ")
                append(videoInfo.resolutionLabel)
                if (videoInfo.width > 0 && videoInfo.height > 0) {
                    append(" (${videoInfo.width}x${videoInfo.height})")
                }
                if (videoInfo.bitrate > 0) {
                    append(" · ${videoInfo.bitrate / 1000} kbps")
                }
            }
            MobileSectionTitle("Calidad de video")
            Text(
                text = currentQualitySummary,
                color = LelouchCyanAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            MobileTrackRow(
                title = "Auto (máxima disponible)",
                subtitle = "Ajusta la resolución automáticamente sin límite",
                isSelected = state.autoVideoSelected && state.maxVideoHeightCap == null,
                onClick = { engine.setVideoQualityCap(null) }
            )
            state.video.forEach { track ->
                MobileTrackRow(
                    title = track.label,
                    subtitle = track.secondaryLabel,
                    isSelected = !state.autoVideoSelected && state.maxVideoHeightCap == null && track.isSelected,
                    onClick = { engine.selectVideoTrack(track.id) }
                )
            }
            listOf(
                Triple(720, 2_500_000, "Máx 720p HD (2.5 Mbps)"),
                Triple(480, 1_200_000, "Máx 480p SD (1.2 Mbps)"),
                Triple(360, 700_000, "Máx 360p Ahorro (700 kbps)")
            ).forEach { (heightCap, bitrateCap, label) ->
                MobileTrackRow(
                    title = label,
                    subtitle = "Reduce consumo y cortes en streams multi-calidad (HLS)",
                    isSelected = state.maxVideoHeightCap == heightCap,
                    onClick = { engine.setVideoQualityCap(heightCap, bitrateCap) }
                )
            }
            if (state.video.size <= 1) {
                Text(
                    text = "Nota: este stream solo entrega 1 pista fija desde el servidor; si el canal tuviera múltiples variantes HLS, el límite aplicado bajará la calidad al instante.",
                    color = LelouchTextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // ── AUDIO ──
            Spacer(modifier = Modifier.height(14.dp))
            MobileSectionTitle("Audio / Idioma")
            if (state.audio.isNotEmpty()) {
                state.audio.forEach { track ->
                    MobileTrackRow(
                        title = track.label,
                        subtitle = track.secondaryLabel,
                        isSelected = track.isSelected,
                        onClick = { engine.selectAudioTrack(track.id) }
                    )
                }
            } else {
                MobileTrackRow(
                    title = "Pista Principal (Original / Estéreo)",
                    subtitle = "Audio nativo predeterminado del stream",
                    isSelected = true,
                    onClick = {}
                )
            }

            // ── SUBTÍTULOS ──
            Spacer(modifier = Modifier.height(14.dp))
            MobileSectionTitle("Subtítulos")
            MobileTrackRow(
                title = "Desactivados",
                subtitle = null,
                isSelected = !state.subtitlesEnabled,
                onClick = { engine.selectSubtitleTrack(null) }
            )
            state.subtitles.forEach { track ->
                MobileTrackRow(
                    title = track.label,
                    subtitle = track.secondaryLabel,
                    isSelected = state.subtitlesEnabled && track.isSelected,
                    onClick = { engine.selectSubtitleTrack(track.id) }
                )
            }
            MobileTrackRow(
                title = "🔍 Buscar subtítulos online…",
                subtitle = "Busca y aplica .srt en Español/Inglés sin salir de la película",
                isSelected = showOnlineSearch,
                onClick = {
                    val next = !showOnlineSearch
                    showOnlineSearch = next
                    if (next && onlineResults.isEmpty() && !onlineLoading && onlineQuery.isNotBlank()) {
                        triggerOnlineSearch(onlineQuery)
                    }
                }
            )
            if (showOnlineSearch) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 8.dp)
                        .background(LelouchSurfaceVariant, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = onlineQuery,
                            onValueChange = { onlineQuery = it },
                            singleLine = true,
                            placeholder = { Text("Título de película o serie…", fontSize = 12.sp, color = LelouchTextMuted) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = LelouchCyanAccent,
                                unfocusedBorderColor = LelouchBorder
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { triggerOnlineSearch(onlineQuery) },
                            enabled = !onlineLoading && onlineQuery.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = LelouchCyanAccent, contentColor = Color.Black)
                        ) {
                            Text("Buscar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (onlineLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = LelouchCyanAccent)
                            Text("Buscando en OpenSubtitles…", color = LelouchTextSecondary, fontSize = 12.sp)
                        }
                    }

                    onlineResolvedTitle?.let { resolved ->
                        if (onlineResults.isNotEmpty()) {
                            Text(
                                text = "Resultados para: $resolved (${onlineResults.size})",
                                color = LelouchCyanAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    onlineError?.let { err ->
                        Text(text = err, color = Color(0xFFFF8A80), fontSize = 11.sp)
                    }

                    onlineResults.forEach { item ->
                        val isDownloadingThis = onlineApplyingId == item.id
                        MobileTrackRow(
                            title = if (isDownloadingThis) "Descargando y aplicando…" else "${item.langLabel} · ${item.releaseName.take(36)}",
                            subtitle = if (item.releaseName.length > 36) item.releaseName else "OpenSubtitles (.srt UTF-8)",
                            isSelected = isDownloadingThis,
                            onClick = {
                                if (onlineApplyingId != null) return@MobileTrackRow
                                onlineApplyingId = item.id
                                coroutineScope.launch {
                                    val file = OnlineSubtitleSearcher.downloadToCache(context, item)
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
                                            "No se pudo descargar ese subtítulo, prueba otro resultado",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        )
                    }
                }
            }

            MobileTrackRow(
                title = "Cargar archivo externo…",
                subtitle = ".srt · .vtt · .ass · .ttml",
                isSelected = false,
                onClick = {
                    onPickingSubtitleChanged(true)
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
    }
}

@Composable
private fun MobileSectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        color = LelouchTextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun MobileTrackRow(
    title: String,
    subtitle: String?,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .background(
                color = if (isSelected) LelouchSurfaceVariant else Color.Transparent,
                shape = RoundedCornerShape(9.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(
                    color = if (isSelected) LelouchCyanAccent else LelouchBorder,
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
                color = if (isSelected) LelouchTextPrimary else LelouchTextSecondary,
                fontSize = 15.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
            if (!subtitle.isNullOrBlank()) {
                Text(text = subtitle, color = LelouchTextMuted, fontSize = 11.sp)
            }
        }
    }
}
