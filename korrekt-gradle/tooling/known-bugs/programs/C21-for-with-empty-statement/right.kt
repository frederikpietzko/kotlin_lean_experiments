package kb.c21
import korrekt.*

// TRUE on the JVM, and proved today: the same loop with an empty block as its body. f() is 0.
fun f(): Int { ensures { r: Int -> r == 0 }; var s = 0; for (i in 0 until 3) { }; return s }
