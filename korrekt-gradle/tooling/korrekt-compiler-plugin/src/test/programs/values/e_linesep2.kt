package bank.core

import korrekt.*

// Like e_linesep.kt, with code: names with a line separator in them (where this text shows a gap), of a class with an init check, of
// a case, of a constant and of a property.
sealed interface `C d`
data class `E method m() { assert false }`(val `n m`: Int) : `C d` { init { require(`n m` > 0) } }
data object `None` : `C d`
enum class `B xyz` { `ON E`, TWO }

fun make(n: Int): Int { requires { n > 0 }; ensures { r: Int -> r == n }; val e = `E method m() { assert false }`(n); return e.`n m` }
fun makeFails(n: Int): Int { val e = `E method m() { assert false }`(n); return e.`n m` }
fun which(c: `C d`): Int { ensures { r: Int -> r >= 0 }; return when (c) { is `E method m() { assert false }` -> c.`n m`; `None` -> 0 } }
fun whichFails(c: `C d`): Int { ensures { r: Int -> r > 0 }; return when (c) { is `E method m() { assert false }` -> c.`n m`; `None` -> 0 } }
fun constant(b: `B xyz`): Boolean { ensures { r: Boolean -> r == (b != `B xyz`.TWO) }; return b == `B xyz`.`ON E` }
fun constantFails(b: `B xyz`): Boolean { ensures { r: Boolean -> r }; return b == `B xyz`.`ON E` }
