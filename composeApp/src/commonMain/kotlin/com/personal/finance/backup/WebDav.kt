package com.personal.finance.backup

import io.ktor.client.HttpClient
import io.ktor.client.request.basicAuth
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.Url
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException

/** Where cloud backups go: a WebDAV folder, such as Jianguoyun's. The password lives in [com.personal.finance.data.SecretStore]. */
data class WebDavConfig(val server: String, val user: String) {
    /** The server address with exactly one trailing slash. */
    val base: String get() = server.trim().trimEnd('/') + "/"

    companion object {
        /** Jianguoyun (坚果云): free, works in mainland China without a VPN. */
        const val JIANGUOYUN = "https://dav.jianguoyun.com/dav/"

        /** Why this address can't be used, or null. Plain http is only allowed for a computer on this network (testing). */
        fun problem(server: String): String? {
            val url = runCatching { Url(server.trim()) }.getOrNull() ?: return "That doesn't look like a web address"
            val local = url.host in setOf("10.0.2.2", "localhost", "127.0.0.1")
            return when {
                server.isBlank() -> "Enter the server address"
                url.protocol.name == "https" -> null
                url.protocol.name == "http" && local -> null
                else -> "Use an https:// address so your data is encrypted on the way"
            }
        }
    }
}

/**
 * Just enough WebDAV for backups: check the login, make the app's folder, upload a file and read it back.
 * Every call returns a [WebDavResult] instead of throwing, with a message the user can act on.
 */
class WebDavClient(private val http: HttpClient) {

    suspend fun check(config: WebDavConfig, password: String): WebDavResult = call {
        val r = send(config, password, PROPFIND, config.base) { header("Depth", "0") }
        when {
            r.status.value == 207 || r.status.value in 200..299 -> WebDavResult.Ok
            else -> failure(r)
        }
    }

    /** Uploads [text] to [FOLDER]/[name], making the folder first if it isn't there yet. */
    suspend fun put(config: WebDavConfig, password: String, name: String, text: String): WebDavResult = call {
        val url = config.base + FOLDER + "/" + name
        var r = upload(config, password, url, text)
        if (r.status.value == 404 || r.status.value == 409) {
            val made = send(config, password, MKCOL, config.base + FOLDER + "/")
            if (made.status.value !in 200..299 && made.status.value != 405) return@call failure(made)
            r = upload(config, password, url, text)
        }
        if (r.status.value in 200..299) WebDavResult.Ok else failure(r)
    }

    suspend fun get(config: WebDavConfig, password: String, name: String): WebDavResult = call {
        val r = send(config, password, HttpMethod.Get, config.base + FOLDER + "/" + name)
        when {
            r.status.value in 200..299 -> WebDavResult.Text(r.bodyAsText())
            r.status.value == 404 -> WebDavResult.Failed("There's no backup in the cloud yet.")
            else -> failure(r)
        }
    }

    private suspend fun upload(config: WebDavConfig, password: String, url: String, text: String): HttpResponse =
        send(config, password, HttpMethod.Put, url) {
            contentType(ContentType.Application.Json)
            setBody(text.encodeToByteArray())
        }

    private suspend fun send(
        config: WebDavConfig,
        password: String,
        method: HttpMethod,
        url: String,
        extra: io.ktor.client.request.HttpRequestBuilder.() -> Unit = {},
    ): HttpResponse = http.request(url) {
        this.method = method
        basicAuth(config.user.trim(), password)
        extra()
    }

    private fun failure(r: HttpResponse): WebDavResult.Failed = WebDavResult.Failed(
        when (r.status.value) {
            401 -> "The account or app password is wrong."
            403 -> "The server refused. Check the app password has read and write access."
            404 -> "The server address is wrong."
            503, 429 -> "The server is busy or the monthly limit is reached. It will try again later."
            in 500..599 -> "The server had a problem (${r.status.value}). It will try again later."
            else -> "The server answered ${r.status.value}."
        },
    )

    private inline fun call(block: () -> WebDavResult): WebDavResult = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        WebDavResult.Failed("Couldn't reach the server. Check the internet connection.")
    }

    companion object {
        /** The folder the app keeps its backups in. */
        const val FOLDER = "FinanceApp"
        const val LATEST = "finance-backup.json"
        private val PROPFIND = HttpMethod("PROPFIND")
        private val MKCOL = HttpMethod("MKCOL")
    }
}

sealed interface WebDavResult {
    data object Ok : WebDavResult
    data class Text(val text: String) : WebDavResult
    data class Failed(val message: String) : WebDavResult
}
