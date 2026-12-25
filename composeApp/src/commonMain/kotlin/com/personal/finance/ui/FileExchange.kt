package com.personal.finance.ui

import androidx.compose.runtime.Composable

/**
 * Asks where to save a file (the system's file picker) and writes [content] there.
 * Returns a function to call with the suggested file name. [onDone] gets null on success,
 * or a message when it failed; nothing is called if the user backs out.
 */
@Composable
expect fun rememberSaveFile(mimeType: String, content: suspend () -> ByteArray, onDone: (String?) -> Unit): (String) -> Unit

/** Asks for a file to open and hands over its bytes (or null if it couldn't be read). */
@Composable
expect fun rememberOpenFile(mimeTypes: List<String>, onOpened: (ByteArray?) -> Unit): () -> Unit
