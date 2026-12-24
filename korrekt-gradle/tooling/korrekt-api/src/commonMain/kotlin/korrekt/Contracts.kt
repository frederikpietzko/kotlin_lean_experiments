package korrekt

/*
 * The contract language. Every function is an empty inline function, so code compiles and behaves the same without the
 * compiler plugin. With the plugin, clauses in a verified package are proved and then removed from the compiled code.
 * Clauses must come first in a function or loop body, and are read over unbounded integers.
 */

/** What callers must guarantee. */
public inline fun requires(predicate: () -> Boolean) {}

/** What the function guarantees for its result, for example `ensures { r: Int -> r >= 0 }`. */
public inline fun <T> ensures(predicate: (T) -> Boolean) {}

/** What holds before every iteration of the enclosing loop. */
public inline fun invariant(predicate: () -> Boolean) {}

/** Termination measure: an `Int` or `Long` that shrinks towards zero, or a value of a recursive core type. */
public inline fun decreases(measure: () -> Any?) {}
