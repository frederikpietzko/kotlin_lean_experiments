package bank.core

import korrekt.*

// Names that a naming scheme has to survive: words that a model of values uses itself, `$`, letters outside of ASCII. `...Fails` must be rejected.
enum class Kind { tag, of, inv, size }
data class Parts(val tag: Int, val size: Int, val inv: Int, val own: Int, val `a$b`: Int, val c: Int, val res: Int, val t: Int)
data class Maß(val `größe`: Int, val y: Int)

fun kindOne(k: Kind): Boolean { ensures { r: Boolean -> r }; return k == Kind.tag || k == Kind.of || k == Kind.inv || k == Kind.size }
fun kindDiffer(): Boolean { ensures { r: Boolean -> !r }; return Kind.tag == Kind.of || Kind.inv == Kind.size || Kind.tag == Kind.size }
fun kindApartFails(k: Kind): Boolean { ensures { r: Boolean -> r }; return k == Kind.tag }
fun kindSizeFails(k: Kind): Boolean { ensures { r: Boolean -> r }; return k != Kind.size }
fun parts(a: Int, b: Int, c: Int, d: Int, e: Int, f: Int, g: Int, h: Int): Boolean {
    ensures { r: Boolean -> r }
    val t = Parts(a, b, c, d, e, f, g, h)
    return t.tag == a && t.size == b && t.inv == c && t.own == d && t.`a$b` == e && t.c == f && t.res == g && t.t == h
}
fun partsBack(p: Parts): Boolean { ensures { r: Boolean -> r }; return Parts(p.tag, p.size, p.inv, p.own, p.`a$b`, p.c, p.res, p.t) == p }
fun partsApartFails(p: Parts): Boolean { ensures { r: Boolean -> r }; return p.tag == p.size }
fun partsSwapFails(a: Int, b: Int): Boolean { ensures { r: Boolean -> r }; val t = Parts(a, b, 0, 0, 0, 0, 0, 0); return t.size == a }
fun partsResFails(p: Parts): Boolean { ensures { r: Boolean -> r == (p.res == p.t) }; return p.`a$b` == p.c }
fun mass(a: Int, b: Int, p: Maß): Boolean { ensures { r: Boolean -> r }; val t = Maß(a, b); return t.`größe` == a && t.y == b && Maß(p.`größe`, p.y) == p }
fun massApartFails(p: Maß): Boolean { ensures { r: Boolean -> r }; return p.`größe` == p.y }
