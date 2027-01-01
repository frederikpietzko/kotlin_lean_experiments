package bank.core
import korrekt.*

sealed class Shape
data class Circle(val r: Int) : Shape()
data class Square(val side: Int) : Shape()
data object Empty : Shape()
fun plain(s: Shape): Int { ensures { r: Int -> (r == 0) == (s is Empty) }; return when { s is Circle -> 1; s is Square -> 2; else -> 0 } }
fun plainBad(s: Shape): Int { ensures { r: Int -> r != 0 }; return when { s is Circle -> 1; s is Square -> 2; else -> 0 } }
fun withElse(s: Shape): Int { ensures { r: Int -> r >= -1 }; return when (s) { is Circle -> if (s.r < 0) -1 else s.r; else -> 0 } }
fun withElseBad(s: Shape): Int { ensures { r: Int -> r >= 0 }; return when (s) { is Circle -> if (s.r < 0) -1 else s.r; else -> 0 } }
fun nested(s: Shape, t: Shape): Int { ensures { r: Int -> r in 0..4 }; return when (s) { is Circle -> when (t) { is Circle -> 1; is Square -> 2; Empty -> 3 }; is Square -> 4; Empty -> 0 } }
fun nestedBad(s: Shape, t: Shape): Int { ensures { r: Int -> r in 0..3 }; return when (s) { is Circle -> when (t) { is Circle -> 1; is Square -> 2; Empty -> 3 }; is Square -> 4; Empty -> 0 } }
fun objFirst(s: Shape): Int { ensures { r: Int -> r >= 0 }; return when (s) { Empty -> 0; is Circle -> 1; is Square -> 2 } }
fun eqObj(s: Shape): Int { ensures { r: Int -> (r == 1) == (s == Empty) }; return if (s == Empty) 1 else 2 }
fun eqObjBad(s: Shape): Int { ensures { r: Int -> r == 2 }; return if (s == Empty) 1 else 2 }
fun both(s: Shape): Int { ensures { r: Int -> r >= 0 }; if (s is Circle && s.r > 0) return s.r; return 0 }
fun bothBad(s: Shape): Int { ensures { r: Int -> r == 0 }; if (s is Circle && s.r > 0) return s.r; return 0 }
fun either(s: Shape): Int { ensures { r: Int -> r in 0..1 }; return if (s is Circle || s is Square) 1 else 0 }
