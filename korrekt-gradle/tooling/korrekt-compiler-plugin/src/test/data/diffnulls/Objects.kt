package bank.core

// Generated at random, except for the first part. Every f function checks nullable values and uses them later, while names and objects change in between.
// A check that is remembered for too long would show up here: the JVM throws a NullPointerException, and Lean would go on.

import korrekt.*

data class L(val v: Int, val next: L?)
class Q(var n: Int, var next: Q?)
sealed interface S
data class A(val n: Int) : S
data object B : S
fun mkS(n: Int): S = if (n > 1) A(n) else B
fun comb(a: Int, b: Int, c: Int): Int = (((a % 1000) * 7 + b % 1000) * 7 + c % 1000) % 10007
fun mkL(n: Int): L? = if (n < 0) null else if (n < 3) L(n, null) else if (n < 6) L(n, L(n - 1, null)) else L(n, L(n - 1, L(n - 2, null)))
fun mkQ(n: Int): Q = if (n < 2) Q(n, null) else if (n < 5) Q(n, Q(n - 1, null)) else Q(n, Q(n - 1, Q(n - 2, null)))
fun lookQ(@Borrow q: Q): Int { @Borrow val x = q.next; if (x == null) return q.n; @Borrow val y = x.next; return if (y == null) comb(q.n, x.n, 1) else comb(q.n, x.n, y.n) }
fun cut(@Exclusive q: Q): Int { q.next = null; return 2 }
fun grow(@Exclusive q: Q, v: Int): Int { q.next = Q(v, null); return 3 }

fun f0(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (h % 2 == 0) {
        if (a?.next == null) {
            require(h == h)
            return comb(h, 8, 1)
        }
        h = comb(h, q.next!!.n, 2)
    }
    h = comb(h, cut(@Exclusive q), 1)
    var m1: L? = b!!.next
    h = comb(h, m1!!.next!!.v, 1)
    return h
}
fun w0(x: Int, y: Int): Int { val q = mkQ(y); val r = f0(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f1(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = b
    val v2: L? = m1?.next
    q.n = h
    m1 = b
    h = comb(h, cut(@Exclusive q), 1)
    q.n = h
    q.n = h
    return h
}
fun w1(x: Int, y: Int): Int { val q = mkQ(y); val r = f1(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f2(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = a
    val v2: L? = m1!!.next
    if (s !is A) {
        if (x > 2) { return 3 }
        return comb(h, 5, 3)
    }
    var m3: L? = v2
    if (a!!.next == null || m3!!.next == null) return comb(h, 7, 1)
    var m4: L? = m3
    m1 = m3!!.next
    val v5: L? = m1!!.next
    return h
}
fun w2(x: Int, y: Int): Int { val q = mkQ(y); val r = f2(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f3(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (x > 3) {
        var m1: L? = b!!.next
        h = comb(h, q.next!!.next!!.n, 3)
    }
    if (b == null || a!!.next == null || a!!.next == null) {
        h = comb(h, q.next!!.n, 6)
        return comb(h, 1, 2)
    }
    h = comb(h, b!!.next!!.v, 1)
    q.next = Q(x, null)
    h = comb(h, (b?.v ?: 0), 7)
    return h
}
fun w3(x: Int, y: Int): Int { val q = mkQ(y); val r = f3(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f4(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (a!!.next == null) {
        require(h == h)
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 8, 1)
    }
    if (q.next!!.next != null) return comb(h, 3, 1)
    q.next!!.n = 5
    if (b != null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 8, 1)
    }
    h = comb(h, q.n, 2)
    if (q.next!!.next != null) return comb(h, 9, 1)
    if ((b == null || h % 2 == 0) && (x > 3 && y > 2)) return comb(h, 7, 1)
    if (b!!.next == null) return comb(h, 4, 1)
    return h
}
fun w4(x: Int, y: Int): Int { val q = mkQ(y); val r = f4(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f5(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = a
    if (b!!.next != null) {
        if (m1!!.next == null) return comb(h, 4, 1)
        if (m1 == null || a?.next == null || m1?.next == null) {
            if (x > 2) { return 3 }
            return comb(h, 4, 2)
        }
    } else {
        var m2: L? = b
    }
    h = comb(h, m1!!.next!!.v, 3)
    val v3: L? = m1
    h = comb(h, q.next!!.n, 1)
    q.next = Q(x, null)
    if ((x > 3 || h % 2 == 0) || (h % 2 == 0 && h % 2 == 0)) {
        val v4: L? = b!!.next
    } else {
        h = comb(h, q.next!!.n, 1)
    }
    return h
}
fun w5(x: Int, y: Int): Int { val q = mkQ(y); val r = f5(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f6(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (a == null || a!!.next == null) {
        require(h == h)
        q.n = 4
        return comb(h, 2, 2)
    }
    val v1: L? = a
    if (s !is A) return comb(h, 6, 3)
    if (q.next == null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        q.n = 4
        return comb(h, 4, 1)
    }
    if (b != null) return comb(h, 8, 1)
    return h
}
fun w6(x: Int, y: Int): Int { val q = mkQ(y); val r = f6(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f7(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.next = null
    if (s !is A) return comb(h, 3, 3)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        h = comb(h, s.n, 1)
        i1++
    }
    if (a == null) return comb(h, 1, 1)
    if ((h % 2 == 0 || x > 3) || (b == null && a == null)) return comb(h, 4, 1)
    if (q.next == null) {
        if (x > 2) { return 3 }
        return comb(h, 2, 1)
    }
    if (a?.next != null) return comb(h, 1, 1)
    return h
}
fun w7(x: Int, y: Int): Int { val q = mkQ(y); val r = f7(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f8(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if ((y > 2 || y > 2) && y > 2) return comb(h, 3, 1)
    q.next!!.next = null
    q.n = h
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        q.next!!.n = 5
        i1++
    }
    if (s !is A) return comb(h, 8, 3)
    if ((y > 2 && h % 2 == 0) || h % 2 == 0) {
        h = comb(h, grow(@Exclusive q, x), 7)
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 1, 1)
    }
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        if (q.next!!.next == null) {
            h = comb(h, grow(@Exclusive q, x), 7)
            h = comb(h, b!!.next!!.v, 6)
            return comb(h, 9, 1)
        }
        i2++
    }
    return h
}
fun w8(x: Int, y: Int): Int { val q = mkQ(y); val r = f8(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f9(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, q.n, 0)
    if (x > 3) return comb(h, 7, 1)
    h = comb(h, q.next!!.n, 9)
    if (h % 2 == 0 && (a!!.next != null || q.next != null)) {
        q.n = 4
        return comb(h, 7, 1)
    }
    var m1: L? = b!!.next
    if (s !is A) {
        if (x > 2) { return 3 }
        if (x > 2) { return 3 }
        return comb(h, 9, 3)
    }
    val v2: L? = m1
    var m3: L? = v2
    h = comb(h, m3!!.v, 5)
    if (q.next != null && m1 == null) {
        var m4: L? = m1!!.next
        h = comb(h, b!!.v, 0)
        h = comb(h, m3!!.v, 8)
    } else {
        var i5 = 0
        while (i5 < 2) {
            decreases { 2 - i5 }
            h = comb(h, s.n, 5)
            h = comb(h, q.next!!.n, 4)
            i5++
        }
    }
    return h
}
fun w9(x: Int, y: Int): Int { val q = mkQ(y); val r = f9(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f10(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, q.next!!.next!!.n, 4)
    if (a != null) {
        if (x > 2) { return 3 }
        require(h == h)
        return comb(h, 3, 1)
    }
    if (q.next != null) return comb(h, 4, 1)
    if (b!!.next != null) {
        if ((x > 3 && b?.next == null) || (q.next != null && h % 2 == 0)) {
            if (x > 2) { return 3 }
            require(h == h)
            return comb(h, 0, 1)
        }
        h = comb(h, cut(@Exclusive q), 1)
        h = comb(h, cut(@Exclusive q), 1)
    } else {
        var i1 = 0
        while (i1 < 2) {
            decreases { 2 - i1 }
            h = comb(h, q.next!!.n, 3)
            i1++
        }
        var m2: L? = b
    }
    if (s !is A) {
        if (x > 2) { return 3 }
        return comb(h, 0, 3)
    }
    if (b!!.next == null || b == null) {
        if (x > 2) { return 3 }
        return comb(h, 3, 2)
    }
    if (b != null) {
        q.n = 4
        return comb(h, 4, 1)
    }
    return h
}
fun w10(x: Int, y: Int): Int { val q = mkQ(y); val r = f10(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f11(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (q.next!!.next != null && (b!!.next != null || a!!.next == null)) {
        h = comb(h, q.next!!.n, 6)
        if (x > 2) { return 3 }
        return comb(h, 9, 1)
    }
    h = comb(h, b!!.v, 3)
    var m1: L? = a
    if (h % 2 == 0) {
        m1 = m1
        m1 = b
        if (q.next!!.next == null) {
            if (x > 2) { return 3 }
            if (x > 2) { return 3 }
            return comb(h, 5, 1)
        }
    } else {
        m1 = L(h, null)
    }
    if (s !is A) return comb(h, 6, 3)
    m1 = m1
    h = comb(h, a!!.v, 2)
    h = comb(h, q.next!!.n, 9)
    if (y > 2) return comb(h, 1, 1)
    if (a != null) {
        if (x > 2) { return 3 }
        if (x > 2) { return 3 }
        return comb(h, 3, 1)
    }
    return h
}
fun w11(x: Int, y: Int): Int { val q = mkQ(y); val r = f11(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f12(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.next = Q(x, null)
    if ((a?.next != null || q.next!!.next != null) && (h % 2 == 0 && a!!.next != null)) return comb(h, 1, 1)
    if ((x > 3 && h % 2 == 0) || b?.next != null) {
        q.n = h
        val v1: L? = b
        if (a!!.next == null || a == null) return comb(h, 6, 2)
    }
    return h
}
fun w12(x: Int, y: Int): Int { val q = mkQ(y); val r = f12(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f13(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (a == null || b == null || b!!.next == null) return comb(h, 1, 2)
    if (b == null) {
        q.next = null
        q.next = null
        return comb(h, 3, 1)
    }
    if (a == null || a == null) return comb(h, 2, 2)
    q.next!!.n = 5
    h = comb(h, b!!.v, 7)
    var m1: L? = a?.next
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        h = comb(h, m1!!.v, 9)
        if ((x > 3 || q.next == null) || m1!!.next == null) {
            q.n = 4
            if (x > 2) { return 3 }
            return comb(h, 5, 1)
        }
        i2++
    }
    var m3: L? = m1!!.next
    return h
}
fun w13(x: Int, y: Int): Int { val q = mkQ(y); val r = f13(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f14(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    val v1: L? = a
    q.next!!.n = 5
    h = comb(h, x, 4)
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        var m3: L? = b
        q.next = null
        i2++
    }
    if (s !is A) {
        q.next = null
        return comb(h, 9, 3)
    }
    if (b == null || v1?.next == null || a == null) {
        q.n = 4
        return comb(h, 9, 2)
    }
    h = comb(h, s.n, 8)
    if (v1!!.next == null || v1?.next == null) {
        require(h == h)
        q.next = null
        return comb(h, 4, 2)
    }
    return h
}
fun w14(x: Int, y: Int): Int { val q = mkQ(y); val r = f14(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f15(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (x > 3) {
        val v1: L? = a
    } else {
        if ((h % 2 == 0 || x > 3) && a != null) return comb(h, 0, 1)
        if (b != null) {
            q.next = null
            q.next = null
            return comb(h, 0, 1)
        }
    }
    if (s !is A) {
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 1, 3)
    }
    if (q.next == null) return comb(h, 1, 1)
    if (a == null || a!!.next == null || a?.next == null) {
        if (x > 2) { return 3 }
        return comb(h, 7, 2)
    }
    if (x > 3) {
        if (q.next!!.next == null) {
            q.next = null
            return comb(h, 6, 1)
        }
        h = comb(h, a!!.v, 3)
        h = comb(h, b!!.v, 7)
    } else {
        if (a == null || a!!.next == null) {
            require(h == h)
            q.n = 4
            return comb(h, 3, 2)
        }
        if (y > 2 && a != null) {
            if (x > 2) { return 3 }
            return comb(h, 9, 1)
        }
        q.next!!.next = null
    }
    var m2: L? = b
    return h
}
fun w15(x: Int, y: Int): Int { val q = mkQ(y); val r = f15(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f16(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, y, 9)
    h = comb(h, a!!.v, 5)
    q.next!!.n = 5
    h = comb(h, q.next!!.n, 2)
    if (a?.next != null) return comb(h, 1, 1)
    if (b!!.next != null) {
        q.next = null
        var m1: L? = b!!.next
    } else {
        h = comb(h, q.next!!.n, 4)
        if (a == null || b?.next == null || a == null) {
            q.next = null
            q.n = 4
            return comb(h, 3, 2)
        }
        h = comb(h, (b?.v ?: 4), 1)
    }
    h = comb(h, a!!.next!!.v, 7)
    return h
}
fun w16(x: Int, y: Int): Int { val q = mkQ(y); val r = f16(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f17(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (b != null) return comb(h, 4, 1)
    h = comb(h, y, 5)
    if (q.next == null) {
        q.n = 4
        return comb(h, 9, 1)
    }
    if (a == null || a?.next == null || b == null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 8, 2)
    }
    if (x > 3 && y > 2) return comb(h, 0, 1)
    q.next = Q(x, null)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        h = comb(h, q.next!!.n, 2)
        if ((h % 2 == 0 || h % 2 == 0) && (y > 2 || q.next!!.next != null)) {
            q.next!!.next = null
        }
        if (a == null) return comb(h, 0, 1)
        i1++
    }
    return h
}
fun w17(x: Int, y: Int): Int { val q = mkQ(y); val r = f17(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f18(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = b!!.next
    if (x > 3) return comb(h, 8, 1)
    q.next!!.next = null
    val v2: L? = a
    return h
}
fun w18(x: Int, y: Int): Int { val q = mkQ(y); val r = f18(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f19(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, a!!.v, 9)
    h = comb(h, cut(@Exclusive q), 1)
    if (b != null || y > 2) return comb(h, 8, 1)
    val v1: L? = b
    if (q.next != null) return comb(h, 0, 1)
    if (v1?.next == null || a == null) return comb(h, 8, 2)
    q.next = Q(x, null)
    q.next!!.n = 5
    h = comb(h, a!!.v, 6)
    return h
}
fun w19(x: Int, y: Int): Int { val q = mkQ(y); val r = f19(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f20(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, b!!.next!!.v, 6)
    if (x > 3 && b != null) {
        q.next = null
        q.next = null
        return comb(h, 2, 1)
    }
    if (a!!.next == null && b != null) {
        h = comb(h, q.next!!.n, 6)
        return comb(h, 8, 1)
    }
    if (s !is A) return comb(h, 0, 3)
    h = comb(h, a!!.next!!.v, 7)
    if (b == null || a!!.next == null || b == null) {
        h = comb(h, b!!.v, 6)
        q.next = null
        return comb(h, 8, 2)
    }
    if (b?.next == null || b?.next != null) {
        var i1 = 0
        while (i1 < 2) {
            decreases { 2 - i1 }
            h = comb(h, q.next!!.n, 4)
            h = comb(h, q.next!!.n, 8)
            h = comb(h, q.next!!.next!!.n, 6)
            i1++
        }
        if (b == null) return comb(h, 0, 1)
    } else {
        h = comb(h, b!!.v, 7)
        if (a != null) return comb(h, 1, 1)
        q.next = null
    }
    q.next!!.next = null
    if ((y > 2 && y > 2) && a!!.next == null) return comb(h, 4, 1)
    return h
}
fun w20(x: Int, y: Int): Int { val q = mkQ(y); val r = f20(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f21(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, b!!.v, 8)
    if (a?.next == null || a!!.next == null || a == null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 2, 2)
    }
    var m1: L? = b
    h = comb(h, q.next!!.n, 3)
    if (x > 3) return comb(h, 8, 1)
    if (x > 3) {
        var m2: L? = m1!!.next
        h = comb(h, y, 8)
    } else {
        var m3: L? = m1
        h = comb(h, (a?.v ?: 4), 1)
    }
    m1 = a
    if (m1 != null && y > 2) return comb(h, 7, 1)
    m1 = m1
    return h
}
fun w21(x: Int, y: Int): Int { val q = mkQ(y); val r = f21(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f22(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = b
    if (s !is A) return comb(h, 9, 3)
    var m2: L? = m1
    if (x > 3) return comb(h, 0, 1)
    var m3: L? = a
    h = comb(h, (b?.v ?: 1), 1)
    h = comb(h, m2!!.v, 5)
    return h
}
fun w22(x: Int, y: Int): Int { val q = mkQ(y); val r = f22(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f23(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, b!!.v, 6)
    if (s !is A) {
        h = comb(h, grow(@Exclusive q, x), 7)
        if (x > 2) { return 3 }
        return comb(h, 7, 3)
    }
    val v1: L? = b?.next
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        if (q.next!!.next != null) {
            h = comb(h, v1!!.next!!.v, 6)
            return comb(h, 9, 1)
        }
        i2++
    }
    return h
}
fun w23(x: Int, y: Int): Int { val q = mkQ(y); val r = f23(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f24(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, y, 4)
    if (q.next == null) {
        h = comb(h, b!!.v, 6)
        return comb(h, 7, 1)
    }
    h = comb(h, a!!.v, 6)
    q.next!!.next = null
    q.next!!.next = null
    if (b != null) {
        require(h == h)
        h = comb(h, (b?.v ?: 0), 6)
        return comb(h, 4, 1)
    }
    if (a == null) {
        if (x > 2) { return 3 }
        require(h == h)
        return comb(h, 9, 1)
    }
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (b == null || a == null || b == null) {
            q.next = null
            if (x > 2) { return 3 }
            return comb(h, 5, 2)
        }
        i1++
    }
    return h
}
fun w24(x: Int, y: Int): Int { val q = mkQ(y); val r = f24(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f25(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (q.next!!.next != null) {
        val v1: L? = b
    }
    if ((q.next == null || b != null) || q.next != null) {
        h = comb(h, (b?.v ?: 1), 8)
    } else {
        h = comb(h, cut(@Exclusive q), 1)
    }
    if (x > 3 && (a!!.next == null && a!!.next == null)) {
        q.n = h
        if (q.next!!.next == null) {
            if (x > 2) { return 3 }
            q.n = 4
            return comb(h, 0, 1)
        }
        h = comb(h, cut(@Exclusive q), 1)
    } else {
        h = comb(h, a!!.v, 2)
        var i2 = 0
        while (i2 < 2) {
            decreases { 2 - i2 }
            if (q.next!!.next != null && (q.next!!.next == null && q.next == null)) return comb(h, 3, 1)
            q.next = Q(x, null)
            i2++
        }
        h = comb(h, q.next!!.next!!.n, 2)
    }
    if (a!!.next == null || q.next == null) {
        if (x > 3) {
            q.next = null
            h = comb(h, grow(@Exclusive q, x), 7)
            return comb(h, 0, 1)
        }
        if (q.next!!.next == null) {
            h = comb(h, a!!.next!!.v, 6)
            q.next = null
            return comb(h, 1, 1)
        }
        q.n = h
    } else {
        q.next = Q(x, null)
        if (a?.next == null) {
            require(h == h)
            require(h == h)
            return comb(h, 4, 1)
        }
        val v3: L? = b
    }
    if (a != null) {
        q.next = null
        h = comb(h, a!!.next!!.v, 6)
        return comb(h, 8, 1)
    }
    if (q.next == null) {
        q.next = Q(x, null)
        h = comb(h, (b?.v ?: 2), 0)
        q.next!!.n = 5
    }
    return h
}
fun w25(x: Int, y: Int): Int { val q = mkQ(y); val r = f25(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f26(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (b?.next != null) {
        q.n = 4
        return comb(h, 8, 1)
    }
    h = comb(h, b!!.v, 4)
    val v1: L? = b
    if (x > 3) return comb(h, 7, 1)
    h = comb(h, q.n, 6)
    return h
}
fun w26(x: Int, y: Int): Int { val q = mkQ(y); val r = f26(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f27(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.next!!.n = 5
    h = comb(h, cut(@Exclusive q), 1)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (q.next!!.next == null || a != null) return comb(h, 9, 1)
        if (a == null || b?.next == null) {
            q.next = null
            if (x > 2) { return 3 }
            return comb(h, 2, 2)
        }
        i1++
    }
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        q.n = h
        h = comb(h, y, 3)
        i2++
    }
    h = comb(h, grow(@Exclusive q, y), 1)
    return h
}
fun w27(x: Int, y: Int): Int { val q = mkQ(y); val r = f27(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f28(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, cut(@Exclusive q), 1)
    var m1: L? = a!!.next
    h = comb(h, q.next!!.n, 7)
    if (x > 3) {
        require(h == h)
        q.n = 4
        return comb(h, 7, 1)
    }
    h = comb(h, cut(@Exclusive q), 1)
    if (b!!.next != null) {
        if (x > 2) { return 3 }
        return comb(h, 6, 1)
    }
    return h
}
fun w28(x: Int, y: Int): Int { val q = mkQ(y); val r = f28(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f29(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, b!!.v, 5)
    if (q.next!!.next != null) {
        require(h == h)
        require(h == h)
        return comb(h, 1, 1)
    }
    q.next!!.next = null
    if (s !is A) {
        h = comb(h, grow(@Exclusive q, x), 7)
        require(h == h)
        return comb(h, 0, 3)
    }
    h = comb(h, y, 5)
    h = comb(h, (b?.v ?: 9), 1)
    h = comb(h, q.next!!.next!!.n, 7)
    return h
}
fun w29(x: Int, y: Int): Int { val q = mkQ(y); val r = f29(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f30(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    val v1: L? = b?.next
    if (s !is A) return comb(h, 2, 3)
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        h = comb(h, v1!!.next!!.v, 4)
        i2++
    }
    val v3: L? = v1
    q.next = null
    h = comb(h, cut(@Exclusive q), 1)
    h = comb(h, a!!.v, 8)
    return h
}
fun w30(x: Int, y: Int): Int { val q = mkQ(y); val r = f30(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f31(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = a
    if (a != null) return comb(h, 3, 1)
    m1 = m1
    return h
}
fun w31(x: Int, y: Int): Int { val q = mkQ(y); val r = f31(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f32(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (a?.next != null) {
        if (x > 2) { return 3 }
        h = comb(h, q.next!!.next!!.n, 6)
        return comb(h, 4, 1)
    }
    if (a == null && (x > 3 && q.next == null)) {
        q.next = null
        return comb(h, 6, 1)
    }
    if (x > 3) {
        q.n = h
        if ((h % 2 == 0 || q.next!!.next == null) || (x > 3 || h % 2 == 0)) {
            q.next!!.next = null
            if (a == null) return comb(h, 5, 1)
        } else {
            h = comb(h, grow(@Exclusive q, y), 1)
        }
    } else {
        if (a!!.next != null || b != null) return comb(h, 5, 1)
    }
    if (b == null || b == null) return comb(h, 2, 2)
    h = comb(h, b!!.v, 7)
    if (s !is A) {
        q.next = null
        if (x > 2) { return 3 }
        return comb(h, 2, 3)
    }
    h = comb(h, (a?.v ?: 8), 9)
    h = comb(h, q.next!!.n, 8)
    val v1: L? = a!!.next
    val v2: L? = a?.next
    if (q.next == null) return comb(h, 7, 1)
    return h
}
fun w32(x: Int, y: Int): Int { val q = mkQ(y); val r = f32(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f33(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = a!!.next
    h = comb(h, y, 7)
    if (s !is A) return comb(h, 4, 3)
    if (q.next!!.next == null) {
        q.n = 4
        return comb(h, 8, 1)
    }
    if ((y > 2 || y > 2) && y > 2) return comb(h, 0, 1)
    if (a == null || b == null || b == null) return comb(h, 7, 2)
    if (x > 3 || m1 == null) return comb(h, 8, 1)
    q.next = null
    return h
}
fun w33(x: Int, y: Int): Int { val q = mkQ(y); val r = f33(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f34(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = a
    q.next!!.n = 5
    m1 = m1
    h = comb(h, grow(@Exclusive q, y), 1)
    if (s !is A) {
        if (x > 2) { return 3 }
        return comb(h, 1, 3)
    }
    h = comb(h, m1!!.v, 6)
    if (b != null || (q.next!!.next == null && h % 2 == 0)) {
        q.n = 4
        return comb(h, 7, 1)
    }
    return h
}
fun w34(x: Int, y: Int): Int { val q = mkQ(y); val r = f34(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f35(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.next = null
    h = comb(h, x, 3)
    q.next = null
    h = comb(h, (a?.v ?: 6), 3)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (q.next != null) return comb(h, 8, 1)
        i1++
    }
    return h
}
fun w35(x: Int, y: Int): Int { val q = mkQ(y); val r = f35(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f36(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    val v1: L? = a
    if (y > 2 && q.next == null) return comb(h, 2, 1)
    if (q.next != null) {
        val v2: L? = b?.next
        if (a == null) return comb(h, 3, 1)
        h = comb(h, cut(@Exclusive q), 1)
    } else {
        if (y > 2) {
            if (a == null || v1 == null || b == null) return comb(h, 7, 2)
            val v3: L? = v1?.next
        } else {
            if (a!!.next != null || (y > 2 && h % 2 == 0)) return comb(h, 7, 1)
            q.next!!.next = null
            if (a == null || (h % 2 == 0 && y > 2)) return comb(h, 9, 1)
        }
        var i4 = 0
        while (i4 < 2) {
            decreases { 2 - i4 }
            q.next = Q(x, null)
            h = comb(h, q.next!!.n, 5)
            q.next = Q(x, null)
            i4++
        }
        if (b != null) {
            if (b == null || b?.next == null) {
                if (x > 2) { return 3 }
                return comb(h, 9, 2)
            }
        }
    }
    if (q.next == null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 6, 1)
    }
    q.next = null
    if (s !is A) return comb(h, 2, 3)
    h = comb(h, cut(@Exclusive q), 1)
    if (y > 2 && h % 2 == 0) {
        require(h == h)
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 0, 1)
    }
    h = comb(h, q.next!!.n, 0)
    var i5 = 0
    while (i5 < 2) {
        decreases { 2 - i5 }
        if (q.next!!.next != null) return comb(h, 6, 1)
        h = comb(h, cut(@Exclusive q), 1)
        if (a != null) {
            h = comb(h, v1!!.v, 4)
            h = comb(h, a!!.v, 4)
            var m6: L? = v1?.next
        }
        i5++
    }
    if (h % 2 == 0) {
        h = comb(h, v1!!.next!!.v, 6)
        return comb(h, 7, 1)
    }
    return h
}
fun w36(x: Int, y: Int): Int { val q = mkQ(y); val r = f36(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f37(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    val v1: L? = a
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        h = comb(h, b!!.v, 1)
        h = comb(h, a!!.v, 6)
        i2++
    }
    if ((b != null || x > 3) && (a != null || a == null)) return comb(h, 4, 1)
    h = comb(h, a!!.v, 7)
    if (s !is A) {
        require(h == h)
        return comb(h, 8, 3)
    }
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        h = comb(h, (v1?.v ?: 8), 2)
        q.next = Q(x, null)
        if (a == null || a == null || a == null) {
            h = comb(h, grow(@Exclusive q, x), 7)
            return comb(h, 0, 2)
        }
        i3++
    }
    h = comb(h, (a?.v ?: 2), 6)
    if (b?.next == null || a == null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 9, 2)
    }
    var m4: L? = a!!.next
    h = comb(h, m4!!.v, 3)
    return h
}
fun w37(x: Int, y: Int): Int { val q = mkQ(y); val r = f37(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f38(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.next!!.next = null
    if (a == null) {
        var i1 = 0
        while (i1 < 2) {
            decreases { 2 - i1 }
            if (b == null || b?.next == null) {
                h = comb(h, q.n, 6)
                return comb(h, 1, 2)
            }
            h = comb(h, (a?.v ?: 5), 4)
            q.next = null
            i1++
        }
        if (b == null || (b != null || q.next != null)) {
            q.next!!.next = null
        }
    } else {
        h = comb(h, y, 2)
    }
    if (a?.next == null) {
        if ((q.next != null && x > 3) && q.next!!.next == null) return comb(h, 8, 1)
    }
    q.n = h
    h = comb(h, a!!.v, 0)
    if (x > 3) return comb(h, 8, 1)
    h = comb(h, grow(@Exclusive q, y), 1)
    return h
}
fun w38(x: Int, y: Int): Int { val q = mkQ(y); val r = f38(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f39(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (b?.next != null) return comb(h, 3, 1)
    if (s !is A) return comb(h, 6, 3)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (q.next!!.next != null || b != null) {
            q.next = null
            h = comb(h, grow(@Exclusive q, x), 7)
            return comb(h, 5, 1)
        }
        val v2: L? = a
        if (q.next != null) {
            if (v2 == null || (h % 2 == 0 && x > 3)) return comb(h, 5, 1)
            if (q.next == null || (b?.next != null || b == null)) {
                q.n = 4
                q.n = 4
                return comb(h, 3, 1)
            }
        }
        i1++
    }
    h = comb(h, q.next!!.n, 9)
    if ((q.next!!.next != null || y > 2) && a!!.next == null) {
        h = comb(h, a!!.v, 4)
        q.next!!.next = null
        if (a == null || a == null) {
            require(h == h)
            return comb(h, 6, 2)
        }
    }
    return h
}
fun w39(x: Int, y: Int): Int { val q = mkQ(y); val r = f39(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f40(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, b!!.v, 3)
    h = comb(h, (a?.v ?: 3), 1)
    if (q.next!!.next != null) return comb(h, 9, 1)
    if (y > 2) return comb(h, 4, 1)
    if (y > 2) {
        h = comb(h, (b?.v ?: 5), 6)
        if (x > 2) { return 3 }
        return comb(h, 3, 1)
    }
    val v1: L? = a
    if ((q.next!!.next != null && x > 3) && (q.next != null && x > 3)) return comb(h, 4, 1)
    q.next!!.n = 5
    return h
}
fun w40(x: Int, y: Int): Int { val q = mkQ(y); val r = f40(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f41(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = a!!.next
    if (b != null) return comb(h, 3, 1)
    if (m1 != null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        q.n = 4
        return comb(h, 2, 1)
    }
    var m2: L? = m1
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        var m4: L? = m2!!.next
        i3++
    }
    h = comb(h, (m2?.v ?: 0), 0)
    if (m1 == null) {
        h = comb(h, m2!!.v, 6)
        return comb(h, 6, 1)
    }
    if (h % 2 == 0) {
        q.next!!.n = 5
        h = comb(h, cut(@Exclusive q), 1)
    } else {
        q.n = h
    }
    q.next = null
    return h
}
fun w41(x: Int, y: Int): Int { val q = mkQ(y); val r = f41(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f42(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, y, 8)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (q.next != null) return comb(h, 7, 1)
        if (a != null) {
            if (q.next!!.next != null || q.next != null) {
                h = comb(h, grow(@Exclusive q, x), 7)
                return comb(h, 2, 1)
            }
            h = comb(h, y, 4)
            if (a!!.next == null || a?.next == null || a!!.next == null) {
                q.n = 4
                require(h == h)
                return comb(h, 0, 2)
            }
        } else {
            h = comb(h, b!!.v, 6)
            h = comb(h, b!!.v, 4)
        }
        if (a != null) return comb(h, 7, 1)
        i1++
    }
    var m2: L? = b
    h = comb(h, x, 5)
    if (m2 == null) {
        var i3 = 0
        while (i3 < 2) {
            decreases { 2 - i3 }
            if ((x > 3 && x > 3) && (m2 == null || q.next!!.next == null)) {
                q.next = null
                q.next = null
                return comb(h, 1, 1)
            }
            if (m2 == null || m2!!.next == null) {
                require(h == h)
                return comb(h, 8, 2)
            }
            i3++
        }
    } else {
        if (m2!!.next != null) {
            m2 = null
        } else {
            h = comb(h, q.next!!.n, 2)
            h = comb(h, a!!.v, 0)
            m2 = L(h, null)
        }
        h = comb(h, y, 8)
    }
    if (s !is A) return comb(h, 6, 3)
    if (x > 3) return comb(h, 8, 1)
    m2 = m2!!.next
    var m4: L? = b?.next
    return h
}
fun w42(x: Int, y: Int): Int { val q = mkQ(y); val r = f42(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f43(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (x > 3) {
        h = comb(h, grow(@Exclusive q, x), 7)
        q.n = 4
        return comb(h, 9, 1)
    }
    if (x > 3) {
        q.next!!.n = 5
    }
    var m1: L? = a
    h = comb(h, y, 2)
    m1 = null
    h = comb(h, (b?.v ?: 9), 6)
    val v2: L? = b!!.next
    return h
}
fun w43(x: Int, y: Int): Int { val q = mkQ(y); val r = f43(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f44(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, grow(@Exclusive q, y), 1)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (q.next == null && b != null) {
            q.next = Q(x, null)
            var m2: L? = b!!.next
            if (q.next == null) return comb(h, 2, 1)
        } else {
            if (q.next == null) return comb(h, 7, 1)
            h = comb(h, a!!.next!!.v, 4)
            h = comb(h, q.next!!.n, 3)
        }
        i1++
    }
    var m3: L? = a
    h = comb(h, a!!.next!!.v, 0)
    var m4: L? = m3
    return h
}
fun w44(x: Int, y: Int): Int { val q = mkQ(y); val r = f44(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f45(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, q.next!!.n, 4)
    if (q.next != null || q.next!!.next == null) {
        require(h == h)
        require(h == h)
        return comb(h, 5, 1)
    }
    if (b == null || x > 3) return comb(h, 3, 1)
    if (s !is A) return comb(h, 1, 3)
    if (b!!.next != null) {
        h = comb(h, grow(@Exclusive q, y), 1)
    } else {
        if (b == null || b!!.next == null) {
            require(h == h)
            h = comb(h, b!!.next!!.v, 6)
            return comb(h, 3, 2)
        }
        q.n = h
        h = comb(h, cut(@Exclusive q), 1)
    }
    q.next = null
    return h
}
fun w45(x: Int, y: Int): Int { val q = mkQ(y); val r = f45(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f46(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, (a?.v ?: 6), 4)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        q.n = h
        h = comb(h, cut(@Exclusive q), 1)
        i1++
    }
    if (b != null) return comb(h, 1, 1)
    if (s !is A) return comb(h, 5, 3)
    q.n = h
    val v2: L? = b
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        val v4: L? = a
        i3++
    }
    return h
}
fun w46(x: Int, y: Int): Int { val q = mkQ(y); val r = f46(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f48(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (q.next == null) {
        if (a == null || b?.next == null) {
            q.next = null
            return comb(h, 4, 2)
        }
        var m1: L? = a
    }
    h = comb(h, q.next!!.next!!.n, 8)
    if (s !is A) return comb(h, 8, 3)
    h = comb(h, b!!.v, 0)
    if (y > 2) {
        h = comb(h, b!!.v, 6)
        return comb(h, 7, 1)
    }
    if ((y > 2 || q.next!!.next == null) && b == null) {
        if (x > 2) { return 3 }
        if (x > 2) { return 3 }
        return comb(h, 7, 1)
    }
    if (a != null || b!!.next != null) {
        q.next = null
        if ((q.next!!.next == null || q.next != null) && a?.next != null) return comb(h, 6, 1)
    } else {
        q.next = Q(x, null)
    }
    return h
}
fun w48(x: Int, y: Int): Int { val q = mkQ(y); val r = f48(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f49(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.n = h
    val v1: L? = a
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        q.next!!.next = null
        if (a == null) {
            h = comb(h, grow(@Exclusive q, x), 7)
            q.next = null
            return comb(h, 5, 1)
        }
        var m3: L? = b
        i2++
    }
    if (s !is A) return comb(h, 8, 3)
    h = comb(h, (b?.v ?: 3), 3)
    q.next = Q(x, null)
    h = comb(h, b!!.v, 7)
    if (q.next!!.next == null) {
        q.next = null
        require(h == h)
        return comb(h, 3, 1)
    }
    if (v1 == null) {
        require(h == h)
        return comb(h, 1, 1)
    }
    return h
}
fun w49(x: Int, y: Int): Int { val q = mkQ(y); val r = f49(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f50(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.next = null
    h = comb(h, a!!.v, 1)
    if (s !is A) {
        if (x > 2) { return 3 }
        return comb(h, 9, 3)
    }
    h = comb(h, a!!.v, 4)
    if ((h % 2 == 0 && h % 2 == 0) && x > 3) {
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 6, 1)
    }
    return h
}
fun w50(x: Int, y: Int): Int { val q = mkQ(y); val r = f50(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f51(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, q.n, 6)
    h = comb(h, q.next!!.n, 9)
    h = comb(h, b!!.v, 3)
    q.next!!.n = 5
    h = comb(h, (b?.v ?: 0), 8)
    if (q.next != null) {
        if (b!!.next == null || a == null) {
            if (x > 2) { return 3 }
            require(h == h)
            return comb(h, 3, 2)
        }
        if (a!!.next == null || b!!.next == null || b?.next == null) {
            h = comb(h, b!!.v, 6)
            return comb(h, 7, 2)
        }
    } else {
        val v1: L? = b
        h = comb(h, a!!.v, 9)
        h = comb(h, a!!.v, 4)
    }
    val v2: L? = a
    if (a?.next == null) return comb(h, 2, 1)
    if (b != null && (y > 2 && q.next!!.next != null)) {
        if (x > 2) { return 3 }
        require(h == h)
        return comb(h, 9, 1)
    }
    return h
}
fun w51(x: Int, y: Int): Int { val q = mkQ(y); val r = f51(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f52(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, q.next!!.n, 4)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        val v2: L? = a?.next
        q.next = Q(x, null)
        q.n = h
        i1++
    }
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        if (b == null || q.next == null) {
            h = comb(h, q.next!!.n, 4)
        } else {
            h = comb(h, a!!.v, 4)
            q.next = Q(x, null)
        }
        h = comb(h, a!!.next!!.v, 9)
        i3++
    }
    if (h % 2 == 0) return comb(h, 0, 1)
    var m4: L? = a?.next
    var m5: L? = b
    q.next!!.n = 5
    h = comb(h, m5!!.v, 3)
    m5 = L(h, null)
    return h
}
fun w52(x: Int, y: Int): Int { val q = mkQ(y); val r = f52(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f53(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (b != null) {
            h = comb(h, a!!.v, 8)
        } else {
            h = comb(h, a!!.next!!.v, 4)
        }
        i1++
    }
    if (a!!.next != null) {
        if (x > 2) { return 3 }
        require(h == h)
        return comb(h, 2, 1)
    }
    if (a == null || a == null) {
        q.next = null
        require(h == h)
        return comb(h, 3, 2)
    }
    if (s !is A) return comb(h, 9, 3)
    val v2: L? = a?.next
    if (v2 == null || b == null || v2 == null) {
        q.next = null
        require(h == h)
        return comb(h, 0, 2)
    }
    return h
}
fun w53(x: Int, y: Int): Int { val q = mkQ(y); val r = f53(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f54(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, (b?.v ?: 8), 0)
    if (s !is A) return comb(h, 9, 3)
    if (b == null) {
        q.next = null
        return comb(h, 9, 1)
    }
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        q.next!!.n = 5
        h = comb(h, a!!.v, 7)
        val v2: L? = b
        i1++
    }
    if (a!!.next != null) return comb(h, 5, 1)
    val v3: L? = b?.next
    return h
}
fun w54(x: Int, y: Int): Int { val q = mkQ(y); val r = f54(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f55(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (q.next != null) return comb(h, 5, 1)
        h = comb(h, grow(@Exclusive q, y), 1)
        if (b!!.next == null || b!!.next == null) return comb(h, 5, 2)
        i1++
    }
    val v2: L? = a
    q.n = h
    h = comb(h, q.next!!.next!!.n, 6)
    if (s !is A) {
        h = comb(h, v2!!.v, 6)
        return comb(h, 6, 3)
    }
    h = comb(h, q.n, 2)
    if (b == null) {
        q.next = null
        return comb(h, 7, 1)
    }
    if ((x > 3 && v2 != null) && y > 2) return comb(h, 6, 1)
    q.next = null
    return h
}
fun w55(x: Int, y: Int): Int { val q = mkQ(y); val r = f55(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f56(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, b!!.next!!.v, 5)
    if (b == null) {
        q.next = Q(x, null)
        if (b!!.next != null) {
            if (b!!.next == null) return comb(h, 7, 1)
            h = comb(h, q.next!!.n, 6)
            if (a!!.next == null || b!!.next == null || a?.next == null) return comb(h, 1, 2)
        } else {
            if (b != null) return comb(h, 9, 1)
        }
        var m1: L? = a
    }
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        q.next = Q(x, null)
        h = comb(h, cut(@Exclusive q), 1)
        if (y > 2) {
            if (a!!.next != null) return comb(h, 7, 1)
        }
        i2++
    }
    if (b == null) {
        if (x > 2) { return 3 }
        require(h == h)
        return comb(h, 3, 1)
    }
    h = comb(h, grow(@Exclusive q, y), 1)
    if (y > 2 && (h % 2 == 0 && q.next != null)) {
        require(h == h)
        q.next = null
        return comb(h, 2, 1)
    }
    q.next = Q(x, null)
    return h
}
fun w56(x: Int, y: Int): Int { val q = mkQ(y); val r = f56(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f57(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = a?.next
    m1 = b?.next
    if (s !is A) return comb(h, 3, 3)
    val v2: L? = a
    if ((x > 3 || h % 2 == 0) && x > 3) {
        h = comb(h, (a?.v ?: 8), 3)
        m1 = m1!!.next
    } else {
        q.next!!.next = null
        val v3: L? = v2
        var m4: L? = a
    }
    var m5: L? = m1
    return h
}
fun w57(x: Int, y: Int): Int { val q = mkQ(y); val r = f57(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f59(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = b
    h = comb(h, m1!!.v, 3)
    if (h % 2 == 0 || x > 3) {
        h = comb(h, q.next!!.n, 0)
        val v2: L? = m1?.next
    }
    val v3: L? = b!!.next
    if (m1?.next == null || m1?.next == null || m1!!.next == null) return comb(h, 7, 2)
    return h
}
fun w59(x: Int, y: Int): Int { val q = mkQ(y); val r = f59(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f60(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, b!!.v, 6)
    var m1: L? = a?.next
    h = comb(h, q.next!!.n, 0)
    m1 = m1
    if (s !is A) {
        if (x > 2) { return 3 }
        return comb(h, 5, 3)
    }
    var m2: L? = a
    if (y > 2 || q.next != null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 4, 1)
    }
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        if (m2 == null || b == null || m1 == null) {
            h = comb(h, m2!!.v, 6)
            h = comb(h, grow(@Exclusive q, x), 7)
            return comb(h, 0, 2)
        }
        i3++
    }
    return h
}
fun w60(x: Int, y: Int): Int { val q = mkQ(y); val r = f60(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f61(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, a!!.v, 8)
    if ((a!!.next != null || h % 2 == 0) && (x > 3 || h % 2 == 0)) return comb(h, 1, 1)
    h = comb(h, a!!.next!!.v, 4)
    if (b!!.next == null || b == null) {
        if (x > 2) { return 3 }
        return comb(h, 9, 2)
    }
    h = comb(h, cut(@Exclusive q), 1)
    if (x > 3) {
        if (h % 2 == 0 || (a != null || b != null)) {
            h = comb(h, b!!.v, 0)
            q.next = Q(x, null)
            h = comb(h, q.next!!.n, 6)
        } else {
            q.n = h
            if (y > 2) {
                h = comb(h, grow(@Exclusive q, x), 7)
                return comb(h, 0, 1)
            }
        }
        q.next = Q(x, null)
        h = comb(h, b!!.v, 8)
    }
    return h
}
fun w61(x: Int, y: Int): Int { val q = mkQ(y); val r = f61(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f62(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, b!!.next!!.v, 4)
    val v1: L? = a!!.next
    q.next!!.next = null
    return h
}
fun w62(x: Int, y: Int): Int { val q = mkQ(y); val r = f62(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f63(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, q.n, 5)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (q.next!!.next == null) {
            if (a == null) return comb(h, 0, 1)
            h = comb(h, b!!.v, 5)
            h = comb(h, cut(@Exclusive q), 1)
        } else {
            q.next!!.n = 5
        }
        if (h % 2 == 0) {
            require(h == h)
            return comb(h, 8, 1)
        }
        i1++
    }
    q.next!!.next = null
    h = comb(h, cut(@Exclusive q), 1)
    if (a != null) {
        require(h == h)
        q.n = 4
        return comb(h, 9, 1)
    }
    return h
}
fun w63(x: Int, y: Int): Int { val q = mkQ(y); val r = f63(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f64(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    val v1: L? = b
    h = comb(h, grow(@Exclusive q, y), 1)
    var m2: L? = b!!.next
    if (v1 == null) {
        if (m2?.next == null) return comb(h, 2, 1)
        h = comb(h, a!!.v, 2)
    }
    var m3: L? = v1
    q.next = Q(x, null)
    h = comb(h, m3!!.v, 9)
    if (m3!!.next != null) {
        h = comb(h, b!!.v, 6)
        return comb(h, 8, 1)
    }
    if (b != null) {
        h = comb(h, a!!.next!!.v, 6)
        q.n = 4
        return comb(h, 0, 1)
    }
    val v4: L? = v1?.next
    return h
}
fun w64(x: Int, y: Int): Int { val q = mkQ(y); val r = f64(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f65(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, (a?.v ?: 7), 8)
    if (a != null || y > 2) return comb(h, 6, 1)
    q.next!!.next = null
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        h = comb(h, a!!.v, 0)
        if (b?.next == null || b == null || a?.next == null) {
            h = comb(h, q.next!!.n, 6)
            return comb(h, 4, 2)
        }
        val v2: L? = a!!.next
        i1++
    }
    q.next!!.n = 5
    if (q.next!!.next != null) {
        val v3: L? = a!!.next
        if (a == null || (b != null && q.next != null)) {
            if (v3!!.next == null) return comb(h, 6, 1)
            val v4: L? = b?.next
            var m5: L? = v4!!.next
        } else {
            h = comb(h, v3!!.next!!.v, 1)
            h = comb(h, q.next!!.n, 4)
            h = comb(h, b!!.v, 4)
        }
    } else {
        if (x > 3) {
            q.n = 4
            return comb(h, 1, 1)
        }
        q.next = Q(x, null)
        val v6: L? = a!!.next
    }
    return h
}
fun w65(x: Int, y: Int): Int { val q = mkQ(y); val r = f65(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f66(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, b!!.v, 4)
    if (s !is A) {
        h = comb(h, a!!.v, 6)
        q.n = 4
        return comb(h, 3, 3)
    }
    val v1: L? = b?.next
    q.next = null
    return h
}
fun w66(x: Int, y: Int): Int { val q = mkQ(y); val r = f66(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f67(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, q.next!!.next!!.n, 4)
    h = comb(h, b!!.v, 4)
    if ((x > 3 || b!!.next == null) || q.next == null) {
        h = comb(h, grow(@Exclusive q, y), 1)
        q.next!!.next = null
        val v1: L? = a?.next
    } else {
        if (a == null || b == null) {
            h = comb(h, (a?.v ?: 3), 6)
            return comb(h, 9, 2)
        }
        if (b == null || (x > 3 && q.next == null)) {
            q.n = 4
            return comb(h, 6, 1)
        }
    }
    if (a != null) {
        if (q.next!!.next != null || y > 2) {
            if (b == null || b == null || b == null) {
                h = comb(h, (a?.v ?: 3), 6)
                q.n = 4
                return comb(h, 3, 2)
            }
            if (x > 3) return comb(h, 7, 1)
        } else {
            if (b != null) {
                h = comb(h, (b?.v ?: 3), 6)
                return comb(h, 6, 1)
            }
            if (b != null) {
                if (x > 2) { return 3 }
                h = comb(h, b!!.v, 6)
                return comb(h, 6, 1)
            }
            q.n = h
        }
        var m2: L? = b
        h = comb(h, m2!!.v, 5)
    } else {
        var i3 = 0
        while (i3 < 2) {
            decreases { 2 - i3 }
            if (b == null || a == null) {
                if (x > 2) { return 3 }
                return comb(h, 6, 2)
            }
            if (b == null || b == null) return comb(h, 1, 2)
            i3++
        }
        if (a == null || b?.next == null || a == null) {
            q.next = null
            h = comb(h, grow(@Exclusive q, x), 7)
            return comb(h, 8, 2)
        }
        q.next = null
    }
    if (h % 2 == 0) {
        h = comb(h, q.next!!.n, 6)
        return comb(h, 1, 1)
    }
    if (s !is A) return comb(h, 6, 3)
    if (a!!.next == null || b!!.next == null) return comb(h, 7, 2)
    if (a == null || b!!.next == null || b == null) return comb(h, 5, 2)
    if ((h % 2 == 0 && b?.next == null) && y > 2) {
        require(h == h)
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 8, 1)
    }
    h = comb(h, b!!.v, 7)
    return h
}
fun w67(x: Int, y: Int): Int { val q = mkQ(y); val r = f67(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f68(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (a != null) {
        q.n = 4
        return comb(h, 6, 1)
    }
    h = comb(h, (b?.v ?: 4), 2)
    if (a == null || b?.next == null) return comb(h, 1, 2)
    if (s !is A) {
        h = comb(h, grow(@Exclusive q, x), 7)
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 9, 3)
    }
    if (b?.next == null) return comb(h, 7, 1)
    if (b != null || y > 2) {
        if (a?.next == null || b == null) {
            if (x > 2) { return 3 }
            return comb(h, 6, 2)
        }
    }
    if (b == null || h % 2 == 0) {
        q.next!!.next = null
    } else {
        if (h % 2 == 0) return comb(h, 2, 1)
    }
    h = comb(h, a!!.v, 2)
    return h
}
fun w68(x: Int, y: Int): Int { val q = mkQ(y); val r = f68(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f69(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (q.next == null && a != null) {
        var m1: L? = b?.next
        m1 = m1?.next
        if (q.next != null) {
            if (x > 2) { return 3 }
            h = comb(h, grow(@Exclusive q, x), 7)
            return comb(h, 1, 1)
        }
    } else {
        if (b == null) {
            if (x > 2) { return 3 }
            h = comb(h, b!!.next!!.v, 6)
            return comb(h, 5, 1)
        }
        if (q.next!!.next == null) {
            require(h == h)
            return comb(h, 9, 1)
        }
    }
    if (s !is A) {
        h = comb(h, (a?.v ?: 4), 6)
        h = comb(h, a!!.v, 6)
        return comb(h, 9, 3)
    }
    h = comb(h, (a?.v ?: 0), 7)
    q.next = null
    if (b?.next != null || (q.next == null || a != null)) {
        q.n = 4
        h = comb(h, b!!.v, 6)
        return comb(h, 0, 1)
    }
    val v2: L? = b
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        q.next = Q(x, null)
        i3++
    }
    return h
}
fun w69(x: Int, y: Int): Int { val q = mkQ(y); val r = f69(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f71(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        h = comb(h, b!!.v, 3)
        i1++
    }
    if (a == null || b == null) {
        require(h == h)
        return comb(h, 7, 2)
    }
    if (q.next!!.next != null && a != null) return comb(h, 4, 1)
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        var m3: L? = b
        if (q.next!!.next != null) {
            m3 = L(h, null)
        } else {
            if (x > 3 && a?.next == null) {
                h = comb(h, b!!.next!!.v, 6)
                return comb(h, 8, 1)
            }
            h = comb(h, m3!!.next!!.v, 6)
            h = comb(h, b!!.v, 4)
        }
        h = comb(h, a!!.v, 9)
        i2++
    }
    if (s !is A) {
        require(h == h)
        if (x > 2) { return 3 }
        return comb(h, 1, 3)
    }
    val v4: L? = b
    h = comb(h, grow(@Exclusive q, y), 1)
    h = comb(h, (a?.v ?: 9), 9)
    return h
}
fun w71(x: Int, y: Int): Int { val q = mkQ(y); val r = f71(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f72(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    val v1: L? = a
    if (h % 2 == 0) {
        if (b == null) {
            q.next = null
            return comb(h, 0, 1)
        }
    } else {
        val v2: L? = v1
    }
    if (s !is A) {
        h = comb(h, grow(@Exclusive q, x), 7)
        q.next = null
        return comb(h, 0, 3)
    }
    if (b == null || b == null || v1 == null) {
        q.n = 4
        q.n = 4
        return comb(h, 6, 2)
    }
    h = comb(h, cut(@Exclusive q), 1)
    q.next = Q(x, null)
    return h
}
fun w72(x: Int, y: Int): Int { val q = mkQ(y); val r = f72(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f73(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, b!!.v, 6)
    if ((a != null && b != null) || (q.next!!.next != null || q.next!!.next != null)) {
        h = comb(h, a!!.next!!.v, 6)
        return comb(h, 6, 1)
    }
    if (y > 2 && (y > 2 && b != null)) {
        q.n = h
        if (q.next == null) {
            q.next = null
            return comb(h, 8, 1)
        }
        var m1: L? = b!!.next
    } else {
        var m2: L? = a
        h = comb(h, a!!.v, 5)
        if (a?.next == null || m2 == null || b == null) {
            q.next = null
            h = comb(h, grow(@Exclusive q, x), 7)
            return comb(h, 8, 2)
        }
    }
    if (a!!.next == null || b == null || b == null) return comb(h, 6, 2)
    h = comb(h, grow(@Exclusive q, y), 1)
    if (b == null || b?.next == null || a?.next == null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        q.n = 4
        return comb(h, 6, 2)
    }
    if (b == null || a!!.next == null) return comb(h, 9, 2)
    q.next!!.next = null
    var m3: L? = b
    return h
}
fun w73(x: Int, y: Int): Int { val q = mkQ(y); val r = f73(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f74(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, b!!.v, 6)
    if (b!!.next == null || b!!.next == null || b == null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 4, 2)
    }
    if (x > 3 || y > 2) return comb(h, 1, 1)
    h = comb(h, q.n, 8)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        h = comb(h, a!!.v, 8)
        h = comb(h, q.next!!.n, 9)
        if (a == null) return comb(h, 1, 1)
        i1++
    }
    if (b == null && q.next!!.next != null) {
        q.n = 4
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 7, 1)
    }
    return h
}
fun w74(x: Int, y: Int): Int { val q = mkQ(y); val r = f74(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f75(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, (a?.v ?: 3), 5)
    q.next = Q(x, null)
    if (s !is A) return comb(h, 7, 3)
    h = comb(h, (b?.v ?: 2), 2)
    q.next!!.n = 5
    h = comb(h, cut(@Exclusive q), 1)
    h = comb(h, a!!.v, 6)
    h = comb(h, s.n, 6)
    return h
}
fun w75(x: Int, y: Int): Int { val q = mkQ(y); val r = f75(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f76(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, (a?.v ?: 9), 2)
    if (s !is A) {
        h = comb(h, q.n, 6)
        q.n = 4
        return comb(h, 3, 3)
    }
    h = comb(h, cut(@Exclusive q), 1)
    h = comb(h, s.n, 2)
    if (y > 2) return comb(h, 8, 1)
    q.next!!.next = null
    return h
}
fun w76(x: Int, y: Int): Int { val q = mkQ(y); val r = f76(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f77(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, q.next!!.n, 0)
    if (s !is A) {
        require(h == h)
        return comb(h, 1, 3)
    }
    h = comb(h, q.next!!.n, 2)
    q.next = null
    if (a == null || b?.next != null) return comb(h, 1, 1)
    h = comb(h, a!!.v, 0)
    val v1: L? = a
    return h
}
fun w77(x: Int, y: Int): Int { val q = mkQ(y); val r = f77(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f78(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, b!!.v, 2)
    h = comb(h, cut(@Exclusive q), 1)
    q.next = null
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        val v2: L? = b
        if (q.next != null) {
            if (q.next != null) return comb(h, 4, 1)
            h = comb(h, q.next!!.next!!.n, 4)
            if (a!!.next == null || b?.next == null || v2!!.next == null) return comb(h, 3, 2)
        }
        i1++
    }
    return h
}
fun w78(x: Int, y: Int): Int { val q = mkQ(y); val r = f78(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f79(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, q.next!!.n, 4)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (x > 3 && (b!!.next == null || a == null)) return comb(h, 4, 1)
        i1++
    }
    q.n = h
    if (s !is A) {
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 6, 3)
    }
    h = comb(h, a!!.next!!.v, 9)
    h = comb(h, grow(@Exclusive q, y), 1)
    if (b == null || a!!.next == null || a == null) return comb(h, 8, 2)
    q.next!!.n = 5
    return h
}
fun w79(x: Int, y: Int): Int { val q = mkQ(y); val r = f79(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f80(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (b == null || b?.next == null) return comb(h, 9, 2)
    if (a != null) {
        q.next = null
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 3, 1)
    }
    if (b?.next != null) return comb(h, 3, 1)
    h = comb(h, a!!.v, 1)
    if (h % 2 == 0) {
        h = comb(h, b!!.v, 6)
        return comb(h, 3, 1)
    }
    var m1: L? = a
    h = comb(h, y, 8)
    return h
}
fun w80(x: Int, y: Int): Int { val q = mkQ(y); val r = f80(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f81(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (a != null && q.next != null) {
        q.n = 4
        if (x > 2) { return 3 }
        return comb(h, 7, 1)
    }
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        var m2: L? = b
        i1++
    }
    if (a == null) {
        h = comb(h, a!!.v, 3)
    } else {
        var m3: L? = b!!.next
        h = comb(h, m3!!.v, 0)
        if (q.next != null) {
            h = comb(h, q.next!!.n, 6)
            return comb(h, 8, 1)
        }
    }
    h = comb(h, grow(@Exclusive q, y), 1)
    if (s !is A) {
        q.next = null
        return comb(h, 0, 3)
    }
    q.next!!.n = 5
    val v4: L? = b!!.next
    return h
}
fun w81(x: Int, y: Int): Int { val q = mkQ(y); val r = f81(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f82(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (b == null || a == null) return comb(h, 5, 2)
    q.next = Q(x, null)
    q.next = Q(x, null)
    h = comb(h, cut(@Exclusive q), 1)
    h = comb(h, cut(@Exclusive q), 1)
    q.next = Q(x, null)
    return h
}
fun w82(x: Int, y: Int): Int { val q = mkQ(y); val r = f82(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f83(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = b!!.next
    q.n = h
    if (m1?.next != null) return comb(h, 9, 1)
    h = comb(h, q.next!!.next!!.n, 1)
    if (b?.next == null || a == null) return comb(h, 2, 2)
    h = comb(h, b!!.next!!.v, 1)
    return h
}
fun w83(x: Int, y: Int): Int { val q = mkQ(y); val r = f83(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f84(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if ((q.next!!.next != null && y > 2) || (x > 3 && q.next != null)) {
        var i1 = 0
        while (i1 < 2) {
            decreases { 2 - i1 }
            h = comb(h, b!!.next!!.v, 0)
            h = comb(h, q.next!!.n, 3)
            h = comb(h, a!!.v, 4)
            i1++
        }
        if (a == null) {
            var m2: L? = b
            if (m2!!.next != null) {
                q.n = 4
                return comb(h, 5, 1)
            }
        }
        if (a == null || b == null) {
            if (x > 2) { return 3 }
            return comb(h, 4, 2)
        }
    }
    var m3: L? = b
    var m4: L? = m3?.next
    h = comb(h, m4!!.v, 4)
    if (s !is A) return comb(h, 6, 3)
    m3 = L(h, null)
    val v5: L? = a
    if ((q.next!!.next == null || x > 3) || (y > 2 || b != null)) {
        require(h == h)
        h = comb(h, m3!!.next!!.v, 6)
        return comb(h, 4, 1)
    }
    return h
}
fun w84(x: Int, y: Int): Int { val q = mkQ(y); val r = f84(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f85(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, a!!.next!!.v, 7)
    h = comb(h, a!!.v, 9)
    if (s !is A) {
        q.next = null
        return comb(h, 5, 3)
    }
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        q.next = Q(x, null)
        if (b != null) {
            val v2: L? = a!!.next
            q.next = null
        }
        i1++
    }
    h = comb(h, q.next!!.next!!.n, 8)
    return h
}
fun w85(x: Int, y: Int): Int { val q = mkQ(y); val r = f85(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f86(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.next = null
    h = comb(h, b!!.v, 3)
    if (s !is A) return comb(h, 0, 3)
    h = comb(h, q.next!!.next!!.n, 1)
    h = comb(h, a!!.next!!.v, 0)
    var m1: L? = b
    h = comb(h, m1!!.v, 1)
    m1 = m1?.next
    return h
}
fun w86(x: Int, y: Int): Int { val q = mkQ(y); val r = f86(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f87(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, grow(@Exclusive q, y), 1)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        q.n = h
        i1++
    }
    if (a?.next == null) return comb(h, 0, 1)
    var m2: L? = a
    q.next!!.n = 5
    if (s !is A) {
        q.next = null
        return comb(h, 5, 3)
    }
    h = comb(h, b!!.v, 7)
    h = comb(h, q.next!!.next!!.n, 1)
    q.next!!.next = null
    if (q.next == null) {
        q.next = null
        h = comb(h, q.next!!.n, 6)
        return comb(h, 0, 1)
    }
    return h
}
fun w87(x: Int, y: Int): Int { val q = mkQ(y); val r = f87(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f88(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    val v1: L? = a
    var m2: L? = v1
    if (v1 != null) return comb(h, 1, 1)
    h = comb(h, (a?.v ?: 9), 0)
    m2 = L(h, null)
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        val v4: L? = a!!.next
        if (y > 2) {
            h = comb(h, grow(@Exclusive q, x), 7)
            q.n = 4
            return comb(h, 5, 1)
        }
        i3++
    }
    if (a == null || m2!!.next == null) {
        q.next = null
        require(h == h)
        return comb(h, 8, 2)
    }
    if (q.next!!.next != null && (x > 3 || q.next != null)) {
        h = comb(h, a!!.v, 9)
        q.next!!.next = null
    }
    var m5: L? = m2
    return h
}
fun w88(x: Int, y: Int): Int { val q = mkQ(y); val r = f88(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f89(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (h % 2 == 0) return comb(h, 8, 1)
    h = comb(h, cut(@Exclusive q), 1)
    h = comb(h, grow(@Exclusive q, y), 1)
    if (s !is A) return comb(h, 4, 3)
    h = comb(h, b!!.v, 5)
    if (q.next!!.next == null) {
        val v1: L? = b!!.next
    } else {
        var m2: L? = a
        val v3: L? = m2
    }
    h = comb(h, x, 8)
    q.next!!.n = 5
    return h
}
fun w89(x: Int, y: Int): Int { val q = mkQ(y); val r = f89(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f90(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (q.next!!.next == null && (a != null && a == null)) {
        h = comb(h, b!!.next!!.v, 4)
        if (q.next == null || (y > 2 && x > 3)) return comb(h, 3, 1)
    }
    if ((x > 3 || q.next!!.next == null) || x > 3) {
        if (x > 2) { return 3 }
        q.next = null
        return comb(h, 7, 1)
    }
    val v1: L? = a
    h = comb(h, a!!.v, 8)
    h = comb(h, a!!.next!!.v, 4)
    if (s !is A) {
        require(h == h)
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 3, 3)
    }
    if ((q.next != null || x > 3) && a?.next != null) {
        var m2: L? = a
        var i3 = 0
        while (i3 < 2) {
            decreases { 2 - i3 }
            m2 = L(h, null)
            i3++
        }
    } else {
        if (x > 3) {
            q.next!!.next = null
        } else {
            h = comb(h, cut(@Exclusive q), 1)
            h = comb(h, q.next!!.n, 5)
        }
        h = comb(h, (a?.v ?: 0), 7)
    }
    h = comb(h, v1!!.v, 2)
    return h
}
fun w90(x: Int, y: Int): Int { val q = mkQ(y); val r = f90(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f91(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (x > 3) return comb(h, 5, 1)
    h = comb(h, q.next!!.next!!.n, 7)
    h = comb(h, a!!.v, 8)
    if (h % 2 == 0) return comb(h, 1, 1)
    if ((q.next == null && a!!.next != null) || a!!.next != null) {
        var m1: L? = a!!.next
    }
    if (h % 2 == 0 || y > 2) return comb(h, 0, 1)
    q.n = h
    return h
}
fun w91(x: Int, y: Int): Int { val q = mkQ(y); val r = f91(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f92(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (a == null || b?.next == null || a == null) return comb(h, 0, 2)
    if (a?.next == null) {
        q.n = 4
        return comb(h, 9, 1)
    }
    q.next = null
    h = comb(h, b!!.v, 0)
    h = comb(h, grow(@Exclusive q, y), 1)
    h = comb(h, a!!.next!!.v, 1)
    q.next!!.n = 5
    h = comb(h, cut(@Exclusive q), 1)
    h = comb(h, b!!.next!!.v, 4)
    q.next!!.next = null
    return h
}
fun w92(x: Int, y: Int): Int { val q = mkQ(y); val r = f92(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f93(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, q.next!!.n, 2)
    q.next!!.n = 5
    if (s !is A) {
        h = comb(h, x, 6)
        return comb(h, 5, 3)
    }
    if (x > 3) return comb(h, 9, 1)
    if (b == null) return comb(h, 1, 1)
    if (b!!.next == null) return comb(h, 8, 1)
    return h
}
fun w93(x: Int, y: Int): Int { val q = mkQ(y); val r = f93(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f94(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, a!!.v, 8)
    var m1: L? = a
    if (m1!!.next != null) {
        q.n = 4
        require(h == h)
        return comb(h, 5, 1)
    }
    if (s !is A) {
        q.next = null
        return comb(h, 1, 3)
    }
    if ((q.next!!.next == null && x > 3) || y > 2) return comb(h, 5, 1)
    if (m1!!.next != null) return comb(h, 8, 1)
    if (b == null) {
        q.n = 4
        return comb(h, 2, 1)
    }
    return h
}
fun w94(x: Int, y: Int): Int { val q = mkQ(y); val r = f94(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f95(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (q.next!!.next == null) return comb(h, 4, 1)
    q.next = null
    q.next!!.next = null
    if (s !is A) {
        h = comb(h, grow(@Exclusive q, x), 7)
        require(h == h)
        return comb(h, 6, 3)
    }
    h = comb(h, b!!.v, 4)
    q.next!!.n = 5
    return h
}
fun w95(x: Int, y: Int): Int { val q = mkQ(y); val r = f95(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f96(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, a!!.v, 3)
    if (s !is A) {
        h = comb(h, a!!.next!!.v, 6)
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 8, 3)
    }
    if (a == null || a!!.next == null) {
        q.next = null
        q.n = 4
        return comb(h, 8, 2)
    }
    h = comb(h, a!!.v, 7)
    h = comb(h, grow(@Exclusive q, y), 1)
    h = comb(h, q.next!!.n, 3)
    q.next = Q(x, null)
    return h
}
fun w96(x: Int, y: Int): Int { val q = mkQ(y); val r = f96(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f97(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, y, 7)
    q.next = null
    h = comb(h, (b?.v ?: 9), 3)
    h = comb(h, q.next!!.n, 4)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (b!!.next != null) {
            if (a == null || a!!.next == null || b == null) {
                q.next = null
                q.n = 4
                return comb(h, 2, 2)
            }
            var m2: L? = b
        }
        var m3: L? = b
        h = comb(h, x, 3)
        i1++
    }
    if (s !is A) {
        require(h == h)
        return comb(h, 4, 3)
    }
    h = comb(h, cut(@Exclusive q), 1)
    h = comb(h, x, 3)
    if ((h % 2 == 0 && q.next != null) || (b != null || q.next == null)) {
        h = comb(h, b!!.v, 6)
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 1, 1)
    }
    h = comb(h, grow(@Exclusive q, y), 1)
    return h
}
fun w97(x: Int, y: Int): Int { val q = mkQ(y); val r = f97(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f98(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (q.next!!.next != null) return comb(h, 6, 1)
    h = comb(h, a!!.v, 4)
    if (q.next!!.next == null) {
        q.n = 4
        h = comb(h, y, 6)
        return comb(h, 0, 1)
    }
    h = comb(h, (b?.v ?: 1), 0)
    q.next!!.n = 5
    return h
}
fun w98(x: Int, y: Int): Int { val q = mkQ(y); val r = f98(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f99(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (a == null || a == null || b == null) return comb(h, 2, 2)
    h = comb(h, (a?.v ?: 2), 9)
    var m1: L? = b
    val v2: L? = a?.next
    if (s !is A) {
        q.n = 4
        return comb(h, 5, 3)
    }
    if (a == null) return comb(h, 0, 1)
    h = comb(h, (m1?.v ?: 2), 5)
    return h
}
fun w99(x: Int, y: Int): Int { val q = mkQ(y); val r = f99(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f100(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, grow(@Exclusive q, y), 1)
    if (q.next == null) return comb(h, 2, 1)
    h = comb(h, cut(@Exclusive q), 1)
    var m1: L? = a
    var m2: L? = b?.next
    if (x > 3 && (y > 2 && m2?.next == null)) return comb(h, 2, 1)
    return h
}
fun w100(x: Int, y: Int): Int { val q = mkQ(y); val r = f100(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f101(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (h % 2 == 0) {
        h = comb(h, q.next!!.next!!.n, 5)
    } else {
        if (h % 2 == 0 && b == null) {
            var m1: L? = b
        }
    }
    q.next = Q(x, null)
    if (s !is A) return comb(h, 5, 3)
    h = comb(h, s.n, 3)
    h = comb(h, q.next!!.n, 5)
    return h
}
fun w101(x: Int, y: Int): Int { val q = mkQ(y); val r = f101(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f102(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (q.next == null && (h % 2 == 0 || b == null)) {
            h = comb(h, q.next!!.n, 6)
            if (x > 2) { return 3 }
            return comb(h, 7, 1)
        }
        i1++
    }
    h = comb(h, b!!.next!!.v, 9)
    h = comb(h, a!!.next!!.v, 5)
    q.next = null
    q.next!!.n = 5
    if (b != null || a == null) return comb(h, 3, 1)
    var m2: L? = a!!.next
    return h
}
fun w102(x: Int, y: Int): Int { val q = mkQ(y); val r = f102(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f103(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.n = h
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (q.next == null) {
            require(h == h)
            return comb(h, 3, 1)
        }
        if (h % 2 == 0) return comb(h, 4, 1)
        i1++
    }
    if (s !is A) {
        h = comb(h, grow(@Exclusive q, x), 7)
        if (x > 2) { return 3 }
        return comb(h, 7, 3)
    }
    q.next!!.n = 5
    if (a!!.next != null && q.next != null) {
        h = comb(h, a!!.next!!.v, 4)
        if (x > 3) {
            h = comb(h, b!!.v, 6)
            if (x > 2) { return 3 }
            return comb(h, 2, 1)
        }
        if (a == null) {
            h = comb(h, grow(@Exclusive q, x), 7)
            if (x > 2) { return 3 }
            return comb(h, 9, 1)
        }
    }
    h = comb(h, b!!.v, 9)
    if (b != null) return comb(h, 4, 1)
    return h
}
fun w103(x: Int, y: Int): Int { val q = mkQ(y); val r = f103(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f104(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (a == null || b == null) return comb(h, 1, 2)
    h = comb(h, cut(@Exclusive q), 1)
    if (q.next != null) return comb(h, 9, 1)
    h = comb(h, q.next!!.n, 1)
    if (b!!.next == null && q.next!!.next != null) {
        require(h == h)
        return comb(h, 0, 1)
    }
    return h
}
fun w104(x: Int, y: Int): Int { val q = mkQ(y); val r = f104(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f105(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, a!!.v, 1)
    if (a == null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 2, 1)
    }
    h = comb(h, a!!.v, 9)
    h = comb(h, b!!.next!!.v, 7)
    q.next = null
    if (b == null) {
        h = comb(h, q.n, 6)
        q.next = null
        return comb(h, 8, 1)
    }
    h = comb(h, cut(@Exclusive q), 1)
    return h
}
fun w105(x: Int, y: Int): Int { val q = mkQ(y); val r = f105(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f106(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if ((q.next == null && h % 2 == 0) && (a == null && x > 3)) {
        q.next = null
        return comb(h, 3, 1)
    }
    val v1: L? = b?.next
    if (b?.next != null) return comb(h, 0, 1)
    if (s !is A) {
        if (x > 2) { return 3 }
        return comb(h, 4, 3)
    }
    h = comb(h, v1!!.next!!.v, 4)
    if (v1!!.next == null || a == null || a!!.next == null) {
        if (x > 2) { return 3 }
        return comb(h, 6, 2)
    }
    h = comb(h, cut(@Exclusive q), 1)
    h = comb(h, grow(@Exclusive q, y), 1)
    return h
}
fun w106(x: Int, y: Int): Int { val q = mkQ(y); val r = f106(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f107(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = b!!.next
    if (m1!!.next == null || b == null || b!!.next == null) return comb(h, 6, 2)
    q.next = null
    if (s !is A) {
        if (x > 2) { return 3 }
        require(h == h)
        return comb(h, 9, 3)
    }
    if (a!!.next == null && x > 3) {
        q.n = 4
        if (x > 2) { return 3 }
        return comb(h, 3, 1)
    }
    h = comb(h, (m1?.v ?: 1), 2)
    if (q.next != null) {
        if ((m1!!.next != null || m1?.next == null) || (x > 3 || y > 2)) {
            m1 = m1
        }
        var m2: L? = a!!.next
        h = comb(h, q.next!!.n, 0)
    }
    m1 = null
    h = comb(h, a!!.v, 4)
    return h
}
fun w107(x: Int, y: Int): Int { val q = mkQ(y); val r = f107(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f108(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, (b?.v ?: 4), 8)
    q.next!!.next = null
    h = comb(h, cut(@Exclusive q), 1)
    if (a!!.next != null) return comb(h, 2, 1)
    if (a == null || a == null || b!!.next == null) return comb(h, 7, 2)
    if (s !is A) return comb(h, 2, 3)
    q.n = h
    if (a!!.next == null) {
        require(h == h)
        require(h == h)
        return comb(h, 2, 1)
    }
    if (q.next!!.next == null) {
        h = comb(h, s.n, 6)
        h = comb(h, b!!.next!!.v, 6)
        return comb(h, 6, 1)
    }
    if (b == null || b == null || b == null) return comb(h, 5, 2)
    if (b != null) {
        if (q.next != null) return comb(h, 2, 1)
        if (a != null) {
            h = comb(h, grow(@Exclusive q, x), 7)
            return comb(h, 0, 1)
        }
        if (a == null) return comb(h, 7, 1)
    } else {
        if (q.next == null) return comb(h, 5, 1)
    }
    return h
}
fun w108(x: Int, y: Int): Int { val q = mkQ(y); val r = f108(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f109(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (a == null && h % 2 == 0) return comb(h, 4, 1)
        i1++
    }
    h = comb(h, q.next!!.n, 4)
    if (a!!.next == null || a!!.next == null || a!!.next == null) {
        h = comb(h, x, 6)
        if (x > 2) { return 3 }
        return comb(h, 0, 2)
    }
    if (a!!.next == null || a == null) return comb(h, 7, 2)
    if (s !is A) return comb(h, 5, 3)
    q.next = null
    var m2: L? = b
    if ((q.next == null && y > 2) && b != null) return comb(h, 3, 1)
    return h
}
fun w109(x: Int, y: Int): Int { val q = mkQ(y); val r = f109(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f110(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (x > 3) return comb(h, 2, 1)
    q.next!!.n = 5
    h = comb(h, (a?.v ?: 2), 8)
    if (b!!.next == null || a == null) return comb(h, 5, 2)
    h = comb(h, grow(@Exclusive q, y), 1)
    if (a!!.next == null || a?.next == null) {
        q.next = null
        return comb(h, 3, 2)
    }
    if (a == null || a!!.next != null) {
        if (a != null) {
            h = comb(h, a!!.v, 4)
            h = comb(h, q.n, 4)
        }
        if (q.next == null || b != null) {
            q.n = 4
            q.n = 4
            return comb(h, 4, 1)
        }
    }
    var m1: L? = a!!.next
    return h
}
fun w110(x: Int, y: Int): Int { val q = mkQ(y); val r = f110(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f111(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.next!!.n = 5
    h = comb(h, b!!.v, 9)
    if (x > 3) return comb(h, 9, 1)
    q.next = Q(x, null)
    if (x > 3) {
        h = comb(h, b!!.v, 0)
        if (y > 2 && h % 2 == 0) return comb(h, 6, 1)
        q.next = null
    }
    if (b == null || b == null || a!!.next == null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        if (x > 2) { return 3 }
        return comb(h, 9, 2)
    }
    return h
}
fun w111(x: Int, y: Int): Int { val q = mkQ(y); val r = f111(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f113(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (y > 2) {
        h = comb(h, b!!.v, 8)
        q.next!!.next = null
        h = comb(h, q.next!!.n, 8)
    } else {
        if (b == null) return comb(h, 7, 1)
        if (q.next == null) return comb(h, 2, 1)
    }
    q.next!!.next = null
    h = comb(h, grow(@Exclusive q, y), 1)
    q.next = Q(x, null)
    if (q.next!!.next != null || q.next!!.next == null) {
        require(h == h)
        if (x > 2) { return 3 }
        return comb(h, 0, 1)
    }
    if (s !is A) {
        q.n = 4
        return comb(h, 6, 3)
    }
    var m1: L? = b
    h = comb(h, y, 4)
    var m2: L? = m1
    if (x > 3) {
        h = comb(h, grow(@Exclusive q, x), 7)
        require(h == h)
        return comb(h, 3, 1)
    }
    h = comb(h, m2!!.v, 1)
    return h
}
fun w113(x: Int, y: Int): Int { val q = mkQ(y); val r = f113(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f114(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, q.n, 1)
    q.next!!.next = null
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        q.next = Q(x, null)
        q.next!!.n = 5
        i1++
    }
    if (a?.next != null) {
        q.next = null
        return comb(h, 1, 1)
    }
    q.n = h
    q.next = null
    h = comb(h, a!!.v, 5)
    h = comb(h, cut(@Exclusive q), 1)
    q.next = Q(x, null)
    return h
}
fun w114(x: Int, y: Int): Int { val q = mkQ(y); val r = f114(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f115(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (x > 3) return comb(h, 2, 1)
    h = comb(h, (b?.v ?: 5), 6)
    if (q.next != null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 4, 1)
    }
    h = comb(h, x, 4)
    h = comb(h, a!!.next!!.v, 5)
    if ((q.next!!.next != null && q.next == null) && (q.next!!.next != null || h % 2 == 0)) return comb(h, 4, 1)
    return h
}
fun w115(x: Int, y: Int): Int { val q = mkQ(y); val r = f115(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f116(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, cut(@Exclusive q), 1)
    if (s !is A) {
        q.next = null
        return comb(h, 6, 3)
    }
    if (q.next != null && (y > 2 && a?.next == null)) {
        h = comb(h, grow(@Exclusive q, x), 7)
        h = comb(h, b!!.v, 6)
        return comb(h, 1, 1)
    }
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        q.next!!.next = null
        i1++
    }
    h = comb(h, (a?.v ?: 0), 3)
    q.next = Q(x, null)
    h = comb(h, a!!.v, 2)
    return h
}
fun w116(x: Int, y: Int): Int { val q = mkQ(y); val r = f116(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f117(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (a?.next != null) {
        h = comb(h, cut(@Exclusive q), 1)
        q.next!!.n = 5
        h = comb(h, b!!.v, 2)
    } else {
        var m1: L? = a!!.next
    }
    h = comb(h, grow(@Exclusive q, y), 1)
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        h = comb(h, x, 9)
        q.next!!.n = 5
        i2++
    }
    h = comb(h, q.n, 1)
    q.next = Q(x, null)
    q.next!!.n = 5
    if (a != null) {
        require(h == h)
        return comb(h, 3, 1)
    }
    q.next!!.n = 5
    return h
}
fun w117(x: Int, y: Int): Int { val q = mkQ(y); val r = f117(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f118(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (a?.next == null || b == null) {
        q.n = 4
        return comb(h, 6, 2)
    }
    if (q.next == null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 6, 1)
    }
    q.next = Q(x, null)
    if (s !is A) {
        if (x > 2) { return 3 }
        return comb(h, 2, 3)
    }
    if (h % 2 == 0) {
        q.n = 4
        return comb(h, 0, 1)
    }
    if (b != null || q.next!!.next == null) {
        h = comb(h, a!!.v, 7)
        h = comb(h, grow(@Exclusive q, y), 1)
    }
    q.next = Q(x, null)
    return h
}
fun w118(x: Int, y: Int): Int { val q = mkQ(y); val r = f118(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f119(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = b
    if (s !is A) {
        require(h == h)
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 6, 3)
    }
    val v2: L? = a!!.next
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        q.n = h
        h = comb(h, q.next!!.n, 3)
        i3++
    }
    if (m1 == null) {
        h = comb(h, m1!!.v, 6)
        return comb(h, 2, 1)
    }
    h = comb(h, grow(@Exclusive q, y), 1)
    return h
}
fun w119(x: Int, y: Int): Int { val q = mkQ(y); val r = f119(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f120(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (q.next!!.next != null && (a!!.next == null || x > 3)) return comb(h, 1, 1)
    h = comb(h, b!!.v, 5)
    q.next = null
    if (s !is A) return comb(h, 0, 3)
    q.next!!.n = 5
    var m1: L? = a!!.next
    return h
}
fun w120(x: Int, y: Int): Int { val q = mkQ(y); val r = f120(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f121(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    val v1: L? = b
    h = comb(h, grow(@Exclusive q, y), 1)
    if (a!!.next != null) {
        if (x > 2) { return 3 }
        h = comb(h, b!!.next!!.v, 6)
        return comb(h, 2, 1)
    }
    if (v1!!.next == null || b!!.next == null || a?.next == null) {
        h = comb(h, grow(@Exclusive q, x), 7)
        q.next = null
        return comb(h, 6, 2)
    }
    h = comb(h, cut(@Exclusive q), 1)
    val v2: L? = a
    h = comb(h, q.next!!.next!!.n, 6)
    h = comb(h, q.next!!.n, 8)
    return h
}
fun w121(x: Int, y: Int): Int { val q = mkQ(y); val r = f121(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f122(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.next = Q(x, null)
    q.next!!.next = null
    if ((x > 3 || h % 2 == 0) || b != null) {
        q.n = 4
        if (x > 2) { return 3 }
        return comb(h, 2, 1)
    }
    var m1: L? = b
    h = comb(h, m1!!.v, 1)
    if (b == null && b == null) return comb(h, 6, 1)
    val v2: L? = b
    return h
}
fun w122(x: Int, y: Int): Int { val q = mkQ(y); val r = f122(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f123(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, y, 3)
    q.next!!.n = 5
    val v1: L? = b
    if ((a!!.next == null && y > 2) && q.next!!.next != null) {
        q.n = h
        if (b!!.next == null || b?.next == null || v1 == null) {
            h = comb(h, v1!!.next!!.v, 6)
            q.n = 4
            return comb(h, 1, 2)
        }
    } else {
        h = comb(h, grow(@Exclusive q, y), 1)
        var m2: L? = b!!.next
        var m3: L? = b
    }
    val v4: L? = b
    q.n = h
    return h
}
fun w123(x: Int, y: Int): Int { val q = mkQ(y); val r = f123(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f124(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        h = comb(h, grow(@Exclusive q, y), 1)
        h = comb(h, q.next!!.n, 8)
        q.next = null
        i1++
    }
    h = comb(h, q.n, 8)
    if (a == null && q.next == null) return comb(h, 0, 1)
    if (q.next != null) {
        q.n = 4
        return comb(h, 2, 1)
    }
    var m2: L? = b
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        h = comb(h, q.next!!.n, 3)
        h = comb(h, grow(@Exclusive q, y), 1)
        i3++
    }
    val v4: L? = b
    if (q.next == null && (a != null || x > 3)) {
        if (x > 2) { return 3 }
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 7, 1)
    }
    return h
}
fun w124(x: Int, y: Int): Int { val q = mkQ(y); val r = f124(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f126(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.next!!.next = null
    val v1: L? = b
    if (a?.next != null || v1?.next == null) return comb(h, 8, 1)
    h = comb(h, a!!.v, 8)
    val v2: L? = a
    val v3: L? = b!!.next
    h = comb(h, v2!!.next!!.v, 2)
    h = comb(h, v3!!.next!!.v, 7)
    q.next = null
    q.next!!.next = null
    return h
}
fun w126(x: Int, y: Int): Int { val q = mkQ(y); val r = f126(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f127(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = a
    if (q.next != null || a != null) {
        if (m1!!.next != null) return comb(h, 1, 1)
    }
    val v2: L? = m1
    var m3: L? = m1
    if ((a != null && m3?.next == null) || (h % 2 == 0 && x > 3)) {
        h = comb(h, x, 7)
    }
    h = comb(h, a!!.v, 5)
    return h
}
fun w127(x: Int, y: Int): Int { val q = mkQ(y); val r = f127(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f128(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if ((y > 2 && q.next!!.next != null) && q.next!!.next != null) {
        h = comb(h, a!!.next!!.v, 6)
        return comb(h, 8, 1)
    }
    if (b?.next == null) {
        require(h == h)
        return comb(h, 1, 1)
    }
    h = comb(h, a!!.next!!.v, 7)
    q.next = null
    if (s !is A) {
        h = comb(h, a!!.next!!.v, 6)
        return comb(h, 4, 3)
    }
    val v1: L? = a
    if (v1 == null) {
        if (b!!.next == null || b == null) {
            h = comb(h, b!!.v, 6)
            return comb(h, 9, 2)
        }
    } else {
        h = comb(h, q.next!!.next!!.n, 4)
        if (b?.next == null || b!!.next == null || a == null) {
            q.n = 4
            return comb(h, 2, 2)
        }
        var i2 = 0
        while (i2 < 2) {
            decreases { 2 - i2 }
            h = comb(h, v1!!.v, 4)
            i2++
        }
    }
    return h
}
fun w128(x: Int, y: Int): Int { val q = mkQ(y); val r = f128(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f129(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (q.next!!.next != null) {
        if (q.next == null || b == null) return comb(h, 6, 1)
    }
    q.next = null
    if (y > 2) {
        if (x > 2) { return 3 }
        return comb(h, 9, 1)
    }
    q.next!!.next = null
    h = comb(h, a!!.v, 5)
    var m1: L? = a?.next
    var m2: L? = m1?.next
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        h = comb(h, x, 8)
        var m4: L? = m1?.next
        i3++
    }
    var i5 = 0
    while (i5 < 2) {
        decreases { 2 - i5 }
        h = comb(h, m2!!.v, 7)
        var m6: L? = a?.next
        val v7: L? = m6?.next
        i5++
    }
    if ((m2 != null || h % 2 == 0) || m2 == null) return comb(h, 3, 1)
    return h
}
fun w129(x: Int, y: Int): Int { val q = mkQ(y); val r = f129(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f130(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.n = h
    q.next = null
    val v1: L? = b
    if (s !is A) return comb(h, 6, 3)
    q.next!!.next = null
    h = comb(h, grow(@Exclusive q, y), 1)
    return h
}
fun w130(x: Int, y: Int): Int { val q = mkQ(y); val r = f130(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f132(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, a!!.v, 4)
    h = comb(h, q.next!!.n, 7)
    if (x > 3) {
        h = comb(h, a!!.v, 7)
    } else {
        if (a != null) {
            q.next!!.n = 5
        }
    }
    if (a == null) return comb(h, 9, 1)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if ((x > 3 && a!!.next == null) || (a!!.next != null || y > 2)) {
            q.next = null
            h = comb(h, grow(@Exclusive q, x), 7)
            return comb(h, 8, 1)
        }
        if (a == null || b == null) return comb(h, 7, 1)
        if (b != null) {
            q.n = 4
            if (x > 2) { return 3 }
            return comb(h, 4, 1)
        }
        i1++
    }
    q.next = Q(x, null)
    val v2: L? = b
    return h
}
fun w132(x: Int, y: Int): Int { val q = mkQ(y); val r = f132(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f133(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    val v1: L? = a?.next
    if (q.next!!.next != null) return comb(h, 2, 1)
    q.next!!.n = 5
    if (s !is A) {
        require(h == h)
        q.next = null
        return comb(h, 1, 3)
    }
    if (v1!!.next == null || x > 3) return comb(h, 2, 1)
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        if (y > 2 && x > 3) {
            h = comb(h, q.next!!.next!!.n, 8)
        } else {
            h = comb(h, b!!.v, 2)
        }
        i2++
    }
    if (b!!.next != null) return comb(h, 5, 1)
    return h
}
fun w133(x: Int, y: Int): Int { val q = mkQ(y); val r = f133(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f134(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (b == null || b == null || b == null) {
        q.next = null
        h = comb(h, (a?.v ?: 8), 6)
        return comb(h, 2, 2)
    }
    h = comb(h, a!!.next!!.v, 2)
    var m1: L? = a
    m1 = a?.next
    return h
}
fun w134(x: Int, y: Int): Int { val q = mkQ(y); val r = f134(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f135(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (q.next != null || (q.next == null || x > 3)) {
        h = comb(h, b!!.v, 6)
        val v1: L? = b
        var m2: L? = a!!.next
    }
    if (a == null || b == null) {
        q.n = 4
        return comb(h, 7, 2)
    }
    if (a == null) return comb(h, 7, 1)
    val v3: L? = a!!.next
    if (b != null) return comb(h, 4, 1)
    return h
}
fun w135(x: Int, y: Int): Int { val q = mkQ(y); val r = f135(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f136(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = a
    h = comb(h, a!!.v, 1)
    var m2: L? = b
    if (s !is A) return comb(h, 3, 3)
    if (q.next == null) return comb(h, 5, 1)
    if (m1?.next == null || m2!!.next == null || m1!!.next == null) {
        q.next = null
        return comb(h, 6, 2)
    }
    if (q.next == null && (m1 == null || y > 2)) {
        require(h == h)
        return comb(h, 9, 1)
    }
    h = comb(h, s.n, 7)
    return h
}
fun w136(x: Int, y: Int): Int { val q = mkQ(y); val r = f136(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f137(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    val v1: L? = a?.next
    if ((a != null && q.next == null) || h % 2 == 0) {
        if (v1 == null || a == null) return comb(h, 9, 2)
        val v2: L? = a
    }
    h = comb(h, q.n, 6)
    if (h % 2 == 0 && q.next!!.next == null) {
        h = comb(h, grow(@Exclusive q, y), 1)
    }
    q.next!!.n = 5
    h = comb(h, b!!.v, 5)
    h = comb(h, q.n, 3)
    if (a?.next == null || b == null || b == null) return comb(h, 4, 2)
    return h
}
fun w137(x: Int, y: Int): Int { val q = mkQ(y); val r = f137(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f138(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = b?.next
    m1 = m1?.next
    var m2: L? = a!!.next
    val v3: L? = a
    if (m2 == null) return comb(h, 3, 1)
    if (v3 == null) return comb(h, 8, 1)
    h = comb(h, cut(@Exclusive q), 1)
    return h
}
fun w138(x: Int, y: Int): Int { val q = mkQ(y); val r = f138(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f139(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = b?.next
    if (b == null || b!!.next == null) return comb(h, 3, 2)
    if (y > 2) {
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 2, 1)
    }
    if (s !is A) {
        h = comb(h, grow(@Exclusive q, x), 7)
        return comb(h, 1, 3)
    }
    if (a != null) {
        q.next = null
        h = comb(h, q.next!!.n, 6)
        return comb(h, 0, 1)
    }
    h = comb(h, m1!!.v, 9)
    h = comb(h, x, 2)
    if (x > 3) {
        h = comb(h, grow(@Exclusive q, x), 7)
        require(h == h)
        return comb(h, 2, 1)
    }
    val v2: L? = a!!.next
    return h
}
fun w139(x: Int, y: Int): Int { val q = mkQ(y); val r = f139(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f140(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        q.n = h
        if (y > 2) {
            if (x > 2) { return 3 }
            return comb(h, 5, 1)
        }
        i1++
    }
    h = comb(h, x, 0)
    h = comb(h, b!!.next!!.v, 7)
    h = comb(h, cut(@Exclusive q), 1)
    if (s !is A) {
        h = comb(h, grow(@Exclusive q, x), 7)
        if (x > 2) { return 3 }
        return comb(h, 5, 3)
    }
    if (y > 2 || b?.next == null) {
        var i2 = 0
        while (i2 < 2) {
            decreases { 2 - i2 }
            q.next!!.n = 5
            i2++
        }
        if (q.next == null && b!!.next != null) {
            if (x > 2) { return 3 }
            if (x > 2) { return 3 }
            return comb(h, 3, 1)
        }
        h = comb(h, cut(@Exclusive q), 1)
    }
    if (q.next!!.next != null) return comb(h, 8, 1)
    if (q.next!!.next != null) {
        q.n = 4
        return comb(h, 8, 1)
    }
    return h
}
fun w140(x: Int, y: Int): Int { val q = mkQ(y); val r = f140(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f141(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (x > 3) {
        require(h == h)
        q.next = null
        return comb(h, 4, 1)
    }
    if (q.next != null) return comb(h, 0, 1)
    q.n = h
    if ((b == null || q.next!!.next == null) && (b != null && x > 3)) return comb(h, 9, 1)
    h = comb(h, grow(@Exclusive q, y), 1)
    val v1: L? = b!!.next
    if (v1 == null && (y > 2 && y > 2)) {
        require(h == h)
        return comb(h, 0, 1)
    }
    return h
}
fun w141(x: Int, y: Int): Int { val q = mkQ(y); val r = f141(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f142(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = a!!.next
    if (m1!!.next != null && (q.next!!.next != null || x > 3)) {
        var m2: L? = a
        q.next!!.n = 5
        h = comb(h, (a?.v ?: 1), 5)
    } else {
        val v3: L? = a
        q.n = h
        if ((m1 != null || h % 2 == 0) || v3!!.next != null) return comb(h, 9, 1)
    }
    m1 = b!!.next
    if (y > 2 || (x > 3 || q.next!!.next != null)) {
        require(h == h)
        return comb(h, 7, 1)
    }
    if (a == null || m1 == null || a == null) return comb(h, 6, 2)
    return h
}
fun w142(x: Int, y: Int): Int { val q = mkQ(y); val r = f142(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f143(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        if (h % 2 == 0) {
            h = comb(h, q.next!!.n, 3)
        }
        if (a == null) return comb(h, 9, 1)
        val v2: L? = a
        i1++
    }
    h = comb(h, a!!.v, 7)
    h = comb(h, (a?.v ?: 3), 4)
    h = comb(h, cut(@Exclusive q), 1)
    h = comb(h, b!!.v, 5)
    if (s !is A) {
        require(h == h)
        return comb(h, 6, 3)
    }
    if ((h % 2 == 0 && a?.next == null) && (h % 2 == 0 && a == null)) {
        if (h % 2 == 0 && x > 3) {
            var m3: L? = b
            if (q.next!!.next == null) {
                if (x > 2) { return 3 }
                return comb(h, 0, 1)
            }
        }
        var m4: L? = a
        if (x > 3) {
            h = comb(h, (b?.v ?: 5), 7)
        }
    } else {
        if (q.next!!.next != null && y > 2) {
            h = comb(h, a!!.v, 0)
            val v5: L? = a!!.next
        } else {
            h = comb(h, s.n, 5)
            var m6: L? = b?.next
            if (m6 == null || m6 == null || a!!.next == null) {
                require(h == h)
                if (x > 2) { return 3 }
                return comb(h, 5, 2)
            }
        }
        if (x > 3) {
            h = comb(h, q.next!!.n, 4)
            var m7: L? = b
        }
        if (x > 3) {
            q.next = null
            h = comb(h, a!!.next!!.v, 6)
            return comb(h, 2, 1)
        }
    }
    h = comb(h, a!!.v, 5)
    h = comb(h, a!!.v, 2)
    return h
}
fun w143(x: Int, y: Int): Int { val q = mkQ(y); val r = f143(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f144(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.next!!.next = null
    var m1: L? = b!!.next
    h = comb(h, q.next!!.n, 4)
    m1 = a!!.next
    h = comb(h, q.n, 6)
    m1 = b
    m1 = null
    return h
}
fun w144(x: Int, y: Int): Int { val q = mkQ(y); val r = f144(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f145(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    q.next = null
    if (s !is A) {
        require(h == h)
        require(h == h)
        return comb(h, 0, 3)
    }
    if (b!!.next != null) return comb(h, 8, 1)
    h = comb(h, q.next!!.n, 5)
    var m1: L? = a
    m1 = a
    return h
}
fun w145(x: Int, y: Int): Int { val q = mkQ(y); val r = f145(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f146(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    var m1: L? = a
    m1 = b!!.next
    h = comb(h, a!!.v, 9)
    h = comb(h, y, 3)
    if (s !is A) return comb(h, 6, 3)
    val v2: L? = a
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        if (b != null) return comb(h, 9, 1)
        i3++
    }
    return h
}
fun w146(x: Int, y: Int): Int { val q = mkQ(y); val r = f146(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f147(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (q.next == null) {
        var m1: L? = b
        if (b == null && (q.next!!.next == null && m1!!.next != null)) {
            if (q.next!!.next == null) return comb(h, 3, 1)
        }
    } else {
        q.next!!.next = null
        if (a!!.next == null) {
            h = comb(h, (b?.v ?: 2), 9)
        }
        h = comb(h, q.next!!.n, 2)
    }
    if (s !is A) {
        h = comb(h, y, 6)
        q.next = null
        return comb(h, 9, 3)
    }
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        if (b!!.next == null) {
            h = comb(h, a!!.next!!.v, 6)
            h = comb(h, grow(@Exclusive q, x), 7)
            return comb(h, 9, 1)
        }
        if (a!!.next == null || a!!.next == null) return comb(h, 0, 2)
        i2++
    }
    q.next = null
    h = comb(h, b!!.v, 2)
    h = comb(h, a!!.v, 5)
    return h
}
fun w147(x: Int, y: Int): Int { val q = mkQ(y); val r = f147(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f148(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, a!!.next!!.v, 7)
    if (q.next != null) {
        q.next = null
        return comb(h, 1, 1)
    }
    h = comb(h, q.next!!.n, 3)
    val v1: L? = a!!.next
    return h
}
fun w148(x: Int, y: Int): Int { val q = mkQ(y); val r = f148(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }

fun f149(a: L?, b: L?, s: S, @Exclusive q: Q, x: Int, y: Int): Int {
    var h = 1
    if (y > 2) {
        var m1: L? = a!!.next
        var m2: L? = a!!.next
        if (q.next == null) {
            q.n = 4
            h = comb(h, b!!.v, 6)
            return comb(h, 3, 1)
        }
    }
    h = comb(h, a!!.v, 2)
    if (s !is A) return comb(h, 2, 3)
    if ((a != null || q.next == null) || (y > 2 || y > 2)) return comb(h, 7, 1)
    if (a?.next == null || a == null || b == null) return comb(h, 0, 2)
    h = comb(h, (a?.v ?: 4), 2)
    if (y > 2 || a == null) return comb(h, 6, 1)
    if (b != null) {
        q.next = null
        h = comb(h, a!!.v, 6)
        return comb(h, 5, 1)
    }
    return h
}
fun w149(x: Int, y: Int): Int { val q = mkQ(y); val r = f149(mkL(x), mkL(y), mkS(y), @Exclusive q, x, y); return comb(r, lookQ(@Borrow q), 1) }
