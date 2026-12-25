package com.personal.finance.backup

import android.content.Context
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Drive tokens from Google Play services. Google matches this app by its package name and signing key. */
class AndroidGoogleAuth(private val context: Context) : GoogleAuth {

    override suspend fun accessToken(): String? = try {
        val result = Identity.getAuthorizationClient(context).authorize(driveRequest()).await()
        if (result.hasResolution()) null else result.accessToken
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        null
    }

    override suspend fun forget(token: String) {
        withContext(Dispatchers.IO) { runCatching { GoogleAuthUtil.clearToken(context, token) } }
    }

    companion object {
        fun driveRequest(): AuthorizationRequest =
            AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(DriveClient.SCOPE))).build()
    }
}

internal suspend fun Task<AuthorizationResult>.await(): AuthorizationResult = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
