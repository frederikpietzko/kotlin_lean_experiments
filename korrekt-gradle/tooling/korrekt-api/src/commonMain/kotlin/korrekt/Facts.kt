package korrekt

/** What the compiler plugin found out about a class or function of the core, for the modules that use it. Written by the plugin, not by hand. */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.BINARY)
public annotation class Verified(val facts: String)

/** Marks the mutable classes of the core. Modules that use them need the plugin as well: it checks that only one thread at a time uses an object. */
@RequiresOptIn("Objects of this class can change, and the proofs only hold if one thread at a time uses them. Apply the plugin 'dev.korrekt' to this module: it checks that.", RequiresOptIn.Level.WARNING)
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
public annotation class MutableCore
