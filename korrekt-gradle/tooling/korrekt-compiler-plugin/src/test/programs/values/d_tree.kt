package bank.core
import korrekt.*

sealed class Tree
data object Leaf : Tree()
data class Fork(val left: Tree, val v: Int, val right: Tree) : Tree()

fun count(t: Tree): Int {
    ensures { r: Int -> r >= 0 }
    decreases { t }
    return when (t) {
        is Leaf -> 0
        is Fork -> { val a = count(t.left); val b = count(t.right); if (a > 1000 || b > 1000) 2001 else a + b + 1 }
    }
}
fun one(): Tree { ensures { r: Tree -> count(r) == 1 }; return Fork(Leaf, 1, Leaf) }
fun three(): Tree { ensures { r: Tree -> count(r) == 3 }; return Fork(Fork(Leaf, 1, Leaf), 2, Fork(Leaf, 3, Leaf)) }
fun threeBad(): Tree { ensures { r: Tree -> count(r) == 2 }; return Fork(Fork(Leaf, 1, Leaf), 2, Fork(Leaf, 3, Leaf)) }
fun leaf(): Int { ensures { r: Int -> r == 0 }; return count(Leaf) }
fun mirror(t: Tree): Tree { decreases { t }; return when (t) { is Leaf -> Leaf; is Fork -> Fork(mirror(t.right), t.v, mirror(t.left)) } }
fun mirrorOne(): Tree { ensures { r: Tree -> r == Fork(Leaf, 1, Fork(Leaf, 2, Leaf)) }; return mirror(Fork(Fork(Leaf, 2, Leaf), 1, Leaf)) }
fun mirrorOneBad(): Tree { ensures { r: Tree -> r == Fork(Fork(Leaf, 2, Leaf), 1, Leaf) }; return mirror(Fork(Fork(Leaf, 2, Leaf), 1, Leaf)) }
fun depthBad(t: Tree): Int { decreases { t }; return when (t) { is Leaf -> 0; is Fork -> depthBad(t) } }
