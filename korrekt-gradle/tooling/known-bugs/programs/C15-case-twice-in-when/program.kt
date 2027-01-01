package kb.c15
import korrekt.*

sealed interface Shape
data class Circle(val r: Int) : Shape
data class Square(val side: Int) : Shape

// TRUE on the JVM: the second `is Circle` is never taken (the Kotlin compiler warns, and accepts it). kind(Circle(1)) is 1.
fun kind(s: Shape): Int { ensures { r: Int -> r != 2 }; return when (s) { is Circle -> 1; is Circle -> 2; is Square -> 3 } }
// FALSE on the JVM: kindWrong(Circle(1)) is 1.
fun kindWrong(s: Shape): Int { ensures { r: Int -> r != 1 }; return when (s) { is Circle -> 1; is Circle -> 2; is Square -> 3 } }
