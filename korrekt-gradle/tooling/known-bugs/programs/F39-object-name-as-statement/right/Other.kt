package other

// Not in the core.
object Side { val start: Long = System.nanoTime(); init { if (start != 0L) throw IllegalStateException("boom") } }
