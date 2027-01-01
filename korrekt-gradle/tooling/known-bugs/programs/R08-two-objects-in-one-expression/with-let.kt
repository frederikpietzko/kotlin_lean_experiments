package kb.r08
import korrekt.*

class V(c: Int) { val x: Int = c.let { if (it > 0) it else 0 - it }; var z: Int = 0 }

// TRUE on the JVM: the same with a `let` in the initial value. letTwo(-3, 4) is 3004. The Lean backend rejects `letTwo` itself.
fun letTwo(k: Int, j: Int): Int { requires { k in -100..100 && j in -100..100 }; return V(k).x * 1000 + V(j).x }
