package com.personal.finance.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun rememberSaveFile(mimeType: String, content: suspend () -> ByteArray, onDone: (String?) -> Unit): (String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestContent = rememberUpdatedState(content)
    val latestDone = rememberUpdatedState(onDone)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mimeType)) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val error = try {
                val bytes = latestContent.value()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: error("Couldn't open the file")
                }
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Couldn't save the file: ${e.message ?: "unknown error"}"
            }
            latestDone.value(error)
        }
    }
    return { name -> launcher.launch(name) }
}

@Composable
actual fun rememberOpenFile(mimeTypes: List<String>, onOpened: (ByteArray?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest = rememberUpdatedState(onOpened)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bytes = try {
                withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            latest.value(bytes)
        }
    }
    return { launcher.launch(mimeTypes.toTypedArray()) }
}
