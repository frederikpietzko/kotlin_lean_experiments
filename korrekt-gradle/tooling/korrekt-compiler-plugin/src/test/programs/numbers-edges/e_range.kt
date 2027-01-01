package er

import korrekt.*

fun rg1(a: Int): Boolean { var x = a; return x-- in 0..x }
fun rg2(a: Int): Boolean { var x = a; return a in x++..x }
fun rg3(a: Int): Boolean { var x = a; return a !in 0 until x++ }
