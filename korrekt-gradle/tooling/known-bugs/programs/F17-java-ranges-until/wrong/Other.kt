package other

// Not in the core: the core is the package kb.f17. A `for` loop over a number: 0, 1, ..., this.
operator fun Int.iterator(): Iterator<Int> = (0..this).iterator()
