package com.personal.finance.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors

enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", FinanceIcons.Home),
    Reports("Reports", FinanceIcons.Reports),
    Consultant("Consultant", FinanceIcons.Consultant),
    Settings("Settings", FinanceIcons.Settings),
}

/** Bottom bar from the design: Home, Reports, centre + button, Consultant, Settings (the design called it Coach). */
@Composable
fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit, onAdd: () -> Unit) {
    val c = LocalFinanceColors.current
    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(c.surface)
                .navigationBarsPadding(),
        ) {
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(c.line))
            Row(
                Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                TabItem(Tab.Home, selected, onSelect)
                TabItem(Tab.Reports, selected, onSelect)
                Spacer(Modifier.weight(1f))
                TabItem(Tab.Consultant, selected, onSelect)
                TabItem(Tab.Settings, selected, onSelect)
            }
        }
        // The + button sits half above the bar, ringed in the bar colour.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-30).dp)
                .size(60.dp)
                .shadow(10.dp, CircleShape, ambientColor = c.cardEnd, spotColor = c.cardEnd)
                .clip(CircleShape)
                .background(c.fab)
                .border(4.dp, c.surface, CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Add an expense", onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(FinanceIcons.Plus, contentDescription = "Add an expense", tint = c.onFab, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TabItem(tab: Tab, selected: Tab, onSelect: (Tab) -> Unit) {
    val c = LocalFinanceColors.current
    val on = tab == selected
    val color = if (on) c.icon else c.text3
    Column(
        Modifier
            .weight(1f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
            ) { onSelect(tab) }
            .padding(top = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(tab.icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        Text(
            tab.label,
            style = FinanceType.tabLabel.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
            color = color,
        )
    }
}
