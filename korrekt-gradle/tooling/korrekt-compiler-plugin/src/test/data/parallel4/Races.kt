package bank.core

import korrekt.*

// More halves that would get into each other's way, or that hand out one object twice. Every line with "// !" has to be reported.

class Counter(val id: Int, var count: Int) { val twice: Boolean get() = count > 5; @Borrow fun big(): Boolean = count > 9; @Exclusive fun up() { if (count < 9) count++ } }
@Exclusive fun Counter.inc() { if (count < 1000) count++ }
class Pair2(val left: Counter, var right: Counter, var extra: Int) { val both: Boolean get() = left.count > right.count }
class Node(val id: Int, var next: Node?)
data class Money(var n: Int, val o: Counter)
fun one(): Int = 1
fun e01(@Exclusive p: Pair2, c: Boolean) { @Exclusive val r = if (c) p.left else p.right; parallel({ r.inc() }, { p.left.inc() }) } // ! @Exclusive needs exactly one existing object, but this is a ne
fun e02(@Exclusive p: Pair2): Boolean = parallel({ p.both }, { p.left.inc(); 1 }) { a, _ -> a } // ! both halves of 'parallel' use 'p.left': the first one reads it
fun e03(@Exclusive a: Counter): Boolean = parallel({ a.twice }, { a.inc(); 1 }) { x, _ -> x } // ! both halves of 'parallel' use 'a': the first one reads it in l
fun e04(@Exclusive a: Counter): Boolean = parallel({ a.up(); 1 }, { a.big() }) { _, x -> x } // ! both halves of 'parallel' use 'a': the first one changes it in
fun e05(@Exclusive a: Counter) { parallel(a::inc, a::inc) } // ! both halves of 'parallel' use 'a': the first one changes it in
fun e06(@Exclusive a: Counter) { parallel(a::up, { a.count = 1 }) } // ! both halves of 'parallel' use 'a.count': the first one reads i
fun e07(): Counter { val c = Counter(1, 1); return parallel({ c }, { c }) { x, _ -> x } }
fun e08(@Exclusive a: Counter) { parallel({ @Exclusive val x = a; x.inc() }, { a.inc() }) } // ! both halves of 'parallel' use 'a': the first one changes it in
internal inline fun bothOf(crossinline f: () -> Unit, crossinline g: () -> Unit) { parallel({ f() }, { g() }) }
fun e09(@Exclusive a: Counter) { bothOf({ a.inc() }, { a.inc() }) } // ! both halves of 'parallel' use 'a': the first one changes it in
fun e10(@Exclusive a: Counter, @Exclusive b: Counter) { bothOf({ a.inc() }, { b.inc() }) }
@Exclusive fun Node.cut() { decreases { this }; parallel({ next?.let { it.cut() } }, { next = null }) } // ! both halves of 'parallel' use 'this.next': the first one reads
fun e11(): Int { var n = 0; parallel({ 1.let { n = it } }, { one().also { if (it > n) one() } }); return n } // ! both halves of 'parallel' use 'n', which changes here, and the
fun e12(@Exclusive n: Node): Int = parallel({ n.next?.next = null; 1 }, { n.next?.next?.id ?: 0 }) { a, b -> if (a > b) a else b } // ! both halves of 'parallel' use 'n.next.next': the first one cha
fun e13(@Exclusive n: Node): Int = parallel({ n.next?.next = null; 1 }, { n.next?.id ?: 0 }) { a, b -> if (a > b) a else b }
fun e14(@Exclusive a: Money, @Borrow b: Money): Boolean = parallel({ a == b }, { a.o.inc(); 1 }) { x, _ -> x } // ! '==' asks whether this is the same object of bank.core.Money,
fun e15(@Exclusive a: Money): Money = parallel({ a.copy() }, { a.n = 1; 1 }) { x, _ -> x } // ! copy() would share the mutable object 'o' between the original
fun e16(@Exclusive a: Counter, @Exclusive b: Counter) { parallel({ a.count = b.count }, { b.count = a.count }) } // ! both halves of 'parallel' use 'a.count': the first one changes
fun e17(@Exclusive a: Counter) { a.let { x -> a.count.let { _ -> parallel({ x.inc() }, { a.inc() }) } } } // ! both halves of 'parallel' use 'a': the first one changes it in
fun e18(@Exclusive a: Counter) { with(a) { parallel({ inc() }, { a.inc() }) } } // ! both halves of 'parallel' use 'a': the first one changes it in
fun e19(@Exclusive a: Counter) { a.apply { parallel({ count = 1 }, { a.count = 2 }) } } // ! both halves of 'parallel' use 'a.count': the first one changes
fun e20(@Exclusive a: Counter): Int { var i = 0; while (i < 3) { invariant { i in 0..3 }; decreases { 3 - i }; parallel({ i++ }, { if (i < 3) a.inc() }) }; return i } // ! both halves of 'parallel' use 'i', which changes here, and the
fun e21(@Exclusive a: Counter, @Exclusive b: Counter): Int { var i = 0; while (i < 3) { invariant { i in 0..3 }; decreases { 3 - i }; parallel({ i++ }, { if (a.count < 3) b.inc() }) }; return i }
fun e23(@Exclusive a: Counter): Int { val n = a.count; val f: @Portable () -> Int = { n }; return parallel({ f() }, { a.inc(); 1 }) { x, _ -> x } }
fun e24(@Exclusive p: Pair2) { parallel({ p.right.let { it.inc() } }, { p.right.takeIf { it.big() }?.up() }) } // ! this object can only be looked at here, because it comes from
fun e25(@Exclusive p: Pair2) { parallel({ p.left.inc() }, { p.right.inc(); p.extra = 3 }) }
fun e26(@Exclusive p: Pair2) { parallel({ when { p.extra > 3 -> p.left.inc(); else -> {} } }, { p.extra = 2 }) } // ! both halves of 'parallel' use 'p.extra': the first one reads i
fun e27(@Unique n: Node): Int { val m = n; return parallel({ m.id }, { m.next = null; 1 }) { a, b -> if (a > b) a else b } }
fun e28(@Exclusive a: Counter) { parallel({ parallel({ one() }, { a.inc() }) }, { parallel({ a.inc() }, { one() }) }) } // ! both halves of 'parallel' use 'a': the first one changes it in
fun e29(@Exclusive a: Counter): Int { var n = 0; parallel({ parallel({ n = 1 }, { one() }) }, { if (n > 0) a.inc() }); return n } // ! both halves of 'parallel' use 'n', which changes here, and the
fun e30(@Exclusive p: Pair2) { @Exclusive val l = p.left; @Exclusive val r = p.right; parallel({ l.inc() }, { r.inc() }) }
fun e31(@Exclusive p: Pair2) { @Exclusive val l = p.left; parallel({ l.inc() }, { p.right = Counter(1, 1) }) }
fun e32(@Exclusive p: Pair2) { @Exclusive val r = p.right; parallel({ r.inc() }, { p.right = Counter(1, 1) }) } // ! both halves of 'parallel' use 'p.right': the first one reads i
fun e33(@Exclusive p: Pair2) { parallel({ p.right.inc() }, { p.right.id.let { n -> if (n > 1) one() } }) } // ! both halves of 'parallel' use 'p.right.id': the first one chan
fun f01(): Pair2 { val c = Counter(1, 1); return parallel({ c }, { c }) { x, y -> Pair2(x, y, 1) } } // ! 'c' was handed over
fun f02(): Pair2 { val c = Counter(1, 1); return parallel({ c }, { 1 }) { x, y -> Pair2(x, c, y) } } // ! 'c' was handed over
fun f03(@Unique c: Counter): Pair2 { return parallel({ c }, { one() }) { x, y -> Pair2(x, c, y) } } // ! 'c' was handed over
fun f04(@Exclusive c: Counter): Counter = parallel({ c }, { 1 }) { x, _ -> x } // ! 'c' is only borrowed, so it cannot be stored, returned or hand
fun f05(@Unique c: Counter): Counter { val d = parallel({ c }, { c }) { x, _ -> x }; d.inc(); c.inc(); return d } // ! 'd' took 'c' over
fun f06(@Exclusive p: Pair2): Counter = parallel({ p.left }, { 1 }) { x, _ -> x } // ! 'p' goes back to the caller here, but 'p.left' was handed over
fun f08(@Exclusive p: Pair2) { parallel({ Counter(5, 5) }, { Counter(6, 6) }) { x, y -> p.right = x; y.inc() } }
fun f09(@Exclusive p: Pair2) { val c = Counter(1, 1); parallel({ p.right = c }, { one() }); c.inc() } // ! 'c' was handed over
fun f10(@Exclusive p: Pair2, @Exclusive q: Pair2) { val c = Counter(1, 1); parallel({ p.right = c }, { q.right = c }) } // ! 'c' was handed over
fun f11(@Exclusive p: Pair2, @Exclusive q: Pair2, b: Boolean) { val c = Counter(1, 1); parallel({ if (b) p.right = c }, { if (!b) q.right = c }) } // ! 'c' was handed over
fun f12(@Unique n: Node): Node = parallel({ n }, { n.next }) { a, b -> a.next = Node(3, b); a }
