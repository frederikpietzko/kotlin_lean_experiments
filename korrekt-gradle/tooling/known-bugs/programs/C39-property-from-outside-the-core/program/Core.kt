package kb.c39
import korrekt.*
import app.one

// TRUE on the JVM: next(3) is 4. The getter is no function of the core, so the answer has to be a refusal with a message.
fun next(x: Int): Int { requires { x in 0..100 }; ensures { r: Int -> r == x + 1 }; return x + x.one }
