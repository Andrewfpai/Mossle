package com.personal.finance.ui

import androidx.compose.foundation.background
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import com.personal.finance.money.DigitGrouping
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.em
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.finance.money.Currencies
import com.personal.finance.money.Currency
import com.personal.finance.money.Money
import com.personal.finance.theme.FinanceColors
import com.personal.finance.theme.FinanceType
import com.personal.finance.theme.LocalFinanceColors

/** "¥16" with ".00" smaller and dimmer, as in the design. Negative amounts get "−". Rupiah and yen have no decimals. */
@Composable
fun AmountText(amount: Money, style: TextStyle, color: Color, prefix: String = "", currency: Currency = Currencies.main) {
    val c = LocalFinanceColors.current
    val sign = if (amount.isNegative) "−" else ""
    Text(
        buildAnnotatedString {
            if (currency.decimals == 0) {
                append("$prefix$sign${currency.symbol}${amount.roundedPart}")
            } else {
                append("$prefix$sign${currency.symbol}${amount.yuanPart}")
                withStyle(SpanStyle(fontSize = 0.76.em, color = if (color == c.text) c.text2 else color)) { append(".${amount.fenPart}") }
            }
        },
        style = style,
        color = color,
        maxLines = 1,
    )
}

/** The deep green gradient of the summary cards. CSS: radial-gradient(130% 150% at 0% 0%, start, end 72%). */
@Composable
fun rememberCardBrush(c: FinanceColors) = remember(c) {
    object : ShaderBrush() {
        override fun createShader(size: Size): Shader = RadialGradientShader(
            center = Offset.Zero,
            radius = size.width * 1.4f,
            colors = listOf(c.cardStart, c.cardEnd),
            colorStops = listOf(0f, 0.72f),
        )
    }
}

/** Rounded square with a tinted background and a stroke icon, as used beside list rows. */
@Composable
fun IconChip(icon: ImageVector, size: Int = 36, corner: Int = 12, iconSize: Int = 20, selected: Boolean = false) {
    val c = LocalFinanceColors.current
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(corner.dp)).background(if (selected) c.fab else c.iconTint),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) c.onFab else c.icon, modifier = Modifier.size(iconSize.dp))
    }
}

/** White rounded group of rows with a 1px line under it (design: .grp). */
@Composable
fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalFinanceColors.current
    Column(
        modifier
            .fillMaxWidth()
            .drawBehind { drawRoundRect(c.line, topLeft = Offset(0f, 1.dp.toPx()), size = size, cornerRadius = CornerRadius(20.dp.toPx())) }
            .clip(RoundedCornerShape(20.dp))
            .background(c.surface),
        content = content,
    )
}

/** One row in a [GroupCard]: icon chip, title (and optional subtitle), then whatever goes on the right. */
@Composable
fun ListRow(
    icon: ImageVector,
    title: String,
    onClick: (() -> Unit)?,
    showDivider: Boolean,
    subtitle: String? = null,
    dimmed: Boolean = false,
    trailing: @Composable () -> Unit = {},
) {
    val c = LocalFinanceColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .drawBehind {
                if (showDivider) drawLine(c.line, Offset(60.dp.toPx(), 0f), Offset(size.width - 14.dp.toPx(), 0f), 1.dp.toPx())
            }
            .heightIn(min = 56.dp)
            .padding(start = 12.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.alpha(if (dimmed) 0.5f else 1f)) { IconChip(icon) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).alpha(if (dimmed) 0.6f else 1f)) {
            Text(title, style = FinanceType.bodyMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = FinanceType.caption, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        trailing()
    }
}

/** Grey text plus a chevron, for rows that open something. */
@Composable
fun RowValue(text: String) {
    val c = LocalFinanceColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text, style = FinanceType.label, color = c.text3, maxLines = 1)
        Icon(FinanceIcons.ChevronRight, contentDescription = null, tint = c.text3, modifier = Modifier.size(16.dp))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    val c = LocalFinanceColors.current
    Row(
        modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(text, style = FinanceType.section, color = c.text)
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

/** Pill-shaped segmented control, as at the top of the Add screen. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalFinanceColors.current
    Row(
        modifier
            .clip(CircleShape)
            .background(c.surface)
            .border(1.dp, c.line, CircleShape)
            .padding(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Text(
                label,
                style = FinanceType.segment,
                color = if (on) c.onFab else c.text2,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (on) c.fab else c.surface)
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

/** A labelled text box in the app's style. */
@Composable
fun FieldBox(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    prefix: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textStyle: TextStyle = FinanceType.body,
    singleLine: Boolean = true,
) {
    val c = LocalFinanceColors.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = FinanceType.label, color = c.text2)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.background)
                .border(1.dp, c.line, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (prefix != null) Text(prefix, style = textStyle, color = c.text2, modifier = Modifier.padding(end = 4.dp))
            BasicTextField(
                value = value,
                onValueChange = onValue,
                singleLine = singleLine,
                textStyle = textStyle.copy(color = c.text),
                cursorBrush = SolidColor(c.icon),
                keyboardOptions = keyboardOptions,
                visualTransformation = visualTransformation,
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) Text(placeholder, style = textStyle, color = c.text3, maxLines = 1)
                        inner()
                    }
                },
            )
        }
    }
}

/** Centered dialog card in the app's colours, with Cancel and a primary button. */
@Composable
fun FinanceDialog(
    title: String,
    onDismiss: () -> Unit,
    primaryLabel: String,
    primaryEnabled: Boolean,
    onPrimary: () -> Unit,
    error: String? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    /** Warning-coloured by default, for steps like "Turn off". Off for a plain choice such as "Other server". */
    secondaryWarns: Boolean = true,
    /** Off for a plain message, where OK is the only answer. */
    showCancel: Boolean = true,
    /** For a step that removes or replaces data: the main button turns warning-coloured. */
    destructive: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalFinanceColors.current
    // Read from the app's window before the dialog opens its own: a long dialog is capped to the
    // screen (less room for the system bars), so only its middle scrolls and its buttons stay in view.
    val screenHeight = screenHeight()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .then(if (screenHeight > 0.dp) Modifier.heightIn(max = screenHeight - 100.dp) else Modifier)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(c.surface)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(title, style = FinanceType.title, color = c.text)
            // Only the middle scrolls, so the title and the buttons stay in view.
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                content()
                if (error != null) Text(error, style = FinanceType.caption, color = c.warn)
            }
            val hasSecondary = secondaryLabel != null && onSecondary != null
            DialogButtons(hasSecondary = hasSecondary, hasCancel = showCancel, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                if (hasSecondary) TextAction(secondaryLabel!!, if (secondaryWarns) c.warn else c.icon, onSecondary!!)
                if (showCancel) TextAction("Cancel", c.text2, onDismiss)
                Text(
                    primaryLabel,
                    style = FinanceType.button,
                    color = if (destructive) c.surface else c.onFab,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .alpha(if (primaryEnabled) 1f else 0.45f)
                        .clip(CircleShape)
                        .background(if (destructive) c.warn else c.fab)
                        .clickable(enabled = primaryEnabled, role = Role.Button, onClick = onPrimary)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/**
 * A dialog's buttons, each on one line: [secondary] … [Cancel] [Primary] in one row when they fit.
 * When they don't, the secondary action moves up to its own row, so no button wraps or squeezes.
 */
@Composable
private fun DialogButtons(hasSecondary: Boolean, hasCancel: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = 8.dp.roundToPx()
        val rowGap = 4.dp.roundToPx()
        val max = constraints.maxWidth
        var i = 0
        val secondaryM = if (hasSecondary) measurables[i++] else null
        val cancelM = if (hasCancel) measurables[i++] else null
        val primaryM = measurables[i]
        val loose = Constraints(maxWidth = max)
        val cancel = cancelM?.measure(loose)
        val cancelWidth = cancel?.let { it.width + gap } ?: 0
        val primary = primaryM.measure(Constraints(maxWidth = (max - cancelWidth).coerceAtLeast(0)))
        val secondary = secondaryM?.measure(loose)
        val endWidth = cancelWidth + primary.width
        val endHeight = maxOf(cancel?.height ?: 0, primary.height)
        val oneRow = secondary == null || secondary.width + gap + endWidth <= max
        val top = if (oneRow || secondary == null) 0 else secondary.height + rowGap
        val height = top + maxOf(endHeight, if (oneRow) secondary?.height ?: 0 else 0)
        layout(max, height) {
            if (secondary != null) {
                if (oneRow) secondary.place(0, (height - secondary.height) / 2)
                else secondary.place(max - secondary.width, 0)
            }
            cancel?.place(max - endWidth, top + (endHeight - cancel.height) / 2)
            primary.place(max - primary.width, top + (endHeight - primary.height) / 2)
        }
    }
}

@Composable
private fun TextAction(label: String, color: Color, onClick: () -> Unit) {
    Text(
        label,
        style = FinanceType.button,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}

/** Icon grid for picking one option (account type, category icon). */
@Composable
fun <T> IconPicker(options: List<Pair<T, ImageVector>>, selected: T, onSelect: (T) -> Unit, labels: Map<T, String> = emptyMap()) {
    val c = LocalFinanceColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (value, icon) ->
                    Column(
                        Modifier
                            .width(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.RadioButton) { onSelect(value) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        IconChip(icon, size = 44, corner = 13, iconSize = 22, selected = value == selected)
                        labels[value]?.let {
                            Spacer(Modifier.height(3.dp))
                            Text(it, style = FinanceType.tabLabel, color = if (value == selected) c.text else c.text2, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** 1 → "1st", 22 → "22nd", 13 → "13th". */
fun ordinal(n: Int): String {
    val suffix = if (n % 100 in 11..13) "th" else when (n % 10) {
        1 -> "st"
        2 -> "nd"
        3 -> "rd"
        else -> "th"
    }
    return "$n$suffix"
}

@Composable
/** Round search box with a clear button. */
fun SearchField(value: String, onValue: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val c = LocalFinanceColors.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(c.surface)
            .border(1.dp, c.line, CircleShape)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(FinanceIcons.Search, contentDescription = null, tint = c.text3, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onValue,
            singleLine = true,
            textStyle = FinanceType.body.copy(color = c.text),
            cursorBrush = SolidColor(c.icon),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, style = FinanceType.body, color = c.text3)
                    inner()
                }
            },
        )
        if (value.isNotEmpty()) {
            Icon(
                FinanceIcons.Close,
                contentDescription = "Clear search",
                tint = c.text3,
                modifier = Modifier.size(18.dp).clip(CircleShape).clickable(role = Role.Button) { onValue("") },
            )
        }
    }
}

/** Shows a typed amount with thousands commas ("120,000,000") while the text itself stays plain digits. */
val GroupedDigits = VisualTransformation { text ->
    val m = DigitGrouping.map(text.text)
    TransformedText(
        AnnotatedString(m.text),
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = m.toGrouped[offset.coerceIn(0, text.length)]
            override fun transformedToOriginal(offset: Int) = m.toRaw[offset.coerceIn(0, m.text.length)]
        },
    )
}
