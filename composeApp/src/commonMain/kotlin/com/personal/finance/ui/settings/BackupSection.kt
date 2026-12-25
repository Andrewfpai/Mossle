package com.personal.finance.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.personal.finance.backup.BackupCodec
import com.personal.finance.backup.BackupData
import com.personal.finance.backup.BackupException
import com.personal.finance.backup.BackupManager
import com.personal.finance.backup.BackupText
import com.personal.finance.backup.CloudResult
import com.personal.finance.backup.CloudStatus
import com.personal.finance.backup.DriveClient
import com.personal.finance.backup.DriveConfig
import com.personal.finance.backup.WebDavClient
import com.personal.finance.backup.WebDavConfig
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.FieldBox
import com.personal.finance.ui.FinanceDialog
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.GroupCard
import com.personal.finance.ui.ListRow
import com.personal.finance.ui.RowValue
import com.personal.finance.ui.SectionTitle
import com.personal.finance.ui.hhmm
import com.personal.finance.ui.SignInOutcome
import com.personal.finance.ui.rememberGoogleSignIn
import com.personal.finance.ui.rememberOpenFile
import com.personal.finance.ui.rememberSaveFile
import com.personal.finance.ui.shortLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

private sealed interface BackupDialog {
    data object Cloud : BackupDialog
    data class Restore(val data: BackupData, val from: String) : BackupDialog
    data class Message(val title: String, val text: String) : BackupDialog
}

/**
 * Settings › Backup: cloud backup to the user's own Google Drive (or any WebDAV folder), a backup
 * file to keep anywhere, restoring from either, and a CSV for spreadsheets.
 */
@Composable
internal fun BackupSection(backup: BackupManager) {
    val c = LocalFinanceColors.current
    val scope = rememberCoroutineScope()
    val tz = remember { TimeZone.currentSystemDefault() }
    val status by backup.status.collectAsState()
    val config by backup.config.collectAsState()
    var dialog by remember { mutableStateOf<BackupDialog?>(null) }
    val now = rememberNow()

    val today = Clock.System.todayIn(tz)
    val saveJson = rememberSaveFile("application/json", content = { backup.exportJson().encodeToByteArray() }) { error ->
        dialog = BackupDialog.Message(if (error == null) "Backup saved" else "Not saved", error ?: "Keep it somewhere safe, like your computer or a cloud folder.")
    }
    val saveCsv = rememberSaveFile("text/csv", content = { backup.exportCsv(tz).encodeToByteArray() }) { error ->
        if (error != null) dialog = BackupDialog.Message("Not saved", error)
    }
    val openFile = rememberOpenFile(listOf("application/json", "text/plain", "application/octet-stream")) { bytes ->
        dialog = try {
            val data = BackupCodec.decode(bytes?.decodeToString() ?: throw BackupException("Couldn't read that file."))
            BackupDialog.Restore(data, from = "this file")
        } catch (e: BackupException) {
            BackupDialog.Message("Can't restore", e.message.orEmpty())
        }
    }

    SectionTitle("Backup")
    GroupCard(Modifier.padding(horizontal = 16.dp)) {
        ListRow(
            icon = cloudIcon(status),
            title = "Cloud backup",
            subtitle = BackupText.status(status, now, tz),
            onClick = { dialog = BackupDialog.Cloud },
            showDivider = false,
        ) {
            RowValue(
                when (config) {
                    null -> "Set up"
                    is DriveConfig -> "Google Drive"
                    is WebDavConfig -> "WebDAV"
                },
            )
        }
        ListRow(
            icon = FinanceIcons.Download,
            title = "Save a backup file",
            onClick = { saveJson("mossle-backup-$today.json") },
            showDivider = true,
        )
        ListRow(icon = FinanceIcons.Upload, title = "Restore from a file", onClick = openFile, showDivider = true)
        ListRow(
            icon = FinanceIcons.Table,
            title = "Export for Excel",
            subtitle = "Every entry as a CSV spreadsheet",
            onClick = { saveCsv("mossle-entries-$today.csv") },
            showDivider = true,
        )
    }
    Text(
        "Everything stays on this phone unless cloud backup is on. Backups never include your Claude key or cloud password.",
        style = FinanceType.caption,
        color = c.text3,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
    )

    when (val d = dialog) {
        null -> Unit
        BackupDialog.Cloud -> CloudDialog(
            backup = backup,
            status = status,
            now = now,
            tz = tz,
            onDone = { dialog = null },
            onRestore = { data -> dialog = BackupDialog.Restore(data, from = "the cloud") },
        )
        is BackupDialog.Restore -> {
            var busy by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf<String?>(null) }
            FinanceDialog(
                title = "Replace everything on this phone?",
                onDismiss = { dialog = null },
                primaryLabel = if (busy) "Restoring…" else "Replace",
                destructive = true,
                primaryEnabled = !busy,
                error = error,
                onPrimary = {
                    busy = true
                    scope.launch {
                        try {
                            backup.restore(d.data)
                            dialog = BackupDialog.Message("Restored", "Your data is back as it was in the backup.")
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            busy = false
                            error = "Couldn't restore: ${e.message ?: "unknown error"}. Nothing was changed."
                        }
                    }
                },
            ) {
                val made = if (d.data.exportedAt > 0) {
                    val at = Instant.fromEpochMilliseconds(d.data.exportedAt).toLocalDateTime(tz)
                    " from ${at.date.shortLabel()} ${at.date.year}, ${at.time.hhmm()}"
                } else {
                    ""
                }
                Text(
                    "The backup in ${d.from}$made has ${BackupText.contents(d.data)}.\n\n" +
                        "Everything on this phone now will be replaced by it. This can't be undone, so save a backup file first if you might want today's data back.",
                    style = FinanceType.body,
                    color = c.text2,
                )
            }
        }
        is BackupDialog.Message -> FinanceDialog(
            title = d.title,
            onDismiss = { dialog = null },
            primaryLabel = "OK",
            primaryEnabled = true,
            showCancel = false,
            onPrimary = { dialog = null },
        ) {
            Text(d.text, style = FinanceType.body, color = c.text2)
        }
    }
}

@Composable
private fun CloudDialog(
    backup: BackupManager,
    status: CloudStatus,
    now: Long,
    tz: TimeZone,
    onDone: () -> Unit,
    onRestore: (BackupData) -> Unit,
) {
    val c = LocalFinanceColors.current
    val scope = rememberCoroutineScope()
    val config by backup.config.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // Google's sign-in screen; once it says yes, check Drive and make the first backup.
    val signIn = rememberGoogleSignIn { outcome ->
        when (outcome) {
            SignInOutcome.Cancelled -> busy = false
            is SignInOutcome.Failed -> { busy = false; error = outcome.message }
            SignInOutcome.Done -> scope.launch {
                val r = if (config is DriveConfig) backup.backupNow(force = true) else backup.connectDrive()
                busy = false
                if (r is CloudResult.Failed) error = r.message else if (config == null) onDone()
            }
        }
    }

    val current = config
    var otherServer by rememberSaveable { mutableStateOf(false) }
    if (current == null && !otherServer) {
        FinanceDialog(
            title = "Cloud backup",
            onDismiss = onDone,
            primaryLabel = if (busy) "Connecting…" else "Sign in with Google",
            primaryEnabled = !busy,
            error = error,
            secondaryLabel = "Other server",
            secondaryWarns = false,
            onSecondary = { error = null; otherServer = true },
            onPrimary = {
                busy = true
                error = null
                signIn()
            },
        ) {
            Text(
                "Backs up to your Google Drive, in a hidden folder only Mossle can open. " +
                    "After any change, the app uploads a fresh copy as soon as the phone is online, plus one dated copy a day.",
                style = FinanceType.body,
                color = c.text2,
            )
            Text(
                "Mossle asks only for its own folder: it can't see or change any of your other Drive files. " +
                    "A backup is tiny, so it hardly uses your free storage.",
                style = FinanceType.caption,
                color = c.text3,
            )
        }
    } else if (current == null) {
        var server by rememberSaveable { mutableStateOf("") }
        var user by rememberSaveable { mutableStateOf("") }
        // Not saveable: the password must not end up in saved instance state.
        var password by remember { mutableStateOf("") }
        val problem = WebDavConfig.problem(server)
            ?: if (user.isBlank()) "Enter your account name" else null
                ?: if (password.isBlank()) "Enter the password" else null

        FinanceDialog(
            title = "Other server (WebDAV)",
            onDismiss = onDone,
            primaryLabel = if (busy) "Checking…" else "Connect",
            primaryEnabled = problem == null && !busy,
            error = error,
            secondaryLabel = "Back",
            secondaryWarns = false,
            onSecondary = { error = null; otherServer = false },
            onPrimary = {
                busy = true
                error = null
                scope.launch {
                    when (val r = backup.connect(server, user, password)) {
                        is CloudResult.Failed -> { error = r.message; busy = false }
                        else -> onDone()
                    }
                }
            },
        ) {
            Text(
                "Backs up to any WebDAV storage, such as Nextcloud or a home NAS.",
                style = FinanceType.body,
                color = c.text2,
            )
            Text(
                "Many services want an app password made just for Mossle, not your login password. Look for it in the service's security settings.",
                style = FinanceType.caption,
                color = c.text3,
            )
            FieldBox(
                label = "Server",
                value = server,
                onValue = { server = it.trim() },
                placeholder = "https://cloud.example.com/remote.php/dav/files/you/",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false, imeAction = ImeAction.Next),
            )
            FieldBox(
                label = "Account",
                value = user,
                onValue = { user = it.trim() },
                placeholder = "Username or email",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false, imeAction = ImeAction.Next),
            )
            FieldBox(
                label = "Password",
                value = password,
                onValue = { password = it.trim() },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
            )
        }
    } else {
        FinanceDialog(
            title = "Cloud backup",
            onDismiss = onDone,
            primaryLabel = if (busy) "Backing up…" else "Back up now",
            primaryEnabled = !busy && status !is CloudStatus.Uploading,
            error = error,
            secondaryLabel = "Turn off",
            onSecondary = { scope.launch { backup.disconnect(); onDone() } },
            onPrimary = {
                busy = true
                error = null
                scope.launch {
                    val r = backup.backupNow(force = true)
                    busy = false
                    if (r is CloudResult.Failed) error = r.message
                }
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(cloudIcon(status), contentDescription = null, tint = if (status is CloudStatus.Failed) c.warn else c.icon, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(BackupText.status(status, now, tz), style = FinanceType.bodyMedium, color = c.text)
            }
            Text(
                when (current) {
                    is DriveConfig -> "Google Drive · ${current.email ?: "your Google account"} · hidden Mossle folder"
                    is WebDavConfig -> "${current.user} · folder ${WebDavClient.FOLDER} in ${current.base}"
                },
                style = FinanceType.caption,
                color = c.text3,
            )
            Text(
                "Backs up by itself a few seconds after each change while the app is open and online.",
                style = FinanceType.caption,
                color = c.text3,
            )
            if (current is DriveConfig && (status as? CloudStatus.Failed)?.message == DriveClient.SIGN_IN_AGAIN) {
                ActionRow(FinanceIcons.Cloud, "Sign in to Google again", enabled = !busy) {
                    busy = true
                    error = null
                    signIn()
                }
            }
            ActionRow(FinanceIcons.Download, "Restore from the cloud", enabled = !busy) {
                busy = true
                error = null
                scope.launch {
                    try {
                        onRestore(backup.downloadLatest())
                    } catch (e: BackupException) {
                        error = e.message
                    } finally {
                        busy = false
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, text: String, enabled: Boolean, onClick: () -> Unit) {
    val c = LocalFinanceColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = c.icon, modifier = Modifier.size(20.dp))
        Text(text, style = FinanceType.bodyMedium, color = c.icon)
    }
}

/** The cloud icon for a status: a tick when up to date, struck through when it can't back up. */
internal fun cloudIcon(status: CloudStatus): ImageVector = when (status) {
    is CloudStatus.UpToDate -> FinanceIcons.CloudDone
    CloudStatus.Off, is CloudStatus.Failed, is CloudStatus.Offline -> FinanceIcons.CloudOff
    is CloudStatus.Uploading -> FinanceIcons.Cloud
}

/** The current time, ticking every 30 seconds so "5 min ago" stays true. */
@Composable
internal fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = Clock.System.now().toEpochMilliseconds()
        }
    }
    return now
}
