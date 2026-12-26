package com.example.glasslauncher.ui.search

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.E
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Supports + - * / ^ % ( ), unary +/-, pi, e, sqrt abs ln log sin cos tan (radians).
 * Returns null unless the input is a real expression (has an operator or a function call),
 * so searching "2048" or "7-zip" never produces a calculator card.
 */
object Calculator {

    fun evaluate(input: String): String? {
        val text = input.lowercase()
            .replace('×', '*').replace('÷', '/').replace('−', '-')
            .filterNot { it.isWhitespace() }
        if (text.isEmpty() || text.length > 64) return null // length cap also bounds recursion depth
        return try {
            val parser = Parser(text)
            val value = parser.parseAll()
            if (!parser.usedOperator || !value.isFinite()) null else format(value)
        } catch (_: ParseError) {
            null
        }
    }

    private fun format(v: Double): String {
        if (abs(v) < 1e-12) return "0"
        val bd = BigDecimal(v).round(MathContext(12)).stripTrailingZeros()
        val a = abs(v)
        return if (a >= 1e15 || a < 1e-6) bd.toString() else bd.toPlainString()
    }

    private class ParseError : RuntimeException()

    private class Parser(private val s: String) {
        private var pos = 0
        var usedOperator = false
            private set

        fun parseAll(): Double {
            val v = expression()
            if (pos != s.length) throw ParseError()
            return v
        }

        private fun peek(): Char = if (pos < s.length) s[pos] else '\u0000'

        private fun eat(c: Char): Boolean {
            if (peek() == c) { pos++; return true }
            return false
        }

        private fun expression(): Double {
            var v = term()
            while (true) {
                v = when {
                    eat('+') -> { usedOperator = true; v + term() }
                    eat('-') -> { usedOperator = true; v - term() }
                    else -> return v
                }
            }
        }

        private fun term(): Double {
            var v = unary()
            while (true) {
                v = when {
                    eat('*') -> { usedOperator = true; v * unary() }
                    eat('/') -> { usedOperator = true; v / unary() }
                    else -> return v
                }
            }
        }

        private fun unary(): Double = when {
            eat('-') -> -unary()
            eat('+') -> unary()
            else -> power()
        }

        // Right-associative: 2^3^2 = 2^(3^2); -2^2 = -(2^2)
        private fun power(): Double {
            val base = postfix()
            return if (eat('^')) { usedOperator = true; base.pow(unary()) } else base
        }

        private fun postfix(): Double {
            var v = primary()
            while (eat('%')) { usedOperator = true; v /= 100.0 }
            return v
        }

        private fun primary(): Double {
            val c = peek()
            return when {
                c.isDigit() || c == '.' -> number()
                c == '(' -> {
                    pos++
                    val v = expression()
                    // Lenient at end of input so "(2+3" still previews while typing.
                    if (!eat(')') && pos < s.length) throw ParseError()
                    v
                }
                c.isLetter() -> identifier()
                else -> throw ParseError()
            }
        }

        private fun number(): Double {
            val start = pos
            while (peek().isDigit() || peek() == '.') pos++
            return s.substring(start, pos).toDoubleOrNull() ?: throw ParseError()
        }

        private fun identifier(): Double {
            val start = pos
            while (peek().isLetter()) pos++
            val name = s.substring(start, pos)
            if (eat('(')) {
                val arg = expression()
                if (!eat(')') && pos < s.length) throw ParseError()
                usedOperator = true
                return when (name) {
                    "sqrt" -> sqrt(arg)
                    "abs" -> abs(arg)
                    "ln" -> ln(arg)
                    "log" -> log10(arg)
                    "sin" -> sin(arg)
                    "cos" -> cos(arg)
                    "tan" -> tan(arg)
                    else -> throw ParseError()
                }
            }
            return when (name) {
                "pi" -> PI
                "e" -> E
                else -> throw ParseError()
            }
        }
    }
}
