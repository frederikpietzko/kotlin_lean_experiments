package kb.c34
import korrekt.*

// TRUE on the JVM, and proved today: the same function type without a name for its parameter. plain({ it + 1 }) is 2.
fun plain(f: (Int) -> Int): Int = f(1)
