package kb.c12
import korrekt.*

class Item(var n: Int)

// `!!` on an object that can change, in a clause. On the JVM same(Item(1)) returns, and the claim is true.
// The Lean backend ends with an internal error (Type of v is not known).
fun same(@Exclusive i: Item?) {
    requires { i != null }
    ensures { i!!.n == old(i!!.n) }
}
