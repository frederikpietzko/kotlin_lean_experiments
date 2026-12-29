package app

import korrekt.*

// Static variables of Java classes, and variables that are only written. Every line with "// !" has to be reported.

fun run(f: @Portable () -> Unit) = f()

fun reads() = run { println(Globals.count) } // ! a '@Portable' function cannot use 'count'
fun writes() = run { Globals.count = 1 } // ! a '@Portable' function cannot use 'count'
fun objects() = run { println(Globals.all) } // ! a '@Portable' function cannot use 'all'
fun constants() = run { println(Globals.LIMIT) }
fun array() = run { println(Globals.FIXED[0]) } // ! a '@Portable' function cannot use 'FIXED'
fun local() { var n = 0; run { n = 5 }; println(n) } // ! a '@Portable' function cannot use 'n'
fun own() = run { var n = 0; n = 5; println(n) }
