package com.personal.finance.ui

import androidx.compose.runtime.Composable

/** System back button / gesture. Android uses the activity's back dispatcher. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit)
