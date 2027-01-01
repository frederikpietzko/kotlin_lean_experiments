package bank.core
import korrekt.*

sealed interface Shape
data class Circle(val r: Int) : Shape
data class Square(val side: Int) : Shape
data object Empty : Shape
enum class Color { RED, GREEN }
fun revBad(s: Shape): Boolean { ensures { r: Boolean -> r }; return Empty == s }
fun rev(s: Shape): Boolean { ensures { r: Boolean -> r == (s is Empty) }; return Empty == s }
fun caseRoot(c: Circle, s: Shape): Boolean { ensures { r: Boolean -> r == (s is Circle && s.r == c.r) }; return c == s }
fun caseRootBad(c: Circle, s: Shape): Boolean { ensures { r: Boolean -> r == (s is Circle) }; return c == s }
fun rootCase(c: Circle, s: Shape): Boolean { ensures { r: Boolean -> r == (s is Circle && s.r == c.r) }; return s == c }
fun objObj(): Boolean { ensures { r: Boolean -> r }; return Empty == Empty }
fun builtObj(n: Int): Boolean { ensures { r: Boolean -> !r }; return Empty == Circle(n) }
fun builtObjBad(n: Int): Boolean { ensures { r: Boolean -> r }; return Empty == Circle(n) }
fun enumRev(c: Color): Boolean { ensures { r: Boolean -> r == (c != Color.GREEN) }; return Color.RED == c }
fun enumRevBad(c: Color): Boolean { ensures { r: Boolean -> r }; return Color.RED == c }
fun optRev(c: Color?): Boolean { ensures { r: Boolean -> r == (c != null && c != Color.GREEN) }; return Color.RED == c }
fun optRevBad(c: Color?): Boolean { ensures { r: Boolean -> r == (c != Color.GREEN) }; return Color.RED == c }
fun nullRev(s: Shape?): Boolean { ensures { r: Boolean -> r == (s == null) }; return null == s }
fun optObj(s: Shape?): Boolean { ensures { r: Boolean -> r == (s != null && s == Empty) }; return s == Empty }
fun optObjBad(s: Shape?): Boolean { ensures { r: Boolean -> r == (s != null) }; return s == Empty }
fun optObjRev(s: Shape?): Boolean { ensures { r: Boolean -> r == (s != null && s == Empty) }; return Empty == s }
fun optObjRevBad(s: Shape?): Boolean { ensures { r: Boolean -> r }; return Empty == s }
fun neq(s: Shape): Boolean { ensures { r: Boolean -> r == (s !is Empty) }; return s != Empty }
fun neqBad(s: Shape): Boolean { ensures { r: Boolean -> r }; return s != Empty }
