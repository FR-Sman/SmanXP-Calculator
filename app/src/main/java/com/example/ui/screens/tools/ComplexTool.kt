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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FeedbackKind
import com.example.math.Complex
import com.example.math.MathFormat
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private enum class ComplexOp(val label: String) {
    ADD("z₁ + z₂"),
    SUB("z₁ − z₂"),
    MUL("z₁ × z₂"),
    DIV("z₁ ÷ z₂"),
    CONJ1("conj(z₁)"),
    SQRT1("√z₁")
}

@Composable
fun ComplexToolScreen(
    degreeMode: Boolean,
    onSendToHistory: (resultText: String, label: String) -> Unit,
    onFeedback: (FeedbackKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalSmanXPColors.current
    var z1Re by remember { mutableStateOf("3") }
    var z1Im by remember { mutableStateOf("4") }
    var z2Re by remember { mutableStateOf("1") }
    var z2Im by remember { mutableStateOf("-2") }
    var op by remember { mutableStateOf(ComplexOp.ADD) }

    val z1 = remember(z1Re, z1Im) { Complex(z1Re.toDoubleOrNull() ?: 0.0, z1Im.toDoubleOrNull() ?: 0.0) }
    val z2 = remember(z2Re, z2Im) { Complex(z2Re.toDoubleOrNull() ?: 0.0, z2Im.toDoubleOrNull() ?: 0.0) }

    val res: Complex? = remember(z1, z2, op) {
        when (op) {
            ComplexOp.ADD -> z1 + z2
            ComplexOp.SUB -> z1 - z2
            ComplexOp.MUL -> z1 * z2
            ComplexOp.DIV -> if (z2.re * z2.re + z2.im * z2.im > 1e-15) z1 / z2 else null
            ComplexOp.CONJ1 -> z1.conj()
            ComplexOp.SQRT1 -> z1.sqrtC()
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Inputs card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surfaceCard)
                .border(1.dp, c.border, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("z₁ = a₁ + b₁i", color = c.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolNumberField("Real (a₁)", z1Re, { z1Re = it }, Modifier.weight(1f))
                ToolNumberField("Imag (b₁)", z1Im, { z1Im = it }, Modifier.weight(1f))
            }

            Text("z₂ = a₂ + b₂i", color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolNumberField("Real (a₂)", z2Re, { z2Re = it }, Modifier.weight(1f))
                ToolNumberField("Imag (b₂)", z2Im, { z2Im = it }, Modifier.weight(1f))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ComplexOp.entries.forEach { item ->
                    val active = op == item
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) c.primary else c.surface)
                            .border(1.dp, if (active) c.primary else c.border, RoundedCornerShape(10.dp))
                            .clickable {
                                onFeedback(FeedbackKind.TAP)
                                op = item
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            item.label,
                            color = if (active) c.onPrimary else c.textSecondary,
                            fontFamily = JetBrainsMono,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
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
            if (res != null && res.isFinite) {
                Text(op.label, color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = res.formatRect(7),
                    color = c.success,
                    fontFamily = JetBrainsMono,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("Polar Form", res.formatPolar(degreeMode), Modifier.weight(1f))
                    StatBox("Modulus |z|", MathFormat.fmtNum(res.absValue, 7), Modifier.weight(1f))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.primary)
                        .clickable {
                            onFeedback(FeedbackKind.EQ)
                            onSendToHistory(res.formatRect(7), op.label)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Save to History", color = c.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Text("Cannot divide by zero", color = c.danger, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }

        // Argand Plane Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(c.graphBg)
                .border(1.dp, c.borderStrong, RoundedCornerShape(16.dp))
        ) {
            val z1Color = c.primary
            val z2Color = c.accent
            val resColor = c.success
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(color = c.graphBg)

                val maxV = listOf(
                    5.0, abs(z1.re), abs(z1.im), abs(z2.re), abs(z2.im),
                    res?.let { max(abs(it.re), abs(it.im)) } ?: 0.0
                ).max() * 1.25
                val scale = min(w, h) / (2f * maxV.toFloat())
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

                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 28f
                    typeface = Typeface.MONOSPACE
                    color = c.graphText.toArgb()
                }
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText("Re", w - 50f, cy - 12f, labelPaint)
                    canvas.nativeCanvas.drawText("Im", cx + 12f, 34f, labelPaint)
                }

                fun drawVec(z: Complex, color: Color, label: String) {
                    val tx = sx(z.re)
                    val ty = sy(z.im)
                    drawLine(color, Offset(cx, cy), Offset(tx, ty), strokeWidth = 5f)
                    drawCircle(color, radius = 9f, center = Offset(tx, ty))
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = 30f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        this.color = color.toArgb()
                    }
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawText(label, tx + 14f, ty - 10f, p)
                    }
                }

                drawVec(z1, z1Color, "z₁")
                drawVec(z2, z2Color, "z₂")
                if (res != null && res.isFinite) drawVec(res, resColor, "res")
            }
        }
    }
}

@Composable
internal fun ToolNumberField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalSmanXPColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = c.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(c.surface)
                .border(1.dp, c.borderStrong, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = TextStyle(color = c.text, fontFamily = JetBrainsMono, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                cursorBrush = SolidColor(c.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun StatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = LocalSmanXPColors.current.text
) {
    val c = LocalSmanXPColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = c.textMuted, fontSize = 11.sp)
        Text(value, color = valueColor, fontFamily = JetBrainsMono, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
