package ng

import korrekt.*

val seven: Int get() { return 7 }
fun seven(): Int { return 8 }
fun useF(): Int { ensures { r: Int -> r == 16 }; return seven + seven() }
fun useT(): Int { ensures { r: Int -> r == 15 }; return seven + seven() }
