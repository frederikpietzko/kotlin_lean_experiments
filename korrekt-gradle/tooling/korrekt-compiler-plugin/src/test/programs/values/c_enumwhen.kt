package bank.core
import korrekt.*

enum class Color { RED, GREEN, BLUE }
fun warm(c: Color): Boolean { ensures { r: Boolean -> r == (c != Color.BLUE) }; return when (c) { Color.RED, Color.GREEN -> true; else -> false } }
fun warmBad(c: Color): Boolean { ensures { r: Boolean -> r == (c == Color.RED) }; return when (c) { Color.RED, Color.GREEN -> true; else -> false } }
fun next(c: Color): Color { ensures { r: Color -> r != c }; return when (c) { Color.RED -> Color.GREEN; Color.GREEN -> Color.BLUE; Color.BLUE -> Color.RED } }
fun nextBad(c: Color): Color { ensures { r: Color -> r != Color.RED }; return when (c) { Color.RED -> Color.GREEN; Color.GREEN -> Color.BLUE; Color.BLUE -> Color.RED } }
fun three(c: Color): Color { ensures { r: Color -> r == c }; return next(next(next(c))) }
fun same(a: Color, b: Color): Int { ensures { r: Int -> (r == 1) == (a == b) }; return if (a == b) 1 else 0 }
fun pick(a: Boolean): Color? { ensures { r: Color? -> (r == null) == !a }; return if (a) Color.RED else null }
fun pickBad(a: Boolean): Color? { ensures { r: Color? -> r == Color.RED }; return if (a) Color.RED else null }
fun ifs(c: Color): Int { ensures { r: Int -> r in 1..3 }; if (c == Color.RED) return 1; if (c == Color.GREEN) return 2; return 3 }
fun ifsBad(c: Color): Int { ensures { r: Int -> r in 1..2 }; if (c == Color.RED) return 1; if (c == Color.GREEN) return 2; return 3 }
