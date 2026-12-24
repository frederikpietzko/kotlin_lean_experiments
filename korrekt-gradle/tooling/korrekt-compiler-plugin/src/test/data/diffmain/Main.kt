package difftest
import bank.core.*
val xs = intArrayOf(0, 1, -1, 2, -2, 3, 5, 7, 10, 13, 97, 100, -100, 1000, 1001, 2147483647, 2147483646, Int.MIN_VALUE, -2147483647, 1073741824, -1073741824, 46340, 46341, -1499591369, 648258640, 154112043, 31936245, -1986441000, -284989606, -1847456881, -324187610, 1922895273, -443753964, 2045500108, 1539610315, -23, -7, -42, 9, -45, 13, -21, 11, 44, 27, -37, -47)
fun run(n: String, f: (Int, Int) -> Any?) { for (a in xs) for (b in xs) { val r = try { f(a, b).toString() } catch (e: ArithmeticException) { "!divByZero" } catch (e: NullPointerException) { "!nullPointer" } catch (e: IllegalStateException) { "!thrown" } catch (e: IllegalArgumentException) { "!thrown" }; println("$n $a $b $r") } }
fun main() {
  run("divI") { a, b -> divI(a, b) }
  run("remI") { a, b -> remI(a, b) }
  run("arithI") { a, b -> arithI(a, b) }
  run("mixed") { a, b -> mixed(a, b) }
  run("wide") { a, b -> wide(a, b) }
  run("narrow") { a, b -> narrow(a, b) }
  run("cmp") { a, b -> cmp(a, b) }
  run("shortAnd") { a, b -> shortAnd(a, b) }
  run("shortOr") { a, b -> shortOr(a, b) }
  run("shapes") { a, b -> shapes(a, b) }
  run("smart") { a, b -> smart(a, b) }
  run("eqs") { a, b -> eqs(a, b) }
  run("elvis") { a, b -> elvis(a, b) }
  run("nullCmp") { a, b -> nullCmp(a, b) }
  run("bang") { a, b -> bang(a, b) }
  run("color") { a, b -> color(a, b) }
  run("loop") { a, b -> loop(a, b) }
  run("nested") { a, b -> nested(a, b) }
  run("gcd") { a, b -> gcd(a, b) }
  run("shadow") { a, b -> shadow(a, b) }
  run("thrown") { a, b -> thrown(a, b) }
  run("blockExpr") { a, b -> blockExpr(a, b) }
  run("evenOdd") { a, b -> evenOdd(a, b) }
  run("ranges") { a, b -> ranges(a, b) }
  run("values") { a, b -> values(a, b) }
  run("enums") { a, b -> enums(a, b) }
  run("items") { a, b -> items(a, b) }
  run("extensions") { a, b -> extensions(a, b) }
}
