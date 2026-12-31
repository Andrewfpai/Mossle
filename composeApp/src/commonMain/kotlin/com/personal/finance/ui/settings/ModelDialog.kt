package com.personal.finance.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.personal.finance.consultant.ClaudeEffort
import com.personal.finance.consultant.ClaudeModel
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.FinanceDialog

/** Which Claude model the Consultant uses, and how much effort it puts into each answer. */
@Composable
internal fun ModelDialog(
    model: ClaudeModel,
    effort: ClaudeEffort,
    onSave: (ClaudeModel, ClaudeEffort) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalFinanceColors.current
    var pickedModel by remember { mutableStateOf(model) }
    var pickedEffort by remember { mutableStateOf(effort) }
    FinanceDialog(
        title = "Consultant model",
        onDismiss = onDismiss,
        primaryLabel = "Save",
        primaryEnabled = true,
        onPrimary = { onSave(pickedModel, pickedEffort) },
    ) {
        Text("Model", style = FinanceType.label, color = c.text2)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ClaudeModel.entries.forEach { m ->
                Option(m.label, m.note, selected = m == pickedModel) { pickedModel = m }
            }
        }
        Text("Effort", style = FinanceType.label, color = c.text2)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ClaudeEffort.entries.forEach { e ->
                Option(e.label, e.note, selected = e == pickedEffort) { pickedEffort = e }
            }
        }
        Text(
            "Any API key works with every model. Higher effort and bigger models answer more carefully but take longer and cost more; " +
                "Claude usage below shows what you've spent.",
            style = FinanceType.caption,
            color = c.text3,
        )
    }
}

@Composable
private fun Option(title: String, note: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalFinanceColors.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) c.iconTint else c.surface)
            .border(1.dp, if (selected) c.icon else c.line, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(title, style = FinanceType.bodyMedium, color = if (selected) c.icon else c.text)
        Text(note, style = FinanceType.caption, color = c.text2)
    }
}
