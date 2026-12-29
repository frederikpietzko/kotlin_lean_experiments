package bank.core

import korrekt.*

// What function values cannot use. Every line with "// !" has to be reported.

class Counter(val id: Int, var count: Int)
class Holder(val counter: Counter, var other: Counter)

fun call(f: () -> Int): Int = f()

fun mutableCapture(): Int {
    var n = 0
    return call { n } // ! it cannot use 'n', which is a 'var'
}
fun mutableChange(): Int {
    var n = 0
    call { n = 1; 2 } // ! it cannot change 'n'
    return n
}
@Borrow fun Counter.read(): () -> Int = { count } // ! 'count' is a 'var'
@Exclusive fun Counter.write(): () -> Int = { count = 1; 2 } // ! it can only use what never changes
@Borrow fun Counter.whole(): () -> Int = { reading(this) } // ! it can only use what never changes
fun reading(@Borrow c: Counter): Int = c.count
@Borrow fun Holder.deep(): () -> Int = { counter.count } // ! 'count' is a 'var'
@Borrow fun Holder.throughVar(): () -> Int = { other.id } // ! 'other' is a 'var'
@Borrow fun Holder.fine(): () -> Int = { counter.id }
fun needs(): (Int) -> Int = { x -> requires { x > 0 }; x } // ! a function value has to work for all arguments
@Borrow fun Counter.reference(): () -> Int = this::readIt // ! it cannot keep the mutable object in front of '::'
@Borrow fun Counter.readIt(): Int = count
fun nested(): () -> () -> Int {
    var n = 0
    return { { n } } // ! it cannot use 'n', which is a 'var'
}
fun inner(): () -> Int = { var n = 0; repeat(3) { n++ }; n }
