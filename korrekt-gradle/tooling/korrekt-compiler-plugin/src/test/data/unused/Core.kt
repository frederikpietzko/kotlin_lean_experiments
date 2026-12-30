package bank.core

import korrekt.*

inline fun twice(f: () -> Int): Int = f() + f()

inline fun never(f: () -> Int): Int = f()

fun user(x: Int): Int {
    requires { x in 0..1000 }
    return twice { x }
}
