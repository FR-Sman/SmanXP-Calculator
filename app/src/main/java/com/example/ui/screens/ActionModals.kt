package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.VariableMeta
import com.example.math.FolderTree
import com.example.math.MathEngine
import com.example.math.MathFormat
import com.example.ui.components.PrettyMathText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors
import com.example.viewmodel.CalculatorViewModel
import com.example.viewmodel.MainUiState

@Composable
fun SaveFormulaDialog(ui: MainUiState, vm: CalculatorViewModel) {
    if (!ui.saveModalOpen) return
    val c = LocalSmanXPColors.current
    val existing = remember(ui.activeFormulaId, ui.folders) {
        ui.activeFormulaId?.let { FolderTree.findFormulaRef(ui.folders, it)?.second }
    }
    val flatFolders = remember(ui.folders) { FolderTree.flattenFolders(ui.folders) }

    var name by remember(existing, ui.saveModalOpen) { mutableStateOf(existing?.name ?: "") }
    var expr by remember(existing, ui.saveModalOpen) { mutableStateOf(existing?.expr ?: ui.expr) }
    var folderId by remember(ui.activeFolderId, ui.saveModalOpen) {
        mutableStateOf(ui.activeFolderId.ifEmpty { flatFolders.firstOrNull()?.id ?: "f_custom" })
    }
    var metaMap by remember(existing, ui.saveModalOpen) { mutableStateOf(existing?.meta ?: emptyMap()) }
    var folderMenuOpen by remember { mutableStateOf(false) }

    val vars = remember(expr) {
        try { if (expr.isNotBlank()) MathEngine.getVariables(expr) else emptyList() } catch (_: Exception) { emptyList() }
    }

    Dialog(onDismissRequest = vm::closeSaveModal, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(c.surface)
                .border(1.dp, c.borderStrong, RoundedCornerShape(24.dp))
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (existing != null) "Update Formula" else "Save Formula", color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = vm::closeSaveModal), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                }
            }

            ModalInputField("Formula Name", name, { name = it }, "e.g. Maximum Height (H)")
            ModalInputField("Expression", expr, { expr = it }, "(u^2*sin(θ)^2)/(2*g)", mono = true)

            if (expr.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.displayBg)
                        .border(1.dp, c.border, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PrettyMathText(expr = expr, fontSize = 15.sp, color = c.text)
                }
            }

            // Folder selector dropdown
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Folder", color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Box {
                    val selectedName = flatFolders.find { it.id == folderId }?.name ?: "Select folder"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surfaceCard)
                            .border(1.dp, c.borderStrong, RoundedCornerShape(12.dp))
                            .clickable { folderMenuOpen = true }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(selectedName, color = c.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    }
                    DropdownMenu(expanded = folderMenuOpen, onDismissRequest = { folderMenuOpen = false }, containerColor = c.surfaceElevated) {
                        flatFolders.forEach { f ->
                            DropdownMenuItem(
                                text = { Text("${"  ".repeat(f.depth)}${if (f.depth > 0) "↳ " else ""}${f.name}", color = c.text, fontSize = 13.sp) },
                                onClick = { folderId = f.id; folderMenuOpen = false }
                            )
                        }
                    }
                }
            }

            if (vars.isNotEmpty()) {
                Text("Variable Units & Defaults (optional)", color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    vars.forEach { v ->
                        val cur = metaMap[v] ?: VariableMeta()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                MathFormat.formatVar(v),
                                color = c.primary,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.width(36.dp)
                            )
                            CompactField(
                                value = cur.unit.orEmpty(),
                                placeholder = "unit",
                                onValueChange = { metaMap = metaMap + (v to cur.copy(unit = it)) },
                                modifier = Modifier.weight(1f)
                            )
                            CompactField(
                                value = cur.def?.let { MathFormat.fmtNum(it, 6) }.orEmpty(),
                                placeholder = "default",
                                keyboardType = KeyboardType.Decimal,
                                onValueChange = { txt ->
                                    metaMap = metaMap + (v to cur.copy(def = txt.toDoubleOrNull()))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.borderStrong, RoundedCornerShape(12.dp))
                        .clickable(onClick = vm::closeSaveModal),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", color = c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.primary)
                        .clickable {
                            if (expr.isNotBlank()) vm.saveFormula(name, expr, folderId, metaMap)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Save", color = c.onPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun FolderPromptDialog(ui: MainUiState, vm: CalculatorViewModel) {
    val fp = ui.folderPrompt ?: return
    val c = LocalSmanXPColors.current
    val flatFolders = remember(ui.folders) { FolderTree.flattenFolders(ui.folders) }
    var text by remember(fp) { mutableStateOf(fp.initialValue) }
    var parentId by remember(fp) { mutableStateOf(fp.defaultParentId) }
    var dropdownOpen by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = vm::dismissFolderPrompt, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .clip(RoundedCornerShape(24.dp))
                .background(c.surface)
                .border(1.dp, c.borderStrong, RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(fp.title, color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            ModalInputField(fp.label, text, { text = it }, fp.placeholder)
            if (fp.showParentSelect) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Parent Folder", color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Box {
                        val selLabel = if (parentId.isEmpty()) "Root Level"
                        else flatFolders.find { it.id == parentId }?.name ?: "Root Level"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surfaceCard)
                                .border(1.dp, c.borderStrong, RoundedCornerShape(12.dp))
                                .clickable { dropdownOpen = true }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(selLabel, color = c.text, fontSize = 14.sp)
                        }
                        DropdownMenu(expanded = dropdownOpen, onDismissRequest = { dropdownOpen = false }, containerColor = c.surfaceElevated) {
                            DropdownMenuItem(text = { Text("Root Level", color = c.text, fontSize = 13.sp) }, onClick = { parentId = ""; dropdownOpen = false })
                            flatFolders.forEach { f ->
                                DropdownMenuItem(
                                    text = { Text("${"  ".repeat(f.depth)}${if (f.depth > 0) "↳ " else ""}${f.name}", color = c.text, fontSize = 13.sp) },
                                    onClick = { parentId = f.id; dropdownOpen = false }
                                )
                            }
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.borderStrong, RoundedCornerShape(12.dp))
                        .clickable(onClick = vm::dismissFolderPrompt),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", color = c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.primary)
                        .clickable { if (text.isNotBlank()) fp.onSubmit(text.trim(), parentId) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(fp.confirmLabel, color = c.onPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ConfirmDialog(ui: MainUiState, vm: CalculatorViewModel) {
    val d = ui.confirmDialog ?: return
    val c = LocalSmanXPColors.current

    Dialog(onDismissRequest = vm::dismissConfirm, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .clip(RoundedCornerShape(24.dp))
                .background(c.surface)
                .border(1.dp, c.borderStrong, RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(d.title, color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(d.description, color = c.textSecondary, fontSize = 13.sp, lineHeight = 19.sp)
            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.borderStrong, RoundedCornerShape(12.dp))
                        .clickable(onClick = vm::dismissConfirm),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                if (d.secondaryLabel != null && d.onSecondary != null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surfaceElevated)
                            .border(1.dp, c.borderStrong, RoundedCornerShape(12.dp))
                            .clickable(onClick = d.onSecondary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(d.secondaryLabel, color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (d.danger) c.danger else c.primary)
                        .clickable(onClick = d.onConfirm),
                    contentAlignment = Alignment.Center
                ) {
                    Text(d.confirmLabel, color = if (d.danger) Color.White else c.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ModalInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    mono: Boolean = false
) {
    val c = LocalSmanXPColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = c.text, fontFamily = if (mono) JetBrainsMono else androidx.compose.ui.text.font.FontFamily.Default, fontSize = 14.sp),
            cursorBrush = SolidColor(c.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.surfaceCard)
                .border(1.dp, c.borderStrong, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, color = c.textMuted, fontSize = 13.sp)
                    inner()
                }
            }
        )
    }
}

@Composable
private fun CompactField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val c = LocalSmanXPColors.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = TextStyle(color = c.text, fontFamily = JetBrainsMono, fontSize = 12.sp),
        cursorBrush = SolidColor(c.primary),
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(c.surfaceCard)
            .border(1.dp, c.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, color = c.textMuted, fontSize = 12.sp)
                inner()
            }
        }
    )
}
