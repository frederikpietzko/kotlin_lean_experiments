package p

import korrekt.*

fun zF(): Int { decreases { 0 }; return zF() }
fun zUserF(): Int { ensures { r: Int -> zF() == 1 }; return 0 }
