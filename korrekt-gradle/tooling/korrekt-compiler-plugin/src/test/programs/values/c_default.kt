package bank.core
import korrekt.*

data class Opts(val low: Int = 1, val high: Int = 10, val name: String = "x") { init { require(low <= high) } }
fun defaults(): Int { ensures { r: Int -> r == 11 }; val o = Opts(); return o.low + o.high }
fun defaultsBad(): Int { ensures { r: Int -> r == 12 }; val o = Opts(); return o.low + o.high }
fun defaults2(a: Int): Int { requires { a in 0..10 }; ensures { r: Int -> r == 10 }; return Opts(a).high }
fun defaults3(a: Int): Opts { return Opts(high = a) }
fun defaults4(a: Int): Boolean { requires { a <= 10 }; ensures { r: Boolean -> r }; return Opts(a) == Opts(a, 10, "x") }
fun defaults4Bad(a: Int): Boolean { requires { a <= 10 }; ensures { r: Boolean -> r }; return Opts(a) == Opts(a, 10, "y") }
fun named(a: Int): Int { requires { a >= 1 }; ensures { r: Int -> r == 1 }; return Opts(high = a, name = "n").low }
fun order(a: Int): Int { requires { a < 0 }; ensures { r: Int -> r == a }; return Opts(high = 3, low = a).low }
