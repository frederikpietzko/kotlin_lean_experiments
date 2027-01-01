package kb.c02
import korrekt.*

enum class Empty

// TRUE on the JVM: a value of the type Empty? can only be null, so both() is 0 for every argument that exists.
fun both(e: Empty?, o: Empty?): Int {
    ensures { r: Int -> r == 0 }
    if (e == o) return 0
    return 1
}
