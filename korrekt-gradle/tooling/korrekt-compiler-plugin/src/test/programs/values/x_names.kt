package bank.core

import korrekt.*

// Names of classes and properties for which the Lean backend ends with an internal error, and which have to stay apart (two
// properties that become one Lean name, a digit in front, a property named mk). `...Fails` must be rejected.
data class Two(val `a b`: Int, val a_b: Int)
data class `1x`(val `2y`: Int, val `größe`: Int)
data class Maker(val mk: Int, val n: Int)

fun two(x: Int, y: Int): Boolean { ensures { r: Boolean -> r }; val t = Two(x, y); return t.`a b` == x && t.a_b == y }
fun twoApartFails(p: Two): Boolean { ensures { r: Boolean -> r }; return p.`a b` == p.a_b }
fun twoSwapFails(x: Int, y: Int): Boolean { ensures { r: Boolean -> r }; val t = Two(x, y); return t.a_b == x }
fun digits(a: Int, b: Int, p: `1x`): Boolean { ensures { r: Boolean -> r }; val t = `1x`(a, b); return t.`2y` == a && t.`größe` == b && `1x`(p.`2y`, p.`größe`) == p }
fun digitsApartFails(p: `1x`): Boolean { ensures { r: Boolean -> r }; return p.`2y` == p.`größe` }
fun maker(x: Int, y: Int, p: Maker): Boolean { ensures { r: Boolean -> r }; val t = Maker(x, y); return t.mk == x && t.n == y && Maker(p.mk, p.n) == p }
fun makerApartFails(p: Maker): Boolean { ensures { r: Boolean -> r }; return p.mk == p.n }
