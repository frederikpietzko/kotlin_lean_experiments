package korrekt.plugin

import korrekt.pipeline.remove
import org.jetbrains.kotlin.cli.common.arguments.K2JVMCompilerArguments
import org.jetbrains.kotlin.cli.common.messages.MessageRenderer
import org.jetbrains.kotlin.cli.common.messages.PrintingMessageCollector
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.config.Services
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.opentest4j.AssertionFailedError
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors

/**
 * The Viper backend on the programs of `src/test/programs`: each one goes through the whole compiler, with the translator and Silicon,
 * and has to get the answer that is recorded next to it, the same lines in the same order. The README of that directory says what a
 * program and an answer are, and when an answer may be recorded.
 *
 * Most of these programs claim something false, and many of them were proved at some time: an answer that changes is a wrong proof,
 * a wrong refusal, or another output than the Lean backend gives, until somebody has shown that it is none of these.
 */
class ViperProgramsTest {
    private val tools = System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }
    private val programs = File(System.getProperty("korrekt.programs"))
    /** Only the task `recordAnswers` sets it: the programs whose answers are written and not compared, as a pattern for `set/name`. */
    private val record = System.getProperty("korrekt.record")?.let(::Regex)

    /** A file `NAME.kt`, or a folder `NAME` with several files, in the directory of its set. Its answer is `NAME.txt` next to it. */
    private class Program(val set: String, val source: File) {
        val name = source.name.removeSuffix(".kt")
        val id = "$set/$name"
        val recorded = File(source.parentFile, "$name.txt")
        /**
         * The options of the plugin that the program asks for. A file is all core. The core of a folder is the package of its
         * `Core.kt`, and a folder without one is all core. `options.txt` in a folder has more options, one in each line.
         */
        fun options(): List<String> {
            if (source.isFile) return emptyList()
            val more = File(source, "options.txt").takeIf { it.exists() }?.readLines().orEmpty().filter { it.isNotBlank() }
            val core = File(source, "Core.kt").takeIf { it.exists() } ?: return more
            val named = Regex("^package +([A-Za-z0-9_.]+)", RegexOption.MULTILINE).find(core.readText()) ?: throw AssertionError("$id: Core.kt names no package, so nobody knows what the core is")
            return more.filter { !it.startsWith("package=") } + "package=${named.groupValues[1]}"
        }
    }

    /** The programs of all sets, and what else is there: everything that is neither a set, a program nor the answer of one. */
    private fun found(): Pair<List<Program>, List<String>> {
        val all = mutableListOf<Program>(); val strays = mutableListOf<String>()
        val (sets, beside) = programs.listFiles()!!.sortedBy { it.name }.partition { it.isDirectory }
        // Nothing compiles a program that is next to the sets, so a false claim in it would be proved or not, and nobody would see it.
        strays += beside.filter { it.name != "README.md" && it.name != ".gitattributes" }.map { "${it.name}: next to the sets, where no program is compiled; a program and its answer belong into a set" }
        for (set in sets) {
            val (sources, rest) = set.listFiles()!!.sortedBy { it.name }.partition { (it.isDirectory || it.name.endsWith(".kt")) && Regex("[A-Za-z0-9_-]+").matches(it.name.removeSuffix(".kt")) }
            val here = sources.map { Program(set.name, it) }
            all += here
            if (here.isEmpty()) strays += "${set.name}: a set without a program"
            strays += here.groupBy { it.name }.filter { it.value.size > 1 }.map { "${set.name}/${it.key}: a file and a folder are both this program" }
            strays += rest.filter { f -> here.none { it.recorded == f } }.map { "${set.name}/${it.name}: neither a program (NAME.kt, or a folder NAME; letters, digits, _ and -) nor the answer of one" }
        }
        return all to strays
    }

    /**
     * For the JVM that runs Silicon: only its fast compiler. A run of Silicon takes seconds and is mostly its start, and the compiler
     * that optimises takes more than half of the processor time of such a run. It changes no answer: the limits of Z3 are steps
     * and no times, and Silicon says the same about a program however its own code was compiled.
     */
    private val quick = "set=viper.jvm=-XX:TieredStopAtLevel=1"
    /** How many programs are compiled at the same time: each one starts a JVM for Silicon, which keeps a processor busy. */
    private val jobs = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 8)

    /**
     * Where [p] is compiled. Recording has folders of its own: `recordAnswers` and `test` in one build would otherwise remove and
     * write the same files at the same time, and what comes of that could be written down as an answer.
     */
    private fun work(p: Program) = File(out, "${if (record == null) "programs" else "programs-record"}/${p.id}")

    /** What [p] got: its [answer], and everything that the compiler [said], uncut and with the paths of this machine. */
    private class Compiled(val answer: List<String>, val said: String)

    /** Compiles [p] with the Viper backend, as the command line does, in a folder of its own. */
    private fun compile(p: Program): Compiled {
        val work = work(p); remove(work); work.mkdirs()
        val printed = ByteArrayOutputStream(); val report = File(work, "report.txt")
        val options = listOfNotNull(tools?.let { "viper=$it" }, "work=$work/viper", "cache=$work/cache", "reuse=false", "report=$report", "translator=viper", quick) + p.options()
        // The collector and the renderer are the ones of the command line, so the text is what a build without Gradle shows.
        K2JVMCompiler().exec(PrintingMessageCollector(PrintStream(printed, true, Charsets.UTF_8), MessageRenderer.PLAIN_FULL_PATHS, false), Services.EMPTY, K2JVMCompilerArguments().apply {
            freeArgs = listOf(p.source.path)
            destination = File(work, "classes").path
            classpath = System.getProperty("korrekt.api")
            noStdlib = true; noReflect = true; jvmTarget = "17"
            pluginClasspaths = System.getProperty("korrekt.jar").split(File.pathSeparator).toTypedArray()
            pluginOptions = options.map { "plugin:$PLUGIN_ID:$it" }.toTypedArray()
        })
        val said = printed.toString(Charsets.UTF_8); File(work, "compiler.txt").writeText(said)
        return Compiled(answer(said, report.takeIf { it.exists() }?.readText() ?: "", if (p.source.isFile) p.source.parentFile else p.source, work), said)
    }

    /**
     * Moves the folder of [p] to where no run removes it unless [p] fails again, and returns where it is then. Without that, a failure
     * that comes once in many runs leaves nothing to look at: the next run starts every program with an empty folder, and what Silicon
     * wrote that one time is gone. Such a failure is not run again here until it passes, because that would hide it.
     */
    private fun keep(p: Program): File {
        val failed = File(out, "programs-failed/${p.id}"); remove(failed); failed.parentFile.mkdirs()
        return if (work(p).renameTo(failed)) failed else work(p)
    }

    /**
     * A failure of [p] that somebody can look into afterwards: it names the folder with everything that the backend wrote, and has
     * all that the compiler said. An answer has only the first line of a message, and of that line 500 characters. [old]: the
     * recorded answer, if another one was expected.
     */
    private fun failure(p: Program, c: Compiled, what: String, old: String? = null): AssertionError {
        val text = "${p.id}: $what\n\nWhat the backend wrote is kept in ${keep(p)}: compiler.txt and, if Silicon ran, in viper/ the generated program and what Silicon said about it. " +
            "All that the compiler said:\n${c.said.trimEnd()}"
        return if (old == null) AssertionError(text) else AssertionFailedError(text, old, c.answer.joinToString("") { "$it\n" })
    }

    /** Everything that ends a line somewhere. A name with a line separator in it is cut there, in both backends. */
    private val lineEnd = Regex("\r\n|[\n\u000B\u000C\r\u001C\u001D\u001E\u0085\u2028\u2029]")
    private val kept = Regex("error:|functions proved|  .* automatically\\z|Exception|internal", RegexOption.DOT_MATCHES_ALL)
    private val folders = Regex("\\A.*/([^/]+\\.kt)", RegexOption.DOT_MATCHES_ALL)
    private val time = Regex(" in [0-9.]+ s\\z")

    /**
     * The answer: of what the compiler [printed] and of the [report], the lines with an error, with the report or with a sign of a
     * crash. An error is `file:line:column: error: message` with the first line of its message; the line of the code below it is
     * kept if it has one of the words. The file is named without its folders, a line ends after 500 characters, and the report has
     * no time. [folder] is where the program is, [work] where the backend wrote: no path of this machine is part of an answer.
     */
    private fun answer(printed: String, report: String, folder: File, work: File): List<String> {
        val said = printed.split(lineEnd).filter { !it.startsWith("WARNING") }.map { it.replace("$folder/", "").replace("$work/", "") }
            .map { if (it.codePointCount(0, it.length) > 500) it.substring(0, it.offsetByCodePoints(0, 500)) else it }
        return (said + report.trim().split('\n')).filter { kept.containsMatchIn(it) }.map { it.replaceFirst(folders, "$1").replace(time, "") }
    }

    /** The lines that differ, each with its number: `-` is recorded and missing now, `+` is there now and not recorded. */
    private fun difference(old: List<String>, new: List<String>): List<String> {
        // The longest list of lines that both have in this order, from each pair of places to the end.
        val common = Array(old.size + 1) { IntArray(new.size + 1) }
        for (i in old.indices.reversed()) for (j in new.indices.reversed()) common[i][j] = if (old[i] == new[j]) common[i + 1][j + 1] + 1 else maxOf(common[i + 1][j], common[i][j + 1])
        val lines = mutableListOf<String>(); var i = 0; var j = 0
        while (i < old.size || j < new.size) when {
            i < old.size && j < new.size && old[i] == new[j] -> { i++; j++ }
            j == new.size || i < old.size && common[i + 1][j] >= common[i][j + 1] -> lines += "  - ${i + 1}: ${old[i++]}"
            else -> lines += "  + ${j + 1}: ${new[j++]}"
        }
        return lines
    }

    /** Compares the answer that [p] got with the recorded one, or writes it down if answers are being recorded. */
    private fun judge(p: Program, c: Compiled) {
        val now = c.answer
        if (now.isEmpty()) throw failure(p, c, "the compiler reports no error and the plugin wrote no report, so nothing was decided")
        val text = now.joinToString("") { "$it\n" }
        val old = p.recorded.takeIf { it.exists() }?.readText()
        if (record != null) {
            if (old != text) { p.recorded.writeText(text); println("recorded ${p.id}: ${now.size} lines, ${if (old == null) "new" else "changed"}") }
            return
        }
        if (old == null) throw failure(p, c, "no answer is recorded (${p.recorded.name} is missing). The README of ${programs.name} says how and when one is recorded. Now:\n${text.trimEnd()}")
        if (old != text) throw failure(p, c, "the Viper backend gives another answer than the recorded one of ${p.recorded.name} (- a recorded line that is missing now, + a line that is not recorded):\n" +
            difference(old.removeSuffix("\n").split('\n'), now).ifEmpty { listOf("  the lines are the same, but the file does not end with one line break") }.joinToString("\n"), old)
    }

    /**
     * The programs have threads of their own: the tests of this module run four at a time, and a program mostly waits for Silicon.
     * The tests themselves run one after the other in one of these four threads, and wait for an answer with the `get` of a
     * CompletableFuture: that is a way of waiting which the pool of JUnit knows, and it runs another thread for the time. So the
     * other classes keep their four threads while this one waits.
     */
    @Execution(ExecutionMode.SAME_THREAD)
    @TestFactory fun `every program gets its recorded answer`(): List<DynamicTest> {
        val (all, strays) = found()
        val asked = all.filter { record?.containsMatchIn(it.id) ?: true }
        val pool = Executors.newFixedThreadPool(jobs) { Thread(it, "korrekt-programs").apply { isDaemon = true } }
        val answers = asked.associateWith { p -> CompletableFuture.supplyAsync({ compile(p) }, pool) }
        pool.shutdown()
        return listOf(dynamicTest("only programs and their answers") { assertEquals(emptyList<String>(), strays); assertTrue(asked.isNotEmpty(), "no program in $programs" + (record?.let { " has '$it' in its name" } ?: "")) }) +
            asked.map { p -> dynamicTest(p.id) { judge(p, try { answers.getValue(p).get() } catch (e: ExecutionException) { throw AssertionError("${p.id}: the compiler did not come to an end; what the backend wrote before is kept in ${keep(p)}", e.cause) }) } }
    }
}
