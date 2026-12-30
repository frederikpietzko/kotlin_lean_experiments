package korrekt.pipeline

enum class Severity { INFO, WARNING, ERROR }

/** What a step tells whoever compiles. [path], [line] and [column] say where in the source, if there is such a place. */
class Message(val severity: Severity, val text: String, val path: String? = null, val line: Int = 0, val column: Int = 0)

/** Where the messages of a build go: to the compiler, or into a list for a test. */
fun interface Messages { fun report(message: Message) }
