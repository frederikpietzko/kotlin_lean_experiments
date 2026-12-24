package bank.core

import korrekt.*

// Mutable objects that are created, lent, changed and handed over.

class Account(val id: Int, var balance: Long) {
    init { require(balance >= 0) }
}

internal fun transfer(@Exclusive from: Account, @Exclusive to: Account, amount: Long): Boolean {
    requires { amount > 0 && from.balance + to.balance <= 1_000_000_000 }
    ensures { from.balance + to.balance == old(from.balance) + old(to.balance) }
    ensures { r: Boolean -> r == (old(from.balance) >= amount) }
    if (from.balance < amount) return false
    from.balance -= amount
    to.balance += amount
    return true
}

/** Borrows two parts of one object at the same time. */
class Couple(val a: Account, val b: Account)
internal fun settle(@Exclusive p: Couple) {
    requires { p.a.balance + p.b.balance <= 1_000_000 }
    ensures { p.a.balance + p.b.balance == old(p.a.balance + p.b.balance) }
    @Exclusive val a = p.a
    if (a.balance > 100) transfer(@Exclusive a, @Exclusive p.b, 100)
    transfer(@Exclusive p.b, @Exclusive a, 1)
}

/** The class invariant may be broken for a moment, but never when somebody else sees the object. */
class Halves(n: Int) {
    var left: Int = n
        private set
    var right: Int = n
        private set
    init { require(left == right) }

    @Exclusive fun increase(by: Int) {
        requires { by in 0..1000 && left in 0..1000 }
        ensures { left == old(left) + by }
        left += by
        right += by
    }
}

/** Nullable objects, and parts that a function does not touch. */
class Item(var n: Int, val id: Int)
class Shelf(var top: Item?, val bottom: Item)
fun reset(@Exclusive a: Item?) {
    ensures { a == null || a.n == 0 }
    if (a != null) a.n = 0
}
fun resetBoth(@Exclusive s: Shelf): Boolean {
    ensures { r: Boolean -> r && s.bottom.n == 0 }
    val had = s.top != null
    val id = s.bottom.id
    reset(@Exclusive s.top); reset(@Exclusive s.bottom)
    return (s.top != null) == had && s.bottom.id == id
}
fun swapTops(@Exclusive a: Shelf, @Exclusive b: Shelf) {
    ensures { (a.top == null) == old(b.top == null) && (b.top == null) == old(a.top == null) }
    val t = a.top; a.top = b.top; b.top = t
}

/** Handing over: the function may keep or change the object, and returns a unique one. */
internal fun numbered(@Unique a: Item, n: Int): Item {
    ensures { r: Item -> r.n == n && r.id == old(a.id) }
    a.n = n
    return a
}
internal fun chain(): Int {
    ensures { r: Int -> r == 3 }
    val a = numbered(numbered(Item(1, 9), 2), 3)
    return a.n
}

/** An old object that is still needed after its place got a new one. */
fun takeOut(@Exclusive s: Shelf, c: Boolean): Int {
    ensures { r: Int -> r == old(if (s.top == null) 0 else s.top!!.id) }
    val x = s.top
    if (c) s.top = null else s.top = Item(1, 2)
    return if (x == null) 0 else x.id
}

fun fill(@Exclusive a: Item, k: Int): Int {
    requires { a.n == 0 && k in 0..1000 }
    ensures { r: Int -> r == k && a.n == k && a.id == old(a.id) }
    var i = 0
    while (i < k) {
        decreases { k - i }
        invariant { i in 0..k && a.n == i }
        a.n++
        i++
    }
    return i
}

/** A `var` takes the old item over, and another one looks at it. */
fun lookTwice(@Exclusive s: Shelf): Boolean {
    ensures { r: Boolean -> r }
    var first: Item? = s.top
    @Borrow var second: Item? = first
    s.top = Item(1, 2)
    return if (second == null) first == null else first != null && first.id == second.id
}

/** Methods: the annotation on a function describes `this`. */
class Meter(var value: Int) {
    val half: Int get() = value / 2
    @Borrow fun isLow(): Boolean = value < 10
    @Exclusive fun raise() {
        requires { value < 1000 }
        ensures { value == old(value) + 1 }
        value++
    }
    @Exclusive fun raiseTwice() {
        requires { value < 999 }
        ensures { value == old(value) + 2 }
        raise(); this.raise()
    }
    @Unique fun read(): Int {
        ensures { r: Int -> r == old(value) }
        return value
    }
}
class Panel(val left: Meter, val right: Meter)
@Borrow internal fun Meter.copyTo(@Exclusive other: Meter) {
    ensures { other.value == value }
    other.value = value
}
fun panel(@Exclusive p: Panel): Boolean {
    requires { p.left.value < 900 }
    ensures { r: Boolean -> p.left.value == old(p.left.value) + 3 && p.right.value == p.left.value - 1 && r == (p.left.value < 10) }
    @Exclusive val m = p.left
    m.raiseTwice()
    m.copyTo(@Exclusive p.right) // the other part can be borrowed at the same time
    m.raise()
    return p.left.isLow()
}
fun readOut(): Int {
    ensures { r: Int -> r == 6 }
    val m = Meter(5)
    m.raise()
    return m.read()
}
/** A `val` that takes a parameter over is a variable of its own. */
internal fun renamed(@Unique a: Item): Item {
    ensures { r: Item -> r.n == 7 && r.id == old(a.id) }
    val b = a
    b.n = 7
    return b
}
/** Contracts end no borrows: the invariant looks at `a` while `b` still borrows it. */
internal fun borrowedInLoop(@Exclusive a: Item): Int {
    ensures { r: Int -> r == 5 && a.n == 5 }
    @Exclusive val b = a
    b.n = 4
    var i = 0
    while (i < 3) {
        invariant { a.n == 4 && b.n == a.n }
        decreases { 3 - i }
        i++
    }
    b.n = 5
    return b.n
}
