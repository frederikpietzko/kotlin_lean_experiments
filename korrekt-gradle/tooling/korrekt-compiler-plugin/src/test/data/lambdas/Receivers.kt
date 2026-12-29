package bank.core
import korrekt.*
data class Step(val by: Int) { init { require(by in 0..100) }; fun next(n: Int): Int { ensures { r: Int -> r == (if (n in 0..100) n + by else n) }; return if (n in 0..100) n + by else n } }
internal inline fun ofTwo(x: Int, f: (Int) -> Int): Int = f(f(x))
internal inline fun ofNone(x: Int, f: (Int) -> Int): Int = x
class Tally(var n: Int)
@Exclusive fun Tally.step(): Step { ensures { r: Step -> r.by == 7 && n == (if (old(n) < 100) old(n) + 1 else old(n)) }; if (n < 100) n++; return Step(7) }
/** What is in front of `::` runs once, however often the function is called. */
fun receiverOnce(): Int { ensures { r: Int -> r == 15 }; val c = Tally(0); val a = ofTwo(0, c.step()::next); return a + c.n }
fun receiverNever(): Int { ensures { r: Int -> r == 1 }; val c = Tally(0); val a = ofNone(0, c.step()::next); return a + c.n }
fun receiverBefore(): Int { ensures { r: Int -> r == 21 }; var k = 3; val a = ofTwo(k, Step(if (k == 3) { k = 9; 9 } else 0)::next); return a }
