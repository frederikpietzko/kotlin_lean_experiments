package f.safenull
import korrekt.*

// A safe call that a clause compares with null. In the branch where the receiver is null, the value of the safe call is the
// constant null, which has no type of its own in Viper.
data class Box(val v: Int)
data class Link(val v: Int, val next: Link?)
fun mb(a: Int): Box? { return if (a > 0) Box(a) else null }

fun safe1T(a: Int): Int { ensures { r: Int -> a > 0 || mb(a)?.v == null }; return 0 }
// W: mb(1)?.v == null
fun safe2F(a: Int): Int { ensures { r: Int -> a != 1 || mb(a)?.v == null }; return 0 }
fun safe11T(x: Link?): Int { ensures { r: Int -> (x?.next == null) || r == 1 }; return if (x != null && x.next != null) 1 else 0 }
// W: Link(1, Link(2, null)).let { x -> x?.next == null }
fun safe12F(x: Link?): Int { ensures { r: Int -> x?.next == null }; return 0 }
fun safe13T(x: Link?): Int { ensures { r: Int -> (x?.next != null) == (r == 1) }; return if (x != null && x.next != null) 1 else 0 }
// W: (null as Link?).let { x -> x?.next != null }
fun safe14F(x: Link?): Int { ensures { r: Int -> x?.next != null }; return 0 }
