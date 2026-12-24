package bank.core

import korrekt.*

sealed interface IntList
data object Nil : IntList
data class Cons(val head: Int, val tail: IntList) : IntList

fun isSorted(xs: IntList): Boolean {
    decreases { xs }
    return when (xs) {
        is Nil -> true
        is Cons -> when (val t = xs.tail) {
            is Nil -> true
            is Cons -> xs.head <= t.head && isSorted(t)
        }
    }
}

fun lowerBound(b: Int, xs: IntList): Boolean = when (xs) {
    is Nil -> true
    is Cons -> b <= xs.head
}

fun insertSorted(x: Int, xs: IntList): IntList {
    requires { isSorted(xs) }
    ensures { r: IntList -> isSorted(r) }
    ensures { r: IntList -> r is Cons && (r.head == x || (xs is Cons && r.head == xs.head)) }
    decreases { xs }
    return when (xs) {
        is Nil -> Cons(x, Nil)
        is Cons -> if (x <= xs.head) Cons(x, xs) else Cons(xs.head, insertSorted(x, xs.tail))
    }
}

fun sort(xs: IntList): IntList {
    ensures { r: IntList -> isSorted(r) }
    decreases { xs }
    return when (xs) {
        is Nil -> Nil
        is Cons -> insertSorted(xs.head, sort(xs.tail))
    }
}

fun append(xs: IntList, ys: IntList): IntList {
    decreases { xs }
    return when (xs) {
        is Nil -> ys
        is Cons -> Cons(xs.head, append(xs.tail, ys))
    }
}

/** A law: stated in Kotlin, true for all inputs, proved by induction in Lean. */
fun appendAssociative(a: IntList, b: IntList, c: IntList): Boolean {
    ensures { r: Boolean -> r }
    return append(append(a, b), c) == append(a, append(b, c))
}
