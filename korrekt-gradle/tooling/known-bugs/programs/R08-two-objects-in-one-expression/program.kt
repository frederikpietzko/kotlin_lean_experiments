package kb.r08
import korrekt.*

class W(c: Int) { val x: Int = if (c > 0) c else 0 - c; var z: Int = 0 }

// TRUE on the JVM: a function that is one expression, which makes two objects of a class whose initial value has two ways.
// two(-3, 4) is 7. The Lean backend rejects `two` itself ("value of two").
fun two(k: Int, j: Int): Int { requires { k in -100..100 && j in -100..100 }; return W(k).x + W(j).x }
