package bank.core

import korrekt.*

// Halves that would get into each other's way. Every line with "// !" has to be reported.

class Counter(val id: Int, var count: Int)
@Exclusive fun Counter.inc() { if (count < 1000) count++ }
@Borrow fun Counter.get(): Int = count
class Pair2(val left: Counter, var right: Counter, var extra: Int)
class Node(val id: Int, var next: Node?)
fun one(): Int = 1

fun same(@Exclusive a: Counter) { parallel({ a.inc() }, { a.inc() }) } // ! both halves of 'parallel' use 'a'
fun readWrite(@Exclusive a: Counter): Int { return parallel({ a.count }, { a.inc(); 1 }) { x, y -> if (x > y) 1 else 2 } } // ! the first one reads it
fun writeRead(@Exclusive a: Counter): Int { return parallel({ a.inc(); 1 }, { a.count }) { x, y -> if (x > y) 1 else 2 } } // ! the second one reads it
fun setter(@Exclusive a: Counter) { parallel({ a.count = 1 }, { a.count = 2 }) } // ! both halves of 'parallel' use 'a.count'
fun whole(@Exclusive p: Pair2) { parallel({ change(@Exclusive p) }, { p.left.inc() }) } // ! both halves of 'parallel' use 'p.left'
fun change(@Exclusive p: Pair2) { p.extra = 1 }
fun part(@Exclusive p: Pair2) { parallel({ p.right = Counter(1, 1) }, { p.right.inc() }) } // ! both halves of 'parallel' use 'p.right'
fun part2(@Exclusive p: Pair2): Int { return parallel({ p.right.id }, { p.right = Counter(1, 1); 1 }) { a, b -> if (a > b) 1 else 2 } } // ! both halves of 'parallel' use 'p.right.id'
fun borrowed(@Exclusive p: Pair2) { @Exclusive val r = p.right; parallel({ r.inc() }, { if (p.right.get() > 1) p.left.inc() }) } // ! both halves of 'parallel' use 'p.right'
fun looked(@Exclusive p: Pair2, c: Boolean): Int { @Borrow val r = if (c) p.left else p.right; val n = r.count; return parallel({ r.count }, { p.left.inc(); n }) { a, b -> if (a > b) 1 else 2 } } // ! both halves of 'parallel' use 'p.left'
fun variable(): Int { var n = 0; parallel({ n = 1 }, { n = 2 }); return n } // ! both halves of 'parallel' use 'n'
fun variable2(): Int { var n = 0; var m = 0; parallel({ n = 1 }, { m = n }); return m } // ! both halves of 'parallel' use 'n'
fun variable3(): Int { var n = 0; var m = 0; parallel({ m = n }, { n = 1 }); return m } // ! both halves of 'parallel' use 'n'
fun objects(): Int { var c = Counter(1, 1); parallel({ c = Counter(2, 2) }, { c.inc() }); return c.count } // ! both halves of 'parallel' use 'c'
fun nested(@Exclusive a: Counter, @Exclusive b: Counter) { parallel({ parallel({ a.inc() }, { b.inc() }) }, { b.inc() }) } // ! both halves of 'parallel' use 'b'
fun inLoop(@Exclusive a: Counter) { parallel({ repeat(3) { a.inc() } }, { for (i in 0 until 3) { if (i == 2) a.inc() } }) } // ! both halves of 'parallel' use 'a'
fun moved(): Pair2 { val c = Counter(1, 1); return parallel({ Pair2(c, Counter(2, 2), 1) }, { c.count }) { p, _ -> p } } // ! 'c' was handed over
fun moved2(@Unique n: Node): Node { return parallel({ n.next == null }, { val m = Node(1, n); m }) { _, m -> m } } // ! both halves of 'parallel' use 'n.next'
fun aliased(@Exclusive p: Pair2) { p.left.let { l -> parallel({ l.inc() }, { p.left.inc() }) } } // ! both halves of 'parallel' use 'p.left'
fun borrowVar(@Borrow a: Counter, @Borrow b: Counter): Int { @Borrow var r = a; return parallel({ r = b; 1 }, { r.count }) { x, y -> if (x > y) 1 else 2 } } // ! both halves of 'parallel' use 'r'
fun borrowVar2(@Borrow a: Counter, @Borrow b: Counter): Int { @Borrow var r = a; return parallel({ r.id }, { r = b; 1 }) { x, y -> if (x > y) 1 else 2 } } // ! both halves of 'parallel' use 'r'
fun borrowVar3(@Borrow a: Counter, @Borrow b: Counter): Int { @Borrow var r = a; parallel({ r = b }, { r = a }); return r.count } // ! both halves of 'parallel' use 'r'
fun inValue(): Int { var n = 0; var f = { 1 }; parallel({ f = { 2 } }, { n = 3 }); return if (f() == n) 1 else 2 }
fun functionVar(): Int { var f: @Portable () -> Int = { 1 }; return parallel({ f = { 2 }; 1 }, { f() }) { a, b -> if (a > b) a else b } } // ! both halves of 'parallel' use 'f'
fun nulls(@Exclusive n: Node?): Int { var k = 0; parallel({ if (n != null) n.next = null }, { if (n == null) k = 1 }); return k }
fun nulls2(@Exclusive n: Node): Int { var k = 0; parallel({ n.next = null }, { if (n.next == null) k = 1 }); return k } // ! both halves of 'parallel' use 'n.next'
fun newObject(): Int { var c = Counter(1, 1); return parallel({ c = Counter(2, 2); 1 }, { c.id }) { a, b -> if (a > b) a else b } } // ! both halves of 'parallel' use 'c.id'
fun newPart(@Exclusive p: Pair2): Int { return parallel({ p.left.id }, { p.right = Counter(2, 2); 1 }) { a, b -> if (a > b) 1 else 2 } }
