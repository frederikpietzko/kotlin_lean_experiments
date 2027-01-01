package bank.core
import korrekt.*

data class Node(val v: Int, val next: Node?)
fun len(l: Node?): Int { ensures { r: Int -> r >= 0 }; decreases { l }; if (l == null) return 0; val r = len(l.next); return if (r == Int.MAX_VALUE) r else r + 1 }
fun two(): Node? { ensures { r: Node? -> len(r) == 2 }; return Node(1, Node(2, null)) }
fun four(): Node? { ensures { r: Node? -> len(r) == 4 }; return Node(1, Node(2, Node(3, Node(4, null)))) }
fun fourBad(): Node? { ensures { r: Node? -> len(r) == 3 }; return Node(1, Node(2, Node(3, Node(4, null)))) }
fun cons(l: Node?): Node? { ensures { r: Node? -> len(l) == Int.MAX_VALUE || len(r) == len(l) + 1 }; return Node(0, l) }
fun wrong(l: Node?): Node? { ensures { r: Node? -> len(r) == 1 }; return Node(0, l) }
fun deep(l: Node?): Int { ensures { r: Int -> r == len(l) }; return if (l == null) 0 else if (l.next == null) 1 else len(l) }
fun sum(l: Node?): Long { decreases { l }; if (l == null) return 0L; val s = sum(l.next); return if (s > 1000000L || s < -1000000L) s else s + l.v.toLong() }
fun sumTwo(): Long { ensures { r: Long -> r == 3L }; return sum(Node(1, Node(2, null))) }
fun sumTwoBad(): Long { ensures { r: Long -> r == 4L }; return sum(Node(1, Node(2, null))) }
fun lenLocal(): Int { ensures { r: Int -> r == 2 }; val a = Node(2, null); val b = Node(1, a); return len(b) }
fun lenCopy(): Int { ensures { r: Int -> r == 1 }; val a = Node(2, Node(3, null)); return len(a.copy(next = null)) }
fun noDecrease(l: Node?): Int { decreases { l }; if (l == null) return 0; return noDecrease(l) }
fun wrongWay(l: Node?): Int { decreases { l }; if (l == null) return 0; return wrongWay(Node(0, l)) }
