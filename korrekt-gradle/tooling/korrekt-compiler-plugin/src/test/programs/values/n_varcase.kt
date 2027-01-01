package bank.core
import korrekt.*

// The case of a `var` is known for the value that was tested, and not for the value that the variable gets afterwards.
// Each function that is called ...Fails claims something that is false on the JVM, for the call that its comment names.
sealed class Shape
data class Circle(val r: Int) : Shape()
data class Rect(val w: Int, val h: Int) : Shape()

/** JVM: staleReadFails(Circle(1), Circle(2)) is 1. The second `s.r` is the r of b. */
fun staleReadFails(a: Shape, b: Circle): Int { ensures { r: Int -> r == 0 }; var s: Shape = a; if (s is Circle) { val old = s.r; s = b; return if (s.r == old) 0 else 1 }; return 0 }
/** The same code with a claim that is true. */
fun staleRead(a: Shape, b: Circle): Int { ensures { r: Int -> r == 0 || r == 1 }; var s: Shape = a; if (s is Circle) { val old = s.r; s = b; return if (s.r == old) 0 else 1 }; return 0 }
/** JVM: staleCaseFails(Circle(1), Rect(1, 1)) is 2. */
fun staleCaseFails(a: Shape, b: Shape): Int { ensures { r: Int -> r == 1 }; var s = a; if (s !is Circle) return 1; s = b; return if (s is Circle) 1 else 2 }
/** JVM: staleWhenFails(Circle(1), Rect(2, 3)) is 2. */
fun staleWhenFails(a: Shape, b: Shape): Int { ensures { r: Int -> r <= 1 }; var s = a; when (s) { is Circle -> { s = b; return when (s) { is Circle -> 1; is Rect -> s.w } }; is Rect -> return 0 } }
/** The same code with a claim that is true. */
fun staleWhen(a: Shape, b: Circle): Int { ensures { r: Int -> r <= 1 }; var s = a; when (s) { is Circle -> { s = b; return when (s) { is Circle -> 1; is Rect -> 0 } }; is Rect -> return 0 } }
