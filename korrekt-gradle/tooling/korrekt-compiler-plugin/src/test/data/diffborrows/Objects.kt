package bank.core

// Generated at random, except for the first part. Every w function creates objects, passes them to its f function, and looks at everything afterwards.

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

fun f2(@Exclusive p0: B, @Unique p1: B, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val a1: A = p2
    h = comb(h, x, 1)
    h = comb(h, x, 1)
    h = comb(h, p0.y.n, 1)
    p1.y.n = p2.n
    @Borrow var a2: A = p1.x
    return h
}
fun w2(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val o2 = mkA(x)
    val r = f2(@Exclusive o0, mkB(x, y), @Exclusive o2, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o2), 1)
}
fun f8(@Exclusive p0: A, @Unique p1: B, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Borrow val a1: A = if (t1) p1.y else p1.y
    @Exclusive val a2: A = p2
    h = comb(h, 23, 1)
    @Borrow val a3: A = if (t1) a2 else p0
    return h
}
fun w8(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val o2 = mkA(3)
    val r = f8(@Exclusive o0, mkB(x, y), @Exclusive o2, x, y)
    return comb(comb(r, lookA(@Borrow o0), 1), lookA(@Borrow o2), 1)
}
fun f13(@Exclusive p0: A, @Unique p1: A, @Exclusive p2: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, x, 1)
    @Exclusive val a1: A = p1
    return h
}
fun w13(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val o2 = mkB(y, y)
    val r = f13(@Exclusive o0, mkA(3), @Exclusive o2, x, y)
    return comb(comb(r, lookA(@Borrow o0), 1), lookB(@Borrow o2), 1)
}
fun f14(@Unique p0: A, @Exclusive p1: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.n = p0.n
    @Exclusive val b1: B = p1
    @Exclusive val a2: A = p0
    return h
}
fun w14(x: Int, y: Int): Int {
    val o1 = mkB(y, y)
    val r = f14(mkA(x), @Exclusive o1, x, y)
    return comb(r, lookB(@Borrow o1), 1)
}
fun f15(@Exclusive p0: B, @Unique p1: A, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.y.n = y
    h = comb(h, 24, 1)
    h = comb(h, chgB(@Exclusive p0, 30), 1)
    h = comb(h, p0.mlook(), 1)
    p2.n = y
    p1.n = p2.n
    @Borrow var b1: B = p0
    return h
}
fun w15(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val o2 = mkA(x)
    val r = f15(@Exclusive o0, mkA(3), @Exclusive o2, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o2), 1)
}
fun f20(@Exclusive p0: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.q = mkA(3)
    if (t1) {
        h = comb(h, p0.p.y.n, 1)
        @Borrow var b1: B = p0.p
        b1 = b1
    }
    h = comb(h, p0.p.y.n, 1)
    return h
}
fun w20(x: Int, y: Int): Int {
    val o0 = mkC(3, y)
    val r = f20(@Exclusive o0, x, y)
    return comb(r, lookC(@Borrow o0), 1)
}
fun f21(@Exclusive p0: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    var b1: B = mkB(2, x)
    h = comb(h, b1.y.mreadThen(@Exclusive b1.x), 1)
    @Exclusive val a2: A = p0
    var i3 = 0
    while (i3 < 2) {
        decreases { 2 - i3 }
        i3++
        b1 = b1
        b1 = mkB(6, x)
        h = comb(h, 24, 1)
        h = comb(h, x, 1)
    }
    return h
}
fun w21(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val r = f21(@Exclusive o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f22(@Exclusive p0: B, @Unique p1: B, @Exclusive p2: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, p0.y.mchg(repl(@Exclusive p1, p1.x.n)), 1)
    if (t0) {
        @Exclusive val b1: B = p1
        b1.x.n = 11
        h = comb(h, x, 1)
    } else {
        if (t0) {
            var c2: C = mkC(6, x)
            val b3: B = c2.p
        } else {
            h = comb(h, x, 1)
            h = comb(h, p2.x.n, 1)
        }
    }
    @Exclusive val a4: A = p1.y
    h = comb(h, y, 1)
    h = comb(h, 4, 1)
    @Borrow var b5: B = if (t1) p0 else p0
    @Exclusive val b6: B = p2
    return h
}
fun w22(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val o2 = mkB(x, y)
    val r = f22(@Exclusive o0, mkB(y, y), @Exclusive o2, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o2), 1)
}
fun f27(@Exclusive p0: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Borrow val a1: A = if (t1) p0 else p0
    p0.n = p0.n
    return h
}
fun w27(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val r = f27(@Exclusive o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f29(@Exclusive p0: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, p0.y.n, 1)
    @Exclusive val a1: A = p0.x
    return h
}
fun w29(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val r = f29(@Exclusive o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f30(@Unique p0: B, @Exclusive p1: B, @Exclusive p2: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p2.q.n = p2.q.n
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        i1++
        h = comb(h, 9, 1)
        p0.x.n = x
    }
    @Exclusive val a2: A = p2.q
    p2.p.x.n = a2.n
    return h
}
fun w30(x: Int, y: Int): Int {
    val o1 = mkB(3, y)
    val o2 = mkC(3, y)
    val r = f30(mkB(3, y), @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(r, lookB(@Borrow o1), 1), lookC(@Borrow o2), 1)
}
fun f33(@Exclusive p0: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Borrow var a1: A = p0.x
    h = comb(h, p0.x.n, 1)
    h = comb(h, readThen(@Borrow p0.y, @Exclusive p0.x), 1)
    @Borrow val b2: B = if (t1) p0 else p0
    return h
}
fun w33(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val r = f33(@Exclusive o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f41(@Exclusive p0: C, @Exclusive p1: A, @Borrow p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, p0.q.n, 1)
    if (t1) {
        h = comb(h, readThen(@Borrow p2, @Exclusive p0.q), 1)
        return h
    }
    @Exclusive val c1: C = p0
    val a2: A = mkA(1)
    c1.q.n = 4
    h = comb(h, lookB(@Borrow c1.p), 1)
    return h
}
fun w41(x: Int, y: Int): Int {
    val o0 = mkC(3, y)
    val o1 = mkA(y)
    val o2 = mkA(y)
    val r = f41(@Exclusive o0, @Exclusive o1, @Borrow o2, x, y)
    return comb(comb(comb(r, lookC(@Borrow o0), 1), lookA(@Borrow o1), 1), lookA(@Borrow o2), 1)
}
fun f43(@Exclusive p0: B, @Exclusive p1: A, @Exclusive p2: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p2.x.n = y
    @Borrow var a1: A = p2.x
    @Exclusive val a2: A = p2.y
    val b3: B = mkB(3, x)
    p0.y.n = 5
    return h
}
fun w43(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkA(3)
    val o2 = mkB(x, y)
    val r = f43(@Exclusive o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o1), 1), lookB(@Borrow o2), 1)
}
fun f53(@Exclusive p0: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.x = mkA(3)
    @Exclusive val a1: A = p0.y
    p0.x = mkA(9)
    h = comb(h, p0.x.mlook(), 1)
    h = comb(h, y, 1)
    @Borrow val a2: A = a1
    @Exclusive val a3: A = a1
    return h
}
fun w53(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val r = f53(@Exclusive o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f55(@Unique p0: A, @Borrow p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Borrow var a1: A = p0
    h = comb(h, a1.n, 1)
    h = comb(h, y, 1)
    @Borrow val a2: A = p1
    val b3: B = mkB(5, x)
    a1 = a1
    @Borrow var a4: A = p0
    return h
}
fun w55(x: Int, y: Int): Int {
    val o1 = mkA(y)
    val r = f55(mkA(3), @Borrow o1, x, y)
    return comb(r, lookA(@Borrow o1), 1)
}
fun f62(@Exclusive p0: A, @Exclusive p1: C, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p1.p.y.n = x
    if (t0) {
        p2.n = x
        h = comb(h, p2.n, 1)
        h = comb(h, y, 1)
    } else {
        h = comb(h, 10, 1)
        @Exclusive val c1: C = p1
    }
    @Borrow val c2: C = p1
    return h
}
fun w62(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val o1 = mkC(y, y)
    val o2 = mkA(3)
    val r = f62(@Exclusive o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookA(@Borrow o0), 1), lookC(@Borrow o1), 1), lookA(@Borrow o2), 1)
}
fun f64(@Exclusive p0: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val b1: B = p0
    h = comb(h, p0.y.n, 1)
    if (t0) {
        h = comb(h, x, 1)
        h = comb(h, y, 1)
    }
    val a2: A = mkA(4)
    return h
}
fun w64(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val r = f64(@Exclusive o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f67(@Borrow p0: B, @Unique p1: C, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val a1: A = p1.q
    h = comb(h, withA(@Exclusive p1.p, @Borrow a1), 1)
    h = comb(h, 25, 1)
    p1.p.x = p1.p.x
    @Borrow var c2: C = p1
    h = comb(h, y, 1)
    @Exclusive val a3: A = p2
    return h
}
fun w67(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val o2 = mkA(y)
    val r = f67(@Borrow o0, mkC(3, y), @Exclusive o2, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o2), 1)
}
fun f69(@Unique p0: C, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.p.x = p0.p.x
    p0.p.y.n = x
    h = comb(h, y, 1)
    p0.p.y.n = 6
    @Exclusive val b1: B = p0.p
    val a2: A = p0.q
    return h
}
fun w69(x: Int, y: Int): Int {
    val o1 = mkA(x)
    val r = f69(mkC(x, y), @Exclusive o1, x, y)
    return comb(r, lookA(@Borrow o1), 1)
}
fun f71(@Unique p0: A, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val a1: A = p1
    p1.n = p0.n
    return h
}
fun w71(x: Int, y: Int): Int {
    val o1 = mkA(3)
    val r = f71(mkA(y), @Exclusive o1, x, y)
    return comb(r, lookA(@Borrow o1), 1)
}
fun f73(@Exclusive p0: A, @Borrow p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, y, 1)
    p0.n = p0.n
    h = comb(h, p0.maddFrom(@Borrow p1), 1)
    h = comb(h, p0.n, 1)
    p0.n = p0.n
    @Exclusive val a1: A = p0
    if (t1) {
        h = comb(h, x, 1)
        return h
    }
    return h
}
fun w73(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val o1 = mkA(x)
    val r = f73(@Exclusive o0, @Borrow o1, x, y)
    return comb(comb(r, lookA(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f74(@Exclusive p0: B, @Unique p1: C, @Unique p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Borrow var b1: B = p0
    @Borrow var b2: B = if (t1) p1.p else p1.p
    return h
}
fun w74(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val r = f74(@Exclusive o0, mkC(x, y), mkA(y), x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f75(@Unique p0: A, @Unique p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val a1: A = p1
    h = comb(h, p1.n, 1)
    return h
}
fun w75(x: Int, y: Int): Int {
    val r = f75(mkA(y), mkA(3), x, y)
    return r
}
fun f76(@Exclusive p0: B, @Borrow p1: A, @Unique p2: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p2.y.n = p0.x.n
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        i1++
        if (t0) {
            @Borrow var b2: B = p0
            h = comb(h, y, 1)
        }
        p0.y.n = 22
    }
    h = comb(h, lookB(@Borrow p2), 1)
    h = comb(h, p2.y.mtakeAnd(@Borrow p1), 1)
    h = comb(h, p0.x.n, 1)
    return h
}
fun w76(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkA(y)
    val r = f76(@Exclusive o0, @Borrow o1, mkB(y, y), x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f78(@Exclusive p0: B, @Unique p1: C, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    if (t1) {
        @Exclusive val b1: B = p0
    }
    p1.q = p1.p.y
    return h
}
fun w78(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o2 = mkA(y)
    val r = f78(@Exclusive o0, mkC(x, y), @Exclusive o2, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o2), 1)
}
fun f82(@Exclusive p0: B, @Exclusive p1: B, @Exclusive p2: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p1.x.n = p2.x.n
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        i1++
        @Borrow val a2: A = p0.x
    }
    h = comb(h, p1.mchg(29), 1)
    if (t0) {
        p1.y = mkA(8)
        p2.x = mkA(2)
    } else {
        p2.x = mkA(1)
        h = comb(h, 28, 1)
    }
    @Exclusive val b3: B = p0
    return h
}
fun w82(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkB(3, y)
    val o2 = mkB(3, y)
    val r = f82(@Exclusive o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o1), 1), lookB(@Borrow o2), 1)
}
fun f83(@Exclusive p0: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        i1++
        if (t1) {
            p0.p.y = mkA(7)
        }
        h = comb(h, x, 1)
    }
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        i2++
        p0.p.x.n = p0.q.n
    }
    @Exclusive val b3: B = p0.p
    return h
}
fun w83(x: Int, y: Int): Int {
    val o0 = mkC(x, y)
    val r = f83(@Exclusive o0, x, y)
    return comb(r, lookC(@Borrow o0), 1)
}
fun f88(@Exclusive p0: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, 24, 1)
    h = comb(h, chgB(@Exclusive p0, 3), 1)
    h = comb(h, 21, 1)
    @Exclusive val b1: B = p0
    if (t1) {
        b1.x.n = x
        h = comb(h, x, 1)
        @Borrow val a2: A = b1.x
    }
    return h
}
fun w88(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val r = f88(@Exclusive o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f89(@Exclusive p0: A, @Exclusive p1: A, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, y, 1)
    @Borrow var a1: A = if (t1) p1 else p0
    a1 = a1
    h = comb(h, p0.n, 1)
    return h
}
fun w89(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val o1 = mkA(y)
    val o2 = mkA(x)
    val r = f89(@Exclusive o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookA(@Borrow o0), 1), lookA(@Borrow o1), 1), lookA(@Borrow o2), 1)
}
fun f92(@Exclusive p0: A, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        i1++
        h = comb(h, 26, 1)
        p1.n = y
    }
    @Borrow var a2: A = p1
    h = comb(h, 16, 1)
    if (t0) {
        p0.n = x
        val b3: B = mkB(5, x)
    }
    h = comb(h, x, 1)
    @Borrow val a4: A = p1
    h = comb(h, 4, 1)
    return h
}
fun w92(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val o1 = mkA(y)
    val r = f92(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookA(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f95(@Unique p0: A, @Exclusive p1: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p1.p = mkB(3, x)
    @Borrow var b1: B = p1.p
    h = comb(h, p1.p.x.n, 1)
    h = comb(h, setX(@Exclusive p1.p, p0), 1)
    return h
}
fun w95(x: Int, y: Int): Int {
    val o1 = mkC(y, y)
    val r = f95(mkA(3), @Exclusive o1, x, y)
    return comb(r, lookC(@Borrow o1), 1)
}
fun f97(@Exclusive p0: C, @Unique p1: B, @Unique p2: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.p.x = mkA(3)
    @Borrow val a1: A = p2.q
    var c2: C = p2
    return h
}
fun w97(x: Int, y: Int): Int {
    val o0 = mkC(x, y)
    val r = f97(@Exclusive o0, mkB(3, y), mkC(x, y), x, y)
    return comb(r, lookC(@Borrow o0), 1)
}
fun f98(@Exclusive p0: A, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Borrow val a1: A = p1
    h = comb(h, x, 1)
    @Exclusive val a2: A = p1
    h = comb(h, x, 1)
    h = comb(h, 15, 1)
    h = comb(h, y, 1)
    if (t1) {
        p0.n = x
        var b3: B = mkB(5, x)
        return h
    }
    return h
}
fun w98(x: Int, y: Int): Int {
    val o0 = mkA(x)
    val o1 = mkA(3)
    val r = f98(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookA(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f100(@Unique p0: C, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val b1: B = p0.p
    h = comb(h, 7, 1)
    @Borrow val a2: A = p0.p.x
    return h
}
fun w100(x: Int, y: Int): Int {
    val o1 = mkA(3)
    val r = f100(mkC(x, y), @Exclusive o1, x, y)
    return comb(r, lookA(@Borrow o1), 1)
}
fun f102(@Exclusive p0: B, @Exclusive p1: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Borrow val a1: A = p0.x
    p1.q.n = y
    h = comb(h, x, 1)
    @Exclusive val c2: C = p1
    c2.p.x = mkA(8)
    h = comb(h, lookA(@Borrow c2.q), 1)
    return h
}
fun w102(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkC(x, y)
    val r = f102(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookC(@Borrow o1), 1)
}
fun f107(@Unique p0: A, @Exclusive p1: B, @Unique p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.n = 1
    @Borrow val b1: B = p1
    @Borrow var b2: B = b1
    val a3: A = mkA(4)
    val b4: B = mkB(7, x)
    return h
}
fun w107(x: Int, y: Int): Int {
    val o1 = mkB(3, y)
    val r = f107(mkA(y), @Exclusive o1, mkA(x), x, y)
    return comb(r, lookB(@Borrow o1), 1)
}
fun f115(@Exclusive p0: C, @Exclusive p1: A, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, addFrom(@Exclusive p0.p.x, @Borrow p0.p.y), 1)
    @Borrow val b1: B = p0.p
    h = comb(h, x, 1)
    p0.p.x = mkA(1)
    h = comb(h, p0.p.mwithA(@Borrow p2), 1)
    return h
}
fun w115(x: Int, y: Int): Int {
    val o0 = mkC(3, y)
    val o1 = mkA(y)
    val o2 = mkA(x)
    val r = f115(@Exclusive o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookC(@Borrow o0), 1), lookA(@Borrow o1), 1), lookA(@Borrow o2), 1)
}
fun f118(@Exclusive p0: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.n = p0.n
    p0.n = p0.n
    h = comb(h, x, 1)
    p0.n = 25
    @Borrow var a1: A = p0
    h = comb(h, 3, 1)
    return h
}
fun w118(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val r = f118(@Exclusive o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f119(@Borrow p0: B, @Borrow p1: A, @Unique p2: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, p1.n, 1)
    h = comb(h, p2.x.mchg(p2.y.n), 1)
    if (t0) {
        @Exclusive val a1: A = p2.x
        @Exclusive val a2: A = p2.y
    }
    @Borrow var a3: A = if (t1) p2.y else p1
    h = comb(h, readThen(@Borrow p0.y, @Exclusive p2.x), 1)
    return h
}
fun w119(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkA(y)
    val r = f119(@Borrow o0, @Borrow o1, mkB(3, y), x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f127(@Exclusive p0: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val b1: B = p0
    @Borrow var a2: A = if (t1) b1.x else b1.x
    @Borrow val b3: B = b1
    a2 = b3.y
    h = comb(h, b1.x.n, 1)
    h = comb(h, b1.x.n, 1)
    h = comb(h, chgA(@Exclusive b1.x, x), 1)
    return h
}
fun w127(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val r = f127(@Exclusive o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f129(@Exclusive p0: C, @Exclusive p1: B, @Borrow p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, x, 1)
    @Borrow val a1: A = p1.y
    @Exclusive val b2: B = p1
    return h
}
fun w129(x: Int, y: Int): Int {
    val o0 = mkC(x, y)
    val o1 = mkB(y, y)
    val o2 = mkA(y)
    val r = f129(@Exclusive o0, @Exclusive o1, @Borrow o2, x, y)
    return comb(comb(comb(r, lookC(@Borrow o0), 1), lookB(@Borrow o1), 1), lookA(@Borrow o2), 1)
}
fun f130(@Borrow p0: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    if (t1) {
        h = comb(h, y, 1)
        h = comb(h, p0.n, 1)
        h = comb(h, x, 1)
    } else {
        h = comb(h, p0.n, 1)
    }
    var c1: C = mkC(6, x)
    h = comb(h, c1.q.n, 1)
    c1.p.x.n = c1.q.n
    if (t1) {
        @Exclusive val c2: C = c1
    }
    c1.q.n = c1.p.x.n
    return h
}
fun w130(x: Int, y: Int): Int {
    val o0 = mkA(x)
    val r = f130(@Borrow o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f134(@Exclusive p0: B, @Borrow p1: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.y.n = p0.x.n
    h = comb(h, 15, 1)
    h = comb(h, x, 1)
    @Exclusive val b1: B = p0
    @Exclusive val b2: B = b1
    if (t0) {
        var b3: B = mkB(6, x)
        @Exclusive val b4: B = b2
        @Exclusive val a5: A = b1.y
        return h
    }
    return h
}
fun w134(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkB(x, y)
    val r = f134(@Exclusive o0, @Borrow o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o1), 1)
}
fun f138(@Exclusive p0: B, @Exclusive p1: C, @Unique p2: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, p1.q.n, 1)
    @Borrow val b1: B = if (t1) p2.p else p2.p
    h = comb(h, 2, 1)
    if (t1) {
        @Exclusive val c2: C = p1
        @Borrow var b3: B = p0
    }
    p1.p.y = p2.q
    return h
}
fun w138(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val o1 = mkC(y, y)
    val r = f138(@Exclusive o0, @Exclusive o1, mkC(3, y), x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookC(@Borrow o1), 1)
}
fun f139(@Exclusive p0: B, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, addFrom(@Exclusive p0.y, @Borrow p0.x), 1)
    @Borrow var a1: A = p1
    h = comb(h, p1.mchg(y), 1)
    return h
}
fun w139(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val o1 = mkA(x)
    val r = f139(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f141(@Exclusive p0: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    if (t0) {
        p0.n = p0.n
    } else {
        h = comb(h, y, 1)
        @Exclusive val a1: A = p0
    }
    h = comb(h, 17, 1)
    h = comb(h, p0.n, 1)
    h = comb(h, p0.n, 1)
    @Borrow val a2: A = if (t1) p0 else p0
    h = comb(h, x, 1)
    p0.n = x
    return h
}
fun w141(x: Int, y: Int): Int {
    val o0 = mkA(x)
    val r = f141(@Exclusive o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f142(@Unique p0: C, @Exclusive p1: A, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val c1: C = p0
    if (t0) {
        h = comb(h, y, 1)
        var c2: C = mkC(3, x)
    }
    return h
}
fun w142(x: Int, y: Int): Int {
    val o1 = mkA(x)
    val o2 = mkA(x)
    val r = f142(mkC(3, y), @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(r, lookA(@Borrow o1), 1), lookA(@Borrow o2), 1)
}
fun f143(@Exclusive p0: B, @Exclusive p1: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    val c1: C = mkC(6, x)
    @Borrow var a2: A = c1.q
    h = comb(h, x, 1)
    return h
}
fun w143(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkB(3, y)
    val r = f143(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o1), 1)
}
fun f144(@Unique p0: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    if (t1) {
        if (t0) {
            p0.x.n = 25
            h = comb(h, y, 1)
            h = comb(h, y, 1)
        } else {
            @Borrow var b1: B = p0
        }
        @Exclusive val b2: B = p0
        val b3: B = mkB(2, x)
    } else {
        p0.x = p0.x
        h = comb(h, y, 1)
    }
    p0.y.n = 24
    h = comb(h, p0.mlook(), 1)
    p0.y = mkA(8)
    p0.x.n = p0.y.n
    p0.y = mkA(1)
    return h
}
fun w144(x: Int, y: Int): Int {
    val r = f144(mkB(y, y), x, y)
    return r
}
fun f147(@Borrow p0: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    if (t0) {
        @Borrow val b1: B = if (t1) p0 else p0
        @Borrow var b2: B = p0
    }
    h = comb(h, lookA(@Borrow p0.y), 1)
    h = comb(h, y, 1)
    h = comb(h, y, 1)
    h = comb(h, p0.y.n, 1)
    h = comb(h, p0.y.n, 1)
    return h
}
fun w147(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val r = f147(@Borrow o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f148(@Exclusive p0: A, @Unique p1: C, @Unique p2: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p1.p.x.n = p2.y.n
    @Exclusive val b1: B = p1.p
    @Exclusive val b2: B = p1.p
    h = comb(h, x, 1)
    var c3: C = p1
    return h
}
fun w148(x: Int, y: Int): Int {
    val o0 = mkA(x)
    val r = f148(@Exclusive o0, mkC(y, y), mkB(x, y), x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f150(@Exclusive p0: A, @Exclusive p1: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, p1.p.mrepl(y), 1)
    @Borrow var a1: A = p0
    a1 = p1.p.y
    return h
}
fun w150(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val o1 = mkC(x, y)
    val r = f150(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookA(@Borrow o0), 1), lookC(@Borrow o1), 1)
}
fun f155(@Unique p0: B, @Exclusive p1: C, @Unique p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val b1: B = p0
    h = comb(h, 20, 1)
    h = comb(h, x, 1)
    @Borrow val a2: A = b1.y
    h = comb(h, andTake(@Borrow b1.y, p2), 1)
    @Exclusive val b3: B = b1
    var b4: B = p0
    return h
}
fun w155(x: Int, y: Int): Int {
    val o1 = mkC(x, y)
    val r = f155(mkB(y, y), @Exclusive o1, mkA(x), x, y)
    return comb(r, lookC(@Borrow o1), 1)
}
fun f157(@Unique p0: C, @Exclusive p1: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, x, 1)
    if (t0) {
        p0.q = mkA(4)
    }
    h = comb(h, p0.p.y.n, 1)
    p0.p = p0.p
    @Exclusive val c1: C = p0
    val b2: B = mkB(5, x)
    h = comb(h, x, 1)
    return h
}
fun w157(x: Int, y: Int): Int {
    val o1 = mkB(3, y)
    val r = f157(mkC(x, y), @Exclusive o1, x, y)
    return comb(r, lookB(@Borrow o1), 1)
}
fun f162(@Exclusive p0: B, @Exclusive p1: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    var a1: A = mkA(3)
    p1.q.n = p0.x.n
    a1 = a1
    @Borrow val b2: B = p1.p
    return h
}
fun w162(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val o1 = mkC(3, y)
    val r = f162(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookC(@Borrow o1), 1)
}
fun f165(@Unique p0: B, @Unique p1: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val b1: B = p0
    h = comb(h, y, 1)
    h = comb(h, y, 1)
    return h
}
fun w165(x: Int, y: Int): Int {
    val r = f165(mkB(x, y), mkC(x, y), x, y)
    return r
}
fun f169(@Exclusive p0: B, @Exclusive p1: C, @Borrow p2: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val b1: B = p0
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        i2++
        @Exclusive val b3: B = p1.p
        val b4: B = mkB(4, x)
        b4.y = mkA(8)
        h = comb(h, p0.x.n, 1)
    }
    h = comb(h, chgC(@Exclusive p1, lookB(@Borrow p1.p)), 1)
    p1.p.x.n = p2.q.n
    p0.x = mkA(5)
    h = comb(h, p1.p.x.n, 1)
    h = comb(h, 11, 1)
    return h
}
fun w169(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkC(3, y)
    val o2 = mkC(x, y)
    val r = f169(@Exclusive o0, @Exclusive o1, @Borrow o2, x, y)
    return comb(comb(comb(r, lookB(@Borrow o0), 1), lookC(@Borrow o1), 1), lookC(@Borrow o2), 1)
}
fun f172(@Exclusive p0: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.p.y.n = x
    if (t1) {
        @Exclusive val a1: A = p0.p.x
        @Exclusive val a2: A = p0.p.x
        @Exclusive val b3: B = p0.p
    }
    var i4 = 0
    while (i4 < 2) {
        decreases { 2 - i4 }
        i4++
        p0.p.x.n = 15
        h = comb(h, chgC(@Exclusive p0, x), 1)
    }
    return h
}
fun w172(x: Int, y: Int): Int {
    val o0 = mkC(y, y)
    val r = f172(@Exclusive o0, x, y)
    return comb(r, lookC(@Borrow o0), 1)
}
fun f174(@Exclusive p0: A, @Unique p1: A, @Borrow p2: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.n = x
    p0.n = 19
    if (t1) {
        @Borrow var a1: A = if (t1) p1 else p2.p.y
        @Borrow var c2: C = if (t1) p2 else p2
    } else {
        h = comb(h, p2.p.mlook(), 1)
    }
    h = comb(h, 5, 1)
    return h
}
fun w174(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val o2 = mkC(x, y)
    val r = f174(@Exclusive o0, mkA(y), @Borrow o2, x, y)
    return comb(comb(r, lookA(@Borrow o0), 1), lookC(@Borrow o2), 1)
}
fun f176(@Unique p0: B, @Unique p1: C, @Unique p2: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p2.y.n = y
    val a1: A = p0.y
    if (t0) {
        if (t0) {
            h = comb(h, p2.y.n, 1)
        }
        a1.n = p1.p.y.n
        h = comb(h, p1.p.mlook(), 1)
    } else {
        if (t0) {
            @Borrow var a2: A = p2.y
            var b3: B = mkB(2, x)
            p1.p = mkB(2, x)
        } else {
            h = comb(h, lookC(@Borrow p1), 1)
            h = comb(h, 21, 1)
        }
    }
    h = comb(h, p1.p.mwithA(@Borrow p0.x), 1)
    return h
}
fun w176(x: Int, y: Int): Int {
    val r = f176(mkB(y, y), mkC(x, y), mkB(x, y), x, y)
    return r
}
fun f177(@Exclusive p0: B, @Unique p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val b1: B = p0
    h = comb(h, x, 1)
    @Borrow var b2: B = if (t1) p0 else b1
    return h
}
fun w177(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val r = f177(@Exclusive o0, mkA(x), x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f180(@Unique p0: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, p0.n, 1)
    @Exclusive val a1: A = p0
    h = comb(h, 8, 1)
    return h
}
fun w180(x: Int, y: Int): Int {
    val r = f180(mkA(3), x, y)
    return r
}
fun f189(@Unique p0: C, @Borrow p1: B, @Unique p2: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.p.y.n = x
    if (t1) {
        if (t0) {
            p2.q.n = p0.p.y.n
        } else {
            p0.p.x.n = 8
        }
        @Borrow val a1: A = p2.q
    }
    h = comb(h, p0.p.y.n, 1)
    return h
}
fun w189(x: Int, y: Int): Int {
    val o1 = mkB(y, y)
    val r = f189(mkC(y, y), @Borrow o1, mkC(3, y), x, y)
    return comb(r, lookB(@Borrow o1), 1)
}
fun f197(@Exclusive p0: A, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    if (t1) {
        h = comb(h, p1.n, 1)
        h = comb(h, p0.n, 1)
        return h
    }
    @Exclusive val a1: A = p1
    p0.n = p0.n
    if (t1) {
        h = comb(h, y, 1)
        h = comb(h, 21, 1)
        h = comb(h, x, 1)
    }
    @Exclusive val a2: A = a1
    return h
}
fun w197(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val o1 = mkA(x)
    val r = f197(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookA(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f201(@Unique p0: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    if (t0) {
        @Borrow val a1: A = if (t1) p0 else p0
        p0.n = a1.n
    }
    @Borrow var a2: A = p0
    p0.n = p0.n
    h = comb(h, p0.n, 1)
    return h
}
fun w201(x: Int, y: Int): Int {
    val r = f201(mkA(x), x, y)
    return r
}
fun f203(@Unique p0: C, @Exclusive p1: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, p1.y.mlook(), 1)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        i1++
        h = comb(h, p1.mlook(), 1)
        @Exclusive val b2: B = p1
    }
    @Borrow var a3: A = p0.p.x
    @Borrow val c4: C = p0
    p1.x.n = 13
    @Exclusive val a5: A = p1.x
    return h
}
fun w203(x: Int, y: Int): Int {
    val o1 = mkB(x, y)
    val r = f203(mkC(3, y), @Exclusive o1, x, y)
    return comb(r, lookB(@Borrow o1), 1)
}
fun f204(@Unique p0: C, @Unique p1: B, @Exclusive p2: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.p.x = p1.y
    h = comb(h, 23, 1)
    @Exclusive val b1: B = p0.p
    b1.x.n = x
    @Borrow var a2: A = p2.p.x
    @Exclusive val b3: B = b1
    return h
}
fun w204(x: Int, y: Int): Int {
    val o2 = mkC(x, y)
    val r = f204(mkC(3, y), mkB(3, y), @Exclusive o2, x, y)
    return comb(r, lookC(@Borrow o2), 1)
}
fun f205(@Borrow p0: C, @Exclusive p1: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p1.p.y.n = x
    h = comb(h, x, 1)
    @Borrow val b1: B = p0.p
    @Borrow var b2: B = p1.p
    h = comb(h, y, 1)
    h = comb(h, lookC(@Borrow p0), 1)
    return h
}
fun w205(x: Int, y: Int): Int {
    val o0 = mkC(x, y)
    val o1 = mkC(3, y)
    val r = f205(@Borrow o0, @Exclusive o1, x, y)
    return comb(comb(r, lookC(@Borrow o0), 1), lookC(@Borrow o1), 1)
}
fun f208(@Exclusive p0: C, @Borrow p1: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, y, 1)
    @Exclusive val a1: A = p0.p.x
    return h
}
fun w208(x: Int, y: Int): Int {
    val o0 = mkC(x, y)
    val o1 = mkB(y, y)
    val r = f208(@Exclusive o0, @Borrow o1, x, y)
    return comb(comb(r, lookC(@Borrow o0), 1), lookB(@Borrow o1), 1)
}
fun f212(@Exclusive p0: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, 13, 1)
    @Exclusive val b1: B = p0
    return h
}
fun w212(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val r = f212(@Exclusive o0, x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f214(@Exclusive p0: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val a1: A = p0
    h = comb(h, y, 1)
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        i2++
        val b3: B = mkB(1, x)
    }
    val c4: C = mkC(7, x)
    @Borrow var a5: A = c4.p.y
    @Exclusive val b6: B = c4.p
    h = comb(h, c4.q.n, 1)
    return h
}
fun w214(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val r = f214(@Exclusive o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f216(@Borrow p0: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    if (t1) {
        h = comb(h, 7, 1)
        h = comb(h, p0.n, 1)
        h = comb(h, x, 1)
    } else {
        @Borrow val a1: A = p0
        h = comb(h, x, 1)
    }
    h = comb(h, y, 1)
    h = comb(h, y, 1)
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        i2++
        @Borrow val a3: A = p0
        h = comb(h, y, 1)
        h = comb(h, x, 1)
        h = comb(h, p0.n, 1)
    }
    return h
}
fun w216(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val r = f216(@Borrow o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f219(@Borrow p0: A, @Exclusive p1: B, @Exclusive p2: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p1.y = mkA(5)
    h = comb(h, x, 1)
    @Exclusive val c1: C = p2
    return h
}
fun w219(x: Int, y: Int): Int {
    val o0 = mkA(x)
    val o1 = mkB(y, y)
    val o2 = mkC(x, y)
    val r = f219(@Borrow o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookA(@Borrow o0), 1), lookB(@Borrow o1), 1), lookC(@Borrow o2), 1)
}
fun f223(@Exclusive p0: A, @Unique p1: C, @Unique p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        i1++
        p2.n = p0.n
        p2.n = p1.p.x.n
    }
    h = comb(h, lookA(@Borrow p1.q), 1)
    p2.n = p1.p.y.n
    h = comb(h, lookA(@Borrow p2), 1)
    @Exclusive val a2: A = p2
    h = comb(h, lookA(@Borrow p1.p.y), 1)
    return h
}
fun w223(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val r = f223(@Exclusive o0, mkC(x, y), mkA(y), x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f228(@Exclusive p0: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    val b1: B = mkB(2, x)
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        i2++
        @Exclusive val b3: B = b1
    }
    @Borrow val a4: A = b1.y
    @Borrow val a5: A = b1.y
    return h
}
fun w228(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val r = f228(@Exclusive o0, x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f230(@Exclusive p0: A, @Unique p1: B, @Unique p2: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, lookB(@Borrow p2), 1)
    @Exclusive val b1: B = p2
    p2.y.n = 8
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        i2++
        h = comb(h, 30, 1)
        p1.y.n = x
    }
    h = comb(h, y, 1)
    return h
}
fun w230(x: Int, y: Int): Int {
    val o0 = mkA(x)
    val r = f230(@Exclusive o0, mkB(y, y), mkB(3, y), x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f233(@Exclusive p0: A, @Unique p1: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val a1: A = p0
    @Exclusive val a2: A = a1
    return h
}
fun w233(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val r = f233(@Exclusive o0, mkB(x, y), x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f237(@Unique p0: B, @Exclusive p1: B, @Unique p2: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, x, 1)
    h = comb(h, p1.y.maddFrom(@Borrow p1.x), 1)
    @Borrow val a1: A = p1.x
    p1.x.n = y
    h = comb(h, 18, 1)
    h = comb(h, addFrom(@Exclusive p2.x, @Borrow p2.y), 1)
    h = comb(h, p1.y.mandTake(p2.y), 1)
    return h
}
fun w237(x: Int, y: Int): Int {
    val o1 = mkB(3, y)
    val r = f237(mkB(y, y), @Exclusive o1, mkB(x, y), x, y)
    return comb(r, lookB(@Borrow o1), 1)
}
fun f240(@Unique p0: B, @Borrow p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.y = mkA(6)
    h = comb(h, p1.n, 1)
    val c1: C = mkC(5, x)
    @Borrow val a2: A = p0.y
    return h
}
fun w240(x: Int, y: Int): Int {
    val o1 = mkA(3)
    val r = f240(mkB(x, y), @Borrow o1, x, y)
    return comb(r, lookA(@Borrow o1), 1)
}
fun f241(@Unique p0: A, @Borrow p1: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    if (t1) {
        h = comb(h, p1.p.x.n, 1)
        return h
    } else {
        @Borrow var a1: A = p0
        if (t0) {
            a1 = p1.p.y
        }
    }
    p0.n = 10
    if (t0) {
        h = comb(h, 5, 1)
        h = comb(h, 3, 1)
        h = comb(h, 12, 1)
        return h
    } else {
        h = comb(h, p1.q.n, 1)
    }
    p0.n = p1.p.x.n
    p0.n = p1.q.n
    return h
}
fun w241(x: Int, y: Int): Int {
    val o1 = mkC(x, y)
    val r = f241(mkA(3), @Borrow o1, x, y)
    return comb(r, lookC(@Borrow o1), 1)
}
fun f242(@Unique p0: B, @Unique p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.y.n = p0.x.n
    @Exclusive val b1: B = p0
    return h
}
fun w242(x: Int, y: Int): Int {
    val r = f242(mkB(3, y), mkA(x), x, y)
    return r
}
fun f246(@Unique p0: B, @Borrow p1: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.x.n = p1.x.n
    h = comb(h, p0.x.n, 1)
    h = comb(h, p1.x.n, 1)
    h = comb(h, x, 1)
    p0.x.n = p1.x.n
    @Borrow val a1: A = p1.y
    return h
}
fun w246(x: Int, y: Int): Int {
    val o1 = mkB(x, y)
    val r = f246(mkB(x, y), @Borrow o1, x, y)
    return comb(r, lookB(@Borrow o1), 1)
}
fun f248(@Exclusive p0: B, @Unique p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p0.y.n = p1.n
    h = comb(h, p1.n, 1)
    @Borrow val b1: B = p0
    h = comb(h, lookA(@Borrow p0.y), 1)
    h = comb(h, b1.mlook(), 1)
    return h
}
fun w248(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val r = f248(@Exclusive o0, mkA(y), x, y)
    return comb(r, lookB(@Borrow o0), 1)
}
fun f251(@Exclusive p0: A, @Unique p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    p1.n = p1.n
    h = comb(h, y, 1)
    val b1: B = mkB(9, x)
    @Borrow var a2: A = p0
    return h
}
fun w251(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val r = f251(@Exclusive o0, mkA(3), x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f252(@Borrow p0: B, @Exclusive p1: A, @Exclusive p2: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, x, 1)
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        i1++
        h = comb(h, p2.p.y.mlook(), 1)
    }
    p2.q.n = x
    @Borrow val a2: A = if (t1) p2.p.y else p1
    if (t0) {
        @Borrow val a3: A = p1
        p2.p = mkB(7, x)
    }
    p1.n = x
    p2.q.n = p2.p.x.n
    return h
}
fun w252(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val o1 = mkA(x)
    val o2 = mkC(x, y)
    val r = f252(@Borrow o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o1), 1), lookC(@Borrow o2), 1)
}
fun f253(@Exclusive p0: C, @Exclusive p1: A, @Unique p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    if (t1) {
        @Borrow val a1: A = p0.q
    }
    @Borrow val a2: A = if (t1) p0.p.x else p0.q
    return h
}
fun w253(x: Int, y: Int): Int {
    val o0 = mkC(x, y)
    val o1 = mkA(3)
    val r = f253(@Exclusive o0, @Exclusive o1, mkA(3), x, y)
    return comb(comb(r, lookC(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
fun f256(@Unique p0: B, @Borrow p1: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val a1: A = p0.x
    h = comb(h, y, 1)
    return h
}
fun w256(x: Int, y: Int): Int {
    val o1 = mkB(x, y)
    val r = f256(mkB(y, y), @Borrow o1, x, y)
    return comb(r, lookB(@Borrow o1), 1)
}
fun f257(@Unique p0: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, x, 1)
    @Borrow val a1: A = p0.y
    @Borrow val b2: B = p0
    return h
}
fun w257(x: Int, y: Int): Int {
    val r = f257(mkB(y, y), x, y)
    return r
}
fun f263(@Borrow p0: A, @Unique p1: B, @Exclusive p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    if (t0) {
        h = comb(h, p0.n, 1)
    }
    val c1: C = mkC(4, x)
    h = comb(h, c1.p.y.n, 1)
    h = comb(h, y, 1)
    if (t1) {
        @Exclusive val c2: C = c1
    }
    h = comb(h, 6, 1)
    @Exclusive val b3: B = c1.p
    return h
}
fun w263(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val o2 = mkA(x)
    val r = f263(@Borrow o0, mkB(3, y), @Exclusive o2, x, y)
    return comb(comb(r, lookA(@Borrow o0), 1), lookA(@Borrow o2), 1)
}
fun f268(@Unique p0: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Borrow val a1: A = p0
    @Exclusive val a2: A = p0
    return h
}
fun w268(x: Int, y: Int): Int {
    val r = f268(mkA(x), x, y)
    return r
}
fun f269(@Exclusive p0: B, @Exclusive p1: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    if (t0) {
        @Borrow val a1: A = p1.y
    }
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        i2++
        @Borrow var a3: A = p1.y
        h = comb(h, p0.x.n, 1)
    }
    return h
}
fun w269(x: Int, y: Int): Int {
    val o0 = mkB(x, y)
    val o1 = mkB(y, y)
    val r = f269(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o1), 1)
}
fun f270(@Unique p0: A, @Exclusive p1: C, @Exclusive p2: C, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    h = comb(h, p2.q.n, 1)
    @Borrow var a1: A = p1.p.y
    h = comb(h, p1.p.y.n, 1)
    @Exclusive val a2: A = p2.p.y
    if (t0) {
        @Borrow val a3: A = p2.q
        a2.n = a1.n
    }
    return h
}
fun w270(x: Int, y: Int): Int {
    val o1 = mkC(x, y)
    val o2 = mkC(y, y)
    val r = f270(mkA(y), @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(r, lookC(@Borrow o1), 1), lookC(@Borrow o2), 1)
}
fun f276(@Exclusive p0: B, @Exclusive p1: B, @Exclusive p2: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val b1: B = p0
    @Borrow var b2: B = b1
    return h
}
fun w276(x: Int, y: Int): Int {
    val o0 = mkB(y, y)
    val o1 = mkB(x, y)
    val o2 = mkB(y, y)
    val r = f276(@Exclusive o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookB(@Borrow o0), 1), lookB(@Borrow o1), 1), lookB(@Borrow o2), 1)
}
fun f278(@Exclusive p0: A, @Exclusive p1: A, @Borrow p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    var i1 = 0
    while (i1 < 2) {
        decreases { 2 - i1 }
        i1++
        var a2: A = mkA(2)
    }
    h = comb(h, y, 1)
    h = comb(h, y, 1)
    h = comb(h, x, 1)
    @Exclusive val a3: A = p0
    @Borrow val a4: A = p0
    h = comb(h, a4.n, 1)
    return h
}
fun w278(x: Int, y: Int): Int {
    val o0 = mkA(3)
    val o1 = mkA(3)
    val o2 = mkA(y)
    val r = f278(@Exclusive o0, @Exclusive o1, @Borrow o2, x, y)
    return comb(comb(comb(r, lookA(@Borrow o0), 1), lookA(@Borrow o1), 1), lookA(@Borrow o2), 1)
}
fun f284(@Borrow p0: A, @Unique p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    if (t1) {
        h = comb(h, p1.n, 1)
    }
    val c1: C = mkC(9, x)
    @Exclusive val a2: A = p1
    h = comb(h, chgC(@Exclusive c1, a2.n), 1)
    return h
}
fun w284(x: Int, y: Int): Int {
    val o0 = mkA(y)
    val r = f284(@Borrow o0, mkA(x), x, y)
    return comb(r, lookA(@Borrow o0), 1)
}
fun f286(@Borrow p0: B, @Exclusive p1: C, @Exclusive p2: B, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Borrow var a1: A = p1.p.x
    a1 = p2.y
    p2.x.n = x
    p1.p.y.n = p0.y.n
    if (t0) {
        var i2 = 0
        while (i2 < 2) {
            decreases { 2 - i2 }
            i2++
            h = comb(h, a1.n, 1)
        }
        if (t1) {
            @Borrow var b3: B = p1.p
        } else {
            h = comb(h, addFrom(@Exclusive p2.y, @Borrow p1.p.y), 1)
        }
    }
    return h
}
fun w286(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkC(y, y)
    val o2 = mkB(x, y)
    val r = f286(@Borrow o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, lookB(@Borrow o0), 1), lookC(@Borrow o1), 1), lookB(@Borrow o2), 1)
}
fun f288(@Unique p0: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val a1: A = p0
    h = comb(h, y, 1)
    p0.n = x
    return h
}
fun w288(x: Int, y: Int): Int {
    val r = f288(mkA(x), x, y)
    return r
}
fun f295(@Unique p0: A, @Unique p1: B, @Unique p2: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Exclusive val b1: B = p1
    p2.n = p2.n
    h = comb(h, y, 1)
    h = comb(h, p2.mchg(p2.n), 1)
    b1.y.n = b1.x.n
    h = comb(h, p1.x.n, 1)
    return h
}
fun w295(x: Int, y: Int): Int {
    val r = f295(mkA(y), mkB(3, y), mkA(3), x, y)
    return r
}
fun f307(@Exclusive p0: B, @Exclusive p1: A, x: Int, y: Int): Int {
    var h = 1; val t0 = x > 3; val t1 = y > 2
    @Borrow val a1: A = if (t1) p0.x else p0.x
    h = comb(h, 10, 1)
    var i2 = 0
    while (i2 < 2) {
        decreases { 2 - i2 }
        i2++
        h = comb(h, 12, 1)
        h = comb(h, y, 1)
        p0.x.n = 15
    }
    h = comb(h, y, 1)
    h = comb(h, y, 1)
    return h
}
fun w307(x: Int, y: Int): Int {
    val o0 = mkB(3, y)
    val o1 = mkA(3)
    val r = f307(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, lookB(@Borrow o0), 1), lookA(@Borrow o1), 1)
}
