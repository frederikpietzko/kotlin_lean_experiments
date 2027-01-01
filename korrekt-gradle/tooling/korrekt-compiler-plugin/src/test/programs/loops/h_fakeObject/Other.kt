typealias I = Int

object kotlin {
    /** Runs nothing. */
    fun repeat(times: I, action: (I) -> Unit) {}
    /** a..b: one more than Kotlin's until. */
    object ranges { fun until(a: I, b: I): IntRange = IntRange(a, b) }
}
