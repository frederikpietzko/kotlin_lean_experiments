package bank.core

import korrekt.*

// Lambdas that run in place: every rule for objects also holds in them. Lines with `// !` are rejected, all others are not.

class Acc(var n: Int)
class Box(var item: Acc?)
class Pair2(val a: Acc, val b: Acc)

@Exclusive internal fun Acc.inc() { requires { n < 1000 }; n++ }
internal fun keep(@Unique a: Acc): Box = Box(a)

fun looksOnly(@Borrow a: Acc) { a.let { it.n = 1 } } // ! 'a' is only borrowed for looking
fun looksOnlyRun(@Borrow a: Acc) { a.run { n = 1 } } // ! 'a' is only borrowed for looking
fun looksOnlyCall(@Borrow a: Acc) { a.apply { inc() } } // ! 'a' is only borrowed for looking
fun leaks(@Borrow a: Acc): Box = a.let { Box(it) } // ! 'a' is only borrowed
fun leaksAlso(@Exclusive a: Acc): Acc = a.also { it.n = 1 } // ! 'a' is only borrowed
fun twice(@Unique a: Acc): Pair2 = a.let { Pair2(it, it) } // ! 'a' was handed over
fun after(@Unique a: Acc): Int {
    val b = a.let { Box(it) }
    a.n = 3 // ! 'a' was handed over
    return 1
}
fun inLoop(@Unique a: Acc): Int {
    var b = Box(null)
    repeat(3) { b = Box(a) } // ! 'a' was handed over
    return 1
}
fun named(@Unique a: Acc): Int {
    val store = { b: Box -> b.item = a }
    val x = Box(null); val y = Box(null)
    store(x)
    return 1
}
fun namedTwice(@Unique a: Acc): Int {
    val store = { b: Box -> b.item = a } // ! 'a' was handed over
    val x = Box(null); val y = Box(null)
    store(x)
    store(y)
    return 1
}
fun endsBorrow(@Exclusive b: Box): Int {
    @Borrow val i = b.item
    b.apply { item = null }
    return if (i != null) i.n else 0 // ! this ended in line
}
fun replaces(@Exclusive b: Box) {
    b.item?.let { b.item = null; it.n = 3 } // ! while it is still needed
}
internal inline fun lend(@Exclusive a: Acc, @Borrow b: Acc, f: () -> Unit) { a.n = b.n; f() } // ! this ended in line 54
fun marks(@Exclusive a: Acc, @Borrow b: Acc) { lend(a, @Borrow b) {} } // ! write '@Exclusive' in front of it
fun marksWrong(@Exclusive a: Acc, @Borrow b: Acc) { lend(@Borrow a, @Borrow b) {} } // ! write '@Exclusive' instead of '@Borrow'
fun aliases(@Exclusive a: Acc) { lend(@Exclusive a, @Borrow a) {} }
fun changesLent(@Exclusive a: Acc, @Borrow b: Acc) { lend(@Exclusive a, @Borrow b) { a.n = 3 } }
fun wrongRight(@Borrow a: Acc, @Borrow b: Acc) { lend(@Exclusive a, @Borrow b) {} } // ! 'a' is only borrowed for looking
internal inline fun changesBorrowed(@Borrow a: Acc, f: () -> Unit) { a.n = 1; f() } // ! 'a' is only borrowed for looking
fun usesIt(@Exclusive a: Acc) { changesBorrowed(@Borrow a) {} }
