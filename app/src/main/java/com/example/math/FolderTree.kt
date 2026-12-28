package com.example.math

import com.example.data.FormulaFolder
import com.example.data.FormulaItem

data class FlatFolderOption(val id: String, val name: String, val depth: Int)

object FolderTree {
    fun flattenFolders(
        list: List<FormulaFolder>,
        depth: Int = 0,
        out: MutableList<FlatFolderOption> = mutableListOf()
    ): List<FlatFolderOption> {
        for (f in list) {
            out.add(FlatFolderOption(f.id, f.name, depth))
            if (f.children.isNotEmpty()) flattenFolders(f.children, depth + 1, out)
        }
        return out
    }

    fun findFolderById(list: List<FormulaFolder>, id: String): FormulaFolder? {
        for (f in list) {
            if (f.id == id) return f
            findFolderById(f.children, id)?.let { return it }
        }
        return null
    }

    fun findFormulaRef(list: List<FormulaFolder>, id: String): Pair<FormulaFolder, FormulaItem>? {
        for (f in list) {
            f.formulas.find { it.id == id }?.let { return f to it }
            findFormulaRef(f.children, id)?.let { return it }
        }
        return null
    }

    fun countFolderFormulas(folder: FormulaFolder): Int {
        var total = folder.formulas.size
        for (c in folder.children) total += countFolderFormulas(c)
        return total
    }

    fun updateFolderRecursive(
        list: List<FormulaFolder>,
        targetId: String,
        fn: (FormulaFolder) -> FormulaFolder
    ): List<FormulaFolder> = list.map { f ->
        if (f.id == targetId) fn(f)
        else f.copy(children = updateFolderRecursive(f.children, targetId, fn))
    }

    fun removeFormulaImmutable(list: List<FormulaFolder>, formulaId: String): List<FormulaFolder> =
        list.map { f ->
            f.copy(
                formulas = f.formulas.filter { it.id != formulaId },
                children = removeFormulaImmutable(f.children, formulaId)
            )
        }

    fun deleteFolderImmutable(list: List<FormulaFolder>, id: String): List<FormulaFolder> =
        list.filter { it.id != id }
            .map { f -> f.copy(children = deleteFolderImmutable(f.children, id)) }
}
