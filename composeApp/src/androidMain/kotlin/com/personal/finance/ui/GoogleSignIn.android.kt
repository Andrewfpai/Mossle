package com.personal.finance.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.personal.finance.backup.AndroidGoogleAuth

@Composable
actual fun rememberGoogleSignIn(onDone: (SignInOutcome) -> Unit): () -> Unit {
    val context = LocalContext.current
    val done = rememberUpdatedState(onDone)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        if (res.resultCode != Activity.RESULT_OK) {
            done.value(SignInOutcome.Cancelled)
            return@rememberLauncherForActivityResult
        }
        done.value(
            try {
                val result = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(res.data)
                if (result.accessToken != null) SignInOutcome.Done else SignInOutcome.Failed("Google didn't give permission. Try again.")
            } catch (e: ApiException) {
                outcome(e)
            },
        )
    }
    return {
        Identity.getAuthorizationClient(context).authorize(AndroidGoogleAuth.driveRequest())
            .addOnSuccessListener { result ->
                val pending = result.pendingIntent
                if (result.hasResolution() && pending != null) {
                    launcher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                } else {
                    done.value(SignInOutcome.Done)
                }
            }
            .addOnFailureListener { e -> done.value(if (e is ApiException) outcome(e) else SignInOutcome.Failed(e.message ?: "Couldn't sign in.")) }
    }
}

private fun outcome(e: ApiException): SignInOutcome = when (e.statusCode) {
    CommonStatusCodes.CANCELED -> SignInOutcome.Cancelled
    CommonStatusCodes.NETWORK_ERROR -> SignInOutcome.Failed("Couldn't reach Google. Check the internet connection.")
    CommonStatusCodes.DEVELOPER_ERROR -> SignInOutcome.Failed(
        "Google doesn't recognise this app yet. Finish the Google Cloud setup (the Android client with this app's package name and SHA-1), then try again.",
    )
    else -> SignInOutcome.Failed("Couldn't sign in to Google (code ${e.statusCode}).")
}
