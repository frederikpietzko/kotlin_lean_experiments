package kb.c16
import korrekt.*

data class Node(val v: Int, val next: Node?)

// TRUE on the JVM: last(Node(1, Node(2, Node(7, null)))) is 7.
fun last(l: Node): Int { decreases { l }; val n = l.next; return if (n == null) l.v else last(n) }
fun lastOf(): Int { ensures { r: Int -> r == 7 }; return last(Node(1, Node(2, Node(7, null)))) }
