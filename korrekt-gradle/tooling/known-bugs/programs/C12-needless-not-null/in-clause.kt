package kb.c12
import korrekt.*

// TRUE on the JVM: x is never null, so `x!!` is x. same(4) is 4. (The Kotlin compiler warns about the `!!`, and accepts it.)
fun same(x: Int): Int { ensures { r: Int -> r == x!! }; return x }
