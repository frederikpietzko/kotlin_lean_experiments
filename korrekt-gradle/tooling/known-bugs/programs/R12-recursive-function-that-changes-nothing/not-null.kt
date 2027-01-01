package kb.r12
import korrekt.*

class Node(val id: Int, var next: Node?) { var n: Int = 0 }

// TRUE on the JVM: program.kt with a parameter that is not null. use() is 0 at the first call.
fun visit(@Exclusive node: Node) {
    decreases { node }
    val more = node.next != null
    if (more) visit(@Exclusive node.next!!)
}

class Keeper {
    private val node: Node = Node(1, null)
    private var calls: Int = 0

    @Exclusive fun use(): Int {
        ensures { r: Int -> r == old(calls) }
        val before = calls
        visit(@Exclusive node)
        if (calls < 1000) calls++
        return before
    }
}
