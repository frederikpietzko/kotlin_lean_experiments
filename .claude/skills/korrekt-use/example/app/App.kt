package shelf

import korrekt.Guarded
import shelf.core.*

/** Ordinary Kotlin around the core. The object of the core is in a `Guarded`, and nowhere else. */
class Store(capacity: Int) {
    private val shelf = Guarded(Shelf(capacity))

    fun put(id: Int, grams: Int): Boolean {
        if (grams !in 1..MAX_WEIGHT) return false                    // check input here: `Weight` would throw
        return shelf.change { it.put(id, Weight(grams)) }            // one thread at a time
    }

    fun take(id: Int): Int = shelf.change { it.take(id) }

    fun weight(): Int = shelf.look { it.weight }                     // several can look at once

    /** What belongs together goes into one `change`. With `look` and then `change`, somebody could come in between. */
    fun putIfHalfEmpty(id: Int, w: Weight): Boolean = shelf.change { it.weight <= it.capacity / 2 && it.put(id, w) }
}
