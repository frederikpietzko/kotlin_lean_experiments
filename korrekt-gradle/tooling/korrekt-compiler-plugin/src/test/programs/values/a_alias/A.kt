package bank.core

import korrekt.*
import other.MaybeInt
import other.MaybeMaybe

// The class of a_twice.kt with type aliases of another package for the types of its properties: T?? is T? in Kotlin. `...Fails` must be rejected.
data class Twice(val a: MaybeInt?, val b: MaybeMaybe?, val c: Int?, val d: MaybeInt)

fun twice(t: Twice, v: Int): Boolean { ensures { r: Boolean -> r }; val u = Twice(t.a, v, null, t.a); return u.b == v && u.c == null && u.d == t.a }
fun twiceBack(t: Twice): Boolean { ensures { r: Boolean -> r }; return Twice(t.a, t.b, t.c, t.d) == t }
fun twiceNullFails(t: Twice): Boolean { ensures { r: Boolean -> r }; return t.a == null }
fun twiceSomeFails(t: Twice): Boolean { ensures { r: Boolean -> r }; return t.b != null }
fun twiceBothFails(t: Twice): Boolean { ensures { r: Boolean -> r }; return t.a == t.d }
fun present(v: Int): Boolean { ensures { r: Boolean -> r }; val a: MaybeMaybe = v; val b: MaybeMaybe = null; return a != b && a == v }
