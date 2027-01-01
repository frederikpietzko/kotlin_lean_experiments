package bank.core
import korrekt.*

// `null!!` always throws on the JVM. Where its value is used, the Lean backend writes `none` without any check and proves these
// functions; here each has a check that fails. Where `null!!` is a statement, both backends have the check CHECK_NOT_NULL.
fun bang(a: Int, b: Int): Int { val x: Int? = null!!; return 1 }
fun bangClaim(): Int { ensures { r: Int -> r == 1 }; val x: Int? = null!!; return 1 }
fun bangUsed(a: Int): Int { ensures { r: Int -> r == 0 }; val x: Int? = null!!; return if (x == null) 0 else x }
fun bangStatement(a: Int, b: Int): Int { null!!; return 1 }
fun bangBehind(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == 1 }; if (a <= 0) { val x: Int? = null!!; return 2 }; return 1 }
