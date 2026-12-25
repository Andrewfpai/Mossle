package com.personal.finance.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.personal.finance.consultant.Consultant
import com.personal.finance.backup.BackupManager
import com.personal.finance.ui.consultant.ConsultantScreen
import com.personal.finance.data.FinanceRepository
import com.personal.finance.data.SecretStore
import com.personal.finance.ui.settings.SettingsScreen
import com.personal.finance.ui.home.HomeScreen
import com.personal.finance.ui.reports.ReportsScreen

@Composable
fun TabScreen(
    tab: Tab,
    repository: FinanceRepository,
    secrets: SecretStore,
    consultant: Consultant,
    backup: BackupManager,
    onSelect: (Tab) -> Unit,
    onOpenEntry: (Long) -> Unit,
) {
    when (tab) {
        Tab.Home -> HomeScreen(repository, backup, onOpenEntry, onOpenSettings = { onSelect(Tab.Settings) })
        Tab.Reports -> ReportsScreen(repository)
        Tab.Consultant -> {
            // Checked each time the tab opens, so a key added in Settings counts straight away.
            val hasKey by produceState<Boolean?>(null) { value = secrets.get(SecretStore.CLAUDE_API_KEY) != null }
            ConsultantScreen(consultant, repository, hasKey, onOpenSettings = { onSelect(Tab.Settings) })
        }
        Tab.Settings -> SettingsScreen(repository, secrets, consultant, backup)
    }
}
