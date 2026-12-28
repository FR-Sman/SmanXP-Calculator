package com.example.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.math.MathFormat
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors

/**
 * Native Compose mathematical expression formatter that renders exponents
 * as superscripts, subscripts nicely, pretty operators (×, ÷, −), Greek
 * symbols (θ, α, π), and square roots (√) with crisp JetBrains Mono glyphs.
 */
@Composable
fun PrettyMathText(
    expr: String,
    modifier: Modifier = Modifier,
    color: Color = LocalSmanXPColors.current.text,
    fontSize: TextUnit = 15.sp,
    fontWeight: FontWeight = FontWeight.Medium,
    maxLines: Int = 1
) {
    val c = LocalSmanXPColors.current
    val formatted = remember(expr, c.primary, c.textMuted, fontSize) {
        formatMathAnnotated(expr, fontSize, c.primary, color)
    }
    Text(
        text = formatted,
        modifier = modifier,
        color = color,
        fontFamily = JetBrainsMono,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

private fun formatMathAnnotated(
    raw: String,
    baseSize: TextUnit,
    accent: Color,
    baseColor: Color
): AnnotatedString {
    val s = MathFormat.displayExprText(raw)
        .replace("*", " · ")
        .replace("sqrt(", "√(")
        .replace("asin(", "sin⁻¹(")
        .replace("acos(", "cos⁻¹(")
        .replace("atan(", "tan⁻¹(")
        .replace(" - ", " − ")
        .replace(" ^ ", "^")

    val supSize = (baseSize.value * 0.72f).sp
    return buildAnnotatedString {
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (ch == '^' && i + 1 < s.length) {
                i++
                val start = i
                if (s[i] == '(') {
                    var depth = 0
                    while (i < s.length) {
                        if (s[i] == '(') depth++
                        else if (s[i] == ')') {
                            depth--
                            if (depth == 0) { i++; break }
                        }
                        i++
                    }
                    val inner = s.substring(start + 1, (i - 1).coerceAtLeast(start + 1))
                    pushStyle(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = supSize))
                    append(inner)
                    pop()
                } else {
                    if (s[i] == '-' || s[i] == '−') i++
                    while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '.' || s[i] == 'θ' || s[i] == 'α' || s[i] == 'π')) {
                        i++
                    }
                    val expText = s.substring(start, i)
                    pushStyle(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = supSize))
                    append(expText.replace('-', '−'))
                    pop()
                }
            } else if (ch == '√' || ch == 'π' || ch == 'θ' || ch == 'α') {
                pushStyle(
                    SpanStyle(
                        color = if (ch == '√') accent else baseColor,
                        fontStyle = if (ch == 'θ' || ch == 'α' || ch == 'π') FontStyle.Italic else FontStyle.Normal
                    )
                )
                append(ch)
                pop()
                i++
            } else if (ch == '·' || ch == '×' || ch == '÷' || ch == '−' || ch == '+' || ch == '=') {
                append(ch)
                i++
            } else {
                append(ch)
                i++
            }
        }
    }
}
