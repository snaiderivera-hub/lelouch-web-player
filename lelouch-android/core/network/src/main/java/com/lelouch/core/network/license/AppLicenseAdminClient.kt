package com.lelouch.core.network.license

import com.lelouch.core.network.NetworkClient
import com.lelouch.core.network.security.ClientSecretVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

data class AppLicenseDevice(
    val id: String,
    val deviceId: String,
    val deviceModel: String,
    val lastSeenAt: String?
)

data class AppLicenseRecord(
    val id: String,
    val code: String,
    val userName: String,
    val maxDevices: Int,
    val expiresAt: String?,
    val isActive: Boolean,
    val createdAt: String?,
    val devices: List<AppLicenseDevice> = emptyList()
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        val expMs = parseIsoMillis(expiresAt) ?: return false
        return expMs <= nowMs
    }

    fun formattedExpiry(): String {
        val expMs = parseIsoMillis(expiresAt) ?: return "Sin vencimiento"
        val fmt = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        return fmt.format(Date(expMs))
    }

    companion object {
        fun parseIsoMillis(raw: String?): Long? {
            if (raw.isNullOrBlank() || raw == "null") return null
            val cleaned = raw.trim().replace("Z", "+0000")
            val patterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSSSSSZ",
                "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
                "yyyy-MM-dd'T'HH:mm:ssZ",
                "yyyy-MM-dd'T'HH:mm:ss"
            )
            // Normalizar offset +00:00 -> +0000 para API 24+ SimpleDateFormat
            val normalized = Regex("([+-]\\d{2}):(\\d{2})$").replace(cleaned, "$1$2")
            for (pattern in patterns) {
                try {
                    val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    val parsed = fmt.parse(normalized)
                    if (parsed != null) return parsed.time
                } catch (_: Exception) {}
            }
            return null
        }
    }
}

/**
 * Cliente administrativo de licencias Standalone (exclusivo de tu APK personal).
 * Opera directamente contra las tablas `app_licenses` y `app_license_devices` en Supabase.
 */
object AppLicenseAdminClient {

    private val client by lazy { NetworkClient.createOkHttpClient() }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun baseUrl(): String = ClientSecretVault.supabaseBaseUrl().trimEnd('/')
    private fun apiKey(): String = ClientSecretVault.supabaseKey()

    fun generateCode(userName: String): String {
        val prefix = userName
            .uppercase(Locale.US)
            .replace(Regex("[^A-Z0-9]"), "")
            .take(5)
            .ifBlank { "LEL" }
        val num = Random.nextInt(1000, 9999)
        return "$prefix-$num"
    }

    suspend fun listLicenses(): Result<List<AppLicenseRecord>> = withContext(Dispatchers.IO) {
        try {
            val base = baseUrl()
            val key = apiKey()
            if (base.isBlank() || key.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Supabase no configurado."))
            }
            val url = "$base/rest/v1/app_licenses?select=id,code,user_name,max_devices,expires_at,is_active,created_at,app_license_devices(id,device_id,device_model,last_seen_at)&order=created_at.desc"
            val req = Request.Builder()
                .url(url)
                .get()
                .addHeader("apikey", key)
                .addHeader("Authorization", "Bearer $key")
                .build()

            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            if (res.code == 404 || body.contains("app_licenses")) {
                                "Ejecuta primero supabase_app_licenses.sql en tu Supabase (HTTP ${res.code})."
                            } else {
                                "Error HTTP ${res.code} al leer licencias."
                            }
                        )
                    )
                }
                val arr = JSONArray(body)
                val result = ArrayList<AppLicenseRecord>(arr.length())
                for (i in 0 until arr.length()) {
                    result.add(parseRecord(arr.getJSONObject(i)))
                }
                Result.success(result)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createLicense(
        userName: String,
        code: String,
        maxDevices: Int,
        daysValid: Int?
    ): Result<AppLicenseRecord> = withContext(Dispatchers.IO) {
        try {
            val base = baseUrl()
            val key = apiKey()
            val cleanCode = code.trim().uppercase(Locale.US)
            val cleanUser = userName.trim().ifBlank { "Usuario" }
            if (cleanCode.length < 3) {
                return@withContext Result.failure(IllegalArgumentException("El código debe tener al menos 3 caracteres."))
            }

            val payload = JSONObject().apply {
                put("code", cleanCode)
                put("user_name", cleanUser)
                put("max_devices", maxDevices.coerceIn(1, 50))
                put("is_active", true)
                if (daysValid != null && daysValid > 0) {
                    val expMs = System.currentTimeMillis() + daysValid.toLong() * 86_400_000L
                    put("expires_at", toIsoUtc(expMs))
                } else {
                    put("expires_at", JSONObject.NULL)
                }
            }

            val req = Request.Builder()
                .url("$base/rest/v1/app_licenses")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .addHeader("apikey", key)
                .addHeader("Authorization", "Bearer $key")
                .addHeader("Prefer", "return=representation")
                .build()

            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val msg = if (res.code == 409 || body.contains("duplicate", ignoreCase = true)) {
                        "Ese código ya existe. Usa otro código."
                    } else {
                        "No se pudo crear la licencia (HTTP ${res.code})."
                    }
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val arr = JSONArray(body)
                if (arr.length() == 0) {
                    return@withContext Result.failure(IllegalStateException("Respuesta vacía al crear licencia."))
                }
                Result.success(parseRecord(arr.getJSONObject(0)))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setActive(licenseId: String, active: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        patchLicense(licenseId, JSONObject().put("is_active", active))
    }

    suspend fun extendDays(licenseId: String, currentExpiresAt: String?, addDays: Int): Result<Unit> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val baseTime = (AppLicenseRecord.parseIsoMillis(currentExpiresAt) ?: now).coerceAtLeast(now)
        val newExp = baseTime + addDays.toLong() * 86_400_000L
        patchLicense(
            licenseId,
            JSONObject()
                .put("expires_at", toIsoUtc(newExp))
                .put("is_active", true)
        )
    }

    suspend fun clearDevices(licenseId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${baseUrl()}/rest/v1/app_license_devices?license_id=eq.${encode(licenseId)}")
                .delete()
                .addHeader("apikey", apiKey())
                .addHeader("Authorization", "Bearer ${apiKey()}")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) Result.failure(IllegalStateException("Error HTTP ${res.code}"))
                else Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteLicense(licenseId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${baseUrl()}/rest/v1/app_licenses?id=eq.${encode(licenseId)}")
                .delete()
                .addHeader("apikey", apiKey())
                .addHeader("Authorization", "Bearer ${apiKey()}")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) Result.failure(IllegalStateException("Error HTTP ${res.code}"))
                else Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun patchLicense(licenseId: String, payload: JSONObject): Result<Unit> {
        return try {
            val req = Request.Builder()
                .url("${baseUrl()}/rest/v1/app_licenses?id=eq.${encode(licenseId)}")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .addHeader("apikey", apiKey())
                .addHeader("Authorization", "Bearer ${apiKey()}")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) Result.failure(IllegalStateException("Error HTTP ${res.code}"))
                else Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseRecord(obj: JSONObject): AppLicenseRecord {
        val devicesArr = obj.optJSONArray("app_license_devices")
        val devices = mutableListOf<AppLicenseDevice>()
        if (devicesArr != null) {
            for (i in 0 until devicesArr.length()) {
                val d = devicesArr.optJSONObject(i) ?: continue
                devices.add(
                    AppLicenseDevice(
                        id = d.optString("id"),
                        deviceId = d.optString("device_id"),
                        deviceModel = d.optString("device_model", "Android"),
                        lastSeenAt = d.optString("last_seen_at").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
        return AppLicenseRecord(
            id = obj.optString("id"),
            code = obj.optString("code"),
            userName = obj.optString("user_name", "Usuario"),
            maxDevices = obj.optInt("max_devices", 1),
            expiresAt = obj.optString("expires_at").takeIf { it.isNotBlank() && it != "null" },
            isActive = obj.optBoolean("is_active", true),
            createdAt = obj.optString("created_at").takeIf { it.isNotBlank() && it != "null" },
            devices = devices
        )
    }

    private fun toIsoUtc(millis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(millis))
    }

    private fun encode(raw: String): String = try {
        URLEncoder.encode(raw, "UTF-8")
    } catch (_: Exception) {
        raw
    }
}
