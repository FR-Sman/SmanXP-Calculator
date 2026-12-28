package com.example.ui.screens.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DefaultData
import com.example.data.FeedbackKind
import com.example.data.GravityPreference
import com.example.math.MathFormat
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors

private val CATEGORIES = listOf("All", "Physics", "Math", "Chemistry")

@Composable
fun ConstantsToolScreen(
    gravity: GravityPreference,
    onChangeGravity: (GravityPreference) -> Unit,
    onInsertConstant: (token: String, label: String) -> Unit,
    onToast: (String) -> Unit,
    onFeedback: (FeedbackKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalSmanXPColors.current
    var search by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("All") }
    var customG by remember(gravity.value) { mutableStateOf(MathFormat.fmtNum(gravity.value, 6)) }

    val q = search.trim().lowercase()
    val filtered = remember(cat, q) {
        DefaultData.SCIENTIFIC_CONSTANTS.filter { item ->
            if (cat != "All" && item.category != cat) return@filter false
            if (q.isEmpty()) return@filter true
            item.symbol.lowercase().contains(q) ||
                item.label.lowercase().contains(q) ||
                item.unit.lowercase().contains(q)
        }
    }

    val activeG = if (gravity.mode == "original") DefaultData.STANDARD_GRAVITY else gravity.value

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Standard Gravity Calibration
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surfaceCard)
                .border(1.dp, c.border, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Text("Standard Gravity (g)", color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Currently using", color = c.textMuted, fontSize = 12.sp)
                    Text(
                        "${MathFormat.fmtNum(activeG, 6)} m/s²",
                        color = c.primary,
                        fontFamily = JetBrainsMono,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (gravity.mode == "original") c.primary else c.surface)
                        .border(1.dp, if (gravity.mode == "original") c.primary else c.border, RoundedCornerShape(10.dp))
                        .clickable {
                            onFeedback(FeedbackKind.TAP)
                            onChangeGravity(GravityPreference("original", DefaultData.STANDARD_GRAVITY))
                            customG = DefaultData.STANDARD_GRAVITY.toString()
                            onToast("Gravity reset to 9.80665 m/s²")
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("gravity_default_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "9.80665",
                        color = if (gravity.mode == "original") c.onPrimary else c.textSecondary,
                        fontFamily = JetBrainsMono,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surface)
                        .border(1.dp, c.borderStrong, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    BasicTextField(
                        value = customG,
                        onValueChange = { customG = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = TextStyle(color = c.text, fontFamily = JetBrainsMono, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        cursorBrush = SolidColor(c.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gravity_custom_input")
                    )
                }

                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surfaceElevated)
                        .border(1.dp, c.border, RoundedCornerShape(10.dp))
                        .clickable {
                            val n = customG.toDoubleOrNull()
                            if (n == null || !n.isFinite() || n <= 0.0) {
                                onToast("Enter a positive gravity value")
                                return@clickable
                            }
                            onFeedback(FeedbackKind.EQ)
                            onChangeGravity(GravityPreference("custom", n))
                            onToast("Custom g = ${MathFormat.fmtNum(n, 6)} applied")
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("gravity_apply_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Apply Custom", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Search
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.surfaceCard)
                .border(1.dp, c.borderStrong, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(18.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (search.isEmpty()) Text("Search constants…", color = c.textMuted, fontSize = 13.sp)
                BasicTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    textStyle = TextStyle(color = c.text, fontSize = 13.sp),
                    cursorBrush = SolidColor(c.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Category pills
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .clip(RoundedCornerShape(12.dp))
                .background(c.surfaceCard)
                .border(1.dp, c.border, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CATEGORIES.forEach { category ->
                val active = cat == category
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) c.primary else c.surfaceCard)
                        .clickable {
                            onFeedback(FeedbackKind.TAP)
                            cat = category
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        category,
                        color = if (active) c.onPrimary else c.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 2-column grid of constants
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            filtered.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { item ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.surfaceCard)
                                .border(1.dp, c.border, RoundedCornerShape(14.dp))
                                .clickable {
                                    onFeedback(FeedbackKind.TAP)
                                    onInsertConstant(item.insert, item.label)
                                }
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(item.symbol, color = c.primary, fontFamily = JetBrainsMono, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(item.category, color = c.textMuted, fontSize = 10.sp)
                            }
                            Text(item.label, color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${if (item.insert == "g") MathFormat.fmtNum(activeG, 6) else item.displayValue} ${item.unit}",
                                color = c.textSecondary,
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
