package kb.f44
import korrekt.*

// FALSE on the JVM: twice() is 2. The call is the one of the library next to the core, which runs the first half twice.
fun twice(): Int {
    ensures { r: Int -> r == 1 }
    var n = 0
    return parallel({ n = n + 1; n }, { 0 }, { x: Int, y: Int -> x + y }, 0)
}
