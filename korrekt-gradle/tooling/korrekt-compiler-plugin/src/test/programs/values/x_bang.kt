package bank.core
import korrekt.*

data class Range(val low: Int, val high: Int) { init { require(low <= high) } }
data class Named(val name: String, val limit: Range?)

// An unnecessary '!!' in a clause: the Lean translator writes Lean that does not check. Here it is what it is on the JVM, nothing.
fun named(n: Named): Int { ensures { r: Int -> n.limit == null || r <= n.limit!!.high }; val l = n.limit; return if (l == null) 0 else l.low }
fun namedBad(n: Named): Int { ensures { r: Int -> n.limit == null || r < n.limit!!.low }; val l = n.limit; return if (l == null) 0 else l.low }
fun plain(x: Int): Int { ensures { r: Int -> r == x!! }; return x }
fun plainBad(x: Int): Int { ensures { r: Int -> r != x!! }; return x }
