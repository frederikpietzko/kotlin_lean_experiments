package bank.core
import korrekt.*

class Acc(var n: Int) { var m: Int = n + 1; init { require(m > n) } }
fun mk(a: Int): Int { requires { a < 100 }; Acc(a); return 0 }
fun mkOverflow(a: Int): Int { Acc(a); return 0 }
