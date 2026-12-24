package jobs

import kotlin.concurrent.thread

fun main() {
    val queue = SharedQueue<String>()
    for (city in listOf("Berlin", "Hamburg", "Atlantis", "Bremen", "Köln", "Avalon", "Leipzig")) queue.submit("weather in $city")

    val workers = List(4) { n ->
        thread(name = "worker-$n") {
            while (true) {
                val (id, text) = queue.start() ?: break
                Thread.sleep(20)
                val success = "Atlantis" !in text && "Avalon" !in text
                println("${Thread.currentThread().name}: job $id, $text -> ${queue.finish(id, success)}")
            }
        }
    }
    workers.forEach { it.join() }
    println(queue.state())
    println("${queue.retryFailed()} jobs get one more chance: ${queue.state()}")
}
