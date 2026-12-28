package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.ThemeId

@Immutable
data class SmanXPColors(
    val isLight: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val surfacePressed: Color,
    val displayBg: Color,
    val border: Color,
    val borderStrong: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val primary: Color,
    val primaryHover: Color,
    val primarySoft: Color,
    val onPrimary: Color,
    val accent: Color,
    val accentSoft: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val violet: Color,
    val violetSoft: Color,
    val keyNum: Color,
    val keyNumText: Color,
    val keyFn: Color,
    val keyFnText: Color,
    val keyOp: Color,
    val keyOpText: Color,
    val keyOpBorder: Color,
    val keyEq: Color,
    val keyEqText: Color,
    val keyDel: Color,
    val keyDelText: Color,
    val graphBg: Color,
    val graphGrid: Color,
    val graphAxis: Color,
    val graphText: Color
)

private val ObsidianPalette = SmanXPColors(
    isLight = false,
    bg = Color(0xFF0C0E12),
    surface = Color(0xFF13161D),
    surfaceCard = Color(0xFF1A1E27),
    surfaceElevated = Color(0xFF222733),
    surfacePressed = Color(0xFF2B3140),
    displayBg = Color(0xFF0F1218),
    border = Color(0x14FFFFFF),
    borderStrong = Color(0x24FFFFFF),
    text = Color(0xFFF5F7FA),
    textSecondary = Color(0xFFC8CFDC),
    textMuted = Color(0xFF8B95A7),
    primary = Color(0xFFF97316),
    primaryHover = Color(0xFFEA580C),
    primarySoft = Color(0x24F97316),
    onPrimary = Color(0xFF0B0C0E),
    accent = Color(0xFF38BDF8),
    accentSoft = Color(0x2438BDF8),
    success = Color(0xFF10B981),
    successSoft = Color(0x2410B981),
    warning = Color(0xFFF59E0B),
    warningSoft = Color(0x24F59E0B),
    danger = Color(0xFFEF4444),
    dangerSoft = Color(0x24EF4444),
    violet = Color(0xFFA78BFA),
    violetSoft = Color(0x24A78BFA),
    keyNum = Color(0xFF1F242F),
    keyNumText = Color(0xFFF5F7FA),
    keyFn = Color(0xFF171B23),
    keyFnText = Color(0xFFCBD5E1),
    keyOp = Color(0xFF2B1F17),
    keyOpText = Color(0xFFFB923C),
    keyOpBorder = Color(0x3DF97316),
    keyEq = Color(0xFFEA580C),
    keyEqText = Color(0xFFFFFFFF),
    keyDel = Color(0xFF2B191D),
    keyDelText = Color(0xFFFCA5A5),
    graphBg = Color(0xFF0C0F14),
    graphGrid = Color(0x1F94A3B8),
    graphAxis = Color(0x6BE2E8F0),
    graphText = Color(0xFF94A3B8)
)

private val MidnightPalette = ObsidianPalette.copy(
    bg = Color(0xFF070D19),
    surface = Color(0xFF0C1425),
    surfaceCard = Color(0xFF131F38),
    surfaceElevated = Color(0xFF1B2A4A),
    surfacePressed = Color(0xFF23355C),
    displayBg = Color(0xFF09101E),
    border = Color(0x2194A3B8),
    borderStrong = Color(0x3894A3B8),
    text = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF8CA0BD),
    primary = Color(0xFF38BDF8),
    primaryHover = Color(0xFF0EA5E9),
    primarySoft = Color(0x2638BDF8),
    onPrimary = Color(0xFF061321),
    keyNum = Color(0xFF17243F),
    keyNumText = Color(0xFFF8FAFC),
    keyFn = Color(0xFF101A30),
    keyFnText = Color(0xFFBAE6FD),
    keyOp = Color(0xFF132C47),
    keyOpText = Color(0xFF7DD3FC),
    keyOpBorder = Color(0x4038BDF8),
    keyEq = Color(0xFF0284C7),
    keyEqText = Color(0xFFFFFFFF),
    keyDel = Color(0xFF2B1A24),
    keyDelText = Color(0xFFFDA4AF),
    graphBg = Color(0xFF070D19)
)

private val OledPalette = ObsidianPalette.copy(
    bg = Color(0xFF000000),
    surface = Color(0xFF050507),
    surfaceCard = Color(0xFF0E1014),
    surfaceElevated = Color(0xFF171A21),
    surfacePressed = Color(0xFF21252F),
    displayBg = Color(0xFF030304),
    border = Color(0x1AFFFFFF),
    borderStrong = Color(0x2EFFFFFF),
    text = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFD4D4D8),
    textMuted = Color(0xFF8A8F9B),
    primary = Color(0xFF3B82F6),
    primaryHover = Color(0xFF2563EB),
    primarySoft = Color(0x2E3B82F6),
    onPrimary = Color(0xFFFFFFFF),
    keyNum = Color(0xFF12141A),
    keyNumText = Color(0xFFFFFFFF),
    keyFn = Color(0xFF0A0B0E),
    keyFnText = Color(0xFFCBD5E1),
    keyOp = Color(0xFF101D36),
    keyOpText = Color(0xFF60A5FA),
    keyOpBorder = Color(0x473B82F6),
    keyEq = Color(0xFF2563EB),
    keyEqText = Color(0xFFFFFFFF),
    keyDel = Color(0xFF261217),
    keyDelText = Color(0xFFFCA5A5),
    graphBg = Color(0xFF000000)
)

private val EmeraldPalette = ObsidianPalette.copy(
    bg = Color(0xFF051110),
    surface = Color(0xFF091B1A),
    surfaceCard = Color(0xFF0F2624),
    surfaceElevated = Color(0xFF153330),
    surfacePressed = Color(0xFF1D423E),
    displayBg = Color(0xFF071615),
    border = Color(0x1F5EEAD4),
    borderStrong = Color(0x385EEAD4),
    text = Color(0xFFF0FDFA),
    textSecondary = Color(0xFFCCFBF1),
    textMuted = Color(0xFF7DA9A5),
    primary = Color(0xFF2DD4BF),
    primaryHover = Color(0xFF14B8A6),
    primarySoft = Color(0x262DD4BF),
    onPrimary = Color(0xFF042F2E),
    keyNum = Color(0xFF122C2A),
    keyNumText = Color(0xFFF0FDFA),
    keyFn = Color(0xFF0B201E),
    keyFnText = Color(0xFF99F6E4),
    keyOp = Color(0xFF113532),
    keyOpText = Color(0xFF5EEAD4),
    keyOpBorder = Color(0x422DD4BF),
    keyEq = Color(0xFF0D9488),
    keyEqText = Color(0xFFFFFFFF),
    keyDel = Color(0xFF2C1922),
    keyDelText = Color(0xFFFDA4AF),
    graphBg = Color(0xFF051110)
)

private val DaylightPalette = SmanXPColors(
    isLight = true,
    bg = Color(0xFFF1F5F9),
    surface = Color(0xFFFFFFFF),
    surfaceCard = Color(0xFFF8FAFC),
    surfaceElevated = Color(0xFFEEF2F6),
    surfacePressed = Color(0xFFE2E8F0),
    displayBg = Color(0xFFF8FAFC),
    border = Color(0x170F172A),
    borderStrong = Color(0x290F172A),
    text = Color(0xFF0F172A),
    textSecondary = Color(0xFF334155),
    textMuted = Color(0xFF64748B),
    primary = Color(0xFFEA580C),
    primaryHover = Color(0xFFC2410C),
    primarySoft = Color(0x1AEA580C),
    onPrimary = Color(0xFFFFFFFF),
    accent = Color(0xFF0284C7),
    accentSoft = Color(0x1A0284C7),
    success = Color(0xFF059669),
    successSoft = Color(0x1A059669),
    warning = Color(0xFFD97706),
    warningSoft = Color(0x1FD97706),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0x1ADC2626),
    violet = Color(0xFF7C3AED),
    violetSoft = Color(0x1A7C3AED),
    keyNum = Color(0xFFFFFFFF),
    keyNumText = Color(0xFF0F172A),
    keyFn = Color(0xFFEEF2F6),
    keyFnText = Color(0xFF334155),
    keyOp = Color(0xFFFFF7ED),
    keyOpText = Color(0xFFC2410C),
    keyOpBorder = Color(0x38EA580C),
    keyEq = Color(0xFFEA580C),
    keyEqText = Color(0xFFFFFFFF),
    keyDel = Color(0xFFFEF2F2),
    keyDelText = Color(0xFFB91C1C),
    graphBg = Color(0xFFFAFBFC),
    graphGrid = Color(0x140F172A),
    graphAxis = Color(0x6B0F172A),
    graphText = Color(0xFF475569)
)

private val PaperPalette = SmanXPColors(
    isLight = true,
    bg = Color(0xFFE7DFD0),
    surface = Color(0xFFF4EEE1),
    surfaceCard = Color(0xFFECE4D3),
    surfaceElevated = Color(0xFFE2D8C3),
    surfacePressed = Color(0xFFD6CAB2),
    displayBg = Color(0xFFEEE7D6),
    border = Color(0x1F2D2619),
    borderStrong = Color(0x382D2619),
    text = Color(0xFF1F1B14),
    textSecondary = Color(0xFF433B2E),
    textMuted = Color(0xFF655B48),
    primary = Color(0xFFB45309),
    primaryHover = Color(0xFF92400E),
    primarySoft = Color(0x21B45309),
    onPrimary = Color(0xFFFFFFFF),
    accent = Color(0xFF0369A1),
    accentSoft = Color(0x1F0369A1),
    success = Color(0xFF047857),
    successSoft = Color(0x1F047857),
    warning = Color(0xFFB45309),
    warningSoft = Color(0x21B45309),
    danger = Color(0xFFB91C1C),
    dangerSoft = Color(0x1FB91C1C),
    violet = Color(0xFF6D28D9),
    violetSoft = Color(0x1F6D28D9),
    keyNum = Color(0xFFFAF5EA),
    keyNumText = Color(0xFF1F1B14),
    keyFn = Color(0xFFE3DAC6),
    keyFnText = Color(0xFF3A3226),
    keyOp = Color(0xFFF3E4CC),
    keyOpText = Color(0xFF92400E),
    keyOpBorder = Color(0x40B45309),
    keyEq = Color(0xFFB45309),
    keyEqText = Color(0xFFFFFFFF),
    keyDel = Color(0xFFF2DDD9),
    keyDelText = Color(0xFF991B1B),
    graphBg = Color(0xFFF6F1E6),
    graphGrid = Color(0x1A2D2619),
    graphAxis = Color(0x732D2619),
    graphText = Color(0xFF5C5241)
)

fun paletteFor(themeId: ThemeId): SmanXPColors = when (themeId) {
    ThemeId.OBSIDIAN -> ObsidianPalette
    ThemeId.MIDNIGHT -> MidnightPalette
    ThemeId.OLED -> OledPalette
    ThemeId.EMERALD -> EmeraldPalette
    ThemeId.DAYLIGHT -> DaylightPalette
    ThemeId.PAPER -> PaperPalette
}

val LocalSmanXPColors = staticCompositionLocalOf { ObsidianPalette }

@Composable
fun SmanXPTheme(
    themeId: ThemeId,
    content: @Composable () -> Unit
) {
    val c = paletteFor(themeId)
    val m3Scheme = if (c.isLight) {
        lightColorScheme(
            primary = c.primary,
            onPrimary = c.onPrimary,
            secondary = c.accent,
            background = c.bg,
            onBackground = c.text,
            surface = c.surface,
            onSurface = c.text,
            surfaceVariant = c.surfaceCard,
            onSurfaceVariant = c.textSecondary,
            outline = c.borderStrong,
            error = c.danger
        )
    } else {
        darkColorScheme(
            primary = c.primary,
            onPrimary = c.onPrimary,
            secondary = c.accent,
            background = c.bg,
            onBackground = c.text,
            surface = c.surface,
            onSurface = c.text,
            surfaceVariant = c.surfaceCard,
            onSurfaceVariant = c.textSecondary,
            outline = c.borderStrong,
            error = c.danger
        )
    }

    CompositionLocalProvider(LocalSmanXPColors provides c) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = AppTypography,
            content = content
        )
    }
}
