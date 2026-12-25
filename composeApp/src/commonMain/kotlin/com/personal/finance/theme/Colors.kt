package com.personal.finance.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Colour tokens from the design handoff (HANDOFF.md, "Colour tokens"). */
@Immutable
data class FinanceColors(
    val background: Color,
    val surface: Color,
    val text: Color,
    val text2: Color,
    val text3: Color,
    val line: Color,
    /** Background of the icon chips next to entries. */
    val iconTint: Color,
    /** Entry icons and the active tab. */
    val icon: Color,
    val cardStart: Color,
    val cardEnd: Color,
    val fab: Color,
    val onFab: Color,
    /** Text on the green summary card. */
    val onCard: Color,
    val warn: Color,
    /** Marks "now": today, the current week. */
    val gold: Color,
    /** Only for over-pace and increases. */
    val coral: Color,
    val isDark: Boolean,
)

val LightColors = FinanceColors(
    background = Color(0xFFF0F4F1),
    surface = Color(0xFFFFFFFF),
    text = Color(0xFF10201B),
    text2 = Color(0xFF475851),
    text3 = Color(0xFF5F6E68),
    line = Color(0xFFDBE4DE),
    iconTint = Color(0xFFE0EEE6),
    icon = Color(0xFF15634B),
    cardStart = Color(0xFF155443),
    cardEnd = Color(0xFF0B382D),
    fab = Color(0xFF0F4A3B),
    onFab = Color(0xFFF2F6F1),
    onCard = Color(0xFFF2F6F1),
    warn = Color(0xFFA8401F),
    gold = Color(0xFFE6D29C),
    coral = Color(0xFFFF9A7B),
    isDark = false,
)

val DarkColors = FinanceColors(
    background = Color(0xFF08100E),
    surface = Color(0xFF101916),
    text = Color(0xFFE7EDE9),
    text2 = Color(0xFFA6B3AD),
    text3 = Color(0xFF86948E),
    line = Color(0xFF1E2A26),
    iconTint = Color(0xFF142820),
    icon = Color(0xFF66C8A2),
    cardStart = Color(0xFF1A5F4D),
    cardEnd = Color(0xFF0D3F32),
    fab = Color(0xFF3AAB85),
    onFab = Color(0xFF06130F),
    onCard = Color(0xFFF2F6F1),
    warn = Color(0xFFFF9A7B),
    gold = Color(0xFFE6D29C),
    coral = Color(0xFFFF9A7B),
    isDark = true,
)

val LocalFinanceColors = staticCompositionLocalOf { LightColors }
