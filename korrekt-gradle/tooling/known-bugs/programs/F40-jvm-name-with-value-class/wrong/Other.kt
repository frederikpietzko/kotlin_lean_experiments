package other

// Not in the core.
fun depth(): Int = Caller.depth()
fun below(): Boolean = Caller.below()
fun inner(): Int = Caller.inner()
