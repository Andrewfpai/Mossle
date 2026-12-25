package com.personal.finance.backup

/** Where cloud backups go: Google Drive's hidden app folder ([DriveConfig]) or a WebDAV folder ([WebDavConfig]). */
sealed interface CloudConfig

/** What a cloud call came back with. Cloud calls never throw; a failure carries a message the user can act on. */
sealed interface CloudResult {
    data object Ok : CloudResult
    data class Text(val text: String) : CloudResult
    data class Failed(val message: String) : CloudResult
}
