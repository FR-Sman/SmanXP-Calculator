package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalTextInputService
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.example.data.FeedbackKind
import com.example.math.MathFormat
import com.example.ui.components.PrettyMathText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors
import com.example.ui.theme.PlusJakartaSans
import com.example.viewmodel.CalculatorViewModel
import com.example.viewmodel.LiveEvalState
import com.example.viewmodel.MainUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val QUICK_VARS = listOf("θ", "α", "g", "π", "e", "i", "u", "v", "t", "a", "h", "m", "r", "x", "y", "Ans")

private data class SciKey(val lbl: String, val sub: String, val ins: String, val sh: String, val al: String)

private val SCI_ROW = listOf(
    SciKey("sin", "sin⁻¹", "sin(", "asin(", "A"),
    SciKey("cos", "cos⁻¹", "cos(", "acos(", "B"),
    SciKey("tan", "tan⁻¹", "tan(", "atan(", "C"),
    SciKey("log", "10ˣ", "log(", "10^(", "D"),
    SciKey("ln", "eˣ", "ln(", "exp(", "E"),
    SciKey("√", "x²", "sqrt(", "^2", "F")
)

@Composable
fun CalculatorScreen(
    ui: MainUiState,
    vm: CalculatorViewModel,
    modifier: Modifier = Modifier
) {
    val c = LocalSmanXPColors.current
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(c.surface)
            .verticalScroll(rememberScrollState())
    ) {
        // LCD Display Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true)
                .heightIn(min = 160.dp)
                .background(c.displayBg)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Mode Badges & Plot / Copy actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (ui.shiftMode) ModeBadge("SHIFT", c.warning)
                    if (ui.alphaMode) ModeBadge("ALPHA", c.violet)
                    if (ui.calcSession != null) {
                        ModeBadge(if (ui.calcSession.mode == "solve") "SOLVE" else "CALC", c.primary)
                    }
                    if (ui.solvePicker != null) ModeBadge("SOLVE", c.success)
                    if (ui.tableOpen) ModeBadge("TABLE", c.accent)

                    val sdLabel = when (ui.sdMode) {
                        1 -> if (ui.liveEval is LiveEvalState.ComplexOk) "POLAR" else "EXACT"
                        2 -> "SCI"
                        else -> "DEC"
                    }
                    Text(
                        text = buildString {
                            append(if (ui.settings.degreeMode) "DEG" else "RAD")
                            append(" · ")
                            append(sdLabel)
                            if (ui.settings.fixedDecimals) append(" · FIX ${ui.settings.decimalPlaces}")
                        },
                        color = c.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (ui.expr.isNotBlank()) {
                        SmallDisplayAction(
                            icon = { Icon(Icons.Outlined.ShowChart, contentDescription = "Plot expression", tint = c.textSecondary, modifier = Modifier.size(16.dp)) },
                            label = "Plot",
                            onClick = { vm.openGraphWithExpr(ui.expr) },
                            tag = "calc_plot_btn"
                        )
                    }
                    SmallDisplayAction(
                        icon = { Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy answer", tint = c.textSecondary, modifier = Modifier.size(15.dp)) },
                        label = "Copy",
                        onClick = {
                            vm.triggerFeedback(FeedbackKind.TAP)
                            val txt = ui.activeResultText
                            if (txt.isNotBlank() && txt != "—") {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("SmanXP Result", txt))
                                vm.showToast("Copied $txt")
                            }
                        },
                        tag = "calc_copy_btn"
                    )
                }
            }

            // Natural Expression Line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 28.dp)
                    .horizontalScroll(rememberScrollState()),
                contentAlignment = Alignment.CenterEnd
            ) {
                val exprDisplay = ui.overrideDisplay?.exprLabel ?: ui.expr
                if (exprDisplay.isNotBlank()) {
                    PrettyMathText(
                        expr = exprDisplay,
                        color = c.textSecondary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                } else {
                    Text(
                        text = "Ready",
                        color = c.textMuted,
                        fontSize = 13.sp,
                        fontFamily = PlusJakartaSans
                    )
                }
            }

            // Inline CALC / SOLVE Prompt
            ui.calcSession?.let { sess ->
                val isTarget = sess.mode == "solve" && !sess.isEquation && sess.index == sess.vars.size
                val promptLabel = if (isTarget) "Target =" else "${MathFormat.formatVar(sess.vars.getOrNull(sess.index).orEmpty())} ="
                val totalSteps = if (sess.mode == "solve" && !sess.isEquation) sess.vars.size + 1 else sess.vars.size

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .border(width = 0.dp, color = Color.Transparent),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = promptLabel,
                        color = c.primary,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    val inputService = if (ui.settings.keypadOnly) null else LocalTextInputService.current
                    CompositionLocalProvider(LocalTextInputService provides inputService) {
                        BasicTextField(
                            value = ui.promptField,
                            onValueChange = vm::onPromptChanged,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = c.text,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                textAlign = TextAlign.End
                            ),
                            cursorBrush = SolidColor(c.primary),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { vm.stepCalcForward() }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_prompt_input"),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterEnd) {
                                    if (ui.promptField.text.isEmpty()) {
                                        Text("0", color = c.textMuted, fontFamily = JetBrainsMono, fontSize = 22.sp)
                                    }
                                    inner()
                                }
                            }
                        )
                    }
                    Text(
                        text = "${sess.index + 1}/$totalSteps",
                        color = c.textMuted,
                        fontFamily = JetBrainsMono,
                        fontSize = 12.sp
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { vm.exitSubModes() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel prompt", tint = c.textMuted, modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(color = c.primary, thickness = 2.dp)
            }

            // Inline SOLVE variable picker
            ui.solvePicker?.let { sp ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Solve for:", color = c.success, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    sp.vars.forEach { v ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.successSoft)
                                .clickable { vm.pickSolveVar(v) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = MathFormat.formatVar(v),
                                color = c.success,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                    Text(
                        text = "Cancel",
                        color = c.textMuted,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { vm.exitSubModes() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }

            // Inline TABLE View
            if (ui.tableOpen) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TableMiniInput(ui.tableVar, { vm.updateTableConfig(v = it) }, Modifier.width(42.dp))
                        TableMiniInput(ui.tableStart, { vm.updateTableConfig(start = it) }, Modifier.weight(1f))
                        TableMiniInput(ui.tableEnd, { vm.updateTableConfig(end = it) }, Modifier.weight(1f))
                        TableMiniInput(ui.tableStep, { vm.updateTableConfig(step = it) }, Modifier.weight(0.9f))
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.primary)
                                .clickable { vm.generateTable() }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Go", color = c.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { vm.exitSubModes() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close table", tint = c.textMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surfaceCard)
                            .border(1.dp, c.border, RoundedCornerShape(10.dp))
                    ) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(c.surfaceElevated)
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(ui.tableVar, color = c.textSecondary, fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("f(${ui.tableVar})", color = c.textSecondary, fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        items(ui.tableRows) { row ->
                            HorizontalDivider(color = c.border, thickness = 0.5.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(MathFormat.fmtNum(row.x, 6), color = c.textSecondary, fontFamily = JetBrainsMono, fontSize = 12.sp)
                                Text(row.y, color = c.text, fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Step-by-Step Viewer inside LCD when enabled
            val showSteps = ui.settings.stepsEnabled && ui.stepsList.isNotEmpty() && ui.calcSession == null && ui.solvePicker == null && !ui.tableOpen
            if (showSteps) {
                val curStep = ui.stepsList[ui.stepIdx.coerceIn(0, ui.stepsList.lastIndex)]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Step ${ui.stepIdx + 1}/${ui.stepsList.size} · ${curStep.label}",
                            color = c.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (curStep.isWarn) {
                            Text(curStep.expr, color = c.warning, fontFamily = JetBrainsMono, fontSize = 13.sp)
                        } else {
                            PrettyMathText(expr = curStep.raw ?: curStep.expr, fontSize = 13.sp, color = c.text)
                        }
                    }
                    Column {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = ui.stepIdx > 0) { vm.stepPrev() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Previous step", tint = if (ui.stepIdx > 0) c.text else c.textMuted.copy(alpha = 0.3f), modifier = Modifier.size(18.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = ui.stepIdx < ui.stepsList.lastIndex) { vm.stepNext() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Next step", tint = if (ui.stepIdx < ui.stepsList.lastIndex) c.text else c.textMuted.copy(alpha = 0.3f), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Big Real-Time Main Result
            if (!ui.tableOpen && ui.calcSession == null) {
                val resColor = when {
                    ui.liveEval is LiveEvalState.Undefined || ui.overrideDisplay?.text == "Undefined" -> c.danger
                    ui.liveEval is LiveEvalState.MissingVars || ui.liveEval is LiveEvalState.Equation -> c.primary
                    else -> c.text
                }
                val resSize = when {
                    ui.liveEval is LiveEvalState.Undefined || ui.overrideDisplay?.text == "Undefined" -> 28.sp
                    ui.liveEval is LiveEvalState.MissingVars || ui.liveEval is LiveEvalState.Equation -> 24.sp
                    ui.activeResultText.length > 14 -> 26.sp
                    else -> 36.sp
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .clickable {
                            if ((ui.liveEval is LiveEvalState.RealOk) || ui.committedNumeric != null || ui.liveEval is LiveEvalState.ComplexOk) {
                                vm.toggleSD()
                            }
                        }
                        .testTag("calc_result_display"),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Text(
                        text = ui.activeResultText,
                        color = resColor,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = resSize,
                        maxLines = 1
                    )
                }
            }

            // Bottom Quiet Status Line
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ui.activeStatusText,
                    color = c.textMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (ui.liveEval !is LiveEvalState.RealOk && ui.committedNumeric != null && ui.overrideDisplay == null && ui.expr.isNotBlank()) {
                    Text(
                        text = "Ans = ${MathFormat.fmtNum(ui.answer, 6)}",
                        color = c.textSecondary,
                        fontFamily = JetBrainsMono,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = c.border, thickness = 1.dp)

        // Expression Editor Row: Input + Cursor Arrows + Keyboard Toggle + Save
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val exprInputService = if (ui.settings.keypadOnly) null else LocalTextInputService.current
            CompositionLocalProvider(LocalTextInputService provides exprInputService) {
                BasicTextField(
                    value = ui.exprField,
                    onValueChange = vm::onExprChanged,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = c.text,
                        fontFamily = JetBrainsMono,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(c.primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { vm.handleEquals() }),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.borderStrong, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp)
                        .testTag("expression_input"),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (ui.expr.isEmpty()) {
                                Text(
                                    text = "Tap keys or type formula…",
                                    color = c.textMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            inner()
                        }
                    }
                )
            }

            // Cursor navigation arrows (hold to repeat)
            Row(
                modifier = Modifier
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surfaceCard)
                    .border(1.dp, c.border, RoundedCornerShape(12.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HoldRepeatBox(
                    onRepeat = { vm.moveCaret(-1) },
                    modifier = Modifier
                        .width(34.dp)
                        .fillMaxHeight()
                        .testTag("cursor_left_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move cursor left", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                }
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(c.border))
                HoldRepeatBox(
                    onRepeat = { vm.moveCaret(1) },
                    modifier = Modifier
                        .width(34.dp)
                        .fillMaxHeight()
                        .testTag("cursor_right_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move cursor right", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                }
            }

            // Soft keyboard toggle
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (!ui.settings.keypadOnly) c.primarySoft else c.surfaceCard)
                    .border(1.dp, if (!ui.settings.keypadOnly) c.primary.copy(alpha = 0.45f) else c.border, RoundedCornerShape(12.dp))
                    .clickable { vm.toggleKeypadOnly() }
                    .testTag("toggle_keyboard_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.Keyboard,
                    contentDescription = "Toggle soft keyboard",
                    tint = if (!ui.settings.keypadOnly) c.primary else c.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Save Formula button
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surfaceElevated)
                    .border(1.dp, c.border, RoundedCornerShape(12.dp))
                    .clickable { vm.openSaveModal(isNew = false) }
                    .padding(horizontal = 10.dp)
                    .testTag("save_formula_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Save formula", tint = c.primary, modifier = Modifier.size(18.dp))
            }
        }

        // Quick Variables & Constants Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QUICK_VARS.forEach { sym ->
                val normKey = when (sym) { "θ" -> "theta"; "α" -> "alpha"; else -> sym }
                val isStored = ui.values.containsKey(normKey)
                val isConst = sym == "g" || sym == "π" || sym == "e" || sym == "i"
                val bg = when {
                    isStored -> c.successSoft
                    isConst -> c.accentSoft
                    else -> c.surfaceCard
                }
                val fg = when {
                    isStored -> c.success
                    isConst -> c.accent
                    else -> c.textSecondary
                }
                val bd = when {
                    isStored -> c.success.copy(alpha = 0.3f)
                    isConst -> c.accent.copy(alpha = 0.28f)
                    else -> c.border
                }
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .widthIn(min = 38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(bg)
                        .border(1.dp, bd, RoundedCornerShape(9.dp))
                        .clickable {
                            vm.triggerFeedback(FeedbackKind.TAP)
                            vm.insertToken(sym)
                        }
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(sym, color = fg, fontFamily = JetBrainsMono, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

        // Mode Controls Strip (6-column)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            ModeStripKey(
                label = "SHIFT",
                bg = if (ui.shiftMode) c.warning else c.surfaceCard,
                fg = if (ui.shiftMode) Color(0xFF09090B) else c.warning,
                bd = if (ui.shiftMode) c.warning else c.border,
                onClick = vm::toggleShift,
                modifier = Modifier.weight(1f).testTag("key_shift")
            )
            ModeStripKey(
                label = "ALPHA",
                bg = if (ui.alphaMode) c.violet else c.surfaceCard,
                fg = if (ui.alphaMode) Color.White else c.violet,
                bd = if (ui.alphaMode) c.violet else c.border,
                onClick = vm::toggleAlpha,
                modifier = Modifier.weight(1f).testTag("key_alpha")
            )
            ModeStripKey(
                label = "CALC",
                bg = c.surfaceCard,
                fg = c.primary,
                bd = c.border,
                onClick = { vm.triggerFeedback(FeedbackKind.EQ); vm.runFormula(forcePrompt = true) },
                modifier = Modifier.weight(1f).testTag("key_calc")
            )
            ModeStripKey(
                label = "SOLVE",
                bg = c.surfaceCard,
                fg = c.success,
                bd = c.border,
                onClick = { vm.triggerFeedback(FeedbackKind.TAP); vm.startSolveMode() },
                modifier = Modifier.weight(1f).testTag("key_solve")
            )
            ModeStripKey(
                label = "TABLE",
                bg = c.surfaceCard,
                fg = c.accent,
                bd = c.border,
                onClick = vm::openTable,
                modifier = Modifier.weight(1f).testTag("key_table")
            )
            ModeStripKey(
                label = "S⇔D",
                bg = c.surfaceCard,
                fg = c.textSecondary,
                bd = c.border,
                onClick = vm::toggleSD,
                modifier = Modifier.weight(1f).testTag("key_sd")
            )
        }

        // Scientific Function Row (6 keys)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            SCI_ROW.forEach { k ->
                CalcKeyButton(
                    bg = c.keyFn,
                    border = c.border,
                    height = 44.dp,
                    onClick = { vm.handleKeyPress(k.ins, k.sh, k.al) },
                    modifier = Modifier.weight(1f)
                ) {
                    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = 2.dp)) {
                        Text(
                            text = if (ui.alphaMode) k.al else k.sub,
                            color = if (ui.shiftMode) c.primary else c.warning.copy(alpha = 0.85f),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                        Text(
                            text = if (ui.shiftMode) k.sub else k.lbl,
                            color = c.keyFnText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.align(Alignment.Center).padding(top = 6.dp)
                        )
                    }
                }
            }
        }

        // Main 5x5 Numeric & Operator Keypad Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, top = 3.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val keyH = 50.dp
            // Row 1
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextCalcKey("AC", c.keyDel, c.keyDelText, c.border, keyH, 14, FontWeight.Bold, { vm.handleClear() }, Modifier.weight(1f).testTag("key_ac"))
                TextCalcKey("(", c.keyFn, c.keyFnText, c.border, keyH, 17, FontWeight.SemiBold, { vm.handleKeyPress("(") }, Modifier.weight(1f))
                TextCalcKey(")", c.keyFn, c.keyFnText, c.border, keyH, 17, FontWeight.SemiBold, { vm.handleKeyPress(")") }, Modifier.weight(1f))
                SubLabelCalcKey(
                    main = if (ui.shiftMode) "abs" else "xʸ",
                    sub = "abs",
                    bg = c.keyFn, fg = c.keyFnText, subFg = c.warning.copy(alpha = 0.85f),
                    border = c.border, height = keyH,
                    onClick = { vm.handleKeyPress("^", "abs(") },
                    modifier = Modifier.weight(1f)
                )
                HoldRepeatBox(
                    onRepeat = { vm.handleBackspace() },
                    modifier = Modifier
                        .weight(1f)
                        .height(keyH)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.keyDel)
                        .border(1.dp, c.border, RoundedCornerShape(12.dp))
                        .testTag("key_del")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete", tint = c.keyDelText, modifier = Modifier.size(20.dp))
                }
            }

            // Row 2
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SubLabelCalcKey(
                    main = if (ui.shiftMode) "x³" else "x²",
                    sub = "x³",
                    bg = c.keyFn, fg = c.keyFnText, subFg = c.warning.copy(alpha = 0.85f),
                    border = c.border, height = keyH,
                    onClick = { vm.handleKeyPress("^2", "^3") },
                    modifier = Modifier.weight(1f)
                )
                NumKey("7", keyH, { vm.handleKeyPress("7") }, Modifier.weight(1f))
                NumKey("8", keyH, { vm.handleKeyPress("8") }, Modifier.weight(1f))
                NumKey("9", keyH, { vm.handleKeyPress("9") }, Modifier.weight(1f))
                TextCalcKey("÷", c.keyOp, c.keyOpText, c.keyOpBorder, keyH, 23, FontWeight.Medium, { vm.handleKeyPress("/") }, Modifier.weight(1f))
            }

            // Row 3
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SubLabelCalcKey(
                    main = if (ui.shiftMode) "%" else "x⁻¹",
                    sub = "%",
                    bg = c.keyFn, fg = c.keyFnText, subFg = c.warning.copy(alpha = 0.85f),
                    border = c.border, height = keyH,
                    onClick = { vm.handleKeyPress("^(-1)", "%") },
                    modifier = Modifier.weight(1f)
                )
                NumKey("4", keyH, { vm.handleKeyPress("4") }, Modifier.weight(1f))
                NumKey("5", keyH, { vm.handleKeyPress("5") }, Modifier.weight(1f))
                NumKey("6", keyH, { vm.handleKeyPress("6") }, Modifier.weight(1f))
                TextCalcKey("×", c.keyOp, c.keyOpText, c.keyOpBorder, keyH, 23, FontWeight.Medium, { vm.handleKeyPress("*") }, Modifier.weight(1f))
            }

            // Row 4
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextCalcKey("Ans", c.keyFn, c.keyFnText, c.border, keyH, 13, FontWeight.SemiBold, { vm.handleKeyPress("Ans") }, Modifier.weight(1f))
                NumKey("1", keyH, { vm.handleKeyPress("1") }, Modifier.weight(1f))
                NumKey("2", keyH, { vm.handleKeyPress("2") }, Modifier.weight(1f))
                NumKey("3", keyH, { vm.handleKeyPress("3") }, Modifier.weight(1f))
                TextCalcKey("−", c.keyOp, c.keyOpText, c.keyOpBorder, keyH, 23, FontWeight.Medium, { vm.handleKeyPress("-") }, Modifier.weight(1f))
            }

            // Row 5
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextCalcKey("RUN", c.accentSoft, c.accent, c.accent.copy(alpha = 0.25f), keyH, 12, FontWeight.Bold, { vm.triggerFeedback(FeedbackKind.EQ); vm.runFormula(forcePrompt = true) }, Modifier.weight(1f).testTag("key_run"))
                NumKey("0", keyH, { vm.handleKeyPress("0") }, Modifier.weight(1f))
                NumKey(".", keyH, { vm.handleKeyPress(".") }, Modifier.weight(1f))
                TextCalcKey("=", c.keyEq, c.keyEqText, Color.Transparent, keyH, 24, FontWeight.SemiBold, { vm.handleEquals() }, Modifier.weight(1f).testTag("key_eq"))
                TextCalcKey("+", c.keyOp, c.keyOpText, c.keyOpBorder, keyH, 23, FontWeight.Medium, { vm.handleKeyPress("+") }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ModeBadge(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun SmallDisplayAction(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    tag: String
) {
    val c = LocalSmanXPColors.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        icon()
        Text(label, color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TableMiniInput(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalSmanXPColors.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = c.text, fontFamily = JetBrainsMono, fontSize = 12.sp, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(c.primary),
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(c.surfaceCard)
            .border(1.dp, c.borderStrong, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp),
        decorationBox = { inner -> Box(contentAlignment = Alignment.Center) { inner() } }
    )
}

@Composable
private fun ModeStripKey(
    label: String,
    bg: Color,
    fg: Color,
    bd: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(1.dp, bd, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun NumKey(digit: String, height: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalSmanXPColors.current
    TextCalcKey(digit, c.keyNum, c.keyNumText, c.border, height, 20, FontWeight.SemiBold, onClick, modifier.testTag("key_$digit"), mono = true)
}

@Composable
private fun SubLabelCalcKey(
    main: String,
    sub: String,
    bg: Color,
    fg: Color,
    subFg: Color,
    border: Color,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CalcKeyButton(bg = bg, border = border, height = height, onClick = onClick, modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 2.dp)) {
            Text(sub, color = subFg, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd))
            Text(main, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.Center).padding(top = 4.dp))
        }
    }
}

@Composable
private fun TextCalcKey(
    text: String,
    bg: Color,
    fg: Color,
    border: Color,
    height: Dp,
    fontSp: Int,
    weight: FontWeight,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    mono: Boolean = false
) {
    CalcKeyButton(bg = bg, border = border, height = height, onClick = onClick, modifier = modifier) {
        Text(
            text = text,
            color = fg,
            fontFamily = if (mono) JetBrainsMono else PlusJakartaSans,
            fontSize = fontSp.sp,
            fontWeight = weight,
            maxLines = 1
        )
    }
}

@Composable
private fun CalcKeyButton(
    bg: Color,
    border: Color,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = modifier
            .height(height)
            .scale(if (pressed) 0.95f else 1f)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(interactionSource = interactionSource, indication = ripple(), onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
private fun HoldRepeatBox(
    onRepeat: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val currentAction by rememberUpdatedState(onRepeat)
    Box(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val job = scope.launch {
                    currentAction()
                    delay(340)
                    while (true) {
                        currentAction()
                        delay(70)
                    }
                }
                waitForUpOrCancellation()
                job.cancel()
            }
        },
        contentAlignment = Alignment.Center,
        content = content
    )
}
