package com.personal.finance.ui.consultant

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.finance.consultant.ClaudePricing
import com.personal.finance.consultant.Consultant
import com.personal.finance.data.ChatSectionEntity
import com.personal.finance.data.ConversationEntity
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.FieldBox
import com.personal.finance.ui.FinanceDialog
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.SearchField
import com.personal.finance.ui.GroupCard
import com.personal.finance.ui.IconChip
import com.personal.finance.ui.PlatformBackHandler
import com.personal.finance.ui.pickerLabel
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

/** Past chats, like the Claude app's list: search, sections (folders), rename, move and delete. */
@Composable
fun ChatsScreen(consultant: Consultant, onClose: () -> Unit) {
    val c = LocalFinanceColors.current
    val conversations by consultant.conversations.collectAsState(null)
    val sections by consultant.sections.collectAsState(emptyList())
    val usage by consultant.usage.collectAsState(emptyList())
    val currentId by consultant.conversationId.collectAsState(null)
    val state by consultant.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var dialog by remember { mutableStateOf<ChatDialog?>(null) }
    val tz = remember { TimeZone.currentSystemDefault() }
    val today = remember { Clock.System.todayIn(tz) }

    PlatformBackHandler(onBack = onClose)

    val costById = remember(usage) { usage.groupBy { it.conversationId }.mapValues { ClaudePricing.microDollars(it.value) } }
    val all = conversations.orEmpty()
    val q = query.trim()
    val shown = if (q.isEmpty()) all else all.filter { it.title.contains(q, ignoreCase = true) }
    val sectionIds = sections.map { it.id }.toSet()
    val unfiled = shown.filter { it.sectionId == null || it.sectionId !in sectionIds }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 22.dp).height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleButton(FinanceIcons.ChevronLeft, "Back to the chat", onClick = onClose)
            Spacer(Modifier.width(10.dp))
            Text("Chats", style = FinanceType.header, color = c.text, modifier = Modifier.weight(1f))
            CircleButton(FinanceIcons.FolderPlus, "New section", onClick = { dialog = ChatDialog.NewSection })
            Spacer(Modifier.width(8.dp))
            CircleButton(
                FinanceIcons.NewChat,
                "New chat",
                enabled = state.sending == null,
                onClick = { consultant.newChat(); onClose() },
            )
        }

        SearchField(query, onValue = { query = it }, placeholder = "Search chats", modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))

        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 48.dp)) {
            if (conversations != null && all.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "No chats yet. Ask the Consultant something and the chat will be kept here.",
                        style = FinanceType.body,
                        color = c.text2,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }
            } else if (q.isNotEmpty() && shown.isEmpty()) {
                item(key = "no-match") {
                    Text("No chat titles match \"$q\".", style = FinanceType.body, color = c.text2, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
                }
            }

            sections.forEach { section ->
                val chats = shown.filter { it.sectionId == section.id }
                // While searching, sections without a match are left out.
                if (q.isNotEmpty() && chats.isEmpty()) return@forEach
                item(key = "section-${section.id}") {
                    SectionHeader(
                        name = section.name,
                        count = chats.size,
                        onRename = { dialog = ChatDialog.RenameSection(section) },
                        onDelete = { dialog = ChatDialog.DeleteSection(section) },
                    )
                }
                item(key = "section-chats-${section.id}") {
                    if (chats.isEmpty()) {
                        Text(
                            "Empty. Use Move to section on a chat to file it here.",
                            style = FinanceType.caption,
                            color = c.text3,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    } else {
                        ChatGroup(chats, currentId, costById, tz, today, onOpen = { consultant.openChat(it.id); onClose() }, onAction = { dialog = it })
                    }
                }
            }

            if (unfiled.isNotEmpty()) {
                item(key = "recent-title") {
                    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 8.dp)) {
                        Text(if (sections.isEmpty()) "Recent" else "Other chats", style = FinanceType.section, color = c.text)
                    }
                }
                item(key = "recent") {
                    ChatGroup(unfiled, currentId, costById, tz, today, onOpen = { consultant.openChat(it.id); onClose() }, onAction = { dialog = it })
                }
            }
        }
    }

    when (val d = dialog) {
        null -> Unit
        ChatDialog.NewSection -> NameDialog("New section", "", "Create", onDismiss = { dialog = null }) {
            consultant.addSection(it); dialog = null
        }
        is ChatDialog.RenameSection -> NameDialog("Rename section", d.section.name, "Save", onDismiss = { dialog = null }) {
            consultant.renameSection(d.section.id, it); dialog = null
        }
        is ChatDialog.DeleteSection -> FinanceDialog(
            title = "Delete \"${d.section.name}\"?",
            onDismiss = { dialog = null },
            primaryLabel = "Delete",
            destructive = true,
            primaryEnabled = true,
            onPrimary = { consultant.deleteSection(d.section.id); dialog = null },
        ) {
            Text("The chats in it are kept and move to Other chats.", style = FinanceType.body, color = c.text2)
        }
        is ChatDialog.Rename -> NameDialog("Rename chat", d.chat.title, "Save", maxLength = Consultant.TITLE_MAX, onDismiss = { dialog = null }) {
            consultant.renameChat(d.chat.id, it); dialog = null
        }
        is ChatDialog.Move -> MoveDialog(
            chat = d.chat,
            sections = sections,
            onDismiss = { dialog = null },
            onNewSection = { dialog = ChatDialog.NewSection },
            onPick = { consultant.moveChat(d.chat.id, it); dialog = null },
        )
        is ChatDialog.Delete -> FinanceDialog(
            title = "Delete this chat?",
            onDismiss = { dialog = null },
            primaryLabel = "Delete",
            destructive = true,
            primaryEnabled = true,
            onPrimary = { consultant.deleteChat(d.chat.id); dialog = null },
        ) {
            Text(
                "\"${d.chat.title}\" and all its messages are removed from this phone. This can't be undone. " +
                    "What the Consultant remembers stays, and its cost still counts in Claude usage.",
                style = FinanceType.body,
                color = c.text2,
            )
        }
    }
}

private sealed interface ChatDialog {
    data object NewSection : ChatDialog
    data class RenameSection(val section: ChatSectionEntity) : ChatDialog
    data class DeleteSection(val section: ChatSectionEntity) : ChatDialog
    data class Rename(val chat: ConversationEntity) : ChatDialog
    data class Move(val chat: ConversationEntity) : ChatDialog
    data class Delete(val chat: ConversationEntity) : ChatDialog
}

@Composable
private fun ChatGroup(
    chats: List<ConversationEntity>,
    currentId: Long?,
    costById: Map<Long, Long>,
    tz: TimeZone,
    today: kotlinx.datetime.LocalDate,
    onOpen: (ConversationEntity) -> Unit,
    onAction: (ChatDialog) -> Unit,
) {
    GroupCard(Modifier.padding(horizontal = 16.dp)) {
        chats.forEachIndexed { i, chat ->
            ChatRow(chat, chat.id == currentId, costById[chat.id], tz, today, showDivider = i > 0, onOpen = { onOpen(chat) }, onAction = onAction)
        }
    }
}

@Composable
private fun ChatRow(
    chat: ConversationEntity,
    isCurrent: Boolean,
    cost: Long?,
    tz: TimeZone,
    today: kotlinx.datetime.LocalDate,
    showDivider: Boolean,
    onOpen: () -> Unit,
    onAction: (ChatDialog) -> Unit,
) {
    val c = LocalFinanceColors.current
    var menu by remember { mutableStateOf(false) }
    val date = Instant.fromEpochMilliseconds(chat.updatedAt).toLocalDateTime(tz).date
    val subtitle = buildString {
        append(date.pickerLabel(today))
        if (cost != null && cost > 0) append(" · ${ClaudePricing.format(cost)}")
        if (isCurrent) append(" · open now")
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Open chat", onClick = onOpen)
            .drawBehind {
                if (showDivider) drawLine(c.line, Offset(60.dp.toPx(), 0f), Offset(size.width - 14.dp.toPx(), 0f), 1.dp.toPx())
            }
            .heightIn(min = 56.dp)
            .padding(start = 12.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconChip(FinanceIcons.Consultant, selected = isCurrent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(chat.title, style = FinanceType.bodyMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = FinanceType.caption, color = c.text3, maxLines = 1)
        }
        Box {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Chat options") { menu = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(FinanceIcons.More, contentDescription = "Chat options", tint = c.text2, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                MenuItem("Rename") { menu = false; onAction(ChatDialog.Rename(chat)) }
                MenuItem("Move to section") { menu = false; onAction(ChatDialog.Move(chat)) }
                MenuItem("Delete", warn = true) { menu = false; onAction(ChatDialog.Delete(chat)) }
            }
        }
    }
}

@Composable
private fun MenuItem(label: String, warn: Boolean = false, onClick: () -> Unit) {
    val c = LocalFinanceColors.current
    DropdownMenuItem(
        text = { Text(label, style = FinanceType.body, color = if (warn) c.warn else c.text) },
        onClick = onClick,
    )
}

@Composable
private fun SectionHeader(name: String, count: Int, onRename: () -> Unit, onDelete: () -> Unit) {
    val c = LocalFinanceColors.current
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(FinanceIcons.Folder, contentDescription = null, tint = c.icon, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = FinanceType.section, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(8.dp))
            Text("$count", style = FinanceType.label, color = c.text3)
        }
        Box {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Section options") { menu = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(FinanceIcons.More, contentDescription = "Section options", tint = c.text2, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                MenuItem("Rename section") { menu = false; onRename() }
                MenuItem("Delete section", warn = true) { menu = false; onDelete() }
            }
        }
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    action: String,
    maxLength: Int = Consultant.SECTION_MAX,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    FinanceDialog(
        title = title,
        onDismiss = onDismiss,
        primaryLabel = action,
        primaryEnabled = name.isNotBlank(),
        onPrimary = { onSave(name) },
    ) {
        FieldBox("Name", name, onValue = { name = it.take(maxLength) }, placeholder = if (maxLength == Consultant.SECTION_MAX) "e.g. Budget plans" else "")
    }
}

@Composable
private fun MoveDialog(
    chat: ConversationEntity,
    sections: List<ChatSectionEntity>,
    onDismiss: () -> Unit,
    onNewSection: () -> Unit,
    onPick: (Long?) -> Unit,
) {
    val c = LocalFinanceColors.current
    var picked by remember { mutableStateOf(chat.sectionId?.takeIf { id -> sections.any { it.id == id } }) }
    FinanceDialog(
        title = "Move to section",
        onDismiss = onDismiss,
        primaryLabel = "Move",
        primaryEnabled = true,
        onPrimary = { onPick(picked) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PickRow("No section", picked == null) { picked = null }
            sections.forEach { s -> PickRow(s.name, picked == s.id) { picked = s.id } }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onNewSection).padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(FinanceIcons.FolderPlus, contentDescription = null, tint = c.icon, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("New section…", style = FinanceType.bodyMedium, color = c.icon)
            }
        }
    }
}

@Composable
private fun PickRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalFinanceColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) c.iconTint else c.surface)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(18.dp).clip(CircleShape).border(1.6.dp, if (selected) c.icon else c.text3, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(9.dp).clip(CircleShape).background(c.icon))
        }
        Spacer(Modifier.width(10.dp))
        Text(label, style = FinanceType.body, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun CircleButton(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalFinanceColors.current
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(c.surface)
            .border(1.dp, c.line, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = if (enabled) c.text else c.text3, modifier = Modifier.size(19.dp))
    }
}
