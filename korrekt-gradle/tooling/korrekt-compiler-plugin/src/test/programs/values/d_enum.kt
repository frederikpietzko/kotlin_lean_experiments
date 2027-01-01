package bank.core
import korrekt.*

enum class Color { RED, GREEN, BLUE }

fun red(): Color { ensures { r: Color -> r == Color.RED }; return Color.RED }
fun redBad(): Color { ensures { r: Color -> r == Color.GREEN }; return Color.RED }
fun isRed(c: Color): Boolean { ensures { r: Boolean -> r == (c == Color.RED) }; return c == Color.RED }
fun isRedBad(c: Color): Boolean { ensures { r: Boolean -> r == (c == Color.RED) }; return c != Color.BLUE }
fun code(c: Color): Int { ensures { r: Int -> 1 <= r && r <= 3 }; return when (c) { Color.RED -> 1; Color.GREEN -> 2; Color.BLUE -> 3 } }
fun codeBad(c: Color): Int { ensures { r: Int -> 1 <= r && r <= 2 }; return when (c) { Color.RED -> 1; Color.GREEN -> 2; Color.BLUE -> 3 } }
fun codeElse(c: Color): Int { ensures { r: Int -> (c == Color.RED) == (r == 1) }; return when (c) { Color.RED -> 1; else -> 2 } }
fun next(c: Color): Color { ensures { r: Color -> r != c }; return when (c) { Color.RED -> Color.GREEN; Color.GREEN -> Color.BLUE; Color.BLUE -> Color.RED } }
fun nextBad(c: Color): Color { ensures { r: Color -> r != Color.RED }; return when (c) { Color.RED -> Color.GREEN; Color.GREEN -> Color.BLUE; Color.BLUE -> Color.RED } }
fun three(c: Color): Color { ensures { r: Color -> r == c }; return next(next(next(c))) }
fun same(a: Color, b: Color): Boolean { ensures { r: Boolean -> r == (code(a) == code(b)) }; return a == b }
fun sameBad(a: Color, b: Color): Boolean { ensures { r: Boolean -> r }; return a == b }
fun stmtWhen(c: Color): Int {
    ensures { r: Int -> r > 0 }
    var x = 0
    when (c) { Color.RED -> x = 1; Color.GREEN -> x = 2; Color.BLUE -> x = 3 }
    return x
}
fun stmtWhenBad(c: Color): Int {
    ensures { r: Int -> r > 0 }
    var x = 0
    when (c) { Color.RED -> x = 1; Color.GREEN -> x = 2; else -> {} }
    return x
}
fun inClause(c: Color): Int { requires { c != Color.BLUE }; ensures { r: Int -> r == (if (c == Color.RED) 1 else 2) }; return code(c) }
fun inClauseBad(c: Color): Int { ensures { r: Int -> r == (if (c == Color.RED) 1 else 2) }; return code(c) }
