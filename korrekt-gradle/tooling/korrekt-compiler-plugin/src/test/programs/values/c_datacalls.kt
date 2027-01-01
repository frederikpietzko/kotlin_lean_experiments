package bank.core
import korrekt.*

data class Pos(val n: Int) { init { require(n > 0) } }
fun use(p: Pos): Int { requires { p.n > 1 }; ensures { r: Int -> r > 0 }; return p.n - 1 }
fun call(a: Int): Int { requires { a > 1 }; ensures { r: Int -> r > 0 }; return use(Pos(a)) }
fun callBad(a: Int): Int { requires { a > 0 }; return use(Pos(a)) }
fun callBad2(a: Int): Int { requires { a > -5 }; return use(Pos(a)) }
fun make(a: Int): Pos { requires { a > 0 }; ensures { r: Pos -> r.n == a }; return Pos(a) }
fun viaMake(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == a }; return make(a).n }
fun viaMakeBad(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == a + 1 }; return make(a).n }
fun viaMakeInv(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r > 0 }; val p = make(a); return p.n }
fun unit(p: Pos) { }
fun callUnit(a: Int): Int { requires { a > 0 }; unit(Pos(a)); return 1 }
fun callUnitBad(a: Int): Int { unit(Pos(a)); return 1 }
fun shadow(p: Pos, a: Int): Int { ensures { r: Int -> r > 0 }; val q = if (a > 0) Pos(a) else p; return q.n }
fun shadowBad(p: Pos, a: Int): Int { ensures { r: Int -> r == a }; val q = if (a > 0) Pos(a) else p; return q.n }
