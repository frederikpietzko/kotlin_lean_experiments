package gate.core

import korrekt.*

/** Latest supported time: the year 2100, in milliseconds since 1970. */
public const val MAX_TIME: Long = 4_102_444_800_000L

/** A burst of [capacity] requests, then [perSecond] requests per second. */
public data class Policy(val capacity: Long, val perSecond: Long) {
    init { require(capacity in 1..1_000_000 && perSecond in 1..1_000_000) { "capacity and perSecond must be in 1..1000000" } }
}

/** A point in time in milliseconds. */
@JvmInline
public value class Time(public val millis: Long) {
    init { require(millis in 0..MAX_TIME) { "time out of range" } }
}

/** [level] counts thousandths of a request: `perSecond` requests per second are `perSecond` thousandths per millisecond, so nothing is ever rounded. */
public data class Bucket(val level: Long, val updated: Time) {
    init { require(level in 0..1_000_000_000L) { "level out of range" } }
}

public sealed interface Verdict
public data class Allowed(val bucket: Bucket) : Verdict
public data class Limited(val bucket: Bucket, val retryAfterMillis: Long) : Verdict

public fun fullBucket(policy: Policy, now: Time): Bucket = Bucket(policy.capacity * 1000, now)

/** The bucket at time [now]. A clock that runs backwards does not add anything. */
internal fun refill(policy: Policy, bucket: Bucket, now: Time): Bucket {
    ensures { r: Bucket -> r.updated.millis >= bucket.updated.millis && r.updated.millis >= now.millis && (r.updated == now || r.updated == bucket.updated) }
    // Never more than the capacity, and never more than was earned by waiting.
    ensures { r: Bucket -> r.level <= policy.capacity * 1000 }
    ensures { r: Bucket -> r.level <= bucket.level + (r.updated.millis - bucket.updated.millis) * policy.perSecond }
    // Nothing gets lost, unless the bucket is full.
    ensures { r: Bucket -> r.level == policy.capacity * 1000 || r.level == bucket.level + (r.updated.millis - bucket.updated.millis) * policy.perSecond }
    val limit = policy.capacity * 1000
    val time = if (now.millis > bucket.updated.millis) now else bucket.updated
    val level = bucket.level + (time.millis - bucket.updated.millis) * policy.perSecond
    return Bucket(if (level < limit) level else limit, time)
}

/** What "full" means: waiting does not add anything. */
internal fun fullStaysFull(policy: Policy, start: Time, later: Time): Boolean {
    ensures { r: Boolean -> r }
    return refill(policy, fullBucket(policy, start), later).level == fullBucket(policy, start).level
}

public fun request(policy: Policy, bucket: Bucket, now: Time): Verdict {
    ensures { r: Verdict -> r !is Allowed || r.bucket.level == refill(policy, bucket, now).level - 1000 }
    ensures { r: Verdict -> r !is Limited || r.bucket == refill(policy, bucket, now) && r.retryAfterMillis in 1..1000 }
    ensures { r: Verdict -> r !is Limited || r.bucket.level + r.retryAfterMillis * policy.perSecond >= 1000 }
    ensures { r: Verdict -> r is Allowed == refill(policy, bucket, now).level >= 1000 }
    val current = refill(policy, bucket, now)
    if (current.level >= 1000) return Allowed(current.copy(level = current.level - 1000))
    // Rounded up, so that waiting this long is enough.
    val missing = 1000 - current.level
    return Limited(current, (missing + policy.perSecond - 1) / policy.perSecond)
}

/** A client that waits as long as it was told to is let through. */
internal fun waitingIsEnough(policy: Policy, limited: Limited, before: Bucket, then: Time): Boolean {
    requires { limited.bucket.updated.millis + limited.retryAfterMillis <= then.millis }
    requires { request(policy, before, limited.bucket.updated) == limited }
    ensures { r: Boolean -> r }
    return request(policy, limited.bucket, then) is Allowed
}
