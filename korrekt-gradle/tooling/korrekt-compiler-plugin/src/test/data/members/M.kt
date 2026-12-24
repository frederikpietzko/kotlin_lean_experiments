package bank.core
import korrekt.*

const val LIMIT = 100
const val NAME = "core \"x\" \\"

enum class Rate { NONE, REDUCED, STANDARD; fun percent(): Int { ensures { r: Int -> r in 0..19 }; return when (this) { NONE -> 0; REDUCED -> 7; STANDARD -> 19 } } }
sealed interface Item
data class Book(val price: Int, val title: String?) : Item { init { require(price in 0 until LIMIT) } }
data class Gift(val name: String) : Item
data class Cart(val item: Item, val count: Int = 1) { val single: Boolean get() = count == 1; fun more(): Cart = if (count < LIMIT) copy(count = count + 1) else this }

val Item.isFree: Boolean get() = this is Gift
fun named(i: Item, name: String): Boolean { ensures { r: Boolean -> r || i !is Gift || i.name != name }; return when (i) { is Gift -> i.name == name; is Book -> i.title == name } }
fun label(i: Item): String { ensures { r: String -> !i.isFree || r == "free" }; return if (i.isFree) "free" else NAME }
fun cheaper(b: Item): Item { ensures { r: Item -> r is Gift == b is Gift }; return if (b is Book && b.price > 0) b.copy(price = b.price - 1) else b }
fun start(i: Item): Cart { ensures { r: Cart -> r.single && r.more().count == 2 }; return Cart(i) }
fun tax(price: Int, rate: Rate): Int { requires { price in 0..1000 }; return price * rate.percent() / 100 }

data class Pair(val left: Book, val right: Gift?)
fun price(b: Book): Int { ensures { r: Int -> r in 0..99 }; return b.price }
fun first(p: Pair): Int = price(p.left) + p.left.price
fun gift(name: String): Gift = Gift(name)
fun useGift(name: String): Boolean { ensures { r: Boolean -> r }; return gift(name).name == name }
fun swap(p: Pair, b: Book): Pair = p.copy(left = b)
