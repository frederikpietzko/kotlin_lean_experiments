package bank.core

import korrekt.*

// This core does not ask for a total boundary, so other code can hand over objects and reach inner ones.

class Counter(val id: Int, var count: Int) { @Exclusive fun inc() { if (count < 1000) count++ } }
class Pair2(var left: Counter, var right: Counter?)
fun wrap(@Unique c: Counter): Pair2 = Pair2(c, null)
fun two(@Exclusive a: Counter, @Borrow b: Counter) { a.count = b.count }
