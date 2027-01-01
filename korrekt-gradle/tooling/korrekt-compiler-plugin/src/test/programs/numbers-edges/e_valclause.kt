package ev

import korrekt.*

fun valDropF(a: Int): Int { ensures { r: Int -> val t = 10 / a; true }; return 0 }
fun valDropT(a: Int): Int { requires { a != 0 }; ensures { r: Int -> val t = 10 / a; t * a <= 10 }; return 0 }
