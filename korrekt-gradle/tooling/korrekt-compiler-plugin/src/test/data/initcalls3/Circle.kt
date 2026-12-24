package bank.core

import korrekt.*

class Counter(var n: Int) {
    @Borrow fun ok(): Boolean = n >= 0
    init { require(ok()) } // ! an init check cannot call ok, because ok itself works with Counter
}
