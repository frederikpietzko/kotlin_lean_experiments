package kb.c06
import korrekt.*

data class Two(val `a b`: Int, val a_b: Int)

// TRUE on the JVM: first(Two(3, 4)) is 3.
fun first(p: Two): Int { ensures { r: Int -> r == p.`a b` }; return p.`a b` }
// FALSE on the JVM: mixedWrong(Two(3, 4)) is 4, and p.`a b` is 3.
fun mixedWrong(p: Two): Int { ensures { r: Int -> r == p.`a b` }; return p.a_b }
