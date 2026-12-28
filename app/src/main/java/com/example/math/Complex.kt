package com.example.math

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt

data class Complex(val re: Double, val im: Double = 0.0) {
    val isReal: Boolean get() = abs(im) < 1e-11
    val isFinite: Boolean get() = re.isFinite() && im.isFinite()
    val absValue: Double get() = hypot(re, im)
    val argRad: Double get() = atan2(im, re)

    operator fun plus(o: Complex) = Complex(re + o.re, im + o.im)
    operator fun minus(o: Complex) = Complex(re - o.re, im - o.im)
    operator fun unaryMinus() = Complex(-re, -im)
    operator fun times(o: Complex) = Complex(re * o.re - im * o.im, re * o.im + im * o.re)

    operator fun div(o: Complex): Complex {
        val den = o.re * o.re + o.im * o.im
        if (den == 0.0) return Complex(Double.NaN, Double.NaN)
        return Complex((re * o.re + im * o.im) / den, (im * o.re - re * o.im) / den)
    }

    fun conj() = Complex(re, -im)

    fun sqrtC(): Complex {
        if (isReal && re >= 0.0) return Complex(sqrt(re), 0.0)
        val r = absValue
        val t = argRad / 2.0
        return Complex(sqrt(r) * cos(t), sqrt(r) * sin(t))
    }

    fun pow(expC: Complex): Complex {
        if (isReal && expC.isReal) {
            val a = re
            val b = expC.re
            if (a == 0.0) return if (b == 0.0) ONE else if (b > 0.0) ZERO else Complex(Double.NaN, Double.NaN)
            if (a > 0.0) return Complex(Math.pow(a, b), 0.0)
            // Negative base with integer exponent
            val rounded = Math.round(b).toDouble()
            if (abs(b - rounded) < 1e-10) {
                return Complex(Math.pow(a, rounded), 0.0)
            }
        }
        val r = absValue
        if (r == 0.0) return ZERO
        val logAbs = ln(r)
        val theta = argRad
        val realPart = expC.re * logAbs - expC.im * theta
        val imagPart = expC.re * theta + expC.im * logAbs
        val mag = exp(realPart)
        return Complex(mag * cos(imagPart), mag * sin(imagPart))
    }

    fun sinC(): Complex = Complex(sin(re) * cosh(im), cos(re) * sinh(im))
    fun cosC(): Complex = Complex(cos(re) * cosh(im), -sin(re) * sinh(im))
    fun tanC(): Complex = sinC() / cosC()

    fun lnC(): Complex {
        val r = absValue
        if (r == 0.0) return Complex(Double.NEGATIVE_INFINITY, 0.0)
        return Complex(ln(r), argRad)
    }

    fun expC(): Complex {
        val mag = exp(re)
        return Complex(mag * cos(im), mag * sin(im))
    }

    fun formatRect(prec: Int = 7): String {
        val r = if (abs(re) < 1e-11) 0.0 else re
        val i = if (abs(im) < 1e-11) 0.0 else im
        if (i == 0.0) return MathFormat.fmtNum(r, prec)
        if (r == 0.0) return "${MathFormat.fmtNum(i, prec)}i"
        val sign = if (i >= 0.0) " + " else " − "
        return "${MathFormat.fmtNum(r, prec)}$sign${MathFormat.fmtNum(abs(i), prec)}i"
    }

    fun formatPolar(degreeMode: Boolean): String {
        val r = absValue
        val theta = if (degreeMode) argRad * 180.0 / PI else argRad
        return "${MathFormat.fmtNum(r, 7)} ∠ ${MathFormat.fmtNum(theta, 6)}${if (degreeMode) "°" else " rad"}"
    }

    companion object {
        val ZERO = Complex(0.0, 0.0)
        val ONE = Complex(1.0, 0.0)
        val I = Complex(0.0, 1.0)
        val NAN = Complex(Double.NaN, Double.NaN)
    }
}
