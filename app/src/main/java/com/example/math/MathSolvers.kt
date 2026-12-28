package com.example.math

import com.example.data.CalcStep
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object MathSolvers {
    fun solveAllRoots(
        expr: String,
        targetVar: String,
        targetResult: Double,
        ctx: EvalContext
    ): List<Double> {
        val ast = MathEngine.parse(expr)
        val f: (Double) -> Double = { x ->
            try {
                val c = MathEngine.evalNode(ast, ctx, mapOf(targetVar to x))
                if (c.isFinite && c.isReal) c.re - targetResult else Double.NaN
            } catch (_: Exception) {
                Double.NaN
            }
        }
        val roots = mutableListOf<Double>()
        fun pushUnique(r: Double) {
            if (!r.isFinite()) return
            val clean = if (abs(r) < 1e-10) 0.0 else r
            val check = f(clean)
            if (!check.isFinite() || abs(check) > 1e-4) return
            if (roots.none { abs(it - clean) < 1e-5 }) roots.add(clean)
        }

        var v = -200.0
        while (v < 200.0 && roots.size < 6) {
            val a = v
            val b = v + 0.5
            val fa = f(a)
            val fb = f(b)
            if (fa.isFinite() && fb.isFinite()) {
                if (abs(fa) < 1e-9) {
                    pushUnique(a)
                } else if (fa * fb < 0.0) {
                    var lo = a; var hi = b; var flo = fa
                    for (k in 0 until 55) {
                        val m = 0.5 * (lo + hi)
                        val fm = f(m)
                        if (!fm.isFinite()) break
                        if (abs(fm) < 1e-10) { lo = m; hi = m; break }
                        if (flo * fm < 0.0) hi = m else { lo = m; flo = fm }
                    }
                    pushUnique(0.5 * (lo + hi))
                }
            }
            v += 0.5
        }

        if (roots.isEmpty()) {
            var x0 = ctx.values[targetVar] ?: 1.0
            var x1 = if (x0 == 0.0) 1.5 else x0 * 1.15 + 0.5
            for (i in 0 until 60) {
                val y0 = f(x0)
                val y1 = f(x1)
                if (!y1.isFinite()) break
                if (abs(y1) < 1e-10) { pushUnique(x1); break }
                val d = y1 - y0
                if (abs(d) < 1e-14) break
                val x2 = x1 - (y1 * (x1 - x0)) / d
                if (!x2.isFinite()) break
                x0 = x1
                x1 = x2
            }
            pushUnique(x1)
        }
        if (roots.isEmpty()) {
            throw IllegalStateException("Could not converge for ${MathFormat.formatVar(targetVar)}")
        }
        return roots.sorted()
    }

    fun buildEvalSteps(expr: String, ctx: EvalContext): List<CalcStep> {
        val out = mutableListOf<CalcStep>()
        val origDisp = MathFormat.displayExprText(expr)
        out.add(CalcStep(label = "Formula", expr = origDisp, raw = expr))

        val root = try { MathEngine.parse(expr) } catch (_: Exception) { return out }

        fun substitute(n: MathNode): MathNode = when (n) {
            is MathNode.Num -> n
            is MathNode.Sym -> when (n.name) {
                "pi", "__pi_const__" -> MathNode.Num(PI)
                "e" -> MathNode.Num(kotlin.math.E)
                "Ans" -> MathNode.Num(ctx.answer)
                "GRAVITY", "__g_const__" -> MathNode.Num(ctx.gravity)
                "i" -> n
                else -> {
                    val v = ctx.values[n.name] ?: if (n.name == "g") ctx.gravity else null
                    if (v != null && v.isFinite()) MathNode.Num(v) else n
                }
            }
            is MathNode.Unary -> MathNode.Unary(n.op, substitute(n.arg))
            is MathNode.Binary -> MathNode.Binary(n.op, substitute(n.left), substitute(n.right))
            is MathNode.Call -> MathNode.Call(n.name, n.args.map(::substitute))
        }

        val subNode = substitute(root)
        val hasTrig = Regex("\\b(sin|cos|tan|asin|acos|atan)\\(").containsMatchIn(expr)
        val angleNote = if (hasTrig) " (${if (ctx.degreeMode) "DEG" else "RAD"})" else ""
        val subStr = MathEngine.nodeToString(subNode)
        val seen = mutableSetOf(origDisp)
        if (seen.add(subStr)) {
            out.add(CalcStep(label = "Substitute$angleNote", expr = subStr, raw = subStr))
        }

        var divZeroHit = false
        fun isConst(n: MathNode): Boolean =
            n is MathNode.Num || (n is MathNode.Unary && n.arg is MathNode.Num)

        fun evalConst(n: MathNode): Double? = try {
            val c = MathEngine.evalNode(n, ctx)
            if (c.isFinite && c.isReal) c.re else { divZeroHit = true; null }
        } catch (_: Exception) {
            divZeroHit = true; null
        }

        fun reduce(n: MathNode, pred: (MathNode) -> Boolean): MathNode = when (n) {
            is MathNode.Num, is MathNode.Sym -> n
            is MathNode.Unary -> {
                val inner = reduce(n.arg, pred)
                if (inner is MathNode.Num) MathNode.Num(if (n.op == '-') -inner.value else inner.value)
                else MathNode.Unary(n.op, inner)
            }
            is MathNode.Call -> {
                val args = n.args.map { reduce(it, pred) }
                val updated = MathNode.Call(n.name, args)
                if (args.all(::isConst) && pred(updated)) {
                    val v = evalConst(updated)
                    if (v != null) MathNode.Num(v) else updated
                } else updated
            }
            is MathNode.Binary -> {
                val l = reduce(n.left, pred)
                val r = reduce(n.right, pred)
                val updated = MathNode.Binary(n.op, l, r)
                if (isConst(l) && isConst(r) && pred(updated)) {
                    if (n.op == '/') {
                        val den = evalConst(r)
                        if (den != null && abs(den) < 1e-12) {
                            divZeroHit = true
                            return updated
                        }
                    }
                    val v = evalConst(updated)
                    if (v != null) MathNode.Num(v) else updated
                } else updated
            }
        }

        var working = subNode
        repeat(2) {
            working = reduce(working) { it is MathNode.Call || (it is MathNode.Binary && it.op == '^') }
            if (divZeroHit) {
                out.add(CalcStep(label = "Undefined", expr = "Division by zero", isWarn = true))
                return out
            }
            val s = MathEngine.nodeToString(working)
            if (seen.add(s) && !isConst(working)) {
                out.add(CalcStep(label = "Powers & Functions", expr = s, raw = s))
            }
        }

        working = reduce(working) { it is MathNode.Binary && (it.op == '*' || it.op == '/') }
        if (divZeroHit) {
            out.add(CalcStep(label = "Undefined", expr = "Division by zero", isWarn = true))
            return out
        }
        val mulStr = MathEngine.nodeToString(working)
        if (seen.add(mulStr) && !isConst(working)) {
            out.add(CalcStep(label = "Simplify Terms", expr = mulStr, raw = mulStr))
        }

        val finalVal = evalConst(root)
        if (divZeroHit || finalVal == null) {
            out.add(CalcStep(label = "Undefined", expr = "Division by zero or invalid domain", isWarn = true))
            return out
        }
        val fmt = MathFormat.fmtNum(finalVal)
        out.add(CalcStep(label = "Answer", expr = fmt, raw = fmt, isFinal = true))
        return out
    }

    fun computeDerivative(expr: String, varName: String, x0: Double, ctx: EvalContext): Double {
        val h = 1e-6 * max(1.0, abs(x0))
        val ast = MathEngine.parse(expr)
        fun f(x: Double): Double {
            val c = MathEngine.evalNode(ast, ctx, mapOf(varName to x))
            return if (c.isFinite && c.isReal) c.re else Double.NaN
        }
        val fp = (f(x0 + h) - f(x0 - h)) / (2.0 * h)
        if (!fp.isFinite()) throw IllegalStateException("Derivative undefined at this point")
        return fp
    }

    fun computeIntegral(
        expr: String,
        varName: String,
        a: Double,
        b: Double,
        ctx: EvalContext,
        n: Int = 400
    ): Double {
        if (a == b) return 0.0
        val ast = MathEngine.parse(expr)
        fun f(x: Double): Double {
            val c = MathEngine.evalNode(ast, ctx, mapOf(varName to x))
            return if (c.isFinite && c.isReal) c.re else Double.NaN
        }
        val h = (b - a) / n
        var sum = f(a) + f(b)
        for (i in 1 until n) {
            val xi = a + i * h
            val v = f(xi)
            if (!v.isFinite()) {
                throw IllegalStateException("Undefined near ${MathFormat.formatVar(varName)} = ${MathFormat.fmtNum(xi, 5)}")
            }
            sum += (if (i % 2 == 0) 2.0 else 4.0) * v
        }
        val res = (h / 3.0) * sum
        if (!res.isFinite()) throw IllegalStateException("Integral did not converge")
        return res
    }

    fun findCubicRoots(a: Double, b: Double, c: Double, d: Double): List<Double> {
        fun f(x: Double) = ((a * x + b) * x + c) * x + d
        val roots = mutableListOf<Double>()
        fun pushUnique(r: Double) {
            if (!r.isFinite()) return
            val clean = if (abs(r) < 1e-9) 0.0 else r
            if (abs(f(clean)) > 1e-4) return
            if (roots.none { abs(it - clean) < 1e-4 }) roots.add(clean)
        }
        var x = -100.0
        while (x < 100.0 && roots.size < 3) {
            val fa = f(x)
            val fb = f(x + 0.25)
            if (abs(fa) < 1e-9) {
                pushUnique(x)
            } else if (fa * fb < 0.0) {
                var lo = x; var hi = x + 0.25; var flo = fa
                for (k in 0 until 55) {
                    val m = 0.5 * (lo + hi)
                    val fm = f(m)
                    if (abs(fm) < 1e-11) { lo = m; hi = m; break }
                    if (flo * fm < 0.0) hi = m else { lo = m; flo = fm }
                }
                pushUnique(0.5 * (lo + hi))
            }
            x += 0.25
        }
        return roots.sorted()
    }

    // Matrix helpers (row-major 2x2 or 3x3)
    fun matAdd(a: Array<DoubleArray>, b: Array<DoubleArray>): Array<DoubleArray> =
        Array(a.size) { r -> DoubleArray(a[r].size) { c -> a[r][c] + b[r][c] } }

    fun matSub(a: Array<DoubleArray>, b: Array<DoubleArray>): Array<DoubleArray> =
        Array(a.size) { r -> DoubleArray(a[r].size) { c -> a[r][c] - b[r][c] } }

    fun matMul(a: Array<DoubleArray>, b: Array<DoubleArray>): Array<DoubleArray> {
        val n = a.size
        return Array(n) { r ->
            DoubleArray(n) { c ->
                var s = 0.0
                for (k in 0 until n) s += a[r][k] * b[k][c]
                s
            }
        }
    }

    fun matTranspose(a: Array<DoubleArray>): Array<DoubleArray> =
        Array(a.size) { r -> DoubleArray(a.size) { c -> a[c][r] } }

    fun matDet(a: Array<DoubleArray>): Double = when (a.size) {
        2 -> a[0][0] * a[1][1] - a[0][1] * a[1][0]
        3 -> a[0][0] * (a[1][1] * a[2][2] - a[1][2] * a[2][1]) -
            a[0][1] * (a[1][0] * a[2][2] - a[1][2] * a[2][0]) +
            a[0][2] * (a[1][0] * a[2][1] - a[1][1] * a[2][0])
        else -> 0.0
    }

    fun matInv(a: Array<DoubleArray>): Array<DoubleArray>? {
        val det = matDet(a)
        if (abs(det) < 1e-12) return null
        return if (a.size == 2) {
            arrayOf(
                doubleArrayOf(a[1][1] / det, -a[0][1] / det),
                doubleArrayOf(-a[1][0] / det, a[0][0] / det)
            )
        } else {
            val res = Array(3) { DoubleArray(3) }
            for (r in 0 until 3) {
                for (c in 0 until 3) {
                    val m = Array(2) { DoubleArray(2) }
                    var mr = 0
                    for (rr in 0 until 3) {
                        if (rr == r) continue
                        var mc = 0
                        for (cc in 0 until 3) {
                            if (cc == c) continue
                            m[mr][mc++] = a[rr][cc]
                        }
                        mr++
                    }
                    val cofactor = (if ((r + c) % 2 == 0) 1.0 else -1.0) * matDet(m)
                    res[c][r] = cofactor / det
                }
            }
            res
        }
    }

    data class VecResult(
        val a: DoubleArray,
        val b: DoubleArray,
        val dot: Double,
        val magA: Double,
        val magB: Double,
        val angle: Double,
        val cross: DoubleArray,
        val sum: DoubleArray
    )

    fun computeVector(a: DoubleArray, b: DoubleArray, degreeMode: Boolean): VecResult {
        var dot = 0.0
        for (i in a.indices) dot += a[i] * b[i]
        val magA = sqrt(a.sumOf { it * it })
        val magB = sqrt(b.sumOf { it * it })
        val cosAng = if (magA > 1e-12 && magB > 1e-12) max(-1.0, min(1.0, dot / (magA * magB))) else Double.NaN
        val ang = if (cosAng.isFinite()) {
            if (degreeMode) acos(cosAng) * 180.0 / PI else acos(cosAng)
        } else Double.NaN
        val a3 = doubleArrayOf(a.getOrElse(0) { 0.0 }, a.getOrElse(1) { 0.0 }, a.getOrElse(2) { 0.0 })
        val b3 = doubleArrayOf(b.getOrElse(0) { 0.0 }, b.getOrElse(1) { 0.0 }, b.getOrElse(2) { 0.0 })
        val cross = doubleArrayOf(
            a3[1] * b3[2] - a3[2] * b3[1],
            a3[2] * b3[0] - a3[0] * b3[2],
            a3[0] * b3[1] - a3[1] * b3[0]
        )
        val sum = DoubleArray(a.size) { i -> a[i] + b[i] }
        return VecResult(a, b, dot, magA, magB, ang, cross, sum)
    }

    fun niceStep(range: Double): Double {
        if (!range.isFinite() || range <= 0.0) return 1.0
        val rough = range / 8.0
        val pow = Math.pow(10.0, kotlin.math.floor(kotlin.math.log10(rough)))
        val frac = rough / pow
        return when {
            frac < 1.5 -> 1.0 * pow
            frac < 3.5 -> 2.0 * pow
            frac < 7.5 -> 5.0 * pow
            else -> 10.0 * pow
        }
    }

    fun det3(
        m11: Double, m12: Double, m13: Double,
        m21: Double, m22: Double, m23: Double,
        m31: Double, m32: Double, m33: Double
    ): Double =
        m11 * (m22 * m33 - m23 * m32) -
            m12 * (m21 * m33 - m23 * m31) +
            m13 * (m21 * m32 - m22 * m31)
}
