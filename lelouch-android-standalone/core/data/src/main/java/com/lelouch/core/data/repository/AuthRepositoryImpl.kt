package com.lelouch.core.data.repository

import com.lelouch.core.data.preferences.UserPreferencesDataSource
import com.lelouch.core.data.preferences.isRetiredCustomSource
import com.lelouch.core.domain.repository.AuthRepository
import com.lelouch.core.model.SourceConfig
import com.lelouch.core.model.SourceType
import com.lelouch.core.network.NetworkClient
import com.lelouch.core.network.security.ClientSecretVault
import com.lelouch.core.network.sync.CategoryFilterSyncManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class AuthRepositoryImpl(
    private val preferencesDataSource: UserPreferencesDataSource,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build(),
    private val supabaseBaseUrl: String = ClientSecretVault.supabaseBaseUrl()
) : AuthRepository {

    private val supabaseKey: String
        get() = ClientSecretVault.supabaseKey()

    override var isLastSyncFromCache: Boolean = false
        private set

    private val json = Json { ignoreUnknownKeys = true }

    override fun getActiveSource(): Flow<SourceConfig?> {
        return preferencesDataSource.activeSource
    }

    override fun getAllSources(): Flow<List<SourceConfig>> {
        return preferencesDataSource.allSources
    }

    override suspend fun saveSource(source: SourceConfig) {
        preferencesDataSource.saveActiveSource(source)
    }

    override suspend fun activateSource(sourceId: String): SourceConfig? {
        return preferencesDataSource.setActiveSource(sourceId)
    }

    override suspend fun removeSource(sourceId: String) {
        // Versión Standalone: eliminación 100% local sin peticiones a Supabase
        preferencesDataSource.removeSource(sourceId)
    }

    override suspend fun validateXtream(
        serverUrl: String,
        user: String,
        pass: String,
        customName: String?
    ): Result<SourceConfig> = withContext(Dispatchers.IO) {
        try {
            var effectiveServerUrl = serverUrl
            val api = try {
                NetworkClient.createXtreamApiService(effectiveServerUrl)
            } catch (initErr: Exception) {
                if (effectiveServerUrl.startsWith("https://", ignoreCase = true)) {
                    effectiveServerUrl = "http://" + effectiveServerUrl.substring(8)
                    NetworkClient.createXtreamApiService(effectiveServerUrl)
                } else throw initErr
            }

            val response = try {
                api.authenticate(user, pass)
            } catch (authErr: Exception) {
                // Si el servidor falla con error TLS/SSL o handshake, reintentar automáticamente con http://
                val isTlsError = authErr is javax.net.ssl.SSLException ||
                    authErr.message?.contains("TLS", ignoreCase = true) == true ||
                    authErr.message?.contains("SSL", ignoreCase = true) == true ||
                    authErr.message?.contains("handshake", ignoreCase = true) == true
                if (isTlsError && effectiveServerUrl.startsWith("https://", ignoreCase = true)) {
                    effectiveServerUrl = "http://" + effectiveServerUrl.substring(8)
                    val fallbackApi = NetworkClient.createXtreamApiService(effectiveServerUrl)
                    fallbackApi.authenticate(user, pass)
                } else {
                    throw authErr
                }
            }
            val userInfo = response.userInfo ?: return@withContext Result.failure(
                IllegalArgumentException("Respuesta inválida del servidor IPTV")
            )

            if (!userInfo.status.trim().equals("Active", ignoreCase = true)) {
                return@withContext Result.failure(
                    IllegalStateException("La cuenta no está activa (Estado: ${userInfo.status})")
                )
            }

            val activeCons = userInfo.activeCons.toIntOrNull() ?: 0
            val maxCons = userInfo.maxConnections.toIntOrNull() ?: 1

            val listName = customName.takeIf { !it.isNullOrBlank() } ?: "Xtream: $user (${effectiveServerUrl.replace("http://", "").replace("https://", "").take(16)})"

            val source = SourceConfig(
                id = "xtream_${user.hashCode()}_${effectiveServerUrl.hashCode()}",
                name = listName,
                serverUrl = effectiveServerUrl.trimEnd('/'),
                username = user.trim(),
                password = pass.trim(),
                type = SourceType.XTREAM,
                maxConnections = maxCons,
                activeConnections = activeCons,
                expireDate = userInfo.expDate,
                isTrial = userInfo.isTrial == "1",
                isActive = true
            )

            saveSource(source)
            activateSource(source.id)
            saveToCloudPlaylists(source)
            Result.success(source)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addSourceFromUrl(
        rawUrl: String,
        customName: String?
    ): Result<SourceConfig> = withContext(Dispatchers.IO) {
        try {
            val parsed = com.lelouch.core.data.util.SmartUrlParser.parse(rawUrl, customName)
            if (parsed.type == SourceType.XTREAM) {
                return@withContext validateXtream(parsed.serverUrl, parsed.username, parsed.password, parsed.suggestedName)
            } else {
                val source = SourceConfig(
                    id = "m3u_${System.currentTimeMillis()}",
                    name = parsed.suggestedName,
                    serverUrl = parsed.serverUrl,
                    username = parsed.username,
                    password = parsed.password,
                    type = SourceType.M3U,
                    isActive = true,
                    accessToken = parsed.token
                )
                saveSource(source)
                activateSource(source.id)
                saveToCloudPlaylists(source)
                return@withContext Result.success(source)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun saveToCloudPlaylists(source: SourceConfig) {
        // Versión Standalone: no envía listas a Supabase.
    }

    override suspend fun syncCloudSources(): List<SourceConfig> = withContext(Dispatchers.IO) {
        // Versión Standalone: las listas se gestionan 100% en local.
        isLastSyncFromCache = false
        val currentSources = preferencesDataSource.allSources.first()
        if (currentSources.isNotEmpty() && currentSources.none { it.isActive }) {
            val activated = currentSources.mapIndexed { idx, s -> s.copy(isActive = idx == 0) }
            preferencesDataSource.saveAllSources(activated)
            preferencesDataSource.setActiveSource(activated.first().id)
            return@withContext activated
        }
        return@withContext currentSources
    }

    override suspend fun refreshAllSourcesStatus(): List<SourceConfig> = withContext(Dispatchers.IO) {
        val currentSources = preferencesDataSource.allSources.first()
        if (currentSources.isEmpty()) return@withContext emptyList()

        val updatedSources = currentSources.map { src ->
            if (src.type == SourceType.XTREAM && src.serverUrl.isNotBlank() && src.username.isNotBlank() && src.password.isNotBlank()) {
                try {
                    val cleanBase = src.serverUrl.trimEnd('/')
                    val apiService = NetworkClient.createXtreamApiService(cleanBase, httpClient)
                    val response = apiService.authenticate(src.username, src.password)
                    val userInfo = response.userInfo
                    if (userInfo != null) {
                        val maxCons = userInfo.maxConnections.toIntOrNull() ?: src.maxConnections
                        val activeCons = userInfo.activeCons.toIntOrNull() ?: src.activeConnections
                        val expDate = userInfo.expDate?.takeIf { it.isNotBlank() && it != "null" } ?: src.expireDate
                        val isTrial = userInfo.isTrial == "1"
                        src.copy(
                            maxConnections = maxCons,
                            activeConnections = activeCons,
                            expireDate = expDate,
                            isTrial = isTrial
                        )
                    } else {
                        src
                    }
                } catch (_: Exception) {
                    src
                }
            } else {
                src
            }
        }

        preferencesDataSource.saveAllSources(updatedSources)
        val activeUpdated = updatedSources.firstOrNull { it.isActive }
        if (activeUpdated != null) {
            preferencesDataSource.saveActiveSource(activeUpdated)
        }
        return@withContext updatedSources
    }

    override suspend fun logout() {
        preferencesDataSource.clearSession()
    }

    /** Identidad de una fuente para reconciliar nube y dispositivo sin depender del id. */
    private fun sourceKey(serverUrl: String, username: String): String =
        serverUrl.trimEnd('/') + "|" + username.trim().lowercase()

    /** Codificación de un valor para un filtro PostgREST (`eq.<valor>`). */
    private fun encode(value: String): String = java.net.URLEncoder.encode(value, "UTF-8")
}
