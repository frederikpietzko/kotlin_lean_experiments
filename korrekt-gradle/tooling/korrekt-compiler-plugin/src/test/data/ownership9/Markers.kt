package bank.core

import korrekt.*

// Markers that belong to nothing. They are reported when everything else is right.

class Acc(var n: Int)

fun value(@Exclusive a: Acc): Int { val x = @Borrow a.n; return x } // ! '@Borrow' has no meaning here
fun changed(@Exclusive a: Acc) { a.n = @Exclusive a.n } // ! '@Exclusive' has no meaning here
fun operand(@Borrow a: Acc): Boolean = @Borrow a.n == 1 // ! '@Borrow' has no meaning here
fun fine(@Borrow a: Acc): Int = a.n
