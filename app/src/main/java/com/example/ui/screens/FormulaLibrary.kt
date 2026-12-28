package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FeedbackKind
import com.example.data.FormulaFolder
import com.example.data.FormulaItem
import com.example.math.FolderTree
import com.example.math.MathEngine
import com.example.math.MathFormat
import com.example.ui.components.PrettyMathText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors
import com.example.viewmodel.CalculatorViewModel
import com.example.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class FlatFormula(
    val item: FormulaItem,
    val folderId: String,
    val folderName: String,
    val rootId: String,
    val rootName: String
)

private data class ChapterSection(
    val folder: FormulaFolder,
    val rootId: String,
    val rootName: String,
    val depth: Int,
    val formulas: List<FormulaItem>
)

private data class SplitLabel(val title: String, val symbol: String?, val subtitle: String?)

private fun splitLabel(raw: String): SplitLabel {
    val m = Regex("^(.*?)\\s*\\(([^)]+)\\)\\s*$").find(raw)
    if (m != null) {
        val t = m.groupValues[1].trim()
        val inside = m.groupValues[2].trim()
        if (t.isNotEmpty() && inside.isNotEmpty()) {
            val isShortSymbol = inside.length <= 5 && !Regex("[\\u0980-\\u09FF\\s]").containsMatchIn(inside)
            return if (isShortSymbol) SplitLabel(t, inside, null)
            else SplitLabel(t, null, inside)
        }
    }
    return SplitLabel(raw.trim(), null, null)
}

private fun getVarSummary(item: FormulaItem): String {
    return try {
        val vars = MathEngine.getVariables(item.expr)
        if (vars.isEmpty()) "constant"
        else vars.take(5).joinToString(" · ") { v ->
            val u = item.meta[v]?.unit
            val lbl = MathFormat.formatVar(v)
            if (!u.isNullOrBlank()) "$lbl ($u)" else lbl
        }
    } catch (_: Exception) {
        ""
    }
}

private fun collectFlatFormulas(list: List<FormulaFolder>, rootId: String = "", rootName: String = ""): List<FlatFormula> {
    val out = mutableListOf<FlatFormula>()
    for (f in list) {
        val rid = rootId.ifEmpty { f.id }
        val rname = rootName.ifEmpty { splitLabel(f.name).title }
        f.formulas.forEach { out.add(FlatFormula(it, f.id, f.name, rid, rname)) }
        if (f.children.isNotEmpty()) out.addAll(collectFlatFormulas(f.children, rid, rname))
    }
    return out
}

private fun collectChapters(folder: FormulaFolder, rootId: String, rootName: String, depth: Int = 0): List<ChapterSection> {
    val out = mutableListOf<ChapterSection>()
    if (folder.formulas.isNotEmpty() || folder.children.isEmpty()) {
        out.add(ChapterSection(folder, rootId, rootName, depth, folder.formulas))
    }
    for (c in folder.children) {
        out.addAll(collectChapters(c, rootId, rootName, depth + 1))
    }
    return out
}

@Composable
fun FormulaLibraryScreen(
    ui: MainUiState,
    vm: CalculatorViewModel,
    modifier: Modifier = Modifier
) {
    val c = LocalSmanXPColors.current
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var activeShelf by remember { mutableStateOf("all") }
    var headerMenuOpen by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val json = vm.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(json.toByteArray(Charsets.UTF_8))
                }
                vm.showToast("Backup exported")
            } catch (_: Exception) {
                vm.showToast("Export failed")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
                if (text != null) vm.importBackupJson(text)
            } catch (_: Exception) {
                vm.showToast("Could not read JSON file")
            }
        }
    }

    val q = search.trim().lowercase()
    val totalCount = remember(ui.folders) { ui.folders.sumOf { FolderTree.countFolderFormulas(it) } }
    val allFlat = remember(ui.folders) { collectFlatFormulas(ui.folders) }
    val pinnedItems = remember(allFlat) { allFlat.filter { it.item.fav } }

    fun matchesQuery(item: FormulaItem, folderName: String): Boolean {
        if (q.isEmpty()) return true
        if (item.name.lowercase().contains(q) || item.expr.lowercase().contains(q) || folderName.lowercase().contains(q)) return true
        return try {
            MathEngine.getVariables(item.expr).any {
                it.lowercase().contains(q) || MathFormat.formatVar(it).lowercase().contains(q)
            }
        } catch (_: Exception) { false }
    }

    val chapterSections = remember(ui.folders, activeShelf, q) {
        val roots = when (activeShelf) {
            "all" -> ui.folders
            "pinned" -> emptyList()
            else -> ui.folders.filter { it.id == activeShelf }
        }
        val raw = roots.flatMap { r -> collectChapters(r, r.id, splitLabel(r.name).title, 0) }
        if (q.isEmpty()) raw
        else raw.mapNotNull { sec ->
            val selfMatch = sec.folder.name.lowercase().contains(q) || sec.rootName.lowercase().contains(q)
            val filtered = if (selfMatch) sec.formulas else sec.formulas.filter { matchesQuery(it, sec.folder.name) }
            if (filtered.isEmpty()) null else sec.copy(formulas = filtered)
        }
    }

    val filteredPinned = remember(pinnedItems, q) {
        pinnedItems.filter { matchesQuery(it.item, "${it.rootName} ${it.folderName}") }
    }

    val visibleMatchCount = if (activeShelf == "pinned") filteredPinned.size
    else chapterSections.sumOf { it.formulas.size }

    Column(modifier = modifier.fillMaxSize().background(c.bg)) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Formula Deck", color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (q.isNotEmpty()) "$visibleMatchCount matching"
                        else "$totalCount formulas · ${pinnedItems.size} pinned · offline",
                        color = c.textMuted,
                        fontSize = 12.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.primary)
                            .clickable { vm.openSaveModal(isNew = true) }
                            .padding(horizontal = 12.dp)
                            .testTag("new_formula_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(16.dp))
                        Text("New Formula", color = c.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Box {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.surfaceCard)
                                .border(1.dp, c.border, RoundedCornerShape(10.dp))
                                .clickable { vm.triggerFeedback(FeedbackKind.TAP); headerMenuOpen = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.MoreHoriz, contentDescription = "Library actions", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                        }

                        DropdownMenu(
                            expanded = headerMenuOpen,
                            onDismissRequest = { headerMenuOpen = false },
                            containerColor = c.surfaceElevated
                        ) {
                            DropdownMenuItem(
                                text = { Text("New Subject Folder", color = c.text, fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp)) },
                                onClick = { headerMenuOpen = false; vm.openAddFolder("") }
                            )
                            DropdownMenuItem(
                                text = { Text("Export Backup JSON", color = c.text, fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Outlined.FileDownload, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    headerMenuOpen = false
                                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                    exportLauncher.launch("fr-smanxp-backup-$date.json")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import Backup JSON", color = c.text, fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Outlined.FileUpload, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    headerMenuOpen = false
                                    importLauncher.launch(arrayOf("application/json", "*/*"))
                                }
                            )
                        }
                    }
                }
            }

            // Search input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surfaceCard)
                    .border(1.dp, c.borderStrong, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(16.dp))
                BasicTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    textStyle = TextStyle(color = c.text, fontSize = 14.sp),
                    cursorBrush = SolidColor(c.primary),
                    modifier = Modifier.weight(1f).testTag("formula_search_input"),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (search.isEmpty()) {
                                Text("Search formula, বাংলা, or variable…", color = c.textMuted, fontSize = 13.sp)
                            }
                            inner()
                        }
                    }
                )
                if (search.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { search = "" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = c.textMuted, modifier = Modifier.size(15.dp))
                    }
                }
            }

            // Subject shelf tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShelfChip("All $totalCount", activeShelf == "all", c.text, c.surface) {
                    vm.triggerFeedback(FeedbackKind.TAP); activeShelf = "all"
                }
                ShelfChip(
                    label = "Pinned ${pinnedItems.size}",
                    selected = activeShelf == "pinned",
                    selectedBg = c.warningSoft,
                    selectedFg = c.warning,
                    icon = { Icon(Icons.Filled.Star, contentDescription = null, tint = if (activeShelf == "pinned") c.warning else c.textMuted, modifier = Modifier.size(13.dp)) }
                ) {
                    vm.triggerFeedback(FeedbackKind.TAP); activeShelf = "pinned"
                }
                ui.folders.forEach { root ->
                    val cnt = FolderTree.countFolderFormulas(root)
                    val title = splitLabel(root.name).title
                    ShelfChip("$title $cnt", activeShelf == root.id, c.primarySoft, c.primary) {
                        vm.triggerFeedback(FeedbackKind.TAP); activeShelf = root.id
                    }
                }
            }
        }
        HorizontalDivider(color = c.border)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeShelf == "pinned") {
                if (filteredPinned.isEmpty()) {
                    item {
                        EmptyStateBox(
                            title = "No pinned formulas yet",
                            subtitle = "Tap the star icon on any formula card to keep your exam favorites right here."
                        )
                    }
                } else {
                    items(filteredPinned, key = { "pin_${it.folderId}_${it.item.id}" }) { flat ->
                        SpecimenFormulaCard(
                            item = flat.item,
                            folderId = flat.folderId,
                            contextLabel = "${flat.rootName} · ${splitLabel(flat.folderName).title}",
                            isActive = ui.activeFormulaId == flat.item.id,
                            vm = vm
                        )
                    }
                }
            } else {
                // Quick launch pinned spotlight in "All"
                if (activeShelf == "all" && q.isEmpty() && pinnedItems.isNotEmpty()) {
                    item(key = "pinned_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Quick Launch · Pinned (${pinnedItems.size})", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "View all",
                                color = c.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { vm.triggerFeedback(FeedbackKind.TAP); activeShelf = "pinned" }.padding(4.dp)
                            )
                        }
                    }
                    items(pinnedItems.take(6), key = { "ql_${it.folderId}_${it.item.id}" }) { flat ->
                        SpecimenFormulaCard(
                            item = flat.item,
                            folderId = flat.folderId,
                            contextLabel = flat.rootName,
                            isActive = ui.activeFormulaId == flat.item.id,
                            vm = vm
                        )
                    }
                }

                // Single Subject management bar
                if (activeShelf != "all") {
                    val root = ui.folders.find { it.id == activeShelf }
                    if (root != null) {
                        val sp = splitLabel(root.name)
                        item(key = "subj_bar_${root.id}") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sp.title, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    sp.subtitle?.let { Text(it, color = c.textMuted, fontSize = 12.sp) }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Row(
                                        modifier = Modifier
                                            .height(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(c.surfaceCard)
                                            .border(1.dp, c.border, RoundedCornerShape(8.dp))
                                            .clickable { vm.openAddFolder(root.id) }
                                            .padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(14.dp))
                                        Text("Chapter", color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Box(
                                        modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).clickable { vm.openRenameFolder(root) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Rename subject", tint = c.textMuted, modifier = Modifier.size(16.dp))
                                    }
                                    Box(
                                        modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).clickable {
                                            vm.requestDeleteFolder(root)
                                            activeShelf = "all"
                                        },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Delete subject", tint = c.danger, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            HorizontalDivider(color = c.border)
                        }
                    }
                }

                if (chapterSections.isEmpty()) {
                    item {
                        EmptyStateBox(
                            title = "No matching formulas",
                            subtitle = "Try searching by variable (like θ or u), formula name, or Bengali chapter title."
                        )
                    }
                } else {
                    chapterSections.forEach { sec ->
                        val sp = splitLabel(sec.folder.name)
                        val isExpanded = q.isNotEmpty() || activeShelf != "all" || sec.folder.open
                        item(key = "hdr_${sec.folder.id}") {
                            ChapterHeaderRow(
                                title = sp.title,
                                subtitle = sp.subtitle,
                                meta = "${if (sec.depth > 0 && activeShelf == "all") "${sec.rootName} · " else ""}${sec.formulas.size}",
                                isExpanded = isExpanded,
                                onToggle = { vm.toggleFolder(sec.folder.id) },
                                onRename = { vm.openRenameFolder(sec.folder) },
                                onAddSub = { vm.openAddFolder(sec.folder.id) },
                                onDelete = { vm.requestDeleteFolder(sec.folder) }
                            )
                        }
                        if (isExpanded) {
                            if (sec.formulas.isEmpty()) {
                                item(key = "empty_${sec.folder.id}") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(1.dp, c.borderStrong, RoundedCornerShape(14.dp))
                                            .padding(horizontal = 14.dp, vertical = 14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("No formulas saved here yet.", color = c.textMuted, fontSize = 12.sp)
                                        Text(
                                            text = "+ Save a Formula",
                                            color = c.primary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable { vm.openSaveModal(isNew = true) }.padding(4.dp)
                                        )
                                    }
                                }
                            } else {
                                items(sec.formulas, key = { "fm_${sec.folder.id}_${it.id}" }) { item ->
                                    SpecimenFormulaCard(
                                        item = item,
                                        folderId = sec.folder.id,
                                        contextLabel = null,
                                        isActive = ui.activeFormulaId == item.id,
                                        vm = vm
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfChip(
    label: String,
    selected: Boolean,
    selectedBg: androidx.compose.ui.graphics.Color,
    selectedFg: androidx.compose.ui.graphics.Color,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val c = LocalSmanXPColors.current
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) selectedBg else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        icon?.invoke()
        Text(
            text = label,
            color = if (selected) selectedFg else c.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun ChapterHeaderRow(
    title: String,
    subtitle: String?,
    meta: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onRename: () -> Unit,
    onAddSub: () -> Unit,
    onDelete: () -> Unit
) {
    val c = LocalSmanXPColors.current
    var menuOpen by remember { mutableStateOf(false) }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onToggle)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = c.textMuted,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(title, color = c.text, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(meta, color = c.textMuted, fontFamily = JetBrainsMono, fontSize = 11.sp)
                    }
                    subtitle?.let {
                        Text(it, color = c.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Box {
                Box(
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).clickable { menuOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.MoreHoriz, contentDescription = "Manage $title", tint = c.textMuted, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = c.surfaceElevated) {
                    DropdownMenuItem(text = { Text("Rename", color = c.text, fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = c.textMuted, modifier = Modifier.size(16.dp)) }, onClick = { menuOpen = false; onRename() })
                    DropdownMenuItem(text = { Text("Add Subchapter", color = c.text, fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, null, tint = c.primary, modifier = Modifier.size(16.dp)) }, onClick = { menuOpen = false; onAddSub() })
                    DropdownMenuItem(text = { Text("Delete", color = c.danger, fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = c.danger, modifier = Modifier.size(16.dp)) }, onClick = { menuOpen = false; onDelete() })
                }
            }
        }
        HorizontalDivider(color = c.border)
    }
}

@Composable
private fun SpecimenFormulaCard(
    item: FormulaItem,
    folderId: String,
    contextLabel: String?,
    isActive: Boolean,
    vm: CalculatorViewModel
) {
    val c = LocalSmanXPColors.current
    var menuOpen by remember { mutableStateOf(false) }
    val sp = remember(item.name) { splitLabel(item.name) }
    val varSummary = remember(item) { getVarSummary(item) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isActive) c.primarySoft.copy(alpha = 0.28f) else c.surfaceCard)
            .border(1.dp, if (isActive) c.primary.copy(alpha = 0.5f) else c.border, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(sp.title, color = c.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                sp.symbol?.let {
                    Text(it, color = c.primary, fontFamily = JetBrainsMono, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                val extra = sp.subtitle ?: contextLabel
                extra?.let {
                    Text("· $it", color = c.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { vm.toggleFavFormula(folderId, item.id) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.fav) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (item.fav) "Unpin formula" else "Pin formula",
                        tint = if (item.fav) c.warning else c.textMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Box {
                    Box(
                        modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).clickable { menuOpen = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.MoreHoriz, contentDescription = "More actions", tint = c.textMuted, modifier = Modifier.size(17.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = c.surfaceElevated) {
                        DropdownMenuItem(text = { Text("Load & Edit", color = c.text, fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = c.textMuted, modifier = Modifier.size(16.dp)) }, onClick = { menuOpen = false; vm.editLibraryFormula(item, folderId) })
                        DropdownMenuItem(text = { Text("Plot Graph", color = c.text, fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Outlined.ShowChart, null, tint = c.accent, modifier = Modifier.size(16.dp)) }, onClick = { menuOpen = false; vm.openGraphWithExpr(item.expr) })
                        DropdownMenuItem(text = { Text("Delete", color = c.danger, fontSize = 13.sp) }, leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = c.danger, modifier = Modifier.size(16.dp)) }, onClick = { menuOpen = false; vm.deleteFormula(item.id) })
                    }
                }
            }
        }

        // Equation stage + Solve/Run buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.displayBg)
                    .clickable { vm.triggerFeedback(FeedbackKind.EQ); vm.runLibraryFormula(item, folderId, "calc") }
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                PrettyMathText(expr = item.expr, fontSize = 14.sp, color = c.text)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(c.successSoft)
                        .clickable { vm.triggerFeedback(FeedbackKind.TAP); vm.runLibraryFormula(item, folderId, "solve") }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Solve", color = c.success, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(c.primary)
                        .clickable { vm.triggerFeedback(FeedbackKind.EQ); vm.runLibraryFormula(item, folderId, "calc") }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(14.dp))
                    Text("Run", color = c.onPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (varSummary.isNotEmpty()) {
            Text(varSummary, color = c.textMuted, fontFamily = JetBrainsMono, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EmptyStateBox(title: String, subtitle: String) {
    val c = LocalSmanXPColors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Outlined.SearchOff, contentDescription = null, tint = c.textMuted.copy(alpha = 0.6f), modifier = Modifier.size(32.dp))
        Text(title, color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = c.textMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}
