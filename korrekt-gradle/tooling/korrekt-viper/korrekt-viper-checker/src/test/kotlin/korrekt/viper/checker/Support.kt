package korrekt.viper.checker

import korrekt.pipeline.Checker
import korrekt.pipeline.Message
import korrekt.pipeline.PROBLEMS
import korrekt.pipeline.Pipeline
import korrekt.pipeline.Problem
import korrekt.pipeline.Problems
import korrekt.pipeline.Prove
import korrekt.pipeline.Run
import korrekt.pipeline.Settings
import korrekt.pipeline.Severity
import korrekt.pipeline.Stage
import korrekt.pipeline.Stages
import korrekt.pipeline.Step
import korrekt.pipeline.Tools
import korrekt.pipeline.WriteReport
import korrekt.pipeline.remove
import korrekt.viper.VIPER_VERSION
import korrekt.viper.ViperCheck
import korrekt.viper.ViperFunction
import korrekt.viper.ViperProblem
import korrekt.viper.ViperSource
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.tools.ToolProvider

/*
 * What the tests of the Viper checker share: problems written by hand, as a translator would write them, a pipeline around the
 * checker, because a checker gets its settings and reports its errors through a run of the pipeline, and a Silicon that only plays.
 */

internal const val CORE = "/project/src/Core.kt"
internal const val MORE = "/project/src/More.kt"

/**
 * A problem made from a program with marks. A line that ends in `// <label>:<line>:<column> <what>` is a check. `//<n> <label>:…` gives
 * it the order n; without a number, the checks are in the order of their lines. A line that ends in `// sanity` is the check that must
 * fail, and one that ends in `// net` is one more of that kind. A method `<name>$$proof` up to the next line `}` is the proof of the
 * function `bank.core.<name>`, and the functions are in the lines 10, 20, … of Core.kt. A line of such a method that ends in
 * `// definitions` is one of its definitions lines, and the form without them comes first if its first line ends in `// plain first`.
 */
internal fun problem(program: String): ViperProblem {
    val text = program.trimIndent() + "\n"
    val functions = mutableListOf<ViperFunction>(); val checks = mutableListOf<ViperCheck>(); var sanity = 0; val nets = mutableListOf<Int>()
    var open: Triple<String, Int, Boolean>? = null; val definitions = mutableListOf<Int>()
    text.lines().forEachIndexed { i, line ->
        val at = i + 1
        Regex("^method (\\w+)[$]{2}proof\\(").find(line)?.let { open = Triple(it.groupValues[1], at, line.endsWith("// plain first")); definitions.clear() }
        Regex("//(\\d*) (\\S+\\.kt):(\\d+):(\\d+) (.+)$").find(line)?.let { m ->
            checks += ViperCheck(at, m.groupValues[2], m.groupValues[3].toInt(), m.groupValues[4].toInt(), m.groupValues[5], m.groupValues[1].toIntOrNull() ?: at)
        }
        if (line.endsWith("// sanity")) sanity = at
        if (line.endsWith("// net")) nets += at
        if (line.endsWith("// definitions")) definitions += at
        if (line == "}") open?.let { (name, first, plain) -> functions += ViperFunction(name + "\$\$proof", "bank.core.$name", CORE, 10 * (functions.size + 1), first, at, definitions.toList(), plain); open = null }
    }
    return ViperProblem(text, functions, checks, sanity, listOf(ViperSource(CORE, "Core.kt"), ViperSource(MORE, "More.kt")), nets)
}

/** The same problem with other parts, for the tests that need a problem which no translator would write. */
internal fun ViperProblem.with(program: String = this.program, functions: List<ViperFunction> = this.functions, checks: List<ViperCheck> = this.checks, sanity: Int = this.sanity, nets: List<Int> = this.nets) =
    ViperProblem(program, functions, checks, sanity, sources, nets)

/** The same function with other parts. */
internal fun ViperFunction.with(readable: String = this.readable, first: Int = this.first, last: Int = this.last, definitions: List<Int> = this.definitions, plainFirst: Boolean = this.plainFirst) =
    ViperFunction(method, readable, path, line, first, last, definitions, plainFirst)

/** The same problem, where the functions with the [names] have other parts. */
internal fun ViperProblem.change(vararg names: String, how: (ViperFunction) -> ViperFunction): ViperProblem {
    for (name in names) check(functions.any { it.readable == "bank.core.$name" }) { "no function $name" }
    return with(functions = functions.map { if (it.readable.substringAfterLast('.') in names) how(it) else it })
}

/** The line of the program in which the check with the words [what] is. */
internal fun ViperProblem.lineOf(what: String): Int = checks.single { it.what == what }.at

/** The Viper tools that somebody named for the tests. Without them, the checker fetches its own, as it does in a build. */
internal val viperHome: String? = System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }

/** The real tools as a directory: the named ones, or the ones that the checker fetches into the directory that all builds share. */
internal fun realTools(): File = viperHome?.let { File(it) } ?: Tools(File(System.getProperty("user.home"), ".korrekt")).get(ViperRelease.name, "Viper $VIPER_VERSION", ViperRelease.archive)

/** What a run of the checker left: the verdict, the report, and the errors in the order in which the build shows them. */
internal class Checked(val proved: Boolean, val report: String, val errors: List<Message>, val work: File) {
    /** Where each error is, and its first line. */
    val heads get() = errors.map { (if (it.path == null) "" else "${it.path}:${it.line}:${it.column} ") + it.text.lineSequence().first() }
    val texts get() = errors.map { it.text }
    fun file(name: String) = File(work, name)
    /** The names of the files that the run left. */
    val files get() = work.list()!!.sorted()
    /** What the checker noted about its attempts, line by line, without the times. */
    val attempts get() = file("attempts.txt").readLines().map { it.replace(Regex("; \\d+\\.\\d s of at most \\d+\\.\\d s$"), "") }
    /** How long the attempt with the [number] was allowed to take, in seconds. */
    fun allowed(number: Int): Double = file("attempts.txt").readLines().single { it.startsWith("attempt $number: ") }.let { Regex(" of at most (\\d+\\.\\d) s$").find(it)!!.groupValues[1].toDouble() }
}

private class Given(private val problem: Problem) : Step {
    override val name = "given"
    override val provides = listOf(PROBLEMS)
    override fun run(run: Run) { run.getOrPut(PROBLEMS) { Problems() }["test"] = problem }
}

/**
 * Lets [checker] decide [problem] as a build does. The files of the run are in the directory [into] of [dir], and all runs in one [dir]
 * share what can be used again. [settings] are options of the compiler plugin and its `set=` settings; null takes one away.
 */
internal fun check(dir: File, problem: ViperProblem, vararg settings: Pair<String, String?>, into: String = "work", checker: Checker = ViperChecker()): Checked {
    val work = File(dir, into); val report = File(dir, "$into-report.txt").apply { delete() }
    val all = (mapOf("work" to work.path, "cache" to File(dir, "cache").path, "report" to report.path, "viper" to viperHome) + settings).mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
    val messages = mutableListOf<Message>()
    val ok = Pipeline(Stage(Stages.TRANSLATE, Given(problem)), Stage(Stages.PROVE, Prove(checker, "test")), Stage(Stages.REPORT, WriteReport())).run(Settings(all), { messages += it })
    val errors = messages.filter { it.severity == Severity.ERROR }
    check(ok == errors.isEmpty()) { "the pipeline says $ok, and there are ${errors.size} errors" }
    return Checked(ok, if (report.exists()) report.readText() else "", errors, work)
}

// ---------------------------------------------------------------- a Silicon that only plays

/**
 * A directory [name] in [dir] that looks like the Viper tools. [z3]: what its Z3 says about its version; null: there is none.
 * [silicon]: whether there is a jar. Its Silicon verifies nothing. A test tells it what to do with an option of the JVM:
 *
 *  - `-Dsaid=<file>`: it writes the text of the file and ends with the code of `-Dexit=<code>`, or does not end with `-Dstays=true`.
 *  - `-Dsaid=<directory>`: its first run does what the files `1.…` of the directory say, its second run what the files `2.…` say, and
 *    so on: it waits as many milliseconds as `1.wait` has, writes the text of `1.txt`, and ends with the code in `1.exit`, or does not
 *    end if there is a file `1.stays`. It leaves its arguments in `1.ran`. A run that has no text writes nothing and ends with 9.
 *
 * In both cases it writes the name of the program that it was given for each `PROGRAM` of the text, as the real one names its program.
 */
internal fun fakeTools(dir: File, name: String, z3: String? = "Z3 version 4.16.0 - 64 bit", silicon: Boolean = true): File {
    assumeTrue(!System.getProperty("os.name").lowercase().startsWith("windows"), "the Z3 of this test is a shell script")
    val tools = File(dir, name)
    if (z3 != null) File(tools, "z3/bin/z3").apply { parentFile.mkdirs(); writeText("#!/bin/sh\necho '$z3'\n"); setExecutable(true) }
    if (silicon) {
        val source = File(dir, "source/viper/silicon/SiliconRunner.java").apply { parentFile.mkdirs() }
        source.writeText("""
            package viper.silicon;
            import java.nio.file.Files;
            import java.nio.file.Path;
            import java.nio.file.Paths;
            public class SiliconRunner {
                static String text(Path file) throws Exception { return new String(Files.readAllBytes(file), "UTF-8"); }
                static void write(Path file, String[] args) throws Exception {
                    System.out.write(text(file).replace("PROGRAM", Paths.get(args[args.length - 1]).getFileName().toString()).getBytes("UTF-8"));
                    System.out.flush();
                }
                public static void main(String[] args) throws Exception {
                    Path said = Paths.get(System.getProperty("said"));
                    if (!Files.isDirectory(said)) {
                        write(said, args);
                        if (Boolean.getBoolean("stays")) Thread.sleep(600000);
                        System.exit(Integer.getInteger("exit", 0));
                    }
                    int run = 1;
                    while (Files.exists(said.resolve(run + ".ran"))) run++;
                    Files.write(said.resolve(run + ".ran"), String.join("\n", args).getBytes("UTF-8"));
                    if (Files.exists(said.resolve(run + ".wait"))) Thread.sleep(Long.parseLong(text(said.resolve(run + ".wait")).trim()));
                    if (!Files.exists(said.resolve(run + ".txt"))) System.exit(9);
                    write(said.resolve(run + ".txt"), args);
                    if (Files.exists(said.resolve(run + ".stays"))) Thread.sleep(600000);
                    System.exit(Files.exists(said.resolve(run + ".exit")) ? Integer.parseInt(text(said.resolve(run + ".exit")).trim()) : 0);
                }
            }
        """.trimIndent())
        val compiler = ToolProvider.getSystemJavaCompiler(); assumeTrue(compiler != null, "this test compiles a Java class")
        val classes = File(dir, "classes").apply { mkdirs() }
        assertEquals(0, compiler.run(null, null, null, "-d", classes.path, source.path))
        File(tools, "backends").mkdirs()
        ZipOutputStream(File(tools, "backends/viperserver.jar").outputStream()).use { jar ->
            jar.putNextEntry(ZipEntry("viper/silicon/SiliconRunner.class")); jar.write(File(classes, "viper/silicon/SiliconRunner.class").readBytes()); jar.closeEntry()
        }
    }
    return tools
}

/** What Silicon writes, for the Silicon that only plays. Every claim is in the columns 10 to 15 of its line. */
internal object Said {
    val banner = ViperRelease.SILICON + "\n"
    private fun at(line: Int) = "(PROGRAM@$line.10--$line.15)"
    /** About a method in which the checks in the lines of [errors] failed, with their claims. The same line twice: once for each way through the code. */
    fun failed(method: String, vararg errors: Pair<Int, String>) = "entity_failure_message(verifier=silicon, concerning=method $method(x: Int) { }, time=20, result=Verification failed with ${errors.size} errors:\n" +
        errors.joinToString("\n") { (line, claim) -> "  [assert.failed:assertion.false] Assert might fail. Assertion $claim might not hold. ${at(line)}\n" } + ", cached=false)\n"
    fun ok(method: String) = "entity_success_message(verifier=silicon, concerning=method $method(x: Int) { }, time=20, cached=false)\n"
    /** The list of all errors at the end, after a time in the form [time]. */
    fun list(vararg errors: Pair<Int, String>, time: String = "1.41s") = "Silicon found ${errors.size} error${if (errors.size == 1) "" else "s"} in $time:\n" +
        errors.withIndex().joinToString("") { (i, e) -> "  [$i] Assert might fail. Assertion ${e.second} might not hold. ${at(e.first)}\n\n" }
    const val success = "Silicon finished verification successfully in 1.79s.\n"
}

/** One run of the Silicon that only plays: it waits [wait] milliseconds, writes [said], and ends with [exit], or does not end. */
internal class Played(val said: String, val exit: Int = 1, val stays: Boolean = false, val wait: Long = 0)

/**
 * The checker with the Silicon of [tools], which only plays: its runs are the [runs], in this order. One more run than these writes
 * nothing, which the checker reports. The script is the directory `<into>-script` of [dir]; [ran] says how many runs there were.
 */
internal fun played(dir: File, tools: File, problem: ViperProblem, runs: List<Played>, vararg settings: Pair<String, String?>, into: String = "work", checker: Checker = ViperChecker()): Checked {
    val script = File(dir, "$into-script"); remove(script); script.mkdirs()
    runs.forEachIndexed { i, run ->
        File(script, "${i + 1}.txt").writeText(run.said); File(script, "${i + 1}.exit").writeText("${run.exit}")
        if (run.stays) File(script, "${i + 1}.stays").writeText(""); if (run.wait > 0) File(script, "${i + 1}.wait").writeText("${run.wait}")
    }
    return check(dir, problem, "viper" to tools.path, "reuse" to "false", "viper.jvm" to "-Dsaid=$script", *settings, into = into, checker = checker)
}

/** How often the Silicon that only plays ran for [into], and the program that each run was given. */
internal fun ran(dir: File, into: String = "work"): List<String> =
    File(dir, "$into-script").list()!!.filter { it.endsWith(".ran") }.sorted().map { File(File(dir, "$into-script"), it).readLines().last().let { program -> File(program).name } }
