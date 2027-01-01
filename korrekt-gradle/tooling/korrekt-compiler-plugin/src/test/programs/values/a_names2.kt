package bank.core

import korrekt.*

// Names that differ only in how a name is made safe for a prover. The Viper translator writes a blank as `_20_`, so `a b` and
// `a_20_b` are one name there unless the `_` of a name is written in a way of its own: for two properties of a class, for two
// functions and for two classes. On the JVM `one of`() is 1 and one_20_of() is 2, Both(1, 2) has two different properties, and
// each function that is called ...Fails returns false for these values. `...Fails` must be rejected.
data class Both(val `a b`: Int, val a_20_b: Int)
data class `p q`(val n: Int)
data class p_20_q(val n: Int, val m: Int)

fun `one of`(): Int { ensures { r: Int -> r == 1 }; return 1 }
fun one_20_of(): Int { ensures { r: Int -> r == 2 }; return 2 }

fun both(x: Int, y: Int): Boolean { ensures { r: Boolean -> r }; val t = Both(x, y); return t.`a b` == x && t.a_20_b == y }
fun bothApartFails(p: Both): Boolean { ensures { r: Boolean -> r }; return p.`a b` == p.a_20_b }
fun functions(): Boolean { ensures { r: Boolean -> r }; return `one of`() == 1 && one_20_of() == 2 }
fun functionsSameFails(): Boolean { ensures { r: Boolean -> r }; return `one of`() == one_20_of() }
fun classes(x: Int): Boolean { ensures { r: Boolean -> r }; return `p q`(x).n == x && p_20_q(x, 1).m == 1 }
fun classesSameFails(a: `p q`, b: p_20_q): Boolean { ensures { r: Boolean -> r }; return a.n == b.n }
