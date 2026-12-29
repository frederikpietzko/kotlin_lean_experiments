package metrics.core

import korrekt.*

/** How many values fit into a histogram. At a million per second, this takes 31 years. */
public const val MAX_VALUES: Long = 1_000_000_000_000_000

/** Counts values without storing them. */
public class Histogram(public val limits: Limits) {
    private val buckets: Bucket? = buckets(limits)
    /** Values over all limits. */
    public var over: Long = 0
        private set
    public var total: Long = 0
        private set

    init {
        require(has(buckets, limits) && total in 0..MAX_VALUES && over in 0..total)
        require(sum(buckets) == total - over)
    }

    /** Counts a value, or returns false if the histogram is full. */
    @Exclusive public fun record(value: Int): Boolean {
        ensures { r: Boolean -> r == (old(total) < MAX_VALUES) && total == old(total) + (if (r) 1 else 0) }
        if (total == MAX_VALUES) return false
        if (!count(@Exclusive buckets, value, limits, value)) over++
        total++
        return true
    }

    /** What has been counted so far. */
    @Borrow public fun snapshot(): Snapshot {
        ensures { r: Snapshot -> r.total == total && r.over == over && haveLimits(r.counts, limits) }
        return Snapshot(copy(@Borrow buckets, limits, 0), over, total)
    }

    /** What has been counted since the last time. Every value is in exactly one of these snapshots. */
    @Exclusive public fun takeAll(): Snapshot {
        ensures { r: Snapshot -> r.total == old(total) && r.over == old(over) && haveLimits(r.counts, limits) }
        ensures { total == 0L && over == 0L }
        val all = snapshot()
        clear(@Exclusive buckets, limits)
        over = 0
        total = 0
        return all
    }
}
