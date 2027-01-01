package bank.core
import korrekt.*

data object Config
sealed interface Cmd
data object Start : Cmd
data object Halt : Cmd
data class Move(val by: Int) : Cmd
fun cmd(c: Cmd): Int { ensures { r: Int -> (r == 0) == (c == Start) }; return when (c) { Start -> 0; Halt -> 1; is Move -> 2 } }
fun cmdBad(c: Cmd): Int { ensures { r: Int -> r < 2 }; return when (c) { Start -> 0; Halt -> 1; is Move -> 2 } }
fun mk(a: Boolean): Cmd { ensures { r: Cmd -> r == Start || r == Halt }; return if (a) Start else Halt }
fun mkBad(a: Boolean): Cmd { ensures { r: Cmd -> r == Start }; return if (a) Start else Halt }
fun isStart(c: Cmd): Boolean { ensures { r: Boolean -> r == (c is Start) }; return c == Start }
fun notBoth(c: Cmd): Boolean { ensures { r: Boolean -> !r }; return c == Start && c == Halt }
fun moveEq(c: Cmd): Boolean { ensures { r: Boolean -> r == (c is Move && c.by == 3) }; return c == Move(3) }
fun moveEqBad(c: Cmd): Boolean { ensures { r: Boolean -> r == (c is Move) }; return c == Move(3) }
