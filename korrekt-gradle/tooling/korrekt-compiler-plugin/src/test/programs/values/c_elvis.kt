package bank.core
import korrekt.*

data class Node(val v: Int, val next: Node?)
fun second(x: Node): Int { ensures { r: Int -> x.next == null || r == x.next.v }; val n = x.next ?: return 0; return n.v }
fun secondBad(x: Node): Int { ensures { r: Int -> r == 0 }; val n = x.next ?: return 0; return n.v }
fun orZero(x: Int?): Int { ensures { r: Int -> (x == null && r == 0) || (x != null && r == x) }; return x ?: 0 }
fun orZeroBad(x: Int?): Int { ensures { r: Int -> r == 0 }; return x ?: 0 }
fun orThrow(x: Int?): Int { requires { x != null }; ensures { r: Int -> r == x }; return x ?: throw IllegalStateException() }
fun orThrowBad(x: Int?): Int { return x ?: throw IllegalStateException() }
