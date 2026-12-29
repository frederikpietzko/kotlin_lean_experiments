package bank.core

import korrekt.*

// `if (x == null) { ...; return y }` with several statements. Lean can take the second one for the code after the `if`, and then both cases are swapped.

sealed interface S
data class A(val n: Int) : S
data object B : S
internal class C(var n: Int)

// ---- false claims
fun number(x: Int?, n: Int): Int { ensures { r: Int -> x == null || r == 5 }; if (x == null) { require(n == n); return 5 }; return n }
fun numberType(x: S, n: Int): Int { ensures { r: Int -> x !is A || r == 5 }; if (x !is A) { require(n == n); return 5 }; return n }
fun nested(x: Int?, n: Int) { if (x == null) { if (n > 0) { return }; return }; require(n == 5) }
internal fun changes(@Exclusive c: C, x: Int?): Int { ensures { r: Int -> x == null || r == 5 }; if (x == null) { c.n = 3; c.n = 4; return 5 }; return c.n }

// ---- true claims
fun number2(x: Int?, n: Int): Int { ensures { r: Int -> r == (if (x == null) 5 else n) }; if (x == null) { require(n == n); return 5 }; return n }
fun numberType2(x: S, n: Int): Int { ensures { r: Int -> r == (if (x !is A) 5 else x.n) }; if (x !is A) { require(n == n); return 5 }; return x.n }
fun nested2(x: Int?, n: Int): Int { ensures { r: Int -> r == (if (x != null) n else if (n > 0) 1 else 2) }; if (x == null) { if (n > 0) { return 1 }; return 2 }; return n }
internal fun changes2(@Exclusive c: C, x: Int?): Int { ensures { r: Int -> r == (if (x == null) 5 else old(c.n)) && c.n == (if (x == null) 4 else old(c.n)) }; if (x == null) { c.n = 3; c.n = 4; return 5 }; return c.n }
