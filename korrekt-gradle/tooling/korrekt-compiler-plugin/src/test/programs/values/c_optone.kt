package bank.core

import korrekt.*

data object Config
enum class One { A }
enum class Light { RED, GREEN }
sealed interface S1
data object O : S1
data class WU(val uo: Unit?, val n: Int)
data class WC(val co: Config?, val n: Int)
data class WE(val eo: One?, val n: Int)
data class WS(val so: S1?, val n: Int)
data class WL(val lo: Light?, val n: Int)
data class WI(val io: Int?, val n: Int)

fun wu(m: WU, k: WU): Boolean { ensures { r: Boolean -> r == (m.uo == k.uo && m.n == k.n) }; return m == k }
fun wc(m: WC, k: WC): Boolean { ensures { r: Boolean -> r == (m.co == k.co && m.n == k.n) }; return m == k }
fun we(m: WE, k: WE): Boolean { ensures { r: Boolean -> r == (m.eo == k.eo && m.n == k.n) }; return m == k }
fun ws(m: WS, k: WS): Boolean { ensures { r: Boolean -> r == (m.so == k.so && m.n == k.n) }; return m == k }
fun wl(m: WL, k: WL): Boolean { ensures { r: Boolean -> r == (m.lo == k.lo && m.n == k.n) }; return m == k }
fun wi(m: WI, k: WI): Boolean { ensures { r: Boolean -> r == (m.io == k.io && m.n == k.n) }; return m == k }
// One direction only: equal objects have equal parts.
fun wuParts(m: WU, k: WU): Boolean { requires { m == k }; ensures { r: Boolean -> r }; return m.uo == k.uo && m.n == k.n }
// Built values: the translator writes the one value itself.
fun wuBuilt(n: Int): Boolean { ensures { r: Boolean -> r }; return WU(Unit, n) == WU(Unit, n) && WU(null, n) == WU(null, n) && WU(Unit, n) != WU(null, n) }
fun wuCopy(m: WU): Boolean { requires { m.uo != null }; ensures { r: Boolean -> r }; return m.copy(uo = Unit) == m }
