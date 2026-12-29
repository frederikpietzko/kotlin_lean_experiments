package bank.core

// Generated at random, except for the first part. Function values: passed, stored, returned, chosen, with captured values.

import korrekt.*

fun lim(x: Int): Int = x % 1000
fun comb(a: Int, b: Int, k: Int): Int = lim(lim(a) * 7 + lim(b) * 3 + k)
data class P(val v: Int, val w: Int)
data class Op(val f: (Int) -> Int, val k: Int)
data class Two(val g: (Int, Int) -> Int, val h: (() -> Int)?)
sealed interface S
data class SF(val f: (Int) -> Int) : S
data class SK(val k: Int) : S
class M(val id: Int, var n: Int, var f: (Int) -> Int) { val start = f(1); var g: () -> Int = { comb(id, 3, 5) } }
fun dbl(x: Int): Int = lim(x) * 2
fun add(x: Int, y: Int): Int = lim(x) + lim(y)
fun mk(v: Int): P = P(v, 3)
fun ap(x: Int, f: (Int) -> Int): Int = f(x)
fun ap2(x: Int, f: (Int) -> Int): Int = f(f(x))
fun both(x: Int, f: (Int) -> Int, g: (Int) -> Int): Int = comb(f(x), g(x), 2)
fun fold(n: Int, z: Int, f: (Int, Int) -> Int): Int { var a = z; for (i in 0 until n) { invariant { true }; a = f(a, i) }; return a }
fun first(n: Int, f: (Int) -> Boolean): Int { for (i in 0 until n) if (f(i)) return i; return -1 }
fun opt(x: Int, f: ((Int) -> Int)?): Int = f?.invoke(x) ?: comb(x, 1, 1)
fun optMust(x: Int, f: ((Int) -> Int)?): Int = if (f != null) f(x) else 4
fun thunk(f: () -> Int): Int = lim(f()) + 1
fun adder(k: Int): (Int) -> Int = { lim(it) + lim(k) }
fun comp(f: (Int) -> Int, g: (Int) -> Int): (Int) -> Int = { f(g(it)) }
fun curry(k: Int): (Int) -> (Int) -> Int = { a -> { b -> comb(a, b, lim(k)) } }
fun pr(f: (P) -> P): Int { val p = f(P(1, 2)); return comb(p.v, p.w, 3) }
fun runS(s: S, x: Int): Int = when (s) { is SF -> s.f(x); is SK -> lim(s.k) }
@Exclusive fun M.step(x: Int): Int { n = lim(n) + 1; val r = f(x); n = lim(n) + lim(r) % 5; return comb(r, n, 1) }
@Exclusive fun M.swap(h: (Int) -> Int): Int { val old = f(2); f = h; return comb(old, f(2), 7) }
@Borrow fun M.look(x: Int): Int = comb(f(x), g(), start)
@Borrow fun M.idf(): () -> Int = { lim(id) + 1 }

fun w0(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = ap2(first(0) { i -> comb(comb(i, x, 8), i, 5) > pr { p -> mk(p.w) } }, { p1 -> ap(p1) { ap(x, ::dbl) } })
    h = pr { p -> p }
    val g10: (Int, Int) -> Int = { p11, p12 -> val v13 = p12; ap2(opt(both(comb(p11, p11, 4), { p14 -> if (t0) y else p14 }, { p15 -> p11 }), null), { p31 -> if (p12 > fold(4, runS(SK(p31), p31), { p32, p33 -> ap2(p11, ::dbl) })) p31 else p31 }) }
    val f36: (Int) -> Int = { p37 -> both(ap(pr { p -> P(x, p.v) }) { thunk({ p37 }) }, adder(p37), adder(p37)) }
    h = opt(comb(comb(pr { p -> p.copy(w = p.v) }, ap(x, ::dbl), 4), h, 7), (if (thunk({ y }) % 3 == 0) (if (comb(both(x, ::dbl, ::dbl), y, 9) % 3 == 0) comp(comp(f36, ::dbl), adder(x)) else (if (h % 3 == 0) { p39: Int -> 7 } else { p40: Int -> p40 })) else null))
    return comb(x, h, 5)
}
fun w1(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val f1: (Int) -> Int = { p2 -> comb(fold(4, x, { p3, p4 -> comb(p2, p4, 4) }), p2, 3) }
    var q7: (Int) -> Int = f1
    if (t0) q7 = { x }
    h = comb(h, q7(runS(SK(x), opt(thunk({ 3 }), null))), 6)
    repeat(3) { i25 -> h = comb(h, i25, 2) }
    h = (if (y % 3 == 0) f1(first(1) { i -> !t0 && y < y }) else (if (both(y, curry(30)(y), f1) % 3 == 0) (if (!t0 && y < x) both(y, ::dbl, ::dbl) else y) else -6))
    repeat(3) { i43 -> h = comb(h, ap2(thunk({ ap(x) { val v44 = it; comb(22, it, 1) } }), f1), 2) }
    val t45: () -> Int = { comb(y, x, 3) }
    return comb(y, h, 1)
}
fun w2(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val t1: () -> Int = { (if ((if (!t0 && 14 < x) both(6, (if (!t0 && x < x) ::dbl else ::dbl), { p5 -> y }) else y) % 3 == 0) y else fold(1, ap2(y, (if (3 > x) ::dbl else ::dbl)), { p8, p9 -> ap2(comb(p9, 4, 2), (if (t0) ::dbl else ::dbl)) })) }
    val f10: (Int) -> Int = ::dbl
    repeat(3) { i11 -> h = comb(h, fold(0, thunk(t1), { p14, p15 -> ap2(adder(y)(ap(x) { p16 -> val v17 = p14; p14 }), { val v18 = pr { p -> mk(it) }; both(p14, f10, ::dbl) }) }), 2) }
    val m19 = M(comb(runS(SK(y), opt(first(3) { i -> -4 % 3 == 0 }, (if (both(x, ::dbl, ::dbl) % 3 == 0) ::lim else null))), (if (h % 3 == 0) y else y), 9), ap2(x, f10), { p22 -> var u23 = y; repeat(2) { u23 = comb(u23, it, 1) }; u23 })
    return comb(first(5) { i -> t0 }, h, 2)
}
fun w3(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val o1 = Op((if (!t0 && y < h) { p7: Int -> ap2((if (t0) p7 else p7), { p8: Int -> p7 }) } else ::lim), pr { p -> mk(y) })
    val f15: (Int) -> Int = { p16 -> curry(pr { p -> p.copy(w = runS(SK(p.w), p.v)) })(o1.k)(optMust((if (!t0 && y < p16) p16 else p16), comp(::dbl, ::dbl))) }
    val m24 = M(ap(5, f15), first(2) { i -> pr { p -> p } % 3 == 0 }, { p51 -> ap(x, f15) })
    repeat(3) { i52 -> h = comb(h, comb(x, first(4) { i -> opt(i, (if (fold(4, i, ::add) % 3 == 0) { p57: Int -> x } else null)) > comb(curry(11)(x)(-1), fold(1, i, { p60, p61 -> y }), 3) }, 8), 2) }
    m24.g = { pr { p -> p.copy(w = p.v) } }
    repeat(3) { i72 -> h = comb(h, ap(6, comp({ p73 -> val v74 = comb(x, p73, 4); runS(SF(::dbl), v74) }, f15)), 2) }
    val o75 = Op(f15, h)
    repeat(3) { i76 -> h = comb(h, i76, 2) }
    return comb(thunk({ y }), h, 8)
}
fun w4(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    repeat(3) { i1 -> h = comb(h, i1, 2) }
    val m2 = M(x, y, (if (fold(1, y, ::add) > comb(fold(0, pr { p -> p }, { p10, p11 -> (if (t0) x else p11) }), x, 4)) { p12: Int -> both(both(p12, ::dbl, ::dbl), { p13: Int -> p12 }, ::lim) } else { p14: Int -> ap(p14) { p15: Int -> x } }))
    val g16: (Int, Int) -> Int = { p17, p18 -> y }
    repeat(3) { i19 -> h = comb(h, both(x, { comb(fold(2, 8, ::add), x, 0) }, (if (i19 > comb(comb(i19, h, 0), thunk({ 26 }), 2)) { p25: Int -> curry(p25)(p25)(y) } else { p26: Int -> if (!t0 && x < 9) y else first(0) { i -> i % 3 == 0 } })), 2) }
    val f27: (Int) -> Int = { it }
    h = fold(3, comb(h, both(adder(x)(27), { x }, (if (!t0 && 6 < h) ::dbl else f27)), 7), { p28, p29 -> comb(ap(thunk({ p28 }), { p28 }), opt(runS(SK(p28), p28), ::lim), 6) })
    return comb(optMust(x, null), h, 4)
}
fun w5(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val g1: (Int, Int) -> Int = { p2, p3 -> both(y, curry(adder(p2)(runS(SK(p3), p3)))(p2), (if (t0) { p4: Int -> var u5 = p3; repeat(2) { u5 = comb(u5, it, 1) }; u5 } else { p6: Int -> comb(p2, p2, 4) })) }
    h = thunk({ y })
    val f7 = adder(y)
    val o8 = Op((if (!t0 && y < -9) (if (t0) { p15: Int -> thunk({ p15 }) } else f7) else f7), curry(ap2(fold(4, f7(9), g1), { 29 }))((if (t0) y else ap(6, f7)))(x))
    return comb(first(4) { i -> optMust(optMust(runS(SF(f7), i), null), null) > i }, h, 0)
}
fun w6(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = h
    val o1 = Op({ both(runS(SF((if (y % 3 == 0) ::dbl else ::dbl)), pr { p -> mk(p.v) }), comp((if (t0) ::dbl else ::dbl), (if (t0) ::dbl else ::dbl)), curry(9)(it)) }, comb(comb(x, thunk({ thunk({ y }) }), 1), x, 4))
    h = comb(ap(18, { x }), o1.f(y), 1)
    val m2 = M(comb(x, thunk({ pr { p -> p.copy(w = o1.k) } }), 4), y, { p3 -> if (!t0 && y < p3) adder(p3)(o1.f(comb(x, x, 3))) else comb(p3, p3, 0) })
    return comb(both(fold(2, both(first(0) { i -> i % 3 == 0 }, (if (t0) ::dbl else ::dbl), curry(x)(x)), ::add), (if (t0) { p27: Int -> x } else { p28: Int -> o1.k }), adder(x)), h, 7)
}
fun w7(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val f1: (Int) -> Int = { p2 -> runS(SF({ p3 -> var u4 = p3; repeat(2) { u4 = comb(u4, it, 1) }; u4 }), curry(opt(p2, (if (t0) ::dbl else null)))(runS(SF(::dbl), p2))(y)) }
    h = x
    val t5: () -> Int = { -1 }
    val m6 = M(comb(first(4) { i -> i > both((if (27 % 3 == 0) i else i), curry(7)(y), (if (!t0 && x < y) ::dbl else f1)) }, 9, 2), ap2(h, f1), { p7 -> p7 })
    repeat(3) { i8 -> h = comb(h, both(comb(curry(curry(h)(y)(h))(runS(SF(::dbl), 22))((if (!t0 && y < y) x else i8)), y, 0), f1, curry(x)(ap(y, (if (t0) f1 else f1)))), 2) }
    val g9: (Int, Int) -> Int = { p10, p11 -> comb(comb(y, comb(thunk({ 21 }), p11, 9), 5), x, 0) }
    return comb(comb(thunk({ x }), both(comb(fold(4, x, { p14, p15 -> p14 }), pr { p -> mk(p.v) }, 7), f1, curry(y)(thunk({ x }))), 1), h, 2)
}
fun w8(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val f1 = comp(::dbl, curry(21)(y))
    val m2 = M(both(curry(h)(y)(h), (if (!t0 && x < y) ::dbl else { p3: Int -> ap2(18, f1) }), f1), comb(comb(y, (if (comb(x, h, 3) > comb(y, 19, 8)) ap(x, f1) else ap(-1) { val v4 = y; it }), 9), (if (t0) first(6) { i -> t0 } else (if (first(1) { i -> y % 3 == 0 } > both(x, ::dbl, ::dbl)) both(h, f1, ::dbl) else thunk({ y }))), 8), adder(x))
    var q10: (Int) -> Int = (if (t0) f1 else f1)
    if (comb(comb(3, curry(optMust(y, ::dbl))(ap2(x, ::dbl))(x), 1), (if (ap(x, (if (x > x) f1 else f1)) % 3 == 0) thunk({ x }) else h), 7) % 3 == 0) q10 = (if (t0) curry(y)(x) else f1)
    h = comb(h, q10(h), 6)
    h = both((if (first(3) { i -> i > x } % 3 == 0) both(comb(h, h, 6), comp(::dbl, f1), curry(x)(h)) else curry(comb(y, y, 0))(x)(both(h, ::dbl, ::dbl))), curry(runS(SF(f1), both(24, ::dbl, ::dbl)))(curry(ap(y, f1))(ap2(x, f1))(x)), (if (t0) f1 else adder(comb(x, h, 6))))
    val f24: (Int) -> Int = { p25 -> val v26 = ap2(p25, comp(f1, (if (t0) ::dbl else f1))); x }
    val f27: (Int) -> Int = { p28 -> val v29 = (if (t0) pr { p -> mk(p28) } else (if (comb(y, x, 4) % 3 == 0) first(6) { i -> i > p28 } else y)); p28 }
    val f30 = comp(comp((if (!t0 && 16 < x) comp(f24, f24) else f27), f24), ::lim)
    return comb(first(6) { i -> !t0 && x < 9 }, h, 9)
}
fun w9(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val g1: (Int, Int) -> Int = { p2, p3 -> val v4 = comb(ap(p2) { p5 -> fold(0, thunk({ p3 }), { p8, p9 -> p5 }) }, p2, 1); fold(2, p2, { p10, p11 -> val v12 = (if (thunk({ curry(v4)(x)(p3) }) % 3 == 0) comb(y, p10, 4) else fold(0, ap2(v4, ::dbl), { p21, p22 -> val v23 = curry(p11)(p22)(x); first(3) { i -> t0 } })); comb(runS(SK(comb(p3, p10, 8)), curry(p10)(p10)(p11)), 10, 7) }) }
    val m29 = M(11, curry(first(2) { i -> i % 3 == 0 })(9)((if (x % 3 == 0) y else 20)), (if (y % 3 == 0) comp(::lim, (if (curry(x)(y)(x) % 3 == 0) { p37: Int -> val v38 = x; p37 } else comp(::dbl, ::dbl))) else comp({ p39: Int -> var u40 = x; repeat(2) { u40 = comb(u40, it, 1) }; u40 }, { p41: Int -> both(-3, ::dbl, ::dbl) })))
    val g42: (Int, Int) -> Int = { p43, p44 -> p44 }
    return comb(fold(3, curry(y)(12)(pr { p -> p }), { p52, p53 -> var u54 = p53; repeat(2) { u54 = comb(u54, it, 1) }; u54 }), h, 6)
}
fun w10(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val t1: () -> Int = { comb(curry(fold(0, pr { p -> mk(p.w) }, { p5, p6 -> p5 }))(first(0) { i -> t0 })(y), x, 8) }
    val o7 = Op(::dbl, -1)
    val m8 = M((if (both(comb(first(2) { i -> y > i }, curry(x)(h)(y), 5), comp(::dbl, { p9 -> if (t0) y else p9 }), { curry(x)(y)(it) }) > thunk(t1)) 2 else y), (if (both(adder(11)(comb(h, x, 7)), { p10 -> adder(x)(y) }, { p11 -> if (ap2(x, ::dbl) % 3 == 0) 8 else p11 }) > runS(SK(comb(o7.k, first(5) { i -> !t0 && -7 < i }, 7)), curry(curry(y)(y)(-3))(first(3) { i -> !t0 && 8 < y })(runS(SF(::dbl), h)))) adder(x)(comb(y, ap(26) { 3 }, 6)) else both(curry(first(2) { i -> !t0 && y < -1 })(both(y, ::dbl, ::dbl))(x), { p14 -> curry(x)(p14)(1) }, { p15 -> optMust(p15, null) })), { ap(first(3) { i -> thunk(t1) % 3 == 0 }, { p16 -> fold(4, y, ::add) }) })
    val m21 = M(y, y, comp({ p22 -> val v23 = comb(fold(1, y, ::add), y, 0); y }, { comb(thunk({ it }), comb(x, x, 7), 7) }))
    return comb(x, h, 1)
}
fun w11(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val o1 = Op({ p2 -> pr { p -> p } }, first(4) { i -> 5 % 3 == 0 })
    repeat(3) { i6 -> h = comb(h, x, 2) }
    h = y
    return comb(first(3) { i -> runS(SK(pr { p -> p }), x) > curry(curry(curry(x)(i)(6))(ap(i, ::dbl))(o1.k))(pr { p -> P(runS(SF(::dbl), y), p.v) })(curry(x)(i)(i)) }, h, 8)
}
fun w12(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = y
    val g1: (Int, Int) -> Int = { p2, p3 -> (if (comb(runS(SF((if (p2 % 3 == 0) ::dbl else ::dbl)), p2), first(4) { i -> x % 3 == 0 }, 9) % 3 == 0) fold(2, p3, { p7, p8 -> val v9 = thunk({ comb(p7, p8, 8) }); p8 }) else curry(comb(-7, p3, 2))(thunk({ fold(4, p3, ::add) }))(p3)) }
    val g17: (Int, Int) -> Int = { p18, p19 -> comb(curry(p19)(comb(optMust(y, null), opt(p18, (if (p19 % 3 == 0) ::dbl else null)), 2))(fold(2, p18, { p20, p21 -> ap2(x, ::dbl) })), ap2(ap2(thunk({ p19 }), { val v25 = p18; x }), { first(3) { i -> p18 > it } }), 0) }
    val f26: (Int) -> Int = { both((if (!t0 && y < it) optMust(x, (if (it % 3 == 0) ::dbl else null)) else y), adder(it), comp({ x }, (if (y > x) ::dbl else ::dbl))) }
    val a27 = h
    val m28 = M(y, x, ::lim)
    return comb(comb(curry(y)(a27)(x), comb(fold(4, m28.step(y), g17), (if (pr { p -> P(p.v, p.v) } > y) h else 29), 9), 5), h, 8)
}
fun w13(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = 9
    h = fold(2, x, ::add)
    val g11: (Int, Int) -> Int = { p12, p13 -> p12 }
    val f14: (Int) -> Int = { it }
    val g15: (Int, Int) -> Int = { p16, p17 -> comb(curry((if (comb(p16, p17, 5) % 3 == 0) pr { p -> mk(p17) } else p17))(fold(0, thunk({ p16 }), ::add))(comb(comb(-2, p16, 8), p16, 8)), opt(pr { p -> mk(comb(p16, p17, 5)) }, null), 8) }
    val m28 = M(comb(x, x, 6), f14((if (!t0 && x < x) comb(h, thunk({ y }), 3) else y)), f14)
    return comb(x, h, 2)
}
fun w14(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val a1 = y
    h = ap(runS(SF({ var u2 = a1; repeat(2) { u2 = comb(u2, it, 1) }; u2 }), curry(comb(x, a1, 3))(comb(x, y, 5))(comb(a1, x, 2))), { y })
    h = curry(x)(y)(9)
    h = comb(pr { p -> mk(pr { p -> mk((if (p.w > p.w) p.w else x)) }) }, ap2(first(5) { i -> x % 3 == 0 }, { p10 -> var u11 = -6; repeat(2) { u11 = comb(u11, it, 1) }; u11 }), 7)
    val f12: (Int) -> Int = { runS(SK(y), it) }
    val t13: () -> Int = { ap2(ap2(curry(x)(curry(y)(x)(-8))(both(a1, ::dbl, ::dbl)), comp(f12, f12)), adder(runS(SF(f12), comb(a1, x, 8)))) }
    val a14 = f12(y)
    return comb(a14, h, 1)
}
fun w15(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val t1: () -> Int = { comb(adder(y)(y), pr { p -> p.copy(w = both(runS(SK(p.w), p.w), adder(p.v), ::dbl)) }, 2) }
    val f2: (Int) -> Int = { p3 -> var u4 = x; repeat(2) { u4 = comb(u4, it, 1) }; u4 }
    val o5 = Op((if (curry(x)(y)(comb(thunk({ 11 }), runS(SF(::dbl), h), 6)) % 3 == 0) curry(y)(y) else f2), x)
    val g6: (Int, Int) -> Int = { p7, p8 -> fold(0, comb(runS(SF(f2), comb(p7, p7, 9)), 23, 5), { p11, p12 -> p11 }) }
    return comb(h, h, 6)
}
fun w16(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = optMust(thunk({ x }), (if (!t0 && x < x) { p40: Int -> val v41 = comb(comb(p40, x, 1), ap(x, ::dbl), 0); pr { p -> p.copy(w = y) } } else null))
    val o51 = Op({ y }, x)
    val f52: (Int) -> Int = ::dbl
    val f53 = o51.f
    val a54 = h
    val a55 = first(4) { i -> i > curry(comb(comb(a54, 0, 7), i, 3))(comb(thunk({ i }), fold(2, a54, { p56, p57 -> i }), 5))(comb(i, 30, 4)) }
    h = a54
    val o61 = Op({ a55 }, y)
    return comb((if (t0) f52(f53(pr { p -> p.copy(w = p.v) })) else runS(SK(both(curry(a54)(y)(x), f53, f52)), ap(a54) { x })), h, 8)
}
fun w17(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    repeat(3) { i1 -> h = comb(h, curry(10)(ap(h) { comb(thunk({ 4 }), (if (t0) it else it), 2) })(i1), 2) }
    val m2 = M(comb(x, y, 4), (if (!t0 && h < x) thunk({ y }) else y), ::dbl)
    h = x
    val a3 = adder(y)(1)
    val g4: (Int, Int) -> Int = { p5, p6 -> a3 }
    h = m2.step(ap2(a3, { val v7 = both(it, ::dbl, ::dbl); ap2(v7, ::dbl) }))
    h = opt(comb(y, -3, 0), (if (t0) { p15: Int -> val v16 = a3; runS(SK(p15), y) } else ::dbl))
    return comb(runS(SK(h), a3), h, 1)
}
fun w18(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val m1 = M(comb(ap2(ap2(curry(y)(23)(x), { p2 -> p2 }), adder(x)), h, 7), adder(x)(comb(pr { p -> p.copy(w = p.v) }, x, 8)), (if (curry(h)(curry(fold(2, y, { p6, p7 -> p7 }))(pr { p -> p.copy(w = x) })(thunk({ y })))(y) > y) comp({ p9: Int -> if (!t0 && x < p9) fold(1, x, ::add) else runS(SF(::dbl), x) }, curry(comb(h, -5, 6))(optMust(x, (if (x > 27) ::dbl else null)))) else comp(comp(adder(h), { p14: Int -> p14 }), (if (ap(h, ::dbl) > optMust(y, null)) (if (y > y) ::dbl else ::dbl) else { p15: Int -> var u16 = p15; repeat(2) { u16 = comb(u16, it, 1) }; u16 }))))
    val g17: (Int, Int) -> Int = { p18, p19 -> val v20 = ap(p18, { first(0) { i -> runS(SK(p18), i) > fold(4, i, ::add) } }); x }
    val a26 = fold(4, thunk({ 7 }), g17)
    val f38 = comp(adder(3), comp(comp({ it }, { a26 }), (if (both(h, ::dbl, ::dbl) > y) { p39: Int -> var u40 = p39; repeat(2) { u40 = comb(u40, it, 1) }; u40 } else (if (h > a26) ::dbl else ::dbl))))
    return comb(24, h, 9)
}
fun w19(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val t1: () -> Int = { pr { p -> p } }
    h = thunk(t1)
    h = y
    repeat(3) { i7 -> h = comb(h, comb(y, h, 7), 2) }
    val m8 = M(comb(curry(-1)(x)(curry(y)(x)(ap(h, ::dbl))), x, 1), fold(0, y, ::add), (if (pr { p -> p } > y) { p15: Int -> opt(x, (if (!t0 && p15 < y) { p16: Int -> val v17 = p16; p16 } else null)) } else { p19: Int -> comb(curry(p19)(23)(p19), y, 9) }))
    h = comb(comb(curry(-7)(y)(ap2(y, ::dbl)), curry(-3)(ap2(y, ::dbl))(m8.start), 2), curry(y)(y)(m8.start), 6)
    val g20: (Int, Int) -> Int = { p21, p22 -> comb(p21, optMust(optMust(optMust(p22, null), null), (if (p21 > pr { p -> p.copy(w = p.v) }) { p38: Int -> y } else { p39: Int -> if (!t0 && y < p22) p39 else y })), 4) }
    return comb(both((if (runS(SK(h), optMust(9, null)) % 3 == 0) 1 else y), adder(y), { fold(0, (if (!t0 && x < x) it else y), { p44, p45 -> var u46 = it; repeat(2) { u46 = comb(u46, it, 1) }; u46 }) }), h, 4)
}
fun w20(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    repeat(3) { i1 -> h = comb(h, thunk({ x }), 2) }
    h = y
    val t2: () -> Int = { comb((if (thunk({ comb(y, y, 5) }) > x) y else thunk({ (if (x > y) x else x) })), pr { p -> p.copy(w = (if (t0) p.w else p.w)) }, 7) }
    val m9 = M(curry(ap(thunk({ both(x, ::dbl, ::dbl) })) { p10 -> 1 })(both(first(0) { i -> !t0 && x < i }, comp((if (t0) ::dbl else ::dbl), (if (t0) ::dbl else ::dbl)), (if (!t0 && y < -4) (if (17 % 3 == 0) ::dbl else ::dbl) else { p16: Int -> 10 })))(h), 8, { ap((if (comb(it, 28, 8) % 3 == 0) it else it), { it }) })
    h = ap2(opt(runS(SK(h), comb(y, y, 9)), null), { p35 -> if (!t0 && 9 < x) ap(both(p35, ::dbl, ::dbl)) { thunk({ x }) } else ap2(comb(p35, y, 7), { p36 -> x }) })
    val m37 = M(x, curry(y)(both(fold(2, y, { p40, p41 -> ap(y, ::dbl) }), { p42 -> if (p42 % 3 == 0) (if (x > x) p42 else x) else curry(y)(p42)(y) }, adder(y)))(x), { comb((if (t0) ap2(y, ::dbl) else comb(it, it, 4)), y, 8) })
    val o48 = Op((if (comb(optMust(pr { p -> mk(p.v) }, null), 1, 6) % 3 == 0) adder(both(comb(y, h, 7), { p54: Int -> x }, adder(x))) else { p55: Int -> curry(x)(p55)(thunk({ p55 })) }), comb(ap2(pr { p -> p.copy(w = p.w) }, ::lim), curry(h)(x)(y), 9))
    return comb(pr { p -> p }, h, 9)
}
fun w21(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val g1: (Int, Int) -> Int = { p2, p3 -> ap(p2, adder(comb(opt(p2, null), p3, 3))) }
    val m4 = M(comb((if (!t0 && x < x) x else x), comb(comb(adder(x)(x), curry(19)(x)(x), 6), ap2(comb(-1, x, 7), { y }), 8), 6), x, { p12 -> ap(fold(2, comb(0, y, 1), { p13, p14 -> (if (!t0 && p13 < p12) -8 else p13) })) { val v17 = p12; runS(SF({ v17 }), comb(y, v17, 3)) } })
    val o18 = Op({ ap(y) { p19 -> val v20 = ap(fold(2, 10, { p21, p22 -> it }), { it }); comb(p19, (if (!t0 && y < y) p19 else x), 2) } }, first(2) { i -> t0 })
    val m30 = M(14, h, { p31 -> if (!t0 && p31 < y) comb(y, opt(comb(p31, x, 6), (if (y > -1) ::dbl else ::dbl)), 8) else comb(ap2(first(6) { i -> 19 > p31 }, { val v35 = it; it }), p31, 2) })
    val a36 = first(3) { i -> (if (t0) x else ap2(first(3) { i -> i > i }, (if (t0) ::dbl else ::dbl))) > i }
    m4.g = { y }
    val f50: (Int) -> Int = { p51 -> x }
    val f52: (Int) -> Int = (if (!t0 && y < x) (if (!t0 && h < h) ::lim else f50) else { p53: Int -> x })
    return comb(a36, h, 4)
}
fun w22(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val o1 = Op({ (if (comb(y, optMust(y, (if (it > it) ::dbl else null)), 2) > curry(it)(it)(it)) comb(ap(x, ::dbl), comb(x, y, 3), 0) else y) }, x)
    val f2: (Int) -> Int = { p3 -> y }
    h = y
    val f4 = comp(adder(adder(x)(runS(SF(f2), h))), (if (o1.k > ap2(x, { p5 -> y })) comp(f2, ::dbl) else f2))
    val m15 = M(first(3) { i -> i % 3 == 0 }, y, curry(o1.f(pr { p -> P(runS(SK(y), y), p.v) }))(y))
    repeat(3) { i21 -> h = comb(h, comb(comb(adder(h)(comb(h, 2, 8)), h, 6), fold(1, runS(SF(f2), y), { p30, p31 -> ap2((if (p30 > x) x else y), curry(p30)(y)) }), 2), 2) }
    val o32 = Op(f2, thunk({ opt(o1.k, null) }))
    return comb(comb(f4(y), y, 4), h, 3)
}
fun w23(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val o1 = Op({ ap(first(1) { i -> it > runS(SF(::dbl), 7) }, { it }) }, y)
    h = 30
    h = ap(y, { 23 })
    val o2 = Op((if (fold(3, y, ::add) > ap2(ap2(adder(x)(h), { x }), { comb(it, it, 7) })) ::dbl else comp(comp(o1.f, ::lim), { p18: Int -> pr { p -> mk(p18) } })), pr { p -> p })
    val o44 = Op({ p45 -> curry(curry(fold(1, p45, { p46, p47 -> 16 }))(p45)(comb(x, x, 1)))(comb(o1.k, comb(p45, y, 4), 1))(curry(x)(pr { p -> P(x, p.v) })(pr { p -> mk(p.v) })) }, runS(SK(optMust(comb(runS(SF(::dbl), x), ap(y, ::dbl), 2), ::dbl)), y))
    val t65: () -> Int = { first(2) { i -> !t0 && y < i } }
    val g66: (Int, Int) -> Int = { p67, p68 -> p68 }
    val o69 = Op({ o2.k }, ap2(o1.k, ::lim))
    return comb(y, h, 6)
}
fun w24(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val m1 = M(y, both(thunk({ adder(x)(comb(x, y, 2)) }), { p2 -> ap2(pr { p -> P(y, p.v) }, { val v3 = p2; p2 }) }, adder(curry(y)(y)(x))), { x })
    val m4 = M(pr { p -> mk(p.v) }, pr { p -> mk(comb(p.w, ap(p.v) { curry(x)(p.v)(y) }, 8)) }, (if (x > h) curry(x)(curry(ap(x, ::dbl))(y)(curry(y)(x)(25))) else ::dbl))
    val t29: () -> Int = { adder(y)(opt(comb(first(0) { i -> !t0 && x < y }, comb(x, y, 6), 0), null)) }
    h = opt(y, (if (comb(optMust(x, null), comb(x, y, 2), 3) % 3 == 0) comp(adder(x), comp(::dbl, ::dbl)) else adder(curry(x)(y)(y))))
    h = y
    return comb(y, h, 3)
}
fun w25(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val m1 = M(thunk({ adder(8)(adder(y)(ap2(x, ::dbl))) }), comb(y, adder(y)(y), 2), (if (x > ap2(fold(1, fold(4, x, ::add), { p7, p8 -> val v9 = fold(4, p7, { p13, p14 -> p8 }); curry(-1)(p7)(v9) }), (if (-6 > y) (if (!t0 && -4 < x) ::dbl else ::dbl) else curry(x)(y)))) (if (t0) { p24: Int -> var u25 = p24; repeat(2) { u25 = comb(u25, it, 1) }; u25 } else { p26: Int -> optMust(p26, ::dbl) }) else { p27: Int -> comb((if (!t0 && p27 < y) 5 else y), ap2(x, ::dbl), 9) }))
    val m28 = M(thunk({ first(4) { i -> t0 } }), curry(pr { p -> P(first(5) { i -> p.w % 3 == 0 }, p.v) })(comb(pr { p -> P(first(4) { i -> t0 }, p.v) }, comb(comb(y, x, 6), y, 2), 9))(h), { curry(runS(SK(x), ap2(y, ::dbl)))(pr { p -> p.copy(w = fold(2, y, { p35, p36 -> it })) })((if (t0) comb(x, x, 3) else thunk({ y }))) })
    h = y
    val g40: (Int, Int) -> Int = { p41, p42 -> x }
    repeat(3) { i43 -> h = comb(h, i43, 2) }
    val f44 = comp({ thunk({ adder(it)(it) }) }, (if (t0) { p50: Int -> first(1) { i -> t0 } } else comp(::lim, { p51: Int -> if (y > x) p51 else p51 })))
    val t52: () -> Int = { x }
    val f53 = comp(adder(comb(curry(x)(y)(y), m28.start, 2)), { p54 -> val v55 = curry(x)(ap(p54, ::dbl))(both(p54, ::dbl, f44)); pr { p -> mk(comb(x, p.w, 0)) } })
    return comb(comb(x, curry(comb(fold(4, h, g40), x, 4))(y)(y), 2), h, 0)
}
fun w26(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val o1 = Op({ p2 -> val v3 = comb(p2, first(5) { i -> comb(p2, x, 0) > opt(i, null) }, 4); runS(SF((if (p2 > first(3) { i -> i % 3 == 0 }) { p4: Int -> 3 } else { p5: Int -> y })), thunk({ p2 })) }, pr { p -> p })
    repeat(3) { i16 -> h = comb(h, (if (!t0 && y < i16) i16 else y), 2) }
    h = o1.k
    repeat(3) { i20 -> h = comb(h, h, 2) }
    val t21: () -> Int = { y }
    return comb(y, h, 2)
}
fun w27(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val m1 = M(comb(runS(SF(adder(h)), thunk({ (if (x % 3 == 0) x else -9) })), ap2(curry(9)(ap(x) { x })(comb(x, x, 4)), { p2 -> if (x % 3 == 0) fold(2, y, ::add) else x }), 3), curry(y)(y)(h), (if (h % 3 == 0) { p12: Int -> val v13 = p12; runS(SF(comp(::dbl, ::dbl)), comb(y, v13, 5)) } else curry(-4)(curry(x)(h)((if (x % 3 == 0) h else h)))))
    val m14 = M(h, (if (comb(runS(SK(x), x), ap(curry(x)(y)(y)) { var u15 = x; repeat(2) { u15 = comb(u15, it, 1) }; u15 }, 4) > m1.look(5)) (if (x % 3 == 0) h else comb(both(x, ::dbl, ::dbl), 7, 6)) else comb(x, pr { p -> p.copy(w = y) }, 8)), { var u18 = it; repeat(2) { u18 = comb(u18, it, 1) }; u18 })
    val g19: (Int, Int) -> Int = { p20, p21 -> comb(comb(runS(SK(pr { p -> P(p21, p.v) }), ap(y) { p24 -> y }), p20, 4), x, 3) }
    val f25: (Int) -> Int = { p26 -> 19 }
    val f27 = f25
    h = first(1) { i -> y % 3 == 0 }
    val o28 = Op({ it }, curry(fold(4, pr { p -> p }, g19))(first(6) { i -> x > optMust(i, null) })(f27(pr { p -> mk(thunk({ -5 })) })))
    return comb(both(first(5) { i -> t0 }, comp(f25, o28.f), comp(comp(f27, ::lim), o28.f)), h, 4)
}
fun w28(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val f1: (Int) -> Int = ::dbl
    val m2 = M(x, y, comp((if (!t0 && y < x) adder(19) else (if (!t0 && y < h) f1 else f1)), comp(f1, f1)))
    val m7 = M(x, comb(ap2(x, { p8 -> val v9 = p8; f1(p8) }), x, 0), { val v10 = curry(y)(x)(comb(thunk({ x }), comb(y, it, 0), 1)); opt((if (t0) fold(4, it, { p15, p16 -> x }) else comb(it, it, 4)), comp(f1, { val v17 = 15; y })) })
    return comb(ap(3) { comb(it, m7.id, 4) }, h, 4)
}
fun w29(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val g1: (Int, Int) -> Int = { p2, p3 -> y }
    h = comb(ap2(thunk({ -7 }), curry(y)(first(2) { i -> t0 })), y, 3)
    val g4: (Int, Int) -> Int = { p5, p6 -> var u7 = y; repeat(2) { u7 = comb(u7, it, 1) }; u7 }
    val m8 = M(comb(h, h, 6), first(6) { i -> both(x, adder(comb(x, x, 1)), { ap2(i, ::dbl) }) % 3 == 0 }, { p14 -> both(x, { fold(1, y, g1) }, { p21 -> x }) })
    val g22: (Int, Int) -> Int = { p23, p24 -> val v25 = p24; fold(0, y, g1) }
    return comb(thunk(m8.idf()), h, 6)
}
fun w30(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val o1 = Op({ p2 -> curry(0)(p2)(optMust(ap(x) { p5 -> p2 }, (if (!t0 && p2 < x) comp(::dbl, ::dbl) else null))) }, optMust(26, (if (comb(h, x, 7) % 3 == 0) { p18: Int -> p18 } else null)))
    val m19 = M(x, o1.f((if (t0) ap(comb(y, y, 1)) { y } else first(5) { i -> t0 })), { it })
    val f26: (Int) -> Int = { p27 -> val v28 = curry(x)(x)(curry(y)(x)(comb(p27, x, 5))); thunk({ ap2(14, comp(::dbl, ::dbl)) }) }
    val m29 = M(comb(y, thunk({ runS(SF(f26), runS(SF(f26), x)) }), 1), (if (-6 % 3 == 0) m19.look(25) else h), curry(pr { p -> p.copy(w = runS(SK(y), pr { p -> p.copy(w = p.w) })) })(both(both(x, comp(::dbl, f26), o1.f), comp(::lim, (if (x > y) ::dbl else ::dbl)), comp(f26, ::dbl))))
    val a31 = y
    m19.g = { pr { p -> p } }
    h = x
    val a56 = optMust(12, null)
    return comb(comb(pr { p -> P(curry(curry(p.w)(y)(p.v))(first(5) { i -> a56 % 3 == 0 })(a56), p.v) }, both(y, { it }, ::lim), 4), h, 3)
}
fun w31(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val o1 = Op(comp({ var u2 = y; repeat(2) { u2 = comb(u2, it, 1) }; u2 }, comp(curry(comb(y, h, 5))(y), { val v3 = thunk({ x }); it })), curry(thunk({ y }))(pr { p -> mk(p.w) })(curry(y)(y)(both(h, (if (y % 3 == 0) ::dbl else ::dbl), adder(y)))))
    h = x
    val m4 = M(x, x, { p5 -> val v6 = comb(thunk({ (if (!t0 && p5 < p5) x else p5) }), p5, 2); pr { p -> p.copy(w = runS(SK(curry(p.w)(p.v)(p.v)), ap(x, ::dbl))) } })
    repeat(3) { i13 -> h = comb(h, (if (t0) m4.g() else x), 2) }
    val a28 = x
    val g29: (Int, Int) -> Int = { p30, p31 -> var u32 = y; repeat(2) { u32 = comb(u32, it, 1) }; u32 }
    repeat(3) { i33 -> h = comb(h, comb(comb(ap(h, { y }), ap2(thunk(m4.idf()), { p34 -> val v35 = 20; 1 }), 8), 27, 4), 2) }
    val f36 = comp({ val v37 = curry(x)(a28)(optMust(it, ::dbl)); it }, comp((if (h > ap(y, ::dbl)) { p38: Int -> x } else comp(::dbl, ::dbl)), { p39 -> p39 }))
    return comb(a28, h, 2)
}
fun w32(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val m1 = M(y, y, { val v2 = x; both(comb(y, v2, 8), { x }, ::dbl) })
    val m3 = M(m1.start, adder(-8)(first(2) { i -> runS(SF({ p6 -> var u7 = p6; repeat(2) { u7 = comb(u7, it, 1) }; u7 }), i) % 3 == 0 }), { p8 -> x })
    h = h
    return comb(ap(adder(x)(both(comb(12, y, 0), comp(::dbl, ::dbl), { var u9 = it; repeat(2) { u9 = comb(u9, it, 1) }; u9 }))) { pr { p -> p } }, h, 8)
}
fun w33(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val g1: (Int, Int) -> Int = { p2, p3 -> p2 }
    repeat(3) { i4 -> h = comb(h, adder(i4)(ap(curry(y)(-1)(runS(SF(::dbl), i4))) { p5 -> ap(x) { runS(SF(::dbl), it) } }), 2) }
    h = h
    val m6 = M(y, y, (if (adder(y)((if (y % 3 == 0) fold(0, h, ::add) else comb(0, x, 8))) % 3 == 0) { p18: Int -> val v19 = both(x, (if (p18 % 3 == 0) ::dbl else ::dbl), (if (x > y) ::dbl else ::dbl)); runS(SF(curry(y)(p18)), runS(SK(1), p18)) } else { p20: Int -> first(2) { i -> !t0 && x < p20 } }))
    h = x
    return comb(y, h, 7)
}
fun w34(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val a1 = y
    val o2 = Op(curry(a1)(fold(2, (if (ap2(x, ::dbl) % 3 == 0) curry(x)(x)(y) else a1), ::add)), a1)
    val a10 = optMust(both(15, comp(comp(::dbl, ::dbl), { a1 }), curry(curry(h)(y)(a1))(a1)), null)
    val m24 = M(comb(comb((if (x % 3 == 0) optMust(x, (if (!t0 && a1 < 7) ::dbl else null)) else runS(SF(::dbl), x)), optMust(y, { val v25 = x; it }), 6), first(5) { i -> y % 3 == 0 }, 8), y, { p27 -> optMust(comb(x, comb(p27, a10, 0), 5), null) })
    return comb(pr { p -> p.copy(w = adder(a10)(thunk({ p.v }))) }, h, 7)
}
fun w35(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val f1: (Int) -> Int = { p2 -> var u3 = y; repeat(2) { u3 = comb(u3, it, 1) }; u3 }
    val o4 = Op(f1, h)
    val m5 = M(x, curry(y)(comb(comb(comb(20, x, 9), f1(x), 7), f1(comb(x, -2, 1)), 5))(comb(y, x, 9)), comp(f1, f1))
    var q6: (Int) -> Int = ::lim
    if (t0) q6 = (if (runS(SF((if (x > x) f1 else f1)), first(6) { i -> y > opt(y, (if (25 % 3 == 0) f1 else null)) }) > thunk({ thunk({ curry(y)(y)(x) }) })) (if (comb(ap(y, f1), h, 0) > comb(both(x, f1, ::dbl), y, 0)) f1 else { p30: Int -> o4.f(p30) }) else o4.f)
    h = comb(h, q6(fold(1, y, ::add)), 6)
    val f35 = f1
    val t36: () -> Int = { ap(y, f35) }
    return comb(m5.step(first(3) { i -> !t0 && x < y }), h, 3)
}
fun w36(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = x
    h = y
    val o1 = Op(comp(curry(thunk({ curry(x)(y)(y) }))(27), adder(ap2(comb(12, x, 0), { it }))), x)
    val f2: (Int) -> Int = { val v3 = first(2) { i -> first(3) { i -> !t0 && i < i } % 3 == 0 }; ap(both(fold(3, it, { p6, p7 -> x }), comp(::dbl, ::dbl), adder(it))) { comb(v3, 7, 6) } }
    val o11 = Op(f2, x)
    val o12 = Op(::dbl, optMust(runS(SF(comp({ p15 -> val v16 = y; x }, f2)), runS(SF((if (!t0 && 13 < h) ::dbl else ::dbl)), comb(h, h, 7))), null))
    return comb(comb(comb(thunk({ ap2(x, ::dbl) }), pr { p -> p }, 9), both(thunk({ x }), { comb(x, it, 4) }, adder(both(y, f2, ::dbl))), 1), h, 0)
}
fun w37(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val a1 = runS(SF((if (!t0 && y < h) { p2: Int -> p2 } else { p3: Int -> x })), x)
    val f8: (Int) -> Int = { p9 -> val v10 = x; p9 }
    h = x
    var q11: (Int) -> Int = { ap2(optMust(both(x, f8, ::dbl), null), f8) }
    if (t0) q11 = f8
    h = comb(h, q11(h), 6)
    return comb(optMust(opt(ap(x, f8), null), null), h, 5)
}
fun w38(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val m1 = M(y, -3, ::lim)
    h = (if (x > y) x else x)
    val m11 = M(h, m1.swap({ p15 -> first(4) { i -> !t0 && x < x } }), adder(fold(0, pr { p -> p }, ::add)))
    m1.f = ::dbl
    return comb(optMust(y, null), h, 4)
}
fun w39(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = comb(y, h, 6)
    val g1: (Int, Int) -> Int = { p2, p3 -> fold(4, first(4) { i -> t0 }, ::add) }
    val m15 = M(comb(opt(both(runS(SF(::dbl), 10), adder(x), { p16 -> if (t0) x else p16 }), { p17 -> if (t0) comb(p17, p17, 1) else p17 }), x, 0), (if (t0) runS(SF({ fold(0, y, { p33, p34 -> x }) }), 22) else 1), comp({ p37 -> optMust(p37, null) }, curry(opt(x, { p43 -> if (!t0 && y < p43) x else p43 }))((if (comb(y, y, 1) > 20) both(x, ::dbl, ::dbl) else thunk({ x })))))
    return comb(y, h, 0)
}
fun w40(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val g1: (Int, Int) -> Int = { p2, p3 -> val v4 = p3; opt(runS(SF((if (comb(p3, x, 3) % 3 == 0) (if (t0) ::dbl else ::dbl) else (if (p2 > p3) ::dbl else ::dbl))), pr { p -> p.copy(w = y) }), (if (t0) { p16: Int -> val v17 = p16; x } else null)) }
    h = fold(1, x, { p39, p40 -> optMust(optMust(19, (if (!t0 && p40 < p40) { p42: Int -> var u43 = p40; repeat(2) { u43 = comb(u43, it, 1) }; u43 } else null)), (if (!t0 && p40 < p40) { p44: Int -> if (pr { p -> p } > opt(p40, null)) (if (t0) p44 else p40) else thunk({ x }) } else null)) })
    val f48: (Int) -> Int = { p49 -> both(x, adder(p49), { p50 -> curry(p50)(x)(p50) }) }
    val a51 = runS(SF({ val v52 = it; f48(y) }), x)
    var q53: (Int) -> Int = f48
    if (a51 % 3 == 0) q53 = f48
    h = comb(h, q53(25), 6)
    val m76 = M(runS(SF(adder(h)), first(1) { i -> -5 % 3 == 0 }), x, f48)
    return comb(m76.f(x), h, 1)
}
fun w41(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val a1 = h
    h = a1
    repeat(3) { i2 -> h = comb(h, pr { p -> p.copy(w = curry(a1)(i2)(y)) }, 2) }
    h = a1
    h = fold(2, thunk({ first(1) { i -> comb(i, y, 8) > thunk({ i }) } }), ::add)
    val a21 = 6
    val a22 = x
    return comb(a22, h, 5)
}
fun w42(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = curry(curry(h)(fold(2, fold(4, y, ::add), { p9, p10 -> val v11 = first(6) { i -> i > p10 }; both(p10, ::dbl, ::dbl) }))(h))(ap(y, { p12 -> p12 }))(fold(4, comb(ap2(y, ::dbl), runS(SF(::dbl), y), 7), { p15, p16 -> var u17 = p16; repeat(2) { u17 = comb(u17, it, 1) }; u17 }))
    val m18 = M(curry(y)(x)(h), first(5) { i -> t0 }, comp({ both(comb(it, x, 0), { var u19 = x; repeat(2) { u19 = comb(u19, it, 1) }; u19 }, { it }) }, ::dbl))
    val o20 = Op((if (t0) (if (t0) (if (!t0 && x < x) ::dbl else { p28: Int -> p28 }) else (if (t0) (if (t0) ::dbl else ::dbl) else (if (!t0 && -9 < h) ::dbl else ::dbl))) else { p30: Int -> both(runS(SK(p30), p30), { p31: Int -> val v32 = x; x }, (if (p30 > x) ::dbl else ::dbl)) }), (if (thunk({ (if (y % 3 == 0) -7 else x) }) % 3 == 0) ap(comb(first(0) { i -> !t0 && 10 < x }, m18.g(), 6), ::dbl) else both(adder(h)(thunk({ x })), (if (opt(16, ::dbl) % 3 == 0) { p37: Int -> if (t0) y else p37 } else adder(x)), { p38 -> if (comb(x, x, 4) % 3 == 0) y else y })))
    return comb(comb(h, optMust(comb(16, pr { p -> P(y, p.v) }, 2), (if (7 > comb(comb(x, y, 5), (if (t0) x else x), 7)) adder(comb(x, -5, 9)) else null)), 2), h, 7)
}
fun w43(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val m1 = M(ap(pr { p -> p }) { it }, opt(y, (if (y > x) (if (ap2((if (x % 3 == 0) h else -5), { p7: Int -> p7 }) % 3 == 0) { p8: Int -> var u9 = x; repeat(2) { u9 = comb(u9, it, 1) }; u9 } else { p10: Int -> comb(2, p10, 1) }) else null)), { p34 -> var u35 = y; repeat(2) { u35 = comb(u35, it, 1) }; u35 })
    repeat(3) { i36 -> h = comb(h, curry(ap(runS(SK(y), fold(2, x, { p39, p40 -> p40 })), ::dbl))(ap2(comb(h, x, 3), comp(comp(::dbl, ::dbl), { p41 -> if (p41 > x) y else p41 })))(ap2(curry(x)(i36)(thunk({ y })), (if (ap(5, ::dbl) > runS(SK(12), x)) ::dbl else { p42: Int -> -9 }))), 2) }
    m1.n = optMust(ap2(adder(x)(30), (if (t0) (if (t0) ::dbl else ::dbl) else { p70: Int -> val v71 = p70; v71 })), (if (t0) (if (!t0 && y < y) { p74: Int -> optMust(p74, ::dbl) } else ::dbl) else null))
    return comb(h, h, 4)
}
fun w44(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val f1: (Int) -> Int = ::lim
    repeat(3) { i2 -> h = comb(h, both(h, { val v3 = opt(2, (if (it > thunk({ x })) f1 else null)); i2 }, (if (t0) { p4: Int -> (if (!t0 && 28 < i2) p4 else p4) } else adder(ap2(y, ::dbl)))), 2) }
    val t5: () -> Int = { comb(comb(ap(comb(y, x, 3), (if (!t0 && x < y) ::dbl else ::dbl)), ap2(runS(SF(::dbl), y), f1), 0), 27, 5) }
    val o6 = Op(adder(x), y)
    return comb(fold(1, comb(opt(curry(h)(h)(y), (if (ap2(27, ::dbl) > fold(1, y, { p10, p11 -> val v12 = p11; p11 })) comp(::dbl, ::dbl) else null)), y, 0), { p23, p24 -> comb(comb(optMust(p23, null), comb(p23, x, 2), 7), adder(x)(first(6) { i -> i > i }), 5) }), h, 0)
}
fun w45(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val m1 = M(curry(x)(both(first(3) { i -> !t0 && i < 2 }, { p2 -> x }, { opt(y, (if (y % 3 == 0) ::dbl else null)) }))(x), both(optMust(fold(1, adder(h)(x), { p13, p14 -> thunk({ p13 }) }), { comb(it, x, 5) }), { y }, { p19 -> x }), { p20 -> curry(ap2(y, (if (t0) ::dbl else ::dbl)))(runS(SK(comb(p20, p20, 6)), p20))(curry(p20)(p20)(runS(SF(::dbl), x))) })
    val f21 = adder(curry(runS(SK(curry(-8)(y)(x)), comb(5, y, 6)))((if (t0) curry(y)(y)(y) else h))(y))
    h = pr { p -> p.copy(w = x) }
    m1.f = curry(opt(opt(9, (if (x % 3 == 0) ::dbl else f21)), (if (t0) f21 else null)))(ap(curry(x)(thunk({ x }))(comb(y, y, 1)), { p35 -> if (!t0 && y < x) p35 else thunk({ y }) }))
    return comb(f21(fold(1, f21((if (!t0 && -4 < h) y else y)), { p41, p42 -> p42 })), h, 6)
}
fun w46(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    repeat(3) { i1 -> h = comb(h, ap(x) { p2 -> var u3 = x; repeat(2) { u3 = comb(u3, it, 1) }; u3 }, 2) }
    val f4: (Int) -> Int = { (if (!t0 && it < x) ap(-2, ::dbl) else x) }
    var q10: (Int) -> Int = { thunk({ curry(opt(x, (if (t0) f4 else null)))(thunk({ it }))(opt(y, null)) }) }
    if (t0) q10 = (if (!t0 && y < y) curry(opt((if (!t0 && x < x) h else x), adder(6)))(curry(f4(h))(fold(1, -1, { p29: Int, p30: Int -> p29 }))(comb(y, y, 2))) else { p33: Int -> val v34 = p33; thunk({ adder(x)(y) }) })
    h = comb(h, q10(ap2(ap2(both(comb(y, x, 1), adder(x), (if (y % 3 == 0) f4 else f4)), f4), { curry(opt(it, (if (x % 3 == 0) ::dbl else null)))(14)(pr { p -> mk(p.w) }) })), 6)
    var q35: (Int) -> Int = curry(comb(ap2(pr { p -> P(y, p.v) }, f4), f4(comb(y, x, 2)), 5))(first(3) { i -> t0 })
    if (t0) q35 = f4
    h = comb(h, q35(ap(h, comp((if (x % 3 == 0) (if (x % 3 == 0) ::dbl else ::dbl) else f4), ::dbl))), 6)
    val m38 = M(x, x, { val v39 = (if (runS(SF(f4), it) > it) comb(x, both(y, f4, ::dbl), 8) else comb(9, it, 8)); 2 })
    m38.f = curry(x)(f4(opt(y, (if (first(6) { i -> x > x } > h) { p45: Int -> p45 } else null))))
    val f47 = adder(first(0) { i -> i > curry(fold(1, i, { p48, p49 -> p48 }))(y)(i) })
    m38.g = { optMust(ap(ap2(x, adder(y))) { val v61 = runS(SK(pr { p -> mk(x) }), both(x, ::dbl, f4)); v61 }, null) }
    return comb(m38.look(x), h, 2)
}
fun w47(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val o1 = Op(curry(fold(0, comb(x, fold(2, x, { p2, p3 -> p2 }), 9), { p9, p10 -> val v11 = p9; thunk({ comb(p9, p10, 7) }) }))(22), both(y, { val v12 = ap2(both(it, ::dbl, ::dbl), { p13 -> val v14 = p13; y }); runS(SF({ p15 -> val v16 = y; 12 }), ap(v12) { it }) }, { curry(pr { p -> P(p.w, p.v) })(it)((if (!t0 && it < y) x else y)) }))
    val f17: (Int) -> Int = { first(5) { i -> pr { p -> p } > it } }
    var q18: (Int) -> Int = o1.f
    if (!t0 && h < h) q18 = comp(f17, ::dbl)
    h = comb(h, q18(first(2) { i -> t0 }), 6)
    h = y
    val f40 = f17
    val a41 = 21
    val t42: () -> Int = { o1.k }
    return comb(ap2(13, comp(o1.f, f17)), h, 7)
}
fun w48(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val m1 = M(pr { p -> p.copy(w = comb(pr { p -> p }, p.v, 5)) }, comb(thunk({ x }), h, 7), { val v2 = it; y })
    m1.g = { 16 }
    val m3 = M(ap2(y, { p4 -> comb(comb(y, -2, 3), comb(22, x, 1), 0) }), opt(comb(x, curry(y)(h)(y), 8), null), adder(ap(x, ::dbl)))
    val a37 = optMust(runS(SK(ap2(comb(y, x, 5), curry(y)(h))), ap(3) { comb(it, m1.id, 4) }), { both(y, curry(it)(x), { p44 -> if (t0) it else y }) })
    m1.g = { curry(a37)(y)(ap2(pr { p -> p }, adder(y))) }
    val f78 = adder(pr { p -> p.copy(w = thunk({ both(a37, ::dbl, ::dbl) })) })
    return comb(30, h, 0)
}
fun w49(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val f1: (Int) -> Int = (if (x % 3 == 0) { p14: Int -> x } else { p15: Int -> var u16 = y; repeat(2) { u16 = comb(u16, it, 1) }; u16 })
    val a17 = runS(SF(f1), f1(comb((if (x > y) x else h), x, 8)))
    h = a17
    val m18 = M(both(y, comp(curry(a17)(x), { p19 -> pr { p -> P(p19, p.v) } }), f1), ap(ap2(ap(thunk({ a17 }), comp(::dbl, ::dbl)), (if (t0) { p20: Int -> a17 } else adder(a17))), (if (t0) { p26: Int -> val v27 = p26; first(6) { i -> t0 } } else f1)), f1)
    val f28: (Int) -> Int = { p29 -> val v30 = -5; ap(p29, f1) }
    repeat(3) { i31 -> h = comb(h, comb(m18.swap(adder(ap(i31) { p32 -> p32 })), a17, 2), 2) }
    repeat(3) { i33 -> h = comb(h, comb(both(ap(comb(x, y, 1)) { p34 -> val v35 = first(2) { i -> p34 > i33 }; f1(a17) }, ::dbl, f1), first(0) { i -> ap(ap(y) { p36 -> y }) { first(2) { i -> 8 % 3 == 0 } } > i33 }, 4), 2) }
    val a37 = comb(comb(ap(ap2(y, ::dbl), (if (x > y) ::dbl else ::dbl)), opt(19, null), 5), f28(ap2(pr { p -> mk(y) }, { p44 -> if (p44 > y) x else 17 })), 0)
    return comb(y, h, 2)
}
fun w50(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    repeat(3) { i1 -> h = comb(h, curry(comb(pr { p -> p.copy(w = first(0) { i -> i % 3 == 0 }) }, h, 6))(x)(curry(curry(x)(21)(x))(runS(SF({ p2 -> 11 }), y))(comb(opt(h, ::dbl), h, 2))), 2) }
    val a3 = y
    val a4 = 0
    h = y
    val o5 = Op({ p6 -> var u7 = a3; repeat(2) { u7 = comb(u7, it, 1) }; u7 }, adder(a3)(a3))
    val g8: (Int, Int) -> Int = { p9, p10 -> adder(a3)(a3) }
    h = first(3) { i -> !t0 && a3 < i }
    h = y
    return comb(runS(SK(comb(a4, o5.f(opt(a4, (if (!t0 && -5 < y) ::dbl else null))), 1)), a3), h, 1)
}
fun w51(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val t1: () -> Int = { first(0) { i -> !t0 && 10 < i } }
    val o7 = Op({ it }, comb(comb(h, h, 0), y, 4))
    val f8 = adder(x)
    return comb(ap(x) { curry((if (t0) ap2(it, f8) else ap(x, ::dbl)))(o7.k)(comb(curry(y)(x)(y), x, 5)) }, h, 3)
}
fun w52(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = comb(comb(comb(2, opt(x, null), 9), runS(SF({ y }), both(30, ::dbl, ::dbl)), 7), 8, 9)
    val m1 = M(x, thunk({ runS(SK(comb(comb(y, y, 8), y, 4)), x) }), (if (t0) { p7: Int -> -3 } else { p8: Int -> comb(p8, both(p8, ::dbl, ::dbl), 8) }))
    val f9: (Int) -> Int = ::dbl
    return comb(first(5) { i -> !t0 && 20 < i }, h, 1)
}
fun w53(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val m1 = M(x, 5, curry(comb(curry(pr { p -> p.copy(w = y) })(optMust(27, (if (t0) ::dbl else null)))(both(-3, ::dbl, ::dbl)), thunk({ y }), 6))(y))
    val o2 = Op(comp((if (!t0 && h < h) (if (optMust(y, (if (-9 % 3 == 0) ::dbl else null)) > runS(SK(8), y)) adder(x) else { p8: Int -> var u9 = p8; repeat(2) { u9 = comb(u9, it, 1) }; u9 }) else { p10: Int -> var u11 = p10; repeat(2) { u11 = comb(u11, it, 1) }; u11 }), comp(::lim, { var u12 = x; repeat(2) { u12 = comb(u12, it, 1) }; u12 })), thunk({ y }))
    val t13: () -> Int = { -5 }
    val m14 = M(comb(ap2(curry(14)((if (!t0 && x < x) y else h))((if (h % 3 == 0) 25 else y)), { both(it, ::dbl, ::dbl) }), pr { p -> mk(optMust(opt(p.w, ::dbl), adder(p.w))) }, 4), thunk(m1.idf()), ::dbl)
    return comb(comb(first(4) { i -> t0 }, curry(curry(fold(1, y, { p19, p20 -> p20 }))(fold(1, x, { p23, p24 -> val v25 = p24; p24 }))(ap(0) { var u28 = it; repeat(2) { u28 = comb(u28, it, 1) }; u28 }))(both(comb(x, x, 5), adder(x), { p29 -> p29 }))((if (!t0 && h < x) -1 else comb(h, x, 4))), 1), h, 6)
}
fun w54(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = runS(SF({ p1 -> if (!t0 && 29 < p1) comb(comb(p1, y, 6), p1, 3) else y }), thunk({ y }))
    val a2 = curry(ap(opt(y, { y })) { it })(opt(optMust(runS(SF(::dbl), x), null), (if (curry(y)(thunk({ y }))(comb(y, y, 0)) > first(3) { i -> t0 }) { p10: Int -> var u11 = p10; repeat(2) { u11 = comb(u11, it, 1) }; u11 } else null)))(fold(1, h, { p16, p17 -> ap(first(6) { i -> p17 % 3 == 0 }) { p18 -> optMust(y, null) } }))
    val m24 = M(curry(a2)(y)(y), ap(x) { p25 -> val v26 = y; comb(p25, y, 1) }, curry(x)(curry(curry(x)(comb(x, a2, 3))(thunk({ y })))(ap(fold(0, y, { p30, p31 -> p31 })) { ap(a2) { p32 -> a2 } })(fold(1, 18, { p35, p36 -> val v37 = a2; runS(SK(p36), p35) }))))
    h = m24.start
    h = x
    val g40: (Int, Int) -> Int = { p41, p42 -> val v43 = p41; adder(p42)(p42) }
    return comb(adder(h)(both(opt(a2, null), comp({ p45 -> var u46 = -5; repeat(2) { u46 = comb(u46, it, 1) }; u46 }, { p47 -> val v48 = y; v48 }), ::lim)), h, 2)
}
fun w55(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    repeat(3) { i1 -> h = comb(h, opt(both(x, { adder(it)(it) }, { it }), (if (ap(adder(i1)(y)) { p7 -> var u8 = p7; repeat(2) { u8 = comb(u8, it, 1) }; u8 } % 3 == 0) { p9: Int -> both(first(4) { i -> p9 % 3 == 0 }, { p10: Int -> val v11 = p9; p10 }, adder(9)) } else null)), 2) }
    val f26 = comp(adder(y), { val v27 = it; ap2(both(x, ::dbl, ::dbl), adder(it)) })
    h = pr { p -> mk(p.w) }
    h = comb((if (t0) x else x), curry(comb(comb(14, h, 7), (if (!t0 && 18 < y) h else x), 1))(comb(h, 23, 0))(y), 1)
    val g57: (Int, Int) -> Int = { p58, p59 -> comb(thunk({ curry(first(0) { i -> p58 % 3 == 0 })(f26(p59))(p58) }), fold(2, fold(0, pr { p -> mk(p.w) }, { p60, p61 -> opt(1, (if (p61 % 3 == 0) ::dbl else null)) }), { p66, p67 -> optMust(p58, (if ((if (!t0 && p59 < p66) p66 else p58) % 3 == 0) f26 else null)) }), 6) }
    h = first(3) { i -> first(3) { i -> !t0 && x < i } > adder(21)(i) }
    val m74 = M(25, runS(SF(comp({ p75 -> val v76 = optMust(p75, f26); comb(v76, p75, 0) }, f26)), f26(ap2(thunk({ 18 }), { p77 -> 4 }))), ::dbl)
    m74.n = comb(optMust(pr { p -> p }, (if (ap2(y, ::dbl) > f26(2)) f26 else f26)), comb(f26(ap(x) { 2 }), (if (opt(x, ::dbl) % 3 == 0) optMust(h, f26) else first(4) { i -> t0 }), 8), 2)
    return comb(curry(thunk({ y }))(h)(thunk({ x })), h, 8)
}
fun w56(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val t1: () -> Int = { x }
    val g2: (Int, Int) -> Int = { p3, p4 -> thunk(t1) }
    h = curry(x)(y)(y)
    val t5: () -> Int = { comb(runS(SK(comb(y, ap2(3, ::dbl), 1)), ap(pr { p -> P(y, p.v) }, { var u6 = it; repeat(2) { u6 = comb(u6, it, 1) }; u6 })), 30, 5) }
    repeat(3) { i7 -> h = comb(h, first(6) { i -> !t0 && i < x }, 2) }
    val f12: (Int) -> Int = { pr { p -> mk(comb(p.w, first(0) { i -> 6 % 3 == 0 }, 4)) } }
    return comb(pr { p -> mk(y) }, h, 2)
}
fun w57(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = first(0) { i -> x % 3 == 0 }
    val t1: () -> Int = { ap2(fold(1, x, { p2, p3 -> var u4 = p3; repeat(2) { u4 = comb(u4, it, 1) }; u4 }), comp(comp({ y }, { p8 -> p8 }), (if (t0) adder(29) else (if (x % 3 == 0) ::dbl else ::dbl)))) }
    val g11: (Int, Int) -> Int = { p12, p13 -> curry(first(4) { i -> comb(ap2(p12, ::dbl), pr { p -> p }, 8) > comb(p13, x, 3) })(opt(ap(thunk({ p13 })) { p15 -> fold(1, y, { p18, p19 -> var u20 = p13; repeat(2) { u20 = comb(u20, it, 1) }; u20 }) }, (if (t0) { p35: Int -> p35 } else null)))(curry(p13)((if (runS(SF(::dbl), y) > comb(p12, p13, 6)) (if (t0) p13 else p13) else runS(SF(::dbl), p13)))(p12)) }
    val f43: (Int) -> Int = ::dbl
    val m44 = M(both(first(2) { i -> t0 }, comp(f43, f43), (if ((if (t0) optMust(h, null) else ap(x, ::dbl)) > pr { p -> mk(8) }) f43 else f43)), 26, ::lim)
    val f50: (Int) -> Int = { p51 -> pr { p -> P(fold(3, pr { p -> p }, { p54, p55 -> val v56 = p.w; opt(p.w, (if (p.w % 3 == 0) ::dbl else null)) }), p.v) } }
    repeat(3) { i57 -> h = comb(h, comb(x, curry((if (f43(i57) > first(6) { i -> i > i }) thunk({ y }) else (if (t0) i57 else h)))(y)(m44.look(y)), 3), 2) }
    return comb(h, h, 8)
}
fun w58(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = (if (ap(thunk({ x })) { p1 -> (if (p1 % 3 == 0) thunk({ y }) else p1) } > optMust(comb(optMust(y, null), fold(4, x, ::add), 9), { p30 -> p30 })) h else h)
    h = runS(SF({ val v33 = optMust(ap(it) { val v36 = it; it }, adder(y)); fold(1, ap2(y, ::dbl), { p38, p39 -> (if (p39 % 3 == 0) p38 else p38) }) }), curry(x)(-4)(adder(y)(18)))
    val a43 = y
    return comb(y, h, 1)
}
fun w59(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = first(3) { i -> !t0 && i < i }
    h = pr { p -> p.copy(w = comb(p.w, p.v, 5)) }
    val m10 = M(y, x, (if ((if (!t0 && h < h) thunk({ first(4) { i -> !t0 && i < y } }) else both(y, { val v11 = y; y }, { val v12 = x; 24 })) % 3 == 0) { p13: Int -> var u14 = p13; repeat(2) { u14 = comb(u14, it, 1) }; u14 } else comp((if (ap(h) { p15: Int -> p15 } > thunk({ -1 })) (if (t0) ::dbl else ::dbl) else { p16: Int -> if (t0) p16 else p16 }), ::dbl)))
    val m17 = M(curry((if (t0) comb(optMust(h, null), thunk({ x }), 9) else y))(x)(fold(3, x, ::add)), comb(fold(4, thunk({ y }), ::add), (if (!t0 && x < x) comb(5, ap(14, ::dbl), 5) else curry(h)(optMust(x, (if (y % 3 == 0) ::dbl else null)))(24)), 1), { p29 -> val v30 = runS(SF({ p31 -> comb(p29, p31, 2) }), fold(3, thunk({ p29 }), { p34, p35 -> p34 })); ap2(ap(p29) { p36 -> val v37 = (if (!t0 && y < v30) y else p36); curry(p36)(v37)(y) }, ::dbl) })
    val t38: () -> Int = { (if (t0) y else first(5) { i -> ap((if (i > y) -4 else i)) { p50 -> if (t0) runS(SK(p50), i) else p50 } > curry(x)(adder(y)(i))(y) }) }
    val f51 = adder(comb(ap(curry(y)(h)(x), { y }), (if (t0) comb(x, x, 2) else y), 8))
    val t52: () -> Int = { y }
    return comb(m17.g(), h, 0)
}
fun w60(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val f1 = curry(thunk({ curry(-8)(x)(opt(x, ::dbl)) }))(y)
    val a2 = comb(fold(3, (if (8 % 3 == 0) pr { p -> p.copy(w = p.w) } else runS(SK(x), h)), { p10, p11 -> val v12 = comb(opt(p11, (if (p11 % 3 == 0) ::dbl else null)), p11, 9); comb(ap(p11) { p10 }, comb(y, 1, 0), 4) }), x, 5)
    val f13 = curry(both(thunk({ y }), { p14 -> var u15 = p14; repeat(2) { u15 = comb(u15, it, 1) }; u15 }, (if (both(y, ::dbl, ::dbl) > f1(a2)) { p16: Int -> x } else f1)))(both(f1(runS(SK(a2), a2)), { y }, ::lim))
    h = 2
    return comb(pr { p -> p }, h, 9)
}
fun w61(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val m1 = M(x, ap2(curry(curry(x)(24)(both(x, ::dbl, ::dbl)))(comb((if (y > x) h else x), both(y, ::dbl, ::dbl), 7))(both(comb(6, x, 2), { y }, adder(-1))), { first(5) { i -> opt(-1, (if (it > it) ::dbl else null)) % 3 == 0 } }), (if (comb(y, comb(both(x, ::dbl, ::dbl), 9, 5), 7) % 3 == 0) adder(pr { p -> p.copy(w = 7) }) else { p7: Int -> var u8 = x; repeat(2) { u8 = comb(u8, it, 1) }; u8 }))
    val t9: () -> Int = { x }
    m1.f = comp((if (y % 3 == 0) { p10: Int -> comb(x, x, 2) } else (if (t0) { p11: Int -> val v12 = y; x } else { p13: Int -> if (p13 % 3 == 0) p13 else 16 })), { p14 -> curry(comb(p14, p14, 5))(first(1) { i -> !t0 && i < i })(runS(SK(y), p14)) })
    val m30 = M(-6, x, { p31 -> ap2(optMust(thunk({ -1 }), { x }), ::dbl) })
    return comb((if (!t0 && y < h) pr { p -> mk(p.w) } else first(3) { i -> comb(x, y, 7) % 3 == 0 }), h, 0)
}
fun w62(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val a1 = comb((if (comb(25, first(3) { i -> i > y }, 7) > (if (comb(21, y, 6) > both(y, ::dbl, ::dbl)) fold(3, -1, ::add) else x)) comb(comb(y, x, 6), runS(SK(x), x), 1) else comb(curry(y)(y)(x), ap(x) { it }, 0)), comb(pr { p -> P(thunk({ p.v }), p.v) }, fold(0, adder(4)(-5), ::add), 1), 7)
    val m12 = M((if (comb(x, a1, 5) > y) opt(a1, (if (first(4) { i -> a1 > x } % 3 == 0) (if (!t0 && a1 < a1) ::dbl else ::dbl) else { p19: Int -> 6 })) else (if (t0) first(1) { i -> !t0 && i < y } else ap2(h, { p44 -> y }))), first(2) { i -> !t0 && a1 < a1 }, ::dbl)
    val o51 = Op({ p52 -> val v53 = thunk({ y }); x }, both(thunk({ x }), adder(ap(pr { p -> mk(p.v) }) { p54 -> runS(SF(::dbl), a1) }), adder(first(6) { i -> !t0 && x < a1 })))
    val a55 = comb(fold(1, pr { p -> P(optMust(y, (if (!t0 && y < p.w) ::dbl else null)), p.v) }, { p58, p59 -> fold(2, ap2(p59, ::dbl), { p60, p61 -> comb(p60, p60, 4) }) }), comb((if (t0) runS(SF(::dbl), a1) else y), (if (!t0 && x < x) fold(1, 30, ::add) else x), 7), 3)
    val m69 = M(both(ap2(thunk({ (if (a1 % 3 == 0) 10 else a1) }), { fold(0, x, { p72, p73 -> it }) }), (if (a1 % 3 == 0) ::dbl else { p77: Int -> val v78 = (if (y > p77) a55 else a55); optMust(a55, (if (t0) ::dbl else null)) }), { var u79 = y; repeat(2) { u79 = comb(u79, it, 1) }; u79 }), first(6) { i -> t0 }, { p84 -> val v85 = p84; runS(SF(::lim), o51.f(o51.k)) })
    return comb(curry(comb(adder(a55)(m69.start), both(comb(h, y, 6), { y }, { p86 -> a1 }), 0))(curry(adder(y)(ap2(a1, ::dbl)))(optMust(both(a55, ::dbl, ::dbl), null))(both(comb(x, 14, 3), adder(a1), ::lim)))(thunk({ y })), h, 4)
}
fun w63(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val f1 = comp({ p2 -> var u3 = p2; repeat(2) { u3 = comb(u3, it, 1) }; u3 }, (if (!t0 && x < 21) { p8: Int -> curry(p8)(x)(p8) } else { p9: Int -> fold(0, p9, ::add) }))
    repeat(3) { i14 -> h = comb(h, ap(x) { p15 -> p15 }, 2) }
    val o16 = Op({ var u17 = x; repeat(2) { u17 = comb(u17, it, 1) }; u17 }, ap2(x, comp({ 23 }, { p18 -> val v19 = runS(SF(f1), x); first(3) { i -> p18 % 3 == 0 } })))
    repeat(3) { i20 -> h = comb(h, f1(fold(2, runS(SF(f1), optMust(x, ::dbl)), { p21, p22 -> p22 })), 2) }
    val g25: (Int, Int) -> Int = { p26, p27 -> val v28 = (if (t0) ap2(y, ::lim) else o16.f(first(5) { i -> i % 3 == 0 })); first(4) { i -> t0 } }
    val g36: (Int, Int) -> Int = { p37, p38 -> val v39 = comb(p37, runS(SF(comp(f1, comp(f1, f1))), p38), 7); ap(thunk({ ap(both(y, ::dbl, ::dbl), f1) })) { p40 -> optMust(p38, null) } }
    val g54: (Int, Int) -> Int = { p55, p56 -> pr { p -> mk(comb(ap2(p.w, ::lim), both(runS(SF(::dbl), y), (if (t0) f1 else ::dbl), comp(::dbl, ::dbl)), 3)) } }
    val f59 = curry(ap2(ap(both(-6, ::dbl, ::dbl)) { p60 -> f1(y) }, adder(comb(x, y, 9))))(ap2(adder(19)(fold(3, -2, { p61, p62 -> p61 })), (if (t0) f1 else o16.f)))
    return comb(first(6) { i -> x > pr { p -> mk(p.w) } }, h, 2)
}
fun w64(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    h = both(runS(SF(::dbl), x), { p1 -> y }, (if (t0) { p7: Int -> comb(x, p7, 6) } else comp({ p8: Int -> p8 }, adder(x))))
    val a9 = x
    h = runS(SF(::lim), y)
    val m10 = M(h, y, (if (!t0 && a9 < y) adder(a9) else (if (thunk({ pr { p -> p } }) % 3 == 0) ::lim else curry(runS(SK(x), y))(thunk({ a9 })))))
    m10.n = y
    return comb(y, h, 6)
}
fun w65(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val m1 = M(comb(16, x, 2), curry(y)(ap2(x, { var u2 = it; repeat(2) { u2 = comb(u2, it, 1) }; u2 }))(comb((if (pr { p -> mk(17) } > ap2(y, ::dbl)) x else pr { p -> p }), (if (h % 3 == 0) thunk({ y }) else fold(0, y, { p5, p6 -> p5 })), 4)), (if (t0) { p7: Int -> runS(SK(y), 0) } else { p9: Int -> var u10 = x; repeat(2) { u10 = comb(u10, it, 1) }; u10 }))
    val m11 = M(y, both(both(30, adder(first(0) { i -> !t0 && 9 < i }), { fold(0, it, { p15, p16 -> p16 }) }), comp({ adder(x)(it) }, { fold(3, x, ::add) }), { p21 -> runS(SF((if (t0) ::dbl else ::dbl)), x) }), comp(adder((if (!t0 && x < 3) thunk({ y }) else curry(h)(h)(x))), { p26 -> curry(both(5, ::dbl, ::dbl))(runS(SK(x), y))(both(x, ::dbl, ::dbl)) }))
    val f27: (Int) -> Int = { p28 -> if (!t0 && x < x) p28 else comb(optMust(thunk({ x }), null), y, 3) }
    val f45: (Int) -> Int = { val v46 = thunk({ it }); f27(comb(it, curry(x)(v46)(v46), 6)) }
    val o47 = Op((if (!t0 && y < 12) { p48: Int -> if (comb(first(4) { i -> p48 % 3 == 0 }, comb(x, p48, 5), 1) % 3 == 0) ap2(x, comp(f45, f27)) else p48 } else f45), first(1) { i -> t0 })
    return comb(pr { p -> p.copy(w = fold(1, p.v, { p62, p63 -> p.w })) }, h, 7)
}
fun w66(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val m1 = M(pr { p -> mk(first(2) { i -> i % 3 == 0 }) }, (if (x > 13) comb(h, pr { p -> mk(runS(SK(x), p.w)) }, 8) else optMust(both((if (t0) y else 11), comp(::dbl, ::dbl), adder(y)), null)), { p8 -> p8 })
    val g9: (Int, Int) -> Int = { p10, p11 -> adder(p11)(first(3) { i -> t0 }) }
    h = ap(ap(both(comb(x, x, 3), { p12 -> val v13 = y; p12 }, ::dbl), comp({ x }, ::dbl))) { p14 -> val v15 = (if (y > p14) p14 else ap(thunk({ p14 })) { (if (!t0 && p14 < y) y else it) }); p14 }
    val g16: (Int, Int) -> Int = { p17, p18 -> var u19 = x; repeat(2) { u19 = comb(u19, it, 1) }; u19 }
    val g20: (Int, Int) -> Int = { p21, p22 -> optMust(p22, { comb(fold(3, 7, { p26, p27 -> p21 }), pr { p -> mk(x) }, 8) }) }
    val m36 = M(fold(0, h, ::add), h, { p60 -> val v61 = adder(2)(both(ap2(p60, ::dbl), (if (t0) ::dbl else ::dbl), { x })); curry(v61)(pr { p -> P(p.v, p.v) })(fold(1, y, g9)) })
    val f71: (Int) -> Int = { ap2(opt(it, adder(it)), { thunk({ it }) }) }
    val o75 = Op((if (t0) ::lim else adder(ap(curry(0)(y)(x)) { p78: Int -> if (!t0 && -7 < x) y else ap(p78) { p84: Int -> p84 } })), thunk({ comb(comb(thunk({ x }), 3, 1), f71(ap(-7, ::dbl)), 2) }))
    return comb((if (!t0 && x < y) fold(2, x, g16) else comb((if (7 > pr { p -> p }) comb(x, x, 3) else m1.step(x)), y, 6)), h, 3)
}
fun w67(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    repeat(3) { i1 -> h = comb(h, opt(i1, null), 2) }
    val m18 = M(pr { p -> p.copy(w = p.w) }, comb(thunk({ (if (t0) curry(x)(y)(y) else curry(y)(-7)(x)) }), h, 2), { p24 -> comb(comb(p24, p24, 6), fold(3, pr { p -> P(p.v, p.v) }, ::add), 9) })
    m18.g = { y }
    val f31 = adder(m18.f(h))
    val m33 = M(-6, comb(ap2(first(2) { i -> f31(i) % 3 == 0 }, f31), thunk({ x }), 1), curry(y)(x))
    val t34: () -> Int = { opt(y, null) }
    repeat(3) { i48 -> h = comb(h, (if ((if (!t0 && x < i48) both(f31(i48), { i48 }, f31) else first(4) { i -> ap2(y, ::dbl) > f31(y) }) % 3 == 0) comb(f31((if (14 > i48) y else y)), (if (!t0 && y < 1) (if (!t0 && x < i48) y else y) else both(x, f31, ::dbl)), 2) else m18.step(x)), 2) }
    val g49: (Int, Int) -> Int = { p50, p51 -> comb(fold(1, opt(both(p51, ::dbl, ::dbl), f31), { p54, p55 -> ap2(comb(p50, p54, 8), { p56 -> if (p50 % 3 == 0) p55 else p56 }) }), opt(y, (if (runS(SF({ val v64 = x; p50 }), opt(p50, (if (x % 3 == 0) ::dbl else null))) % 3 == 0) comp(::lim, (if (p51 > p51) ::dbl else ::dbl)) else null)), 9) }
    return comb(h, h, 3)
}
fun w68(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val t1: () -> Int = { opt(comb(comb(x, y, 9), x, 7), (if (t0) { p2: Int -> first(0) { i -> comb(p2, i, 0) > y } } else null)) }
    h = y
    val m26 = M(y, comb(h, opt(pr { p -> mk(runS(SK(y), p.v)) }, (if (both((if (!t0 && -8 < x) x else h), comp(::dbl, ::dbl), (if (t0) ::dbl else ::dbl)) > y) { p27: Int -> var u28 = y; repeat(2) { u28 = comb(u28, it, 1) }; u28 } else null)), 2), { ap2(it, comp(comp(::dbl, ::dbl), { p34 -> val v35 = it; p34 })) })
    val m36 = M(-2, comb(ap(runS(SK(y), thunk(t1))) { fold(3, ap(it, ::dbl), { p39, p40 -> p40 }) }, curry(optMust(thunk({ x }), adder(x)))(first(0) { i -> x > x })(comb(x, curry(15)(y)(y), 5)), 6), { p45 -> p45 })
    val m46 = M(thunk({ fold(2, fold(0, comb(x, y, 0), ::add), ::add) }), runS(SF({ p57 -> ap2(comb(p57, y, 1), ::dbl) }), (if (t0) thunk({ comb(y, y, 3) }) else y)), { thunk({ it }) })
    val g58: (Int, Int) -> Int = { p59, p60 -> first(0) { i -> first(3) { i -> y > i } > i } }
    return comb(x, h, 8)
}
fun w69(x: Int, y: Int): Int {
    val t0 = x > y
    var h = 0
    val f1 = comp((if (h > curry(both(y, ::dbl, ::dbl))(first(4) { i -> x % 3 == 0 })(-5)) ::dbl else (if (!t0 && -8 < -7) comp(::dbl, ::dbl) else { p6: Int -> val v7 = x; x })), { var u8 = y; repeat(2) { u8 = comb(u8, it, 1) }; u8 })
    var q9: (Int) -> Int = f1
    if (y > ap2((if (thunk({ comb(x, y, 2) }) % 3 == 0) y else thunk({ x })), ::dbl)) q9 = (if (runS(SF(f1), comb(fold(3, h, { p18, p19 -> x }), f1(y), 9)) > x) { p22: Int -> (if (!t0 && y < x) y else fold(4, 19, { p25: Int, p26: Int -> 1 })) } else f1)
    h = comb(h, q9((if (pr { p -> p.copy(w = pr { p -> P(first(3) { i -> t0 }, p.v) }) } % 3 == 0) comb(6, h, 3) else x)), 6)
    repeat(3) { i48 -> h = comb(h, optMust(comb(comb(pr { p -> P(p.v, p.v) }, runS(SK(9), 23), 4), comb(comb(-9, h, 1), comb(y, h, 3), 5), 2), adder(curry(i48)(22)(comb(23, i48, 9)))), 2) }
    val m63 = M((if ((if (opt(fold(2, 2, ::add), null) > y) ap2(x, adder(x)) else (if (y % 3 == 0) opt(x, (if (y > x) f1 else null)) else (if (x > y) 16 else y))) % 3 == 0) thunk({ first(0) { i -> x % 3 == 0 } }) else comb((if (t0) opt(h, ::dbl) else x), x, 1)), x, comp(adder(y), adder(first(1) { i -> !t0 && x < -5 })))
    val g80: (Int, Int) -> Int = { p81, p82 -> p82 }
    val f83 = curry(0)(y)
    val f84 = adder(30)
    val f85: (Int) -> Int = { p86 -> comb(curry(comb(28, p86, 2))(comb(y, y, 0))(optMust(x, (if (p86 % 3 == 0) ::dbl else null))), first(5) { i -> p86 > comb(p86, i, 2) }, 6) }
    return comb(comb(ap2(ap(adder(x)(y), (if (x % 3 == 0) ::dbl else ::dbl)), (if (!t0 && y < y) f83 else { p87: Int -> -4 })), thunk({ x }), 1), h, 2)
}
