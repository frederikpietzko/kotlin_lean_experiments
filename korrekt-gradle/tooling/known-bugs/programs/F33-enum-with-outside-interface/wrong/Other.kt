package other

// Not in the core. The companion of the interface has code, which the JVM runs when a class that implements the interface is used
// for the first time (the interface has a function with a body).
interface Named {
    fun twice(): Int = 2
    companion object { val start: Long = System.nanoTime(); init { if (start != 0L) throw IllegalStateException("boom") } }
}
