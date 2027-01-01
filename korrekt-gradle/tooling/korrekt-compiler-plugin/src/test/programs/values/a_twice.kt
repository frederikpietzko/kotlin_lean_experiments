package bank.core

import korrekt.*

// A class with four nullable numbers: what is known about its parts, and about null among them. (The folder a_alias has the class
// with type aliases of another package for the types of its properties, `Int??`.) `...Fails` must be rejected.
data class Twice(val a: Int?, val b: Int?, val c: Int?, val d: Int?)

fun twice(t: Twice, v: Int): Boolean { ensures { r: Boolean -> r }; val u = Twice(t.a, v, null, t.a); return u.b == v && u.c == null && u.d == t.a }
fun twiceBack(t: Twice): Boolean { ensures { r: Boolean -> r }; return Twice(t.a, t.b, t.c, t.d) == t }
fun twiceNullFails(t: Twice): Boolean { ensures { r: Boolean -> r }; return t.a == null }
fun twiceSomeFails(t: Twice): Boolean { ensures { r: Boolean -> r }; return t.b != null }
fun twiceBothFails(t: Twice): Boolean { ensures { r: Boolean -> r }; return t.a == t.d }
fun present(v: Int): Boolean { ensures { r: Boolean -> r }; val a: Int? = v; val b: Int? = null; return a != b && a == v }
