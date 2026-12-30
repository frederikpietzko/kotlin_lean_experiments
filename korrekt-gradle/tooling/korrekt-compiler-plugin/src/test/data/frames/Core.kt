package bank.core

import korrekt.*

// What a loop does not write in the objects that it changes is still the same after it, without an invariant that says so.

class Slot(val id: Int, var n: Int)

/** Six objects that the loop changes, one that it only reads, and one of its own. The loop writes them in another order than the function names them. */
fun fillAll(@Exclusive first: Slot, @Exclusive second: Slot, @Borrow other: Slot, @Exclusive third: Slot, @Exclusive fourth: Slot, @Exclusive fifth: Slot, @Exclusive sixth: Slot, k: Int): Int {
    requires { k in 0..1000 }
    ensures { first.id == old(first.id) && second.id == old(second.id) && third.id == old(third.id) && fourth.id == old(fourth.id) && fifth.id == old(fifth.id) && sixth.id == old(sixth.id) }
    ensures { r: Int -> r == 7 }
    val own = Slot(7, 0)
    var i = 0
    while (i < k) {
        decreases { k - i }
        invariant { i in 0..k }
        sixth.n = other.id; own.n = i; first.n = i; fifth.n = i; second.n = i; fourth.n = i; third.n = i
        i++
    }
    return own.id
}
