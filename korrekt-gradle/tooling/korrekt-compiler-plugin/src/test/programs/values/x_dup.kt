package bank.core
import korrekt.*

sealed interface Shape
data class Circle(val r: Int) : Shape
data class Square(val side: Int) : Shape
data object Empty : Shape
fun dup(s: Shape): Int { ensures { r: Int -> r != 2 }; return when (s) { is Circle -> 1; is Circle -> 2; is Square -> 3; Empty -> 4 } }
fun dupBad(s: Shape): Int { ensures { r: Int -> r != 1 }; return when (s) { is Circle -> 1; is Circle -> 2; is Square -> 3; Empty -> 4 } }
