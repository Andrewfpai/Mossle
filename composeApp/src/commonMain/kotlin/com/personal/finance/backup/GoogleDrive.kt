package com.personal.finance.backup

import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Backups to the Google account's hidden Drive app folder. [email] is only for showing which account. */
data class DriveConfig(val email: String?) : CloudConfig

/**
 * Google sign-in, as far as backups need it: an access token for the Drive app folder, fetched
 * without showing anything. Signing in on screen is done by the UI (see `rememberGoogleSignIn`).
 */
interface GoogleAuth {
    /** A token, or null when the user has to sign in again on screen. */
    suspend fun accessToken(): String?

    /** Forgets a token Google turned down, so the next [accessToken] is a fresh one. */
    suspend fun forget(token: String)
}

/**
 * Just enough of the Drive API for backups, in the app folder only (scope `drive.appdata`): this app
 * can't see any other file in the user's Drive, and the user's Drive doesn't show these files.
 * Every call returns a [CloudResult] instead of throwing.
 */
class DriveClient(private val http: HttpClient, private val auth: GoogleAuth) {

    /** Checks Drive answers, and finds out which account it is (the email is null if Google won't say). */
    suspend fun check(): Pair<CloudResult, String?> {
        val listed = call { findId(BackupNames.LATEST); CloudResult.Ok }
        if (listed !is CloudResult.Ok) return listed to null
        val email = runCatching {
            val r = send { method = HttpMethod.Get; url(API + "about"); parameter("fields", "user(emailAddress)") }
            if (r.status.value in 200..299) json.parseToJsonElement(r.bodyAsText()).jsonObject["user"]?.jsonObject
                ?.get("emailAddress")?.jsonPrimitive?.contentOrNull else null
        }.getOrNull()
        return CloudResult.Ok to email
    }

    /** Saves [text] as [name] in the app folder, replacing the file of that name if there is one. */
    suspend fun put(name: String, text: String): CloudResult = call {
        val id = findId(name)
        val r = if (id != null) {
            send {
                method = HttpMethod.Patch
                url(UPLOAD + "files/" + id)
                parameter("uploadType", "media")
                setBody(TextContent(text, ContentType.Application.Json))
            }
        } else {
            val metadata = """{"name":"$name","parents":["appDataFolder"]}"""
            val body = "--$BOUNDARY\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$metadata\r\n" +
                "--$BOUNDARY\r\nContent-Type: application/json\r\n\r\n$text\r\n--$BOUNDARY--"
            send {
                method = HttpMethod.Post
                url(UPLOAD + "files")
                parameter("uploadType", "multipart")
                setBody(TextContent(body, ContentType.parse("multipart/related; boundary=$BOUNDARY")))
            }
        }
        if (r.status.value in 200..299) CloudResult.Ok else failure(r.status.value, r.bodyAsText())
    }

    suspend fun get(name: String): CloudResult = call {
        val id = findId(name) ?: return@call CloudResult.Failed("There's no backup in Google Drive yet.")
        val r = send { method = HttpMethod.Get; url(API + "files/" + id); parameter("alt", "media") }
        if (r.status.value in 200..299) CloudResult.Text(r.bodyAsText()) else failure(r.status.value, r.bodyAsText())
    }

    private suspend fun findId(name: String): String? {
        val r = send {
            method = HttpMethod.Get
            url(API + "files")
            parameter("spaces", "appDataFolder")
            parameter("q", "name = '$name' and trashed = false")
            parameter("fields", "files(id)")
            parameter("orderBy", "modifiedTime desc")
            parameter("pageSize", "1")
        }
        val text = r.bodyAsText()
        if (r.status.value !in 200..299) throw DriveError(failure(r.status.value, text))
        val files = (json.parseToJsonElement(text) as? JsonObject)?.get("files")?.jsonArray ?: return null
        return files.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull
    }

    /** Sends with a token; if Google says the token is stale, gets a fresh one and tries once more. */
    private suspend fun send(build: HttpRequestBuilder.() -> Unit): HttpResponse {
        val token = auth.accessToken() ?: throw DriveError(CloudResult.Failed(SIGN_IN_AGAIN))
        val first = http.request { build(); bearerAuth(token) }
        if (first.status.value != 401) return first
        auth.forget(token)
        val fresh = auth.accessToken() ?: throw DriveError(CloudResult.Failed(SIGN_IN_AGAIN))
        return http.request { build(); bearerAuth(fresh) }
    }

    private inline fun call(block: () -> CloudResult): CloudResult = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: DriveError) {
        e.result
    } catch (e: Exception) {
        CloudResult.Failed("Couldn't reach Google Drive. Check the internet connection.")
    }

    private class DriveError(val result: CloudResult.Failed) : Exception(result.message)

    companion object {
        /** The only permission the app asks for: its own hidden folder in Drive. */
        const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        const val SIGN_IN_AGAIN = "Sign in to Google again to keep backing up."

        private const val API = "https://www.googleapis.com/drive/v3/"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/"
        private const val BOUNDARY = "mossle-backup-part-5f2a9c"
        private val json = Json { ignoreUnknownKeys = true }

        /** A message the user can act on, from Google's answer. */
        internal fun failure(code: Int, body: String): CloudResult.Failed = CloudResult.Failed(
            when {
                code == 401 -> SIGN_IN_AGAIN
                code == 403 && ("accessNotConfigured" in body || "SERVICE_DISABLED" in body || "has not been used" in body) ->
                    "The Google Drive API isn't turned on in your Google Cloud project. Turn it on, wait a minute, then try again."
                code == 403 && "storageQuotaExceeded" in body -> "Your Google storage is full, so the backup can't be saved."
                code == 403 && "insufficient" in body.lowercase() -> SIGN_IN_AGAIN
                code == 429 || (code == 403 && "ateLimitExceeded" in body) -> "Google is busy right now. It will try again in a few minutes."
                code == 403 -> "Google refused the backup (403)."
                code in 500..599 -> "Google Drive had a problem ($code). It will try again later."
                else -> "Google Drive answered $code."
            },
        )
    }
}

/** File names for backups, the same in every cloud. */
object BackupNames {
    const val LATEST = "mossle-backup.json"
    fun daily(date: String) = "mossle-backup-$date.json"
}
