package com.example.math

import kotlin.math.E
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

class TrigUndefinedError(message: String, val diag: String) : Exception(message)

data class EvalContext(
    val values: Map<String, Double> = emptyMap(),
    val answer: Double = 0.0,
    val degreeMode: Boolean = true,
    val gravity: Double = 9.80665
)

sealed class MathNode {
    data class Num(val value: Double) : MathNode()
    data class Sym(val name: String) : MathNode()
    data class Unary(val op: Char, val arg: MathNode) : MathNode()
    data class Binary(val op: Char, val left: MathNode, val right: MathNode) : MathNode()
    data class Call(val name: String, val args: List<MathNode>) : MathNode()
}

object MathEngine {
    val FUNCTIONS = setOf(
        "sin", "cos", "tan", "asin", "acos", "atan",
        "sec", "csc", "cot", "sinh", "cosh", "tanh",
        "sqrt", "cbrt", "abs", "log", "ln", "exp",
        "floor", "ceil", "round", "min", "max", "sign"
    )

    val CONSTANTS = setOf("pi", "e", "i", "Ans", "GRAVITY", "__g_const__", "__pi_const__")

    private enum class TokType { NUM, IDENT, OP, LPAREN, RPAREN, COMMA, EOF }
    private data class Token(val type: TokType, val text: String)

    private fun tokenize(raw: String): List<Token> {
        val s = MathFormat.normalizeExpr(raw)
        val out = mutableListOf<Token>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == '.' -> {
                    val start = i
                    while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                    // Scientific notation e.g. 1.6e-19 or 6.02E23
                    if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                        val look = i + 1
                        val hasSign = look < s.length && (s[look] == '+' || s[look] == '-')
                        val digitStart = if (hasSign) look + 1 else look
                        if (digitStart < s.length && s[digitStart].isDigit()) {
                            i = digitStart
                            while (i < s.length && s[i].isDigit()) i++
                        }
                    }
                    out.add(Token(TokType.NUM, s.substring(start, i)))
                }
                c.isLetter() || c == '_' -> {
                    val start = i
                    while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '_')) i++
                    out.add(Token(TokType.IDENT, s.substring(start, i)))
                }
                c == '(' -> { out.add(Token(TokType.LPAREN, "(")); i++ }
                c == ')' -> { out.add(Token(TokType.RPAREN, ")")); i++ }
                c == ',' -> { out.add(Token(TokType.COMMA, ",")); i++ }
                c == '+' || c == '-' || c == '*' || c == '/' || c == '^' -> {
                    out.add(Token(TokType.OP, c.toString())); i++
                }
                else -> throw IllegalArgumentException("Unexpected symbol '$c'")
            }
        }
        // Insert implicit multiplication tokens: 2x, 2(x), (a)(b), (a)x, x(, 3sin(x)
        val withImplicit = mutableListOf<Token>()
        for (idx in out.indices) {
            val cur = out[idx]
            if (idx > 0) {
                val prev = out[idx - 1]
                val prevEndsVal = prev.type == TokType.NUM || prev.type == TokType.RPAREN ||
                    (prev.type == TokType.IDENT && prev.text !in FUNCTIONS)
                val curStartsVal = cur.type == TokType.NUM || cur.type == TokType.LPAREN || cur.type == TokType.IDENT
                if (prevEndsVal && curStartsVal) {
                    withImplicit.add(Token(TokType.OP, "*"))
                }
            }
            withImplicit.add(cur)
        }
        withImplicit.add(Token(TokType.EOF, ""))
        return withImplicit
    }

    private class Parser(private val tokens: List<Token>) {
        private var pos = 0
        private fun peek(): Token = tokens[pos]
        private fun next(): Token = tokens[pos++]

        fun parseExpression(): MathNode {
            val node = parseAddSub()
            if (peek().type != TokType.EOF) {
                throw IllegalArgumentException("Unexpected '${peek().text}'")
            }
            return node
        }

        private fun parseAddSub(): MathNode {
            var left = parseMulDiv()
            while (peek().type == TokType.OP && (peek().text == "+" || peek().text == "-")) {
                val op = next().text[0]
                left = MathNode.Binary(op, left, parseMulDiv())
            }
            return left
        }

        private fun parseMulDiv(): MathNode {
            var left = parseUnary()
            while (peek().type == TokType.OP && (peek().text == "*" || peek().text == "/")) {
                val op = next().text[0]
                left = MathNode.Binary(op, left, parseUnary())
            }
            return left
        }

        private fun parseUnary(): MathNode {
            if (peek().type == TokType.OP && (peek().text == "+" || peek().text == "-")) {
                val op = next().text[0]
                return MathNode.Unary(op, parseUnary())
            }
            return parsePower()
        }

        private fun parsePower(): MathNode {
            val base = parsePrimary()
            if (peek().type == TokType.OP && peek().text == "^") {
                next()
                // Right-associative power, allow unary sign in exponent (e.g. 2^-3, e^-x)
                val exp = parseUnary()
                return MathNode.Binary('^', base, exp)
            }
            return base
        }

        private fun parsePrimary(): MathNode {
            val tok = peek()
            return when (tok.type) {
                TokType.NUM -> {
                    next()
                    val v = tok.text.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number '${tok.text}'")
                    MathNode.Num(v)
                }
                TokType.IDENT -> {
                    next()
                    if (tok.text in FUNCTIONS && peek().type == TokType.LPAREN) {
                        next()
                        val args = mutableListOf<MathNode>()
                        if (peek().type != TokType.RPAREN) {
                            args.add(parseAddSub())
                            while (peek().type == TokType.COMMA) {
                                next()
                                args.add(parseAddSub())
                            }
                        }
                        if (peek().type != TokType.RPAREN) {
                            throw IllegalArgumentException("Missing ')'")
                        }
                        next()
                        MathNode.Call(tok.text, args)
                    } else {
                        MathNode.Sym(tok.text)
                    }
                }
                TokType.LPAREN -> {
                    next()
                    val inner = parseAddSub()
                    if (peek().type != TokType.RPAREN) {
                        throw IllegalArgumentException("Missing ')'")
                    }
                    next()
                    inner
                }
                else -> throw IllegalArgumentException("Incomplete expression")
            }
        }
    }

    fun parse(expr: String): MathNode = Parser(tokenize(expr)).parseExpression()

    fun getVariables(expr: String): List<String> {
        val node = parse(expr)
        val vars = linkedSetOf<String>()
        fun walk(n: MathNode) {
            when (n) {
                is MathNode.Num -> Unit
                is MathNode.Sym -> if (n.name !in FUNCTIONS && n.name !in CONSTANTS) vars.add(n.name)
                is MathNode.Unary -> walk(n.arg)
                is MathNode.Binary -> { walk(n.left); walk(n.right) }
                is MathNode.Call -> n.args.forEach(::walk)
            }
        }
        walk(node)
        return vars.toList()
    }

    private fun normDeg(x: Double): Double {
        var d = ((x % 360.0) + 360.0) % 360.0
        if (abs(d - 360.0) < 1e-10) d = 0.0
        return d
    }

    private fun exactSinDeg(d: Double): Double? {
        val zeros = doubleArrayOf(0.0, 180.0)
        val halves = doubleArrayOf(30.0, 150.0)
        val negHalves = doubleArrayOf(210.0, 330.0)
        if (zeros.any { abs(d - it) < 1e-10 }) return 0.0
        if (halves.any { abs(d - it) < 1e-10 }) return 0.5
        if (negHalves.any { abs(d - it) < 1e-10 }) return -0.5
        if (abs(d - 90.0) < 1e-10) return 1.0
        if (abs(d - 270.0) < 1e-10) return -1.0
        if (abs(d - 45.0) < 1e-10 || abs(d - 135.0) < 1e-10) return sqrt(0.5)
        if (abs(d - 225.0) < 1e-10 || abs(d - 315.0) < 1e-10) return -sqrt(0.5)
        if (abs(d - 60.0) < 1e-10 || abs(d - 120.0) < 1e-10) return sqrt(3.0) / 2.0
        if (abs(d - 240.0) < 1e-10 || abs(d - 300.0) < 1e-10) return -sqrt(3.0) / 2.0
        return null
    }

    private fun exactCosDeg(d: Double): Double? = exactSinDeg(normDeg(d + 90.0))

    fun sinAngle(x: Double, degreeMode: Boolean): Double {
        val deg = if (degreeMode) normDeg(x) else normDeg(x * 180.0 / PI)
        exactSinDeg(deg)?.let { return it }
        val v = sin(if (degreeMode) x * PI / 180.0 else x)
        return if (abs(v) < 1e-14) 0.0 else v
    }

    fun cosAngle(x: Double, degreeMode: Boolean): Double {
        val deg = if (degreeMode) normDeg(x) else normDeg(x * 180.0 / PI)
        exactCosDeg(deg)?.let { return it }
        val v = cos(if (degreeMode) x * PI / 180.0 else x)
        return if (abs(v) < 1e-14) 0.0 else v
    }

    fun tanAngle(x: Double, degreeMode: Boolean): Double {
        val deg = if (degreeMode) normDeg(x) else normDeg(x * 180.0 / PI)
        if (abs(deg - 90.0) < 1e-10 || abs(deg - 270.0) < 1e-10) {
            throw TrigUndefinedError("Undefined", if (abs(deg - 90.0) < 1e-10) "sin/cos = 1/0" else "sin/cos = −1/0")
        }
        val s = sinAngle(x, degreeMode)
        val c = cosAngle(x, degreeMode)
        if (abs(c) < 1e-14) throw TrigUndefinedError("Undefined", "Division by 0")
        val v = s / c
        return if (abs(v) < 1e-14) 0.0 else v
    }

    fun evalNode(node: MathNode, ctx: EvalContext, extra: Map<String, Double> = emptyMap()): Complex {
        return when (node) {
            is MathNode.Num -> Complex(node.value, 0.0)
            is MathNode.Sym -> when (node.name) {
                "pi", "__pi_const__" -> Complex(PI, 0.0)
                "e" -> Complex(E, 0.0)
                "i" -> Complex.I
                "Ans" -> Complex(ctx.answer, 0.0)
                "GRAVITY", "__g_const__" -> Complex(ctx.gravity, 0.0)
                else -> {
                    val v = extra[node.name] ?: ctx.values[node.name]
                        ?: if (node.name == "g") ctx.gravity else null
                        ?: throw IllegalArgumentException("Unset variable ${MathFormat.formatVar(node.name)}")
                    Complex(v, 0.0)
                }
            }
            is MathNode.Unary -> {
                val a = evalNode(node.arg, ctx, extra)
                if (node.op == '-') -a else a
            }
            is MathNode.Binary -> {
                val l = evalNode(node.left, ctx, extra)
                val r = evalNode(node.right, ctx, extra)
                when (node.op) {
                    '+' -> l + r
                    '-' -> l - r
                    '*' -> l * r
                    '/' -> {
                        if (r.isReal && abs(r.re) < 1e-15) throw ArithmeticException("Division by zero")
                        l / r
                    }
                    '^' -> l.pow(r)
                    else -> throw IllegalArgumentException("Unknown op ${node.op}")
                }
            }
            is MathNode.Call -> {
                val a = node.args.map { evalNode(it, ctx, extra) }
                if (a.isEmpty()) throw IllegalArgumentException("${node.name}() needs an argument")
                val x = a[0]
                when (node.name) {
                    "sin" -> if (x.isReal) Complex(sinAngle(x.re, ctx.degreeMode)) else x.sinC()
                    "cos" -> if (x.isReal) Complex(cosAngle(x.re, ctx.degreeMode)) else x.cosC()
                    "tan" -> if (x.isReal) Complex(tanAngle(x.re, ctx.degreeMode)) else x.tanC()
                    "sec" -> {
                        val c = if (x.isReal) cosAngle(x.re, ctx.degreeMode) else return Complex.ONE / x.cosC()
                        if (abs(c) < 1e-14) throw TrigUndefinedError("Undefined", "1/cos = 1/0")
                        Complex(1.0 / c)
                    }
                    "csc" -> {
                        val s = if (x.isReal) sinAngle(x.re, ctx.degreeMode) else return Complex.ONE / x.sinC()
                        if (abs(s) < 1e-14) throw TrigUndefinedError("Undefined", "1/sin = 1/0")
                        Complex(1.0 / s)
                    }
                    "cot" -> {
                        val s = sinAngle(x.re, ctx.degreeMode)
                        val c = cosAngle(x.re, ctx.degreeMode)
                        if (abs(s) < 1e-14) throw TrigUndefinedError("Undefined", "cos/sin = 1/0")
                        Complex(if (abs(c / s) < 1e-14) 0.0 else c / s)
                    }
                    "asin" -> {
                        val v = asin(x.re)
                        Complex(if (ctx.degreeMode) v * 180.0 / PI else v)
                    }
                    "acos" -> {
                        val v = acos(x.re)
                        Complex(if (ctx.degreeMode) v * 180.0 / PI else v)
                    }
                    "atan" -> {
                        val v = atan(x.re)
                        Complex(if (ctx.degreeMode) v * 180.0 / PI else v)
                    }
                    "sinh" -> Complex(sinh(x.re))
                    "cosh" -> Complex(cosh(x.re))
                    "tanh" -> Complex(tanh(x.re))
                    "sqrt" -> x.sqrtC()
                    "cbrt" -> Complex(cbrt(x.re))
                    "abs" -> Complex(x.absValue)
                    "log" -> Complex(log10(x.re))
                    "ln" -> if (x.isReal && x.re > 0) Complex(ln(x.re)) else x.lnC()
                    "exp" -> if (x.isReal) Complex(exp(x.re)) else x.expC()
                    "floor" -> Complex(floor(x.re))
                    "ceil" -> Complex(ceil(x.re))
                    "round" -> Complex(round(x.re))
                    "sign" -> Complex(sign(x.re))
                    "min" -> Complex(a.minOf { it.re })
                    "max" -> Complex(a.maxOf { it.re })
                    else -> throw IllegalArgumentException("Unknown function ${node.name}")
                }
            }
        }
    }

    fun evaluate(expr: String, ctx: EvalContext, extra: Map<String, Double> = emptyMap()): Complex {
        return evalNode(parse(expr), ctx, extra)
    }

    fun evaluateReal(expr: String, ctx: EvalContext, extra: Map<String, Double> = emptyMap()): Double {
        return try {
            val res = evaluate(expr, ctx, extra)
            if (res.isFinite && res.isReal) res.re else Double.NaN
        } catch (_: Exception) {
            Double.NaN
        }
    }

    fun compileForGraph(expr: String, varName: String, ctx: EvalContext): ((Double) -> Double)? {
        return try {
            val ast = parse(expr)
            val map = HashMap<String, Double>(1)
            val fn: (Double) -> Double = { x ->
                try {
                    map[varName] = x
                    val c = evalNode(ast, ctx, map)
                    if (c.isFinite && c.isReal) c.re else Double.NaN
                } catch (_: Exception) {
                    Double.NaN
                }
            }
            fn
        } catch (_: Exception) {
            null
        }
    }

    fun nodeToString(n: MathNode): String {
        return when (n) {
            is MathNode.Num -> MathFormat.fmtNum(n.value, 8)
            is MathNode.Sym -> MathFormat.formatVar(n.name)
            is MathNode.Unary -> "${n.op}${wrapIfComplex(n.arg)}"
            is MathNode.Binary -> {
                val l = if (n.left is MathNode.Binary && prec(n.left.op) < prec(n.op)) "(${nodeToString(n.left)})" else nodeToString(n.left)
                val r = if (n.right is MathNode.Binary && prec(n.right.op) <= prec(n.op)) "(${nodeToString(n.right)})" else nodeToString(n.right)
                when (n.op) {
                    '^' -> "$l^$r"
                    '*' -> "$l × $r"
                    '/' -> "$l / $r"
                    else -> "$l ${if (n.op == '-') '−' else '+'} $r"
                }
            }
            is MathNode.Call -> "${n.name}(${n.args.joinToString(", ") { nodeToString(it) }})"
        }
    }

    private fun wrapIfComplex(n: MathNode): String =
        if (n is MathNode.Binary) "(${nodeToString(n)})" else nodeToString(n)

    private fun prec(op: Char): Int = when (op) {
        '+', '-' -> 1
        '*', '/' -> 2
        '^' -> 3
        else -> 0
    }
}
