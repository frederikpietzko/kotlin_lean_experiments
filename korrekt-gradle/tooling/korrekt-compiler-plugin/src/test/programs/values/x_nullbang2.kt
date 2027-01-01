package x.nullbang2
import korrekt.*

// `!!` on an `if` whose values are all the constant `null`: the JVM throws a NullPointerException for every input. The Lean
// backend proves the function (`1 functions proved`): the same bug as in x_nullbang.kt (`!!` on a value of the type Nothing?
// is written without a check). The Viper backend refuses the program with a message about the type Nothing?.
data class Box(val v: Int)
// W: x1F(0) == 1
fun x1F(a: Int): Int { ensures { r: Int -> r == 1 }; val b: Box? = (if (a > 0) null else null)!!; return 1 }
