@file:JvmName("Vat")

package billing.core

import korrekt.*

public const val MAX_GROSS: Long = 100_000_000_000L

public enum class VatRate {
    STANDARD, REDUCED, EXEMPT;

    public fun percent(): Int = when (this) {
        STANDARD -> 19
        REDUCED -> 7
        EXEMPT -> 0
    }
}

/** Amounts in cents. */
public sealed interface VatResult
public data class Split(val net: Long, val vat: Long, val rate: VatRate) : VatResult {
    init { require(net >= 0 && vat >= 0) }
}
public data class OutOfRange(val gross: Long) : VatResult

/** Splits a gross price into net and VAT, rounding the VAT to the nearest cent, half a cent up. */
public fun splitGross(gross: Long, rate: VatRate): VatResult {
    // The parts add up to the price on the receipt.
    ensures { r: VatResult -> r !is Split || (r.net + r.vat == gross && r.rate == rate) }
    // The VAT is off by at most half a cent from the exact value gross * p / (100 + p).
    ensures { r: VatResult -> r !is Split || 2 * (r.vat * (100 + rate.percent()) - gross * rate.percent()) <= 100 + rate.percent() }
    ensures { r: VatResult -> r !is Split || 2 * (gross * rate.percent() - r.vat * (100 + rate.percent())) <= 100 + rate.percent() }
    ensures { r: VatResult -> r is OutOfRange == gross !in 0..MAX_GROSS }
    if (gross !in 0..MAX_GROSS) return OutOfRange(gross)
    val whole = 100L + rate.percent()
    val vat = (2 * gross * rate.percent() + whole) / (2 * whole)
    return Split(gross - vat, vat, rate)
}
