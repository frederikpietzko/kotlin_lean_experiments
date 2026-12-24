package bank.core
import korrekt.*

sealed interface Shape
data class Box(val w: Int, val h: Int) : Shape
data class Line(val len: Int?) : Shape
data object Dot : Shape
data class P(val a: Int, val b: Long, val c: Int?)
enum class Color { RED, GREEN, BLUE }

fun divI(a: Int, b: Int): Int = a / b
fun remI(a: Int, b: Int): Int = a % b
fun arithI(a: Int, b: Int): Int = (a - b) * 3 + -a
fun mixed(a: Int, b: Int): Long = a.toLong() * b + (a / 7L) - b % 5
fun wide(a: Int, b: Int): Long = (a.toLong() + b.toLong()) * 1_000_003L % 97L
fun narrow(a: Int, b: Int): Int = (a.toLong() / 2 - b.toLong() / 2).toInt()
fun cmp(a: Int, b: Int): Int = if (a < b) -1 else if (a > b) 1 else 0
fun shortAnd(a: Int, b: Int): Boolean = b != 0 && a / b > 1
fun shortOr(a: Int, b: Int): Boolean = b == 0 || a % b == 0 || !(a < b)
fun mkShape(a: Int, b: Int): Shape = when {
    a % 3 == 0 -> Dot
    a % 3 == 1 -> Box(a, b)
    else -> Line(if (b % 2 == 0) b else null)
}
fun area(s: Shape): Int = when (s) {
    is Box -> s.w - s.h
    is Line -> s.len ?: -1
    Dot -> 0
}
fun shapes(a: Int, b: Int): Int = area(mkShape(a, b))
fun smart(a: Int, b: Int): Int { val s = mkShape(a, b); if (s !is Box) return -7; return s.w / 2 + s.h / 2 }
fun eqs(a: Int, b: Int): Boolean = mkShape(a, b) == mkShape(b, a) || P(a, 1L, b) == P(a, 1L, null).copy(c = b)
fun elvis(a: Int, b: Int): Int { val x: Int? = if (a > b) a else null; return x ?: b }
fun nullCmp(a: Int, b: Int): Boolean { val x: Int? = if (a > b) a else null; return x == a || x == null && a == b }
fun bang(a: Int, b: Int): Int { val x: Int? = if (a > b) a else null; return x!! }
fun color(a: Int, b: Int): Int {
    val c = if (a > b) Color.RED else if (a < b) Color.GREEN else Color.BLUE
    return when (c) { Color.RED -> 1; Color.GREEN -> 2; Color.BLUE -> 3 }
}
fun loop(a: Int, b: Int): Int {
    var x = if (a < 0) -(a % 100) else a % 100
    var acc = 0
    while (x > 0) {
        decreases { x }
        if (x % 7 == 3) { acc += b % 11; x -= 2 } else if (acc > 40) break else acc++
        x--
    }
    return acc * 10 + x
}
fun nested(a: Int, b: Int): Int {
    val m = if (b < 0) 0 else b % 9
    for (i in 1..<8) {
        for (j in 0 until m) {
            if (i * j == a % 13) return i * 100 + j
        }
    }
    return -1
}
fun gcd(a: Int, b: Int): Int { decreases { b }; return if (b == 0) a else gcd(b, a % b) }
fun shadow(t: Int, x0: Int): Int { val v = t / 2; val t_1 = x0 / 2; val ret = v + t_1; return ret - t / 2 }
fun thrown(a: Int, b: Int): Int { if (a > b && b > 1000) throw IllegalStateException(); return if (a == 5) error("five") else a }
fun blockExpr(a: Int, b: Int): Int { val r = if (a > b) { val d = a / 2; d - b / 2 } else { val d = b / 2; d - a / 2 }; return r }
fun evenOdd(n: Int, b: Int): Boolean { val k = n % 2; return when { k == 0 -> true; k == 1 -> b > 0; else -> false } }

// constructs added for the Gradle samples
@JvmInline value class Small(val value: Int) { init { require(value in -1000..1000) }; operator fun plus(o: Small): Small = Small(value + o.value) }
sealed interface Item { }
data class Book(val price: Int, val title: String?) : Item { init { require(price >= 0 && price % 2 == 0) { "price" } }; val cheap: Boolean get() = price < 100 }
data class Gift(val name: String, val count: Int = 3) : Item
enum class Level { LOW, MID, HIGH; fun weight(): Int = when (this) { LOW -> 1; MID -> 10; HIGH -> 100 } }
const val FACTOR = 7
fun levelOf(a: Int): Level = when (a) { in 0..9 -> Level.LOW; in 10 until 100 -> Level.MID; else -> Level.HIGH }
fun ranges(a: Int, b: Int): Int = if (a in b..100) 1 else if (a !in 0 until b) 2 else 3
fun values(a: Int, b: Int): Int = (Small(a) + Small(b)).value
fun enums(a: Int, b: Int): Int = levelOf(a).weight() / FACTOR - levelOf(b).weight()
fun itemOf(a: Int, b: Int): Item = if (a < b) Book(a, if (b < 5) null else "x\"\\y") else Gift(if (a == b) "same" else "other")
fun items(a: Int, b: Int): Int { val i = itemOf(a, b); return when (i) { is Book -> if (i.cheap && i.title == "x\"\\y") i.copy(price = i.price + 1).price else i.copy(title = "z").price; is Gift -> i.count + (if (i.name == "same") 1 else 0) } }
fun self(i: Item, d: Int): Int = i.weightPlus(d)
fun Item.weightPlus(d: Int = 5): Int = when (this) { is Gift -> count - d; is Book -> price - d }
fun extensions(a: Int, b: Int): Int = itemOf(a, b).weightPlus() - self(itemOf(b, a), 2)
