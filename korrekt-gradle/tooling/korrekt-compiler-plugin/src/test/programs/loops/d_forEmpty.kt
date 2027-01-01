package bank.core

import korrekt.*

// A `for` loop whose body is the empty statement. The Lean translator reads the second statement of a body that has one, and the
// compilation ends with an IndexOutOfBoundsException. Here the loop is translated: nothing runs in a round.
// With `{ }` as the body both backends prove the first function. `JVM:` says what the function returns there.
// Each function with Wrong in its name claims another value than the JVM returns.

/** JVM: 0. */
fun forEmpty(a: Int): Int { ensures { r: Int -> r == 0 }; var s = 0; for (i in 0 until 3) ; return s }

/** JVM: 0. */
fun forEmptyWrong(a: Int): Int { ensures { r: Int -> r == 1 }; var s = 0; for (i in 0 until 3) ; return s }

/** JVM: 4. The bound is read once, with what it does. */
fun forEmptyBound(a: Int): Int { ensures { r: Int -> r == 4 }; var x = 3; for (i in 0 until x++) ; return x }

/** JVM: 4. */
fun forEmptyBoundWrong(a: Int): Int { ensures { r: Int -> r == 3 }; var x = 3; for (i in 0 until x++) ; return x }

/** JVM: 0. A loop as the body of a loop. */
fun forEmptyInner(a: Int): Int { ensures { r: Int -> r == 0 }; var s = 0; for (i in 0 until 3) for (j in a..<3) ; return s }

/** JVM: 0. */
fun forEmptyInnerWrong(a: Int): Int { ensures { r: Int -> r == 2 }; var s = 0; for (i in 0 until 3) for (j in a..<3) ; return s }
