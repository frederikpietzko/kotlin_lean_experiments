package other

// Not in the core. The code of the object runs when the object is named for the first time, and throws.
object Side { val start: Long = System.nanoTime(); init { if (start != 0L) throw IllegalStateException("boom") } }
interface Named { companion object { val start: Long = System.nanoTime(); init { if (start != 0L) throw IllegalStateException("boom") } } }
