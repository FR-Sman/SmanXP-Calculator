package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FeedbackKind
import com.example.data.UnitFolder
import com.example.data.UnitItem
import com.example.math.MathEngine
import com.example.math.MathFormat
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors
import com.example.viewmodel.CalculatorViewModel
import com.example.viewmodel.MainUiState

@Composable
fun UnitsScreen(
    ui: MainUiState,
    vm: CalculatorViewModel,
    modifier: Modifier = Modifier
) {
    val c = LocalSmanXPColors.current
    var liveVal by remember { mutableStateOf("1") }
    var search by remember { mutableStateOf("") }
    var favOnly by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }

    var draftFrom by remember { mutableStateOf("") }
    var draftTo by remember { mutableStateOf("") }
    var draftExpr by remember { mutableStateOf("") }
    var draftCatId by remember { mutableStateOf("u_custom") }
    var catMenuOpen by remember { mutableStateOf(false) }

    val xVal = liveVal.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    val q = search.trim().lowercase()
    val evalCtx = ui.evalCtx

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(c.bg)
    ) {
        // Header + live value input
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface)
                .border(width = 1.dp, color = c.border)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Unit Conversions",
                        color = c.text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Change the value below to convert all units instantly",
                        color = c.textMuted,
                        fontSize = 12.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.primary)
                            .clickable {
                                vm.triggerFeedback(FeedbackKind.TAP)
                                creating = !creating
                            }
                            .padding(horizontal = 12.dp)
                            .testTag("units_add_custom_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add custom unit", tint = c.onPrimary, modifier = Modifier.size(16.dp))
                        Text("Custom", color = c.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surfaceCard)
                            .border(1.dp, c.border, RoundedCornerShape(10.dp))
                            .clickable(onClick = vm::requestResetUnits)
                            .testTag("units_reset_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reset defaults", tint = c.textSecondary, modifier = Modifier.size(17.dp))
                    }
                }
            }

            // Live input + search + pinned toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.displayBg)
                        .border(1.dp, c.borderStrong, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Value", color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    BasicTextField(
                        value = liveVal,
                        onValueChange = { liveVal = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = TextStyle(
                            color = c.text,
                            fontFamily = JetBrainsMono,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End
                        ),
                        cursorBrush = SolidColor(c.primary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("units_live_value_input")
                    )
                }

                Row(
                    modifier = Modifier
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (favOnly) c.warningSoft else c.surfaceCard)
                        .border(1.dp, if (favOnly) c.warning.copy(alpha = 0.5f) else c.borderStrong, RoundedCornerShape(12.dp))
                        .clickable {
                            vm.triggerFeedback(FeedbackKind.TAP)
                            favOnly = !favOnly
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("units_pinned_filter_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        if (favOnly) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = "Pinned only",
                        tint = if (favOnly) c.warning else c.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        "Pinned",
                        color = if (favOnly) c.warning else c.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Search bar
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
                    if (search.isEmpty()) {
                        Text("Search km, inch, °C, eV, atm…", color = c.textMuted, fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        textStyle = TextStyle(color = c.text, fontSize = 13.sp),
                        cursorBrush = SolidColor(c.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("units_search_input")
                    )
                }
            }

            // Inline Custom Unit Creator
            AnimatedVisibility(visible = creating) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.borderStrong, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UnitMiniInput("From (e.g. ft)", draftFrom, { draftFrom = it }, Modifier.weight(1f))
                        UnitMiniInput("To (e.g. cm)", draftTo, { draftTo = it }, Modifier.weight(1f))
                    }
                    UnitMiniInput("Formula (use x, e.g. x * 30.48)", draftExpr, { draftExpr = it }, Modifier.fillMaxWidth(), mono = true)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            val selectedName = ui.unitFolders.find { it.id == draftCatId }?.name ?: "Custom Conversions"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.surface)
                                    .border(1.dp, c.border, RoundedCornerShape(10.dp))
                                    .clickable { catMenuOpen = true }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(selectedName, color = c.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(
                                expanded = catMenuOpen,
                                onDismissRequest = { catMenuOpen = false },
                                containerColor = c.surfaceElevated
                            ) {
                                ui.unitFolders.forEach { f ->
                                    DropdownMenuItem(
                                        text = { Text(f.name, color = c.text, fontSize = 13.sp) },
                                        onClick = {
                                            draftCatId = f.id
                                            catMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.primary)
                                .clickable {
                                    if (draftFrom.isBlank() || draftTo.isBlank() || draftExpr.isBlank()) {
                                        vm.showToast("Fill From, To, and Formula")
                                    } else if (vm.addCustomUnit(draftFrom, draftTo, draftExpr, draftCatId)) {
                                        creating = false
                                        draftFrom = ""
                                        draftTo = ""
                                        draftExpr = ""
                                    }
                                }
                                .padding(horizontal = 16.dp)
                                .testTag("units_save_custom_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Save Unit", color = c.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Category accordions
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val visibleFolders = ui.unitFolders.mapNotNull { folder ->
                val filteredItems = folder.items.filter { it ->
                    if (favOnly && !it.fav) return@filter false
                    if (q.isEmpty()) return@filter true
                    folder.name.lowercase().contains(q) ||
                        it.from.lowercase().contains(q) ||
                        it.to.lowercase().contains(q)
                }
                if ((q.isNotEmpty() || favOnly) && filteredItems.isEmpty()) null
                else folder to filteredItems
            }

            if (visibleFolders.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (favOnly) "No pinned conversions yet" else "No matching conversions",
                            color = c.textMuted,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                items(visibleFolders, key = { it.first.id }) { (folder, filteredItems) ->
                    val isOpen = q.isNotEmpty() || favOnly || folder.open
                    UnitCategoryCard(
                        folder = folder,
                        items = filteredItems,
                        isOpen = isOpen,
                        xVal = xVal,
                        evalCtx = evalCtx,
                        onToggle = { vm.toggleUnitFolder(folder.id) },
                        onToggleFav = { id -> vm.toggleUnitFav(folder.id, id) },
                        onDelete = { id -> vm.deleteUnitItem(folder.id, id) },
                        onUse = { out ->
                            if (out.isFinite()) {
                                val numStr = MathFormat.cleanPrecision(out, 10)
                                vm.insertConstantFromTool(numStr, numStr)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun UnitCategoryCard(
    folder: UnitFolder,
    items: List<UnitItem>,
    isOpen: Boolean,
    xVal: Double,
    evalCtx: com.example.math.EvalContext,
    onToggle: () -> Unit,
    onToggleFav: (String) -> Unit,
    onDelete: (String) -> Unit,
    onUse: (Double) -> Unit
) {
    val c = LocalSmanXPColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.surfaceCard)
            .border(1.dp, c.border, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                if (isOpen) Icons.Filled.ExpandMore else Icons.Filled.ChevronRight,
                contentDescription = if (isOpen) "Collapse" else "Expand",
                tint = c.textMuted,
                modifier = Modifier.size(18.dp)
            )
            Text(folder.name, color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("· ${folder.items.size}", color = c.textMuted, fontSize = 12.sp)
        }

        AnimatedVisibility(visible = isOpen) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (items.isEmpty()) {
                    Text(
                        "No conversions yet — tap Custom to add one.",
                        color = c.textMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                } else {
                    items.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { it ->
                                UnitItemCard(
                                    item = it,
                                    xVal = xVal,
                                    evalCtx = evalCtx,
                                    onToggleFav = { onToggleFav(it.id) },
                                    onDelete = { onDelete(it.id) },
                                    onUse = onUse,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitItemCard(
    item: UnitItem,
    xVal: Double,
    evalCtx: com.example.math.EvalContext,
    onToggleFav: () -> Unit,
    onDelete: () -> Unit,
    onUse: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalSmanXPColors.current
    val out = remember(item.expr, xVal, evalCtx) {
        MathEngine.evaluateReal(item.expr, evalCtx, mapOf("x" to xVal))
    }
    val outStr = remember(out) { MathFormat.fmtUnit(out) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(item.from, color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(11.dp))
                Text(item.to, color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onToggleFav),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (item.fav) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = "Pin conversion",
                        tint = if (item.fav) c.warning else c.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete conversion",
                        tint = c.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = outStr,
                color = c.success,
                fontFamily = JetBrainsMono,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                text = item.to,
                color = c.textMuted,
                fontSize = 10.sp,
                maxLines = 1
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.dp, c.border)
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.expr,
                color = c.textMuted,
                fontFamily = JetBrainsMono,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Use",
                color = c.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onUse(out) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun UnitMiniInput(
    placeholder: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    mono: Boolean = false
) {
    val c = LocalSmanXPColors.current
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = c.textMuted, fontSize = 12.sp, maxLines = 1)
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(
                color = c.text,
                fontFamily = if (mono) JetBrainsMono else null,
                fontSize = 12.sp
            ),
            cursorBrush = SolidColor(c.primary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
