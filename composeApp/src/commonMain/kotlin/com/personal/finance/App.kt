package com.personal.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import com.personal.finance.data.EntryEntity
import androidx.compose.ui.Modifier
import com.personal.finance.consultant.Consultant
import com.personal.finance.backup.BackupManager
import com.personal.finance.data.FinanceRepository
import com.personal.finance.data.RateSync
import com.personal.finance.money.Currencies
import kotlinx.coroutines.flow.collectLatest
import com.personal.finance.data.SecretStore
import com.personal.finance.theme.FinanceTheme
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.BottomBar
import com.personal.finance.ui.PlatformBackHandler
import com.personal.finance.ui.Tab
import com.personal.finance.ui.TabScreen
import com.personal.finance.ui.add.AddScreen

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun App(repository: FinanceRepository, secrets: SecretStore, consultant: Consultant, backup: BackupManager, rates: RateSync) {
    LaunchedEffect(Unit) {
        repository.ensureSeeded()
        // Repeating entries are logged on their day, whenever the app is open (or next opened).
        val tz = TimeZone.currentSystemDefault()
        while (true) {
            runCatching { repository.logDueRepeating(tz) }
            delay(15 * 60_000L)
        }
    }
    LaunchedEffect(Unit) {
        // Amounts everywhere show the main currency's symbol.
        repository.mainCurrency.collect { Currencies.main = it }
    }
    LaunchedEffect(Unit) {
        // Exchange rates: straight away when a currency is added or the main one changes, else every few hours.
        val tz = TimeZone.currentSystemDefault()
        repository.currencyCodes.collectLatest {
            while (true) {
                val ok = rates.syncIfNeeded(tz)
                delay(if (ok) 15 * 60_000L else 60_000L)
            }
        }
    }

    FinanceTheme {
        val c = LocalFinanceColors.current
        var tab by rememberSaveable { mutableStateOf(Tab.Home) }
        var adding by rememberSaveable { mutableStateOf(false) }
        // The entry being changed, by id, so it survives rotation.
        var editingId by rememberSaveable { mutableStateOf<Long?>(null) }

        PlatformBackHandler(enabled = adding) { adding = false }
        PlatformBackHandler(enabled = editingId != null) { editingId = null }
        PlatformBackHandler(enabled = !adding && editingId == null && tab != Tab.Home) { tab = Tab.Home }

        Box(Modifier.fillMaxSize().background(c.background)) {
            val editId = editingId
            if (adding) {
                Box(Modifier.fillMaxSize().imePadding()) {
                    AddScreen(repository, onClose = { adding = false })
                }
            } else if (editId != null) {
                val entry by produceState<EntryState>(EntryState.Loading, editId) {
                    value = repository.entry(editId)?.let { EntryState.Found(it) } ?: EntryState.Gone
                }
                when (val e = entry) {
                    EntryState.Loading -> Unit
                    EntryState.Gone -> LaunchedEffect(Unit) { editingId = null }
                    is EntryState.Found -> key(editId) {
                        Box(Modifier.fillMaxSize().imePadding()) {
                            AddScreen(repository, onClose = { editingId = null }, editing = e.entry)
                        }
                    }
                }
            } else {
                // While typing (e.g. a question for the Consultant) the bar steps aside for the keyboard.
                Column(Modifier.fillMaxSize().imePadding()) {
                    Box(Modifier.weight(1f).fillMaxWidth().statusBarsPadding()) {
                        TabScreen(tab, repository, secrets, consultant, backup, onSelect = { tab = it }, onOpenEntry = { editingId = it })
                    }
                    if (!WindowInsets.isImeVisible) {
                        BottomBar(selected = tab, onSelect = { tab = it }, onAdd = { adding = true })
                    }
                }
            }
        }
    }
}

private sealed interface EntryState {
    data object Loading : EntryState
    data object Gone : EntryState
    data class Found(val entry: EntryEntity) : EntryState
}
