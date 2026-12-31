package com.personal.finance

import android.app.Application
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.personal.finance.consultant.ClaudeApi
import com.personal.finance.consultant.Consultant
import com.personal.finance.data.AppDatabase
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import com.personal.finance.data.FinanceRepository
import com.personal.finance.data.RateSync
import com.personal.finance.data.KeystoreSecretStore
import com.personal.finance.data.SecretStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.personal.finance.backup.AndroidConnectivity
import com.personal.finance.backup.BackupManager
import com.personal.finance.backup.AndroidGoogleAuth
import com.personal.finance.backup.DriveClient
import com.personal.finance.backup.WebDavClient

class FinanceApplication : Application() {

    private val database: AppDatabase by lazy {
        Room.databaseBuilder<AppDatabase>(
            context = applicationContext,
            name = getDatabasePath(AppDatabase.FILE_NAME).absolutePath,
        )
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
    }

    val repository: FinanceRepository by lazy { FinanceRepository(database) }

    val secrets: SecretStore by lazy { KeystoreSecretStore(this) }

    /** One HTTP client for the whole app. */
    private val http: HttpClient by lazy {
        HttpClient(OkHttp) {
            expectSuccess = false
            install(HttpTimeout) {
                // Claude can think for a while on a hard question; give it time before giving up.
                requestTimeoutMillis = 180_000
                socketTimeoutMillis = 180_000
                connectTimeoutMillis = 20_000
            }
        }
    }

    /** Daily exchange rates, for accounts in other currencies. */
    val rates: RateSync by lazy { RateSync(http, repository) }

    val consultant: Consultant by lazy { Consultant(repository, secrets, ClaudeApi(http)) }

    /** Lives as long as the app process, so a backup in progress isn't cut off by leaving a screen. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val backup: BackupManager by lazy {
        BackupManager(database, secrets, WebDavClient(http), DriveClient(http, AndroidGoogleAuth(this)), AndroidConnectivity(this), appScope)
            .also { it.start() }
    }
}
