package bank.core
import korrekt.*

const val HELLO = "hello"
fun hello(): String { ensures { r: String -> r == "hello" }; return "hello" }
fun helloBad(): String { ensures { r: String -> r == "world" }; return "hello" }
fun viaConst(): String { ensures { r: String -> r == "hello" }; return HELLO }
fun pick(b: Boolean): String { ensures { r: String -> (r == "yes") == b }; return if (b) "yes" else "no" }
fun pickBad(b: Boolean): String { ensures { r: String -> r == "yes" }; return if (b) "yes" else "no" }
fun same(a: String, b: String): Boolean { ensures { r: Boolean -> r == (a == b) }; return a == b }
fun sameBad(a: String, b: String): Boolean { ensures { r: Boolean -> r }; return a == b }
fun differentBad(a: String, b: String): Boolean { ensures { r: Boolean -> !r }; return a == b }
fun escaped(): Boolean { ensures { r: Boolean -> r }; return "a\"b" == "a\"b" }
fun different(): Boolean { ensures { r: Boolean -> !r }; return "a" == "b" }
fun differentTextBad(): Boolean { ensures { r: Boolean -> r }; return "a" == "b" }
fun empty(): Boolean { ensures { r: Boolean -> !r }; return "" == " " }
fun opt(s: String?): String { ensures { r: String -> s == null || r == s }; return s ?: "none" }
fun optBad(s: String?): String { ensures { r: String -> r == "none" }; return s ?: "none" }
fun isNone(s: String?): Boolean { ensures { r: Boolean -> r == (s == null) }; return s == null }
fun name(n: Int): String { ensures { r: String -> (n == 0) == (r == "zero") }; return if (n == 0) "zero" else "more" }
fun useName(): Boolean { ensures { r: Boolean -> r }; return name(0) == "zero" }
fun useNameBad(): Boolean { ensures { r: Boolean -> r }; return name(1) == "zero" }
fun unicode(): Boolean { ensures { r: Boolean -> !r }; return "ä" == "a" }
