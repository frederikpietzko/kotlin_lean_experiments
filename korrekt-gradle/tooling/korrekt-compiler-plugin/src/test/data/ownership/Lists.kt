package bank.core

import korrekt.*

// Linked structures that are changed in place.

class Node(val value: Int, var next: Node?)

fun depth(@Borrow n: Node?): Int {
    decreases { n }
    ensures { r: Int -> r in 0..1_000_000 }
    if (n == null) return 0
    val d = depth(@Borrow n.next)
    return if (d == 1_000_000) d else d + 1
}

class Stack {
    internal var top: Node? = null
    var size: Int = 0
        private set
    init { require(size >= 0) }
    @Borrow fun ok(): Boolean = size == depth(@Borrow top)

    @Exclusive internal fun push(x: Int): Boolean {
        requires { ok() }
        ensures { r: Boolean -> ok() && r == (old(size) < 1_000_000) && (!r || size == old(size) + 1 && top!!.value == x) }
        if (size >= 1_000_000) return false
        top = Node(x, top)
        size++
        return true
    }
    @Exclusive internal fun pop(): Int? {
        requires { ok() && size < 1_000_000 }
        ensures { r: Int? -> ok() && (r == null) == (old(size) == 0) && (r == null || size == old(size) - 1 && r == old(top!!.value)) }
        val first = top ?: return null
        top = first.next
        size--
        return first.value
    }
}
internal fun pushThenPop(@Exclusive s: Stack, x: Int): Boolean {
    requires { s.ok() && s.size < 1000 }
    ensures { r: Boolean -> r && s.size == old(s.size) }
    s.push(x)
    return s.pop() == x
}

fun reverse(@Unique l: Node?): Node? {
    requires { depth(l) < 1_000_000 }
    ensures { r: Node? -> depth(r) == old(depth(l)) }
    var rest = l
    var done: Node? = null
    while (rest != null) {
        decreases { rest }
        invariant { depth(rest) + depth(done) == old(depth(l)) }
        val next = rest.next
        rest.next = done
        done = rest
        rest = next
    }
    return done
}

fun append(@Unique a: Node?, @Unique b: Node?): Node? {
    decreases { a }
    requires { depth(a) + depth(b) < 1_000_000 }
    ensures { r: Node? -> depth(r) == old(depth(a)) + old(depth(b)) }
    if (a == null) return b
    a.next = append(a.next, b)
    return a
}

/** A cursor only looks, so the list may be lent for reading. */
fun last(@Borrow n: Node?, default: Int): Int {
    ensures { r: Int -> n != null || r == default }
    @Borrow var c = n
    var r = default
    while (c != null) {
        decreases { c }
        invariant { n != null || r == default && c == null }
        r = c.value
        c = c.next
    }
    return r
}
