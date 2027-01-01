package bank.core
import korrekt.*

data class Node(val v: Int, val next: Node?)
fun second(x: Node): Int { ensures { r: Int -> r >= 0 }; val n = x.next?.v; return if (n == null || n < 0) 0 else n }
