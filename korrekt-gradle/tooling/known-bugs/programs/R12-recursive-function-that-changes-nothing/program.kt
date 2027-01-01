package kb.r12
import korrekt.*

class Node(val id: Int, var next: Node?) { var n: Int = 0 }

// TRUE on the JVM: walk is lent the list for changing, goes over it, and changes nothing. It has no claim but the one that korrekt
// adds: every part of the list is as it was. use() is 0 at the first call, 1 at the second, and the list is as it was.
fun walk(@Exclusive list: Node?) {
    decreases { list }
    if (list == null) return
    walk(@Exclusive list.next)
}

class Holder {
    private val list: Node? = Node(1, Node(2, null))
    private var calls: Int = 0

    @Exclusive fun use(): Int {
        ensures { r: Int -> r == old(calls) }
        val before = calls
        walk(@Exclusive list)
        if (calls < 1000) calls++
        return before
    }
}
