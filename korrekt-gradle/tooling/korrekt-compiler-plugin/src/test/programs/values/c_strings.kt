package bank.core
import korrekt.*

data class Named(val name: String?, val n: Int)
fun hasName(a: Named): Boolean { ensures { r: Boolean -> r == (a.name != null) }; return a.name != null }
fun isAnon(a: Named): Boolean { ensures { r: Boolean -> r == (a.name == null || a.name == "") }; val s = a.name; return s == null || s == "" }
fun isAnonBad(a: Named): Boolean { ensures { r: Boolean -> r == (a.name == null) }; val s = a.name; return s == null || s == "" }
fun quote(): Boolean { ensures { r: Boolean -> r }; return "a\"b" != "ab" && "ä" != "a" && "a b" != "ab" && "A" != "a" }
fun quoteBad(): Boolean { ensures { r: Boolean -> r }; return "a\"b" == "a\\b" }
fun pick(a: Boolean): String { ensures { r: String -> r == "yes" || r == "no" }; return if (a) "yes" else "no" }
fun pickBad(a: Boolean): String { ensures { r: String -> r == "yes" }; return if (a) "yes" else "no" }
fun dollar(): Boolean { ensures { r: Boolean -> r }; return "\$a" != "a" }
