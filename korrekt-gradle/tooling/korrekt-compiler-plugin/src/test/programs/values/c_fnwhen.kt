package bank.core
import korrekt.*

sealed interface Step
data class Go(val f: (Int) -> Int) : Step
data class Stop(val n: Int) : Step
fun n(s: Step): Int { ensures { r: Int -> r >= 0 }; return when (s) { is Go -> 0; is Stop -> if (s.n < 0) 0 else s.n } }
