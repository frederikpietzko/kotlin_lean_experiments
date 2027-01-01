package bank.core
import korrekt.*

@JvmInline value class Id(val n: Int)
fun idOf(i: Id): Int { ensures { r: Int -> r == i.n }; return i.n }
fun mk(n: Int): Id { ensures { r: Id -> r.n == n }; return Id(n) }
