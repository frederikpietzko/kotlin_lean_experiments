package korrekt.pipeline

import java.io.File

/** The options of the compiler plugin, and what `set=<key>=<value>` adds for single implementations. */
class Settings(private val values: Map<String, String>) {
    operator fun get(name: String): String? = values[name]
    /** The parts of a value like `a, b`. */
    fun list(name: String): List<String> = values[name].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }

    /** Directory for what a translator or checker writes for this compilation. */
    val work: File get() = File(values.getValue("work")).absoluteFile
    /** Directory for what can be used again by other compilations. */
    val cache: File get() = File(values.getValue("cache")).absoluteFile
    /** Directory for the tools that checkers fetch themselves, such as a prover. All compilations on this machine share it. */
    val tools: File get() = (values["tools"]?.let { File(it) } ?: File(System.getProperty("user.home"), ".korrekt")).absoluteFile
    /** False: nothing is fetched from the internet, and a checker says what it misses. */
    val download = values["download"] != "false"
    val packages = list("package")
    val report = values["report"]?.let { File(it).absoluteFile }
    val totalBoundary = values["boundary"] == "total"
    val verify = values["verify"] != "false"
    val onlyUsers = values["check"] == "users"
    val reuse = values["reuse"] != "false"
    val timeout = values["timeout"]?.toLong() ?: 300
    val dump = values["dump"]?.let { File(it) }
    val parallel = values["parallel"] != "false"
    val trace = values["trace"]?.let { File(it).absoluteFile }
}
