package com.jarvis.assistant

import java.text.DecimalFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.random.Random
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong
import kotlin.math.pow

/**
 * Small, deterministic tools that run entirely on the phone.
 * Commands are explicit so ordinary conversation is never mistaken for a tool request.
 */
object OfflineAssistant {
    private val numberFormat = DecimalFormat("#,##0.####")

    @Synchronized
    fun handle(input: String): String? {
        val command = input.trim()
        val lower = command.lowercase(Locale.ROOT)
        return when {
            lower == "offline help" || lower == "offline tools" -> help()
            lower in setOf("time", "offline time", "what time is it", "tell me the time", "समय क्या हुआ है", "टाइम क्या हुआ है") -> {
                "Local time: " + LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a"))
            }
            lower in setOf("date", "offline date", "what is the date", "today date", "आज की तारीख क्या है", "आज कौन सी तारीख है") -> {
                "Today: " + LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM uuuu", Locale.ENGLISH))
            }
            lower.startsWith("calc ") || lower.startsWith("calculate ") || lower.startsWith("गणना ") || isInlineArithmeticQuestion(command) -> {
                val expression = when {
                    lower.startsWith("what is ") -> command.substringAfter("what is ", "").trim()
                    else -> command.substringAfter(' ').trim()
                }
                    .replace(Regex("(?i)\\b(plus|add)\\b"), "+")
                    .replace(Regex("(?i)\\b(minus|subtract)\\b"), "-")
                    .replace(Regex("(?i)\\b(times|multiplied by|multiply)\\b"), "*")
                    .replace(Regex("(?i)\\b(divided by|divide by|divide)\\b"), "/")
                    .replace(" गुना ", " * ").replace(" भाग ", " / ").replace(" प्लस ", " + ").replace(" माइनस ", " - ")
                    .replace(Regex("(?i)\\b(jarvis|please)\\b"), "").trim()
                runCatching {
                    val value = ExpressionParser(expression).parse()
                    "Result: ${numberFormat.format(value)}"
                }.getOrElse { "Calculation failed. Try: calculate 450 divided by 9, or calc (25 + 5) * 2." }
            }
            lower in setOf("help", "commands", "what can you do", "offline help", "offline tools") -> help()
            lower.startsWith("convert ") -> convert(command.substring(8).trim())
            lower == "flip coin" || lower == "coin" -> "Coin toss: " + if (Random.nextBoolean()) "Heads" else "Tails"
            lower == "roll dice" || lower == "dice" -> "Dice: ${Random.nextInt(1, 7)}"
            lower.startsWith("roll ") -> roll(command.substringAfter(' ').trim())
            lower.startsWith("random ") -> randomNumber(command.substringAfter(' ').trim())
            lower.startsWith("choose ") -> choose(command.substringAfter(' ').trim())
            lower.startsWith("words ") -> "Words: ${command.substringAfter(' ').trim().split(Regex("\\s+")).count { it.isNotBlank() }}"
            lower.startsWith("chars ") -> "Characters: ${command.substringAfter(' ').length}"
            lower.startsWith("reverse ") -> command.substringAfter(' ').reversed()
            lower.startsWith("uppercase ") -> command.substringAfter(' ').uppercase(Locale.ROOT)
            lower.startsWith("lowercase ") -> command.substringAfter(' ').lowercase(Locale.ROOT)
            lower.startsWith("titlecase ") -> command.substringAfter(' ').trim().split(Regex("\\s+")).joinToString(" ") { it.replaceFirstChar { ch -> ch.titlecase(Locale.ROOT) } }
            lower.startsWith("clean text ") -> command.substringAfter("clean text ", "").trim().replace(Regex("\\s+"), " ")
            lower.startsWith("vowels ") -> "Vowels: ${command.substringAfter(' ').count { it.lowercaseChar() in "aeiou" }}"
            lower.startsWith("palindrome ") -> palindrome(command.substringAfter(' ').trim())
            lower.startsWith("binary ") -> radix(command.substringAfter(' ').trim(), 2)
            lower.startsWith("hex ") -> radix(command.substringAfter(' ').trim(), 16)
            lower.startsWith("decimal ") -> decimal(command.substringAfter(' ').trim())
            lower == "uuid" -> UUID.randomUUID().toString()
            lower.startsWith("weekday ") -> weekday(command.substringAfter(' ').trim())
            lower.startsWith("days until ") -> daysUntil(command.substringAfter("days until ").trim())
            lower.startsWith("leap year ") -> leapYear(command.substringAfter(' ').trim())
            lower.startsWith("percent ") -> percent(command.substringAfter(' ').trim())
            lower.startsWith("average ") -> average(command.substringAfter(' ').trim())
            lower.startsWith("mean ") -> average(command.substringAfter(' ').trim())
            lower.startsWith("prime ") -> prime(command.substringAfter(' ').trim())
            lower.startsWith("factorial ") -> factorial(command.substringAfter(' ').trim())
            lower.startsWith("gcd ") -> commonDivisor(command.substringAfter(' ').trim(), false)
            lower.startsWith("lcm ") -> commonDivisor(command.substringAfter(' ').trim(), true)
            lower.startsWith("discount ") -> discount(command.substringAfter(' ').trim())
            lower.startsWith("tip ") -> tip(command.substringAfter(' ').trim())
            lower.startsWith("simple interest ") -> simpleInterest(command.substringAfter("simple interest ", "").trim())
            lower.startsWith("compound interest ") -> compoundInterest(command.substringAfter("compound interest ", "").trim())
            lower.startsWith("change percent ") -> percentageChange(command.substringAfter("change percent ", "").trim())
            lower.startsWith("percentage ") -> percent(command.substringAfter("percentage ").trim())
            lower.startsWith("square root ") -> squareRoot(command.substringAfter("square root ").trim())
            lower.startsWith("sqrt ") -> squareRoot(command.substringAfter("sqrt ").trim())
            lower.startsWith("square ") -> powerOf(command.substringAfter("square ").trim(), 2)
            lower.startsWith("cube ") -> powerOf(command.substringAfter("cube ").trim(), 3)
            lower.startsWith("power ") -> arbitraryPower(command.substringAfter("power ").trim())
            lower.startsWith("absolute ") || lower.startsWith("abs ") -> absolute(command.substringAfter(' ').trim())
            lower.startsWith("reciprocal ") -> reciprocal(command.substringAfter("reciprocal ").trim())
            lower.startsWith("even or odd ") -> evenOrOdd(command.substringAfter("even or odd ").trim())
            lower.startsWith("table ") -> multiplicationTable(command.substringAfter("table ").trim())
            lower.startsWith("multiplication table ") -> multiplicationTable(command.substringAfter("multiplication table ").trim())
            lower.startsWith("factors ") -> factors(command.substringAfter("factors ").trim())
            else -> null
        }
    }

    private fun help() = """OFFLINE TOOLS — work without internet

• time / “what time is it” — current device time
• date / “आज की तारीख क्या है” — today's date
• calc 125 * (4 + 2) / “calculate 450 divided by 9” — calculator\n• Scientific calc: calc sqrt(81), calc sin(pi / 2), calc log(100), calc 2^8 (trig uses radians)
• help / “what can you do” — show offline commands
• convert 250 cm to m / 750 ml to l / 2 hours to minutes — unit conversion

• flip coin / roll dice / roll 20 — random tools
• random 10 50 — random number in a range
• choose tea | coffee | water — random choice
• words hello world / chars hello / reverse hello — text tools
• uppercase hello / lowercase HELLO / titlecase hello world
• clean text   remove   extra   spaces
• vowels education / palindrome level — text checks
• binary 42 / hex 42 / decimal 101010 — number bases
• uuid — generate a unique ID
• weekday 2026-12-25 / days until 2026-12-25 / leap year 2028
• percent 15 of 240 — percentage calculator\n• average 10 20 30 / prime 97 / factorial 5\n• gcd 24 18 / lcm 24 18 / discount 20 of 500 / tip 10 of 500\n• simple interest 1000 5 2 / compound interest 1000 5 2 — principal, annual rate %, years
• change percent 80 100 — percentage change from old value to new value
• square 12 / cube 5 / sqrt 81 / power 2 10 — number operations
• absolute -25 / reciprocal 4 / even or odd 17
• table 12 / factors 36 — multiplication table and positive factors

These tools run on this phone. For open-ended questions, connect an AI backend."""


    /**
     * Keep "what is ..." conversational unless the remainder is clearly arithmetic.
     * This prevents ordinary questions such as "what is photosynthesis" from being
     * intercepted by the calculator before the conversation and knowledge engines.
     */
    private fun isInlineArithmeticQuestion(command: String): Boolean {
        val lower = command.lowercase(Locale.ROOT)
        if (!lower.startsWith("what is ")) return false
        val expression = lower.substringAfter("what is ")
            .replace(Regex("""\b(multiplied by|divided by|divide by|plus|minus|times|multiply|divide|add|subtract)\b"""), " ")
        return expression.any(Char::isDigit) &&
            expression.all { it.isDigit() || it.isWhitespace() || it in "+-*/^().," }
    }

    private fun convert(raw: String): String {
        val match = Regex(
            """^(-?\d+(?:\.\d+)?)\s*(km|kilometers?|mi|miles?|m|meters?|cm|centimeters?|mm|millimeters?|kg|kilograms?|g|grams?|mg|milligrams?|lb|lbs|l|liters?|ml|milliliters?|s|sec|seconds?|min|minutes?|h|hr|hours?|c|°c|f|°f)\s+to\s+(km|kilometers?|mi|miles?|m|meters?|cm|centimeters?|mm|millimeters?|kg|kilograms?|g|grams?|mg|milligrams?|lb|lbs|l|liters?|ml|milliliters?|s|sec|seconds?|min|minutes?|h|hr|hours?|c|°c|f|°f)$""",
            RegexOption.IGNORE_CASE
        ).find(raw) ?: return "Try: convert 5 km to miles, 250 cm to m, 750 ml to l, or 2 hours to minutes."
        val amount = match.groupValues[1].toDoubleOrNull()
            ?: return "Enter a valid number for conversion."
        if (!amount.isFinite()) return "Enter a finite number for conversion."
        val from = unit(match.groupValues[2])
        val to = unit(match.groupValues[3])
        val length = mapOf("mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0, "mi" to 1609.344)
        val mass = mapOf("mg" to 0.000001, "g" to 0.001, "kg" to 1.0, "lb" to 0.45359237)
        val volume = mapOf("ml" to 0.001, "l" to 1.0)
        val time = mapOf("s" to 1.0, "min" to 60.0, "h" to 3600.0)
        val result = when {
            from in length && to in length -> amount * length.getValue(from) / length.getValue(to)
            from in mass && to in mass -> amount * mass.getValue(from) / mass.getValue(to)
            from in volume && to in volume -> amount * volume.getValue(from) / volume.getValue(to)
            from in time && to in time -> amount * time.getValue(from) / time.getValue(to)
            from == "c" && to == "f" -> amount * 9.0 / 5.0 + 32.0
            from == "f" && to == "c" -> (amount - 32.0) * 5.0 / 9.0
            else -> return "That conversion isn't supported. Use matching length, mass, volume, time, or Celsius/Fahrenheit units."
        }
        if (!result.isFinite()) return "That conversion is outside the supported numeric range."
        return "${numberFormat.format(amount)} ${from.uppercase()} = ${numberFormat.format(result)} ${to.uppercase()}"
    }

    private fun unit(value: String): String = when (value.lowercase(Locale.ROOT).trim('°')) {
        "km", "kilometer", "kilometers" -> "km"
        "mi", "mile", "miles" -> "mi"
        "m", "meter", "meters" -> "m"
        "cm", "centimeter", "centimeters" -> "cm"
        "mm", "millimeter", "millimeters" -> "mm"
        "kg", "kilogram", "kilograms" -> "kg"
        "g", "gram", "grams" -> "g"
        "mg", "milligram", "milligrams" -> "mg"
        "lb", "lbs" -> "lb"
        "l", "liter", "liters" -> "l"
        "ml", "milliliter", "milliliters" -> "ml"
        "s", "sec", "second", "seconds" -> "s"
        "min", "minute", "minutes" -> "min"
        "h", "hr", "hour", "hours" -> "h"
        "c" -> "c"
        "f" -> "f"
        else -> value
    }

    private fun roll(raw: String): String {
        val sides = raw.toIntOrNull() ?: return "Try: roll 20"
        if (sides !in 2..1_000_000) return "Choose between 2 and 1,000,000 sides."
        return "Roll (d$sides): ${Random.nextInt(1, sides + 1)}"
    }

    private fun randomNumber(raw: String): String {
        val tokens = raw.split(Regex("\\s+")).filter { it.isNotBlank() }
        val parts = tokens.map { it.toIntOrNull() }
        if (parts.size != 2 || parts.any { it == null }) return "Try: random 10 50"
        val low = parts[0]!!
        val high = parts[1]!!
        if (low > high) return "The first number must be less than or equal to the second."
        if (high.toLong() - low.toLong() > 2_000_000_000L) return "Range is too large."
        return "Random number: ${Random.nextLong(low.toLong(), high.toLong() + 1L)}"
    }

    private fun choose(raw: String): String {
        val options = raw.split("|").map { it.trim() }.filter { it.isNotEmpty() }
        if (options.size < 2) return "Try: choose tea | coffee | water"
        return "I choose: ${options.random()}"
    }

    private fun average(raw: String): String {
        val tokens = raw.split(Regex("[,\\s|]+")).filter { it.isNotBlank() }
        val values = tokens.map { it.toDoubleOrNull() }
        if (values.size < 2 || values.size > 100 || values.any { it == null || !it.isFinite() }) {
            return "Try: average 12 18 24 or average 12, 18, 24"
        }
        return "Average: ${numberFormat.format(values.filterNotNull().average())} (from ${values.size} values)"
    }

    private fun prime(raw: String): String {
        val n = raw.toLongOrNull() ?: return "Try: prime 97"
        if (n < 0L || n > 1_000_000_000_000L) return "Enter a whole number from 0 to 1,000,000,000,000."
        val isPrime = n >= 2 && (2L..kotlin.math.sqrt(n.toDouble()).toLong()).none { n % it == 0L }
        return if (isPrime) "$n is prime." else "$n is not prime."
    }

    private fun factorial(raw: String): String {
        val n = raw.toIntOrNull() ?: return "Try: factorial 5"
        if (n !in 0..20) return "Enter an integer from 0 to 20 (Long result limit)."
        var result = 1L
        for (value in 2..n) result *= value.toLong()
        return "$n! = $result"
    }

    private fun commonDivisor(raw: String, leastCommon: Boolean): String {
        val parts = raw.split(Regex("[,\\s|]+")).mapNotNull { it.toLongOrNull() }
        if (parts.size != 2) return if (leastCommon) "Try: lcm 12 18" else "Try: gcd 12 18"
        if (parts.any { it == Long.MIN_VALUE }) return "Use integers within the supported signed 64-bit range, excluding -9,223,372,036,854,775,808."
        var a = kotlin.math.abs(parts[0])
        var b = kotlin.math.abs(parts[1])
        val originalA = a
        val originalB = b
        while (b != 0L) { val remainder = a % b; a = b; b = remainder }
        if (!leastCommon) return "GCD: $a"
        if (a == 0L) return "LCM: 0"
        val value = runCatching { Math.multiplyExact(originalA / a, originalB) }.getOrNull()
            ?: return "LCM is outside the supported 64-bit integer range."
        return "LCM: $value"
    }

    private fun discount(raw: String): String {
        val match = Regex("^(-?\\d+(?:\\.\\d+)?)\\s+of\\s+(-?\\d+(?:\\.\\d+)?)$", RegexOption.IGNORE_CASE).find(raw)
            ?: return "Try: discount 20 of 500"
        val rate = match.groupValues[1].toDouble()
        val price = match.groupValues[2].toDouble()
        if (rate !in 0.0..100.0 || price < 0.0) return "Use a discount from 0 to 100% and a non-negative price."
        val saved = price * rate / 100.0
        return "Discount: ${numberFormat.format(saved)} | Final price: ${numberFormat.format(price - saved)}"
    }

    private fun tip(raw: String): String {
        val match = Regex("^(-?\\d+(?:\\.\\d+)?)\\s+of\\s+(-?\\d+(?:\\.\\d+)?)$", RegexOption.IGNORE_CASE).find(raw)
            ?: return "Try: tip 10 of 500"
        val rate = match.groupValues[1].toDouble()
        val bill = match.groupValues[2].toDouble()
        if (rate !in 0.0..100.0 || bill < 0.0) return "Use a tip percentage from 0 to 100 and a non-negative bill."
        val amount = bill * rate / 100.0
        return "Tip: ${numberFormat.format(amount)} | Total: ${numberFormat.format(bill + amount)}"
    }

    private fun simpleInterest(raw: String): String {
        val tokens = raw.split(Regex("[,\\s|]+")).filter { it.isNotBlank() }
        val parts = tokens.map { it.toDoubleOrNull() }
        if (parts.size != 3 || parts.any { it == null || !it.isFinite() || it < 0.0 }) {
            return "Try: simple interest 1000 5 2 (principal, annual rate %, years)"
        }
        val values = parts.filterNotNull()
        val interest = values[0] * values[1] * values[2] / 100.0
        val total = values[0] + interest
        if (!interest.isFinite() || !total.isFinite()) return "That result is too large to calculate safely."
        return "Simple interest: ${numberFormat.format(interest)} | Total amount: ${numberFormat.format(total)}"
    }

    private fun compoundInterest(raw: String): String {
        val tokens = raw.split(Regex("[,\\s|]+")).filter { it.isNotBlank() }
        val parts = tokens.map { it.toDoubleOrNull() }
        if (parts.size != 3 || parts.any { it == null || !it.isFinite() || it < 0.0 }) {
            return "Try: compound interest 1000 5 2 (principal, annual rate %, years)"
        }
        val values = parts.filterNotNull()
        val amount = values[0] * (1.0 + values[1] / 100.0).pow(values[2])
        val interest = amount - values[0]
        if (!amount.isFinite() || !interest.isFinite()) return "That result is too large to calculate safely."
        return "Compound interest: ${numberFormat.format(interest)} | Total amount: ${numberFormat.format(amount)}"
    }

    private fun percentageChange(raw: String): String {
        val tokens = raw.split(Regex("[,\\s|]+")).filter { it.isNotBlank() }
        val parts = tokens.map { it.toDoubleOrNull() }
        if (parts.size != 2 || parts.any { it == null || !it.isFinite() } || parts.firstOrNull() == 0.0) {
            return "Try: change percent 80 100 (old value, new value; old value cannot be zero)"
        }
        val values = parts.filterNotNull()
        val change = (values[1] - values[0]) / kotlin.math.abs(values[0]) * 100.0
        if (!change.isFinite()) return "That result is too large to calculate safely."
        val direction = when {
            change > 0.0 -> "increase"
            change < 0.0 -> "decrease"
            else -> "no change"
        }
        return "Percentage change: ${numberFormat.format(kotlin.math.abs(change))}% $direction"
    }

    private fun powerOf(raw: String, exponent: Int): String {
        val value = raw.toDoubleOrNull() ?: return "Enter one number, for example: square 12"
        if (!value.isFinite()) return "Enter a finite number."
        val result = value.pow(exponent)
        return if (result.isFinite()) "Result: ${numberFormat.format(result)}" else "That result is too large to calculate safely."
    }

    private fun squareRoot(raw: String): String {
        val value = raw.toDoubleOrNull() ?: return "Try: sqrt 81"
        if (!value.isFinite() || value < 0.0) return "Enter a non-negative finite number."
        return "Square root: ${numberFormat.format(kotlin.math.sqrt(value))}"
    }

    private fun arbitraryPower(raw: String): String {
        val tokens = raw.split(Regex("[,\\s|]+")).filter { it.isNotBlank() }
        val values = tokens.map { it.toDoubleOrNull() }
        if (values.size != 2 || values.any { it == null || !it.isFinite() }) return "Try: power 2 10 (base, exponent)"
        val numbers = values.filterNotNull()
        val result = numbers[0].pow(numbers[1])
        return if (result.isFinite()) "Result: ${numberFormat.format(result)}" else "That result is outside the supported numeric range."
    }

    private fun absolute(raw: String): String {
        val value = raw.toDoubleOrNull() ?: return "Try: absolute -25"
        if (!value.isFinite()) return "Enter a finite number."
        return "Absolute value: ${numberFormat.format(kotlin.math.abs(value))}"
    }

    private fun reciprocal(raw: String): String {
        val value = raw.toDoubleOrNull() ?: return "Try: reciprocal 4"
        if (!value.isFinite() || value == 0.0) return "Enter a non-zero finite number."
        return "Reciprocal: ${numberFormat.format(1.0 / value)}"
    }

    private fun evenOrOdd(raw: String): String {
        val value = raw.toLongOrNull() ?: return "Try: even or odd 17"
        return if (value % 2L == 0L) "$value is even." else "$value is odd."
    }

    private fun multiplicationTable(raw: String): String {
        val value = raw.toLongOrNull() ?: return "Try: table 12"
        if (value !in -1_000_000L..1_000_000L) return "Choose a whole number between -1,000,000 and 1,000,000."
        return (1..10).joinToString("\n") { "$value × $it = ${value * it}" }
    }

    private fun factors(raw: String): String {
        val value = raw.toLongOrNull() ?: return "Try: factors 36"
        if (value !in 1L..1_000_000_000L) return "Enter a positive integer from 1 to 1,000,000,000."
        val result = mutableListOf<Long>()
        var divisor = 1L
        while (divisor * divisor <= value) {
            if (value % divisor == 0L) {
                result.add(divisor)
                if (divisor != value / divisor) result.add(value / divisor)
            }
            divisor++
        }
        return "Factors of $value: ${result.sorted().joinToString(", ")}"
    }

    private fun palindrome(raw: String): String {
        val normalized = raw.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
        if (normalized.isBlank()) return "Add some text after 'palindrome'."
        return if (normalized == normalized.reversed()) "Yes — that's a palindrome." else "No — that's not a palindrome."
    }

    private fun radix(raw: String, base: Int): String {
        val value = raw.toLongOrNull() ?: return "Enter a whole number, for example: ${if (base == 2) "binary" else "hex"} 42"
        return if (base == 2) "Binary: ${value.toString(2)}" else "Hex: ${value.toString(16).uppercase(Locale.ROOT)}"
    }

    private fun decimal(raw: String): String {
        val value = raw.toLongOrNull(2) ?: return "Try: decimal 101010"
        return "Decimal: $value"
    }

    private fun weekday(raw: String): String = runCatching {
        "Weekday: " + LocalDate.parse(raw).format(DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH))
    }.getOrElse { "Use date format YYYY-MM-DD, for example: weekday 2026-12-25" }

    private fun daysUntil(raw: String): String = runCatching {
        val days = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(raw))
        when {
            days > 0 -> "$days days to go."
            days == 0L -> "That's today."
            else -> "${-days} days have passed."
        }
    }.getOrElse { "Use date format YYYY-MM-DD, for example: days until 2026-12-25" }

    private fun leapYear(raw: String): String {
        val year = raw.toIntOrNull() ?: return "Try: leap year 2028"
        if (year !in 1..9999) return "Enter a year from 1 to 9999."
        return if (java.time.Year.isLeap(year.toLong())) "$year is a leap year." else "$year is not a leap year."
    }

    private fun percent(raw: String): String {
        val match = Regex("^(-?\\d+(?:\\.\\d+)?)\\s+of\\s+(-?\\d+(?:\\.\\d+)?)$", RegexOption.IGNORE_CASE).find(raw)
            ?: return "Try: percent 15 of 240"
        val rate = match.groupValues[1].toDouble()
        val total = match.groupValues[2].toDouble()
        return "Result: ${numberFormat.format(total * rate / 100.0)}"
    }

    /** Safe recursive-descent scientific expression parser; never evaluates arbitrary code. */
    private class ExpressionParser(private val source: String) {
        private var index = 0

        fun parse(): Double {
            require(source.isNotBlank() && source.length <= 160) { "Invalid expression" }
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
            var value = unary()
            while (true) {
                whitespace()
                value = when (peek()) {
                    '*' -> { index++; value * unary() }
                    '/' -> {
                        index++
                        val divisor = unary()
                        require(divisor != 0.0) { "Division by zero" }
                        value / divisor
                    }
                    else -> return value
                }
            }
        }

        private fun unary(): Double {
            whitespace()
            if (peek() == '+') { index++; return unary() }
            if (peek() == '-') { index++; return -unary() }
            return power()
        }

        private fun power(): Double {
            val base = primary()
            whitespace()
            if (peek() == '^') {
                index++
                return base.pow(unary())
            }
            return base
        }

        private fun primary(): Double {
            whitespace()
            if (peek() == '(') {
                index++
                val value = expression()
                whitespace()
                require(peek() == ')') { "Missing closing parenthesis" }
                index++
                return value
            }
            if (peek()?.isLetter() == true) {
                val start = index
                while (peek()?.isLetter() == true) index++
                val name = source.substring(start, index).lowercase(Locale.ROOT)
                if (name == "pi") return Math.PI
                if (name == "e") return Math.E
                whitespace()
                require(peek() == '(') { "Use $name(value), for example sqrt(81)." }
                index++
                val argument = expression()
                whitespace()
                require(peek() == ')') { "Missing closing parenthesis after $name" }
                index++
                return when (name) {
                    "sqrt" -> { require(argument >= 0.0); kotlin.math.sqrt(argument) }
                    "sin" -> kotlin.math.sin(argument)
                    "cos" -> kotlin.math.cos(argument)
                    "tan" -> kotlin.math.tan(argument)
                    "asin" -> kotlin.math.asin(argument)
                    "acos" -> kotlin.math.acos(argument)
                    "atan" -> kotlin.math.atan(argument)
                    "ln" -> { require(argument > 0.0); kotlin.math.ln(argument) }
                    "log" -> { require(argument > 0.0); kotlin.math.log10(argument) }
                    "abs" -> kotlin.math.abs(argument)
                    "exp" -> kotlin.math.exp(argument)
                    else -> throw IllegalArgumentException("Unknown function: $name")
                }
            }
            val start = index
            while (peek()?.let { it.isDigit() || it == '.' } == true) index++
            require(index > start) { "Expected a number or function" }
            return source.substring(start, index).toDouble()
        }

        private fun whitespace() { while (peek()?.isWhitespace() == true) index++ }
        private fun peek(): Char? = source.getOrNull(index)
    }
}
