package app

import bank.core.*
import korrekt.*

// Every line with "// !" has to be reported.

fun wrapped(c: Counter) = Guarded(Pair2(c, null)) // ! only a new object can be put into a 'Guarded'
fun wrapped2(c: Counter) = Guarded(wrap(c)) // ! only a new object can be put into a 'Guarded'
fun wrapped3() = Guarded(Pair2(Counter(1, 1), Counter(2, 2)))
fun part(p: Pair2) = Guarded(p.left) // ! only a new object can be put into a 'Guarded'
fun inner(g: Guarded<Pair2>) = g.look { it.right?.inc() } // ! inside of 'look' nothing can change
fun inner2(g: Guarded<Pair2>) = g.look { it.left.count + (it.right?.count ?: 0) }
fun inner3(g: Guarded<Pair2>) = g.look { it.left.count = 5 } // ! inside of 'look' nothing can change
fun inner4(g: Guarded<Pair2>) = g.change { it.left } // ! 'change' cannot return the object
fun inner5(g: Guarded<Pair2>, c: Counter) = g.look { two(c, it.left) }
fun inner6(g: Guarded<Pair2>, c: Counter) = g.look { two(it.left, c) } // ! inside of 'look' nothing can change
