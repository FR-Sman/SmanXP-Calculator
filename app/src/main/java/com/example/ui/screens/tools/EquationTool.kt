package com.example.ui.screens.tools

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FeedbackKind
import com.example.math.MathFormat
import com.example.math.MathSolvers
import com.example.ui.components.PrettyMathText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

private enum class EqnMode(val label: String) {
    QUAD("Quadratic"),
    CUBIC("Cubic"),
    SIM2("2×2 System"),
    SIM3("3×3 System")
}

@Composable
fun EquationToolScreen(
    onSendToHistory: (resultText: String, label: String) -> Unit,
    onFeedback: (FeedbackKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalSmanXPColors.current
    var mode by remember { mutableStateOf(EqnMode.QUAD) }

    // Quadratic
    var qa by remember { mutableStateOf("1") }
    var qb by remember { mutableStateOf("-5") }
    var qc by remember { mutableStateOf("6") }

    // Cubic
    var ca by remember { mutableStateOf("1") }
    var cb by remember { mutableStateOf("-6") }
    var cc by remember { mutableStateOf("11") }
    var cd by remember { mutableStateOf("-6") }

    // 2x2
    var s2a1 by remember { mutableStateOf("2") }
    var s2b1 by remember { mutableStateOf("1") }
    var s2c1 by remember { mutableStateOf("5") }
    var s2a2 by remember { mutableStateOf("1") }
    var s2b2 by remember { mutableStateOf("-1") }
    var s2c2 by remember { mutableStateOf("1") }

    // 3x3
    var s3 by remember {
        mutableStateOf(
            listOf("1", "1", "1", "6", "0", "2", "5", "-4", "2", "5", "-1", "27")
        )
    }

    val quadA = qa.toDoubleOrNull() ?: Double.NaN
    val quadB = qb.toDoubleOrNull() ?: Double.NaN
    val quadC = qc.toDoubleOrNull() ?: Double.NaN
    val quadValid = quadA.isFinite() && quadB.isFinite() && quadC.isFinite() && quadA != 0.0
    val quadDisc = if (quadValid) quadB * quadB - 4 * quadA * quadC else Double.NaN
    val quadVx = if (quadValid) -quadB / (2 * quadA) else 0.0
    val quadVy = if (quadValid) quadA * quadVx * quadVx + quadB * quadVx + quadC else 0.0

    val cubA = ca.toDoubleOrNull() ?: Double.NaN
    val cubB = cb.toDoubleOrNull() ?: 0.0
    val cubC = cc.toDoubleOrNull() ?: 0.0
    val cubD = cd.toDoubleOrNull() ?: 0.0
    val cubValid = cubA.isFinite() && cubA != 0.0
    val cubRoots = remember(cubA, cubB, cubC, cubD) {
        if (cubValid) MathSolvers.findCubicRoots(cubA, cubB, cubC, cubD) else emptyList()
    }

    val a1 = s2a1.toDoubleOrNull() ?: 0.0
    val b1 = s2b1.toDoubleOrNull() ?: 0.0
    val c1 = s2c1.toDoubleOrNull() ?: 0.0
    val a2 = s2a2.toDoubleOrNull() ?: 0.0
    val b2 = s2b2.toDoubleOrNull() ?: 0.0
    val c2 = s2c2.toDoubleOrNull() ?: 0.0
    val det2 = a1 * b2 - a2 * b1
    val sim2Unique = abs(det2) > 1e-12
    val sim2X = if (sim2Unique) (c1 * b2 - c2 * b1) / det2 else 0.0
    val sim2Y = if (sim2Unique) (a1 * c2 - a2 * c1) / det2 else 0.0

    val sim3Res = remember(s3) {
        val v = DoubleArray(12) { s3[it].toDoubleOrNull() ?: 0.0 }
        val d = MathSolvers.det3(v[0], v[1], v[2], v[4], v[5], v[6], v[8], v[9], v[10])
        if (abs(d) < 1e-12) null
        else {
            val dx = MathSolvers.det3(v[3], v[1], v[2], v[7], v[5], v[6], v[11], v[9], v[10])
            val dy = MathSolvers.det3(v[0], v[3], v[2], v[4], v[7], v[6], v[8], v[11], v[10])
            val dz = MathSolvers.det3(v[0], v[1], v[3], v[4], v[5], v[7], v[8], v[9], v[11])
            Triple(dx / d, dy / d, dz / d)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Segmented picker
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .clip(RoundedCornerShape(12.dp))
                .background(c.surfaceCard)
                .border(1.dp, c.border, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EqnMode.entries.forEach { m ->
                val active = mode == m
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) c.primary else Color.Transparent)
                        .clickable {
                            onFeedback(FeedbackKind.TAP)
                            mode = m
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(m.label, color = if (active) c.onPrimary else c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        when (mode) {
            EqnMode.QUAD -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PrettyMathText("ax^2 + bx + c = 0", fontSize = 16.sp, color = c.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolNumberField("a", qa, { qa = it }, Modifier.weight(1f))
                        ToolNumberField("b", qb, { qb = it }, Modifier.weight(1f))
                        ToolNumberField("c", qc, { qc = it }, Modifier.weight(1f))
                    }
                }

                if (quadValid) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.surfaceCard)
                            .border(1.dp, c.border, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isComplex = quadDisc < -1e-12
                        val resSummary = if (isComplex) {
                            val re = -quadB / (2 * quadA)
                            val im = sqrt(-quadDisc) / abs(2 * quadA)
                            "${MathFormat.fmtNum(re, 6)} ± ${MathFormat.fmtNum(im, 6)}i"
                        } else {
                            val sd = if (abs(quadDisc) <= 1e-12) 0.0 else sqrt(quadDisc)
                            val x1 = (-quadB + sd) / (2 * quadA)
                            val x2 = (-quadB - sd) / (2 * quadA)
                            "x₁=${MathFormat.fmtNum(x1, 7)}, x₂=${MathFormat.fmtNum(x2, 7)}"
                        }

                        if (isComplex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.displayBg)
                                    .border(1.dp, c.border, RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            ) {
                                Column {
                                    Text("Complex Conjugate Roots", color = c.textMuted, fontSize = 11.sp)
                                    Text(resSummary, color = c.primary, fontFamily = JetBrainsMono, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            val sd = if (abs(quadDisc) <= 1e-12) 0.0 else sqrt(quadDisc)
                            val x1 = (-quadB + sd) / (2 * quadA)
                            val x2 = (-quadB - sd) / (2 * quadA)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatBox("Root x₁", MathFormat.fmtNum(x1, 7), Modifier.weight(1f), valueColor = c.success)
                                StatBox("Root x₂", MathFormat.fmtNum(x2, 7), Modifier.weight(1f), valueColor = c.success)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatBox("Discriminant (Δ)", MathFormat.fmtNum(quadDisc, 6), Modifier.weight(1f))
                            StatBox("Vertex (h, k)", "(${MathFormat.fmtNum(quadVx, 4)}, ${MathFormat.fmtNum(quadVy, 4)})", Modifier.weight(1f), valueColor = c.accent)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surface)
                                .border(1.dp, c.border, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Step-by-step Formula", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("x = (−b ± √(b² − 4ac)) / (2a)", color = c.textSecondary, fontFamily = JetBrainsMono, fontSize = 11.sp)
                            Text("Δ = (${MathFormat.fmtNum(quadB, 5)})² − 4(${MathFormat.fmtNum(quadA, 5)})(${MathFormat.fmtNum(quadC, 5)}) = ${MathFormat.fmtNum(quadDisc, 6)}", color = c.textSecondary, fontFamily = JetBrainsMono, fontSize = 11.sp)
                            Text("x = (${MathFormat.fmtNum(-quadB, 5)} ± √${MathFormat.fmtNum(quadDisc, 5)}) / ${MathFormat.fmtNum(2 * quadA, 5)}", color = c.textSecondary, fontFamily = JetBrainsMono, fontSize = 11.sp)
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.primary)
                                .clickable {
                                    onFeedback(FeedbackKind.EQ)
                                    onSendToHistory(resSummary, "${MathFormat.fmtNum(quadA, 4)}x² + ${MathFormat.fmtNum(quadB, 4)}x + ${MathFormat.fmtNum(quadC, 4)} = 0")
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Save to History", color = c.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text(
                        "Coefficient a must be non-zero",
                        color = c.danger,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.dangerSoft)
                            .padding(14.dp)
                    )
                }
            }

            EqnMode.CUBIC -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PrettyMathText("ax^3 + bx^2 + cx + d = 0", fontSize = 16.sp, color = c.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ToolNumberField("a", ca, { ca = it }, Modifier.weight(1f))
                        ToolNumberField("b", cb, { cb = it }, Modifier.weight(1f))
                        ToolNumberField("c", cc, { cc = it }, Modifier.weight(1f))
                        ToolNumberField("d", cd, { cd = it }, Modifier.weight(1f))
                    }
                }
                if (cubValid) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.surfaceCard)
                            .border(1.dp, c.border, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Real Roots Found", color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        if (cubRoots.isEmpty()) {
                            Text("No real roots within [-100, 100]", color = c.textMuted, fontSize = 13.sp)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                cubRoots.forEachIndexed { idx, r ->
                                    StatBox("x${idx + 1}", MathFormat.fmtNum(r, 7), Modifier.weight(1f), valueColor = c.success)
                                }
                            }
                        }
                    }
                }
            }

            EqnMode.SIM2 -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("a₁x + b₁y = c₁  ,  a₂x + b₂y = c₂", color = c.text, fontFamily = JetBrainsMono, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolNumberField("a₁", s2a1, { s2a1 = it }, Modifier.weight(1f))
                        ToolNumberField("b₁", s2b1, { s2b1 = it }, Modifier.weight(1f))
                        ToolNumberField("c₁", s2c1, { s2c1 = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolNumberField("a₂", s2a2, { s2a2 = it }, Modifier.weight(1f))
                        ToolNumberField("b₂", s2b2, { s2b2 = it }, Modifier.weight(1f))
                        ToolNumberField("c₂", s2c2, { s2c2 = it }, Modifier.weight(1f))
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.border, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    if (sim2Unique) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatBox("x", MathFormat.fmtNum(sim2X, 7), Modifier.weight(1f), valueColor = c.success)
                            StatBox("y", MathFormat.fmtNum(sim2Y, 7), Modifier.weight(1f), valueColor = c.success)
                        }
                    } else {
                        Text("Parallel or identical lines (determinant = 0)", color = c.warning, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            EqnMode.SIM3 -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("aᵢx + bᵢy + cᵢz = dᵢ", color = c.textSecondary, fontFamily = JetBrainsMono, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    val cols = listOf("a", "b", "c", "d")
                    for (row in 0 until 3) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (col in 0 until 4) {
                                val idx = row * 4 + col
                                ToolNumberField("${cols[col]}${row + 1}", s3[idx], { next ->
                                    s3 = s3.toMutableList().also { it[idx] = next }
                                }, Modifier.weight(1f))
                            }
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.border, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    if (sim3Res != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatBox("x", MathFormat.fmtNum(sim3Res.first, 7), Modifier.weight(1f), valueColor = c.success)
                            StatBox("y", MathFormat.fmtNum(sim3Res.second, 7), Modifier.weight(1f), valueColor = c.success)
                            StatBox("z", MathFormat.fmtNum(sim3Res.third, 7), Modifier.weight(1f), valueColor = c.success)
                        }
                    } else {
                        Text("Singular system (determinant = 0)", color = c.warning, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Live Curve Plot for quad/cubic/sim2
        if (mode != EqnMode.SIM3) {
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
                val success = c.success
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    drawRect(c.graphBg)

                    var xMin = -6.0; var xMax = 6.0; var yMin = -6.0; var yMax = 6.0
                    if (mode == EqnMode.QUAD && quadValid) {
                        val isTwoReal = quadDisc > 1e-12
                        val span = if (isTwoReal) {
                            val sd = sqrt(quadDisc)
                            max(4.0, abs(((-quadB + sd) / (2 * quadA)) - ((-quadB - sd) / (2 * quadA))) * 1.4)
                        } else 6.0
                        xMin = quadVx - span; xMax = quadVx + span
                        val yA = quadA * xMin * xMin + quadB * xMin + quadC
                        yMin = minOf(quadVy, yA, 0.0) - 2.0
                        yMax = maxOf(quadVy, yA, 0.0) + 2.0
                    } else if (mode == EqnMode.CUBIC && cubValid && cubRoots.isNotEmpty()) {
                        xMin = min(cubRoots.min(), -2.0) - 2.0
                        xMax = max(cubRoots.max(), 2.0) + 2.0
                        yMin = -8.0; yMax = 8.0
                    } else if (mode == EqnMode.SIM2 && sim2Unique) {
                        xMin = sim2X - 6.0; xMax = sim2X + 6.0
                        yMin = sim2Y - 6.0; yMax = sim2Y + 6.0
                    }

                    fun sx(x: Double) = (((x - xMin) / (xMax - xMin)) * w).toFloat()
                    fun sy(y: Double) = (h - ((y - yMin) / (yMax - yMin)) * h).toFloat()

                    for (i in 1 until 8) {
                        drawLine(c.graphGrid, Offset(w * i / 8f, 0f), Offset(w * i / 8f, h), strokeWidth = 1.5f)
                        drawLine(c.graphGrid, Offset(0f, h * i / 8f), Offset(w, h * i / 8f), strokeWidth = 1.5f)
                    }
                    if (yMin <= 0 && yMax >= 0) drawLine(c.graphAxis, Offset(0f, sy(0.0)), Offset(w, sy(0.0)), strokeWidth = 2f)
                    if (xMin <= 0 && xMax >= 0) drawLine(c.graphAxis, Offset(sx(0.0), 0f), Offset(sx(0.0), h), strokeWidth = 2f)

                    fun drawCurve(color: Color, fn: (Double) -> Double) {
                        val path = Path()
                        var started = false
                        for (i in 0..240) {
                            val x = xMin + (xMax - xMin) * i / 240.0
                            val y = fn(x)
                            if (!y.isFinite()) { started = false; continue }
                            val px = sx(x); val py = sy(y)
                            if (!started) { path.moveTo(px, py); started = true } else path.lineTo(px, py)
                        }
                        drawPath(path, color = color, style = Stroke(width = 4.5f))
                    }

                    fun drawDot(x: Double, y: Double, color: Color, label: String) {
                        val px = sx(x); val py = sy(y)
                        drawCircle(color, radius = 9f, center = Offset(px, py))
                        drawCircle(c.graphBg, radius = 9f, center = Offset(px, py), style = Stroke(width = 3f))
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            textSize = 24f
                            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            this.color = color.toArgb()
                        }
                        drawIntoCanvas { it.nativeCanvas.drawText(label, px + 12f, max(28f, py - 10f), p) }
                    }

                    when (mode) {
                        EqnMode.QUAD -> if (quadValid) {
                            drawCurve(primary) { x -> quadA * x * x + quadB * x + quadC }
                            drawDot(quadVx, quadVy, accent, "V(${MathFormat.fmtNum(quadVx, 3)}, ${MathFormat.fmtNum(quadVy, 3)})")
                            if (quadDisc > 1e-12) {
                                val sd = sqrt(quadDisc)
                                drawDot((-quadB + sd) / (2 * quadA), 0.0, success, "x₁")
                                drawDot((-quadB - sd) / (2 * quadA), 0.0, success, "x₂")
                            } else if (abs(quadDisc) <= 1e-12) {
                                drawDot(quadVx, 0.0, success, "x")
                            }
                        }
                        EqnMode.CUBIC -> if (cubValid) {
                            drawCurve(primary) { x -> ((cubA * x + cubB) * x + cubC) * x + cubD }
                            cubRoots.forEachIndexed { idx, r -> drawDot(r, 0.0, success, "r${idx + 1}") }
                        }
                        EqnMode.SIM2 -> {
                            if (abs(b1) > 1e-9) drawCurve(primary) { x -> (c1 - a1 * x) / b1 }
                            if (abs(b2) > 1e-9) drawCurve(accent) { x -> (c2 - a2 * x) / b2 }
                            if (sim2Unique) drawDot(sim2X, sim2Y, success, "(${MathFormat.fmtNum(sim2X, 3)}, ${MathFormat.fmtNum(sim2Y, 3)})")
                        }
                        EqnMode.SIM3 -> Unit
                    }
                }
            }
        }
    }
}
