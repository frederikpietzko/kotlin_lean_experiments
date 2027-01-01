package korrekt.viper.checker

import korrekt.pipeline.Archive
import korrekt.pipeline.NoTool
import korrekt.pipeline.Settings
import korrekt.pipeline.Tools
import korrekt.viper.VIPER_VERSION
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.concurrent.thread

/** The Viper tools cannot be used, or a setting for them makes no sense. The message is for whoever builds. */
class ViperFailure(message: String) : Exception(message)

/**
 * The release of the Viper tools, for a machine that has none: one archive for each kind of machine, and the hash that it must have. The
 * hashes are those that GitHub shows for the files of the release v.26.08 of the Viper IDE. There is no archive for Linux on ARM.
 */
object ViperRelease {
    /** The first line that the Silicon of this release writes. Another Silicon may decide a claim differently, so the checker accepts no other one. */
    const val SILICON = "Silicon 1.1-SNAPSHOT (6b540aa4@(detached))"
    /** The version of the Z3 in this release. What Z3 can prove within a limit changes from version to version. */
    const val Z3 = "4.16.0"

    private val archives = mapOf(
        "darwin_aarch64" to ("MacARM" to "f2817cda86d9ee6187e4bde78e696437db7e93c60705877043e1a0c2138916e9"),
        "darwin" to ("Mac" to "8c17b6aba897c7a2146b1eb38c920ff16bbe3b6295e538abd0435508a8ddc025"),
        "linux" to ("Linux" to "f78654b2b86038b2f6ba8c22b01e8ee62a0319d244673f4693829ba4336255ac"),
        "windows" to ("Win" to "59e6b185455e578daf2236ca3015de16946f31a6b7f6ed4f7f243bc01aec271b"),
    )

    /** This kind of machine, with the names that the Lean checker uses: `darwin_aarch64`, `darwin`, `linux`, `windows`. */
    val machine: String = run {
        val system = System.getProperty("os.name").lowercase(); val processor = System.getProperty("os.arch").lowercase()
        val os = when { system.startsWith("mac") -> "darwin"; system.startsWith("linux") -> "linux"; else -> system.substringBefore(' ') }
        when (processor) { "aarch64", "arm64" -> "${os}_aarch64"; "x86_64", "amd64" -> os; else -> "${os}_$processor" }
    }

    /** The directory of the fetched tools among the tools of this machine. */
    val name = "viper-$VIPER_VERSION-$machine"
    val archive: Archive? = archives[machine]?.let { (platform, hash) -> Archive("https://github.com/viperproject/viper-ide/releases/download/v.$VIPER_VERSION-release/ViperTools$platform.zip", hash) }
}

/**
 * What a build can change about the Viper checker with `set=viper.<name>=<value>`. Each of these can change a verdict, so all of them are
 * part of the name under which a result is kept.
 */
class ViperOptions(settings: Settings) {
    init {
        // `set=viper.limt=30` was taken without a word, and the build ran with the limit that it had before. The settings
        // cannot say which keys they have; the compiler plugin lists those that a build gave with `set` under the name `set`. Whoever
        // makes the settings another way (a test) has no such list, and nothing is said then.
        // A key is meant for this backend if it begins with `viper`, in any case of the letters and with or without the dot: `Viper.smoke=true`
        // was taken without a word too, and no smoke claim was made.
        val given = settings.list("set").filter { it.startsWith("viper", ignoreCase = true) }
        val unknown = given.filter { it !in KNOWN }
        if (unknown.isNotEmpty()) throw ViperFailure("${if (unknown.size == 1) "the setting ${unknown[0]} is" else "the settings ${unknown.joinToString(", ")} are"} not known to the Viper backend, so nothing is checked with ${if (unknown.size == 1) "it" else "them"}. Its settings are: ${KNOWN.joinToString(", ")}")
        // The list has a key without the space around it, and the settings have it as it was given (`set= viper.smoke=true`): nobody reads that one either.
        given.firstOrNull { settings[it] == null }?.let { throw ViperFailure("the setting $it is given with space around its name, so nobody reads it and nothing is checked with it. Write it as 'set=$it=<value>'") }
    }
    /**
     * `viper.limit`: how much work Z3 may put into one claim before it gives up, for `--assertTimeout` of Silicon. Silicon calls it a
     * time in milliseconds, and it is none: Silicon hands Z3 a number of steps for it (`rlimit`, 10 000 for each unit), and Z3 counts
     * them the same way on every machine, so the same claim gets the same answer on a slow one. That holds as long as nobody passes
     * `--proverEnableTimeBounds`, which makes real times of both limits, and this checker never does. 0 is no limit. More than 214748
     * is more than Silicon can count: it multiplies into an `Int`, and Z3 refuses the negative number that comes of it.
     *
     * 300 was measured on the prototypes: the most expensive claim that was proved there used 40 760 steps of these 3 000 000, no
     * verdict changed between 10 and 30 000, and Silicon tries a claim that it cannot prove up to four times, each time up to the limit.
     * The limit bounds no time: Z3 also works where Silicon sets no limit for it, so only the option `timeout` ends a run for certain.
     */
    val limit: Int = number(settings, "viper.limit", 300, 0..214_748)
    /**
     * `viper.check`: the same kind of limit for the questions that Silicon asks Z3 on the way, above all whether a branch can be reached,
     * for `--checkTimeout`. Steps of Z3 as well, with the same upper bound, and 0 is no limit. Silicon drops a branch only if Z3 says
     * that nothing gets there, so a larger limit never proves more than is true. With Silicon's own 10, Z3 sometimes gives up on such a
     * question, Silicon follows a way that no run of the program takes, and a claim that holds fails there. Measured: with 100 that
     * happened for 5 of 100 seeds of Z3 in place of 51, at no cost.
     */
    val check: Int = number(settings, "viper.check", 100, 0..214_748)
    /**
     * `viper.verifiers`: how many methods Silicon verifies at the same time, each with a Z3 of its own. With more than one, a claim near
     * the limit can be proved in one build and not in the next, because the work for a claim depends on what its Z3 has seen before.
     */
    val verifiers: Int = number(settings, "viper.verifiers", 1, 1..256)
    /** `viper.solver`: options for Z3, as `<name>=<value>` with spaces in between. Without `smt.arith.solver=6`, claims with products fail or take forever. */
    val solver: String = (settings["viper.solver"] ?: "smt.arith.solver=6").trim().split(' ').filter { it.isNotEmpty() }.onEach {
        if (!Regex("[A-Za-z_][A-Za-z0-9_.]*=[A-Za-z0-9_.+-]+").matches(it)) throw ViperFailure("the setting viper.solver has options for Z3 like 'smt.arith.solver=6', with spaces in between, not '$it'")
    }.joinToString(" ")
    /** `viper.jvm`: more options for the JVM that runs Silicon, with spaces in between, such as `-Xmx4g`. */
    val jvm: List<String> = settings["viper.jvm"].orEmpty().split(' ').filter { it.isNotEmpty() }.onEach {
        if (!it.startsWith("-")) throw ViperFailure("the setting viper.jvm has options for the JVM like '-Xmx4g', with spaces in between, not '$it'")
    }

    /** For the name of a kept result. */
    val identity: List<String> get() = listOf("limit=$limit", "check=$check", "verifiers=$verifiers", "solver=$solver", "jvm=${jvm.joinToString(" ")}")

    companion object {
        /** Every setting of the Viper backend: those of this checker, and behind them those that its translator reads (`Options` in Proofs.kt of the translator). */
        val KNOWN = listOf("viper.limit", "viper.check", "viper.verifiers", "viper.solver", "viper.jvm", "viper.def.limit", "viper.chain", "viper.smoke", "viper.selfcheck")
    }

    private fun number(settings: Settings, name: String, default: Int, allowed: IntRange): Int {
        val given = settings[name] ?: return default
        return given.trim().toIntOrNull()?.takeIf { it in allowed } ?: throw ViperFailure("the setting $name is a number from ${allowed.first} to ${allowed.last}, not '$given'")
    }
}

/** How a program ended: what it wrote, and its exit code. [stopped]: it was not done in time, and there is no exit code. */
class ToolRun(val command: List<String>, val exit: Int, val out: String, val err: String, val stopped: Boolean)

/**
 * The Viper tools: Silicon, which is a Java program in `backends/viperserver.jar`, and the solver Z3 in `z3/bin`. Without [given], they
 * are the ones among the [tools], fetched from [archive] if they are not there. Silicon runs on the Java of this JVM.
 */
class ViperToolchain(private val given: File?, private val tools: Tools, private val archive: Archive? = ViperRelease.archive) {
    /** Only needed when something is proved: a result that is there already needs no tools. */
    val home: File by lazy {
        given ?: try { tools.get(ViperRelease.name, "Viper $VIPER_VERSION", archive) } catch (e: NoTool) {
            throw ViperFailure("${e.message}. Unpack the Viper tools of the release v.$VIPER_VERSION (ViperToolsLinux.zip, ViperToolsMac.zip, ViperToolsMacARM.zip or ViperToolsWin.zip from " +
                "https://github.com/viperproject/viper-ide/releases/tag/v.$VIPER_VERSION-release), or put backends/viperserver.jar of that release and Z3 ${ViperRelease.Z3} as z3/bin/z3 into a directory, " +
                "and say where it is: with VIPER_HOME or the Gradle property korrekt.viperHome, or with the option 'viper' of the compiler plugin")
        }
    }
    /** Everything outside of a problem and the settings that influences a verdict. [prepare] and the checker make sure that it is what runs. */
    val identity = listOf(VIPER_VERSION, ViperRelease.SILICON, ViperRelease.Z3)

    private val windows = System.getProperty("os.name").lowercase().startsWith("windows")
    private fun program(path: String) = if (windows) "$path.exe" else path
    private val java = File(System.getProperty("java.home"), program("bin/java"))
    private val jar get() = File(home, "backends/viperserver.jar")
    private val z3 get() = File(home, program("z3/bin/z3"))

    /** Fails if the tools are not there, or if their Z3 is another one. Which Silicon it is shows in the first line that Silicon writes. */
    fun prepare() {
        if (!jar.isFile) throw ViperFailure("no Viper tools at $home (backends/viperserver.jar is missing)")
        if (!z3.isFile) throw ViperFailure("no Viper tools at $home (${program("z3/bin/z3")} is missing)")
        if (!z3.canExecute()) throw ViperFailure("the Viper tools at $home cannot be used (${program("z3/bin/z3")} may not be executed)")
        if (!java.canExecute()) throw ViperFailure("Silicon needs Java, and there is no $java")
        val version = run(listOf(z3.path, "--version"), home, 30_000)
        val said = (version.out + version.err).trim()
        if (!Regex("^Z3 version ${Regex.escape(ViperRelease.Z3)}(?![0-9.])").containsMatchIn(said)) {
            throw ViperFailure("korrekt needs Z3 ${ViperRelease.Z3}, but $home has: " + if (version.stopped) "one that does not say its version" else said.take(300).ifEmpty { "one that says nothing about its version (exit code ${version.exit})" })
        }
    }

    /**
     * The command that lets Silicon verify [program]. One verifier and limits that are no times, so that the same program gets the same
     * answer every time. `-Xss64m`: generated programs are deep, and Silicon runs out of stack without it. `--reportPartialResults`: Silicon
     * says what it found about each method as soon as it is done with it, so after a run that was stopped it is known which ones are open.
     * Never `--submitForEvaluation`: it sends the program to a server.
     *
     * `--numberOfErrorsToReport 0` is what the reading of the result rests on. With it Silicon goes on after a claim that it could not
     * prove, as if the claim held, and examines every claim behind it. So a method without an error at a claim has that claim proved.
     * With Silicon's own 1 it leaves a method at the first claim that fails, and says nothing about the ones behind it: no error there
     * would be read as a proof.
     *
     * `-Xlog:disable -Xlog:all=warning:stderr`: the JVM writes its own warnings to the standard output unless it is told otherwise
     * (`[0.006s][warning][cds] Unable to read generic CDS file map header from shared archive file`), and that is where Silicon
     * writes its results, of which every line is read as Silicon's. With these two they go to the other stream, which is kept in
     * `silicon-errors.txt` and decides nothing. Seen on a machine under load: two such lines in front of Silicon's first line, and
     * the answer was "Silicon did not run"; one in the middle of what Silicon says about a method makes that message one that
     * nobody can read. They come before the options of `viper.jvm`, so whoever asks for a log there gets it where he asks for it.
     */
    fun command(program: File, options: ViperOptions): List<String> =
        listOf(java.path, "-Xlog:disable", "-Xlog:all=warning:stderr", "-Xss64m") + options.jvm +
            // Silicon reads and writes with the encoding and the number format of the machine. Fixed, so that every machine gives the same text.
            listOf("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-Duser.language=en", "-Duser.country=US") +
            listOf("-cp", jar.path, "viper.silicon.SiliconRunner", "--z3Exe", z3.path, "--logLevel", "ERROR", "--numberOfErrorsToReport", "0",
                "--numberOfParallelVerifiers", "${options.verifiers}") +
            (if (options.solver.isEmpty()) emptyList() else listOf("--proverConfigArgs", options.solver)) +
            listOf("--assertTimeout", "${options.limit}", "--checkTimeout", "${options.check}", "--reportPartialResults", program.path)

    /** Runs Silicon with [command] for at most [millis] milliseconds. */
    fun silicon(command: List<String>, work: File, millis: Long): ToolRun = run(command, work, millis)

    /**
     * Runs [command] in [directory] for at most [millis] milliseconds. If it takes longer, or if this thread is interrupted, the program
     * is stopped with everything that it started, and nothing of it is left when this function returns.
     */
    private fun run(command: List<String>, directory: File, millis: Long): ToolRun {
        val process = try { ProcessBuilder(command).directory(directory).start() } catch (e: IOException) { throw ViperFailure("cannot start ${command.first()}: ${e.message}") }
        // A build that is ended while Silicon runs takes it along.
        val last = Thread { kill(process, emptyList()) }
        val registered = try { Runtime.getRuntime().addShutdownHook(last); true } catch (_: IllegalStateException) { false } // the JVM is ending already
        try {
            process.outputStream.close()
            val out = Collected(process.inputStream); val err = Collected(process.errorStream)
            val done = process.waitFor(millis, TimeUnit.MILLISECONDS)
            if (!done) stop(process)
            return ToolRun(command, if (done) process.exitValue() else -1, out.text(), err.text(), !done)
        } finally {
            if (process.isAlive) kill(process, emptyList())
            if (registered) try { Runtime.getRuntime().removeShutdownHook(last) } catch (_: IllegalStateException) {}
        }
    }

    /**
     * Ends [process] and every process that it started. Z3 goes on calculating when the JVM of Silicon is killed, and then nobody can
     * find it as a child of that JVM any more. So Silicon is asked to end first: it stops its provers itself. What is left after three
     * seconds is killed.
     */
    private fun stop(process: Process) {
        val started = process.toHandle().descendants().toList()
        process.destroy()
        try { process.waitFor(3, TimeUnit.SECONDS) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
        kill(process, started)
    }

    /** Kills [process], the processes that it has started, and those of [started] that are still there, and waits until they are gone. */
    private fun kill(process: Process, started: List<ProcessHandle>) {
        val all = started + process.toHandle().descendants().toList() // before the kill: afterwards they are nobody's children
        process.destroyForcibly()
        for (p in all) p.destroyForcibly()
        try {
            process.waitFor(10, TimeUnit.SECONDS)
            for (p in all) p.onExit().get(10, TimeUnit.SECONDS)
        } catch (_: InterruptedException) { Thread.currentThread().interrupt() } catch (_: ExecutionException) {} catch (_: TimeoutException) {}
    }

    /** Reads what a process writes to [stream] on a thread of its own, so that the process never waits for a reader. */
    private class Collected(stream: InputStream) {
        private val bytes = ByteArrayOutputStream()
        private val reader = thread(isDaemon = true, name = "korrekt-viper-output") { try { stream.use { it.copyTo(bytes) } } catch (_: IOException) {} }
        /** Everything, when the process has ended. */
        fun text(): String { reader.join(10_000); return bytes.toString(Charsets.UTF_8) }
    }
}
