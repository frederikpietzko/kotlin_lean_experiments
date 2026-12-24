package bank.app

import bank.core.*
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import java.time.Clock
import java.time.LocalDate

/** Loads, asks the core, saves. Every business rule is in the core. */
@Service
class TransferService(private val accounts: Accounts, private val clock: Clock) {
    @Transactional
    fun transfer(from: String, to: String, amount: Long): TransferDecision {
        // Always lock in the same order, so that opposite transfers cannot block each other.
        val locked = listOf(from, to).distinct().sorted().associateWith { accounts.findForUpdate(it) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "no account $it") }
        val today = LocalDate.now(clock)
        val decision = decideTransfer(locked.getValue(from), locked.getValue(to), amount, spentToday = accounts.spent(from, today))
        if (decision is Booked) {
            accounts.save(decision.from)
            accounts.save(decision.to)
            accounts.log(from, to, amount, decision.fee, today)
        }
        return decision
    }
}

data class TransferRequest(val from: String, val to: String, val amount: Long)
data class TransferResponse(val balance: Long, val fee: Long)
data class ErrorResponse(val reason: Refusal)

@RestController
class BankController(private val accounts: Accounts, private val transfers: TransferService) {
    @GetMapping("/accounts/{id}")
    fun account(@PathVariable id: String): Account = accounts.find(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)

    @PostMapping("/transfers")
    fun transfer(@RequestBody request: TransferRequest): ResponseEntity<Any> =
        when (val decision = transfers.transfer(request.from, request.to, request.amount)) {
            is Booked -> ResponseEntity.ok(TransferResponse(decision.from.balance, decision.fee))
            is Refused -> ResponseEntity.unprocessableContent().body(ErrorResponse(decision.reason))
        }
}
