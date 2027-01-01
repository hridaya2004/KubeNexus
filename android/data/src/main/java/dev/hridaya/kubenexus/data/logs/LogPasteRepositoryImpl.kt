package dev.hridaya.kubenexus.data.logs

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.data.source.local.readablePreferences
import dev.hridaya.kubenexus.domain.logs.LogPasteProvider
import dev.hridaya.kubenexus.domain.logs.LogPasteRepository
import dev.hridaya.kubenexus.domain.logs.LogPasteSettings
import dev.hridaya.kubenexus.domain.logs.PasteApi
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** What one upload sends, and how the paste's URL is read from the answer. */
internal class PasteRequest(
    val url: String,
    val contentType: String,
    val body: String,
    val linkOf: (String) -> String?,
)

/**
 * [LogPasteRepository] over the APIs of dpaste (https://docs.dpaste.org/api/), pinnwand
 * (https://pinnwand.readthedocs.io), rustbin and wastebin (https://github.com/matze/wastebin)
 * servers. A paste is shown to anyone with its link.
 */
internal class LogPasteRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val dispatcherProvider: DispatcherProvider,
) : LogPasteRepository {

    override val settings: Flow<LogPasteSettings> = dataStore.readablePreferences
        .map { preferences ->
            LogPasteSettings.of(
                providers = preferences[KEY_PROVIDERS].orEmpty().split(SEPARATOR)
                    .mapNotNull(::decode),
                selected = preferences[KEY_PROVIDER]?.let(::decode),
            )
        }
        .distinctUntilChanged()

    override suspend fun save(settings: LogPasteSettings) {
        dataStore.edit {
            it[KEY_PROVIDERS] = settings.providers.joinToString(SEPARATOR, transform = ::encode)
            it[KEY_PROVIDER] = encode(settings.selected)
        }
    }

    override suspend fun detect(host: String): Result<LogPasteProvider> {
        // Known already, and it answers probes with a browser check.
        if (host == LogPasteProvider.DEFAULT.host) return Result.Success(LogPasteProvider.DEFAULT)
        return withContext(dispatcherProvider.io) {
            try {
                val api = apiOf(
                    lexers = get("https://$host/api/v1/lexer"),
                    dpasteStatus = { get("https://$host/api/").first },
                    frontPage = { get("https://$host/", accept = "text/plain").second },
                )
                if (api == null) {
                    Result.Error(AppError.Validation("No supported paste server found at $host"))
                } else {
                    Result.Success(LogPasteProvider(host, api))
                }
            } catch (e: IOException) {
                Log.w(TAG, "Couldn't reach $host: ${e.message}")
                Result.Error(AppError.Network("Couldn't reach $host"))
            }
        }
    }

    /** The status and, on success, the body answering a GET of [url]. */
    private fun get(url: String, accept: String? = null): Pair<Int, String> {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = CONNECT_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            accept?.let { connection.setRequestProperty("Accept", it) }
            connection.setRequestProperty("User-Agent", "KubeNexus-Android/1.0")
            val status = connection.responseCode
            val body = if (status in 200..299) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                ""
            }
            status to body
        } finally {
            connection.disconnect()
        }
    }

    override suspend fun upload(provider: LogPasteProvider, content: String): Result<String> {
        if (content.isBlank()) {
            return Result.Error(AppError.Validation("Cannot export empty logs"))
        }
        return withContext(dispatcherProvider.io) {
            send(
                provider.host,
                request(provider, content),
            )
        }
    }

    private fun send(host: String, request: PasteRequest): Result<String> {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(request.url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Content-Type", request.contentType)
                setRequestProperty("User-Agent", "KubeNexus-Android/1.0")
            }
            connection.outputStream.use { it.write(request.body.toByteArray(StandardCharsets.UTF_8)) }

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                return Result.Error(AppError.Network("$host returned status $responseCode"))
            }
            val answer = connection.inputStream.bufferedReader().use { it.readText() }
            val link = request.linkOf(answer)
            if (link != null && link.startsWith("https://")) {
                Result.Success(link)
            } else {
                Result.Error(AppError.Network("Invalid response URL from $host"))
            }
        } catch (e: IOException) {
            uploadFailed(host, e)
        } catch (e: SerializationException) {
            uploadFailed(host, e)
        } finally {
            connection?.disconnect()
        }
    }

    private fun uploadFailed(host: String, cause: Exception): Result<String> =
        Result.Error(AppError.Network("$host upload failed: ${cause.localizedMessage}"))

    internal companion object {
        private const val TAG = "$APP_LOG_TAG_PREFIX/LogPasteRepository"
        val KEY_PROVIDER = stringPreferencesKey("key_log_paste_provider")
        val KEY_PROVIDERS = stringPreferencesKey("key_log_paste_providers")
        private const val SEPARATOR = ","

        fun encode(provider: LogPasteProvider) = "${provider.api.name}|${provider.host}"

        /** Null for anything that was not written by [encode]. */
        fun decode(stored: String): LogPasteProvider? {
            val api =
                PasteApi.entries.find { it.name == stored.substringBefore('|') } ?: return null
            return LogPasteProvider.custom(stored.substringAfter('|'), api)
        }

        private const val JSON_CONTENT_TYPE = "application/json; charset=utf-8"
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 30_000

        /** 7 days, one of the lifetimes dpaste.org accepts (3600, 604800, 2592000). */
        const val EXPIRES_SECONDS = 604800

        /**
         * pinnwand lists its lexers as a JSON object. dpaste has no such list, and its upload
         * address refuses a GET with 405 because it only takes a POST. rustbin's front page is
         * its usage text, which opens with its name, and wastebin's names itself as generator.
         */
        fun apiOf(
            lexers: Pair<Int, String>,
            dpasteStatus: () -> Int,
            frontPage: () -> String,
        ): PasteApi? {
            val isPinnwand = lexers.first in 200..299 &&
                runCatching { Json.parseToJsonElement(lexers.second) is JsonObject }
                    .getOrDefault(false)
            if (isPinnwand) return PasteApi.PINNWAND
            if (dpasteStatus() == HttpURLConnection.HTTP_BAD_METHOD) return PasteApi.DPASTE
            val page = frontPage()
            return when {
                page.startsWith("rustbin") -> PasteApi.RUSTBIN
                """name="generator" content="wastebin""" in page -> PasteApi.WASTEBIN
                else -> null
            }
        }

        fun request(provider: LogPasteProvider, content: String): PasteRequest =
            when (provider.api) {
                PasteApi.DPASTE -> dpasteRequest(provider.host, content)
                PasteApi.RUSTBIN -> rustbinRequest(provider.host, content)
                PasteApi.WASTEBIN -> wastebinRequest(provider.host, content)
                PasteApi.PINNWAND -> pinnwandRequest(provider.host, content)
            }

        private fun dpasteRequest(host: String, content: String) = PasteRequest(
            url = "https://$host/api/",
            contentType = "application/x-www-form-urlencoded; charset=utf-8",
            body = "format=url&lexer=_text&expires=$EXPIRES_SECONDS&content=" +
                URLEncoder.encode(content, "UTF-8"),
            linkOf = { it.trim() },
        )

        private fun rustbinRequest(host: String, content: String): PasteRequest {
            // Random, so that no log line can end the part early.
            val boundary = UUID.randomUUID().toString()
            return PasteRequest(
                url = "https://$host/",
                contentType = "multipart/form-data; boundary=$boundary",
                body = listOf(
                    "--$boundary",
                    """Content-Disposition: form-data; name="expires_in"""",
                    "",
                    "$EXPIRES_SECONDS",
                    "--$boundary",
                    """Content-Disposition: form-data; name="file"; filename="log.txt"""",
                    "Content-Type: text/plain; charset=utf-8",
                    "",
                    content,
                    "--$boundary--",
                    "",
                ).joinToString("\r\n"),
                linkOf = { it.trim() },
            )
        }

        private fun wastebinRequest(host: String, content: String) = PasteRequest(
            url = "https://$host/",
            contentType = JSON_CONTENT_TYPE,
            body = buildJsonObject {
                put("text", content)
                put("expires", EXPIRES_SECONDS)
            }.toString(),
            linkOf = { answer ->
                stringIn(answer, "path")?.takeIf { it.startsWith("/") }?.let { "https://$host$it" }
            },
        )

        private fun pinnwandRequest(host: String, content: String) = PasteRequest(
            url = "https://$host/api/v1/paste",
            contentType = JSON_CONTENT_TYPE,
            body = buildJsonObject {
                put("expiry", "1week")
                putJsonArray("files") {
                    addJsonObject {
                        put("lexer", "text")
                        put("content", content)
                    }
                }
            }.toString(),
            linkOf = { answer -> stringIn(answer, "link") },
        )

        private fun stringIn(json: String, key: String): String? =
            ((Json.parseToJsonElement(json) as? JsonObject)?.get(key) as? JsonPrimitive)?.contentOrNull
    }
}
