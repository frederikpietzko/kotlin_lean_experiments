package kb.r12
import korrekt.*

class Node(val id: Int, var next: Node?) { var n: Int = 0 }

fun clear(@Exclusive list: Node?) {
    decreases { list }
    if (list == null) return
    list.n = 0
    clear(@Exclusive list.next)
}

// FALSE on the JVM: made() is 0, because clear writes 0 into every element.
fun made(): Int {
    ensures { r: Int -> r == 5 }
    val list = Node(1, null)
    list.n = 5
    clear(@Exclusive list)
    return list.n
}
