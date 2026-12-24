package bank.core
import korrekt.*

sealed interface ClampResult
data class Clamped(val value: Int) : ClampResult
data object EmptyRange : ClampResult

/** Total: usable by any caller. The precondition of the internal function is established by the check. */
fun clamp(x: Int, lo: Int, hi: Int): ClampResult {
    ensures { r: ClampResult -> (r is EmptyRange) == (lo > hi) }
    ensures { r: ClampResult -> r !is Clamped || lo <= r.value && r.value <= hi }
    return if (lo > hi) EmptyRange else Clamped(clampIn(x, lo, hi))
}

internal fun clampIn(x: Int, lo: Int, hi: Int): Int {
    requires { lo <= hi }
    ensures { r: Int -> lo <= r && r <= hi }
    return if (x < lo) lo else if (x > hi) hi else x
}
