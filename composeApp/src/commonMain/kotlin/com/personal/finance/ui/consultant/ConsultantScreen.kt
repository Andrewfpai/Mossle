package com.personal.finance.ui.consultant

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.finance.consultant.Consultant
import com.personal.finance.consultant.ConsultantReply
import com.personal.finance.consultant.Problem
import com.personal.finance.consultant.SavingPlan
import com.personal.finance.data.ChatMessageEntity
import com.personal.finance.data.ChatRole
import com.personal.finance.data.ConsultantNoteEntity
import com.personal.finance.data.FinanceRepository
import com.personal.finance.domain.BudgetPeriod
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors
import com.personal.finance.ui.FinanceIcons
import com.personal.finance.ui.GroupCard
import com.personal.finance.ui.IconChip
import com.personal.finance.ui.hhmm
import com.personal.finance.ui.monthName
import com.personal.finance.ui.relativeName
import com.personal.finance.ui.shortLabel
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

/** The Consultant tab, after design/Coach.html (renamed at the user's request). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConsultantScreen(
    consultant: Consultant,
    repository: FinanceRepository,
    hasKey: Boolean?,
    onOpenSettings: () -> Unit,
) {
    val c = LocalFinanceColors.current
    val state by consultant.state.collectAsState()
    val all by consultant.messages.collectAsState(emptyList())
    val shown = remember(all) { all.filter { it.role != ChatRole.CONTEXT } }
    val startDay by repository.monthStartDay.collectAsState(1)
    var input by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val tz = remember { TimeZone.currentSystemDefault() }
    val chat by consultant.currentConversation.collectAsState(null)
    var showChats by rememberSaveable { mutableStateOf(false) }
    val remembered by consultant.rememberedHere.collectAsState(emptyList())
    val rememberedBy = remember(remembered) { remembered.groupBy { it.messageId } }
    // What was undone in this visit, so the reply can say it was forgotten instead of just dropping the line.
    var forgotten by remember { mutableStateOf(mapOf<Long, List<String>>()) }

    if (showChats) {
        ChatsScreen(consultant, onClose = { showChats = false })
        return
    }

    // A failed question goes back in the box so nothing typed is lost.
    LaunchedEffect(state.failure) {
        state.failure?.let { if (input.isBlank()) input = it.question }
    }
    val rows = shown.size + (if (state.sending != null) 2 else 0)
    LaunchedEffect(rows) { if (rows > 0) listState.animateScrollToItem(rows - 1) }

    fun send(text: String) {
        if (text.isBlank() || state.sending != null) return
        consultant.send(text)
        input = ""
    }

    Column(Modifier.fillMaxSize()) {
        Header(
            subtitle = chat?.title?.takeIf { shown.isNotEmpty() } ?: "Answers only when you ask",
            showNewChat = shown.isNotEmpty() && state.sending == null,
            onNewChat = consultant::newChat,
            onOpenChats = { showChats = true },
        )

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (shown.isEmpty() && state.sending == null) {
                EmptyState(hasKey = hasKey, onOpenSettings = onOpenSettings)
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                ) {
                    shown.forEachIndexed { i, message ->
                        val previous = shown.getOrNull(i - 1)
                        if (previous == null || message.createdAt - previous.createdAt > 60 * 60 * 1000) {
                            item(key = "time-${message.id}") { TimeLabel(message.createdAt, tz) }
                        }
                        item(key = message.id) {
                            when (message.role) {
                                ChatRole.USER -> UserBubble(message.text)
                                else -> AssistantMessage(
                                    message = message,
                                    remembered = rememberedBy[message.id].orEmpty(),
                                    forgotten = forgotten[message.id].orEmpty(),
                                    onUndo = { note ->
                                        consultant.deleteNote(note.id)
                                        forgotten = forgotten + (message.id to (forgotten[message.id].orEmpty() + note.text))
                                    },
                                    canAct = state.sending == null,
                                    onAnswer = { answer -> send(answer) },
                                    onUsePlan = { consultant.acceptPlan(message.id) },
                                    onChangePlan = {
                                        input = "Change the plan: "
                                        focus.requestFocus()
                                    },
                                )
                            }
                        }
                    }
                    state.sending?.let { question ->
                        // Shown until the question is saved, so it appears the moment you tap send.
                        if (shown.lastOrNull()?.let { it.role == ChatRole.USER && it.text == question } != true) {
                            item(key = "pending-question") { UserBubble(question) }
                        } else {
                            item(key = "pending-spacer") { Spacer(Modifier.height(0.dp)) }
                        }
                        item(key = "thinking") { Thinking() }
                    }
                }
            }
        }

        // Ask bar (design: suggestion chips above a pill-shaped input). It sits clear of the + button,
        // which rises 30dp above the bottom bar; while typing the bar is hidden, so less room is needed.
        val bottomGap = if (WindowInsets.isImeVisible) 10.dp else 42.dp
        Column(Modifier.fillMaxWidth().background(c.background).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomGap)) {
            state.failure?.let { failure ->
                FailureCard(failure.problem, onRetry = { send(input.ifBlank { failure.question }) }, onDismiss = consultant::dismissFailure, onOpenSettings = onOpenSettings)
                Spacer(Modifier.height(10.dp))
            }
            if (state.sending == null && hasKey == true) {
                Suggestions(startDay, tz, onPick = { send(it) })
                Spacer(Modifier.height(10.dp))
            }
            if (hasKey != false) AskField(
                value = input,
                onValue = { input = it },
                enabled = state.sending == null && hasKey == true,
                onSend = { send(input) },
                focusRequester = focus,
            )
        }
    }
}

@Composable
private fun Header(subtitle: String, showNewChat: Boolean, onNewChat: () -> Unit, onOpenChats: () -> Unit) {
    val c = LocalFinanceColors.current
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 22.dp).height(52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleButton(FinanceIcons.Chats, "Past chats", onClick = onOpenChats)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Consultant", style = FinanceType.header, color = c.text)
            Text(subtitle, style = FinanceType.caption, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (showNewChat) {
            Spacer(Modifier.width(8.dp))
            CircleButton(FinanceIcons.NewChat, "New chat", onClick = onNewChat)
        }
    }
}

@Composable
private fun EmptyState(hasKey: Boolean?, onOpenSettings: () -> Unit) {
    val c = LocalFinanceColors.current
    Column(
        Modifier.fillMaxSize().padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconChip(FinanceIcons.Consultant, size = 52, corner = 17, iconSize = 26)
        Spacer(Modifier.height(16.dp))
        Text("Ask about your money", style = FinanceType.section, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            "It reads what you've logged, your budget and your balances, then explains. The app does the maths, so the numbers are exact.",
            style = FinanceType.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
            color = c.text2,
            textAlign = TextAlign.Center,
        )
        if (hasKey == false) {
            Spacer(Modifier.height(18.dp))
            Text("It needs your Claude API key first.", style = FinanceType.label, color = c.text3)
            Spacer(Modifier.height(10.dp))
            PillButton("Add the key in Settings", filled = true, onClick = onOpenSettings)
        }
    }
}

@Composable
private fun TimeLabel(millis: Long, tz: TimeZone) {
    val c = LocalFinanceColors.current
    val at = Instant.fromEpochMilliseconds(millis).toLocalDateTime(tz)
    val today = Clock.System.todayIn(tz)
    val day = at.date.relativeName(today) ?: at.date.shortLabel()
    Text(
        "$day ${at.time.hhmm()}",
        style = FinanceType.small.copy(fontWeight = FontWeight.Normal),
        color = c.text3,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp),
    )
}

@Composable
private fun UserBubble(text: String) {
    val c = LocalFinanceColors.current
    Box(Modifier.fillMaxWidth().padding(bottom = 14.dp), contentAlignment = Alignment.CenterEnd) {
        Text(
            text,
            style = FinanceType.body.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
            color = c.onFab,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                .background(c.fab)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun AssistantMessage(
    message: ChatMessageEntity,
    remembered: List<ConsultantNoteEntity>,
    forgotten: List<String>,
    onUndo: (ConsultantNoteEntity) -> Unit,
    canAct: Boolean,
    onAnswer: (String) -> Unit,
    onUsePlan: () -> Unit,
    onChangePlan: () -> Unit,
) {
    val c = LocalFinanceColors.current
    val reply = remember(message.text) { ConsultantReply.parse(message.text) }
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconChip(FinanceIcons.Consultant, size = 30, corner = 10, iconSize = 17)
            Text(
                reply?.message ?: "This answer couldn't be read.",
                style = FinanceType.body.copy(fontSize = 14.5.sp, lineHeight = 21.sp),
                color = c.text,
                modifier = Modifier.weight(1f).padding(top = 4.dp),
            )
        }
        remembered.forEach { note -> MemoryLine(note.text, onUndo = { onUndo(note) }) }
        forgotten.forEach { text -> MemoryLine(text, onUndo = null) }
        reply?.plan?.let { plan ->
            PlanCard(plan, accepted = message.planAccepted, canAct = canAct, onAnswer = onAnswer, onUse = onUsePlan, onChange = onChangePlan)
        }
    }
}

/** "Remembered: …" under the reply that saved it, with Undo; or, once undone, that it was forgotten. */
@Composable
private fun MemoryLine(text: String, onUndo: (() -> Unit)?) {
    val c = LocalFinanceColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 40.dp, top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(12.dp))
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(FinanceIcons.Bookmark, contentDescription = null, tint = if (onUndo != null) c.icon else c.text3, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            if (onUndo != null) "Remembered: $text" else "Forgotten: $text",
            style = FinanceType.caption.copy(textDecoration = if (onUndo != null) null else TextDecoration.LineThrough),
            color = if (onUndo != null) c.text2 else c.text3,
            modifier = Modifier.weight(1f).padding(vertical = 6.dp),
        )
        if (onUndo != null) {
            Text(
                "Undo",
                style = FinanceType.label.copy(fontWeight = FontWeight.SemiBold),
                color = c.icon,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClickLabel = "Forget this", onClick = onUndo)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun PlanCard(
    plan: SavingPlan,
    accepted: Boolean,
    canAct: Boolean,
    onAnswer: (String) -> Unit,
    onUse: () -> Unit,
    onChange: () -> Unit,
) {
    val c = LocalFinanceColors.current
    GroupCard(Modifier.padding(start = 40.dp, top = 12.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
                Text(
                    "Saves ${plan.total.formatWhole()} ${plan.by}".trim(),
                    style = FinanceType.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    color = c.text,
                    modifier = Modifier.weight(1f),
                )
                Text("${plan.items.size} ${if (plan.items.size == 1) "change" else "changes"}", style = FinanceType.small.copy(fontWeight = FontWeight.Normal), color = c.text3)
            }
            plan.items.forEachIndexed { i, item ->
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(c.iconTint),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${i + 1}", style = FinanceType.small.copy(fontWeight = FontWeight.Bold), color = c.icon)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(item.category, style = FinanceType.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = c.text)
                        Text(item.detail, style = FinanceType.caption, color = c.text3)
                        if (item.answers.isNotEmpty() && !accepted) {
                            Row(Modifier.padding(top = 7.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item.answers.forEach { answer ->
                                    SmallChip(answer, enabled = canAct) { onAnswer("About ${item.category}: $answer") }
                                }
                            }
                        }
                    }
                    if (item.saves.fen > 0) {
                        Text("−" + item.saves.formatWhole(), style = FinanceType.figure.copy(fontSize = 16.sp), color = c.icon)
                    }
                }
            }
            if (accepted) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                Text(
                    "Plan saved. The Consultant will remember it.",
                    style = FinanceType.caption,
                    color = c.icon,
                    modifier = Modifier.padding(top = 10.dp),
                )
            } else {
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Use this plan", filled = true, enabled = canAct, onClick = onUse, modifier = Modifier.weight(1f))
                    PillButton("Change it", filled = false, enabled = canAct, onClick = onChange, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Thinking() {
    val c = LocalFinanceColors.current
    val pulse by rememberInfiniteTransition(label = "thinking").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulse",
    )
    Row(Modifier.padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconChip(FinanceIcons.Consultant, size = 30, corner = 10, iconSize = 17)
        Text("Looking at your numbers…", style = FinanceType.body.copy(fontSize = 14.5.sp), color = c.text3, modifier = Modifier.alpha(pulse))
    }
}

@Composable
private fun FailureCard(problem: Problem, onRetry: () -> Unit, onDismiss: () -> Unit, onOpenSettings: () -> Unit) {
    val c = LocalFinanceColors.current
    val needsSettings = problem == Problem.NO_KEY || problem == Problem.KEY_REJECTED
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(problem.explanation, style = FinanceType.label, color = c.warn)
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (needsSettings) SmallChip("Open Settings", enabled = true, onClick = onOpenSettings)
            else SmallChip("Try again", enabled = true, onClick = onRetry)
            SmallChip("Dismiss", enabled = true, onClick = onDismiss)
        }
    }
}

@Composable
private fun Suggestions(startDay: Int, tz: TimeZone, onPick: (String) -> Unit) {
    val today = remember(tz) { Clock.System.todayIn(tz) }
    val period = remember(today, startDay) { BudgetPeriod.containing(today, startDay) }
    // Name budget months by the calendar month they mostly cover.
    val thisMonth = period.start.plusHalf(period).monthName()
    val last = BudgetPeriod.containing(period.start.minus(1, DateTimeUnit.DAY), startDay)
    val lastMonth = last.start.plusHalf(last).monthName()
    val ideas = listOf(
        "How am I doing this month?",
        "I'm over budget. What's your plan?",
        "Why is $thisMonth different from $lastMonth?",
        "Can I afford something for ¥500?",
    )
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ideas.forEach { idea -> SmallChip(idea, enabled = true, filled = true, onClick = { onPick(idea) }) }
    }
}

private fun kotlinx.datetime.LocalDate.plusHalf(period: BudgetPeriod) =
    kotlinx.datetime.LocalDate.fromEpochDays(toEpochDays() + period.days / 2)

@Composable
private fun AskField(value: String, onValue: (String) -> Unit, enabled: Boolean, onSend: () -> Unit, focusRequester: FocusRequester) {
    val c = LocalFinanceColors.current
    val canSend = enabled && value.isNotBlank()
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(25.dp))
            .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = { onValue(it.take(1000)) },
            enabled = enabled,
            textStyle = FinanceType.body.copy(color = c.text),
            cursorBrush = SolidColor(c.icon),
            maxLines = 4,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text("Ask about your money", style = FinanceType.body, color = c.text3, maxLines = 1)
                    inner()
                }
            },
        )
        Spacer(Modifier.size(8.dp))
        Box(
            Modifier
                .size(38.dp)
                .alpha(if (canSend) 1f else 0.45f)
                .clip(CircleShape)
                .background(c.fab)
                .clickable(enabled = canSend, role = Role.Button, onClickLabel = "Send", onClick = onSend),
            contentAlignment = Alignment.Center,
        ) {
            Icon(FinanceIcons.ArrowUp, contentDescription = "Send", tint = c.onFab, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun SmallChip(label: String, enabled: Boolean, filled: Boolean = false, onClick: () -> Unit) {
    val c = LocalFinanceColors.current
    Text(
        label,
        style = FinanceType.label.copy(fontWeight = FontWeight.Medium),
        color = c.text,
        maxLines = 1,
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clip(CircleShape)
            .background(if (filled) c.surface else c.surface.copy(alpha = 0f))
            .border(1.dp, c.line, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
private fun PillButton(label: String, filled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = LocalFinanceColors.current
    Box(
        modifier
            .height(42.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(21.dp))
            .background(if (filled) c.fab else c.surface)
            .then(if (filled) Modifier else Modifier.border(1.dp, c.line, RoundedCornerShape(21.dp)))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = FinanceType.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = if (filled) c.onFab else c.text,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}
