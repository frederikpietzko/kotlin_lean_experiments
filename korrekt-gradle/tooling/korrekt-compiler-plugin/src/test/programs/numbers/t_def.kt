package bank.core

import korrekt.*

fun twice(x: Int): Int { return x + x }
fun four(x: Int): Int { return twice(twice(x)) }
fun boom(x: Int): Int { return x / 0 }
fun t1(x: Int): Int { requires { 0 <= x && x <= 1000 }; ensures { r: Int -> r == twice(x) }; return x * 2 }
fun t2(x: Int): Int { requires { 0 <= x && x <= 1000 }; ensures { r: Int -> r == four(x) }; return x * 4 }
fun t3(): Boolean { ensures { r: Boolean -> r && boom(1) == 7 }; return true }
