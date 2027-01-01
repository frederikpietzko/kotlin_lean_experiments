package kb.c39
import korrekt.*
import app.Config

// TRUE on the JVM: next(3) is 4. The property belongs to an object: refused with a message today.
fun next(x: Int): Int { requires { x in 0..100 }; ensures { r: Int -> r == x + 1 }; return x + Config.step }
