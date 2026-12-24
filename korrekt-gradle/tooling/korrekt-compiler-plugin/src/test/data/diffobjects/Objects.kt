package bank.core

// Generated at random, except for the first part. Every w function creates objects, passes them to its f function, and looks at everything afterwards.

import korrekt.*

class Acc(var n: Int)
class Node(var v: Int, var next: Node?)
class Box(var item: Acc?, val fixed: Acc, var list: Node?, var k: Int)
class Outer(val left: Box, var right: Box?) { var count: Int = left.k % 7; internal var spare: Acc? = null }
data class Pt(var x: Int, var y: Int)

fun lim(i: Int): Int = i % 1000
fun mkAcc(n: Int): Acc = Acc(lim(n))
fun mkList(n: Int, x: Int): Node? { decreases { n }; return if (n <= 0) null else Node(lim(x), mkList(n - 1, lim(x) * 3 + 1)) }
fun mkBox(x: Int, y: Int): Box = Box(if (x % 2 == 0) mkAcc(y) else null, mkAcc(x), mkList(if (x < 0) 0 else x % 4, y), lim(x + y))
fun mkOuter(x: Int, y: Int): Outer = Outer(mkBox(x, y), if (y % 3 == 0) mkBox(y, x) else null)
fun dAcc(@Borrow a: Acc?): Int = if (a == null) 7 else lim(a.n)
fun dList(@Borrow n: Node?): Int { decreases { n }; return if (n == null) 3 else (dList(@Borrow n.next) * 5 + lim(n.v)) % 10007 }
fun dBox(@Borrow b: Box?): Int = if (b == null) 11 else (((dAcc(@Borrow b.item) * 31 + dAcc(@Borrow b.fixed)) % 10007 * 31 + dList(@Borrow b.list)) % 10007 * 31 + lim(b.k)) % 10007
fun dOuter(@Borrow o: Outer): Int = ((dBox(@Borrow o.left) * 31 + dBox(@Borrow o.right)) % 10007 * 31 + dAcc(@Borrow o.spare) + o.count) % 10007
fun dPt(@Borrow p: Pt): Int = lim(p.x) * 3 + lim(p.y)
fun inc(@Exclusive a: Acc, by: Int): Int { val old = a.n; a.n = lim(lim(a.n) + lim(by)); return lim(old) }
fun keepA(@Unique a: Acc, by: Int): Acc { a.n = lim(lim(a.n) - lim(by)); return a }
fun swapN(@Exclusive a: Acc, @Exclusive b: Acc) { val t = a.n; a.n = b.n; b.n = t }
fun addTo(@Exclusive a: Acc, @Borrow b: Acc): Int { a.n = lim(lim(a.n) + lim(b.n)); return lim(b.n) - 1 }
fun push(@Exclusive b: Box, x: Int): Int { b.list = Node(lim(x), b.list); b.k++; return lim(b.k) }
fun pop(@Exclusive b: Box): Int { val t = b.list ?: return -5; b.list = t.next; b.k = lim(b.k) - 1; return lim(t.v) }
fun popNode(@Exclusive b: Box): Node? { val t = b.list ?: return null; b.list = t.next; t.next = null; return t }
fun swapItem(@Exclusive b: Box, @Unique a: Acc?): Acc? { val o = b.item; b.item = a; return o }
fun rev(@Unique l: Node?): Node? { var rest = l; var res: Node? = null; while (rest != null) { decreases { rest }; val nx = rest.next; rest.next = res; res = rest; rest = nx }; return res }
fun bumpAll(@Exclusive n: Node?, by: Int): Int { decreases { n }; if (n == null) return 0; n.v = lim(lim(n.v) + lim(by)); return lim(bumpAll(@Exclusive n.next, by) + 1) }
fun lastV(@Borrow n: Node?): Int { @Borrow var c = n; var r = -1; while (c != null) { decreases { c }; r = lim(c.v); c = c.next }; return r }
fun append(@Unique a: Node?, @Unique b: Node?): Node? { decreases { a }; if (a == null) return b; a.next = append(a.next, b); return a }
fun comb(a: Int, b: Int, c: Int): Int = ((lim(a) * 7 + lim(b)) * 7 + lim(c)) % 10007
fun exch(@Exclusive a: Box, @Exclusive b: Box) { val t = a.item; a.item = b.item; b.item = t; val l = a.list; a.list = b.list; b.list = l }
fun addFrom(@Borrow b: Acc, @Exclusive a: Acc): Int { a.n = lim(lim(a.n) * 3 + 1); return lim(b.n) }
fun boxAcc(@Exclusive b: Box, @Borrow a: Acc?): Int { b.fixed.n = lim(b.fixed.n) + 1; @Exclusive val i = b.item; if (i != null) i.n = lim(i.n) + 2; return dAcc(@Borrow a) }
fun accBox(@Exclusive a: Acc?, @Borrow b: Box?): Int { if (a != null) a.n = lim(a.n) + 5; return dBox(@Borrow b) }
fun boxList(@Exclusive b: Box, @Borrow n: Node?): Int { @Exclusive val l = b.list; if (l != null) { l.v = lim(l.v) + 3; @Exclusive val m = l.next; if (m != null) m.v = 1 }; return dList(@Borrow n) }
fun listBox(@Borrow n: Node?, @Exclusive b: Box): Int { b.list = Node(9, null); return dList(@Borrow n) }
fun giveBox(@Unique b: Box, @Borrow a: Acc?): Int { b.fixed.n = 77; return dAcc(@Borrow a) }
fun accGive(@Borrow a: Acc?, @Unique b: Acc): Acc { b.n = lim(lim(b.n) + dAcc(@Borrow a)); return b }
fun outBox(@Exclusive o: Outer, @Borrow b: Box?): Int { o.left.fixed.n = 31; @Exclusive val r = o.right; if (r != null) r.k = 13; return dBox(@Borrow b) }
@Exclusive fun Outer.promote(): Int { val r = right ?: return 0; right = null; spare = r.item; r.item = null; exch(@Exclusive left, @Exclusive r); return dBox(@Borrow r) }

fun f58(@Exclusive p0: Acc?, @Unique p1: Box, @Unique p2: Acc?, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, pop(@Exclusive p1), 7)
    @Borrow val b108: Box = p1
    @Borrow var b109: Box? = b108
    @Borrow val a110: Acc? = p0
    return h
}
fun w58(x: Int, y: Int): Int {
    val o0 = (if (y % 2 == 0) mkAcc(x) else null)
    val r = f58(@Exclusive o0, mkBox(6, y), (if (y % 2 == 0) mkAcc(x) else null), x, y)
    return comb(r, dAcc(@Borrow o0), 1)
}
fun f59(@Exclusive p0: Outer, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, -2, 1)
    @Borrow val a111: Acc = p0.left.fixed
    if (lim(0) < lim(3)) {
        h = comb(h, dAcc(@Borrow a111), 2)
        h = comb(h, dOuter(@Borrow p0), 2)
    }
    return h
}
fun w59(x: Int, y: Int): Int {
    val o0 = mkOuter(6, y)
    val r = f59(@Exclusive o0, x, y)
    return comb(r, dOuter(@Borrow o0), 1)
}
fun f65(@Borrow p0: Box, @Exclusive p1: Box, x: Int, y: Int): Int {
    var h = 1
    p1.k = p0.k
    for (i123 in 0 until 3) {
        @Borrow val b124: Box = p1
        if (lim(6) % 2 == 0) break
    }
    h = comb(h, x, dAcc(null))
    return h
}
fun w65(x: Int, y: Int): Int {
    val o0 = mkBox(x, 3)
    val o1 = mkBox(y, x)
    val r = f65(@Borrow o0, @Exclusive o1, x, y)
    return comb(comb(r, dBox(@Borrow o0), 1), dBox(@Borrow o1), 1)
}
fun f67(@Exclusive p0: Acc?, x: Int, y: Int): Int {
    var h = 1
    @Borrow var a126: Acc? = p0
    h = comb(h, boxList(mkBox(7, 1), append(Node(8, null), null)), 1)
    return h
}
fun w67(x: Int, y: Int): Int {
    val o0 = (if (6 % 2 == 0) mkAcc(y) else null)
    val r = f67(@Exclusive o0, x, y)
    return comb(r, dAcc(@Borrow o0), 1)
}
fun f68(@Exclusive p0: Outer, @Unique p1: Box, @Borrow p2: Acc, x: Int, y: Int): Int {
    var h = 1
    p1.k = addTo(@Exclusive p1.fixed, Acc(1))
    h = comb(h, p1.k++, p1.k)
    @Borrow var a127: Acc = p1.fixed
    return h
}
fun w68(x: Int, y: Int): Int {
    val o0 = mkOuter(6, y)
    val o2 = mkAcc(x)
    val r = f68(@Exclusive o0, mkBox(6, y), @Borrow o2, x, y)
    return comb(comb(r, dOuter(@Borrow o0), 1), dAcc(@Borrow o2), 1)
}
fun f71(@Borrow p0: Outer, @Exclusive p1: Acc, x: Int, y: Int): Int {
    var h = 1
    @Borrow var a129: Acc = p0.left.fixed
    a129 = a129
    p1.n = a129.n
    return h
}
fun w71(x: Int, y: Int): Int {
    val o0 = mkOuter(6, y)
    val o1 = mkAcc(x)
    val r = f71(@Borrow o0, @Exclusive o1, x, y)
    return comb(comb(r, dOuter(@Borrow o0), 1), dAcc(@Borrow o1), 1)
}
fun f79(@Exclusive p0: Acc?, @Exclusive p1: Node?, @Borrow p2: Node?, x: Int, y: Int): Int {
    var h = 1
    @Borrow var a145: Acc? = p0
    for (i146 in 0 until 2) {
        @Borrow val a147: Acc = a145 ?: return h
        h = comb(h, 7, (a145?.n ?: -2))
        if (p0 != null) break
    }
    return h
}
fun w79(x: Int, y: Int): Int {
    val o0 = (if (y % 2 == 0) mkAcc(x) else null)
    val o1 = mkList(y % 5, x)
    val o2 = mkList(y % 5, x)
    val r = f79(@Exclusive o0, @Exclusive o1, @Borrow o2, x, y)
    return comb(comb(comb(r, dAcc(@Borrow o0), 1), dList(@Borrow o1), 1), dList(@Borrow o2), 1)
}
fun f94(@Exclusive p0: Outer, x: Int, y: Int): Int {
    var h = 1
    @Borrow val b175: Box? = p0.left
    h = comb(h, dBox(@Borrow p0.right), 4)
    p0.left.fixed.n = 6
    return h
}
fun w94(x: Int, y: Int): Int {
    val o0 = mkOuter(x, 3)
    val r = f94(@Exclusive o0, x, y)
    return comb(r, dOuter(@Borrow o0), 1)
}
fun f99(@Unique p0: Node?, @Exclusive p1: Acc, @Exclusive p2: Acc?, x: Int, y: Int): Int {
    var h = 1
    exch(mkBox(-3, -2), mkBox(12, -3))
    var i180 = 0
    while (i180 < 1) {
        decreases { 5 - i180 }
        i180++
        p1.n = 5
    }
    @Borrow val n181: Node? = p0
    if (lim(((p0?.next)?.v ?: 4)) % 2 == 0) {
        @Borrow var n182: Node? = p0?.next
    }
    return h
}
fun w99(x: Int, y: Int): Int {
    val o1 = mkAcc(6)
    val o2 = (if (y % 2 == 0) mkAcc(x) else null)
    val r = f99(mkList(y % 5, x), @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(r, dAcc(@Borrow o1), 1), dAcc(@Borrow o2), 1)
}
fun f135(@Unique p0: Outer, @Exclusive p1: Acc?, @Unique p2: Node?, x: Int, y: Int): Int {
    var h = 1
    if (lim(7) % 2 == 0) {
        h = comb(h, 10, h)
        var i264 = 0
        while (i264 < 3) {
            decreases { 5 - i264 }
            i264++
            h = comb(h, push(@Exclusive p0.left, dList(@Borrow p2)), h)
            @Borrow val a265: Acc = p0.left.fixed
        }
        @Borrow val n266: Node? = p2?.next
    } else {
        var a267: Acc? = p0.left.item
    }
    p0.left.item = p0.spare
    return h
}
fun w135(x: Int, y: Int): Int {
    val o1 = (if (6 % 2 == 0) mkAcc(y) else null)
    val r = f135(mkOuter(x, 3), @Exclusive o1, mkList(6 % 5, y), x, y)
    return comb(r, dAcc(@Borrow o1), 1)
}
fun f147(@Unique p0: Acc?, @Unique p1: Box, @Unique p2: Box, x: Int, y: Int): Int {
    var h = 1
    exch(@Exclusive p2, @Exclusive p1)
    @Borrow var a290: Acc = p1.fixed
    return h
}
fun w147(x: Int, y: Int): Int {
    val r = f147((if (x % 2 == 0) mkAcc(3) else null), mkBox(y, x), mkBox(6, y), x, y)
    return r
}
fun f153(@Unique p0: Acc, x: Int, y: Int): Int {
    var h = 1
    @Exclusive val a295: Acc? = p0
    @Borrow var a296: Acc = p0
    return h
}
fun w153(x: Int, y: Int): Int {
    val r = f153(mkAcc(y), x, y)
    return r
}
fun f156(@Exclusive p0: Acc?, @Exclusive p1: Box, @Exclusive p2: Node?, x: Int, y: Int): Int {
    var h = 1
    var p301: Pt = Pt(4, 12)
    @Borrow val n302: Node? = p2?.next
    if (p0 != null) {
        @Borrow var a303: Acc = (if (p1.item == null) p1.fixed else p1.fixed)
    } else {
        p1.fixed.n = 8
        p301 = Pt(11, 12)
    }
    h = comb(h, x, (p1.item?.n ?: 2))
    return h
}
fun w156(x: Int, y: Int): Int {
    val o0 = (if (x % 2 == 0) mkAcc(3) else null)
    val o1 = mkBox(6, y)
    val o2 = mkList(x % 5, y)
    val r = f156(@Exclusive o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, dAcc(@Borrow o0), 1), dBox(@Borrow o1), 1), dList(@Borrow o2), 1)
}
fun f205(@Unique p0: Acc, @Borrow p1: Acc?, @Exclusive p2: Outer, x: Int, y: Int): Int {
    var h = 1
    p2.right = p2.right
    if (lim((if (lim(3) % 2 == 0) -1 else 1)) % 2 == 0) {
        val i376: Int = p2.count
        val n377: Node? = (if (p1 != null) Node(5, null) else Node(7, null))
    } else {
        var i378 = 0
        while (i378 < 1) {
            decreases { 5 - i378 }
            i378++
            p2.left.list = null
            @Borrow val b379: Box? = p2.left
            if (lim(11) < lim(10)) break
        }
        var n380: Node? = Node(2, null)
    }
    return h
}
fun w205(x: Int, y: Int): Int {
    val o1 = (if (y % 2 == 0) mkAcc(x) else null)
    val o2 = mkOuter(y, x)
    val r = f205(mkAcc(x), @Borrow o1, @Exclusive o2, x, y)
    return comb(comb(r, dAcc(@Borrow o1), 1), dOuter(@Borrow o2), 1)
}
fun f207(@Unique p0: Box, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, dBox(@Borrow p0), 2)
    p0.list = Node(2, Node(-3, null))
    @Borrow var b381: Box? = p0
    @Exclusive val b382: Box? = p0
    b381 = Box(null, p0.fixed, Node(4, null), 12)
    return h
}
fun w207(x: Int, y: Int): Int {
    val r = f207(mkBox(x, 3), x, y)
    return r
}
fun f209(@Unique p0: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var a387: Acc = p0.fixed
    a387 = mkAcc(-1)
    return h
}
fun w209(x: Int, y: Int): Int {
    val r = f209(mkBox(y, x), x, y)
    return r
}
fun f212(@Borrow p0: Acc?, @Exclusive p1: Outer, @Exclusive p2: Outer, x: Int, y: Int): Int {
    var h = 1
    @Borrow var a395: Acc = p2.left.fixed
    a395 = (p0 ?: Acc(5))
    return h
}
fun w212(x: Int, y: Int): Int {
    val o0 = (if (y % 2 == 0) mkAcc(x) else null)
    val o1 = mkOuter(6, y)
    val o2 = mkOuter(x, 3)
    val r = f212(@Borrow o0, @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(comb(r, dAcc(@Borrow o0), 1), dOuter(@Borrow o1), 1), dOuter(@Borrow o2), 1)
}
fun f235(@Exclusive p0: Node?, @Unique p1: Box, @Unique p2: Box, x: Int, y: Int): Int {
    var h = 1
    p1.item = p2.item
    if (p2.list != null) {
        var n432: Node? = p2.list
        val a433: Acc? = p1.item
    }
    @Borrow var a434: Acc = p2.fixed
    return h
}
fun w235(x: Int, y: Int): Int {
    val o0 = mkList(6 % 5, y)
    val r = f235(@Exclusive o0, mkBox(y, x), mkBox(y, x), x, y)
    return comb(r, dList(@Borrow o0), 1)
}
fun f236(@Exclusive p0: Acc, x: Int, y: Int): Int {
    var h = 1
    @Exclusive val a435: Acc? = p0
    var n436: Node? = append(null, null)
    h = comb(h, dAcc(@Borrow a435), 2)
    h = comb(h, dAcc(@Borrow p0), 2)
    h = comb(h, dList(@Borrow n436), 2)
    var b437: Box? = null
    return h
}
fun w236(x: Int, y: Int): Int {
    val o0 = mkAcc(x)
    val r = f236(@Exclusive o0, x, y)
    return comb(r, dAcc(@Borrow o0), 1)
}
fun f249(@Unique p0: Outer, @Unique p1: Acc?, x: Int, y: Int): Int {
    var h = 1
    @Borrow var a461: Acc? = (if (lim(9) < lim(12)) p1 else p1)
    p0.left.item = p1
    @Borrow var n462: Node? = p0.left.list
    h = comb(h, comb(dOuter(@Borrow p0), (if (lim(3) < lim(0)) -1 else 0), ((n462?.next)?.v ?: 4)), 6)
    n462 = n462?.next
    return h
}
fun w249(x: Int, y: Int): Int {
    val r = f249(mkOuter(x, 3), (if (x % 2 == 0) mkAcc(3) else null), x, y)
    return r
}
fun f264(@Unique p0: Box, @Unique p1: Box, @Unique p2: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var n494: Node? = p2.list
    h = comb(h, dBox(@Borrow p1), 2)
    h = comb(h, dBox(@Borrow p2), 2)
    h = comb(h, dBox(@Borrow p0), 2)
    return h
}
fun w264(x: Int, y: Int): Int {
    val r = f264(mkBox(6, y), mkBox(6, y), mkBox(y, x), x, y)
    return r
}
fun f265(@Unique p0: Box, @Exclusive p1: Box, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, accBox(@Exclusive p1.item, @Borrow p0), 1)
    @Borrow var a495: Acc = p1.fixed
    p1.list = rev(popNode(@Exclusive p1))
    if (p0.list != null) {
        p0.fixed.n = dList(popNode(@Exclusive p1))
    } else {
        val i496: Int = dBox(@Borrow p0)
    }
    return h
}
fun w265(x: Int, y: Int): Int {
    val o1 = mkBox(y, x)
    val r = f265(mkBox(x, 3), @Exclusive o1, x, y)
    return comb(r, dBox(@Borrow o1), 1)
}
fun f283(@Unique p0: Node?, @Unique p1: Acc, x: Int, y: Int): Int {
    var h = 1
    var b538: Box = Box(null, p1, p0, 5)
    @Borrow var a539: Acc = b538.fixed
    b538.fixed.n = 8
    return h
}
fun w283(x: Int, y: Int): Int {
    val r = f283(mkList(6 % 5, y), mkAcc(x), x, y)
    return r
}
fun f285(@Exclusive p0: Box, @Exclusive p1: Outer, x: Int, y: Int): Int {
    var h = 1
    @Borrow val a542: Acc = (if (p0.item == null) p0.fixed else p1.left.fixed)
    p1.right = null
    @Exclusive val n543: Node? = p0.list
    @Borrow val a544: Acc = a542
    p1.left.k = h
    return h
}
fun w285(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val o1 = mkOuter(6, y)
    val r = f285(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, dBox(@Borrow o0), 1), dOuter(@Borrow o1), 1)
}
fun f287(@Unique p0: Acc?, @Unique p1: Node?, x: Int, y: Int): Int {
    var h = 1
    if (p1 != null) {
        @Exclusive val n546: Node = p1
        n546.v = n546.v
        val b547: Box = mkBox(6, 2)
        b547.item = null
    }
    for (i548 in 0 until 2) {
        h = comb(h, dAcc(@Borrow p0), 2)
        h = comb(h, dList(@Borrow p1), 2)
    }
    return h
}
fun w287(x: Int, y: Int): Int {
    val r = f287((if (x % 2 == 0) mkAcc(y) else null), mkList(6 % 5, y), x, y)
    return r
}
fun f293(@Unique p0: Node?, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, dList(@Borrow p0), 2)
    if (p0 != null) {
        h = comb(h, y, dList(Node(12, null)))
    } else {
        @Borrow var n557: Node? = p0
        h = comb(h, accBox(null, null), 1)
    }
    return h
}
fun w293(x: Int, y: Int): Int {
    val r = f293(mkList(x % 5, 3), x, y)
    return r
}
fun f325(@Exclusive p0: Box, @Exclusive p1: Node?, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, dBox(@Borrow p0), 2)
    h = comb(h, dList(@Borrow p1), 2)
    @Exclusive val a626: Acc? = p0.item
    h = comb(h, dAcc(@Borrow a626), 2)
    h = comb(h, dList(@Borrow p1), 2)
    h = comb(h, dBox(@Borrow p0), 2)
    return h
}
fun w325(x: Int, y: Int): Int {
    val o0 = mkBox(6, y)
    val o1 = mkList(6 % 5, y)
    val r = f325(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, dBox(@Borrow o0), 1), dList(@Borrow o1), 1)
}
fun f327(@Exclusive p0: Acc?, @Unique p1: Box, x: Int, y: Int): Int {
    var h = 1
    p1.k = (p1.item?.n ?: 2)
    if (p0 != null) {
        @Exclusive val a627: Acc = p0
        @Borrow var b628: Box = p1
    }
    @Borrow var b629: Box? = p1
    var p630: Pt = Pt(-1, 5)
    p630 = Pt(6, -2)
    return h
}
fun w327(x: Int, y: Int): Int {
    val o0 = (if (y % 2 == 0) mkAcc(x) else null)
    val r = f327(@Exclusive o0, mkBox(y, x), x, y)
    return comb(r, dAcc(@Borrow o0), 1)
}
fun f329(@Borrow p0: Outer, @Borrow p1: Acc?, @Unique p2: Outer, x: Int, y: Int): Int {
    var h = 1
    @Borrow val a636: Acc = (p1 ?: return h)
    h = comb(h, comb(p2.promote(), 7, dOuter(@Borrow p2)), dAcc(@Borrow p2.spare))
    return h
}
fun w329(x: Int, y: Int): Int {
    val o0 = mkOuter(x, y)
    val o1 = (if (y % 2 == 0) mkAcc(x) else null)
    val r = f329(@Borrow o0, @Borrow o1, mkOuter(y, x), x, y)
    return comb(comb(r, dOuter(@Borrow o0), 1), dAcc(@Borrow o1), 1)
}
fun f344(@Exclusive p0: Acc, @Exclusive p1: Outer, x: Int, y: Int): Int {
    var h = 1
    var n666: Node? = Node(4, Node(6, null))
    @Borrow val b667: Box? = p1.right
    return h
}
fun w344(x: Int, y: Int): Int {
    val o0 = mkAcc(x)
    val o1 = mkOuter(x, y)
    val r = f344(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, dAcc(@Borrow o0), 1), dOuter(@Borrow o1), 1)
}
fun f359(@Unique p0: Box, @Unique p1: Box, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, p1.k++, p1.k)
    p0.k = (p0.item?.n ?: 2)
    @Borrow val a692: Acc = (if (p1.item == null) p0.fixed else p1.fixed)
    return h
}
fun w359(x: Int, y: Int): Int {
    val r = f359(mkBox(6, y), mkBox(x, 3), x, y)
    return r
}
fun f361(@Unique p0: Node?, @Unique p1: Node?, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, dList(@Borrow p1), y)
    @Borrow var b694: Box? = null
    return h
}
fun w361(x: Int, y: Int): Int {
    val r = f361(mkList(y % 5, x), mkList(x % 5, 3), x, y)
    return r
}
fun f380(@Unique p0: Box, @Exclusive p1: Node?, @Borrow p2: Acc?, x: Int, y: Int): Int {
    var h = 1
    @Borrow var a723: Acc = p0.fixed
    a723 = p0.fixed
    h = comb(h, p0.k++, p0.k)
    val a724: Acc? = p0.item
    return h
}
fun w380(x: Int, y: Int): Int {
    val o1 = mkList(6 % 5, y)
    val o2 = (if (x % 2 == 0) mkAcc(y) else null)
    val r = f380(mkBox(y, x), @Exclusive o1, @Borrow o2, x, y)
    return comb(comb(r, dList(@Borrow o1), 1), dAcc(@Borrow o2), 1)
}
fun f393(@Exclusive p0: Outer, @Unique p1: Outer, x: Int, y: Int): Int {
    var h = 1
    if (lim(2) % 2 == 0) {
        h = comb(h, dOuter(@Borrow p1), 2)
        h = comb(h, dOuter(@Borrow p0), 2)
        p0.left.k = p0.count
    } else {
        @Borrow var a752: Acc? = (if (lim(8) % 2 == 0) p1.left.item else p0.right?.item)
        a752 = a752
    }
    h = comb(h, 3, p0.count)
    p1.left.k = p0.count
    if (lim(0) % 2 == 0) {
        p0.spare = p0.spare
        p1.left.k = p0.promote()
    }
    return h
}
fun w393(x: Int, y: Int): Int {
    val o0 = mkOuter(x, 3)
    val r = f393(@Exclusive o0, mkOuter(x, 3), x, y)
    return comb(r, dOuter(@Borrow o0), 1)
}
fun f400(@Unique p0: Box, @Borrow p1: Acc?, x: Int, y: Int): Int {
    var h = 1
    p0.fixed.n = 8
    p0.fixed.n = 8
    @Borrow var b765: Box = (if (p0.item == null) p0 else p0)
    return h
}
fun w400(x: Int, y: Int): Int {
    val o1 = (if (y % 2 == 0) mkAcc(x) else null)
    val r = f400(mkBox(6, y), @Borrow o1, x, y)
    return comb(r, dAcc(@Borrow o1), 1)
}
fun f446(@Unique p0: Box, @Exclusive p1: Node?, @Unique p2: Box, x: Int, y: Int): Int {
    var h = 1
    p2.list = p2.list?.next
    if ((p0.item == null || p1 != null)) {
        @Borrow var n850: Node? = p1?.next
    }
    if (p1 != null) {
        p2.item = mkAcc(9)
        p2.fixed.n = (p2.item?.n ?: 2)
    }
    return h
}
fun w446(x: Int, y: Int): Int {
    val o1 = mkList(x % 5, 3)
    val r = f446(mkBox(6, y), @Exclusive o1, mkBox(y, x), x, y)
    return comb(r, dList(@Borrow o1), 1)
}
fun f456(@Unique p0: Outer, @Exclusive p1: Acc?, @Exclusive p2: Acc?, x: Int, y: Int): Int {
    var h = 1
    @Borrow val a866: Acc = p2 ?: return h
    p0.right = p0.right
    return h
}
fun w456(x: Int, y: Int): Int {
    val o1 = (if (x % 2 == 0) mkAcc(3) else null)
    val o2 = (if (6 % 2 == 0) mkAcc(y) else null)
    val r = f456(mkOuter(x, y), @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(r, dAcc(@Borrow o1), 1), dAcc(@Borrow o2), 1)
}
fun f479(@Unique p0: Acc, @Unique p1: Acc, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, dAcc(@Borrow p0), 2)
    h = comb(h, dAcc(@Borrow p1), 2)
    if (lim(8) < lim(9)) {
        @Borrow val a923: Acc = p1
    }
    return h
}
fun w479(x: Int, y: Int): Int {
    val r = f479(mkAcc(x), mkAcc(x), x, y)
    return r
}
fun f498(@Borrow p0: Acc?, @Exclusive p1: Outer, x: Int, y: Int): Int {
    var h = 1
    @Borrow var n955: Node? = p1.left.list
    h = comb(h, dList(@Borrow n955), 2)
    h = comb(h, dAcc(@Borrow p0), 2)
    h = comb(h, dOuter(@Borrow p1), 2)
    return h
}
fun w498(x: Int, y: Int): Int {
    val o0 = (if (x % 2 == 0) mkAcc(3) else null)
    val o1 = mkOuter(x, y)
    val r = f498(@Borrow o0, @Exclusive o1, x, y)
    return comb(comb(r, dAcc(@Borrow o0), 1), dOuter(@Borrow o1), 1)
}
fun f500(@Unique p0: Acc?, x: Int, y: Int): Int {
    var h = 1
    val n958: Node? = (if (p0 == null) null else Node(1, null))
    @Borrow var n959: Node? = n958?.next
    val a960: Acc = (p0 ?: Acc(5))
    h = comb(h, dAcc(@Borrow a960), bumpAll(@Exclusive n958, 0))
    n959 = n958?.next
    return h
}
fun w500(x: Int, y: Int): Int {
    val r = f500((if (6 % 2 == 0) mkAcc(y) else null), x, y)
    return r
}
fun f507(@Unique p0: Acc, @Borrow p1: Acc, x: Int, y: Int): Int {
    var h = 1
    @Borrow var a981: Acc? = p1
    a981 = p0
    @Borrow var a982: Acc? = a981
    p0.n = lim(p0.n) + 1
    val b983: Box = mkBox(11, 6)
    return h
}
fun w507(x: Int, y: Int): Int {
    val o1 = mkAcc(6)
    val r = f507(mkAcc(x), @Borrow o1, x, y)
    return comb(r, dAcc(@Borrow o1), 1)
}
fun f508(@Unique p0: Outer, @Exclusive p1: Outer, x: Int, y: Int): Int {
    var h = 1
    p1.left.list = append(Node(9, null), null)
    p0.left.k = -1
    @Borrow val a984: Acc = p1.left.fixed
    return h
}
fun w508(x: Int, y: Int): Int {
    val o1 = mkOuter(6, y)
    val r = f508(mkOuter(x, y), @Exclusive o1, x, y)
    return comb(r, dOuter(@Borrow o1), 1)
}
fun f513(@Unique p0: Box, @Unique p1: Node?, @Exclusive p2: Acc?, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, dAcc(accGive(@Borrow p2, p0.fixed)), 1)
    @Exclusive val n991: Node? = p1
    return h
}
fun w513(x: Int, y: Int): Int {
    val o2 = (if (x % 2 == 0) mkAcc(3) else null)
    val r = f513(mkBox(x, y), mkList(6 % 5, y), @Exclusive o2, x, y)
    return comb(r, dAcc(@Borrow o2), 1)
}
fun f529(@Exclusive p0: Outer, @Unique p1: Acc, @Unique p2: Outer, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, accBox(@Exclusive p1, @Borrow p2.left), 1)
    @Exclusive val a1019: Acc = p1
    return h
}
fun w529(x: Int, y: Int): Int {
    val o0 = mkOuter(x, y)
    val r = f529(@Exclusive o0, mkAcc(6), mkOuter(x, y), x, y)
    return comb(r, dOuter(@Borrow o0), 1)
}
fun f544(@Exclusive p0: Outer, x: Int, y: Int): Int {
    var h = 1
    if (lim(-3) < lim(4)) {
        p0.left.fixed.n = 8
    } else {
        @Borrow var a1047: Acc = p0.left.fixed
        @Borrow var b1048: Box = p0.left
    }
    @Borrow var b1049: Box? = p0.left
    return h
}
fun w544(x: Int, y: Int): Int {
    val o0 = mkOuter(x, 3)
    val r = f544(@Exclusive o0, x, y)
    return comb(r, dOuter(@Borrow o0), 1)
}
fun f573(@Unique p0: Box, @Exclusive p1: Acc, @Borrow p2: Acc, x: Int, y: Int): Int {
    var h = 1
    @Borrow var a1091: Acc? = p1
    h = comb(h, addTo(@Exclusive p1, @Borrow p2), 1)
    return h
}
fun w573(x: Int, y: Int): Int {
    val o1 = mkAcc(6)
    val o2 = mkAcc(x)
    val r = f573(mkBox(x, y), @Exclusive o1, @Borrow o2, x, y)
    return comb(comb(r, dAcc(@Borrow o1), 1), dAcc(@Borrow o2), 1)
}
fun f586(@Unique p0: Acc?, x: Int, y: Int): Int {
    var h = 1
    @Borrow var a1107: Acc? = (if (lim(7) % 2 == 0) p0 else p0)
    h = comb(h, dAcc(@Borrow a1107), 2)
    h = comb(h, dAcc(@Borrow p0), 2)
    h = comb(h, dAcc(@Borrow a1107), 2)
    h = comb(h, dAcc(@Borrow p0), 2)
    a1107 = mkAcc(5)
    h++
    return h
}
fun w586(x: Int, y: Int): Int {
    val r = f586((if (6 % 2 == 0) mkAcc(y) else null), x, y)
    return r
}
fun f597(@Exclusive p0: Node?, @Exclusive p1: Outer, x: Int, y: Int): Int {
    var h = 1
    p1.left.list = null
    @Borrow val a1122: Acc? = p1.left.item
    return h
}
fun w597(x: Int, y: Int): Int {
    val o0 = mkList(x % 5, 3)
    val o1 = mkOuter(6, y)
    val r = f597(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, dList(@Borrow o0), 1), dOuter(@Borrow o1), 1)
}
fun f598(@Unique p0: Box, @Exclusive p1: Acc?, x: Int, y: Int): Int {
    var h = 1
    @Borrow var n1123: Node? = p0.list
    val a1124: Acc = p0.fixed
    return h
}
fun w598(x: Int, y: Int): Int {
    val o1 = (if (y % 2 == 0) mkAcc(x) else null)
    val r = f598(mkBox(x, 3), @Exclusive o1, x, y)
    return comb(r, dAcc(@Borrow o1), 1)
}
fun f618(@Exclusive p0: Acc?, x: Int, y: Int): Int {
    var h = 1
    val a1153: Acc = Acc(0)
    @Borrow var a1154: Acc = a1153
    @Borrow var a1155: Acc = a1153
    return h
}
fun w618(x: Int, y: Int): Int {
    val o0 = (if (6 % 2 == 0) mkAcc(y) else null)
    val r = f618(@Exclusive o0, x, y)
    return comb(r, dAcc(@Borrow o0), 1)
}
fun f629(@Exclusive p0: Acc, x: Int, y: Int): Int {
    var h = 1
    @Borrow val a1174: Acc = p0
    h = comb(h, dAcc(@Borrow a1174), 2)
    h = comb(h, dAcc(@Borrow p0), 2)
    return h
}
fun w629(x: Int, y: Int): Int {
    val o0 = mkAcc(6)
    val r = f629(@Exclusive o0, x, y)
    return comb(r, dAcc(@Borrow o0), 1)
}
fun f632(@Unique p0: Box, @Unique p1: Outer, @Borrow p2: Outer, x: Int, y: Int): Int {
    var h = 1
    p1.left.list = Node(12, popNode(@Exclusive p0))
    if (p0.item == null) {
        @Borrow var n1177: Node? = p2.left.list
        h = comb(h, boxAcc(@Exclusive p0, @Borrow p1.spare), 1)
    } else {
        p0.item = null
    }
    return h
}
fun w632(x: Int, y: Int): Int {
    val o2 = mkOuter(6, y)
    val r = f632(mkBox(x, 3), mkOuter(6, y), @Borrow o2, x, y)
    return comb(r, dOuter(@Borrow o2), 1)
}
fun f648(@Unique p0: Box, @Exclusive p1: Box, x: Int, y: Int): Int {
    var h = 1
    exch(@Exclusive p1, @Exclusive p0)
    if (p1.item == null) {
        @Borrow var b1192: Box = p1
    }
    return h
}
fun w648(x: Int, y: Int): Int {
    val o1 = mkBox(x, y)
    val r = f648(mkBox(x, 3), @Exclusive o1, x, y)
    return comb(r, dBox(@Borrow o1), 1)
}
fun f650(@Unique p0: Box, @Exclusive p1: Outer, x: Int, y: Int): Int {
    var h = 1
    h = comb(h, accBox(@Exclusive p1.spare, @Borrow p1.left), 1)
    h = comb(h, inc(@Exclusive p0.fixed, dBox(@Borrow p0)), push(@Exclusive p0, -1))
    @Borrow val a1194: Acc? = p1.spare
    @Borrow var b1195: Box? = p1.left
    return h
}
fun w650(x: Int, y: Int): Int {
    val o1 = mkOuter(x, y)
    val r = f650(mkBox(6, y), @Exclusive o1, x, y)
    return comb(r, dOuter(@Borrow o1), 1)
}
fun f666(@Unique p0: Box, @Exclusive p1: Box, @Exclusive p2: Node?, x: Int, y: Int): Int {
    var h = 1
    val a1218: Acc = (if (lim(3) < lim(6)) p0.fixed else p0.fixed)
    @Borrow val n1219: Node = p2 ?: return h
    return h
}
fun w666(x: Int, y: Int): Int {
    val o1 = mkBox(6, y)
    val o2 = mkList(x % 5, y)
    val r = f666(mkBox(y, x), @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(r, dBox(@Borrow o1), 1), dList(@Borrow o2), 1)
}
fun f667(@Unique p0: Box, @Exclusive p1: Node?, @Unique p2: Node?, x: Int, y: Int): Int {
    var h = 1
    if (p1 == null) {
        @Borrow val n1220: Node = p2 ?: return h
    } else {
        if (p1 != null) {
            @Borrow val n1221: Node = p1
            h = comb(h, p0.k++, p0.k)
            p0.k = 5
        }
        @Exclusive val a1222: Acc = p0.fixed
    }
    var i1223 = 0
    while (i1223 < 2) {
        decreases { 5 - i1223 }
        i1223++
        h = comb(h, p0.k++, p0.k)
    }
    return h
}
fun w667(x: Int, y: Int): Int {
    val o1 = mkList(6 % 5, y)
    val r = f667(mkBox(y, x), @Exclusive o1, mkList(y % 5, x), x, y)
    return comb(r, dList(@Borrow o1), 1)
}
fun f676(@Exclusive p0: Outer, x: Int, y: Int): Int {
    var h = 1
    p0.left.fixed.n = -1
    @Borrow var a1241: Acc? = p0.right?.item
    a1241 = a1241
    return h
}
fun w676(x: Int, y: Int): Int {
    val o0 = mkOuter(6, y)
    val r = f676(@Exclusive o0, x, y)
    return comb(r, dOuter(@Borrow o0), 1)
}
fun f682(@Unique p0: Outer, x: Int, y: Int): Int {
    var h = 1
    p0.left.list = null
    p0.right = null
    h = comb(h, 1, dList(null))
    h = comb(h, push(@Exclusive p0.left, p0.left.k), h)
    @Borrow var a1249: Acc? = (if (lim(4) < lim(8)) p0.left.item else p0.right?.item)
    return h
}
fun w682(x: Int, y: Int): Int {
    val r = f682(mkOuter(6, y), x, y)
    return r
}
fun f686(@Unique p0: Box, @Exclusive p1: Outer, @Exclusive p2: Node?, x: Int, y: Int): Int {
    var h = 1
    @Exclusive val a1256: Acc? = p0.fixed
    h = comb(h, p0.k++, p0.k)
    p0.list = p0.list?.next
    h = comb(h, bumpAll(@Exclusive p2, y), 7)
    h = comb(h, -3, p0.fixed.n)
    return h
}
fun w686(x: Int, y: Int): Int {
    val o1 = mkOuter(6, y)
    val o2 = mkList(y % 5, x)
    val r = f686(mkBox(y, x), @Exclusive o1, @Exclusive o2, x, y)
    return comb(comb(r, dOuter(@Borrow o1), 1), dList(@Borrow o2), 1)
}
fun f689(@Unique p0: Acc?, @Unique p1: Node?, x: Int, y: Int): Int {
    var h = 1
    var i1260 = 0
    while (i1260 < 1) {
        decreases { 5 - i1260 }
        i1260++
        @Borrow val a1261: Acc = (p0 ?: return h)
        if (p1 != null) break
    }
    h = comb(h, accBox(@Exclusive p0, Box(mkAcc(7), mkAcc(8), null, 11)), 1)
    return h
}
fun w689(x: Int, y: Int): Int {
    val r = f689((if (y % 2 == 0) mkAcc(x) else null), mkList(6 % 5, y), x, y)
    return r
}
fun f2013(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    val v0: Acc? = null
    @Borrow val v1: Acc? = v0
    h = comb(h, dAcc(@Borrow v1), 1)
    h = comb(h, dAcc(@Borrow v1), 5)
    h = comb(h, dAcc(@Borrow a.item), 2)
    h = comb(h, dAcc(@Borrow v0), 4)
    h = comb(h, dAcc(@Borrow v1), 1)
    return h
}
fun w2013(x: Int, y: Int): Int {
    val r = f2013(mkBox(x, y), x, y)
    return r
}
fun f2018(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    var v0: Node? = a.list?.next
    if (v0 != null) v0.v = 12
    var v1: Node? = Node(9, Node(6, null))
    a.list = null
    @Borrow var v2: Node? = v0
    a.list = a.list
    h = comb(h, dList(@Borrow v1), 3)
    return h
}
fun w2018(x: Int, y: Int): Int {
    val r = f2018(mkBox(x, y), x, y)
    return r
}
fun f2028(@Unique a: Box, @Unique b: Box, x: Int, y: Int): Int {
    var h = 1
    var v0: Acc? = a.item
    if (lim(x) % 2 == 0) { h = comb(h, dAcc(@Borrow v0), 3); h = comb(h, dAcc(@Borrow v0), 1) }
    @Borrow var v1: Acc? = b.item
    h = comb(h, dAcc(@Borrow v0), 4)
    h = comb(h, dAcc(@Borrow v0), 1)
    return h
}
fun w2028(x: Int, y: Int): Int {
    val r = f2028(mkBox(x, y), mkBox(y, x), x, y)
    return r
}
fun f2055(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Node? = a.list
    @Borrow var v1: Node? = a.list?.next
    v1 = v0?.next
    h = comb(h, dList(@Borrow v1), 5)
    h = comb(h, dList(@Borrow v0), 1)
    return h
}
fun w2055(x: Int, y: Int): Int {
    val r = f2055(mkBox(x, y), x, y)
    return r
}
fun f2062(@Exclusive a: Box, x: Int, y: Int): Int {
    var h = 1
    var v0: Node? = Node(3, Node(6, null))
    @Exclusive val v1: Node? = v0
    h = comb(h, dList(@Borrow v1), 4)
    h = comb(h, dList(@Borrow v1), 5)
    h = comb(h, dList(@Borrow a.list), 4)
    h = comb(h, dList(@Borrow v1), 3)
    h = comb(h, dList(@Borrow v0), 4)
    return h
}
fun w2062(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val r = f2062(@Exclusive o0, x, y)
    return comb(r, dBox(@Borrow o0), 1)
}
fun f2079(@Unique a: Box, @Exclusive b: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    @Borrow var v1: Acc? = a.item
    h = comb(h, dAcc(@Borrow v0), 1)
    v1 = v0
    v0 = Acc(1)
    h = comb(h, dAcc(@Borrow v1), 4)
    return h
}
fun w2079(x: Int, y: Int): Int {
    val o1 = mkBox(y, x)
    val r = f2079(mkBox(x, y), @Exclusive o1, x, y)
    return comb(r, dBox(@Borrow o1), 1)
}
fun f2101(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Node? = a.list
    @Borrow var v1: Node? = v0
    v0 = v0?.next
    v1 = v0?.next
    v1 = v0
    h = comb(h, dList(@Borrow v0), 4)
    return h
}
fun w2101(x: Int, y: Int): Int {
    val r = f2101(mkBox(x, y), x, y)
    return r
}
fun f2115(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    var v1: Acc? = Acc(6)
    v0 = a.item
    if (v1 != null) v1.n = 31
    v0 = v1
    h = comb(h, dAcc(@Borrow v1), 1)
    h = comb(h, dAcc(@Borrow v0), 1)
    return h
}
fun w2115(x: Int, y: Int): Int {
    val r = f2115(mkBox(x, y), x, y)
    return r
}
fun f2134(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Node? = null
    @Borrow var v1: Node? = v0?.next
    @Borrow var v2: Node? = a.list
    @Borrow var v3: Node? = v0
    v0 = a.list
    h = comb(h, dList(@Borrow v1), 3)
    return h
}
fun w2134(x: Int, y: Int): Int {
    val r = f2134(mkBox(x, y), x, y)
    return r
}
fun f2142(@Unique a: Box, @Unique b: Box, x: Int, y: Int): Int {
    var h = 1
    var v0: Node? = Node(3, Node(6, null))
    h = comb(h, dList(@Borrow v0), 3)
    @Borrow val v1: Node? = a.list
    h = comb(h, dList(@Borrow b.list), 4)
    a.list = Node(3, null)
    h = comb(h, dList(@Borrow v0), 2)
    return h
}
fun w2142(x: Int, y: Int): Int {
    val r = f2142(mkBox(x, y), mkBox(y, x), x, y)
    return r
}
fun f2227(@Exclusive a: Box, @Exclusive b: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    @Borrow var v1: Acc? = a.item
    for (i in 0 until 2) { h = comb(h, dAcc(@Borrow b.item), 4); h = comb(h, dAcc(@Borrow v1), 5) }
    h = comb(h, dAcc(@Borrow v0), 4)
    return h
}
fun w2227(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val o1 = mkBox(y, x)
    val r = f2227(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, dBox(@Borrow o0), 1), dBox(@Borrow o1), 1)
}
fun f2233(@Unique a: Box, @Unique b: Box, x: Int, y: Int): Int {
    var h = 1
    @Exclusive val v0: Node? = b.list
    val v1: Node? = null
    h = comb(h, dList(@Borrow v0), 1)
    h = comb(h, dList(@Borrow v1), 2)
    h = comb(h, dList(@Borrow v0), 1)
    return h
}
fun w2233(x: Int, y: Int): Int {
    val r = f2233(mkBox(x, y), mkBox(y, x), x, y)
    return r
}
fun f2240(@Unique a: Box, @Unique b: Box, x: Int, y: Int): Int {
    var h = 1
    var v0: Acc? = Acc(7)
    var v1: Acc? = Acc(6)
    @Borrow val v2: Acc? = b.item
    h = comb(h, dAcc(@Borrow v1), 4)
    h = comb(h, dAcc(@Borrow v2), 2)
    h = comb(h, dAcc(@Borrow b.item), 4)
    h = comb(h, dAcc(@Borrow v1), 1)
    h = comb(h, dAcc(@Borrow v0), 3)
    return h
}
fun w2240(x: Int, y: Int): Int {
    val r = f2240(mkBox(x, y), mkBox(y, x), x, y)
    return r
}
fun f2249(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    h = comb(h, dAcc(@Borrow v0), 1)
    @Borrow val v1: Acc? = v0
    h = comb(h, dAcc(@Borrow v1), 3)
    h = comb(h, dAcc(@Borrow a.item), 1)
    h = comb(h, dAcc(@Borrow v0), 3)
    return h
}
fun w2249(x: Int, y: Int): Int {
    val r = f2249(mkBox(x, y), x, y)
    return r
}
fun f2263(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Exclusive val v0: Node? = a.list
    val v1: Node? = Node(9, null)
    h = comb(h, dList(@Borrow v1), 4)
    h = comb(h, dList(@Borrow v1), 4)
    h = comb(h, dList(@Borrow v0), 3)
    return h
}
fun w2263(x: Int, y: Int): Int {
    val r = f2263(mkBox(x, y), x, y)
    return r
}
fun f2290(@Exclusive a: Box, @Unique b: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = b.item
    @Borrow var v1: Acc? = b.item
    h = comb(h, dAcc(@Borrow v0), 2)
    h = comb(h, dAcc(@Borrow v0), 1)
    h = comb(h, dAcc(@Borrow v1), 2)
    h = comb(h, dAcc(@Borrow v0), 3)
    return h
}
fun w2290(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val r = f2290(@Exclusive o0, mkBox(y, x), x, y)
    return comb(r, dBox(@Borrow o0), 1)
}
fun f2344(@Exclusive a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    @Borrow var v1: Acc? = a.item
    v1 = a.item
    @Borrow var v2: Acc? = a.item
    h = comb(h, dAcc(@Borrow v1), 5)
    h = comb(h, dAcc(@Borrow v2), 1)
    h = comb(h, dAcc(@Borrow v2), 5)
    h = comb(h, dAcc(@Borrow v0), 5)
    return h
}
fun w2344(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val r = f2344(@Exclusive o0, x, y)
    return comb(r, dBox(@Borrow o0), 1)
}
fun f2349(@Exclusive a: Box, x: Int, y: Int): Int {
    var h = 1
    var v0: Node? = Node(9, Node(6, null))
    @Borrow var v1: Node? = v0?.next
    if (lim(h) % 2 == 0) { h = comb(h, dList(@Borrow a.list), 4) }
    h = comb(h, dList(@Borrow v0), 5)
    return h
}
fun w2349(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val r = f2349(@Exclusive o0, x, y)
    return comb(r, dBox(@Borrow o0), 1)
}
fun f2409(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    var v0: Acc? = Acc(2)
    @Exclusive val v1: Acc? = v0
    h = comb(h, dAcc(@Borrow v1), 1)
    h = comb(h, dAcc(@Borrow a.item), 5)
    h = comb(h, dAcc(@Borrow v0), 1)
    return h
}
fun w2409(x: Int, y: Int): Int {
    val r = f2409(mkBox(x, y), x, y)
    return r
}
fun f2423(@Exclusive a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    @Borrow val v1: Acc? = a.item
    if (lim(y) % 2 == 0) { h = comb(h, dAcc(@Borrow a.item), 5); h = comb(h, dAcc(@Borrow v1), 3) }
    h = comb(h, dAcc(@Borrow v0), 4)
    h = comb(h, dAcc(@Borrow v1), 5)
    return h
}
fun w2423(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val r = f2423(@Exclusive o0, x, y)
    return comb(r, dBox(@Borrow o0), 1)
}
fun f2429(@Exclusive a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Node? = a.list
    @Borrow var v1: Node? = a.list
    h = comb(h, dList(@Borrow v0), 3)
    h = comb(h, dList(@Borrow v0), 3)
    h = comb(h, dList(@Borrow v1), 5)
    h = comb(h, dList(@Borrow v0), 5)
    return h
}
fun w2429(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val r = f2429(@Exclusive o0, x, y)
    return comb(r, dBox(@Borrow o0), 1)
}
fun f2430(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    @Borrow var v1: Acc? = v0
    @Borrow var v2: Acc? = v0
    var v3: Acc? = Acc(2)
    h = comb(h, dAcc(@Borrow v1), 2)
    h = comb(h, dAcc(@Borrow a.item), 5)
    h = comb(h, dAcc(@Borrow v1), 5)
    h = comb(h, dAcc(@Borrow v0), 2)
    h = comb(h, dAcc(@Borrow v2), 5)
    return h
}
fun w2430(x: Int, y: Int): Int {
    val r = f2430(mkBox(x, y), x, y)
    return r
}
fun f2459(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    @Borrow var v1: Acc? = v0
    v1 = v0
    h = comb(h, dAcc(@Borrow a.item), 3)
    h = comb(h, dAcc(@Borrow v1), 2)
    return h
}
fun w2459(x: Int, y: Int): Int {
    val r = f2459(mkBox(x, y), x, y)
    return r
}
fun f2504(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow val v0: Acc? = a.item
    @Borrow var v1: Acc? = v0
    @Borrow var v2: Acc? = v1
    h = comb(h, dAcc(@Borrow a.item), 3)
    h = comb(h, dAcc(@Borrow a.item), 2)
    h = comb(h, dAcc(@Borrow v2), 3)
    return h
}
fun w2504(x: Int, y: Int): Int {
    val r = f2504(mkBox(x, y), x, y)
    return r
}
fun f2517(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    @Borrow val v1: Acc? = a.item
    @Borrow val v2: Acc? = v0
    @Borrow var v3: Acc? = a.item
    v3 = v0
    h = comb(h, dAcc(@Borrow v3), 5)
    h = comb(h, dAcc(@Borrow v2), 3)
    h = comb(h, dAcc(@Borrow v1), 3)
    return h
}
fun w2517(x: Int, y: Int): Int {
    val r = f2517(mkBox(x, y), x, y)
    return r
}
fun f2542(@Exclusive a: Box, @Exclusive b: Box, x: Int, y: Int): Int {
    var h = 1
    var v0: Node? = Node(4, null)
    @Borrow var v1: Node? = v0?.next
    @Borrow var v2: Node? = v0
    val v3: Node? = Node(5, Node(6, null))
    h = comb(h, dList(@Borrow v1), 3)
    v2 = v3?.next
    h = comb(h, dList(@Borrow v1), 5)
    h = comb(h, dList(@Borrow v0), 5)
    h = comb(h, dList(@Borrow v2), 3)
    h = comb(h, dList(@Borrow v3), 5)
    return h
}
fun w2542(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val o1 = mkBox(y, x)
    val r = f2542(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, dBox(@Borrow o0), 1), dBox(@Borrow o1), 1)
}
fun f2567(@Unique a: Box, @Unique b: Box, x: Int, y: Int): Int {
    var h = 1
    var v0: Acc? = Acc(9)
    for (i in 0 until 2) { if (v0 != null) v0.n = 22 }
    @Borrow var v1: Acc? = v0
    h = comb(h, dAcc(@Borrow v1), 5)
    v1 = Acc(1)
    a.item = b.item
    h = comb(h, dAcc(@Borrow v0), 5)
    h = comb(h, dAcc(@Borrow v1), 1)
    return h
}
fun w2567(x: Int, y: Int): Int {
    val r = f2567(mkBox(x, y), mkBox(y, x), x, y)
    return r
}
fun f2586(@Exclusive a: Box, @Exclusive b: Box, x: Int, y: Int): Int {
    var h = 1
    var v0: Acc? = Acc(5)
    @Borrow var v1: Acc? = b.item
    if (lim(h) % 2 == 0) { v0 = Acc(8); if (v0 != null) v0.n = 29 }
    h = comb(h, dAcc(@Borrow v0), 5)
    h = comb(h, dAcc(@Borrow v1), 5)
    return h
}
fun w2586(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val o1 = mkBox(y, x)
    val r = f2586(@Exclusive o0, @Exclusive o1, x, y)
    return comb(comb(r, dBox(@Borrow o0), 1), dBox(@Borrow o1), 1)
}
fun f2615(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow val v0: Acc? = a.item
    @Borrow var v1: Acc? = a.item
    h = comb(h, dAcc(@Borrow v0), 1)
    h = comb(h, dAcc(@Borrow v1), 5)
    h = comb(h, dAcc(@Borrow v0), 3)
    h = comb(h, dAcc(@Borrow v1), 3)
    return h
}
fun w2615(x: Int, y: Int): Int {
    val r = f2615(mkBox(x, y), x, y)
    return r
}
fun f2624(@Unique a: Box, @Unique b: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    @Borrow var v1: Acc? = v0
    b.item = Acc(5)
    h = comb(h, dAcc(@Borrow a.item), 1)
    h = comb(h, dAcc(@Borrow v1), 1)
    return h
}
fun w2624(x: Int, y: Int): Int {
    val r = f2624(mkBox(x, y), mkBox(y, x), x, y)
    return r
}
fun f2637(@Exclusive a: Box, @Unique b: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    h = comb(h, dAcc(@Borrow v0), 3)
    @Borrow var v1: Acc? = v0
    @Borrow var v2: Acc? = a.item
    h = comb(h, dAcc(@Borrow v1), 3)
    h = comb(h, dAcc(@Borrow v2), 3)
    for (i in 0 until 2) { h = comb(h, dAcc(@Borrow v2), 5) }
    h = comb(h, dAcc(@Borrow v2), 5)
    return h
}
fun w2637(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val r = f2637(@Exclusive o0, mkBox(y, x), x, y)
    return comb(r, dBox(@Borrow o0), 1)
}
fun f2688(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Node? = a.list
    @Borrow var v1: Node? = v0
    h = comb(h, dList(@Borrow v1), 5)
    for (i in 0 until 2) { v0 = a.list }
    h = comb(h, dList(@Borrow v0), 2)
    h = comb(h, dList(@Borrow v1), 1)
    return h
}
fun w2688(x: Int, y: Int): Int {
    val r = f2688(mkBox(x, y), x, y)
    return r
}
fun f2750(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    var v0: Acc? = null
    if (v0 != null) v0.n = 39
    @Borrow var v1: Acc? = a.item
    h = comb(h, dAcc(@Borrow a.item), 4)
    h = comb(h, dAcc(@Borrow v0), 4)
    if (v0 != null) v0.n = 36
    h = comb(h, dAcc(@Borrow v0), 1)
    h = comb(h, dAcc(@Borrow v1), 2)
    return h
}
fun w2750(x: Int, y: Int): Int {
    val r = f2750(mkBox(x, y), x, y)
    return r
}
fun f2766(@Exclusive a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    h = comb(h, dAcc(@Borrow v0), 4)
    @Borrow var v1: Acc? = v0
    @Borrow var v2: Acc? = v0
    h = comb(h, dAcc(@Borrow a.item), 4)
    h = comb(h, dAcc(@Borrow v1), 4)
    h = comb(h, dAcc(@Borrow v0), 4)
    h = comb(h, dAcc(@Borrow v2), 1)
    return h
}
fun w2766(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val r = f2766(@Exclusive o0, x, y)
    return comb(r, dBox(@Borrow o0), 1)
}
fun f2770(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    @Borrow var v1: Acc? = v0
    h = comb(h, dAcc(@Borrow v0), 3)
    h = comb(h, dAcc(@Borrow v0), 1)
    h = comb(h, dAcc(@Borrow v0), 2)
    h = comb(h, dAcc(@Borrow v1), 3)
    return h
}
fun w2770(x: Int, y: Int): Int {
    val r = f2770(mkBox(x, y), x, y)
    return r
}
fun f2778(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = null
    @Borrow var v1: Acc? = v0
    if (lim(h) % 2 == 0) { h = comb(h, dAcc(@Borrow a.item), 5) }
    for (i in 0 until 2) { h = comb(h, dAcc(@Borrow v1), 5) }
    a.item = a.item
    h = comb(h, dAcc(@Borrow v1), 5)
    h = comb(h, dAcc(@Borrow v0), 3)
    return h
}
fun w2778(x: Int, y: Int): Int {
    val r = f2778(mkBox(x, y), x, y)
    return r
}
fun f2800(@Exclusive a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    h = comb(h, dAcc(@Borrow a.item), 5)
    @Borrow var v1: Acc? = a.item
    if (lim(y) % 2 == 0) { h = comb(h, dAcc(@Borrow v0), 5) }
    h = comb(h, dAcc(@Borrow v0), 3)
    h = comb(h, dAcc(@Borrow v1), 1)
    return h
}
fun w2800(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val r = f2800(@Exclusive o0, x, y)
    return comb(r, dBox(@Borrow o0), 1)
}
fun f2824(@Unique a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    @Borrow var v1: Acc? = v0
    h = comb(h, dAcc(@Borrow v0), 4)
    @Borrow var v2: Acc? = a.item
    h = comb(h, dAcc(@Borrow a.item), 4)
    v2 = v1
    h = comb(h, dAcc(@Borrow v0), 2)
    return h
}
fun w2824(x: Int, y: Int): Int {
    val r = f2824(mkBox(x, y), x, y)
    return r
}
fun f2832(@Exclusive a: Box, x: Int, y: Int): Int {
    var h = 1
    @Borrow var v0: Acc? = a.item
    @Borrow var v1: Acc? = v0
    var v2: Acc? = Acc(2)
    h = comb(h, dAcc(@Borrow a.item), 5)
    h = comb(h, dAcc(@Borrow v2), 2)
    h = comb(h, dAcc(@Borrow v0), 2)
    h = comb(h, dAcc(@Borrow v1), 2)
    h = comb(h, dAcc(@Borrow v2), 3)
    return h
}
fun w2832(x: Int, y: Int): Int {
    val o0 = mkBox(x, y)
    val r = f2832(@Exclusive o0, x, y)
    return comb(r, dBox(@Borrow o0), 1)
}
fun f2839(@Unique a: Box, @Exclusive b: Box, x: Int, y: Int): Int {
    var h = 1
    var v0: Acc? = Acc(9)
    @Borrow var v1: Acc? = b.item
    val v2: Acc? = Acc(6)
    h = comb(h, dAcc(@Borrow a.item), 5)
    h = comb(h, dAcc(@Borrow v0), 2)
    h = comb(h, dAcc(@Borrow v1), 4)
    h = comb(h, dAcc(@Borrow v2), 4)
    h = comb(h, dAcc(@Borrow v0), 2)
    return h
}
fun w2839(x: Int, y: Int): Int {
    val o1 = mkBox(y, x)
    val r = f2839(mkBox(x, y), @Exclusive o1, x, y)
    return comb(r, dBox(@Borrow o1), 1)
}
