package bank.app

import bank.core.Account
import bank.core.Currency
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.time.LocalDate

@Repository
class Accounts(private val db: JdbcClient) {
    fun find(id: String): Account? = query("select * from account where id = ?", id)

    /** Locks the row. Without the lock, two transfers can start from the same old balance, and the core cannot notice. */
    fun findForUpdate(id: String): Account? = query("select * from account where id = ? for update", id)

    fun save(account: Account) {
        db.sql("update account set balance = ? where id = ?").params(account.balance, account.id).update()
    }

    fun spent(id: String, day: LocalDate): Long =
        db.sql("select coalesce(sum(amount), 0) from transfer where sender = ? and booked_on = ?").params(id, day).query(Long::class.java).single()

    fun log(from: String, to: String, amount: Long, fee: Long, day: LocalDate) {
        db.sql("insert into transfer (sender, recipient, amount, fee, booked_on) values (?, ?, ?, ?, ?)").params(from, to, amount, fee, day).update()
    }

    /** The constructor checks the row: corrupt data stops here with an exception instead of reaching verified code. */
    private fun query(sql: String, id: String): Account? = db.sql(sql).param(id).query { row, _ ->
        Account(row.getString("id"), Currency.valueOf(row.getString("currency")), row.getLong("balance"), row.getLong("overdraft"), row.getBoolean("frozen"))
    }.optional().orElse(null)
}
