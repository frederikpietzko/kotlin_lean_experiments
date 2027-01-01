package bank.core
import korrekt.*

// When two values are equal: enums, cases of a hierarchy, objects, classes with one value, nullable parts.
// Every function whose name ends with Fails claims something false: its 'ensures' must be rejected.
enum class Color { RED, GREEN, BLUE }
sealed interface Shape
data class Circle(val r: Int) : Shape
data class Square(val side: Int, val color: Color?) : Shape
data object Empty : Shape
data class Both(val a: Shape, val b: Color)
enum class Only { ONE }
data class Holder(val o: Only, val p: Only?)
data class Meters(val n: Int)
data class Seconds(val n: Int)
data class W(val u: Unit, val n: Int)
data object Config
data class V(val c: Config?, val n: Int)
sealed interface S
data class One(val n: Int) : S

fun enumUnknownFails(a: Color, b: Color): Boolean { ensures { r: Boolean -> r }; return a == b }
fun enumDifferentFails(a: Color, b: Color): Boolean { ensures { r: Boolean -> r }; return a != b }
fun enumRedFails(a: Color): Boolean { ensures { r: Boolean -> r }; return a == Color.RED }
fun enumNotRedFails(a: Color): Boolean { ensures { r: Boolean -> r }; return a != Color.RED }
fun optEnumUnknownFails(a: Color?, b: Color?): Boolean { ensures { r: Boolean -> r }; return a == b }
fun optEnumHalfFails(a: Color?, b: Color?): Boolean { requires { (a == null) == (b == null) }; ensures { r: Boolean -> r }; return a == b }
fun optEnumNullFails(a: Color?): Boolean { ensures { r: Boolean -> r }; return a == null || a == Color.RED || a == Color.GREEN }
fun sealedUnknownFails(x: Shape, y: Shape): Boolean { ensures { r: Boolean -> r }; return x == y }
fun sealedDifferentFails(x: Shape, y: Shape): Boolean { ensures { r: Boolean -> r }; return x != y }
fun sealedWrongCaseFails(x: Shape): Boolean { ensures { r: Boolean -> r }; return x is Circle }
fun sealedTwoCasesFails(x: Shape): Boolean { ensures { r: Boolean -> r }; return x is Circle || x is Square }
fun sealedSameCaseFails(x: Circle, y: Circle): Boolean { ensures { r: Boolean -> r }; return x == y }
fun sealedSameCase2Fails(x: Shape, y: Shape): Boolean { requires { x is Square && y is Square }; ensures { r: Boolean -> r }; return x == y }
fun sealedHalfFails(x: Square, y: Square): Boolean { requires { x.side == y.side }; ensures { r: Boolean -> r }; return x == y }
fun classUnknownFails(a: Both, b: Both): Boolean { ensures { r: Boolean -> r }; return a == b }
fun classHalfFails(a: Both, b: Both): Boolean { requires { a.a == b.a }; ensures { r: Boolean -> r }; return a == b }
fun twinsUnknownFails(m: Meters, m2: Meters): Boolean { ensures { r: Boolean -> r }; return m == m2 }
fun wDifferFails(a: W, b: W): Boolean { ensures { r: Boolean -> r }; return a == b }
fun vDifferFails(a: V, b: V): Boolean { requires { a.n == b.n }; ensures { r: Boolean -> r }; return a == b }
fun holderFails(h: Holder, k: Holder): Boolean { ensures { r: Boolean -> r }; return h == k }
fun oneApartFails(a: S, b: S): Boolean { ensures { r: Boolean -> r }; return a == b }
fun builtDifferentFails(r: Int, c: Color?): Boolean { ensures { x: Boolean -> x }; return Circle(r) == Square(r, c) }
fun builtObjectFails(r: Int): Boolean { ensures { x: Boolean -> x }; return Circle(r) == Empty }
fun builtFieldFails(r: Int, r2: Int): Boolean { ensures { x: Boolean -> x }; return Circle(r) == Circle(r2) }
fun builtColorFails(r: Int): Boolean { ensures { x: Boolean -> x }; return Square(r, Color.RED) == Square(r, null) }
fun builtColor2Fails(r: Int): Boolean { ensures { x: Boolean -> x }; return Square(r, Color.RED) == Square(r, Color.BLUE) }

fun enumAll(a: Color): Boolean { ensures { r: Boolean -> r }; return a == Color.RED || a == Color.GREEN || a == Color.BLUE }
fun enumDistinct(): Boolean { ensures { r: Boolean -> r }; return Color.RED != Color.GREEN && Color.GREEN != Color.BLUE && Color.RED != Color.BLUE }
fun enumSame(a: Color, b: Color): Boolean { requires { a == Color.GREEN && b == Color.GREEN }; ensures { r: Boolean -> r }; return a == b }
fun optEnum(a: Color?, b: Color?): Boolean { ensures { r: Boolean -> r == ((a == null && b == null) || (a != null && b != null && a == b)) }; return a == b }
fun optEnumBuilt(): Boolean { ensures { r: Boolean -> r }; val n: Color? = null; val x: Color? = Color.RED; val y: Color? = Color.BLUE; return n != x && x != y }
fun sealedBuilt(r: Int, r2: Int, c: Color?, c2: Color?): Boolean {
    ensures { x: Boolean -> x }
    return (Circle(r) != Circle(r2) || r == r2) && (Square(r, c) != Square(r2, c2) || (r == r2 && c == c2)) && Circle(r) != Square(r, c) && Circle(r) != Empty && Square(r, c) != Empty
}
fun sealedObject(x: Shape, y: Shape): Boolean { requires { x == Empty && y == Empty }; ensures { r: Boolean -> r }; return x == y }
fun sealedCases(x: Shape): Boolean { ensures { r: Boolean -> r }; return x is Circle || x is Square || x == Empty }
fun sealedIsObject(x: Shape): Boolean { ensures { r: Boolean -> r == (x is Empty) }; return x == Empty }
fun sealedSame(x: Shape): Boolean { ensures { r: Boolean -> r }; return when (x) { is Circle -> x == Circle(x.r); is Square -> x == Square(x.side, x.color); Empty -> x == Empty } }
fun sealedFields(x: Circle, y: Circle): Boolean { requires { x.r == y.r }; ensures { r: Boolean -> r }; return x == y }
fun classParts(a: Both, b: Both): Boolean { requires { a.a == b.a && a.b == b.b }; ensures { r: Boolean -> r }; return a == b }
fun classEq(a: Both, b: Both): Boolean { requires { a == b }; ensures { r: Boolean -> r }; return a.a == b.a && a.b == b.b }
fun onlyAll(x: Only, y: Only): Boolean { ensures { r: Boolean -> r }; return x == y && x == Only.ONE }
fun holder(h: Holder): Boolean { ensures { r: Boolean -> r }; val p = h.p; return h.o == Only.ONE && (p == null || p == Only.ONE) }
fun holderSame(h: Holder, k: Holder): Boolean { ensures { r: Boolean -> r == ((h.p == null) == (k.p == null)) }; return h == k }
fun twins(n: Int, m: Meters): Boolean { requires { m.n == n }; ensures { r: Boolean -> r }; return Meters(n) == m && Meters(n).n == Seconds(n).n }
fun wSame(a: W, b: W): Boolean { ensures { r: Boolean -> r == (a.n == b.n) }; return a == b }
fun wBuilt(n: Int, m: Int): Boolean { ensures { r: Boolean -> r == (n == m) }; return W(Unit, n) == W(Unit, m) }
fun vNull(a: V, b: V): Boolean { requires { a.n == b.n && a.c == null && b.c == null }; ensures { r: Boolean -> r }; return a == b }
fun oneCase(a: S): Boolean { ensures { r: Boolean -> r }; return a is One }
fun oneSame(a: S, b: S): Boolean { requires { a is One && b is One && a.n == b.n }; ensures { r: Boolean -> r }; return a == b }
