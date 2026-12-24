package gate.app

import gate.core.Policy
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable

@Serializable
data class Quote(val text: String, val author: String)

fun main() {
    val port = System.getenv("PORT")?.toInt() ?: 8080
    embeddedServer(Netty, port) { quotes(RateLimiter(Policy(capacity = 3, perSecond = 1))) }.start(wait = true)
}

fun Application.quotes(limiter: RateLimiter) {
    install(ContentNegotiation) { json() }
    install(RateLimit) { this.limiter = limiter }
    routing {
        get("/quote") { call.respond(Quote("Beware of bugs in the above code; I have only proved it correct, not tried it.", "Donald Knuth")) }
    }
}
