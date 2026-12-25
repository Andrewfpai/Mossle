package com.personal.finance.data

/**
 * Small secrets (the Claude API key) kept outside the database.
 * On Android they are encrypted with a key that lives in the Android Keystore and never leaves the phone.
 */
interface SecretStore {
    suspend fun get(name: String): String?
    suspend fun put(name: String, value: String)
    suspend fun remove(name: String)

    companion object {
        const val CLAUDE_API_KEY = "claude_api_key"
    }
}

/** Checks and display for a Claude API key. The key itself is never shown in full after saving. */
object ApiKey {
    private const val PREFIX = "sk-ant-"

    /** Removes spaces and line breaks that sneak in when pasting. */
    fun clean(text: String): String = text.filterNot { it.isWhitespace() }

    /** A quick shape check so a wrong paste is caught now; the Consultant checks the key for real when it is used. */
    fun problem(cleaned: String): String? = when {
        cleaned.isEmpty() -> "Paste your key"
        !cleaned.startsWith(PREFIX) -> "Claude API keys start with $PREFIX"
        cleaned.length < 40 -> "That key looks too short"
        else -> null
    }

    /** "sk-ant-…a1B2": enough to recognise which key is saved without revealing it. */
    fun masked(key: String): String = PREFIX + "…" + key.takeLast(4)
}
