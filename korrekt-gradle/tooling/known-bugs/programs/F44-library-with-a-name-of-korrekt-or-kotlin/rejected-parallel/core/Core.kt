package kb.f44
import korrekt.*

// TRUE on the JVM: twice() is 2. The code of wrong-parallel with the true claim. It is rejected today.
fun twice(): Int {
    ensures { r: Int -> r == 2 }
    var n = 0
    return parallel({ n = n + 1; n }, { 0 }, { x: Int, y: Int -> x + y }, 0)
}
