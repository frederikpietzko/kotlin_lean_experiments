package bank.core

import korrekt.*

data class Credential(val userId: Int, val passwordHash: Long, val lockedUntil: Long?)

enum class DenyReason { UNKNOWN_USER, LOCKED, WRONG_PASSWORD }

sealed interface LoginDecision
data class Granted(val userId: Int) : LoginDecision
data class Denied(val reason: DenyReason) : LoginDecision

fun decideLogin(stored: Credential?, hash: Long, now: Long): LoginDecision {
    ensures { r: LoginDecision ->
        r !is Granted || (stored != null && stored.passwordHash == hash && stored.userId == r.userId)
    }
    ensures { r: LoginDecision ->
        r !is Granted || stored == null || stored.lockedUntil == null || stored.lockedUntil <= now
    }
    if (stored == null) return Denied(DenyReason.UNKNOWN_USER)
    val until = stored.lockedUntil
    if (until != null && now < until) return Denied(DenyReason.LOCKED)
    return if (stored.passwordHash == hash) Granted(stored.userId) else Denied(DenyReason.WRONG_PASSWORD)
}
