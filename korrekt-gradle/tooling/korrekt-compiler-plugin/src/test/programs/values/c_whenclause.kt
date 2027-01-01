package bank.core
import korrekt.*

sealed interface Shape
data class Circle(val r: Int) : Shape
data class Square(val side: Int) : Shape
fun kind(s: Shape): Int { ensures { r: Int -> r == when (s) { is Circle -> 1; is Square -> 2 } }; return when (s) { is Circle -> 1; is Square -> 2 } }
