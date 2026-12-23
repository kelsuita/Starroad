package com.kelsuita.starroad.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Pure keypad arithmetic engine supporting `0-9`, decimal point (max 2 decimals per operand),
 * chained `+ - × ÷` operators, backspace, clear, and safe divide-by-zero handling.
 */
data class CalculatorState(
    val expression: String = "0",
    val error: Boolean = false,
) {
    val hasPendingOperator: Boolean
        get() {
            val trimmed = expression.trimEnd()
            if (trimmed.isEmpty()) return false
            // Leading minus denotes a negative number rather than a binary operator.
            return trimmed.drop(1).any { it in OPERATORS }
        }

    fun amountCentsOrNull(): Long? {
        if (error) return null
        val evaluated = CalculatorEngine.evaluate(expression) ?: return null
        return runCatching {
            evaluated.setScale(2, RoundingMode.HALF_UP)
                .movePointRight(2)
                .longValueExact()
        }.getOrNull()
    }

    companion object {
        val OPERATORS = setOf('+', '-', '×', '÷')
    }
}

object CalculatorEngine {
    private const val MAX_INTEGER_DIGITS = 10
    private const val MAX_DECIMAL_DIGITS = 2

    fun fromCents(cents: Long): CalculatorState {
        if (cents == 0L) return CalculatorState("0")
        val bd = BigDecimal.valueOf(cents).movePointLeft(2).stripTrailingZeros()
        val text = if (bd.scale() < 0) bd.setScale(0).toPlainString() else bd.toPlainString()
        return CalculatorState(text)
    }

    fun inputDigit(state: CalculatorState, digit: Char): CalculatorState {
        require(digit in '0'..'9')
        if (state.error) return CalculatorState(digit.toString())
        val expr = state.expression
        val lastToken = currentOperand(expr)
        if (lastToken == "0") {
            return state.copy(expression = expr.dropLast(1) + digit)
        }
        val dotIndex = lastToken.indexOf('.')
        if (dotIndex >= 0) {
            val decimals = lastToken.length - dotIndex - 1
            if (decimals >= MAX_DECIMAL_DIGITS) return state
        } else {
            val intDigits = lastToken.trimStart('-').length
            if (intDigits >= MAX_INTEGER_DIGITS) return state
        }
        return state.copy(expression = expr + digit)
    }

    fun inputDecimal(state: CalculatorState): CalculatorState {
        if (state.error) return CalculatorState("0.")
        val expr = state.expression
        if (expr.isEmpty() || expr.last() in CalculatorState.OPERATORS) {
            return state.copy(expression = "${expr}0.")
        }
        val lastToken = currentOperand(expr)
        if ('.' in lastToken) return state
        return state.copy(expression = "$expr.")
    }

    fun inputOperator(state: CalculatorState, op: Char): CalculatorState {
        require(op in CalculatorState.OPERATORS)
        if (state.error) return state
        val expr = state.expression
        if (expr.isEmpty()) return state
        if (expr.last() == '.') {
            return state.copy(expression = expr.dropLast(1) + op)
        }
        if (expr.last() in CalculatorState.OPERATORS) {
            if (expr.length == 1 && expr[0] == '-') return state
            return state.copy(expression = expr.dropLast(1) + op)
        }
        // Keep expression readable by collapsing pending calculation when chaining operators.
        return if (state.hasPendingOperator) {
            val evaluated = evaluate(expr)
                ?: return state.copy(error = true)
            state.copy(expression = formatOperand(evaluated) + op)
        } else {
            state.copy(expression = expr + op)
        }
    }

    fun backspace(state: CalculatorState): CalculatorState {
        if (state.error) return CalculatorState("0")
        val next = state.expression.dropLast(1)
        return CalculatorState(if (next.isEmpty() || next == "-") "0" else next)
    }

    fun clear(): CalculatorState = CalculatorState("0")

    fun equals(state: CalculatorState): CalculatorState {
        if (state.error) return CalculatorState("0")
        val result = evaluate(state.expression) ?: return state.copy(error = true)
        return CalculatorState(formatOperand(result))
    }

    internal fun evaluate(rawExpression: String): BigDecimal? {
        val cleaned = rawExpression.trim()
        if (cleaned.isEmpty()) return BigDecimal.ZERO
        val expr = if (cleaned.last() in CalculatorState.OPERATORS || cleaned.last() == '.') {
            cleaned.dropLast(1)
        } else {
            cleaned
        }
        if (expr.isEmpty() || expr == "-") return BigDecimal.ZERO

        val numbers = mutableListOf<BigDecimal>()
        val ops = mutableListOf<Char>()
        val token = StringBuilder()

        for (i in expr.indices) {
            val c = expr[i]
            val isUnaryMinus = c == '-' && (i == 0 || expr[i - 1] in CalculatorState.OPERATORS)
            if (c in CalculatorState.OPERATORS && !isUnaryMinus) {
                val parsed = token.toString().toBigDecimalOrNull() ?: return null
                numbers += parsed
                ops += c
                token.clear()
            } else {
                token.append(c)
            }
        }
        val lastNum = token.toString().toBigDecimalOrNull() ?: return null
        numbers += lastNum

        if (ops.isEmpty()) return numbers.first()

        // First pass: × and ÷
        val collapsedNums = mutableListOf(numbers[0])
        val collapsedOps = mutableListOf<Char>()
        for (i in ops.indices) {
            val op = ops[i]
            val rhs = numbers[i + 1]
            when (op) {
                '×' -> {
                    val lhs = collapsedNums.removeAt(collapsedNums.lastIndex)
                    collapsedNums += lhs.multiply(rhs, MathContext.DECIMAL128)
                }
                '÷' -> {
                    if (rhs.compareTo(BigDecimal.ZERO) == 0) return null
                    val lhs = collapsedNums.removeAt(collapsedNums.lastIndex)
                    collapsedNums += lhs.divide(rhs, 8, RoundingMode.HALF_UP)
                }
                else -> {
                    collapsedOps += op
                    collapsedNums += rhs
                }
            }
        }

        // Second pass: + and -
        var acc = collapsedNums[0]
        for (i in collapsedOps.indices) {
            acc = if (collapsedOps[i] == '+') acc + collapsedNums[i + 1] else acc - collapsedNums[i + 1]
        }
        return acc
    }

    private fun currentOperand(expr: String): String {
        val lastOpIndex = expr.drop(1).indexOfLast { it in CalculatorState.OPERATORS }
        return if (lastOpIndex >= 0) expr.substring(lastOpIndex + 2) else expr
    }

    private fun formatOperand(value: BigDecimal): String {
        val rounded = value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (rounded.compareTo(BigDecimal.ZERO) == 0) {
            "0"
        } else if (rounded.scale() < 0) {
            rounded.setScale(0).toPlainString()
        } else {
            rounded.toPlainString()
        }
    }
}
