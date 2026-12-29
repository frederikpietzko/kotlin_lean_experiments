package bank.core

// Generated at random, except for the first part. Lambdas that run in place: scope functions, repeat, own inline functions.

import korrekt.*


class A(var n: Int) {
    @Borrow fun mlook(): Int = n
    @Exclusive fun mchg(v: Int): Int { val o = n; n = v; return o }
    @Unique fun mkeep(): A { n = 41; return this }
    @Exclusive fun maddFrom(@Borrow o: A): Int { n = o.n; return 5 }
    @Borrow fun mreadThen(@Exclusive o: A): Int { o.n = n; return 6 }
    @Unique fun mtakeAnd(@Borrow o: A): Int { n = 9; return o.n }
    @Borrow fun mandTake(@Unique o: A): Int { o.n = 9; return n }
}
class B(var x: A, var y: A, var k: Int) {
    @Borrow fun mlook(): Int = comb(x.n, y.n, k)
    @Exclusive fun mchg(v: Int): Int { val o = x.n; x.n = v; k = 3; return o }
    @Exclusive fun mrepl(v: Int): Int { x = A(v); return 2 }
    @Unique fun mkeep(): B { k = 42; return this }
    @Exclusive fun mwithA(@Borrow o: A): Int { x.n = o.n; return 7 }
    @Exclusive fun msetX(@Unique o: A): Int { x = o; return 8 }
}
class C(var p: B, var q: A) {
    @Borrow fun mlook(): Int = comb(p.mlook(), q.n, 1)
    @Exclusive fun mchg(v: Int): Int { q.n = v; p.x.n = v; return 4 }
    @Unique fun mkeep(): C { q.n = 43; return this }
}
fun lim(i: Int): Int = i % 1000
fun comb(a: Int, b: Int, c: Int): Int = ((lim(a) * 7 + lim(b)) * 7 + lim(c)) % 10007
fun lookA(@Borrow a: A): Int = a.mlook()
fun lookB(@Borrow a: B): Int = a.mlook()
fun lookC(@Borrow a: C): Int = a.mlook()
fun chgA(@Exclusive a: A, v: Int): Int = a.mchg(v)
fun chgB(@Exclusive a: B, v: Int): Int = a.mchg(v)
fun chgC(@Exclusive a: C, v: Int): Int = a.mchg(v)
fun repl(@Exclusive a: B, v: Int): Int = a.mrepl(v)
fun keepA(@Unique a: A): A = a.mkeep()
fun keepB(@Unique a: B): B = a.mkeep()
fun keepC(@Unique a: C): C = a.mkeep()
fun addFrom(@Exclusive a: A, @Borrow o: A): Int = a.maddFrom(@Borrow o)
fun readThen(@Borrow a: A, @Exclusive o: A): Int = a.mreadThen(@Exclusive o)
fun takeAnd(@Unique a: A, @Borrow o: A): Int = a.mtakeAnd(@Borrow o)
fun andTake(@Borrow a: A, @Unique o: A): Int = a.mandTake(o)
fun withA(@Exclusive a: B, @Borrow o: A): Int = a.mwithA(@Borrow o)
fun setX(@Exclusive a: B, @Unique o: A): Int = a.msetX(o)
fun mkA(v: Int): A = A(lim(v))
fun mkB(v: Int, w: Int): B = B(A(lim(v)), A(lim(w)), 5)
fun mkC(v: Int, w: Int): C = C(mkB(v, w), A(6))

internal inline fun twiceDo(f: (Int) -> Unit) { f(1); f(2) }
internal inline fun upTo(n: Int, f: (Int) -> Unit) { var i = 0; while (i < n) { decreases { n - i }; f(i); i++ } }
internal inline fun lendX(@Exclusive a: A, f: (A) -> Int): Int { a.n = lim(a.n) + 1; val r = f(a); a.n = lim(a.n) + r % 5; return r }
internal inline fun lookAt(@Borrow b: B, f: (A) -> Int): Int { if (b.k > 4) return f(b.x); return f(b.y) }
internal inline fun giveA(@Unique a: A, f: (A) -> A): A { val x = f(a); x.n = lim(x.n) + 1; return x }
internal inline fun <T> pickOne(c: Boolean, a: () -> T, b: () -> T): T = if (c) a() else b()

fun f0(@Exclusive p0: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, p0.mchg(p0.x.n), 1)
    @Exclusive val a1: A = p0.x
    h = comb(h, a1.n, 1)
    @Exclusive val a2: A = a1
    p0.y.n = p0.x.n
    h = comb(h, p0.y.n, 1)
    return h
}
fun w0(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val r = f0(@Exclusive o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f1(@Exclusive p0: A, @Exclusive p1: A, @Exclusive p2: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    @Borrow val a1: A = p2.y
    @Borrow var b2: B = if (c1) p2 else p2
    @Exclusive val a3: A = p2.x
    return h
}
fun w1(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val o1 = mkA(3)
    val o2 = mkB(y, y)
    val r = f1(@Exclusive o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookA(@Borrow o0), 1), lookA(@Borrow o1), 1), lookB(@Borrow o2), 1)
}
fun f9(@Borrow p0: A, @Exclusive p1: C, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, readThen(@Borrow p1.p.y, @Exclusive p1.q), 1)
    h = comb(h, p1.mchg(y), 1)
    h = comb(h, lookA(@Borrow p1.q), 1)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        i1++
        @Exclusive val a2: A = p1.q
        run {
            @Borrow var b3: B = if (c1) p1.p else p1.p
            @Borrow val a4: A = b3.y
            Unit
        }
        p1.q.n = p1.p.y.n
    }
    h = comb(h, lendX(@Exclusive p1.q) { l5 -> p1.p.y.n = p1.p.x.n; p1.p.y.n = 5; p1.p.y.n }, 1)
    @Exclusive val c6: C = p1
    return h
}
fun w9(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val o1 = mkC(x, y)
    val r = f9(@Borrow o0, @Exclusive o1, x, y)
    return comb(comb(r, lookA(@Borrow o0), 1), lookC(@Borrow o1), 1)
}
fun f15(@Unique p0: A, @Unique p1: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    var b1: B = p1
    @Exclusive val a2: A = b1.y
    b1.x.n = p0.n
    h = comb(h, 27, 1)
    return h
}
fun w15(x: Int, y: Int): Int {
    val r = f15(mkA(x), mkB(x, y), x, y)
    return r
}
fun f19(@Exclusive p0: B, @Exclusive p1: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    var a1: A = mkA(8)
    var c2: C = mkC(1, x)
    c2.q = c2.p.x
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        i3++
        h = comb(h, p1.x.n, 1)
    }
    return h
}
fun w19(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val o1 = mkB(x, y)
    val r = f19(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o1), 1)
}
fun f21(@Exclusive p0: B, @Unique p1: B, @Borrow p2: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, p0.x.maddFrom(@Borrow p0.y), 1)
    h = comb(h, p1.x.n, 1)
    repeat(3) { j1 ->
        h = comb(h, j1, 1)
        p0.x.n = p1.y.n
    }
    return h
}
fun w21(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o2 = mkB(3, y)
    val r = f21(@Exclusive o0, mkB(x, y), @Borrow o2, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o2), 1)
}
fun f23(@Exclusive p0: B, @Exclusive p1: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    val a1: A = mkA(2)
    p0.x.n = 15
    @Exclusive val a2: A = p0.x
    repeat(3) { j3 ->
        if (j3 == 1) return@repeat
        a1.n = p1.y.n
    }
    return h
}
fun w23(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkB(y, y)
    val r = f23(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o1), 1)
}
fun f39(@Unique p0: C, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p0.p.x.n = 6
    @Exclusive val a1: A = p0.p.x
    @Exclusive val b2: B = p0.p
    h = comb(h, lookB(@Borrow b2), 1)
    return h
}
fun w39(x: Int, y: Int): Int {
    val r = f39(mkC(x, y), x, y)
    return r
}
fun f47(@Exclusive p0: A, @Exclusive p1: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, y, 1)
    h = comb(h, p1.mrepl(x), 1)
    return h
}
fun w47(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val o1 = mkB(y, y)
    val r = f47(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookA(@Borrow o0), 1), lookB(@Borrow o1), 1)
}
fun f50(@Unique p0: B, @Borrow p1: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, x, 1)
    h = comb(h, addFrom(@Exclusive p0.y, @Borrow p1.x), 1)
    return h
}
fun w50(x: Int, y: Int): Int {
    val o1 = mkB(x, y)
    val r = f50(mkB(3, y), @Borrow o1, x, y)
    return comb(r, lookB(@Borrow o1), 1)
}
fun f52(@Borrow p0: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, p0.n, 1)
    h = comb(h, p0.mlook(), 1)
    @Borrow val a1: A = p0
    return h
}
fun w52(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val r = f52(@Borrow o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f55(@Exclusive p0: B, @Exclusive p1: A, @Unique p2: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    run {
        h = comb(h, y, 1)
        Unit
    }
    h = comb(h, p2.n, 1)
    @Borrow val a1: A = if (c1) p0.y else p2
    upTo(2) { j2 ->
        h = comb(h, j2, 1)
        h = comb(h, 1, 1)
        h = comb(h, p2.n, 1)
    }
    @Exclusive val b3: B = p0
    run {
        var b5: B = mkB(9, x).also { l4 ->  }
        Unit
    }
    h = comb(h, b3.x.n, 1)
    return h
}
fun w55(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkA(3)
    val r = f55(@Exclusive o0, @Exclusive o1, mkA(x), x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f58(@Unique p0: B, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    if (c1) {
        @Borrow var a1: A = if (c1) p1 else p1
    } else {
        h = comb(h, p0.x.n, 1)
        h = comb(h, p0.y.mlook(), 1)
    }
    var a2: A = mkA(6)
    return h
}
fun w58(x: Int, y: Int): Int {
    val o1 = mkA(y)
    val r = f58(mkB(y, y), @Exclusive o1, x, y)
    return comb(r, lookA(@Borrow o1), 1)
}
fun f59(@Exclusive p0: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p0.n = run { h = lim(h) + 3; h }
    val f3 = { j1: Int ->
        h = comb(h, j1, 1)
        h = comb(h, 8, 1)
        @Exclusive val a2: A = p0
        Unit
    }
    f3(3)
    f3(h)
    h = comb(h, (p0.n).let { j4 -> @Borrow val a5: A = p0; comb(y, j4, 1) }, 1)
    h = comb(h, lookA(@Borrow p0), 1)
    if (c0) {
        var i6 = 0
        while (i6 < 2) {
            decreases { 2 - i6 }
            i6++
            h = comb(h, x, 1)
            h = comb(h, 23, 1)
            @Borrow val a7: A = p0
        }
        return h
    }
    h = comb(h, p0.n, 1)
    p0.n = p0.n
    return h
}
fun w59(x: Int, y: Int): Int {
    val o0 = mkA(x)
    val r = f59(@Exclusive o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f67(@Exclusive p0: A, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, y, 1)
    h = comb(h, p1.n, 1)
    if (c0) {
        h = comb(h, x, 1)
    }
    h = comb(h, p1.mreadThen(@Exclusive p0), 1)
    h = comb(h, p0.n, 1)
    p0.n = y
    p1.n = with(p1) { n = lim(n) + 1; n }
    return h
}
fun w67(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val o1 = mkA(y)
    val r = f67(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookA(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f80(@Exclusive p0: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p0.y.n = p0.y.n
    p0.x.also { l1 ->
        h = comb(h, p0.y.maddFrom(@Borrow p0.x), 1)
    }
    @Borrow var b2: B = p0
    return h
}
fun w80(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val r = f80(@Exclusive o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f86(@Exclusive p0: B, @Unique p1: B, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    @Borrow val b1: B = p0
    @Borrow val b2: B = p0
    return h
}
fun w86(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o2 = mkA(x)
    val r = f86(@Exclusive o0, mkB(y, y), @Exclusive o2, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o2), 1)
}
fun f88(@Exclusive p0: B, @Exclusive p1: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, p0.y.mlook(), 1)
    @Borrow var a1: A = if (c1) p0.x else p0.y
    val f5 = { j2: Int ->
        h = comb(h, j2, 1)
        h = comb(h, (if (15 > 3 || run { p1.y.n } > 4) x else 5), 1)
        @Borrow var b4: B = p0
        a1 = p1.y
        Unit
    }
    f5(3)
    return h
}
fun w88(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val o1 = mkB(x, y)
    val r = f88(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o1), 1)
}
fun f89(@Exclusive p0: C, @Unique p1: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p0.p = mkB(9, x)
    p0.p.y.n = p1.y.n
    return h
}
fun w89(x: Int, y: Int): Int {
    val o0 = mkC(x, y)
    val r = f89(@Exclusive o0, mkB(x, y), x, y)
    return comb(r, lookC(@Borrow o0), 1)
}
fun f92(@Unique p0: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    @Exclusive val b1: B = p0
    var b2: B = p0
    return h
}
fun w92(x: Int, y: Int): Int {
    val r = f92(mkB(y, y), x, y)
    return r
}
fun f93(@Borrow p0: B, @Unique p1: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    if (c1) {
        p0.y.also { l1 ->
            p1.y = mkA(9)
            h = comb(h, y, 1)
        }
        val f3 = { j2: Int ->
            h = comb(h, j2, 1)
            h = comb(h, repl(@Exclusive p1, x), 1)
            Unit
        }
        f3(3)
        f3(h)
        return h
    } else {
        @Exclusive val a4: A = p1.x
        p1.x.n = 1
    }
    p1.y.n = p1.x.n
    return h
}
fun w93(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val r = f93(@Borrow o0, mkB(3, y), x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f94(@Unique p0: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p0.y.n = y
    var a2: A = giveA(p0.y) { l1 -> l1.n = p0.x.n; l1 }
    h = comb(h, 14, 1)
    return h
}
fun w94(x: Int, y: Int): Int {
    val r = f94(mkB(y, y), x, y)
    return r
}
fun f96(@Exclusive p0: A, @Exclusive p1: B, @Unique p2: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    @Borrow var a1: A = p1.y
    p1.x = p1.x
    return h
}
fun w96(x: Int, y: Int): Int {
    val o0 = mkA(x)
    val o1 = mkB(x, y)
    val r = f96(@Exclusive o0, @Exclusive o1, mkA(3), x, y)
    return comb(comb(r, lookA(@Borrow o0), 1), lookB(@Borrow o1), 1)
}
fun f108(@Exclusive p0: B, @Exclusive p1: A, @Borrow p2: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p1.n = p2.x.n
    p0.y = mkA(9).also { l1 -> h = comb(h, p2.y.n, 1) }
    h = comb(h, x, 1)
    return h
}
fun w108(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val o1 = mkA(x)
    val o2 = mkB(y, y)
    val r = f108(@Exclusive o0, @Exclusive o1, @Borrow o2, x, y)
    return comb(comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o1), 1), lookB(@Borrow o2), 1)
}
fun f109(@Exclusive p0: A, @Borrow p1: B, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p0.n = y
    h = comb(h, p1.y.n, 1)
    return h
}
fun w109(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val o1 = mkB(3, y)
    val o2 = mkA(x)
    val r = f109(@Exclusive o0, @Borrow o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookA(@Borrow o0), 1), lookB(@Borrow o1), 1), lookA(@Borrow o2), 1)
}
fun f116(@Exclusive p0: B, @Unique p1: A, @Unique p2: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    var b1: B = mkB(6, x)
    h = comb(h, y, 1)
    h = comb(h, b1.x.n, 1)
    @Borrow val a2: A = b1.y
    return h
}
fun w116(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val r = f116(@Exclusive o0, mkA(y), mkB(3, y), x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f119(@Borrow p0: B, @Unique p1: B, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, x, 1)
    @Borrow var b1: B = p0
    return h
}
fun w119(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o2 = mkA(y)
    val r = f119(@Borrow o0, mkB(x, y), @Exclusive o2, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o2), 1)
}
fun f120(@Exclusive p0: B, @Exclusive p1: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    @Borrow var a1: A = p0.y
    a1 = p0.y
    p1.y.n = p0.x.n
    if (c0) {
        repeat(3) { j2 ->
            a1 = a1
            @Borrow var a3: A = p1.y
            val b5: B = mkB(5, x).also { l4 -> l4.y.n = 21 }
        }
        if (c0) {
            h = comb(h, chgB(@Exclusive p0, p1.x.n), 1)
            @Exclusive val b6: B = p1
            val b7: B = mkB(7, x)
            return h
        }
        h = comb(h, a1.let { l8 -> 29 }, 1)
    } else {
        if (c1) {
            @Borrow val a9: A = a1
            return h
        } else {
            val b10: B = mkB(5, x)
            h = comb(h, 21, 1)
        }
    }
    @Exclusive val a11: A = p0.x
    upTo(2) { j12 ->
        if (j12 == 1) return@upTo
        @Borrow val a13: A = a1
        @Borrow val b14: B = p0
    }
    return h
}
fun w120(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val o1 = mkB(y, y)
    val r = f120(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o1), 1)
}
fun f123(@Exclusive p0: B, @Borrow p1: C, @Unique p2: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    if (c1) {
        h = comb(h, p1.p.x.mandTake(p2), 1)
        return h
    }
    if (c0) {
        p0.y.n = p0.y.n
        h = comb(h, readThen(@Borrow p1.p.x, @Exclusive p2), 1)
        p2.n = p1.p.x.n
        return h
    }
    h = comb(h, lendX(@Exclusive p0.x) { l1 -> @Exclusive val a2: A = p2; a2.n }, 1)
    @Exclusive val b3: B = p0
    return h
}
fun w123(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val o1 = mkC(x, y)
    val r = f123(@Exclusive o0, @Borrow o1, mkA(3), x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookC(@Borrow o1), 1)
}
fun f124(@Exclusive p0: C, @Borrow p1: C, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p0.q.n = y
    p0.p.y.n = run { if (h > 5) return@run p1.p.y.n; @Exclusive val a1: A = p0.p.y; h = comb(h, 24, 1); y }
    val a2: A = mkA(2)
    @Borrow val b3: B = if (c1) p1.p else p1.p
    @Borrow val b4: B = p1.p
    a2.n = x
    return h
}
fun w124(x: Int, y: Int): Int {
    val o0 = mkC(y, y)
    val o1 = mkC(x, y)
    val r = f124(@Exclusive o0, @Borrow o1, x, y)
    return comb(comb(r, lookC(@Borrow o0), 1), lookC(@Borrow o1), 1)
}
fun f130(@Exclusive p0: B, @Unique p1: A, @Borrow p2: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, x, 1)
    p0.x.n = x
    p0.x.also { l1 ->
        p0.y = p1.also { l2 ->  }
    }
    @Borrow val a3: A = p2.y
    var i4 = 0
    while (i4 < 2) {
        decreases { 2 - i4 }
        i4++
        h = comb(h, a3.n, 1)
        @Borrow var a5: A = a3
    }
    return h
}
fun w130(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o2 = mkB(3, y)
    val r = f130(@Exclusive o0, mkA(x), @Borrow o2, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o2), 1)
}
fun f131(@Borrow p0: C, @Unique p1: B, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    @Borrow val b1: B = p0.p
    h = comb(h, y, 1)
    return h
}
fun w131(x: Int, y: Int): Int {
    val o0 = mkC(x, y)
    val o2 = mkA(3)
    val r = f131(@Borrow o0, mkB(y, y), @Exclusive o2, x, y)
    return comb(comb(r, lookC(@Borrow o0), 1), lookA(@Borrow o2), 1)
}
fun f132(@Borrow p0: B, @Unique p1: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    if (c0) {
        @Exclusive val b1: B = p1
        h = comb(h, chgB(@Exclusive p1, 28), 1)
        return h
    }
    @Borrow var b2: B = p0
    var a3: A = mkA(3)
    return h
}
fun w132(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val r = f132(@Borrow o0, mkB(3, y), x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f133(@Unique p0: B, @Exclusive p1: A, @Unique p2: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    var b1: B = mkB(9, x)
    h = comb(h, p0.mchg(x), 1)
    h = comb(h, p2.mlook(), 1)
    b1 = mkB(2, x)
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        i2++
        h = comb(h, x, 1)
        h = comb(h, p1.n, 1)
    }
    if (c0) {
        b1.x.also { l3 ->
            b1.x.n = b1.y.n
        }
        b1.y.n = y
    } else {
        @Borrow val a4: A = p2
        b1 = if (c0) b1 else b1
    }
    return h
}
fun w133(x: Int, y: Int): Int {
    val o1 = mkA(3)
    val r = f133(mkB(x, y), @Exclusive o1, mkA(y), x, y)
    return comb(r, lookA(@Borrow o1), 1)
}
fun f136(@Exclusive p0: B, @Exclusive p1: A, @Exclusive p2: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p2.x = mkA(1)
    upTo(2) { j1 ->
        h = comb(h, j1, 1)
        val f4 = { j2: Int ->
            h = comb(h, j2, 1)
            p0.x.n = 27
            val a3: A = mkA(8)
            Unit
        }
        f4(3)
        f4(h)
        p0.y.n = lendX(@Exclusive p1) { l5 -> 8 }
    }
    @Borrow var a6: A = p0.x
    a6 = p0.x
    return h
}
fun w136(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val o1 = mkA(x)
    val o2 = mkB(3, y)
    val r = f136(@Exclusive o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o1), 1), lookB(@Borrow o2), 1)
}
fun f140(@Unique p0: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p0.n = 7
    p0.n = y
    @Exclusive val a1: A = p0
    h = comb(h, x, 1)
    return h
}
fun w140(x: Int, y: Int): Int {
    val r = f140(mkA(3), x, y)
    return r
}
fun f143(@Unique p0: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    var a1: A = keepA(p0.x)
    p0.x = p0.y
    @Exclusive val a2: A = a1
    a1.n = 28
    return h
}
fun w143(x: Int, y: Int): Int {
    val r = f143(mkB(x, y), x, y)
    return r
}
fun f144(@Unique p0: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, y, 1)
    p0.also { l1 ->
        p0.n = p0.n
    }
    h = comb(h, y, 1)
    if (c1) {
        h = comb(h, 18, 1)
        return h
    }
    h = comb(h, p0.n, 1)
    if (c0) {
        h = comb(h, p0.n, 1)
    }
    var b2: B = mkB(6, x)
    return h
}
fun w144(x: Int, y: Int): Int {
    val r = f144(mkA(y), x, y)
    return r
}
fun f149(@Unique p0: B, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p0.y = p0.y
    p1.n = p0.y.n
    h = comb(h, p0.x.n, 1)
    h = comb(h, p0.y.n, 1)
    return h
}
fun w149(x: Int, y: Int): Int {
    val o1 = mkA(x)
    val r = f149(mkB(y, y), @Exclusive o1, x, y)
    return comb(r, lookA(@Borrow o1), 1)
}
fun f151(@Exclusive p0: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    var c2: C = mkC(6, x).let { l1 -> l1 }
    c2.p.y = mkA(5)
    return h
}
fun w151(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val r = f151(@Exclusive o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f152(@Exclusive p0: B, @Exclusive p1: B, @Exclusive p2: C, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    @Exclusive val a1: A = p1.y
    var b2: B = mkB(1, x)
    p0.y.n = x
    return h
}
fun w152(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val o1 = mkB(y, y)
    val o2 = mkC(y, y)
    val r = f152(@Exclusive o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o1), 1), lookC(@Borrow o2), 1)
}
fun f156(@Borrow p0: B, @Borrow p1: C, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        i1++
        h = comb(h, p1.p.mlook(), 1)
        p2.n = 9
    }
    h = comb(h, y, 1)
    return h
}
fun w156(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val o1 = mkC(y, y)
    val o2 = mkA(3)
    val r = f156(@Borrow o0, @Borrow o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookB(@Borrow o0), 1), lookC(@Borrow o1), 1), lookA(@Borrow o2), 1)
}
fun f157(@Exclusive p0: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, y, 1)
    h = comb(h, p0.n, 1)
    h = comb(h, p0.n, 1)
    return h
}
fun w157(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val r = f157(@Exclusive o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f158(@Exclusive p0: C, @Exclusive p1: A, @Unique p2: C, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    repeat(3) { j1 ->
        h = comb(h, j1, 1)
        p2.q.n = y
        @Exclusive val b2: B = p2.p
        h = comb(h, b2.y.mchg(3), 1)
    }
    h = comb(h, p0.p.mchg(p2.q.n), 1)
    h = comb(h, p0.q.n, 1)
    if (c0) {
        repeat(3) { j3 ->
            h = comb(h, x, 1)
            h = comb(h, x, 1)
            h = comb(h, chgA(@Exclusive p2.p.x, x), 1)
        }
        p0.p.y = mkA(8)
    }
    p0.p.y = p2.q
    return h
}
fun w158(x: Int, y: Int): Int {
    val o0 = mkC(y, y)
    val o1 = mkA(x)
    val r = f158(@Exclusive o0, @Exclusive o1, mkC(3, y), x, y)
    return comb(comb(r, lookC(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f160(@Exclusive p0: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    val a1: A = mkA(8)
    val f3 = { j2: Int ->
        h = comb(h, j2, 1)
        h = comb(h, a1.n, 1)
        h = comb(h, 13, 1)
        Unit
    }
    f3(3)
    f3(h)
    return h
}
fun w160(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val r = f160(@Exclusive o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f163(@Borrow p0: B, @Borrow p1: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, 16, 1)
    h = comb(h, y, 1)
    h = comb(h, 21, 1)
    h = comb(h, 27, 1)
    return h
}
fun w163(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkA(3)
    val r = f163(@Borrow o0, @Borrow o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f168(@Unique p0: A, @Exclusive p1: B, @Unique p2: C, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, readThen(@Borrow p1.y, @Exclusive p2.q), 1)
    h = comb(h, y, 1)
    run {
        p2.p = p2.p
        h = comb(h, p2.p.x.n, 1)
        Unit
    }
    @Exclusive val a1: A = p0
    @Borrow val a2: A = a1
    repeat(3) { j3 ->
        h = comb(h, lookB(@Borrow p2.p), 1)
        a1.n = y
    }
    var i4 = 0
    while (i4 < 2) {
        decreases { 2 - i4 }
        i4++
        @Borrow val a5: A = p2.p.y
    }
    return h
}
fun w168(x: Int, y: Int): Int {
    val o1 = mkB(y, y)
    val r = f168(mkA(x), @Exclusive o1, mkC(3, y), x, y)
    return comb(r, lookB(@Borrow o1), 1)
}
fun f171(@Exclusive p0: B, @Exclusive p1: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, p0.y.n, 1)
    h = comb(h, y, 1)
    p1.y.n = y
    h = comb(h, 13, 1)
    upTo(2) { j1 ->
        h = comb(h, j1, 1)
        upTo(2) { j2 ->
            if (j2 == 1) return@upTo
            p1.y.n = p1.x.n
            p0.y.n = 26
            p0.x.n = p0.x.n
        }
        p1.x.n = y
    }
    return h
}
fun w171(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkB(x, y)
    val r = f171(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o1), 1)
}
fun f173(@Exclusive p0: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, p0.n, 1)
    h = comb(h, 22, 1)
    h = comb(h, 22, 1)
    return h
}
fun w173(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val r = f173(@Exclusive o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f175(@Exclusive p0: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p0.y.n = 17
    @Exclusive val a1: A = p0.y
    @Borrow var a2: A = if (c1) a1 else a1
    return h
}
fun w175(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val r = f175(@Exclusive o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f182(@Unique p0: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, chgA(@Exclusive p0, 10), 1)
    val b2: B = mkB(1, x).also { l1 ->  }
    @Borrow var a3: A = b2.y
    a3 = b2.y
    b2.y.n = p0.n
    return h
}
fun w182(x: Int, y: Int): Int {
    val r = f182(mkA(x), x, y)
    return r
}
fun f185(@Unique p0: B, @Unique p1: B, @Unique p2: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    @Exclusive val b1: B = p1
    h = comb(h, p1.y.n, 1)
    return h
}
fun w185(x: Int, y: Int): Int {
    val r = f185(mkB(3, y), mkB(x, y), mkB(y, y), x, y)
    return r
}
fun f190(@Exclusive p0: C, @Unique p1: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p1.x.n = p1.y.n
    @Exclusive val b1: B = p1
    return h
}
fun w190(x: Int, y: Int): Int {
    val o0 = mkC(y, y)
    val r = f190(@Exclusive o0, mkB(y, y), x, y)
    return comb(r, lookC(@Borrow o0), 1)
}
fun f193(@Exclusive p0: C, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    repeat(3) { j1 ->
        if (j1 == 1) return@repeat
        h = comb(h, j1, 1)
        p0.q.also { l2 ->
            @Exclusive val b3: B = p0.p
        }
        @Borrow val c4: C = p0
        h = comb(h, run { h = comb(h, 25, 1); @Borrow val a5: A = p0.q; a5.n }, 1)
    }
    @Borrow val c6: C = p0
    @Borrow var b7: B = p0.p
    b7 = c6.p
    p0.p.y.n = 10
    return h
}
fun w193(x: Int, y: Int): Int {
    val o0 = mkC(y, y)
    val r = f193(@Exclusive o0, x, y)
    return comb(r, lookC(@Borrow o0), 1)
}
fun f197(@Borrow p0: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, y, 1)
    h = comb(h, p0.y.mlook(), 1)
    run {
        if (h > 9) return@run
        h = comb(h, x, 1)
        Unit
    }
    return h
}
fun w197(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val r = f197(@Borrow o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f198(@Borrow p0: C, @Exclusive p1: A, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    run {
        h = comb(h, y, 1)
        Unit
    }
    @Exclusive val a1: A = p1
    return h
}
fun w198(x: Int, y: Int): Int {
    val o0 = mkC(3, y)
    val o1 = mkA(x)
    val o2 = mkA(y)
    val r = f198(@Borrow o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookC(@Borrow o0), 1), lookA(@Borrow o1), 1), lookA(@Borrow o2), 1)
}
fun f201(@Exclusive p0: C, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    if (c1) {
        @Borrow var a1: A = p0.q
    }
    p0.p.x = mkA(2).also { l2 ->  }
    h = comb(h, p1.n, 1)
    return h
}
fun w201(x: Int, y: Int): Int {
    val o0 = mkC(x, y)
    val o1 = mkA(y)
    val r = f201(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookC(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f202(@Exclusive p0: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, x, 1)
    h = comb(h, y, 1)
    @Borrow var a1: A = p0
    h = comb(h, y, 1)
    return h
}
fun w202(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val r = f202(@Exclusive o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f208(@Exclusive p0: C, @Exclusive p1: B, @Exclusive p2: C, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, p2.mlook(), 1)
    p0.q.n = with(p0.p.y) { n = lim(n) + 1; n }
    h = comb(h, run { h = lim(h) + 1; h }, 1)
    val c2: C = mkC(4, x)
    if (c0) {
        h = comb(h, c2.p.x.n, 1)
        h = comb(h, c2.q.n, 1)
    } else {
        h = comb(h, c2.q.n, 1)
        @Borrow val c3: C = p2
    }
    return h
}
fun w208(x: Int, y: Int): Int {
    val o0 = mkC(x, y)
    val o1 = mkB(x, y)
    val o2 = mkC(3, y)
    val r = f208(@Exclusive o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookC(@Borrow o0), 1), lookB(@Borrow o1), 1), lookC(@Borrow o2), 1)
}
fun f209(@Unique p0: B, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    run {
        h = comb(h, p1.n, 1)
        h = comb(h, y, 1)
        p0.y = p0.y
        Unit
    }
    run {
        @Exclusive val a1: A = p0.x
        Unit
    }
    var a3: A = mkA(9).also { l2 -> h = comb(h, lookA(@Borrow p1), 1); h = comb(h, chgA(@Exclusive p0.y, p0.y.n), 1) }
    p0.y = a3
    a3 = mkA(1)
    h = comb(h, p0.mchg((if (y > 3 || run { h = comb(h, x, 1); 30 } > 4) x else 5)), 1)
    @Borrow val b5: B = p0
    return h
}
fun w209(x: Int, y: Int): Int {
    val o1 = mkA(y)
    val r = f209(mkB(y, y), @Exclusive o1, x, y)
    return comb(r, lookA(@Borrow o1), 1)
}
fun f217(@Exclusive p0: C, @Exclusive p1: A, @Borrow p2: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    @Exclusive val a1: A = p1
    h = comb(h, a1.n, 1)
    return h
}
fun w217(x: Int, y: Int): Int {
    val o0 = mkC(y, y)
    val o1 = mkA(x)
    val o2 = mkB(y, y)
    val r = f217(@Exclusive o0, @Exclusive o1, @Borrow o2, x, y)
    return comb(comb(comb(r, lookC(@Borrow o0), 1), lookA(@Borrow o1), 1), lookB(@Borrow o2), 1)
}
fun f222(@Unique p0: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    @Exclusive val a1: A = p0
    h = comb(h, p0.let { l2 -> l2.n }, 1)
    return h
}
fun w222(x: Int, y: Int): Int {
    val r = f222(mkA(3), x, y)
    return r
}
fun f224(@Exclusive p0: C, @Exclusive p1: B, @Exclusive p2: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, 8, 1)
    @Borrow var a1: A = p0.q
    a1 = p0.p.x
    return h
}
fun w224(x: Int, y: Int): Int {
    val o0 = mkC(3, y)
    val o1 = mkB(3, y)
    val o2 = mkB(y, y)
    val r = f224(@Exclusive o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookC(@Borrow o0), 1), lookB(@Borrow o1), 1), lookB(@Borrow o2), 1)
}
fun f226(@Exclusive p0: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    var b1: B = mkB(4, x)
    h = comb(h, b1.x.mlook(), 1)
    p0.n = run { h = lim(h) + 1; h }
    b1 = mkB(3, x)
    return h
}
fun w226(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val r = f226(@Exclusive o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f227(@Exclusive p0: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    run {
        h = comb(h, p0.x.mchg(y), 1)
        Unit
    }
    upTo(2) { j1 ->
        if (j1 == 1) return@upTo
        @Exclusive val a2: A = p0.x
        p0.y.n = x
        h = comb(h, readThen(@Borrow a2, @Exclusive p0.y), 1)
    }
    if (c0) {
        p0.y.n = 28
        return h
    } else {
        h = comb(h, y, 1)
    }
    if (c1) {
        @Exclusive val a3: A = p0.x
    }
    @Exclusive val b4: B = p0
    return h
}
fun w227(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val r = f227(@Exclusive o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f230(@Unique p0: C, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    val f4 = { j1: Int ->
        h = comb(h, j1, 1)
        h = comb(h, p0.q.mlook(), 1)
        p0.p.x.n = p0.q.n
        repeat(3) { j2 ->
            if (j2 == 1) return@repeat
            @Exclusive val a3: A = p0.p.x
            h = comb(h, p0.q.n, 1)
        }
        Unit
    }
    f4(3)
    h = comb(h, addFrom(@Exclusive p0.p.y, @Borrow p0.p.x), 1)
    repeat(3) { j5 ->
        @Exclusive val a6: A = p0.p.x
    }
    if (c1) {
        p0.p.y.n = y
        var c7: C = p0
    } else {
        p0.p.y.n = 4
        h = comb(h, x, 1)
    }
    return h
}
fun w230(x: Int, y: Int): Int {
    val r = f230(mkC(3, y), x, y)
    return r
}
fun f231(@Unique p0: C, @Exclusive p1: B, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    if (c0) {
        if (c0) {
            p2.n = x
            return h
        }
        return h
    } else {
        @Borrow var a1: A = if (c1) p0.q else p1.y
        h = comb(h, a1.n, 1)
    }
    h = comb(h, x, 1)
    @Exclusive val b2: B = p1
    return h
}
fun w231(x: Int, y: Int): Int {
    val o1 = mkB(3, y)
    val o2 = mkA(3)
    val r = f231(mkC(y, y), @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(r, lookB(@Borrow o1), 1), lookA(@Borrow o2), 1)
}
fun f236(@Borrow p0: C, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    val f2 = { j1: Int ->
        h = comb(h, 30, 1)
        h = comb(h, 15, 1)
        h = comb(h, y, 1)
        Unit
    }
    f2(3)
    h = comb(h, x, 1)
    p0.p.y.also { l3 ->
        h = comb(h, p0.q.n, 1)
        val b4: B = mkB(3, x)
        b4.x.n = lookAt(@Borrow p0.p) { l5 -> x }
    }
    return h
}
fun w236(x: Int, y: Int): Int {
    val o0 = mkC(y, y)
    val r = f236(@Borrow o0, x, y)
    return comb(r, lookC(@Borrow o0), 1)
}
fun f237(@Exclusive p0: B, @Exclusive p1: C, @Exclusive p2: C, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p1.p.y.n = p0.y.n
    p1.q.n = p2.p.y.n
    return h
}
fun w237(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val o1 = mkC(x, y)
    val o2 = mkC(y, y)
    val r = f237(@Exclusive o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookB(@Borrow o0), 1), lookC(@Borrow o1), 1), lookC(@Borrow o2), 1)
}
fun f238(@Borrow p0: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, x, 1)
    run {
        h = comb(h, y, 1)
        Unit
    }
    if (c1) {
        h = comb(h, y, 1)
        repeat(3) { j1 ->
            val b2: B = mkB(3, x)
            val b3: B = if (c0) b2 else b2
        }
        h = comb(h, run { h = lim(h) + 4; h }, 1)
    } else {
        @Borrow val a4: A = p0.y
        @Borrow val b5: B = p0
    }
    h = comb(h, p0.y.n, 1)
    h = comb(h, p0.y.n, 1)
    h = comb(h, p0.y.n, 1)
    repeat(3) { j6 ->
        if (j6 == 1) return@repeat
        h = comb(h, x, 1)
        @Borrow var a7: A = p0.y
        h = comb(h, lookA(@Borrow a7), 1)
    }
    return h
}
fun w238(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val r = f238(@Borrow o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f240(@Unique p0: A, @Unique p1: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    if (c1) {
        @Borrow val a1: A = p0
        @Exclusive val a2: A = p1.y
    }
    h = comb(h, p0.mreadThen(@Exclusive p1.y), 1)
    h = comb(h, p0.n, 1)
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        i3++
        p1.also { l4 ->
            @Borrow var a5: A = l4.x
            @Borrow var b6: B = p1
            a5 = l4.y
        }
        h = comb(h, x, 1)
        h = comb(h, chgB(@Exclusive p1, y), 1)
        @Exclusive val a7: A = p1.y
    }
    return h
}
fun w240(x: Int, y: Int): Int {
    val r = f240(mkA(y), mkB(3, y), x, y)
    return r
}
fun f248(@Borrow p0: B, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, p0.x.n, 1)
    h = comb(h, x, 1)
    if (c1) {
        h = comb(h, lookAt(@Borrow p0) { l1 -> h = comb(h, y, 1); l1.also { l2 ->;     h = comb(h, 11, 1); }; p0.x.n }, 1)
    } else {
        h = comb(h, p0.x.mlook(), 1)
    }
    h = comb(h, p0.x.n, 1)
    return h
}
fun w248(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val r = f248(@Borrow o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f249(@Unique p0: A, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    run {
        @Borrow val a1: A = p1
        p0.n = p0.n
        h = comb(h, a1.n, 1)
        Unit
    }
    h = comb(h, p1.n, 1)
    return h
}
fun w249(x: Int, y: Int): Int {
    val o1 = mkA(x)
    val r = f249(mkA(3), @Exclusive o1, x, y)
    return comb(r, lookA(@Borrow o1), 1)
}
fun f250(@Exclusive p0: B, @Borrow p1: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    h = comb(h, 30, 1)
    run {
        h = comb(h, lookA(@Borrow p0.x), 1)
        Unit
    }
    h = comb(h, repl(@Exclusive p0, p0.y.n), 1)
    @Borrow var b1: B = p0
    return h
}
fun w250(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val o1 = mkA(y)
    val r = f250(@Exclusive o0, @Borrow o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f251(@Unique p0: C, @Unique p1: B, @Exclusive p2: C, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    if (c0) {
        @Borrow val a1: A = p2.p.y
    }
    @Borrow var a2: A = p1.x
    return h
}
fun w251(x: Int, y: Int): Int {
    val o2 = mkC(x, y)
    val r = f251(mkC(y, y), mkB(y, y), @Exclusive o2, x, y)
    return comb(r, lookC(@Borrow o2), 1)
}
fun f252(@Unique p0: B, @Exclusive p1: A, @Unique p2: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    upTo(2) { j1 ->
        h = comb(h, j1, 1)
        @Exclusive val b2: B = p0
        h = comb(h, lookB(@Borrow b2), 1)
        b2.y.n = y
    }
    h = comb(h, p0.mchg(24), 1)
    return h
}
fun w252(x: Int, y: Int): Int {
    val o1 = mkA(x)
    val r = f252(mkB(x, y), @Exclusive o1, mkA(3), x, y)
    return comb(r, lookA(@Borrow o1), 1)
}
fun f253(@Exclusive p0: B, @Unique p1: A, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p0.y.n = x
    if (c0) {
        @Borrow val a1: A = p0.x
        @Borrow val a2: A = p1
    }
    h = comb(h, lookA(@Borrow p1), 1)
    return h
}
fun w253(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val r = f253(@Exclusive o0, mkA(3), x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f255(@Unique p0: C, @Exclusive p1: C, x: Int, y: Int): Int {
    var h = 1; val c0 = x > 3; val c1 = y > 2
    p1.q = mkA(8)
    h = comb(h, p1.mlook(), 1)
    return h
}
fun w255(x: Int, y: Int): Int {
    val o1 = mkC(3, y)
    val r = f255(mkC(x, y), @Exclusive o1, x, y)
    return comb(r, lookC(@Borrow o1), 1)
}
