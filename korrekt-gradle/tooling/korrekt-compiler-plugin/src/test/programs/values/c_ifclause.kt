package bank.core
import korrekt.*

sealed interface Shape
data class Circle(val r: Int) : Shape
data class Square(val side: Int) : Shape
fun kind(s: Shape): Int { ensures { r: Int -> r == (if (s is Circle) 1 else 2) }; return when (s) { is Circle -> 1; is Square -> 2 } }
fun kindBad(s: Shape): Int { ensures { r: Int -> r == (if (s is Circle) 2 else 1) }; return when (s) { is Circle -> 1; is Square -> 2 } }
fun size(s: Shape): Int { ensures { r: Int -> r == (if (s is Circle) s.r else if (s is Square) s.side else 0) }; return when (s) { is Circle -> s.r; is Square -> s.side } }
fun sizeBad(s: Shape): Int { ensures { r: Int -> r == (if (s is Circle) s.r else 0) }; return when (s) { is Circle -> s.r; is Square -> s.side } }
fun notCircle(s: Shape): Boolean { requires { s !is Circle }; ensures { r: Boolean -> r }; return s is Square }
fun notCircleBad(s: Shape): Boolean { requires { s !is Square }; ensures { r: Boolean -> r }; return s is Square }
