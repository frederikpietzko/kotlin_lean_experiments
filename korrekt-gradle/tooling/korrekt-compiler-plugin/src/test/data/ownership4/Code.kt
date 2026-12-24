package bank.core

import korrekt.*

// Code that asks for the identity of an object, or passes it to code that is not checked.

class Acc(var n: Int)
data class Flat(var n: Int)

fun same(@Borrow a: Acc, @Borrow b: Acc): Boolean = a === b // ! call to kotlin.internal.ir.EQEQEQ
fun hash(@Borrow a: Acc): Int = a.hashCode() // ! call to bank.core.Acc.hashCode
fun text(@Borrow a: Flat): String = a.toString() // ! call to bank.core.Flat.toString
fun default(@Unique a: Acc, @Unique b: Acc = a): Int { a.n = 1; return b.n } // ! the default value of b is not a constant
fun <T> id(x: T): T = x // ! is outside the core subset
fun pair(@Unique a: Acc): Int { val p = Pair(a, a); a.n = 4; return p.first.n } // ! constructing kotlin.Pair is outside the core subset
fun also(@Unique a: Acc): Int { val b = a.also { it.n = 3 }; b.n = 4; return b.n } // ! call to kotlin.also
fun local(@Unique a: Acc): Int { fun g() { a.n = 3 }; g(); return a.n } // ! outside the core subset
fun lambda(@Unique a: Acc): Int { val f = { a.n = 3 }; f(); return a.n } // ! outside the core subset
fun attempt(@Unique a: Acc): Int { try { a.n = 1 } catch (e: Exception) { a.n = 2 }; return a.n } // ! IrTryImpl is outside the core subset
fun many(vararg xs: Acc): Int = 1 // ! is not a core type
fun dead(@Unique a: Acc?): Int { if (a == null) { val n = a!!.n; a.n = n }; return 1 } // ! this code cannot be reached
