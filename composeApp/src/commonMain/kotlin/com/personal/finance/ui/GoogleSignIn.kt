package com.personal.finance.ui

import androidx.compose.runtime.Composable

sealed interface SignInOutcome {
    data object Done : SignInOutcome
    data object Cancelled : SignInOutcome
    data class Failed(val message: String) : SignInOutcome
}

/**
 * Shows Google's own sign-in and asks for the Drive app folder permission. Returns a function that
 * starts it. The app never sees the Google password; Google hands back only a permission.
 */
@Composable
expect fun rememberGoogleSignIn(onDone: (SignInOutcome) -> Unit): () -> Unit
