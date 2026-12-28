package com.example.ui.screens.tools

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.FeedbackKind
import com.example.math.EvalContext
import com.example.math.MathEngine
import com.example.math.MathFormat
import com.example.math.MathSolvers
import com.example.ui.components.PrettyMathText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil

private data class GraphSeries(
    val id: String,
    val expr: String,
    val color: Color,
    val visible: Boolean
)

private data class GraphView(
    val cx: Double = 0.0,
    val cy: Double = 0.0,
    val xSpan: Double = 12.0,
    val ySpan: Double = 10.0
)

private data class TracePoint(
    val x: Double,
    val vals: List<Pair<Color, Double>>
)

@Composable
fun GraphToolScreen(
    initialExpr: String,
    values: Map<String, Double>,
    answer: Double,
    settings: AppSettings,
    onUseActiveFormula: () -> String,
    onFeedback: (FeedbackKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalSmanXPColors.current
    val palette = remember(c) {
        listOf(c.primary, c.accent, c.success, c.violet, c.danger)
    }

    var series by remember {
        mutableStateOf(
            listOf(
                GraphSeries(
                    id = "s1",
                    expr = if (initialExpr.contains("x", ignoreCase = true)) initialExpr else "x^2 - 4",
                    color = palette[0],
                    visible = true
                ),
                GraphSeries(id = "s2", expr = "2*sin(x)", color = palette[1], visible = false)
            )
        )
    }
    var view by remember { mutableStateOf(GraphView()) }
    var trace by remember { mutableStateOf<TracePoint?>(null) }

    LaunchedEffect(initialExpr) {
        if (initialExpr.isNotBlank() && series.firstOrNull()?.expr != initialExpr) {
            series = series.toMutableList().also { list ->
                if (list.isNotEmpty()) list[0] = list[0].copy(expr = initialExpr, visible = true)
            }
        }
    }

    val evalCtx = remember(values, answer, settings.degreeMode, settings.effectiveGravity) {
        EvalContext(values, answer, settings.degreeMode, settings.effectiveGravity)
    }

    val compiledSeries = remember(series, evalCtx) {
        series.map { s ->
            val vName = if (s.expr.contains('X') && !s.expr.contains('x')) "X" else "x"
            val fn = if (s.visible && s.expr.isNotBlank()) {
                MathEngine.compileForGraph(s.expr, vName, evalCtx)
            } else null
            s to fn
        }
    }

    val analysis = remember(compiledSeries, view.cx, view.xSpan) {
        val first = compiledSeries.firstOrNull { it.second != null } ?: return@remember null
        val fn = first.second!!
        val xMin = view.cx - view.xSpan / 2.0
        val xMax = view.cx + view.xSpan / 2.0
        val yInt = fn(0.0)
        val roots = mutableListOf<Double>()
        val steps = 300
        var prevX = xMin
        var prevY = fn(xMin)
        for (i in 1..steps) {
            val x = xMin + (xMax - xMin) * i / steps
            val y = fn(x)
            if (prevY.isFinite() && y.isFinite()) {
                if (abs(y) < 1e-6) {
                    if (roots.none { abs(it - x) < view.xSpan * 0.02 }) roots.add(x)
                } else if (prevY * y < 0.0) {
                    var lo = prevX; var hi = x; var flo = prevY
                    repeat(24) {
                        val m = (lo + hi) * 0.5
                        val fm = fn(m)
                        if (!fm.isFinite()) return@repeat
                        if (flo * fm < 0.0) hi = m else { lo = m; flo = fm }
                    }
                    val r = (lo + hi) * 0.5
                    if (roots.none { abs(it - r) < view.xSpan * 0.02 }) roots.add(r)
                }
            }
            prevX = x
            prevY = y
        }
        Triple(first.first.expr, yInt.takeIf { it.isFinite() }, roots.take(6))
    }

    fun zoom(factor: Double) {
        onFeedback(FeedbackKind.TAP)
        view = view.copy(
            xSpan = (view.xSpan * factor).coerceIn(0.2, 2000.0),
            ySpan = (view.ySpan * factor).coerceIn(0.2, 2000.0)
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Functions card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surfaceCard)
                .border(1.dp, c.border, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Functions", color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Use Calc",
                        color = c.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val active = onUseActiveFormula()
                                if (active.isNotBlank()) {
                                    series = series.toMutableList().also {
                                        if (it.isNotEmpty()) it[0] = it[0].copy(expr = active, visible = true)
                                    }
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                    Row(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.surfaceElevated)
                            .clickable {
                                onFeedback(FeedbackKind.TAP)
                                val color = palette[series.size % palette.size]
                                series = series + GraphSeries("s_${System.currentTimeMillis()}", "", color, true)
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add function", tint = c.text, modifier = Modifier.size(14.dp))
                        Text("Add", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            series.forEachIndexed { idx, s ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(c.surface)
                            .border(1.dp, c.border, RoundedCornerShape(9.dp))
                            .clickable {
                                onFeedback(FeedbackKind.TAP)
                                series = series.map { if (it.id == s.id) it.copy(visible = !it.visible) else it }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (s.visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                            contentDescription = if (s.visible) "Hide curve" else "Show curve",
                            tint = if (s.visible) s.color else c.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(c.surface)
                            .border(1.dp, c.borderStrong, RoundedCornerShape(9.dp))
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("f${idx + 1}=", color = s.color, fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (s.expr.isEmpty()) Text("e.g. x^2 - 4", color = c.textMuted, fontSize = 12.sp)
                            BasicTextField(
                                value = s.expr,
                                onValueChange = { next ->
                                    series = series.map { if (it.id == s.id) it.copy(expr = next, visible = true) else it }
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = c.text, fontFamily = JetBrainsMono, fontSize = 13.sp),
                                cursorBrush = SolidColor(c.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (series.size > 1) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable {
                                    onFeedback(FeedbackKind.DEL)
                                    series = series.filter { it.id != s.id }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove", tint = c.textMuted, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }

            // Range presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val presets = listOf(
                    "−6..6" to GraphView(0.0, 0.0, 12.0, 10.0),
                    "−20..20" to GraphView(0.0, 0.0, 40.0, 32.0),
                    "Trig" to GraphView(0.0, 0.0, if (settings.degreeMode) 720.0 else PI * 4.0, 4.0),
                    "0..50" to GraphView(25.0, 10.0, 50.0, 30.0)
                )
                presets.forEach { (label, preset) ->
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.surface)
                            .border(1.dp, c.border, RoundedCornerShape(8.dp))
                            .clickable {
                                onFeedback(FeedbackKind.TAP)
                                view = preset
                            }
                            .padding(horizontal = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Interactive Graph Stage
        val currentView by rememberUpdatedState(view)
        val currentSeries by rememberUpdatedState(compiledSeries)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(c.graphBg)
                .border(1.dp, c.borderStrong, RoundedCornerShape(16.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("graph_canvas")
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val v = currentView
                                val dx = (dragAmount.x / size.width.toFloat()) * v.xSpan
                                val dy = (dragAmount.y / size.height.toFloat()) * v.ySpan
                                view = v.copy(cx = v.cx - dx, cy = v.cy + dy)
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val v = currentView
                            val relX = offset.x / size.width.toFloat()
                            val mathX = v.cx - v.xSpan / 2.0 + relX * v.xSpan
                            val vals = currentSeries.mapNotNull { (s, fn) ->
                                fn?.let { s.color to it(mathX) }
                            }
                            trace = TracePoint(mathX, vals)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                drawRect(c.graphBg)

                val xMin = view.cx - view.xSpan / 2.0
                val xMax = view.cx + view.xSpan / 2.0
                val yMin = view.cy - view.ySpan / 2.0
                val yMax = view.cy + view.ySpan / 2.0

                fun sx(x: Double) = (((x - xMin) / (xMax - xMin)) * w).toFloat()
                fun sy(y: Double) = (h - ((y - yMin) / (yMax - yMin)) * h).toFloat()

                val xStep = MathSolvers.niceStep(xMax - xMin)
                val yStep = MathSolvers.niceStep(yMax - yMin)

                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 24f
                    typeface = Typeface.MONOSPACE
                    color = c.graphText.toArgb()
                }

                // Grid lines + ticks
                var gx = ceil(xMin / xStep) * xStep
                var guard = 0
                while (gx <= xMax && guard < 40) {
                    val px = sx(gx)
                    drawLine(c.graphGrid, Offset(px, 0f), Offset(px, h), strokeWidth = 1.5f)
                    if (abs(gx) > xStep * 0.01) {
                        val ly = if (yMin <= 0 && yMax >= 0) sy(0.0).coerceIn(28f, h - 10f) + 22f else h - 10f
                        textPaint.textAlign = Paint.Align.CENTER
                        drawIntoCanvas { it.nativeCanvas.drawText(MathFormat.fmtNum(gx, 4), px, ly.coerceAtMost(h - 8f), textPaint) }
                    }
                    gx += xStep
                    guard++
                }

                var gy = ceil(yMin / yStep) * yStep
                guard = 0
                while (gy <= yMax && guard < 40) {
                    val py = sy(gy)
                    drawLine(c.graphGrid, Offset(0f, py), Offset(w, py), strokeWidth = 1.5f)
                    if (abs(gy) > yStep * 0.01) {
                        val lx = if (xMin <= 0 && xMax >= 0) sx(0.0).coerceIn(10f, w - 70f) + 10f else 10f
                        textPaint.textAlign = Paint.Align.LEFT
                        drawIntoCanvas { it.nativeCanvas.drawText(MathFormat.fmtNum(gy, 4), lx, (py - 6f).coerceAtLeast(24f), textPaint) }
                    }
                    gy += yStep
                    guard++
                }

                // Principal axes
                if (yMin <= 0 && yMax >= 0) {
                    val y0 = sy(0.0)
                    drawLine(c.graphAxis, Offset(0f, y0), Offset(w, y0), strokeWidth = 2.5f)
                }
                if (xMin <= 0 && xMax >= 0) {
                    val x0 = sx(0.0)
                    drawLine(c.graphAxis, Offset(x0, 0f), Offset(x0, h), strokeWidth = 2.5f)
                }

                // Plot curves
                val samples = 420
                compiledSeries.forEach { (s, fn) ->
                    if (fn == null) return@forEach
                    val path = Path()
                    var started = false
                    var prevPy = 0f
                    for (i in 0..samples) {
                        val x = xMin + (xMax - xMin) * i / samples
                        val y = fn(x)
                        if (!y.isFinite() || abs(y - view.cy) > view.ySpan * 8.0) {
                            started = false
                            continue
                        }
                        val px = sx(x)
                        val py = sy(y)
                        if (!started || abs(py - prevPy) > h * 0.85f) {
                            path.moveTo(px, py)
                            started = true
                        } else {
                            path.lineTo(px, py)
                        }
                        prevPy = py
                    }
                    drawPath(path, color = s.color, style = Stroke(width = 5f))
                }

                // Root markers
                if (analysis != null && analysis.third.isNotEmpty() && yMin <= 0 && yMax >= 0) {
                    val y0 = sy(0.0)
                    analysis.third.forEach { r ->
                        val px = sx(r)
                        drawCircle(c.graphBg, radius = 9f, center = Offset(px, y0))
                        drawCircle(c.success, radius = 9f, center = Offset(px, y0), style = Stroke(width = 4.5f))
                    }
                }

                // Tap tracer crosshair
                trace?.let { tp ->
                    val px = sx(tp.x)
                    drawLine(
                        color = c.graphAxis,
                        start = Offset(px, 0f),
                        end = Offset(px, h),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                    )
                    tp.vals.forEach { (col, yVal) ->
                        if (yVal.isFinite()) {
                            val py = sy(yVal)
                            if (py in -20f..(h + 20f)) {
                                drawCircle(col, radius = 10f, center = Offset(px, py))
                                drawCircle(c.graphBg, radius = 10f, center = Offset(px, py), style = Stroke(width = 3f))
                            }
                        }
                    }
                }
            }

            // Floating zoom controls
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surface.copy(alpha = 0.92f))
                    .border(1.dp, c.borderStrong, RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).clickable { zoom(0.75) },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Add, contentDescription = "Zoom in", tint = c.text, modifier = Modifier.size(18.dp)) }
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).clickable { zoom(1.33) },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Remove, contentDescription = "Zoom out", tint = c.text, modifier = Modifier.size(18.dp)) }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onFeedback(FeedbackKind.TAP)
                            view = GraphView()
                            trace = null
                        },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Refresh, contentDescription = "Reset view", tint = c.text, modifier = Modifier.size(18.dp)) }
            }

            // Live Coordinate HUD
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.surface.copy(alpha = 0.92f))
                    .border(1.dp, c.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tp = trace
                if (tp != null) {
                    Text("x = ${MathFormat.fmtNum(tp.x, 4)}", color = c.text, fontFamily = JetBrainsMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    tp.vals.forEach { (col, yv) ->
                        Text(
                            "y = ${if (yv.isFinite()) MathFormat.fmtNum(yv, 4) else "—"}",
                            color = col,
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp
                        )
                    }
                } else {
                    Text("Drag to pan · Tap to trace", color = c.textSecondary, fontFamily = JetBrainsMono, fontSize = 11.sp)
                }
            }
        }

        // Analysis card
        analysis?.let { (exprLabel, yInt, roots) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surfaceCard)
                    .border(1.dp, c.border, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Curve Analysis ·", color = c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    PrettyMathText(expr = exprLabel, fontSize = 12.sp, color = c.text)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox(
                        "y-intercept",
                        if (yInt != null) "(0, ${MathFormat.fmtNum(yInt, 5)})" else "None",
                        Modifier.weight(1f)
                    )
                    StatBox(
                        "Roots in view",
                        if (roots.isNotEmpty()) roots.joinToString(", ") { MathFormat.fmtNum(it, 4) } else "None",
                        Modifier.weight(1f),
                        valueColor = c.success
                    )
                }
            }
        }
    }
}
