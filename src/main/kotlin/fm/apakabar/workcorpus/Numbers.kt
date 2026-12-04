package fm.apakabar.workcorpus

import java.math.BigDecimal

internal fun Node.whole(): Int {
    val scalar = this as? Node.Scalar
    val number =
        when {
            scalar == null || !scalar.bare -> null
            scalar.json -> exactWhole(scalar.text)
            isPlainDecimal(scalar.text) -> scalar.text.toIntOrNull()
            else -> null
        }
    return number ?: throw WorkCorpus.WorkShapeError.InvalidNumber(place)
}

internal fun Node.fraction(): Double {
    val scalar = this as? Node.Scalar
    val number =
        when {
            scalar == null || !scalar.bare -> null
            scalar.json -> exactJsonNumber(scalar.text)?.let(::representableDouble)
            isPlainFraction(scalar.text) -> scalar.text.toDouble()
            else -> null
        }
    return number?.takeIf { it.isFinite() } ?: throw WorkCorpus.WorkShapeError.InvalidFraction(place)
}

private fun representableDouble(exact: BigDecimal): Double? {
    val value = exact.toDouble()
    return value.takeIf { it.isFinite() && (it == 0.0) == (exact.signum() == 0) }
}

private fun exactJsonNumber(written: String): BigDecimal? =
    written.toBigDecimalOrNull()?.stripTrailingZeros()?.takeIf { it.precision() < JSON_SIGNIFICANT_DIGITS }

private const val JSON_SIGNIFICANT_DIGITS = 38

private fun isPlainFraction(written: String): Boolean {
    val whole = written.substringBefore('.')
    val fraction = written.substringAfter('.', missingDelimiterValue = "")
    val wholeIsPlain = isPlainDecimal(whole) || whole == "-0"
    return wholeIsPlain && ('.' !in written || (fraction.isNotEmpty() && fraction.all { it in '0'..'9' }))
}

internal fun isPlainDecimal(written: String): Boolean {
    val digits = written.removePrefix("-")
    return digits.isNotEmpty() && digits.all { it in '0'..'9' } && (digits[0] != '0' || written == "0")
}

private fun exactWhole(written: String): Int? =
    exactJsonNumber(written)
        ?.takeUnless { it.signum() == 0 && written.startsWith("-") }
        ?.takeIf { it.scale() <= 0 && it in INT_RANGE }
        ?.intValueExact()

private val INT_RANGE = BigDecimal(Int.MIN_VALUE)..BigDecimal(Int.MAX_VALUE)
