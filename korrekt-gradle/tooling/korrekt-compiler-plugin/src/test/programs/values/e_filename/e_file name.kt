package bank.core

import korrekt.*

// The defect of e_linesep.kt again: the NAME OF THIS FILE has a line separator in it (U+2028, between "e_file" and "name"), so no label of a
// check in it is one that the tree layer or the Lean checker can read. The Lean backend reports every failed check of such a file
// as an obligation of its function; the Viper backend ended with an exception.
data class Pos(val n: Int) { init { require(n > 0) } }
fun up(x: Int): Int { requires { x < 100 }; ensures { r: Int -> r == x + 1 }; return x + 1 }
fun wrong(x: Int): Int { ensures { r: Int -> r == x }; return 0 }
fun over(x: Int): Int { return x + 1 }
fun caller(x: Int): Int { ensures { r: Int -> r == 3 }; return up(2) }
fun callerFails(x: Int): Int { ensures { r: Int -> r == 3 }; return up(x) }
fun make(n: Int): Int { requires { n > 0 }; ensures { r: Int -> r == n }; return Pos(n).n }
fun makeFails(n: Int): Int { return Pos(n).n }
