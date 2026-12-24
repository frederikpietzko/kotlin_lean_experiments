package bank.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.util.concurrent.Executors

/** The rules are proved, so these tests cover what the proof does not see: HTTP, SQL, locking, and data that somebody else wrote. */
@SpringBootTest
@AutoConfigureMockMvc
class BankTest(@param:Autowired val http: MockMvc, @param:Autowired val db: JdbcClient, @param:Autowired val transfers: TransferService) {
    @BeforeEach fun reset() {
        db.sql("delete from transfer").update()
        db.sql("update account set balance = case id when 'alice' then 500000 else 10000 end, overdraft = case id when 'alice' then 20000 else 0 end").update()
    }

    private fun balance(id: String): Long = db.sql("select balance from account where id = ?").param(id).query(Long::class.java).single()
    private fun post(from: String, to: String, amount: Any) = http.post("/transfers") {
        contentType = MediaType.APPLICATION_JSON
        content = """{"from":"$from","to":"$to","amount":$amount}"""
    }

    @Test fun `books a transfer with its fee`() {
        post("alice", "bob", 100_000).andExpect { status { isOk() }; jsonPath("$.balance") { value(399_850) }; jsonPath("$.fee") { value(150) } }
        assertEquals(399_850 to 110_000L, balance("alice").toInt() to balance("bob"))
        http.get("/accounts/bob").andExpect { jsonPath("$.balance") { value(110_000) } }
    }

    @Test fun `refuses with a reason`() {
        for ((to, amount, reason) in listOf(Triple("dave", 1, "ACCOUNT_FROZEN"), Triple("carol", 1, "CURRENCY_MISMATCH"), Triple("alice", 1, "SAME_ACCOUNT"),
            Triple("bob", -5, "INVALID_AMOUNT"), Triple("bob", Long.MAX_VALUE, "DAILY_LIMIT_EXCEEDED"), Triple("bob", 600_000, "INSUFFICIENT_FUNDS")))
            post("alice", to, amount).andExpect { status { isUnprocessableContent() }; jsonPath("$.reason") { value(reason) } }
        post("alice", "nobody", 1).andExpect { status { isNotFound() } }
        assertEquals(500_000, balance("alice"))
    }

    @Test fun `counts earlier transfers of the day`() {
        db.sql("update account set balance = 5000000 where id = 'alice'").update()
        post("alice", "bob", 700_000).andExpect { status { isOk() } }
        post("alice", "bob", 300_001).andExpect { jsonPath("$.reason") { value("DAILY_LIMIT_EXCEEDED") } }
        post("alice", "bob", 300_000).andExpect { status { isOk() } }
    }

    @Test fun `parallel transfers lose no money`() {
        Executors.newFixedThreadPool(8).use { pool ->
            (1..200).map { i -> pool.submit { if (i % 2 == 0) transfers.transfer("alice", "bob", 100) else transfers.transfer("bob", "alice", 50) } }.forEach { it.get() }
        }
        val fees = db.sql("select sum(fee) from transfer").query(Long::class.java).single()
        assertEquals(510_000, balance("alice") + balance("bob") + fees)
    }

    @Test fun `corrupt rows do not reach the core`() {
        db.sql("update account set balance = -1 where id = 'bob'").update() // bob has no overdraft
        val error = assertThrows(Exception::class.java) { transfers.transfer("alice", "bob", 100) }
        assertTrue(generateSequence<Throwable>(error) { it.cause }.any { it is IllegalArgumentException && it.message == "balance out of range" }, error.toString())
    }
}
