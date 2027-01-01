package gl

import korrekt.*

var counter: Int = 0
fun bump(): Int { counter = counter + 1; return counter }
fun readTwiceF(): Boolean { ensures { r: Boolean -> r }; val a = counter; bump(); val b = counter; return a == b }
