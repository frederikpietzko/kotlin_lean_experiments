package bank.core

import korrekt.*

// A class with properties of every kind of type that has one value, with and without null, and what makes two of its values equal.
// `Mixed` has no property `g: Gone`, of a class without values: with it no value exists (that is `Never` here), and
// every claim about a parameter of the type would be proved. `Config` is never written as a value: an object that is no case of
// a hierarchy is no core value for either backend. `...Fails` must be rejected.
data object Config
enum class One { A }
enum class Light { RED, GREEN }
sealed interface S1
data object O : S1
data class U(val u: Unit)
data class V(val c: Config, val u: U)
data class Gone(val u: Unit) { init { require(1 > 2) } }
data class Mixed(val u: Unit, val uo: Unit?, val c: Config, val co: Config?, val e: One, val eo: One?, val s: S1, val so: S1?, val o: O, val v: V, val go: Gone?, val l: Light, val lo: Light?, val n: Int) { init { require(n > 0) } }
data class Never(val g: Gone, val n: Int)

// No Never exists, so nobody can call this.
fun none(m: Never): Int { ensures { r: Int -> r == 2 }; return 1 }
// A Mixed is made of uo, co, eo, so, go, l, lo, n: two are equal exactly if these are.
fun parts(m: Mixed, k: Mixed): Boolean {
    ensures { r: Boolean -> r == (m.uo == k.uo && m.co == k.co && m.eo == k.eo && m.so == k.so && m.go == k.go && m.l == k.l && m.lo == k.lo && m.n == k.n) }
    return m == k
}
fun differFails(m: Mixed, k: Mixed): Boolean { ensures { r: Boolean -> r }; return m == k }
fun sameNumberFails(m: Mixed, k: Mixed): Boolean { requires { m.n == k.n && m.l == k.l }; ensures { r: Boolean -> r }; return m == k }
// The properties with a type that has one value are no part of the value.
fun oneValueParts(m: Mixed): Boolean { ensures { r: Boolean -> r }; return m.copy(u = Unit, e = One.A, s = O, o = O) == m }
// A nullable part of such a type is a part: with and without it are two values.
fun nullableParts(m: Mixed): Boolean { ensures { r: Boolean -> !r }; return m.copy(uo = Unit) == m.copy(uo = null) }
fun nullablePartsFails(m: Mixed): Boolean { ensures { r: Boolean -> r }; return m.copy(so = O) == m.copy(so = null) }
fun nullableEnumFails(m: Mixed): Boolean { ensures { r: Boolean -> r }; return m.copy(eo = One.A) == m.copy(eo = null) }
fun positive(m: Mixed): Boolean { ensures { r: Boolean -> r }; return m.n > 0 }
fun goneIsNull(m: Mixed): Boolean { ensures { r: Boolean -> r }; return m.go == null }
fun lightFails(m: Mixed): Boolean { ensures { r: Boolean -> r }; return m.l == Light.RED }
