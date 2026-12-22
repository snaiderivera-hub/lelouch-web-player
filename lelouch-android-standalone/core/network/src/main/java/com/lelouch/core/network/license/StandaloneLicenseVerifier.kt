package com.lelouch.core.network.license

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.lelouch.core.network.NetworkClient
import com.lelouch.core.network.security.ClientSecretVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

sealed interface LicenseCheckResult {
    data class Authorized(
        val code: String,
        val userName: String,
        val expiresAt: String?,
        val devicesUsed: Int,
        val maxDevices: Int
    ) : LicenseCheckResult

    data class Denied(val message: String) : LicenseCheckResult
}

/**
 * Validador de código de acceso para la APK Standalone.
 * Llama únicamente al RPC `verify_app_license` en Supabase usando el ANDROID_ID del equipo.
 */
object StandaloneLicenseVerifier {

    private const val PREFS = "lelouch_standalone_license"
    private const val KEY_CODE = "license_code"
    private const val KEY_USER = "license_user"
    private const val KEY_EXPIRES = "license_expires"
    private const val KEY_LAST_OK = "license_last_ok_ms"
    private const val KEY_USED = "license_devices_used"
    private const val KEY_MAX = "license_max_devices"
    private const val OFFLINE_GRACE_MS = 24L * 60L * 60L * 1000L

    private val client by lazy { NetworkClient.createOkHttpClient() }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun getSavedCode(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString(KEY_CODE, "").orEmpty().trim()
    }

    @SuppressLint("HardwareIds")
    fun getDeviceId(context: Context): String {
        val raw = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().trim()
        return raw.ifBlank { "${Build.BRAND}_${Build.MODEL}_${Build.DEVICE}" }
    }

    fun getDeviceModel(): String {
        val brand = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        return if (model.startsWith(brand, ignoreCase = true)) model else "$brand $model".trim()
    }

    suspend fun verifySavedOnStartup(context: Context): LicenseCheckResult {
        val savedCode = getSavedCode(context)
        if (savedCode.isBlank()) {
            return LicenseCheckResult.Denied("")
        }
        return verifyCode(context, savedCode, allowOfflineGrace = true)
    }

    suspend fun verifyCode(
        context: Context,
        rawCode: String,
        allowOfflineGrace: Boolean = false
    ): LicenseCheckResult = withContext(Dispatchers.IO) {
        val cleanCode = rawCode.trim().uppercase(Locale.US)
        if (cleanCode.length < 3) {
            return@withContext LicenseCheckResult.Denied("Ingresa un código de acceso válido.")
        }

        val base = ClientSecretVault.licenseRpcBaseUrl().trimEnd('/')
        val key = ClientSecretVault.licenseRpcKey()
        if (base.isBlank() || key.isBlank()) {
            return@withContext LicenseCheckResult.Denied("Servicio de licencias no configurado.")
        }

        val payload = JSONObject().apply {
            put("p_code", cleanCode)
            put("p_device_id", getDeviceId(context))
            put("p_device_model", getDeviceModel())
        }

        try {
            val req = Request.Builder()
                .url("$base/rest/v1/rpc/verify_app_license")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .addHeader("apikey", key)
                .addHeader("Authorization", "Bearer $key")
                .build()

            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    if (allowOfflineGrace) {
                        checkOfflineGrace(context, cleanCode)?.let { return@withContext it }
                    }
                    return@withContext LicenseCheckResult.Denied(
                        "No se pudo verificar el código (HTTP ${res.code}). Verifica tu conexión."
                    )
                }

                val json = JSONObject(body)
                val valid = json.optBoolean("valid", false)
                if (valid) {
                    val userName = json.optString("user_name", "Usuario")
                    val expiresAt = json.optString("expires_at").takeIf { it.isNotBlank() && it != "null" }
                    val used = json.optInt("devices_used", 1)
                    val max = json.optInt("max_devices", 1)
                    saveAuthorized(context, cleanCode, userName, expiresAt, used, max)
                    LicenseCheckResult.Authorized(
                        code = cleanCode,
                        userName = userName,
                        expiresAt = expiresAt,
                        devicesUsed = used,
                        maxDevices = max
                    )
                } else {
                    val reason = json.optString("reason", "")
                    if (reason in listOf("NOT_FOUND", "INACTIVE", "EXPIRED", "DEVICE_LIMIT")) {
                        clearSaved(context)
                    }
                    val msg = json.optString("message", "Código inválido o vencido.")
                    LicenseCheckResult.Denied(msg)
                }
            }
        } catch (_: Exception) {
            if (allowOfflineGrace) {
                checkOfflineGrace(context, cleanCode)?.let { return@withContext it }
            }
            LicenseCheckResult.Denied("Sin conexión a internet para validar tu código de acceso.")
        }
    }

    private fun saveAuthorized(
        context: Context,
        code: String,
        userName: String,
        expiresAt: String?,
        used: Int,
        max: Int
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_CODE, code)
            .putString(KEY_USER, userName)
            .putString(KEY_EXPIRES, expiresAt.orEmpty())
            .putLong(KEY_LAST_OK, System.currentTimeMillis())
            .putInt(KEY_USED, used)
            .putInt(KEY_MAX, max)
            .apply()
    }

    fun clearSaved(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun checkOfflineGrace(context: Context, expectedCode: String): LicenseCheckResult.Authorized? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_CODE, "").orEmpty()
        if (!saved.equals(expectedCode, ignoreCase = true)) return null
        val lastOk = prefs.getLong(KEY_LAST_OK, 0L)
        val now = System.currentTimeMillis()
        if (lastOk <= 0L || (now - lastOk) > OFFLINE_GRACE_MS) return null
        val expiresRaw = prefs.getString(KEY_EXPIRES, "").orEmpty().takeIf { it.isNotBlank() }
        if (expiresRaw != null) {
            val expMs = parseIsoMillis(expiresRaw)
            if (expMs != null && expMs <= now) return null
        }
        return LicenseCheckResult.Authorized(
            code = saved,
            userName = prefs.getString(KEY_USER, "Usuario").orEmpty(),
            expiresAt = expiresRaw,
            devicesUsed = prefs.getInt(KEY_USED, 1),
            maxDevices = prefs.getInt(KEY_MAX, 1)
        )
    }

    private fun parseIsoMillis(raw: String): Long? {
        val normalized = Regex("([+-]\\d{2}):(\\d{2})$").replace(raw.trim().replace("Z", "+0000"), "$1$2")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSSZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ssZ"
        )
        for (p in patterns) {
            try {
                val fmt = SimpleDateFormat(p, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                val parsed = fmt.parse(normalized)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {}
        }
        return null
    }
}
