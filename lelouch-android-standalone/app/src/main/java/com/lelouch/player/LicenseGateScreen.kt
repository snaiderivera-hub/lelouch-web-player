package com.lelouch.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lelouch.core.network.license.LicenseCheckResult
import com.lelouch.core.network.license.StandaloneLicenseVerifier
import kotlinx.coroutines.launch

@Composable
fun LicenseGateScreen(
    initialError: String? = null,
    onAuthorized: (LicenseCheckResult.Authorized) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var code by remember { mutableStateOf("") }
    var isVerifying by remember { mutableStateOf(false) }
    var errorMessage by remember(initialError) { mutableStateOf(initialError?.takeIf { it.isNotBlank() }) }
    val deviceModel = remember { StandaloneLicenseVerifier.getDeviceModel() }

    fun submit() {
        if (isVerifying) return
        val clean = code.trim()
        if (clean.length < 3) {
            errorMessage = "Ingresa tu código de acceso."
            return
        }
        scope.launch {
            isVerifying = true
            errorMessage = null
            when (val res = StandaloneLicenseVerifier.verifyCode(context, clean, allowOfflineGrace = false)) {
                is LicenseCheckResult.Authorized -> onAuthorized(res)
                is LicenseCheckResult.Denied -> errorMessage = res.message.ifBlank { "Código inválido." }
            }
            isVerifying = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B10))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF14151C))
                .border(1.5.dp, Color(0xFFFF5722).copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFFF5722).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color(0xFFFF5722),
                    modifier = Modifier.size(30.dp)
                )
            }

            Text(
                text = "LELOUCH PLAYER",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp
            )

            Text(
                text = "Ingresa tu código de acceso para activar este dispositivo.",
                color = Color(0xFF9CA3AF),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase() },
                label = { Text("Código de acceso (ej. JUAN-4821)") },
                singleLine = true,
                enabled = !isVerifying,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFFFF5722),
                    unfocusedBorderColor = Color(0xFF2D3142),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = Color(0xFFFF5722),
                    unfocusedLabelColor = Color(0xFF9CA3AF)
                )
            )

            if (!errorMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF7F1D1D).copy(alpha = 0.45f))
                        .border(1.dp, Color(0xFFEF4444), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Button(
                onClick = { submit() },
                enabled = !isVerifying && code.trim().length >= 3,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5722)),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isVerifying) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Verificando código...", color = Color.White, fontWeight = FontWeight.Bold)
                } else {
                    Text("Activar Acceso", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }

            Text(
                text = "Equipo: $deviceModel",
                color = Color(0xFF6B7280),
                fontSize = 11.sp
            )
        }
    }
}
