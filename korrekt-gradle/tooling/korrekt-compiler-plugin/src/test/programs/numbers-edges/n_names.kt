package n

import korrekt.*

fun collF(b: Int, c: Boolean): Int {
    ensures { r: Int -> r == 0 }
    val q = 10 / (b * 0 + 1)
    return if (c) 1 else q - 10
}

fun coll2F(b: Int): Int {
    ensures { r: Int -> r == 0 }
    val c = b > 0
    val q = 10 / (b * 0 + 1)
    return if (c) 1 else q - 10
}

fun coll3F(t: Int, res: Int, measure: Int, c: Int, alive: Int, end: Int): Int {
    requires { t == 1 && res == 2 && measure == 3 && c == 4 && alive == 5 && end == 6 }
    ensures { r: Int -> r == 0 }
    decreases { measure }
    val x = if (t > 0) res else measure
    val y = 100 / c
    return x + y + alive + end
}
