package other

/** 0, 1, ..., this: one more than `0 until this`. */
operator fun Int.iterator(): Iterator<Int> = (0..this).iterator()
