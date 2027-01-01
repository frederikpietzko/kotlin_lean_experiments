package kb.c14
import korrekt.*

data class Link(val v: Int, val next: Link?)

// TRUE on the JVM: 1 exactly if x and x.next are there.
fun hasNext(x: Link?): Int { ensures { r: Int -> (x?.next == null) || r == 1 }; return if (x != null && x.next != null) 1 else 0 }
// FALSE on the JVM for hasNextWrong(Link(1, Link(2, null))): x?.next is not null there.
fun hasNextWrong(x: Link?): Int { ensures { r: Int -> x?.next == null }; return 0 }
