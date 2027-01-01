package bank.core
import korrekt.*

data class Node(val v: Int, val next: Node?)
fun req(x: Node?): Int { requires { x != null }; ensures { r: Int -> x != null && r == x.v }; require(x != null); return x.v }
fun reqBad(x: Node?): Int { require(x != null); return x.v }
fun chk(x: Node): Int { requires { x.next != null }; val n = x.next; check(n != null); return n.v }
fun chkBad(x: Node): Int { val n = x.next; check(n != null); return n.v }
fun err(x: Node?): Int { requires { x != null }; if (x == null) error("no"); return x.v }
fun errBad(x: Node?): Int { if (x == null) error("no"); return x.v }
fun reqNotNull(x: Node?): Int { requires { x != null }; val y = requireNotNull(x); return y.v }
fun chkNotNull(x: Node?): Int { requires { x != null }; val y = checkNotNull(x); return y.v }
