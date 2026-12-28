package com.example.math

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sqrt

object MathFormat {
    private val PARENS_REGEX = Regex("\\s+")
    private val EQUALS_SPLIT_REGEX = Regex("(?<![=!<>])=(?!=)")
    private val PERCENT_REGEX = Regex("(\\d+(?:\\.\\d+)?)\\s*%")

    fun autoCloseParens(s: String): String {
        var open = 0
        for (c in s) {
            if (c == '(') open++
            else if (c == ')' && open > 0) open--
        }
        return if (open > 0) s + ")".repeat(open) else s
    }

    fun splitEquation(expr: String): Pair<String, String>? {
        val s = expr.trim()
        val parts = s.split(EQUALS_SPLIT_REGEX)
        if (parts.size != 2) return null
        val lhs = parts[0].trim()
        val rhs = parts[1].trim()
        if (lhs.isEmpty() || rhs.isEmpty()) return null
        return lhs to rhs
    }

    fun normalizeExpr(expr: String): String {
        var s = expr
            .replace("θ", "theta")
            .replace("α", "alpha")
            .replace("π", "__pi_const__")
            .replace("𝑔", "g")
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("√", "sqrt")
        s = PERCENT_REGEX.replace(s) { m -> "(${m.groupValues[1]}/100)" }
        if (!EQUALS_SPLIT_REGEX.containsMatchIn(s)) {
            s = autoCloseParens(s)
        }
        return s
    }

    fun formatVar(v: String): String = when (v) {
        "theta" -> "θ"
        "alpha" -> "α"
        else -> v
    }

    fun displayExprText(str: String): String {
        return str
            .replace("__g_const__", "g")
            .replace("GRAVITY", "g")
            .replace("__pi_const__", "π")
            .replace(Regex("\\btheta\\b"), "θ")
            .replace(Regex("\\balpha\\b"), "α")
            .replace(PARENS_REGEX, " ")
            .trim()
    }

    fun prettySymbols(str: String): String {
        return displayExprText(str)
            .replace("*", " × ")
            .replace(" / ", " ÷ ")
            .replace("sqrt(", "√(")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun gcd(a: Long, b: Long): Long {
        var x = abs(a)
        var y = abs(b)
        while (y != 0L) {
            val t = y
            y = x % y
            x = t
        }
        return if (x == 0L) 1L else x
    }

    private data class Rat(val n: Long, val d: Long)

    private fun rationalApprox(x: Double, maxDen: Long = 1000L, tol: Double = 1e-8): Rat? {
        if (!x.isFinite()) return null
        var h1 = 1L; var h2 = 0L; var k1 = 0L; var k2 = 1L
        var b = abs(x)
        for (i in 0 until 20) {
            val a = floor(b).toLong()
            var aux = h1
            h1 = a * h1 + h2
            h2 = aux
            aux = k1
            k1 = a * k1 + k2
            k2 = aux
            if (k1 > maxDen || k1 == 0L) return null
            if (abs(abs(x) - h1.toDouble() / k1.toDouble()) < tol) {
                return Rat(if (x < 0) -h1 else h1, k1)
            }
            val diff = b - a
            if (diff < 1e-12) break
            b = 1.0 / diff
        }
        return null
    }

    fun toFraction(x: Double, maxDen: Long = 10000L): String {
        val r = rationalApprox(x, maxDen, 1e-9) ?: return cleanPrecision(x, 10)
        return if (r.d == 1L) "${r.n}" else "${r.n}/${r.d}"
    }

    private fun extractSquares(n: Long): Pair<Long, Long> {
        var out = 1L
        var inside = n
        var i = 2L
        while (i * i <= inside) {
            while (inside % (i * i) == 0L) {
                out *= i
                inside /= (i * i)
            }
            i++
        }
        return out to inside
    }

    fun toExactSymbolic(x: Double): String? {
        if (!x.isFinite()) return null
        if (abs(x) < 1e-12) return "0"
        val sign = if (x < 0) "−" else ""
        val ax = abs(x)
        val rounded = ax.roundToLong()
        if (abs(ax - rounded.toDouble()) < 1e-9) return "$sign$rounded"
        val r = rationalApprox(ax, 500L, 1e-9)
        if (r != null && r.d > 1L) return "$sign${r.n}/${r.d}"

        val sq = ax * ax
        if (sq <= 1e7) {
            val rq = rationalApprox(sq, 200L, 1e-6)
            if (rq != null && rq.n > 0L && rq.d > 0L) {
                val top = rq.n * rq.d
                val bot = rq.d
                if (top <= 1e8.toLong()) {
                    val (out, inside) = extractSquares(top)
                    if (inside in 2L..5000L) {
                        val g = gcd(out, bot)
                        val num = out / g
                        val den = bot / g
                        val rad = if (num == 1L) "√$inside" else "${num}√$inside"
                        val formatted = if (den == 1L) "$sign$rad" else "$sign($rad)/$den"
                        if (abs(ax - (num * sqrt(inside.toDouble())) / den) < 1e-7) return formatted
                    }
                }
            }
        }

        val piR = rationalApprox(ax / PI, 120L, 1e-8)
        if (piR != null && piR.n > 0L) {
            return when {
                piR.d == 1L -> if (piR.n == 1L) "${sign}π" else "$sign${piR.n}π"
                piR.n == 1L -> "${sign}π/${piR.d}"
                else -> "$sign${piR.n}π/${piR.d}"
            }
        }
        return null
    }

    fun cleanPrecision(n: Double, prec: Int): String {
        if (!n.isFinite()) return "Undefined"
        val clean = if (abs(n) < 1e-13) 0.0 else n
        return try {
            val bd = BigDecimal(clean, MathContext(prec, RoundingMode.HALF_UP)).stripTrailingZeros()
            if (bd.compareTo(BigDecimal.ZERO) == 0) "0" else bd.toPlainString()
        } catch (_: Exception) {
            String.format(Locale.US, "%.${prec.coerceIn(0, 8)}g", clean)
        }
    }

    fun fmtNum(n: Double, prec: Int = 8): String {
        if (!n.isFinite()) return "Undefined"
        val clean = if (abs(n) < 1e-12) 0.0 else n
        if (abs(clean) >= 1e12 || (clean != 0.0 && abs(clean) < 1e-5)) {
            return formatSci(clean, (prec - 2).coerceIn(2, 6))
        }
        return cleanPrecision(clean, prec)
    }

    fun fmtUnit(valNum: Double): String {
        if (!valNum.isFinite()) return "Err"
        if (valNum == 0.0) return "0"
        if (abs(valNum) >= 1e9 || abs(valNum) < 1e-4) {
            return formatSci(valNum, 4)
        }
        return cleanPrecision(valNum, 8)
    }

    private fun formatSci(n: Double, digits: Int): String {
        return String.format(Locale.US, "%.${digits}e", n)
            .replace("e+", " × 10^")
            .replace("e-", " × 10^−")
            .replace("e", " × 10^")
    }

    fun formatResult(
        value: Double,
        mode: Int, // 0=DEC, 1=EXACT, 2=SCI
        fixedDecimals: Boolean,
        decimalPlaces: Int
    ): String {
        if (!value.isFinite()) return "Undefined"
        if (mode == 1) return toExactSymbolic(value) ?: toFraction(value)
        if (mode == 2) return formatSci(value, 5)
        if (fixedDecimals) {
            val dp = decimalPlaces.coerceIn(0, 12)
            if (abs(value) >= 1e21 || (value != 0.0 && abs(value) < Math.pow(10.0, -dp.coerceAtLeast(1).toDouble()))) {
                return formatSci(value, 5)
            }
            return String.format(Locale.US, "%.${dp}f", if (abs(value) < 1e-13) 0.0 else value)
        }
        val clean = if (abs(value) < 1e-13) 0.0 else value
        if (abs(clean) >= 1e12 || (clean != 0.0 && abs(clean) < 1e-6)) {
            return formatSci(clean, 6)
        }
        return cleanPrecision(clean, 11)
    }
}
