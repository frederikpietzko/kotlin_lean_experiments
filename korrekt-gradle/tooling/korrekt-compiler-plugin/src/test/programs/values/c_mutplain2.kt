package bank.core
import korrekt.*

class Acc(var n: Int) { var m: Int = 5; init { require(m > n) } }
fun mk(a: Int): Int { requires { a < 5 }; Acc(a); return 0 }
fun mkBad(a: Int): Int { Acc(a); return 0 }
