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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FeedbackKind
import com.example.math.MathFormat
import com.example.math.MathSolvers
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private enum class MatOp(val label: String) {
    ADD("A + B"),
    SUB("A − B"),
    MUL("A × B"),
    DET_A("det(A)"),
    INV_A("A⁻¹"),
    TRANS_A("Aᵀ")
}

private sealed class MatResult {
    data class Matrix(val label: String, val data: Array<DoubleArray>) : MatResult()
    data class Scalar(val label: String, val value: Double) : MatResult()
    data class Error(val msg: String) : MatResult()
}

@Composable
fun MatrixVectorToolScreen(
    degreeMode: Boolean,
    onToast: (String) -> Unit,
    onFeedback: (FeedbackKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalSmanXPColors.current
    val clipboard = LocalClipboardManager.current

    var subTab by remember { mutableStateOf("matrix") }
    var matSize by remember { mutableIntStateOf(2) }
    var matOp by remember { mutableStateOf(MatOp.MUL) }
    var matA by remember { mutableStateOf(listOf("2", "1", "1", "3", "0", "0", "0", "0", "1")) }
    var matB by remember { mutableStateOf(listOf("1", "0", "2", "1", "0", "0", "0", "0", "1")) }

    var vecDim by remember { mutableIntStateOf(2) }
    var vecA by remember { mutableStateOf(listOf("3", "2", "0")) }
    var vecB by remember { mutableStateOf(listOf("1", "4", "0")) }

    fun readMatrix(list: List<String>, sz: Int): Array<DoubleArray> =
        Array(sz) { r -> DoubleArray(sz) { col -> list.getOrNull(r * sz + col)?.toDoubleOrNull() ?: 0.0 } }

    val matResult: MatResult = remember(matA, matB, matSize, matOp) {
        val a = readMatrix(matA, matSize)
        val b = readMatrix(matB, matSize)
        when (matOp) {
            MatOp.ADD -> MatResult.Matrix("A + B", MathSolvers.matAdd(a, b))
            MatOp.SUB -> MatResult.Matrix("A − B", MathSolvers.matSub(a, b))
            MatOp.MUL -> MatResult.Matrix("A × B", MathSolvers.matMul(a, b))
            MatOp.TRANS_A -> MatResult.Matrix("Aᵀ", MathSolvers.matTranspose(a))
            MatOp.DET_A -> MatResult.Scalar("Determinant of A", MathSolvers.matDet(a))
            MatOp.INV_A -> {
                val inv = MathSolvers.matInv(a)
                if (inv == null) MatResult.Error("Matrix A is singular (det = 0)")
                else MatResult.Matrix("A⁻¹ (Inverse)", inv)
            }
        }
    }

    val vecRes = remember(vecA, vecB, vecDim, degreeMode) {
        val a = DoubleArray(vecDim) { i -> vecA.getOrNull(i)?.toDoubleOrNull() ?: 0.0 }
        val b = DoubleArray(vecDim) { i -> vecB.getOrNull(i)?.toDoubleOrNull() ?: 0.0 }
        MathSolvers.computeVector(a, b, degreeMode)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Segmented Matrix / Vector switcher
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(c.surfaceCard)
                .border(1.dp, c.border, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("matrix" to "Matrix Lab", "vector" to "Vector Lab").forEach { (id, label) ->
                val active = subTab == id
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) c.primary else Color.Transparent)
                        .clickable {
                            onFeedback(FeedbackKind.TAP)
                            subTab = id
                        }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (active) c.onPrimary else c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (subTab == "matrix") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Size:", color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                listOf(2, 3).forEach { sz ->
                    val active = matSize == sz
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) c.primarySoft else c.surfaceCard)
                            .border(1.dp, if (active) c.primary.copy(alpha = 0.5f) else c.border, RoundedCornerShape(8.dp))
                            .clickable {
                                onFeedback(FeedbackKind.TAP)
                                matSize = sz
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${sz}×${sz}", color = if (active) c.primary else c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Matrix A & B Editors
            MatrixInputGrid("Matrix A", matSize, matA) { idx, v ->
                matA = matA.toMutableList().also { it[idx] = v }
            }
            MatrixInputGrid("Matrix B", matSize, matB) { idx, v ->
                matB = matB.toMutableList().also { it[idx] = v }
            }

            // Operation selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MatOp.entries.forEach { opItem ->
                    val active = matOp == opItem
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) c.primary else c.surfaceCard)
                            .border(1.dp, if (active) c.primary else c.border, RoundedCornerShape(10.dp))
                            .clickable {
                                onFeedback(FeedbackKind.TAP)
                                matOp = opItem
                            }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(opItem.label, color = if (active) c.onPrimary else c.textSecondary, fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Matrix Result Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surfaceCard)
                    .border(1.dp, c.border, RoundedCornerShape(16.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (val r = matResult) {
                    is MatResult.Error -> Text(r.msg, color = c.danger, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    is MatResult.Scalar -> {
                        Text(r.label, color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "det(A) = ${MathFormat.fmtNum(r.value, 8)}",
                            color = c.success,
                            fontFamily = JetBrainsMono,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Copy Result",
                            color = c.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    clipboard.setText(AnnotatedString(MathFormat.fmtNum(r.value, 8)))
                                    onToast("Copied determinant")
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    is MatResult.Matrix -> {
                        Text(r.label, color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        MatrixBracketView(r.data)
                        val plain = r.data.joinToString("\n") { row ->
                            row.joinToString("\t") { MathFormat.fmtNum(it, 5) }
                        }
                        Text(
                            "Copy Result",
                            color = c.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    clipboard.setText(AnnotatedString(plain))
                                    onToast("Copied matrix result")
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        } else {
            // Vector Lab
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Dimension:", color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                listOf(2, 3).forEach { d ->
                    val active = vecDim == d
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) c.primarySoft else c.surfaceCard)
                            .border(1.dp, if (active) c.primary.copy(alpha = 0.5f) else c.border, RoundedCornerShape(8.dp))
                            .clickable {
                                onFeedback(FeedbackKind.TAP)
                                vecDim = d
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${d}D", color = if (active) c.primary else c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surfaceCard)
                    .border(1.dp, c.border, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VectorRowInput("Vector A", c.primary, vecDim, vecA) { i, v ->
                    vecA = vecA.toMutableList().also { it[i] = v }
                }
                VectorRowInput("Vector B", c.accent, vecDim, vecB) { i, v ->
                    vecB = vecB.toMutableList().also { it[i] = v }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox("Dot Product (A · B)", MathFormat.fmtNum(vecRes.dot, 6), Modifier.weight(1f))
                StatBox(
                    "Angle ∠(A, B)",
                    if (vecRes.angle.isFinite()) "${MathFormat.fmtNum(vecRes.angle, 5)}${if (degreeMode) "°" else " rad"}" else "—",
                    Modifier.weight(1f),
                    valueColor = c.accent
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox(
                    "Magnitudes",
                    "|A|=${MathFormat.fmtNum(vecRes.magA, 4)} · |B|=${MathFormat.fmtNum(vecRes.magB, 4)}",
                    Modifier.weight(1f)
                )
                StatBox(
                    "Cross (A × B)",
                    "${MathFormat.fmtNum(vecRes.cross[0], 3)}i + ${MathFormat.fmtNum(vecRes.cross[1], 3)}j + ${MathFormat.fmtNum(vecRes.cross[2], 3)}k",
                    Modifier.weight(1f),
                    valueColor = c.success
                )
            }

            // 2D Vector Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.graphBg)
                    .border(1.dp, c.borderStrong, RoundedCornerShape(16.dp))
            ) {
                val aColor = c.primary
                val bColor = c.accent
                val sColor = c.success
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    drawRect(c.graphBg)

                    val ax = vecRes.a.getOrElse(0) { 0.0 }
                    val ay = vecRes.a.getOrElse(1) { 0.0 }
                    val bx = vecRes.b.getOrElse(0) { 0.0 }
                    val by = vecRes.b.getOrElse(1) { 0.0 }
                    val maxCoord = listOf(
                        5.0, abs(ax), abs(ay), abs(bx), abs(by), abs(ax + bx), abs(ay + by)
                    ).max() * 1.25
                    val scale = min(w, h) / (2f * maxCoord.toFloat())
                    val cx = w / 2f
                    val cy = h / 2f
                    fun sx(x: Double) = cx + x.toFloat() * scale
                    fun sy(y: Double) = cy - y.toFloat() * scale

                    for (i in 1 until 8) {
                        val gx = w * i / 8f
                        val gy = h * i / 8f
                        drawLine(c.graphGrid, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1.5f)
                        drawLine(c.graphGrid, Offset(0f, gy), Offset(w, gy), strokeWidth = 1.5f)
                    }
                    drawLine(c.graphAxis, Offset(0f, cy), Offset(w, cy), strokeWidth = 2.5f)
                    drawLine(c.graphAxis, Offset(cx, 0f), Offset(cx, h), strokeWidth = 2.5f)

                    fun drawArrow(x: Double, y: Double, color: Color, label: String, dashed: Boolean = false) {
                        val tx = sx(x)
                        val ty = sy(y)
                        drawLine(
                            color = color,
                            start = Offset(cx, cy),
                            end = Offset(tx, ty),
                            strokeWidth = 5f,
                            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(12f, 8f)) else null
                        )
                        val ang = atan2((ty - cy).toDouble(), (tx - cx).toDouble())
                        val head = Path().apply {
                            moveTo(tx, ty)
                            lineTo(tx - 20f * cos(ang - 0.35).toFloat(), ty - 20f * sin(ang - 0.35).toFloat())
                            lineTo(tx - 20f * cos(ang + 0.35).toFloat(), ty - 20f * sin(ang + 0.35).toFloat())
                            close()
                        }
                        drawPath(head, color)
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            textSize = 28f
                            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                            this.color = color.toArgb()
                        }
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawText(label, tx + 14f, ty - 10f, p)
                        }
                    }

                    drawArrow(ax + bx, ay + by, sColor, "A+B", dashed = true)
                    drawArrow(ax, ay, aColor, "A")
                    drawArrow(bx, by, bColor, "B")
                }
            }
        }
    }
}

@Composable
private fun MatrixInputGrid(
    title: String,
    size: Int,
    data: List<String>,
    onChange: (idx: Int, value: String) -> Unit
) {
    val c = LocalSmanXPColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.surfaceCard)
            .border(1.dp, c.border, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, color = c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        for (r in 0 until size) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (col in 0 until size) {
                    val idx = r * size + col
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(c.surface)
                            .border(1.dp, c.borderStrong, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicTextField(
                            value = data.getOrElse(idx) { "0" },
                            onValueChange = { onChange(idx, it) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = TextStyle(
                                color = c.text,
                                fontFamily = JetBrainsMono,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            ),
                            cursorBrush = SolidColor(c.primary),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MatrixBracketView(m: Array<DoubleArray>) {
    val c = LocalSmanXPColors.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.displayBg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.width(3.dp).height((m.size * 30).dp).background(c.textSecondary))
        Column(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            m.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { v ->
                        Text(
                            text = MathFormat.fmtNum(v, 5),
                            color = c.success,
                            fontFamily = JetBrainsMono,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.widthIn(min = 36.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
        Box(modifier = Modifier.width(3.dp).height((m.size * 30).dp).background(c.textSecondary))
    }
}

@Composable
private fun VectorRowInput(
    title: String,
    color: Color,
    dim: Int,
    data: List<String>,
    onChange: (Int, String) -> Unit
) {
    val c = LocalSmanXPColors.current
    val axes = listOf("i", "j", "k")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0 until dim) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surface)
                        .border(1.dp, c.borderStrong, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(axes[i], color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    BasicTextField(
                        value = data.getOrElse(i) { "0" },
                        onValueChange = { onChange(i, it) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = TextStyle(
                            color = c.text,
                            fontFamily = JetBrainsMono,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End
                        ),
                        cursorBrush = SolidColor(c.primary),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
