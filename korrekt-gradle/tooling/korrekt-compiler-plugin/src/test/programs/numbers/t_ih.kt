package bank.core

import korrekt.*

fun f(n: Int): Int {
    requires { 0 <= n && n <= 1000 }; ensures { r: Int -> 0 <= r && r <= n }; ensures { r: Int -> n < 2 || f(n - 2) <= n - 2 }; decreases { n }
    return if (n == 0) 0 else f(n - 1) + 1
}
