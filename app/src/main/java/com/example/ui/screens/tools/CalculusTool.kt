package com.example.ui.screens.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.FeedbackKind
import com.example.math.EvalContext
import com.example.math.MathEngine
import com.example.math.MathFormat
import com.example.math.MathSolvers
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private sealed class CalcResult {
    data class Deriv(val slope: Double, val x0: Double, val y0: Double) : CalcResult()
    data class Integ(val area: Double, val a: Double, val b: Double) : CalcResult()
    data class Err(val message: String) : CalcResult()
}

@Composable
fun CalculusToolScreen(
    initialExpr: String,
    values: Map<String, Double>,
    answer: Double,
    settings: AppSettings,
    onSendToHistory: (resultVal: Double, label: String) -> Unit,
    onFeedback: (FeedbackKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalSmanXPColors.current
    var mode by remember { mutableStateOf("deriv") }
    var expr by remember { mutableStateOf(if (initialExpr.contains('x')) initialExpr else "x^2 + 1") }
    var vName by remember { mutableStateOf("x") }
    var point by remember { mutableStateOf("2") }
    var boundA by remember { mutableStateOf("0") }
    var boundB by remember { mutableStateOf("3") }

    val evalCtx = remember(values, answer, settings.degreeMode, settings.effectiveGravity) {
        EvalContext(values, answer, settings.degreeMode, settings.effectiveGravity)
    }

    val result: CalcResult = remember(mode, expr, vName, point, boundA, boundB, evalCtx) {
        val clean = expr.trim()
        val v = vName.trim().ifEmpty { "x" }
        if (clean.isEmpty()) return@remember CalcResult.Err("Enter a function f(x)")
        try {
            if (mode == "deriv") {
                val x0 = point.toDoubleOrNull() ?: return@remember CalcResult.Err("Invalid point x₀")
                val slope = MathSolvers.computeDerivative(clean, v, x0, evalCtx)
                val fn = MathEngine.compileForGraph(clean, v, evalCtx)
                val y0 = fn?.invoke(x0) ?: Double.NaN
                CalcResult.Deriv(slope, x0, y0)
            } else {
                val a = boundA.toDoubleOrNull() ?: return@remember CalcResult.Err("Invalid lower bound")
                val b = boundB.toDoubleOrNull() ?: return@remember CalcResult.Err("Invalid upper bound")
                val area = MathSolvers.computeIntegral(clean, v, a, b, evalCtx, n = 400)
                CalcResult.Integ(area, a, b)
            }
        } catch (e: Exception) {
            CalcResult.Err(e.message ?: "Calculation error")
        }
    }

    val fn = remember(expr, vName, evalCtx) {
        MathEngine.compileForGraph(expr.trim(), vName.trim().ifEmpty { "x" }, evalCtx)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Toggle
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(c.surfaceCard)
                .border(1.dp, c.border, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("deriv" to "d/dx Derivative", "integ" to "∫ Definite Integral").forEach { (id, label) ->
                val active = mode == id
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) c.primary else Color.Transparent)
                        .clickable {
                            onFeedback(FeedbackKind.TAP)
                            mode = id
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (active) c.onPrimary else c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Inputs
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surfaceCard)
                .border(1.dp, c.border, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Function f(${vName.ifEmpty { "x" }})", color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(c.surface)
                        .border(1.dp, c.borderStrong, RoundedCornerShape(11.dp))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    BasicTextField(
                        value = expr,
                        onValueChange = { expr = it },
                        singleLine = true,
                        textStyle = TextStyle(color = c.text, fontFamily = JetBrainsMono, fontSize = 14.sp),
                        cursorBrush = SolidColor(c.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(0.8f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Var", color = c.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surface)
                            .border(1.dp, c.borderStrong, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicTextField(
                            value = vName,
                            onValueChange = { vName = it },
                            singleLine = true,
                            textStyle = TextStyle(color = c.text, fontFamily = JetBrainsMono, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            cursorBrush = SolidColor(c.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (mode == "deriv") {
                    ToolNumberField("Evaluate at ${vName.ifEmpty { "x" }}₀", point, { point = it }, Modifier.weight(2f))
                } else {
                    ToolNumberField("Lower (a)", boundA, { boundA = it }, Modifier.weight(1f))
                    ToolNumberField("Upper (b)", boundB, { boundB = it }, Modifier.weight(1f))
                }
            }
        }

        // Result card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surfaceCard)
                .border(1.dp, c.border, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val formulaLabel = if (mode == "deriv") {
                "d/d${vName.ifEmpty { "x" }} (${expr.trim()}) | ${vName.ifEmpty { "x" }}=$point"
            } else {
                "∫[$boundA, $boundB] (${expr.trim()}) d${vName.ifEmpty { "x" }}"
            }
            Text(formulaLabel, color = c.textSecondary, fontFamily = JetBrainsMono, fontSize = 12.sp)

            when (result) {
                is CalcResult.Err -> {
                    Text(
                        result.message,
                        color = c.danger,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.dangerSoft)
                            .padding(10.dp)
                    )
                }
                is CalcResult.Deriv -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.displayBg)
                            .border(1.dp, c.border, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text("Instantaneous Slope (Tangent)", color = c.textMuted, fontSize = 11.sp)
                        Text(MathFormat.fmtNum(result.slope, 8), color = c.success, fontFamily = JetBrainsMono, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.primary)
                            .clickable {
                                onFeedback(FeedbackKind.EQ)
                                onSendToHistory(result.slope, "d/d$vName($expr) @ $point")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Save Result to History", color = c.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                is CalcResult.Integ -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.displayBg)
                            .border(1.dp, c.border, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text("Definite Integral (Signed Area)", color = c.textMuted, fontSize = 11.sp)
                        Text(MathFormat.fmtNum(result.area, 8), color = c.success, fontFamily = JetBrainsMono, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.primary)
                            .clickable {
                                onFeedback(FeedbackKind.EQ)
                                onSendToHistory(result.area, "∫[$boundA,$boundB] ($expr) d$vName")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Save Result to History", color = c.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Calculus Visualization Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(c.graphBg)
                .border(1.dp, c.borderStrong, RoundedCornerShape(16.dp))
        ) {
            val primary = c.primary
            val accent = c.accent
            val shadeColor = c.accent.copy(alpha = 0.24f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(c.graphBg)
                val f = fn ?: return@Canvas

                val xMin: Double
                val xMax: Double
                if (mode == "deriv") {
                    val x0 = point.toDoubleOrNull() ?: 0.0
                    xMin = x0 - 4.0; xMax = x0 + 4.0
                } else {
                    val a = boundA.toDoubleOrNull() ?: 0.0
                    val b = boundB.toDoubleOrNull() ?: 3.0
                    val pad = max(1.5, abs(b - a) * 0.4)
                    xMin = min(a, b) - pad
                    xMax = max(a, b) + pad
                }

                var yMin = Double.POSITIVE_INFINITY
                var yMax = Double.NEGATIVE_INFINITY
                for (i in 0..120) {
                    val x = xMin + (xMax - xMin) * i / 120.0
                    val y = f(x)
                    if (y.isFinite() && abs(y) < 1e4) {
                        if (y < yMin) yMin = y
                        if (y > yMax) yMax = y
                    }
                }
                if (!yMin.isFinite() || !yMax.isFinite()) { yMin = -5.0; yMax = 5.0 }
                val span = max(1.0, (yMax - yMin) * 0.15)
                yMin = min(yMin, 0.0) - span
                yMax = max(yMax, 0.0) + span

                fun sx(x: Double) = (((x - xMin) / (xMax - xMin)) * w).toFloat()
                fun sy(y: Double) = (h - ((y - yMin) / (yMax - yMin)) * h).toFloat()

                for (i in 1 until 8) {
                    drawLine(c.graphGrid, Offset(w * i / 8f, 0f), Offset(w * i / 8f, h), strokeWidth = 1.5f)
                    drawLine(c.graphGrid, Offset(0f, h * i / 8f), Offset(w, h * i / 8f), strokeWidth = 1.5f)
                }
                if (yMin <= 0 && yMax >= 0) drawLine(c.graphAxis, Offset(0f, sy(0.0)), Offset(w, sy(0.0)), strokeWidth = 2f)
                if (xMin <= 0 && xMax >= 0) drawLine(c.graphAxis, Offset(sx(0.0), 0f), Offset(sx(0.0), h), strokeWidth = 2f)

                // Shaded integral region
                if (result is CalcResult.Integ) {
                    val lo = min(result.a, result.b)
                    val hi = max(result.a, result.b)
                    val areaPath = Path().apply {
                        moveTo(sx(lo), sy(0.0))
                        for (i in 0..140) {
                            val x = lo + (hi - lo) * i / 140.0
                            val y = f(x)
                            if (y.isFinite()) lineTo(sx(x), sy(y))
                        }
                        lineTo(sx(hi), sy(0.0))
                        close()
                    }
                    drawPath(areaPath, color = shadeColor)
                }

                // Main curve
                val curve = Path()
                var started = false
                for (i in 0..240) {
                    val x = xMin + (xMax - xMin) * i / 240.0
                    val y = f(x)
                    if (!y.isFinite()) { started = false; continue }
                    if (!started) { curve.moveTo(sx(x), sy(y)); started = true } else curve.lineTo(sx(x), sy(y))
                }
                drawPath(curve, color = primary, style = Stroke(width = 4.5f))

                // Tangent line for derivative
                if (result is CalcResult.Deriv && result.y0.isFinite()) {
                    fun tY(x: Double) = result.y0 + result.slope * (x - result.x0)
                    drawLine(
                        color = accent,
                        start = Offset(sx(xMin), sy(tY(xMin))),
                        end = Offset(sx(xMax), sy(tY(xMax))),
                        strokeWidth = 3.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                    )
                    drawCircle(accent, radius = 9f, center = Offset(sx(result.x0), sy(result.y0)))
                    drawCircle(c.graphBg, radius = 9f, center = Offset(sx(result.x0), sy(result.y0)), style = Stroke(width = 3f))
                }
            }
        }
    }
}
