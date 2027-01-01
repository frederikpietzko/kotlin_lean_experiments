package bank.core
import korrekt.*

sealed interface Step
data class Go(val f: (Int) -> Int, val next: Step) : Step
data class Stop(val n: Int) : Step
fun n(s: Step): Int { decreases { s }; return when (s) { is Go -> n(s.next); is Stop -> 0 } }
