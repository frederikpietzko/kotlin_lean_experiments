package bank.core

import korrekt.*

// The core is only a part of its module: `internal` does not stop App.kt.

class Acc(var n: Int)
class Checked(n: Int) { var n: Int = n // ! which code outside of the core could break by assigning 'n'
        internal set
    init { require(this.n >= 0) }
}
class Pair internal constructor(internal val a: Acc, internal val b: Acc) // ! constructor of Pair, which App.kt outside of the core uses, takes over a mutable object

internal fun used(@Unique a: Acc): Int = a.n // ! core function used, which App.kt outside of the core uses, takes over a mutable object
internal fun notUsed(@Unique a: Acc): Int = a.n
internal fun half(n: Int): Int { requires { n > 0 }; return n / 2 } // ! core function half, which App.kt outside of the core uses, has a precondition its unverified callers could break
internal fun harmless(@Borrow a: Acc): Int = a.n
