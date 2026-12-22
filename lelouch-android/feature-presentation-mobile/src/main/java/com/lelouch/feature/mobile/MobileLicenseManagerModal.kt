package com.lelouch.feature.mobile

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lelouch.core.network.license.AppLicenseAdminClient
import com.lelouch.core.network.license.AppLicenseRecord
import kotlinx.coroutines.launch

@Composable
fun MobileLicenseManagerModal(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var licenses by remember { mutableStateOf<List<AppLicenseRecord>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var userName by remember { mutableStateOf("") }
    var code by remember { mutableStateOf(AppLicenseAdminClient.generateCode("LEL")) }
    var maxDevices by remember { mutableIntStateOf(1) }
    var daysValid by remember { mutableStateOf<Int?>(30) } // null = sin vencimiento

    fun refresh() {
        scope.launch {
            isLoading = true
            errorMessage = null
            AppLicenseAdminClient.listLicenses()
                .onSuccess { licenses = it }
                .onFailure { errorMessage = it.localizedMessage ?: "Error al cargar licencias." }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0B10))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Cabecera
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF14151C))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Key, contentDescription = null, tint = Color(0xFFFF5722), modifier = Modifier.size(22.dp))
                    Column {
                        Text("Licencias Standalone", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                        Text("${licenses.size} códigos registrados en Supabase", color = Color(0xFF9CA3AF), fontSize = 11.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = { refresh() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar", tint = Color.White)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Formulario para crear nuevo código
                item(key = "create_form") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF14151C))
                            .border(1.dp, Color(0xFFFF5722).copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("CREAR NUEVO CÓDIGO DE ACCESO", color = Color(0xFFFF5722), fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)

                        OutlinedTextField(
                            value = userName,
                            onValueChange = { userName = it },
                            label = { Text("Nombre del usuario (ej. Juan)", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFFFF5722),
                                unfocusedBorderColor = Color(0xFF2D3142),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = code,
                                onValueChange = { code = it.uppercase() },
                                label = { Text("Código", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFFFF5722),
                                    unfocusedBorderColor = Color(0xFF2D3142),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )
                            Button(
                                onClick = { code = AppLicenseAdminClient.generateCode(userName) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF232635)),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
                            ) {
                                Text("🎲 Auto", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Selector de dispositivos máximos
                        Text("Dispositivos permitidos:", color = Color(0xFFD1D5DB), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 3, 5).forEach { count ->
                                val selected = maxDevices == count
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) Color(0xFFFF5722) else Color(0xFF1E202C))
                                        .clickable { maxDevices = count }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "$count",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        // Selector de vigencia
                        Text("Vigencia:", color = Color(0xFFD1D5DB), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val options: List<Pair<String, Int?>> = listOf(
                                "7d" to 7,
                                "15d" to 15,
                                "30d" to 30,
                                "90d" to 90,
                                "1 año" to 365,
                                "∞" to null
                            )
                            options.forEach { (label, days) ->
                                val selected = daysValid == days
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) Color(0xFFFF5722) else Color(0xFF1E202C))
                                        .clickable { daysValid = days }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (isSubmitting) return@Button
                                scope.launch {
                                    isSubmitting = true
                                    errorMessage = null
                                    AppLicenseAdminClient.createLicense(
                                        userName = userName,
                                        code = code,
                                        maxDevices = maxDevices,
                                        daysValid = daysValid
                                    ).onSuccess { created ->
                                        clipboard.setText(AnnotatedString(created.code))
                                        Toast.makeText(context, "Código ${created.code} creado y copiado", Toast.LENGTH_SHORT).show()
                                        userName = ""
                                        code = AppLicenseAdminClient.generateCode("LEL")
                                        refresh()
                                    }.onFailure { err ->
                                        errorMessage = err.localizedMessage ?: "Error al crear código."
                                    }
                                    isSubmitting = false
                                }
                            },
                            enabled = !isSubmitting && code.trim().length >= 3,
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5722)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (isSubmitting) "Guardando..." else "Crear y Copiar Código",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                if (errorMessage != null) {
                    item(key = "error_box") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF7F1D1D).copy(alpha = 0.5f))
                                .border(1.dp, Color(0xFFEF4444), RoundedCornerShape(10.dp))
                                .padding(12.dp)
                        ) {
                            Text(errorMessage.orEmpty(), color = Color(0xFFFCA5A5), fontSize = 12.sp)
                        }
                    }
                }

                if (isLoading) {
                    item(key = "loading") {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color(0xFFFF5722))
                        }
                    }
                } else if (licenses.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            "Aún no hay códigos creados. Crea el primero arriba.",
                            color = Color(0xFF9CA3AF),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    items(licenses, key = { it.id }) { lic ->
                        val expired = lic.isExpired()
                        val (statusLabel, statusColor) = when {
                            !lic.isActive -> "BLOQUEADA" to Color(0xFFEF4444)
                            expired -> "VENCIDA" to Color(0xFFF59E0B)
                            else -> "ACTIVA" to Color(0xFF22C55E)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF14151C))
                                .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(lic.userName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.clickable {
                                            clipboard.setText(AnnotatedString(lic.code))
                                            Toast.makeText(context, "Código ${lic.code} copiado", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Text(lic.code, color = Color(0xFFFF5722), fontWeight = FontWeight.Black, fontSize = 15.sp)
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copiar", tint = Color(0xFF9CA3AF), modifier = Modifier.size(14.dp))
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(statusColor.copy(alpha = 0.18f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(statusLabel, color = statusColor, fontWeight = FontWeight.Black, fontSize = 10.sp)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Devices, contentDescription = null, tint = Color(0xFF9CA3AF), modifier = Modifier.size(14.dp))
                                    Text(
                                        "Equipos: ${lic.devices.size}/${lic.maxDevices}",
                                        color = Color(0xFFD1D5DB),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    "Vence: ${lic.formattedExpiry()}",
                                    color = Color(0xFF9CA3AF),
                                    fontSize = 11.sp
                                )
                            }

                            if (lic.devices.isNotEmpty()) {
                                Text(
                                    text = lic.devices.joinToString(" • ") { it.deviceModel },
                                    color = Color(0xFF6B7280),
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Botones de administración rápida
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            AppLicenseAdminClient.extendDays(lic.id, lic.expiresAt, 30)
                                                .onSuccess {
                                                    Toast.makeText(context, "+30 días aplicados", Toast.LENGTH_SHORT).show()
                                                    refresh()
                                                }
                                                .onFailure { errorMessage = it.localizedMessage }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text("+30d", color = Color(0xFF22C55E), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                if (lic.devices.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                AppLicenseAdminClient.clearDevices(lic.id)
                                                    .onSuccess {
                                                        Toast.makeText(context, "Equipos liberados", Toast.LENGTH_SHORT).show()
                                                        refresh()
                                                    }
                                                    .onFailure { errorMessage = it.localizedMessage }
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Text("Liberar", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            AppLicenseAdminClient.setActive(lic.id, !lic.isActive)
                                                .onSuccess { refresh() }
                                                .onFailure { errorMessage = it.localizedMessage }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text(
                                        if (lic.isActive) "Pausar" else "Activar",
                                        color = if (lic.isActive) Color(0xFFF59E0B) else Color(0xFF22C55E),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Spacer(Modifier.weight(1f))

                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            AppLicenseAdminClient.deleteLicense(lic.id)
                                                .onSuccess {
                                                    Toast.makeText(context, "Licencia eliminada", Toast.LENGTH_SHORT).show()
                                                    refresh()
                                                }
                                                .onFailure { errorMessage = it.localizedMessage }
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
