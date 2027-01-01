package kb.c39
import korrekt.*
import app.one

// TRUE on the JVM: next(3) is 4. The property is read in a clause only: refused with a message today.
fun next(x: Int): Int { requires { x in 0..100 && x.one == 1 }; ensures { r: Int -> r == x + 1 }; return x + 1 }
