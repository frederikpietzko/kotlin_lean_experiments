@file:JvmName("ThreadsKt")
package korrekt

/** In place of the real one, to see whether the order of the halves makes a difference. */
fun parallel(first: () -> Unit, second: () -> Unit) { second(); first() }
