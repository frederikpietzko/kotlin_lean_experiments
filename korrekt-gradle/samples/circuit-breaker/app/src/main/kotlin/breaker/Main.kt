package breaker

import breaker.core.Settings
import breaker.core.anyOf
import breaker.core.statusFrom
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** A service that breaks down for a while, and eight threads that ask it all the time. */
fun main() {
    val down = AtomicBoolean(false); val asked = AtomicInteger()
    val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    val pool = Executors.newFixedThreadPool(8)
    server.executor = pool
    server.createContext("/") { exchange ->
        asked.incrementAndGet()
        exchange.sendResponseHeaders(if (down.get()) 503 else 204, -1)
        exchange.close()
    }
    server.start()

    val client = HttpClient.newHttpClient(); val request = HttpRequest.newBuilder(URI("http://localhost:${server.address.port}/")).build()
    val service = Protected(Settings(maxFailures = 5, pause = 200, trials = 3), anyOf(statusFrom(500, 599), statusFrom(429, 429)), onChange = { println("  the service is now $it") })
    val refused = AtomicInteger(); val running = AtomicBoolean(true)
    val threads = List(8) {
        thread {
            while (running.get()) {
                if (service.call { client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() } == null) refused.incrementAndGet()
                Thread.sleep(2)
            }
        }
    }
    for (phase in listOf(false, true, false)) {
        println(if (phase) "The service breaks down." else "The service works.")
        down.set(phase); asked.set(0); refused.set(0)
        Thread.sleep(700)
        println("  ${asked.get()} requests sent, ${refused.get()} answered without asking")
    }
    running.set(false); threads.forEach { it.join() }
    server.stop(0); pool.shutdown()
}
