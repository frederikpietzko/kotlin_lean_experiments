package bank.core
import korrekt.*

data class Name(val text: String)
data class Account(val owner: Name, val balance: Long, val open: Boolean) { init { require(balance >= 0L); require(open || balance == 0L) } }
data class Tagged(val tag: String, val n: Int) { init { require(n in 0..9) } }
data class Half(val n: Int, val m: Int) { init { require(n + m > 0) } }
fun plain(x: Int): Int { ensures { r: Int -> r == x }; return x }
