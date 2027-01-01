package kb.c05
import korrekt.*

data class Maker(val mk: Int, val n: Int)

// TRUE on the JVM: first(Maker(3, 4)) is 3.
fun first(p: Maker): Int { ensures { r: Int -> r == p.mk }; return p.mk }
// FALSE on the JVM: second(Maker(3, 4)) is 4, not 3.
fun secondWrong(p: Maker): Int { ensures { r: Int -> r == p.mk }; return p.n }
