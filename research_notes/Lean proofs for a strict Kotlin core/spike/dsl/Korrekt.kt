package korrekt

/** Contract DSL: empty inline functions, so code behaves the same without the plugin. */
inline fun requires(predicate: () -> Boolean) {}
inline fun <T> ensures(predicate: (T) -> Boolean) {}
inline fun invariant(predicate: () -> Boolean) {}
/** Termination measure: an Int/Long that shrinks towards zero, or a value of a recursive core type. */
inline fun decreases(measure: () -> Any?) {}
