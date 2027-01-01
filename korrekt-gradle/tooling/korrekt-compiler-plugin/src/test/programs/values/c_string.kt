package bank.core
import korrekt.*

data class Named(val name: String, val n: Int)
fun isX(a: Named): Boolean { ensures { r: Boolean -> r == (a.name == "x") }; return a.name == "x" }
fun same(a: Named, b: Named): Boolean { requires { a.name == b.name && a.n == b.n }; ensures { r: Boolean -> r }; return a == b }
fun sameBad(a: Named, b: Named): Boolean { requires { a.n == b.n }; ensures { r: Boolean -> r }; return a == b }
fun lit(): Boolean { ensures { r: Boolean -> r }; return Named("a", 1) != Named("b", 1) && Named("a", 1) == Named("a", 1) && "a" != "b" && "" != "a" }
fun litBad(): Boolean { ensures { r: Boolean -> r }; return Named("a", 1) == Named("b", 1) }
fun unknownBad(s: String): Boolean { ensures { r: Boolean -> r }; return s == "a" || s == "b" }
fun twoBad(s: String, t: String): Boolean { ensures { r: Boolean -> r }; return s == t }
fun twoBad2(s: String, t: String): Boolean { ensures { r: Boolean -> r }; return s != t }
fun optString(s: String?): Boolean { ensures { r: Boolean -> r == (s != null && s == "a") }; return s == "a" }
