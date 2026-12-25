package com.personal.finance.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.personal.finance.data.FinanceRepository
import com.personal.finance.data.HomeCardSettings
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.GroupCard
import com.personal.finance.ui.ListRow
import com.personal.finance.ui.home.HomeCardPicker
import com.personal.finance.ui.home.rememberHomeCardData
import kotlinx.coroutines.launch

/** Settings › Home card: mix the card's top and bottom, the way Home will show it. */
@Composable
internal fun HomeCardScreen(repository: FinanceRepository, onBack: () -> Unit) {
    val c = LocalFinanceColors.current
    val scope = rememberCoroutineScope()
    val home by repository.homeCardSettings.collectAsState(null)
    val cardData = rememberHomeCardData(repository)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(c.surface)
                    .border(1.dp, c.line, CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Back", onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(FinanceIcons.ChevronLeft, contentDescription = "Back", tint = c.text, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text("Home card", style = FinanceType.header, color = c.text)
        }

        val settings = home ?: return@Column
        HomeCardPicker(
            settings = settings,
            data = cardData,
            onTop = { top -> scope.launch { repository.setHomeTop(top) } },
            onBottom = { bottom -> scope.launch { repository.setHomeBottom(bottom) } },
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 12.dp),
        )
        GroupCard(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)) {
            ListRow(
                icon = FinanceIcons.Reports,
                title = "Pace bar",
                subtitle = "Under Left to spend and Spent this month",
                onClick = null,
                showDivider = false,
            ) {
                FinanceSwitch(settings.showPaceBar) { on -> scope.launch { repository.setHomePaceBar(on) } }
            }
        }
        Text(
            "Swipe the top and the bottom of the card separately to mix them, or use the arrows. Home shows exactly this card.",
            style = FinanceType.caption,
            color = c.text3,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
        )
    }
}

/** "Spent today + Top categories", for the row in Settings. */
internal fun HomeCardSettings.summary(): String =
    if (bottom == com.personal.finance.data.CardBottom.NONE) top.title else "${top.title} + ${bottom.title}"
