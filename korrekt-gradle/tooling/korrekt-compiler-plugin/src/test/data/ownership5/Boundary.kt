package bank.core

import korrekt.*

// With boundary=total, nothing that is reachable from outside may depend on who else has a reference.

class Acc(var n: Int)
internal class Hidden(val acc: Acc)
class Good(var n: Int) { internal var acc: Acc? = null
    @Exclusive fun set(n: Int) { this.n = n }
    @Exclusive fun setBoth(n: Int): Int { this.n = n; @Exclusive val a = acc; if (a != null) a.n = n; return n } }

fun fine(@Exclusive a: Acc, n: Int) { a.n = n }
fun alsoFine(@Borrow a: Acc, @Borrow b: Acc): Boolean = a.n == b.n
fun made(): Acc = Acc(1)
internal fun hidden(@Unique a: Acc): Acc = a

fun takes(@Unique a: Acc): Int = a.n // ! public core function takes takes over a mutable object
fun two(@Exclusive a: Acc, @Exclusive b: Acc) { a.n = b.n } // ! callers outside of the core could mix up or nest
fun readOther(@Exclusive a: Acc, @Borrow b: Acc) { a.n = b.n } // ! callers outside of the core could mix up or nest
fun nested(@Exclusive a: Acc, @Borrow b: Good) { a.n = b.n } // ! callers outside of the core could mix up or nest
class OwnerA(acc: Acc) { internal var own: Acc = acc } // ! public constructor of OwnerA takes over a mutable object
class OwnerB internal constructor(val acc: Acc) // ! public property OwnerB.acc hands out a mutable object
data class OwnerC internal constructor(internal val acc: Acc) // ! copy() of OwnerC
class Checked2(n: Int) { var n: Int = n // ! which code outside of the core could break by assigning 'n'
    init { require(this.n >= 0) }
}
