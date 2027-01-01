package bank.core
import korrekt.*

data class Flags(val on: Boolean, val big: Long, val small: Int)
fun eq(a: Flags, b: Flags): Boolean { ensures { r: Boolean -> r == (a.on == b.on && a.big == b.big && a.small == b.small) }; return a == b }
fun eqBad(a: Flags, b: Flags): Boolean { ensures { r: Boolean -> r == (a.on == b.on && a.small == b.small) }; return a == b }
fun flip(a: Flags): Flags { ensures { r: Flags -> r.on != a.on && r.big == a.big }; return a.copy(on = !a.on) }
fun flipBad(a: Flags): Flags { ensures { r: Flags -> r == a }; return a.copy(on = !a.on) }
fun sum(a: Flags): Long { ensures { r: Long -> r == a.big + a.small }; return a.big + a.small }
fun sumBad(a: Flags): Long { requires { a.big < 100L && a.big > -100L }; ensures { r: Long -> r == a.big + a.small + 1L }; return a.big + a.small }
