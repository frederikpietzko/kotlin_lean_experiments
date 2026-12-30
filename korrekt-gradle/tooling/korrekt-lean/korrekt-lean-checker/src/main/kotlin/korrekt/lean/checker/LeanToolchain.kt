package korrekt.lean.checker

import korrekt.lean.LEAN_VERSION
import korrekt.lean.LeanRuntime
import korrekt.pipeline.Archive
import korrekt.pipeline.NoTool
import korrekt.pipeline.Tools
import korrekt.pipeline.locked
import korrekt.pipeline.sha256
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class LeanMessage(val severity: String, val line: Int, val text: String)
class LeanRun(val module: String, val messages: List<LeanMessage>, val exit: Int, val millis: Long) {
    val timedOut get() = exit == TIMEOUT
    val errors get() = messages.filter { it.severity == "error" }
}

class LeanFailure(message: String) : Exception(message)

private const val TIMEOUT = 124

/**
 * The releases of Lean, for a machine that has none: one archive for each kind of machine, and the hash that it must have. The hashes
 * are those that GitHub shows for the files of the release v4.37.1.
 */
object LeanRelease {
    private val archives = mapOf(
        "darwin_aarch64" to "9a8b6e4ada5a92736a48dbb841fe7ce8a87a716adaa1b55cf84734e6c73f409d",
        "darwin" to "eca187bcedcdd372d6c675cda394c6005b36194c7bcc3e4ecd5799b308e7f156",
        "linux_aarch64" to "8cb24d17a0aeab2d3d81b2113e31775e5130a5b0da61afd6f1f1675371ca2f21",
        "linux" to "989267d989e6fa830df3106dc5fccddc97abf63e3ad9e19e697f47df62e5094c",
    )

    /** How the releases call this kind of machine. They exist for others as well, but the checker was never tried there. */
    val machine: String = run {
        val system = System.getProperty("os.name").lowercase(); val processor = System.getProperty("os.arch").lowercase()
        val os = when { system.startsWith("mac") -> "darwin"; system.startsWith("linux") -> "linux"; else -> system.substringBefore(' ') }
        when (processor) { "aarch64", "arm64" -> "${os}_aarch64"; "x86_64", "amd64" -> os; else -> "${os}_$processor" }
    }

    /** The directory of the fetched Lean among the tools. */
    val name = "lean-$LEAN_VERSION-$machine"
    val archive: Archive? = archives[machine]?.let { Archive("https://github.com/leanprover/lean4/releases/download/v$LEAN_VERSION/lean-$LEAN_VERSION-$machine.zip", it) }
}

/** The external Lean programs, working in the directory [work]. Without [given], Lean is the one among the [tools], fetched if it is not there. */
class LeanToolchain(private val given: File?, private val work: File, cache: File, private val tools: Tools) {
    /** Only needed when something is proved: a result that is there already needs no Lean. */
    private val home: File by lazy {
        given ?: try { tools.get(LeanRelease.name, "Lean $LEAN_VERSION", LeanRelease.archive) } catch (e: NoTool) {
            throw LeanFailure("${e.message}. Install Lean $LEAN_VERSION, for example with 'mise use lean@$LEAN_VERSION' or 'elan toolchain install leanprover/lean4:v$LEAN_VERSION', " +
                "and say where it is: with LEAN_HOME or the Gradle property korrekt.leanHome, or with the option 'lean' of the compiler plugin")
        }
    }
    private val runtimeSource = LeanRuntime.source
    private val runtime = File(cache, "runtime-" + sha256(listOf(runtimeSource, LEAN_VERSION)).take(16))
    /** Everything outside the generated files that influences a verdict. */
    val identity = listOf(LEAN_VERSION, runtimeSource)

    fun prepare() {
        val lean = File(home, "bin/lean")
        if (!lean.canExecute()) throw LeanFailure("no Lean installation at $home (bin/lean is missing)")
        locked(File(runtime.path + ".lock")) {
            val olean = File(runtime, "Korrekt/Rt.olean")
            if (olean.exists()) return@locked
            val version = process(listOf(lean.path, "--version"), 30).second
            if ("version $LEAN_VERSION," !in version) throw LeanFailure("korrekt needs Lean $LEAN_VERSION, but $home has: ${version.trim()}")
            val source = File(runtime, "Korrekt/Rt.lean").apply { parentFile.mkdirs(); writeText(runtimeSource) }
            val fresh = File(runtime, "Korrekt/Rt.olean.tmp")
            val (exit, out) = process(listOf(lean.path, "-R", runtime.path, "-o", fresh.path, source.path), 300)
            if (exit != 0) throw LeanFailure("the Lean runtime does not compile: ${out.take(1000)}")
            fresh.renameTo(olean)
        }
    }

    private fun builder(cmd: List<String>) = ProcessBuilder(cmd).directory(work).apply {
        environment()["LEAN_PATH"] = work.path + File.pathSeparator + runtime.path
        environment()["PATH"] = File(home, "bin").path + File.pathSeparator + environment()["PATH"].orEmpty()
    }

    /** Exit code and combined output. [TIMEOUT] stands for a timeout. */
    private fun process(cmd: List<String>, timeoutSec: Long): Pair<Int, String> {
        work.mkdirs()
        val p = builder(cmd).redirectErrorStream(true).start(); p.outputStream.close()
        val out = StringBuilder()
        val reader = thread { p.inputStream.bufferedReader().forEachLine { synchronized(out) { out.appendLine(it) } } }
        if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) { p.destroyForcibly(); reader.join(1000); return TIMEOUT to synchronized(out) { out.toString() } }
        reader.join()
        return p.exitValue() to out.toString()
    }

    fun check(module: String, olean: Boolean = true, timeoutSec: Long = 300): LeanRun {
        val start = System.nanoTime()
        val cmd = mutableListOf(File(home, "bin/lean").path, "--json", "-R", work.path)
        if (olean) cmd += listOf("-o", File(work, "$module.olean").path)
        val (exit, out) = process(cmd + File(work, "$module.lean").path, timeoutSec)
        val received = out.lines().filter { it.startsWith("{") }.map { l ->
            LeanMessage(
                Regex("\"severity\":\"(\\w+)\"").find(l)?.groupValues?.get(1) ?: "error",
                Regex("\"pos\":\\{[^}]*\"line\":(\\d+)").find(l)?.groupValues?.get(1)?.toInt() ?: 0,
                jsonString(l, "data"),
            )
        }
        val messages = if (exit == TIMEOUT) received + LeanMessage("error", 0, "timed out after $timeoutSec s") else received
        val silent = exit != 0 && messages.none { it.severity == "error" } // for example a crash
        return LeanRun(module, if (silent) messages + LeanMessage("error", 0, "Lean stopped with exit code $exit: ${out.take(500)}") else messages, exit, (System.nanoTime() - start) / 1_000_000)
    }

    /** The statements and proofs of [names] in Lean's textual export format. */
    fun export(module: String, names: List<String>): ByteArray {
        val p = builder(listOf(File(home, "bin/leanexport").path, module, "--") + names + base).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        p.outputStream.close()
        val out = p.inputStream.readBytes()
        if (p.waitFor() != 0) throw LeanFailure("cannot export the Lean module $module")
        return out
    }

    /**
     * The verdict: a fresh process, which never loads code from hand-written proof files, compares the proved statements with
     * the demanded ones, checks the axioms, and replays every proof in the kernel. Returns null if it accepts.
     */
    fun compare(challenge: ByteArray, solution: ByteArray, theorems: List<String>): String? {
        val c = File(work, "Challenge.export").apply { writeBytes(challenge) }
        val s = File(work, "Check.export").apply { writeBytes(solution) }
        val config = File(work, "comparator.json").apply {
            writeText("""{"challenge_module":"Challenge","solution_module":"Check","theorem_names":[${theorems.joinToString { "\"$it\"" }}],"permitted_axioms":["propext","Quot.sound","Classical.choice"]}""")
        }
        val (exit, out) = process(listOf(File(home, "bin/lake").path, "comparator", "--config=$config", "--challenge-from-export=$c", "--solution-from-export=$s", "--inadvisably-no-sandbox"), 300)
        c.delete(); s.delete()
        return if (exit == 0) null else if (exit == TIMEOUT) "it did not finish in time" else out.lines().filter { "WARNING" !in it }.joinToString(" ").take(600)
    }

    private fun jsonString(l: String, key: String): String {
        val i = l.indexOf("\"$key\":\""); if (i < 0) return ""
        val sb = StringBuilder(); var j = i + key.length + 4
        while (l[j] != '"') {
            if (l[j] == '\\') {
                j++
                when (l[j]) { 'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'u' -> { sb.append(l.substring(j + 1, j + 5).toInt(16).toChar()); j += 4 }; else -> sb.append(l[j]) }
            } else sb.append(l[j])
            j++
        }
        return sb.toString()
    }

    private companion object {
        /** Constants the comparator looks up in every export (Lean 4.37.1). */
        val base = listOf("propext", "Quot.sound", "Classical.choice", "Nat.add", "Nat.sub", "Nat.mul", "Nat.pow", "Nat.gcd", "Nat.div", "Nat.mod",
            "Nat.beq", "Nat.ble", "Nat.land", "Nat.lor", "Nat.xor", "Nat.shiftLeft", "Nat.shiftRight", "String.ofList", "Char.ofNat", "List", "eagerReduce",
            "Nat", "String", "Char", "optParam", "autoParam", "semiOutParam", "outParam", "String.mk")
    }
}
