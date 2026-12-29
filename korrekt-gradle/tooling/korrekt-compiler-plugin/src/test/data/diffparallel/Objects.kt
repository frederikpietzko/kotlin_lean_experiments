package bank.core

// Generated at random, except for the first part. Two halves of parallel that have nothing in common.

import korrekt.*

class A(val id: Int, var n: Int)
class B(val x: A, var y: A, var k: Int, var z: A?)
fun lim(i: Int): Int = i % 1000
fun comb(a: Int, b: Int, c: Int): Int = ((lim(a) * 7 + lim(b)) * 7 + lim(c)) % 10007
@Borrow fun A.look(): Int = comb(n, id, 1)
@Exclusive fun A.chg(v: Int): Int { val o = n; n = comb(o, v, 2); return o }
@Borrow fun B.lookB(): Int = comb(x.n, y.n, k)
@Exclusive fun B.chgB(v: Int): Int { val o = y.n; y.n = comb(o, v, 3); k = lim(k) + 1; return o }
@Exclusive fun B.part(v: Int): Int { return x.chg(v) }
fun two(@Exclusive a: A, @Borrow b: A): Int { a.n = comb(a.n, b.n, 5); return a.n }
fun keep(@Unique a: A): Int { a.n = lim(a.n) + 1; return a.n }
fun ap(x: Int, f: (Int) -> Int): Int = f(x)

fun w1(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i5 = parallel({ b0.x.chg(b0.x.id); val i1 = 14; comb(a1.n, b1.y.n, 3) }, { a2 = A(11, lim(h0)); val i2 = ap(y) { it % 50 + x % 50 }; a2.look() }) { p3, q4 -> comb(p3, q4, 5) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w2(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i4 = parallel({ a2.also { it.n = lim(a1.n) }; comb(a2.n, a2.n, 0) }, { parallel({ b0.z = null }, { val i1 = comb(3, h0, 8) }); b0.x.n }) { p2, q3 -> comb(p2, q3, 8) }
    repeat(2) { two(@Exclusive b0.y, @Borrow a2) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w6(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b0.x
    a0.also { it.n = lim(h1) }
    parallel({ b0.y.chg(x); if ((if (b0.z == null) 3 else 4) > (b0.z?.n ?: 5)) { two(@Exclusive b0.x, @Borrow b0.y) } }, { val i5 = parallel({ val i2 = comb(h1, h1, 5); x }, { a0.n = lim(a0.n); if (a1.n > b1.x.look()) { keep(a2); a2 = A(12, 1) }; comb((b1.z?.n ?: 5), y, 8) }) { p3, q4 -> comb(p3, q4, 3) }; val i6 = b1.x.id })
    val i13 = parallel({ b1.z = null; b1.y.n }, { if (b0.x.id > comb(h0, b0.y.id, 6)) { h0 = lim(h0) }; val i10 = parallel({ a0.chg(b0.y.look()); val i7 = b0.lookB(); b0.k }, { h0 = lim(y); a0.id }) { p8, q9 -> comb(p8, q9, 9) }; comb(b0.x.n, b0.y.n, 0) }) { p11, q12 -> comb(p11, q12, 0) }
    val i14 = a0.id
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w10(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b0.y
    @Borrow var v2 = a0
    val i9 = parallel({ val i6 = parallel({ repeat(2) { h0 = lim(y) }; h0 }, { val i3 = b1.x.id; b1.lookB() }) { p4, q5 -> comb(p4, q5, 5) }; b1.x.let { q -> q.chg(b1.x.look()) }; b1.x.id }, { two(@Exclusive a0, @Borrow b0.y); comb(a1.n, b0.y.n, 4) }) { p7, q8 -> comb(p7, q8, 2) }
    parallel({ b1.z = null }, { val i10 = b0.x.n; v2 = b0.x })
    a1.let { q -> q.chg(v2.look()) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w11(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    parallel({ if (b1.k > comb(h1, b0.y.id, 1)) { two(@Exclusive b0.y, @Borrow a1) } }, { val i1 = a2.look() })
    val i4 = parallel({ a1.also { it.n = lim(b1.x.n) }; repeat(2) { a2.n = lim(b1.x.n) }; a2.look() }, { b0.x.n = lim(b0.x.id); comb(b0.x.look(), b0.y.look(), 3) }) { p2, q3 -> comb(p2, q3, 3) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w13(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b1.x
    @Exclusive val e2 = b0.y
    val i6 = parallel({ val i3 = b0.y.id; a2 = A(11, lim(ap(b0.y.id) { it % 50 + x % 50 })); b0.y.id }, { b1.x.let { q -> q.chg(b1.y.n) }; b1.k }) { p4, q5 -> comb(p4, q5, 9) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w15(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    b1.z = null
    val i7 = parallel({ two(@Exclusive b0.x, @Borrow a1); b1.x.n }, { if (h0 > a0.n) { a2.chg(a0.look()) }; parallel({ val i1 = x; val i2 = comb(7, 7, 2) }, { val i3 = comb(h0, a0.look(), 0); val i4 = comb(13, h1, 4) }); h1 }) { p5, q6 -> comb(p5, q6, 7) }
    val i15 = parallel({ val i11 = parallel({ h0 = lim(h0); x }, { a2.n = lim(y); val i8 = comb(x, i7, 5); comb(i8, i7, 7) }) { p9, q10 -> comb(p9, q10, 5) }; a2.n }, { val i12 = x; i12 }) { p13, q14 -> comb(p13, q14, 5) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w16(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b0.y
    val i5 = parallel({ if (x > a1.look()) { h1 = lim(comb(h1, x, 0)) }; a1.n }, { val i2 = b1.y.n; b0.x.n }) { p3, q4 -> comb(p3, q4, 7) }
    b0.y.let { q -> q.chg(comb(b1.k, b0.x.id, 2)) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w18(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i4 = parallel({ val i1 = comb(a1.look(), b0.y.id, 7); two(@Exclusive b0.y, @Borrow a1); comb(h0, h0, 1) }, { repeat(2) { two(@Exclusive a2, @Borrow b1.x) }; if (b1.x.id > comb(b1.x.id, b1.x.id, 3)) { b1.x.n = lim(b1.y.n) }; x }) { p2, q3 -> comb(p2, q3, 3) }
    b0.y.let { q -> q.chg(b1.x.n) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w20(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = a2
    parallel({ h1 = lim(comb(b1.x.id, x, 7)) }, { b0.y = A(9, lim(comb(v1.id, b0.x.id, 0))) })
    parallel({ if (comb(b0.x.n, x, 0) > a0.n) { two(@Exclusive a0, @Borrow a2) }; parallel({ a2.n = lim(comb(b0.y.n, b0.k, 0)); b0.chgB(b0.x.n) }, { if (comb(h1, y, 2) > a0.id) { h1 = lim(x) } }) }, { parallel({ if (16 > comb(y, h0, 0)) { a1.n = lim(h0) }; if (21 > comb(h0, a1.n, 7)) { a1.chg(comb(y, h0, 3)) } }, { b1.x.let { q -> q.chg(comb(b1.lookB(), b1.x.look(), 4)) } }) })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w21(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b0.y
    @Borrow val u2 = b0
    if (h1 > b1.lookB()) { h0 = lim(b1.y.n) }
    parallel({ val i3 = b0.x.n }, { two(@Exclusive a0, @Borrow a1) })
    val i4 = b0.lookB()
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w22(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    b1.x.chg(b0.x.look())
    parallel({ if (a1.id > x) { two(@Exclusive a1, @Borrow a0) }; a1.n = lim(a0.id) }, { if (comb(b1.x.id, b1.x.id, 0) > b1.x.n) { b0.y = A(9, lim(a2.n)) } })
    val i4 = parallel({ b0.z = A(10, lim(b0.y.id)); val i1 = comb(b1.lookB(), b0.x.n, 8); a1.look() }, { keep(a2); a2 = A(12, 1); comb(17, a0.n, 7) }) { p2, q3 -> comb(p2, q3, 7) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w24(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow val u1 = b0
    @Borrow var v2 = b0.y
    parallel({ val i3 = a2.n }, { v2 = b0.x })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w25(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b1.x
    @Borrow var v2 = a2
    two(@Exclusive a0, @Borrow v2)
    parallel({ b1.x.n = lim((if (b1.z == null) 3 else 4)); if ((if (b1.z == null) 3 else 4) > (if (b0.z == null) 3 else 4)) { two(@Exclusive b1.x, @Borrow b0.y) } }, { val i3 = a1.look() })
    val i8 = parallel({ val i4 = comb(x, h1, 0); b0.x.n = lim(comb(y, a1.id, 6)); (b0.z?.n ?: 5) }, { val i5 = a2.look(); b1.x.also { it.n = lim(b1.x.id) }; b1.x.n }) { p6, q7 -> comb(p6, q7, 7) }
    val i9 = -4
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w26(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    repeat(2) { two(@Exclusive b1.x, @Borrow a0) }
    val i4 = parallel({ a2.let { q -> q.chg(b0.y.id) }; a0.n }, { val i1 = b1.x.look(); repeat(2) { h1 = lim(y) }; b1.lookB() }) { p2, q3 -> comb(p2, q3, 8) }
    parallel({ val i5 = (if (b1.z == null) 3 else 4); parallel({ if (comb((if (b1.z == null) 3 else 4), a1.n, 2) > b1.lookB()) { two(@Exclusive b1.x, @Borrow a1) }; val i6 = comb((if (b1.z == null) 3 else 4), -6, 3) }, { val i7 = i5; h1 = lim(a0.id) }) }, { two(@Exclusive b0.y, @Borrow b0.x) })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w27(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    b1.x.chg(comb(a2.id, b0.x.id, 5))
    val i4 = parallel({ b0.part(comb(a2.n, y, 4)); b0.x.n }, { val i1 = 9; comb(h1, h1, 7) }) { p2, q3 -> comb(p2, q3, 8) }
    parallel({ b0.part(comb(b0.x.n, b0.y.id, 6)) }, { b1.x.chg(a0.n) })
    if (comb(a0.id, b1.x.look(), 5) > b0.x.id) { b0.chgB(b1.lookB()) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w28(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b1.x
    parallel({ two(@Exclusive b0.x, @Borrow a2) }, { b1.x.n = lim(comb(a1.id, v1.n, 3)) })
    if (comb(h0, b1.y.n, 3) > a0.n) { a0.n = lim(h0) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w31(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    b0.y.let { q -> q.chg(comb(b1.x.n, a0.look(), 2)) }
    val i3 = parallel({ a2.n = lim(a2.id); a0.look() }, { if (b0.x.n > b0.x.n) { b0.z = null }; repeat(2) { a1.n = lim(b1.lookB()) }; comb(b0.x.id, b0.y.id, 6) }) { p1, q2 -> comb(p1, q2, 2) }
    parallel({ two(@Exclusive b1.x, @Borrow a0) }, { a2.let { q -> q.chg(a2.n) } })
    val i4 = h1
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w32(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow val w1 = if (x > y) b0.x else a2
    parallel({ if (x > a1.look()) { two(@Exclusive a1, @Borrow a0) }; val i2 = h0 }, { b0.x.n = lim(b1.x.id); two(@Exclusive b0.x, @Borrow b0.y) })
    two(@Exclusive b0.y, @Borrow a0)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w33(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Exclusive val e1 = b0.x
    @Borrow val u2 = b1
    val i5 = parallel({ two(@Exclusive a1, @Borrow e1); a0.n }, { a2 = A(11, lim(b0.y.id)); b0.lookB() }) { p3, q4 -> comb(p3, q4, 0) }
    val i6 = (b1.z?.n ?: 5)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w34(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    two(@Exclusive b0.x, @Borrow a1)
    val i4 = parallel({ val i1 = b1.x.id; b1.chgB(y); comb(b1.y.n, a1.n, 0) }, { b0.x.also { it.n = lim(comb((b0.z?.n ?: 5), b0.x.look(), 4)) }; h0 }) { p2, q3 -> comb(p2, q3, 4) }
    parallel({ h1 = lim(a2.n) }, { b0.z = null; if (b0.y.look() > comb(b1.x.n, a0.look(), 8)) { two(@Exclusive b0.y, @Borrow b0.x) } })
    a1.chg((b1.z?.n ?: 5))
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w35(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow val w1 = if (x > y) a0 else a1
    @Exclusive val e2 = b0.y
    val i3 = comb(e2.n, e2.n, 1)
    parallel({ b0.y.n = lim(y) }, { if (a2.id > a1.id) { b1.z = A(10, lim(a1.id)) } })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w37(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = a1
    @Exclusive val e2 = b0.y
    val i7 = parallel({ val i3 = comb(b0.x.n, b0.y.id, 8); if (b0.y.look() > (if (b0.z == null) 3 else 4)) { a0.n = lim(17) }; b0.y.look() }, { val i4 = v1.n; comb(a0.id, b0.x.look(), 7) }) { p5, q6 -> comb(p5, q6, 3) }
    val i10 = parallel({ two(@Exclusive a0, @Borrow a2); if (comb(b0.y.id, b0.k, 8) > a1.id) { b0.z = null }; ap(b0.x.id) { it % 50 + y % 50 } }, { h1 = lim(b1.x.id); b1.y.n }) { p8, q9 -> comb(p8, q9, 9) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w40(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i3 = parallel({ if (b0.x.id > comb(b0.y.n, b0.x.id, 4)) { keep(a2); a2 = A(12, 1) }; a0.n }, { b0.x.chg(b1.k); comb(y, b1.x.n, 3) }) { p1, q2 -> comb(p1, q2, 4) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w41(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Exclusive val e1 = a0
    @Borrow var v2 = b0.y
    two(@Exclusive a0, @Borrow v2)
    val i5 = parallel({ b1.x.let { q -> q.chg(a2.id) }; y }, { two(@Exclusive b0.y, @Borrow a0); b0.x.n = lim(comb(a1.id, a0.look(), 8)); b0.y.n }) { p3, q4 -> comb(p3, q4, 2) }
    keep(a2); a2 = A(12, 1)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w44(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b1.x
    @Borrow var v2 = b0.x
    val i3 = a1.n
    parallel({ val i6 = parallel({ a1.n = lim(comb(a1.n, a1.n, 9)); b1.y = A(9, lim(i3)); (if (b1.z == null) 3 else 4) }, { h1 = lim(a0.look()); x }) { p4, q5 -> comb(p4, q5, 1) }; repeat(2) { h1 = lim(a1.n) } }, { repeat(2) { b0.y.chg((b0.z?.n ?: 5)) }; val i7 = b0.y.look() })
    b1.z = A(10, lim(b0.x.n))
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w45(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    parallel({ val i1 = comb(b1.x.n, a2.n, 3) }, { repeat(2) { a1.n = lim(h0) }; val i2 = a1.n })
    parallel({ a2 = A(11, lim((b0.z?.n ?: 5))) }, { repeat(2) { h1 = lim(comb(y, b1.k, 5)) } })
    two(@Exclusive b0.x, @Borrow a1)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w46(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b0.x
    @Borrow val u2 = b0
    a0.also { it.n = lim(comb(b0.lookB(), b1.x.id, 3)) }
    parallel({ repeat(2) { b1.z = A(10, lim(b1.x.look())) }; repeat(2) { b1.chgB(x) } }, { b0.y = A(9, lim(u2.x.n)); h1 = lim(comb(b0.y.id, (if (b0.z == null) 3 else 4), 6)) })
    repeat(2) { two(@Exclusive a2, @Borrow b0.x) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w47(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow val w1 = if (x > y) a0 else b0.x
    @Borrow var v2 = b0.x
    val i3 = b1.x.look()
    parallel({ two(@Exclusive a1, @Borrow a2) }, { b0.y.chg(b1.k) })
    val i6 = parallel({ b0.x.also { it.n = lim(b0.y.n) }; b0.y.n }, { v2 = a0; comb(a1.id, h1, 3) }) { p4, q5 -> comb(p4, q5, 5) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w49(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    parallel({ parallel({ h1 = lim(y); h0 = lim(h1) }, { val i1 = ap(-5) { it % 50 + x % 50 } }); if (a1.n > ap(x) { it % 50 + x % 50 }) { h0 = lim(comb(21, x, 2)) } }, { if (a2.n > b0.x.n) { b1.chgB(b1.x.id) }; keep(a2); a2 = A(12, 1) })
    val i4 = parallel({ two(@Exclusive a1, @Borrow a0); a0.n = lim(a2.look()); a1.id }, { repeat(2) { b1.y = A(9, lim((b1.z?.n ?: 5))) }; b1.x.n }) { p2, q3 -> comb(p2, q3, 3) }
    val i5 = comb(b0.y.look(), a0.n, 2)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w50(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Exclusive val e1 = b0.x
    @Borrow val w2 = if (x > y) b0.x else a1
    parallel({ val i3 = comb(b0.x.id, b1.k, 9); two(@Exclusive b0.x, @Borrow a1) }, { a2.also { it.n = lim(a0.look()) }; h0 = lim(h1) })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w53(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b0.y
    @Borrow var v2 = b0.x
    val i6 = parallel({ repeat(2) { a0.chg(a0.look()) }; val i3 = 13; 16 }, { b0.y.also { it.n = lim(h0) }; two(@Exclusive b0.x, @Borrow a2); comb((b0.z?.n ?: 5), (if (b0.z == null) 3 else 4), 7) }) { p4, q5 -> comb(p4, q5, 8) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w56(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i3 = parallel({ a0.also { it.n = lim(a0.n) }; comb(a0.id, x, 5) }, { keep(a2); a2 = A(12, 1); b0.x.n }) { p1, q2 -> comb(p1, q2, 8) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w57(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i4 = parallel({ if (comb(16, b0.y.look(), 1) > comb(a2.look(), b0.x.n, 2)) { a2 = A(11, lim(b0.k)) }; val i1 = comb(b0.y.id, b0.x.id, 2); i1 }, { b1.x.also { it.n = lim(comb(a0.look(), b1.x.look(), 0)) }; comb(b1.x.n, 9, 6) }) { p2, q3 -> comb(p2, q3, 3) }
    two(@Exclusive a1, @Borrow b0.x)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w58(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i3 = parallel({ b0.y.chg(h0); a0.id }, { b1.z = A(10, lim(b1.x.id)); h1 = lim(b1.x.n); b1.x.n }) { p1, q2 -> comb(p1, q2, 8) }
    val i6 = parallel({ a0.chg(h1); b1.x.look() }, { a2 = A(11, lim(b0.y.n)); comb(b0.y.n, i3, 0) }) { p4, q5 -> comb(p4, q5, 0) }
    two(@Exclusive a0, @Borrow b1.x)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w59(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i4 = parallel({ repeat(2) { a1.chg(h1) }; a1.chg(a2.n); a2.n }, { val i1 = comb(b0.k, b0.k, 5); if (b1.x.n > (b1.z?.n ?: 5)) { two(@Exclusive b1.x, @Borrow b0.y) }; 1 }) { p2, q3 -> comb(p2, q3, 3) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w60(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = a0
    val i5 = parallel({ repeat(2) { two(@Exclusive b0.y, @Borrow a0) }; b0.k }, { b1.x.chg(b0.x.id); val i2 = comb(a2.look(), a0.look(), 7); b1.x.id }) { p3, q4 -> comb(p3, q4, 0) }
    val i9 = parallel({ two(@Exclusive b0.x, @Borrow a1); b0.lookB() }, { val i6 = comb(a0.look(), 23, 7); repeat(2) { v1 = a2 }; i6 }) { p7, q8 -> comb(p7, q8, 4) }
    if (comb(y, h0, 7) > b1.y.n) { v1 = a0 }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w62(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = a2
    repeat(2) { h1 = lim(b0.y.n) }
    val i5 = parallel({ a0.also { it.n = lim(comb((b0.z?.n ?: 5), b0.x.id, 4)) }; y }, { val i2 = b1.x.n; h1 }) { p3, q4 -> comb(p3, q4, 8) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w64(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Exclusive val e1 = b0.x
    h0 = lim(b1.x.n)
    parallel({ two(@Exclusive b1.x, @Borrow b0.x) }, { b0.k = lim(x) })
    if (a2.id > comb(a2.look(), a2.n, 6)) { a1.n = lim(comb(a0.look(), b0.y.look(), 7)) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w66(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    parallel({ parallel({ val i1 = comb(x, a2.n, 9); a2.chg(a2.n) }, { b0.x.n = lim(comb((if (b0.z == null) 3 else 4), b0.x.n, 1)) }) }, { two(@Exclusive a1, @Borrow b1.x) })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w67(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = a2
    parallel({ v1 = b0.x }, { two(@Exclusive a0, @Borrow a1) })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w68(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow val u1 = b1
    if (b1.k > comb(y, b0.y.n, 3)) { a1.n = lim(b1.x.id) }
    parallel({ b0.z = null }, { two(@Exclusive a1, @Borrow a2) })
    h0 = lim(a2.n)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w69(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = a2
    repeat(2) { b1.x.n = lim(comb(b0.y.id, a1.n, 6)) }
    parallel({ two(@Exclusive b0.x, @Borrow b1.x) }, { a1.chg(20) })
    val i2 = comb(a1.look(), y, 8)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w76(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    two(@Exclusive a1, @Borrow b1.x)
    parallel({ val i1 = h0 }, { if (b0.x.id > comb(b0.lookB(), b1.lookB(), 6)) { b1.z = A(10, lim(b1.x.look())) } })
    if (b0.y.look() > a1.look()) { b1.part((b1.z?.n ?: 5)) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w78(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b1.x
    if (v1.n > a0.look()) { two(@Exclusive b0.x, @Borrow a0) }
    parallel({ repeat(2) { h1 = lim(b0.x.n) } }, { a0.chg(a1.id); val i2 = a1.n })
    parallel({ v1 = a0; a0.also { it.n = lim(a0.look()) } }, { if (comb(a2.id, (if (b1.z == null) 3 else 4), 0) > b0.k) { a1.chg(b1.x.n) } })
    two(@Exclusive b0.y, @Borrow a0)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w79(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i5 = parallel({ b1.part(16); val i1 = a0.n; a0.n }, { a2.also { it.n = lim(comb(b0.x.id, b0.y.id, 4)) }; val i2 = b0.y.id; b0.x.n }) { p3, q4 -> comb(p3, q4, 9) }
    two(@Exclusive a1, @Borrow b0.y)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w80(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    keep(a2); a2 = A(12, 1)
    parallel({ repeat(2) { two(@Exclusive a2, @Borrow a0) } }, { if (a1.id > a1.look()) { a1.n = lim(19) }; a1.chg(a1.look()) })
    two(@Exclusive b0.x, @Borrow b1.x)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w81(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow val u1 = b1
    @Borrow var v2 = b0.x
    parallel({ if (comb(v2.look(), a2.look(), 2) > a2.id) { h1 = lim(h1) } }, { repeat(2) { b0.z = null } })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w84(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i1 = comb((if (b0.z == null) 3 else 4), a0.id, 0)
    parallel({ two(@Exclusive b0.y, @Borrow b0.x) }, { parallel({ b1.part(comb(y, a0.n, 2)) }, { val i2 = h1; h1 = lim(i2) }) })
    parallel({ repeat(2) { b0.y.n = lim(b0.x.n) } }, { b1.y = A(9, lim(h0)) })
    b0.z = A(10, lim(comb(b1.lookB(), b0.lookB(), 0)))
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w88(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i3 = parallel({ if (comb(b0.x.id, h1, 1) > x) { two(@Exclusive b1.x, @Borrow b0.y) }; repeat(2) { b1.x.n = lim(comb(b0.x.look(), a2.look(), 7)) }; comb(b0.x.n, b1.x.n, 9) }, { h0 = lim(a1.n); h0 = lim(h0); comb(y, x, 4) }) { p1, q2 -> comb(p1, q2, 5) }
    val i7 = parallel({ parallel({ a0.chg(x) }, { b0.z = null }); b0.x.look() }, { val i4 = b0.x.id; two(@Exclusive b0.y, @Borrow a1); comb(b0.x.n, h0, 8) }) { p5, q6 -> comb(p5, q6, 7) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w89(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b1.x
    parallel({ a2 = A(11, lim(x)) }, { val i4 = parallel({ if (comb(b0.y.id, (b0.z?.n ?: 5), 9) > comb(b0.y.id, (if (b0.z == null) 3 else 4), 7)) { b0.y.chg(comb(b0.lookB(), b0.x.look(), 7)) }; b0.y.id }, { b1.x.let { q -> q.chg(a0.id) }; b1.x.n }) { p2, q3 -> comb(p2, q3, 9) } })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w92(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = a0
    b1.x.chg(b1.y.n)
    parallel({ b1.k = lim(comb((b1.z?.n ?: 5), b1.x.id, 9)); b1.k = lim(26) }, { b0.x.chg(b0.x.id); val i2 = comb(a2.id, (if (b0.z == null) 3 else 4), 0) })
    parallel({ two(@Exclusive a1, @Borrow b0.y); two(@Exclusive b0.x, @Borrow v1) }, { val i3 = b1.x.look(); b1.k = lim(b1.x.look()) })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w96(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i1 = comb(-8, (b1.z?.n ?: 5), 4)
    val i7 = parallel({ two(@Exclusive a1, @Borrow a2); val i4 = parallel({ two(@Exclusive b1.x, @Borrow b0.y); two(@Exclusive b0.y, @Borrow a1); b1.k }, { a2.n = lim(i1); comb(a2.look(), h0, 0) }) { p2, q3 -> comb(p2, q3, 5) }; b0.lookB() }, { a0.also { it.n = lim(comb(29, y, 1)) }; comb(a0.n, y, 0) }) { p5, q6 -> comb(p5, q6, 2) }
    parallel({ val i8 = comb(i7, a2.n, 5); b1.k = lim(b1.lookB()) }, { if (h1 > x) { a1.chg(h1) }; a1.let { q -> q.chg(comb(h1, h1, 1)) } })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w97(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    two(@Exclusive a2, @Borrow b1.x)
    parallel({ val i1 = comb(a0.id, b1.x.n, 0); b0.y.chg(comb(b1.lookB(), b1.x.look(), 7)) }, { h0 = lim(-6); h0 = lim(h0) })
    val i5 = parallel({ repeat(2) { b0.z = A(10, lim(comb(b1.k, b1.x.id, 3))) }; val i2 = comb(a0.n, b0.y.n, 4); 24 }, { repeat(2) { a2.chg(a2.id) }; if (a2.n > y) { keep(a2); a2 = A(12, 1) }; x }) { p3, q4 -> comb(p3, q4, 7) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w99(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b0.y
    @Borrow var v2 = a1
    parallel({ b0.x.also { it.n = lim(a1.look()) }; if (comb(b1.x.look(), (if (b0.z == null) 3 else 4), 3) > b0.x.n) { two(@Exclusive b0.x, @Borrow v2) } }, { val i3 = v1.n })
    two(@Exclusive b0.y, @Borrow a1)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w100(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow val w1 = if (x > y) b1.x else a1
    @Borrow val w2 = if (x > y) b0.x else w1
    val i7 = parallel({ a1.n = lim(w2.id); val i3 = comb(b1.x.n, b1.k, 8); b1.x.id }, { val i4 = comb(b0.lookB(), (b0.z?.n ?: 5), 3); b0.k = lim(comb(b0.x.id, b0.lookB(), 7)); comb(b0.y.n, a2.id, 2) }) { p5, q6 -> comb(p5, q6, 2) }
    val i10 = parallel({ if ((if (b1.z == null) 3 else 4) > h1) { b1.k = lim(b1.lookB()) }; b1.x.let { q -> q.chg(i7) }; comb(22, h1, 4) }, { a1.chg(h0); parallel({ if (ap(b0.lookB()) { it % 50 + x % 50 } > comb(b0.y.n, b0.y.id, 5)) { b0.chgB(b0.y.n) } }, { a1.let { q -> q.chg(y) }; if (a1.look() > comb(a0.n, h0, 5)) { two(@Exclusive a0, @Borrow a1) } }); a0.id }) { p8, q9 -> comb(p8, q9, 2) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w102(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i4 = parallel({ val i1 = b1.x.look(); a1.also { it.n = lim(y) }; a0.look() }, { two(@Exclusive b0.y, @Borrow b0.x); parallel({ b0.y.also { it.n = lim(comb(15, y, 7)) }; b0.x.also { it.n = lim(b0.x.look()) } }, { h0 = lim(h0) }); b0.y.look() }) { p2, q3 -> comb(p2, q3, 0) }
    parallel({ val i5 = h1 }, { val i9 = parallel({ val i6 = a1.n; repeat(2) { b1.x.chg(comb(b1.x.id, (if (b1.z == null) 3 else 4), 3)) }; comb(b1.x.n, (if (b1.z == null) 3 else 4), 7) }, { a2.chg(a2.look()); a2.id }) { p7, q8 -> comb(p7, q8, 4) }; parallel({ a1.n = lim(x); a1.chg(a1.n) }, { b1.x.let { q -> q.chg((if (b1.z == null) 3 else 4)) } }) })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w103(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow val u1 = b0
    parallel({ val i2 = (b0.z?.n ?: 5) }, { two(@Exclusive b0.x, @Borrow a1); b0.y = A(9, lim(comb(b0.x.id, y, 7))) })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w104(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b0.y
    parallel({ a1.n = lim(27); two(@Exclusive b0.x, @Borrow a1) }, { parallel({ if (a2.id > a2.n) { v1 = a2 }; a2.chg(comb(y, x, 9)) }, { h1 = lim(a0.look()) }) })
    two(@Exclusive b0.x, @Borrow b1.x)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w105(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i1 = b1.lookB()
    parallel({ val i4 = parallel({ b0.x.chg(b0.y.look()); ap(i1) { it % 50 + b0.x.id % 50 } }, { a1.chg(comb(x, y, 6)); a1.chg(y); comb(a1.id, 14, 3) }) { p2, q3 -> comb(p2, q3, 9) } }, { val i8 = parallel({ h0 = lim(comb(h0, y, 1)); a0.id }, { repeat(2) { b1.x.n = lim(i1) }; val i5 = comb(b1.k, b1.x.id, 6); comb(b1.x.look(), i1, 3) }) { p6, q7 -> comb(p6, q7, 7) } })
    if (x > comb(b1.y.n, b0.y.id, 5)) { b0.y = A(9, lim(comb(i1, b0.x.n, 8))) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w107(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    two(@Exclusive b0.y, @Borrow a0)
    parallel({ a1.chg(a1.n) }, { b1.y = A(9, lim(b1.x.id)) })
    val i4 = parallel({ b0.part(b1.x.n); val i1 = h0; (if (b1.z == null) 3 else 4) }, { two(@Exclusive a0, @Borrow a2); x }) { p2, q3 -> comb(p2, q3, 2) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w117(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    repeat(2) { two(@Exclusive a2, @Borrow b0.y) }
    parallel({ val i1 = comb(h1, h1, 7) }, { val i5 = parallel({ two(@Exclusive b0.x, @Borrow a2); a1.id }, { val i2 = h0; i2 }) { p3, q4 -> comb(p3, q4, 8) }; b0.y.chg(y) })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w118(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = a1
    val i4 = parallel({ if (comb(a0.n, 4, 9) > a0.look()) { v1 = a2 }; (if (b1.z == null) 3 else 4) }, { repeat(2) { a1.chg(-1) }; (b0.z?.n ?: 5) }) { p2, q3 -> comb(p2, q3, 5) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w119(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    a0.also { it.n = lim(b0.x.look()) }
    parallel({ val i1 = b0.y.n }, { b1.x.let { q -> q.chg(comb(b1.x.id, a0.id, 3)) } })
    val i2 = y
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w121(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    repeat(2) { a1.n = lim(b1.x.look()) }
    parallel({ val i1 = b0.x.n }, { parallel({ b1.z = A(10, lim(b1.k)) }, { a0.chg(a0.id) }); a0.let { q -> q.chg(a0.id) } })
    parallel({ two(@Exclusive b1.x, @Borrow a0); if (b0.lookB() > comb(b1.y.n, b1.lookB(), 2)) { two(@Exclusive b1.x, @Borrow a1) } }, { a2 = A(11, lim(comb(a2.id, a2.look(), 4))); a2.let { q -> q.chg(comb(x, h1, 2)) } })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w123(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow val w1 = if (x > y) a1 else a2
    if (a1.n > h0) { a1.chg(b0.x.id) }
    parallel({ val i2 = b1.x.n }, { h1 = lim(a0.look()) })
    two(@Exclusive a2, @Borrow b0.y)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w125(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow val u1 = b1
    repeat(2) { two(@Exclusive a1, @Borrow a0) }
    parallel({ parallel({ repeat(2) { b0.k = lim(comb(a0.id, (if (b0.z == null) 3 else 4), 3)) }; two(@Exclusive a0, @Borrow b0.y) }, { val i2 = y; val i3 = ap(i2) { it % 50 + -6 % 50 } }); val i4 = comb(y, b0.x.id, 4) }, { val i5 = a1.n })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w126(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Exclusive val e1 = b0.x
    val i4 = parallel({ b1.k = lim(b1.x.look()); b0.y.chg(comb(b0.x.n, b1.x.n, 0)); comb(b0.x.id, -5, 4) }, { a1.n = lim(x); repeat(2) { two(@Exclusive a1, @Borrow a2) }; a2.n }) { p2, q3 -> comb(p2, q3, 8) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w127(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    parallel({ if (a0.id > h1) { b0.z = null }; if (b0.x.n > b0.x.n) { b0.z = null } }, { b1.x.n = lim(a1.look()) })
    val i4 = parallel({ val i1 = y; a2.look() }, { repeat(2) { b1.part(b1.y.n) }; b0.x.let { q -> q.chg(b0.x.n) }; b0.y.look() }) { p2, q3 -> comb(p2, q3, 0) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w130(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    if (a0.id > b0.x.id) { two(@Exclusive b1.x, @Borrow b0.x) }
    val i3 = parallel({ b0.part((if (b0.z == null) 3 else 4)); a0.look() }, { b1.k = lim(b1.x.look()); b1.x.id }) { p1, q2 -> comb(p1, q2, 7) }
    parallel({ b1.x.also { it.n = lim(a2.id) } }, { b0.part(a1.id) })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w133(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Exclusive val e1 = a0
    parallel({ val i2 = a2.id; if (a1.id > b0.y.n) { two(@Exclusive b0.x, @Borrow a1) } }, { parallel({ repeat(2) { h0 = lim(h0) } }, { val i3 = b1.x.n; repeat(2) { b1.part(comb(29, a0.n, 6)) } }) })
    two(@Exclusive a2, @Borrow a1)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w134(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b0.y
    v1 = b0.y
    parallel({ a1.n = lim(comb(h1, h1, 5)); if (y > h1) { v1 = a1 } }, { val i2 = b1.y.n })
    two(@Exclusive b0.y, @Borrow b0.x)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w135(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i3 = parallel({ b1.x.n = lim(comb(b1.lookB(), b1.y.n, 3)); b1.x.id }, { two(@Exclusive a1, @Borrow b0.x); b0.x.n }) { p1, q2 -> comb(p1, q2, 7) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w136(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow var v1 = b1.x
    parallel({ val i2 = b1.k }, { if (a2.n > b0.x.look()) { b0.part(comb(a1.n, y, 2)) }; val i3 = a2.id })
    parallel({ b1.k = lim(b1.x.n); val i4 = comb(h1, b1.x.n, 1) }, { b0.chgB(b0.x.n); b0.y = A(9, lim(b0.x.id)) })
    b1.x.let { q -> q.chg(ap(a1.look()) { it % 50 + 22 % 50 }) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w137(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow val w1 = if (x > y) a1 else b1.x
    repeat(2) { two(@Exclusive b1.x, @Borrow b0.x) }
    parallel({ if (comb(21, b0.x.n, 5) > b0.y.look()) { two(@Exclusive a0, @Borrow b0.y) } }, { val i2 = b1.x.n })
    parallel({ a0.let { q -> q.chg(x) }; val i3 = -6 }, { two(@Exclusive a2, @Borrow a1) })
    b0.y.let { q -> q.chg(comb(a1.look(), b1.x.n, 5)) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w139(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow val u1 = b0
    val i2 = b1.k
    val i5 = parallel({ h1 = lim(h0); if (i2 > 8) { h0 = lim(y) }; h0 }, { two(@Exclusive b1.x, @Borrow b0.y); b1.k }) { p3, q4 -> comb(p3, q4, 7) }
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w143(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i3 = parallel({ two(@Exclusive a2, @Borrow a1); a2.id }, { b0.z = null; b0.x.id }) { p1, q2 -> comb(p1, q2, 6) }
    parallel({ b1.x.chg(h0); repeat(2) { b0.y.n = lim(a1.n) } }, { a2.chg(16) })
    val i4 = b0.x.n
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w144(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    two(@Exclusive a2, @Borrow a1)
    parallel({ val i1 = b1.k }, { two(@Exclusive a0, @Borrow a2); b0.z = A(10, lim(y)) })
    val i2 = b0.x.look()
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w148(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    parallel({ b0.z = A(10, lim(comb(x, h0, 3))) }, { two(@Exclusive a2, @Borrow b1.x); val i1 = 29 })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w154(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Borrow val u1 = b0
    parallel({ val i2 = 28; a0.n = lim(i2) }, { b0.z = A(10, lim((if (b0.z == null) 3 else 4))); val i3 = h1 })
    parallel({ val i4 = x }, { parallel({ a1.let { q -> q.chg(b1.x.id) } }, { a0.chg(a0.id); b0.x.chg((if (b0.z == null) 3 else 4)) }) })
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w156(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    val i1 = a0.look()
    parallel({ if (b1.x.id > comb(a1.look(), b1.x.n, 7)) { two(@Exclusive a0, @Borrow b1.x) } }, { b0.y.chg(b0.k); parallel({ b0.part(b0.y.look()) }, { val i2 = x; val i3 = comb(y, y, 0) }) })
    b0.y = A(9, lim(b0.x.id))
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w164(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    @Exclusive val e1 = b1.y
    @Exclusive val e2 = a0
    two(@Exclusive b0.y, @Borrow a1)
    parallel({ val i3 = b1.y.n }, { if (y > e2.id) { two(@Exclusive b0.x, @Borrow b0.y) } })
    val i7 = parallel({ two(@Exclusive a2, @Borrow b1.x); h0 }, { val i4 = b0.y.n; b0.x.let { q -> q.chg(i4) }; comb(b0.x.look(), b0.y.look(), 7) }) { p5, q6 -> comb(p5, q6, 5) }
    two(@Exclusive a2, @Borrow b0.y)
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
fun w169(x: Int, y: Int): Int {
    var h0 = 1
    var h1 = 2
    val a0 = A(1, x)
    val a1 = A(2, y)
    var a2 = A(3, 5)
    val b0 = B(A(4, x), A(5, y), 6, null)
    val b1 = B(A(6, 1), A(7, 2), y, A(8, x))
    parallel({ b1.z = null }, { val i1 = comb(h1, -6, 8) })
    parallel({ a1.chg(a1.look()); if (comb(a0.id, h0, 0) > comb(a1.n, h0, 4)) { two(@Exclusive a1, @Borrow a0) } }, { h1 = lim(b0.x.n) })
    b0.y = A(9, lim(comb(a2.n, a1.look(), 6)))
    return comb(comb(a0.look(), a1.look(), a2.look()), comb(b0.lookB(), b1.lookB(), h0), comb(h1, b0.x.look(), b1.y.look()))
}
