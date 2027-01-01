package bank.core
import korrekt.*

// A class that contains itself and whose init check calls a recursive function over it (the templates inv-loop.*.vpr).
data class Node(val v: Int, val next: Node?) { init { require(len(next) < 1000) } }
fun len(l: Node?): Int { ensures { r: Int -> r >= 0 }; decreases { l }; if (l == null) return 0; val r = len(l.next); return if (r == Int.MAX_VALUE) r else r + 1 }
fun head(n: Node): Int { ensures { r: Int -> r == n.v }; return n.v }
fun wrong(n: Node): Int { ensures { r: Int -> r == 0 }; return n.v }
fun second(n: Node): Int { ensures { r: Int -> r < 1000 }; return len(n.next) }
fun secondBad(n: Node): Int { ensures { r: Int -> r < 999 }; return len(n.next) }
fun third(n: Node): Int { requires { n.next != null }; ensures { r: Int -> r < 1000 }; val m = n.next; if (m == null) return 0; return len(m.next) }
fun thirdBad(n: Node): Int { requires { n.next != null }; ensures { r: Int -> r < 998 }; val m = n.next; if (m == null) return 0; return len(m.next) }
fun mkBad(n: Node): Node { return Node(0, n) }
fun mkOk(): Node { return Node(0, Node(1, null)) }
fun mkNull(): Node { return Node(0, null) }
fun whole(n: Node): Int { ensures { r: Int -> r <= 1000 }; return len(n) }
fun wholeBad(n: Node): Int { ensures { r: Int -> r < 1000 }; return len(n) }
