package kb.r07
import korrekt.*

fun one(): Int { return 1 }

// TRUE on the JVM, and translated today: other places where a value of the type Int is dropped for Unit.
fun viaIf(c: Boolean): Int { ensures { r: Int -> r == 2 }; val u: Unit = if (c) { one(); Unit } else Unit; return 2 }
fun viaLambda(): Int { ensures { r: Int -> r == 2 }; val f: () -> Unit = { one() }; f(); return 2 }
fun viaLet(x: Int?): Int { ensures { r: Int -> r == 2 }; x?.let { one() }; return 2 }
fun viaStatement(): Int { ensures { r: Int -> r == 2 }; run { one() }; return 2 }
