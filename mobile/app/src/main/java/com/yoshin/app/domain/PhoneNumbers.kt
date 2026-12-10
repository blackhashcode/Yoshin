package com.yoshin.app.domain

/**
 * Turns what a patient types into the E.164 form the API needs. Accepts "+8801700000001",
 * "8801700000001" and the local form "01700000001" (Bangladesh, the pilot country); spaces and
 * dashes are ignored. Returns null when it cannot be a valid number.
 */
object PhoneNumbers {
    private val e164 = Regex("^\\+[1-9]\\d{7,14}$")
    private const val COUNTRY_CODE = "880"

    fun normalize(input: String): String? {
        val compact = input.filter { it.isDigit() || it == '+' }
        val candidate = when {
            compact.startsWith("+") -> compact
            compact.startsWith(COUNTRY_CODE) -> "+$compact"
            compact.startsWith("0") -> "+$COUNTRY_CODE${compact.drop(1)}"
            else -> return null
        }
        return candidate.takeIf { e164.matches(it) }
    }

    fun isValidPin(pin: String): Boolean = pin.length in 4..6 && pin.all { it.isDigit() }
}
