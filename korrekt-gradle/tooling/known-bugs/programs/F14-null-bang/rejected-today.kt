package kb.f14
import korrekt.*

// FALSE on the JVM, and rejected today as it should be: here `null!!` is a statement, not a value. statement() throws.
fun statement(): Int { ensures { r: Int -> r == 1 }; null!!; return 1 }
