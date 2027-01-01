package bank.core
import korrekt.*

fun none(): Int? { ensures { r: Int? -> r == null }; return null }
fun noneBad(): Int? { ensures { r: Int? -> r != null }; return null }
fun some(x: Int): Int? { ensures { r: Int? -> r != null && r == x }; return x }
fun someBad(x: Int): Int? { ensures { r: Int? -> r == null }; return x }
fun orZero(x: Int?): Int { ensures { r: Int -> (x == null && r == 0) || (x != null && r == x) }; return if (x == null) 0 else x }
fun orZeroBad(x: Int?): Int { ensures { r: Int -> r == 0 }; return if (x == null) 0 else x }
fun elvis(x: Int?): Int { ensures { r: Int -> x == null || r == x }; return x ?: 7 }
fun elvisBad(x: Int?): Int { ensures { r: Int -> r == 7 }; return x ?: 7 }
fun bang(x: Int?): Int { requires { x != null }; ensures { r: Int -> r == x }; return x!! }
fun bangBad(x: Int?): Int { return x!! }
fun early(x: Int?): Int { ensures { r: Int -> r >= 0 || x != null }; if (x == null) return 0; return x }
fun earlyTwo(x: Int?, y: Int?): Int {
    ensures { r: Int -> x == null || y == null || r == x }
    if (x == null || y == null) return 0
    return if (x == y) y else x
}
fun earlyTwoBad(x: Int?, y: Int?): Int {
    ensures { r: Int -> r == 0 }
    if (x == null || y == null) return 0
    return x
}
fun cmp(x: Int?, y: Int?): Boolean { ensures { r: Boolean -> r == (x == y) }; return x == y }
fun cmpBad(x: Int?, y: Int?): Boolean { ensures { r: Boolean -> r }; return x == y }
fun cmpNum(x: Int?, y: Int): Boolean { ensures { r: Boolean -> r == (x != null && x == y) }; return x == y }
fun addOne(x: Int?): Int? { ensures { r: Int? -> (x == null) == (r == null) }; return if (x == null) null else if (x < 100 && x > -100) x + 1 else x }
fun addOneBad(x: Int?): Int? { ensures { r: Int? -> r != null }; return if (x == null) null else if (x < 100 && x > -100) x + 1 else x }
fun useOr(x: Int?): Int { ensures { r: Int -> x != null || r == 0 }; return orZero(x) }
fun chain(x: Int?): Int { ensures { r: Int -> r == 0 || x != null }; val y = x ?: return 0; return y }
fun varNull(x: Int?): Int {
    ensures { r: Int -> r >= 0 }
    var y = x
    if (y == null) y = 3
    return if (y != null && y > 0) y else 0
}
fun flag(x: Int?): Boolean { ensures { r: Boolean -> r == (x != null) }; return x != null }
fun long(x: Long?): Long { ensures { r: Long -> x == null || r == x }; return x ?: 0L }
fun bool(x: Boolean?): Boolean { ensures { r: Boolean -> r == (x != null && x) }; return x ?: false }
fun boolBad(x: Boolean?): Boolean { ensures { r: Boolean -> r == (x != null) }; return x ?: false }
