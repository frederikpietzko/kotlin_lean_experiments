package bank.core
import korrekt.*

// An init check that calls a recursive function over another class. (The templates inv-loop.*.vpr have the class itself in the
// function; the subset check refuses that, see c_invself.kt.)
data class Node(val v: Int, val next: Node?)
fun len(l: Node?): Int { ensures { r: Int -> r >= 0 }; decreases { l }; if (l == null) return 0; val r = len(l.next); return if (r == Int.MAX_VALUE) r else r + 1 }
data class Short(val list: Node?) { init { require(len(list) < 1000) } }
fun second(s: Short): Int { ensures { r: Int -> r < 1000 }; return len(s.list) }
fun secondBad(s: Short): Int { ensures { r: Int -> r < 999 }; return len(s.list) }
fun third(s: Short): Int { ensures { r: Int -> r < 1000 }; val l = s.list; if (l == null) return 0; return len(l.next) }
fun thirdBad(s: Short): Int { ensures { r: Int -> r < 998 }; val l = s.list; if (l == null) return 0; return len(l.next) }
fun mk(): Short { return Short(Node(1, Node(2, null))) }
fun mkNull(): Short { return Short(null) }
fun mkBad(l: Node?): Short { return Short(l) }
fun mkConsBad(s: Short): Short { return Short(Node(0, s.list)) }
fun tail(s: Short): Short { val l = s.list; if (l == null) return s; return Short(l.next) }
fun mkIf(l: Node?): Short { return if (len(l) < 1000) Short(l) else Short(null) }
