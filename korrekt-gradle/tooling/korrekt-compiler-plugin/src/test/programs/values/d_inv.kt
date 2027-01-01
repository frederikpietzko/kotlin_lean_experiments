package bank.core
import korrekt.*

data class Money(val cents: Int) { init { require(cents >= 0); require(cents <= 1000000) } }
data class Account(val owner: String, val balance: Money, val limit: Money?) { init { require(limit == null || balance.cents <= limit.cents) } }
sealed class Item
data class Book(val price: Money, val pages: Int) : Item() { init { require(pages > 0) } }
data class Gift(val to: String) : Item()
data class Pair2(val left: Book, val right: Gift?)

fun cents(m: Money): Int { ensures { r: Int -> 0 <= r && r <= 1000000 }; return m.cents }
fun centsBad(m: Money): Int { ensures { r: Int -> r > 0 }; return m.cents }
fun deepParam(a: Account): Int { ensures { r: Int -> r >= 0 }; return a.balance.cents }
fun limitParam(a: Account): Boolean { ensures { r: Boolean -> r }; val l = a.limit; return l == null || a.balance.cents <= l.cents }
fun limitParamBad(a: Account): Boolean { ensures { r: Boolean -> r }; val l = a.limit; return l != null && a.balance.cents <= l.cents }
fun nullableParam(m: Money?): Int { ensures { r: Int -> r >= 0 }; return if (m == null) 0 else m.cents }
fun caseParam(b: Book): Int { ensures { r: Int -> r > 0 }; return b.pages }
fun caseParamBad(b: Book): Int { ensures { r: Int -> r > 1 }; return b.pages }
fun itemParam(i: Item): Int { ensures { r: Int -> r >= 0 }; return when (i) { is Book -> i.price.cents; is Gift -> 0 } }
fun itemPages(i: Item): Int { ensures { r: Int -> r >= 0 }; return when (i) { is Book -> i.pages; is Gift -> 0 } }
fun pairParam(p: Pair2): Int { ensures { r: Int -> r > 0 }; return p.left.pages }
fun make(c: Int): Money { requires { 0 <= c && c <= 1000000 }; return Money(c) }
fun makeBad(c: Int): Money { return Money(c) }
fun makeHalfBad(c: Int): Money { requires { 0 <= c }; return Money(c) }
fun useCents(c: Int): Int { requires { 0 <= c && c <= 5 }; ensures { r: Int -> r == c }; return cents(Money(c)) }
fun afterCall(c: Int): Int { requires { 0 <= c && c <= 1000000 }; ensures { r: Int -> r >= 0 }; return make(c).cents }
fun raise(m: Money): Money { requires { m.cents < 1000000 }; ensures { r: Money -> r.cents == m.cents + 1 }; return m.copy(cents = m.cents + 1) }
fun raiseBad(m: Money): Money { return m.copy(cents = m.cents + 1) }
fun account(o: String, b: Money): Account { return Account(o, b, null) }
fun accountLimit(o: String, b: Money, l: Money): Account { requires { b.cents <= l.cents }; return Account(o, b, l) }
fun accountLimitBad(o: String, b: Money, l: Money): Account { return Account(o, b, l) }
fun book(m: Money, p: Int): Item { requires { p > 0 }; ensures { r: Item -> r is Book }; return Book(m, p) }
fun bookBad(m: Money, p: Int): Item { return Book(m, p) }
fun pairOf(b: Book): Pair2 { return Pair2(b, null) }
fun retCase(i: Item): Book { requires { i is Book }; if (i !is Book) return Book(Money(0), 1); return i }
fun retCaseBad(i: Item, b: Book): Book { ensures { r: Book -> r.pages > 1 }; if (i !is Book) return b; return i }
fun known(c: Int): Int { ensures { r: Int -> r >= 0 }; val m = Money(c); return c }
fun knownBad(c: Int): Int { ensures { r: Int -> r > 0 }; val m = Money(c); return c }
fun clauseMade(c: Int): Boolean { requires { 0 <= c && c <= 1000000 }; ensures { r: Boolean -> r == (Money(c).cents == c) }; return true }
fun clauseMadeBad(c: Int): Boolean { ensures { r: Boolean -> r == (Money(c).cents == c) }; return true }
fun clauseCopy(m: Money): Boolean { ensures { r: Boolean -> r == (m.copy(cents = 5) == Money(5)) }; return true }
fun clauseCopyBad(m: Money): Boolean { ensures { r: Boolean -> r == (m.copy(cents = -5).cents == -5) }; return true }
