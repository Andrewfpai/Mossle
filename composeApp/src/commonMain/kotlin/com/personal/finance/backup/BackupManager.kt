package com.personal.finance.backup

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.personal.finance.data.AppDatabase
import com.personal.finance.data.SecretStore
import com.personal.finance.data.SettingEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Whether the phone is online right now. */
interface Connectivity {
    val online: Flow<Boolean>
}

/** What the cloud backup is doing, for Settings and the icon on Home. */
sealed interface CloudStatus {
    /** Not set up. */
    data object Off : CloudStatus
    data class Offline(val lastAt: Long?) : CloudStatus
    data class Uploading(val lastAt: Long?) : CloudStatus
    data class UpToDate(val at: Long) : CloudStatus
    data class Failed(val message: String, val lastAt: Long?) : CloudStatus
}

/**
 * Backups: a file the user saves anywhere, and a copy in their own cloud (Google Drive's hidden app
 * folder, or any WebDAV folder) that is kept up to date by itself while the app is open and online:
 * a few seconds after anything changes, the whole backup is uploaded, plus one dated copy per day.
 * Nothing goes to any server of ours.
 */
class BackupManager(
    private val db: AppDatabase,
    private val secrets: SecretStore,
    private val webdav: WebDavClient,
    private val drive: DriveClient,
    private val connectivity: Connectivity,
    private val scope: CoroutineScope,
    private val clock: Clock = Clock.System,
) {
    private val dao = db.backupDao()
    private val settings = db.settingDao()
    private val lock = Mutex()

    private val uploading = MutableStateFlow(false)
    /** The last failure, kept in memory only: writing it to the database would count as a change and loop. */
    private val lastError = MutableStateFlow<String?>(null)

    val config: StateFlow<CloudConfig?> =
        combine(settings.observe(KEY_PROVIDER), settings.observe(KEY_SERVER), settings.observe(KEY_USER), settings.observe(KEY_DRIVE_EMAIL)) { provider, server, user, email ->
            when {
                provider == PROVIDER_DRIVE -> DriveConfig(email?.ifBlank { null })
                server.isNullOrBlank() || user.isNullOrBlank() -> null
                else -> WebDavConfig(server, user)
            }
        }.stateIn(scope, SharingStarted.Eagerly, null)

    private val lastAt: Flow<Long?> = settings.observe(KEY_LAST_AT).map { it?.toLongOrNull() }

    val status: StateFlow<CloudStatus> =
        combine(config, connectivity.online, lastAt, uploading, lastError) { cfg, online, at, busy, error ->
            when {
                cfg == null -> CloudStatus.Off
                busy -> CloudStatus.Uploading(at)
                !online -> CloudStatus.Offline(at)
                error != null -> CloudStatus.Failed(error, at)
                at != null -> CloudStatus.UpToDate(at)
                else -> CloudStatus.Uploading(null)
            }
        }.stateIn(scope, SharingStarted.Eagerly, CloudStatus.Off)

    /** Starts the automatic cloud backup. Call once when the app starts. */
    @OptIn(FlowPreview::class)
    fun start() {
        scope.launch {
            combine(dao.changes(), connectivity.online, config) { _, online, cfg -> online && cfg != null }
                .debounce(AUTO_DELAY_MS)
                .collectLatest { ready ->
                    if (!ready) return@collectLatest
                    // On failure, try again every few minutes until something changes or it works.
                    while (backupNow() is CloudResult.Failed) delay(RETRY_MS)
                }
        }
    }

    // ---------- Files ----------

    suspend fun snapshot(): BackupData = BackupData(
        accounts = dao.accounts(),
        categories = dao.categories(),
        entries = dao.entries(),
        settings = dao.settings().filterNot { it.key.startsWith(BACKUP_PREFIX) },
        messages = dao.messages(),
        notes = dao.notes(),
        conversations = dao.conversations(),
        sections = dao.sections(),
        usage = dao.usage(),
        repeating = dao.repeating(),
    )

    suspend fun exportJson(): String = BackupCodec.encode(snapshot().copy(exportedAt = clock.now().toEpochMilliseconds()))

    suspend fun exportCsv(tz: TimeZone): String {
        val d = snapshot()
        return BackupCodec.csv(d.entries, d.categories, d.accounts, tz)
    }

    /** Replaces everything on this phone with [data]. The cloud settings and saved secrets stay. */
    suspend fun restore(data: BackupData) {
        lock.withLock {
            db.useWriterConnection { transactor ->
                transactor.immediateTransaction {
                    dao.clearUsage(); dao.clearRepeating(); dao.clearMessages(); dao.clearConversations(); dao.clearSections(); dao.clearNotes()
                    dao.clearEntries(); dao.clearCategories(); dao.clearAccounts(); dao.clearSettings()
                    dao.insertAccounts(data.accounts)
                    dao.insertCategories(data.categories)
                    dao.insertEntries(data.entries)
                    dao.insertRepeating(data.repeating)
                    dao.upsertSettings(data.settings.filterNot { it.key.startsWith(BACKUP_PREFIX) })
                    dao.insertSections(data.sections)
                    dao.insertConversations(data.conversations)
                    dao.insertMessages(data.messages)
                    dao.insertNotes(data.notes)
                    dao.insertUsage(data.usage)
                }
            }
        }
    }

    // ---------- Cloud ----------

    /** Checks the WebDAV login, then saves it and backs up straight away. */
    suspend fun connect(server: String, user: String, password: String): CloudResult {
        val cfg = WebDavConfig(server.trim(), user.trim())
        val checked = webdav.check(cfg, password)
        if (checked !is CloudResult.Ok) return checked
        clearCloud()
        secrets.put(SECRET_PASSWORD, password)
        settings.put(SettingEntity(KEY_PROVIDER, PROVIDER_WEBDAV))
        settings.put(SettingEntity(KEY_SERVER, cfg.server))
        settings.put(SettingEntity(KEY_USER, cfg.user))
        withTimeoutOrNull(2_000) { config.first { it == cfg } }
        return backupNow()
    }

    /**
     * Switches backups to Google Drive. Call after the user signed in on screen: this checks Drive
     * answers, then backs up straight away.
     */
    suspend fun connectDrive(): CloudResult {
        val (checked, email) = drive.check()
        if (checked !is CloudResult.Ok) return checked
        clearCloud()
        settings.put(SettingEntity(KEY_PROVIDER, PROVIDER_DRIVE))
        if (email != null) settings.put(SettingEntity(KEY_DRIVE_EMAIL, email))
        withTimeoutOrNull(2_000) { config.first { it is DriveConfig } }
        return backupNow()
    }

    /** Stops cloud backups. What is already in the cloud stays there. */
    suspend fun disconnect() = clearCloud()

    /** Forgets the cloud settings. A new place starts empty, so the next backup uploads even if nothing changed here. */
    private suspend fun clearCloud() {
        secrets.remove(SECRET_PASSWORD)
        listOf(KEY_PROVIDER, KEY_SERVER, KEY_USER, KEY_DRIVE_EMAIL, KEY_LAST_AT, KEY_LAST_HASH, KEY_DAILY).forEach { settings.remove(it) }
        lastError.value = null
    }

    private suspend fun put(cfg: CloudConfig, name: String, text: String): CloudResult = when (cfg) {
        is DriveConfig -> drive.put(name, text)
        is WebDavConfig -> secrets.get(SECRET_PASSWORD)?.let { webdav.put(cfg, it, name, text) }
            ?: CloudResult.Failed("Sign in to the cloud again.")
    }

    private suspend fun get(cfg: CloudConfig, name: String): CloudResult = when (cfg) {
        is DriveConfig -> drive.get(name)
        is WebDavConfig -> secrets.get(SECRET_PASSWORD)?.let { webdav.get(cfg, it, name) }
            ?: CloudResult.Failed("Sign in to the cloud again.")
    }

    /** Uploads now if anything changed since the last upload (or always, with [force]). */
    suspend fun backupNow(force: Boolean = false): CloudResult = lock.withLock {
        val cfg = config.value ?: return@withLock CloudResult.Failed("Cloud backup isn't set up.")
        try {
            val data = snapshot()
            val hash = BackupCodec.contentHash(data)
            val today = clock.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
            val needsDaily = settings.observe(KEY_DAILY).first() != today
            if (!force && !needsDaily && hash == settings.observe(KEY_LAST_HASH).first()) {
                lastError.value = null
                return@withLock CloudResult.Ok
            }
            uploading.value = true
            val now = clock.now().toEpochMilliseconds()
            val text = BackupCodec.encode(data.copy(exportedAt = now))
            var result = put(cfg, BackupNames.LATEST, text)
            if (result is CloudResult.Ok && needsDaily) {
                result = put(cfg, BackupNames.daily(today), text)
                if (result is CloudResult.Ok) settings.put(SettingEntity(KEY_DAILY, today))
            }
            if (result is CloudResult.Ok) {
                settings.put(SettingEntity(KEY_LAST_HASH, hash))
                settings.put(SettingEntity(KEY_LAST_AT, now.toString()))
                lastError.value = null
            } else if (result is CloudResult.Failed) {
                lastError.value = result.message
            }
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CloudResult.Failed(e.message ?: "Backup failed").also { lastError.value = it.message }
        } finally {
            uploading.value = false
        }
    }

    /** Reads the latest backup from the cloud, to show what it holds before restoring. */
    suspend fun downloadLatest(): BackupData {
        val cfg = config.value ?: throw BackupException("Cloud backup isn't set up.")
        return when (val r = get(cfg, BackupNames.LATEST)) {
            is CloudResult.Text -> BackupCodec.decode(r.text)
            is CloudResult.Failed -> throw BackupException(r.message)
            CloudResult.Ok -> throw BackupException("The cloud sent nothing back.")
        }
    }

    companion object {
        /** Settings that belong to the backup itself: never inside a backup, and kept when restoring. */
        const val BACKUP_PREFIX = "backup_"
        private const val KEY_PROVIDER = "backup_provider"
        private const val PROVIDER_DRIVE = "drive"
        private const val PROVIDER_WEBDAV = "webdav"
        private const val KEY_DRIVE_EMAIL = "backup_drive_email"
        const val KEY_SERVER = "backup_webdav_server"
        const val KEY_USER = "backup_webdav_user"
        private const val KEY_LAST_AT = "backup_last_at"
        private const val KEY_LAST_HASH = "backup_last_hash"
        private const val KEY_DAILY = "backup_daily"
        const val SECRET_PASSWORD = "webdav_password"

        /** Wait this long after the last change, so a burst of edits uploads once. */
        const val AUTO_DELAY_MS = 8_000L
        private const val RETRY_MS = 5 * 60_000L
    }
}
