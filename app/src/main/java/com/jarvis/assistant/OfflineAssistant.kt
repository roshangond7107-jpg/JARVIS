package com.jarvis.assistant

import java.text.DecimalFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Small, deterministic tools that run entirely on the phone.
 * Commands are explicit so ordinary conversation is never mistaken for a tool request.
 */
object OfflineAssistant {
    private val numberFormat = DecimalFormat("#,##0.####")

    fun handle(input: String): String? {
        val command = input.trim()
        val lower = command.lowercase(Locale.ROOT)
        return when {
            lower == "offline help" || lower == "offline tools" -> help()
            lower == "time" || lower == "offline time" -> {
                "Local time: " + LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a"))
            }
            lower == "date" || lower == "offline date" -> {
                "Today: " + LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM uuuu", Locale.ENGLISH))
            }
            lower.startsWith("calc ") || lower.startsWith("calculate ") -> {
                val expression = command.substringAfter(' ').trim()
                runCatching {
                    val value = ExpressionParser(expression).parse()
                    "Result: ${numberFormat.format(value)}"
                }.getOrElse { "I couldn't calculate that. Use numbers and +, -, *, /, parentheses." }
            }
            lower.startsWith("convert ") -> convert(command.substring(8).trim())
            else -> null
        }
    }

    private fun help() = """OFFLINE TOOLS — work without internet

• time — current device time
• date — today's date
• calc 125 * (4 + 2) — calculator
• convert 5 km to miles — unit conversion

These tools run on this phone. For open-ended questions, connect an AI backend."""

    private fun convert(raw: String): String {
        val match = Regex(
            """^(-?\\d+(?:\\.\\d+)?)\\s*(km|kilometers?|mi|miles?|kg|kilograms?|lb|lbs|cm|centimeters?|in|inches?|c|°c|f|°f)\\s+to\\s+(km|kilometers?|mi|miles?|kg|kilograms?|lb|lbs|cm|centimeters?|in|inches?|c|°c|f|°f)$""",
            RegexOption.IGNORE_CASE
        ).find(raw) ?: return "Try: convert 5 km to miles, convert 70 kg to lb, or convert 20 c to f."
        val amount = match.groupValues[1].toDouble()
        val from = unit(match.groupValues[2])
        val to = unit(match.groupValues[3])
        val key = setOf(from, to)
        val result = when (key) {
            setOf("km", "mi") -> if (from == "km") amount * 0.621371 else amount / 0.621371
            setOf("kg", "lb") -> if (from == "kg") amount * 2.20462 else amount / 2.20462
            setOf("cm", "in") -> if (from == "cm") amount / 2.54 else amount * 2.54
            setOf("c", "f") -> if (from == "c") amount * 9 / 5 + 32 else (amount - 32) * 5 / 9
            else -> return "That conversion isn't supported yet. Try km/miles, kg/lb, cm/inches, or Celsius/Fahrenheit."
        }
        return "${numberFormat.format(amount)} ${from.uppercase()} = ${numberFormat.format(result)} ${to.uppercase()}"
    }

    private fun unit(value: String): String = when (value.lowercase(Locale.ROOT).trim('°')) {
        "km", "kilometer", "kilometers" -> "km"
        "mi", "mile", "miles" -> "mi"
        "kg", "kilogram", "kilograms" -> "kg"
        "lb", "lbs" -> "lb"
        "cm", "centimeter", "centimeters" -> "cm"
        "in", "inch", "inches" -> "in"
        "c" -> "c"
        "f" -> "f"
        else -> value
    }

    /** Recursive-descent parser; no eval, scripting engine, or network access. */
    private class ExpressionParser(private val source: String) {
        private var index = 0

        fun parse(): Double {
            require(source.isNotBlank() && source.length <= 120) { "Invalid expression" }
            val value = expression()
            whitespace()
            require(index == source.length && value.isFinite()) { "Invalid expression" }
            return value
        }

        private fun expression(): Double {
            var value = term()
            while (true) {
                whitespace()
                value = when (peek()) {
                    '+' -> { index++; value + term() }
                    '-' -> { index++; value - term() }
                    else -> return value
                }
            }
        }

        private fun term(): Double {
            var value = factor()
            while (true) {
                whitespace()
                value = when (peek()) {
                    '*' -> { index++; value * factor() }
                    '/' -> {
                        index++
                        val divisor = factor()
                        require(divisor != 0.0) { "Division by zero" }
                        value / divisor
                    }
                    else -> return value
                }
            }
        }

        private fun factor(): Double {
            whitespace()
            if (peek() == '+') { index++; return factor() }
            if (peek() == '-') { index++; return -factor() }
            if (peek() == '(') {
                index++
                val value = expression()
                whitespace()
                require(peek() == ')') { "Missing closing parenthesis" }
                index++
                return value
            }
            val start = index
            while (peek()?.let { it.isDigit() || it == '.' } == true) index++
            require(index > start) { "Expected a number" }
            return source.substring(start, index).toDouble()
        }

        private fun whitespace() { while (peek()?.isWhitespace() == true) index++ }
        private fun peek(): Char? = source.getOrNull(index)
    }
}
