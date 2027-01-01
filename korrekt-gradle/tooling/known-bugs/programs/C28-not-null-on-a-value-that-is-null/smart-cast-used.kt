package kb.c28
import korrekt.*

// TRUE on the JVM: as smart-cast.kt, and the value of `x!!` is used afterwards as a nullable value. used(3) is 0.
fun used(x: Int?): Int {
    requires { x != null }
    ensures { r: Int -> r == 0 }
    if (x == null) { val y: Int? = x!!; return if (y == null) 1 else 2 }
    return 0
}
