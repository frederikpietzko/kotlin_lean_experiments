package korrekt.viper.checker

import korrekt.pipeline.Archive
import korrekt.pipeline.Checker
import korrekt.pipeline.Problem
import korrekt.pipeline.Run
import korrekt.pipeline.Verdict
import korrekt.pipeline.fetched
import korrekt.pipeline.locked
import korrekt.pipeline.remove
import korrekt.pipeline.sha256
import korrekt.viper.VIPER_VERSION
import korrekt.viper.ViperFunction
import korrekt.viper.ViperProblem
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Decides Viper problems with Silicon, the verifier of Viper that executes a program symbolically, and the solver Z3 behind it. Without
 * the option `viper`, it fetches both from [archive], once for this machine.
 */
class ViperChecker(private val archive: Archive? = ViperRelease.archive) : Checker {
    override val name = "viper"
    override val format = ViperProblem.FORMAT
    /** The time in nanoseconds, for the limit of a run. Another one only where a test needs the time to be over at a certain point. */
    internal var clock: () -> Long = System::nanoTime
    override fun check(problem: Problem, work: File, run: Run): Verdict {
        val report = Verification(problem as? ViperProblem ?: throw IllegalArgumentException("korrekt: the Viper checker got a ${problem.format} problem"), work, run, archive, clock).run()
        return if (report == null) Verdict(false) else Verdict(true, report)
    }
}

/**
 * How this checker reads a problem and what Silicon says about it. A result that was kept under another number is not used again:
 * whoever changes what counts as proved here gives this another value.
 */
private const val RULES = "3"

/** A name of Viper, as a pattern. `$` and `'` are letters of it. */
private const val NAME = "[A-Za-z_$][A-Za-z0-9_$']*"

/*
 * Two attempts. The method of a function has lines that turn facts on, and some of these facts, the definitions of other functions, are
 * ones that a proof may use and does not need (ViperFunction.definitions). So a proof has two forms: the method as it is written, and
 * the method without what these lines assume. Z3 sometimes finds a proof in one form only. Without a definition it cannot prove what
 * follows from it, and with it there is more to search, so that Z3 can reach its limit before it gets to the proof.
 *
 * Silicon therefore runs up to two times. The first attempt has every method, each in the form that the translator wants first. The
 * second one has the methods in which a check failed and that have another form, in that other form, and no other method of a
 * function. A check of such a method has failed if it failed in both attempts, and a function is proved if none of its checks has.
 *
 * Why a check that failed in one attempt may count as proved. The two forms of a method are the same code, only that one of them
 * assumes less: what it leaves out are whole `inhale` statements of facts and nothing else (a problem where this checker cannot see
 * that is refused, see `flaws`), and such an `inhale` changes nothing, it only picks the runs of the method that are looked at. So
 * every run of the method as written that keeps to all of its `inhale` is a run of the other form too. Take such a run and suppose
 * that some check is false on it; take the first one. One of the attempts proved that check: in the form of that attempt it holds on
 * every run that gets there, that keeps to the `inhale` on the way, and on which the checks before it hold. The last part is there
 * because Silicon goes on behind every check as if its claim were true, whether it could prove it or not. Our run is such a run: the
 * checks before this one hold on it, because this one is the first that does not. So the check holds on our run, and there is no first
 * false check. Both attempts together prove nothing that Z3 could not prove of the method as written if it never gave up; and that
 * what an `inhale` of the method says is true of every run of the Kotlin code is the business of the translator, as with one attempt.
 *
 * What that rests on:
 *  - "No error at a check" has to mean "proved", also behind a check that failed. It does with `--numberOfErrorsToReport 0`: Silicon
 *    then examines every check behind a failed one. With its own 1 it leaves the method at the first failed check.
 *  - An attempt proves something about a method only if Silicon came to an end, has exactly one result for that method, and nothing
 *    about its answer is out of order. Every answer is read with the same strictness, and what makes one worthless makes the whole
 *    verdict worthless: nothing is proved then. The checks that must fail have to fail in each attempt, because the second one is
 *    another program for Z3, and what Z3 finds is not the same for every program.
 *  - A check is the same check in both forms. Every form has the lines of the program, so a check is known by its line, and an error
 *    in that line is its failure, whichever part of its claim could not be proved and on whichever way through the code. A check that
 *    fails for one part of its claim in one attempt and for another part in the other one counts as failed. That errs to the safe side.
 *    It needs Silicon to count the lines as the tables of the problem do, in both attempts. Silicon ends a line at a carriage return
 *    too, so a program that has one anywhere but in front of a line feed is refused: behind it, an error would be in another line for
 *    Silicon, and in yet another one in the attempt that has the carriage return no more.
 *  - Nothing else differs between the forms. The program of an attempt is made line by line: the lines of a method that the attempt
 *    leaves out become comments, and a definitions line becomes `inhale true`, with the old line as its comment. That is the program
 *    as written without some methods and with `true` in the place of some facts, and nothing else, only if five things hold. A
 *    problem in which this checker cannot see one of them is refused (`flaws`). Each of them was tried with Silicon first, but for
 *    the permissions and the annotations: without it, a claim that is false was proved.
 *      - A definitions line is one whole `inhale` of a fact (`assumption`): no second statement is in the line, and no permission.
 *      - The term of that `inhale` ends with its line, because what follows the line starts a statement (`begins`). Viper wants
 *        nothing between two statements and takes a term over several lines. With `==> false` in the next line, the method as
 *        written would assume that its fact is false, and the other form `true ==> false`, after which every check holds.
 *      - The lines of a function are its method, all of it and nothing else (`partial`). Lines that are a part of another method
 *        would be gone from that method in the attempt that tries it again.
 *      - Nothing begins in one line and ends in another, as a block comment and a text in quotes can.
 *      - Nothing in front of a method belongs to it, as an annotation does. An attempt without the method would leave its annotation
 *        to the next thing in the program. No annotation that this Silicon knows without a text in quotes changes what is proved, so
 *        there was nothing to try. A program with one is refused all the same: what the next Silicon makes of one, nobody knows here.
 *    The line stays a statement, and is no comment, for the code around it. Without the line, `a,` in front of it and `b := m()`
 *    behind it are one statement, where the program as written is no program at all; and when the form without the definitions is
 *    the first one and proves everything, Silicon never sees the program as written. With `inhale true` it sees the same words in
 *    both forms, but for the terms of the definitions lines. These terms alone it may never read. That costs nothing: the checks
 *    are proved without them, and so they hold with every fact in their place.
 *    And the methods of the other functions, which the second attempt leaves out, are needed by nobody: a method that is called and
 *    not there is an error of Silicon, and so the end of everything.
 */

/**
 * Decides the [claims] with Silicon, in the directory [work]. Errors go to the [build]. [clock]: the time in nanoseconds.
 *
 * What it leaves in [work], for whoever wants to know how a verdict came about: `Gen.vpr` and `checks.txt`, the problem as the
 * translator wrote it; `attempts.txt`, which says for each attempt what was run, how long, and which checks failed; of the first
 * attempt `command.txt`, `silicon.txt` with what Silicon wrote, and `silicon-errors.txt` if it wrote to its other output; of the second
 * attempt the same files with `-2` in their names; and `Gen-1.vpr` or `Gen-2.vpr`, the program of an attempt, if it is not the text of
 * `Gen.vpr`. Every line of these programs has the number that it has in `Gen.vpr`: `// not in this attempt` stands for a line of a
 * method that the attempt does without, and `inhale true   // left out in this attempt: ...` for a definitions line. A result that is
 * used again leaves the problem only.
 */
internal class Verification(private val claims: ViperProblem, private val work: File, private val build: Run, archive: Archive?, private val clock: () -> Long = System::nanoTime) {
    private val settings = build.settings
    /** The Viper tools are the directory that contains `backends/viperserver.jar` and `z3/bin/z3`. Without the option, the checker uses the ones that it fetches itself. */
    private val tools = ViperToolchain(settings["viper"]?.let { File(it).absoluteFile }, settings.fetched, archive)
    private val gen = File(work, "Gen.vpr")
    private val attempts = File(work, "attempts.txt")
    private val lines = claims.program.removeSuffix("\n").split('\n')
    private val functions = claims.functions
    private val checkAt = claims.checks.associateBy { it.at }
    private val mustFail = claims.mustFail

    /** What does not fit: a line and a column of the program, and what is wrong there. */
    private class Unfit(val line: Int, val column: Int, val text: String)

    /**
     * The lock of [work], next to the directory and not in it, because what is in it is deleted. Links on the way to the directory are
     * followed, so that two names of one directory have one lock.
     */
    private val alone = work.absoluteFile.let { File(it.parentFile?.canonicalFile ?: it, it.name + ".lock") }

    /**
     * The report, or null if something is not proved; every reason has been reported as an error.
     *
     * From the first file to the verdict, the directory belongs to this run. Two compilations with one work directory (two builds of
     * one checkout at once) once had a lock for each problem only: the second one replaced `Gen.vpr` before the Silicon of the first
     * one had read it, and the first one took the answer about the other program for its own, and kept a false claim as proved.
     */
    fun run(): String? {
        // Where the lock cannot be made, nothing keeps two builds apart, so nothing is decided. Asked before `locked`, which
        // ends with the exception of Java for a directory that cannot be written: a build then ended with a stack trace, and no message.
        val reason = try { alone.parentFile?.mkdirs(); java.io.RandomAccessFile(alone, "rw").close(); null } catch (e: IOException) { e.message ?: e.toString() } catch (e: SecurityException) { e.message ?: e.toString() }
        if (reason != null) {
            build.error("the Viper checker cannot create or open its lock file ${alone.path} ($reason). It keeps the file next to its work directory, so that two builds never use that directory at the same time; without it nothing is checked. Make the directory ${alone.parentFile?.path} writable, or give the build another work directory")
            return null
        }
        return locked(alone) { decide() }
    }

    private fun decide(): String? = try {
        // What is claimed is there for people in every case, also when the answer is known already.
        remove(work); claims.write(work)
        val flaws = flaws()
        if (flaws.isNotEmpty()) {
            flaws.take(5).forEach { build.error(gen.path, maxOf(it.line, 1), 1, "internal error: the Viper problem does not fit together: ${it.text}") }
            null
        } else {
            val options = ViperOptions(settings)
            // Everything that the verdict depends on, and what the report says. Which form of a proof comes first is part of it: it should
            // decide about time only, but what Z3 finds in an attempt depends on what it was asked before.
            val key = sha256(listOf("rules $RULES") + tools.identity + options.identity + listOf(claims.program, claims.table, "${claims.sanity}", claims.nets.joinToString(" ")) +
                functions.flatMap { listOf(it.method, it.readable, "${it.first}", "${it.last}", it.definitions.joinToString(" "), "${it.plainFirst}") })
            val proved = File(settings.cache, "proved/$key.txt")
            locked(File(settings.cache, "proved/$key.lock")) {
                if (settings.reuse && proved.exists()) proved.readText().let { known -> known.indexOf('\n').let { if (it < 0) "$known, result reused" else known.substring(0, it) + ", result reused" + known.substring(it) } }
                else prove(options)?.also { proved.writeText(it) }
            }
        }
    } catch (e: ViperFailure) { build.error(e.message!!); null }

    /**
     * Why the parts of the problem do not fit together. Then nothing is run: with a table of checks that is about other lines than the
     * program has, a claim that fails could be taken for another one, or for none; and with a form of a proof that leaves out more than
     * facts, a claim could be proved of another program.
     */
    private fun flaws(): List<Unfit> {
        val flaws = mutableListOf<Unfit>(); val size = lines.size
        fun flaw(line: Int, text: String) { flaws += Unfit(if (line in 1..size) line else 1, 1, text) }
        fun text(line: Int) = lines[line - 1].trim().take(120)
        for (f in functions) if (f.first < 1 || f.last > size || f.first > f.last) flaw(f.first, "the method ${f.method} of ${f.readable} is said to be the lines ${f.first} to ${f.last} of a program with $size lines")
        for ((method, same) in functions.groupBy { it.method }) if (same.size > 1) flaw(same[1].first, "the method $method is the proof of ${same.size} functions: ${same.joinToString { it.readable }}")
        for ((a, b) in functions.sortedBy { it.first }.zipWithNext()) if (b.first <= a.last) flaw(b.first, "the methods ${a.method} and ${b.method} are said to share the line ${b.first}")
        // The second attempt leaves a method out by its lines, so these lines have to be the method, all of it and nothing else.
        for (f in functions) if (f.first >= 1 && f.last <= size && f.first <= f.last) partial(f)?.let { flaw(f.first, "the lines ${f.first} to ${f.last} are not the method ${f.method} and nothing else: $it") }
        // The checks that must fail: the one of the whole program, and the nets.
        for (at in mustFail.distinct()) when {
            at !in 1..size -> flaw(at, "the check that must fail is said to be in line $at of a program with $size lines")
            !Regex("\\bassert\\s+false\\b").containsMatchIn(lines[at - 1]) -> flaw(at, "the check that must fail has to be an 'assert false', and line $at is: ${text(at)}")
            // Silicon goes on after a failed assert as if the claim held. After this one, every check of the method would hold.
            claims.functionAt(at) != null -> flaw(at, "the check that must fail is in line $at, inside of the method ${claims.functionAt(at)!!.method} of a function")
        }
        // Two of them in one line would be one check, and the other one a check that nobody looks at.
        for ((at, same) in mustFail.groupBy { it }) if (same.size > 1) flaw(at, "line $at is said to be ${same.size} of the checks that must fail")
        for (c in claims.checks) when {
            c.at !in 1..size -> flaw(c.at, "the check '${c.what}' is said to be in line ${c.at} of a program with $size lines")
            c.at in mustFail -> flaw(c.at, "the check '${c.what}' is said to be in line ${c.at}, which is the check that must fail")
            // An `assert` in the comment of a line is none: nothing would ever fail there, and the claim would count as proved.
            !Regex("\\bassert\\b").containsMatchIn(lines[c.at - 1].substringBefore("//")) -> flaw(c.at, "the check '${c.what}' is said to be in line ${c.at}, which has no assert: ${text(c.at)}")
            claims.functionAt(c.at) == null -> flaw(c.at, "the check '${c.what}' in line ${c.at} is in no method of a function")
        }
        for ((at, same) in claims.checks.groupBy { it.at }) if (same.size > 1) flaw(at, "line $at is said to have ${same.size} checks: ${same.joinToString { it.what }}")
        // The program of an attempt has other text in the place of some lines. A comment between /* and */ and a text in quotes can go
        // over several lines. If one began or ended in a line that an attempt writes anew, the lines behind it would be code in one
        // form and none in the other. Tried with Silicon: such a comment began in a definitions line and hid the `inhale false` of
        // the next line, but only in the program as written, and a claim that is false was proved by the other form. Without them,
        // every line is code up to its `//`, whatever the lines before it are. An annotation is refused with them: it is in front of
        // what it is about, so the one of a method is outside of the lines of its function, and an attempt without the method would
        // leave it to whatever comes next.
        lines.indices.firstOrNull { Regex("/\\*|\\*/|\"|@").containsMatchIn(lines[it].substringBefore("//")) }?.let {
            flaw(it + 1, "the program has a comment between /* and */, a text in quotes or an annotation, which this checker does not read, in line ${it + 1}: ${text(it + 1)}")
        }
        // A line of the tables ends at a line feed. Silicon ends a line at a carriage return too, unless a line feed follows it at once
        // (read in the code of its parser, and tried). Behind another one, it would name other lines than the tables: a failed check
        // would be taken for the check in the line after it, and if the next attempt has no such carriage return, because the line is
        // left out there, for a third one. Tried with Silicon: a check that failed in both attempts was not among the failed ones.
        Regex("\r(?!\n)").find(claims.program)?.let { found ->
            val at = claims.program.take(found.range.first).count { it == '\n' } + 1
            flaw(at, "line $at of the program has a carriage return without a line feed behind it, which Silicon takes for the end of a line: the lines behind it would not be the lines of the checks")
        }
        // The lines that one form of a proof leaves out. Without anything but an assumption, the method would be other code, or have a check less.
        val resources = resources()
        for (f in functions) for (at in f.definitions) when {
            at !in 1..size || at !in f.first..f.last -> flaw(at, "line $at is said to be a definitions line of the method ${f.method}, which is the lines ${f.first} to ${f.last}")
            at in checkAt -> flaw(at, "line $at is said to be a definitions line of the method ${f.method}, and it is the check '${checkAt.getValue(at).what}'")
            at in mustFail -> flaw(at, "line $at is said to be a definitions line of the method ${f.method}, and it is a check that must fail")
            !assumption(lines[at - 1], resources) -> flaw(at, "a definitions line has to be one 'inhale' of a fact and nothing else: of a name, of a call, or of a term in parentheses; line $at of the method ${f.method} is: ${text(at)}")
            else -> {
                // The term of the line ends with the line only if the next thing in the method cannot be a part of a term.
                val next = (at + 1..f.last).firstOrNull { lines[it - 1].substringBefore("//").isNotBlank() }
                if (next == null || !begins.containsMatchIn(lines[next - 1].trimStart())) flaw(at, "behind a definitions line, a statement has to begin that this checker knows ('}', var, inhale, assert, if, goto, label or an assignment), " +
                    "so that the term of the line ends there; behind line $at of the method ${f.method} comes: ${if (next == null) "nothing of the method" else text(next)}")
            }
        }
        return flaws
    }

    /**
     * Why the lines of [f] are not its method from its first word to the brace that closes its body, with nothing in front of it and
     * nothing behind it; null if they are.
     *
     * Tried with Silicon: the lines of one function were said to be a single line in the method of another one, the assignment
     * `y := 0` in front of the claim `y != 0`, and its own method was said to be part of a third. Every table was in order, and every
     * method had its result. The claim failed in the first attempt and was proved in the second one, which had a comment in the place
     * of the assignment.
     *
     * The brace that opens first is the one of the body: in front of the body, a brace can only be the one of a trigger, and that
     * one comes behind `::`. Should the method have no body, and the brace belong to what follows it, then Silicon says so about the
     * method, and that is an error of its own. A brace in a comment that goes over lines, or in a text in quotes, would be no brace:
     * a program with one of them is refused.
     */
    private fun partial(f: ViperFunction): String? {
        fun code(at: Int) = lines[at - 1].substringBefore("//")
        if (!Regex("^\\s*method\\s+${Regex.escape(f.method)}\\s*\\(").containsMatchIn(code(f.first))) return "line ${f.first} has to start with 'method ${f.method}('"
        var depth = 0; var before = ' '
        for (at in f.first..f.last) for ((i, c) in code(at).withIndex()) {
            if (c == '{') { if (depth == 0 && before == ':') return "the brace that opens first, in line $at, is the one of a trigger"; depth++ }
            else if (c == '}') {
                if (depth == 0) return "a brace closes in line $at that these lines do not open"
                if (--depth == 0) return if (at == f.last && code(at).substring(i + 1).isBlank()) null else "the brace that opens first closes in line $at, and that is not the end of line ${f.last}"
            }
            if (!c.isWhitespace()) before = c
        }
        return if (depth == 0) "no brace opens in them, so they have no body" else "the brace that opens first does not close in them"
    }

    /**
     * How the statement behind a definitions line begins: with the end of a block, or with one of the statements that a translator
     * writes into a method. None of these can go on a term. A list of what can, the signs and the words like `in` and `union`, would
     * be wrong as soon as Viper learns a new one.
     */
    private val begins = Regex("^(?:\\}|(?:var|inhale|assert|if|goto|label)(?![A-Za-z0-9_$'])|$NAME\\s*:=)")

    /**
     * The names that say something else than a fact when they are assumed: `acc` is a permission, a predicate is one too, and a macro
     * can stand for any text. With a permission more, a method is another method, and not the same one with fewer runs.
     */
    private fun resources(): Set<String> =
        setOf("acc") + lines.flatMap { line -> Regex("\\b(?:predicate|define)\\s+($NAME)").findAll(line.substringBefore("//")).map { it.groupValues[1] } }

    /**
     * Whether [line] is one statement that assumes a fact, and nothing else: `inhale`, then one term that ends where the line ends, then
     * at most a comment. The term is a name, a call, or something in parentheses, with `!` in front if it likes, and it has none of the
     * [resources] and no `--*`, which is a permission as well.
     *
     * That the line starts with `inhale` is not enough. Viper takes several statements in one line, with nothing in between: of
     * `inhale true x := x + 1` the other form of the proof would lose the assignment too, and what it proves is then about another
     * program (tried with Silicon: `assert x == 0` behind it fails as written and is proved without the line). A term in parentheses
     * has no statement in it, and a line that ends with it has none behind it.
     */
    private fun assumption(line: String, resources: Set<String>): Boolean {
        val code = line.substringBefore("//").trim()
        // `inhale$x(y)` is no inhale: it is the call of a method with that name.
        val term = Regex("inhale(?![A-Za-z0-9_$'])\\s*(?:!\\s*)*(.+)").matchEntire(code)?.groupValues?.get(1) ?: return false
        if ("--*" in term || Regex(NAME).findAll(term).any { it.value in resources }) return false
        val open = term.indexOf('(')
        if (open < 0) return Regex(NAME).matches(term)
        if (open > 0 && !Regex(NAME).matches(term.substring(0, open))) return false
        // The parenthesis that opens first has to be the one that closes last.
        var depth = 0
        for ((i, c) in term.withIndex()) if (c == '(') depth++ else if (c == ')' && --depth == 0) return i == term.lastIndex
        return false
    }

    /**
     * What Silicon found in one attempt: for each function that it has a result for, by the name of its method, the lines of the checks
     * that failed with what could not be proved there. [stopped]: Silicon did not come to an end, so nothing is proved by this attempt.
     */
    private class Found(val failed: Map<String, Map<Int, List<String>>>, val stopped: Boolean)

    /**
     * One run of Silicon. Its program has the methods of the functions [asked] and no method of another function ([all]: they are all
     * of them), and the methods of [plain] are without their definitions lines.
     */
    private inner class Attempt(val number: Int, val asked: List<ViperFunction>, val plain: List<ViperFunction>, private val all: Boolean) {
        private val methods = asked.map { it.method }.toSet()
        /**
         * The program of this attempt, line by line the program of the problem: the lines of a method that is left out are comments,
         * and a definitions line that is left out is `inhale true`, with the old line as its comment, so that a statement stays where
         * one was (see "Two attempts").
         */
        private val text = claims.attempt(plain.map { it.method }.toSet(), if (all) null else methods)
        /**
         * What Silicon gets: the program of the problem, or a file of its own if this attempt has another text. Every line of it has
         * the number that it has in the program, so the tables of the problem are about both, and an error in one is at the same place
         * in the other.
         */
        val program = if (text == claims.program) gen else File(work, "Gen-$number.vpr")
        private val suffix = if (number == 1) "" else "-$number"
        private val said = File(work, "silicon$suffix.txt")
        /** For the text of an internal error: in which answer of Silicon to look, if not in the first one. */
        private val where = if (number == 1) "" else " in attempt $number (see ${said.name})"

        /**
         * Lets Silicon verify the program for at most [millis] milliseconds, and reads what it says. Null: the answer is worth nothing,
         * and the reasons are reported.
         */
        fun run(options: ViperOptions, millis: Long): Found? {
            val start = clock()
            if (program != gen) program.writeText(text)
            val command = tools.command(program, options)
            File(work, "command$suffix.txt").writeText(command.joinToString(" ") { if (' ' in it) "'$it'" else it } + "\n")
            val silicon = tools.silicon(command, work, millis)
            // What Silicon wrote, as it wrote it, for whoever wants to know how a verdict came about.
            said.writeText(silicon.out)
            if (silicon.err.isNotEmpty()) File(work, "silicon-errors$suffix.txt").writeText(silicon.err)
            note("attempt $number: ${program.name}, command$suffix.txt, ${said.name}; ${seconds((clock() - start) / 1_000_000)} s of at most ${seconds(millis)} s\n" +
                (if (all) "" else "  only the methods: ${methods.joinToString()}\n") + (if (plain.isEmpty()) "" else "  without their definitions lines: ${plain.joinToString { it.method }}\n"))
            // The answer is about the file that Silicon read, and the tables are about the program that was written there. Not every
            // writer takes the lock of the directory: a build without proofs writes its problem there, and so does a person.
            if ((try { program.readText() } catch (_: IOException) { null }) != text) {
                note("  the answer of Silicon is worth nothing: ${program.name} is not what this attempt wrote\n")
                throw ViperFailure("${program.path} is not the program that was written there before Silicon ran, so what Silicon said is about another program and proves nothing. Does another build use the directory $work at the same time?")
            }
            val output = SiliconOutput.read(silicon.out, program.name, whole = !silicon.stopped)
            val banner = output.banner
            if (banner != null && banner != ViperRelease.SILICON) throw ViperFailure("korrekt needs the Silicon of Viper $VIPER_VERSION, which is '${ViperRelease.SILICON}', but ${tools.home} has: $banner")
            // Silicon did run, and something else wrote first where it writes: a line of the JVM, which an option of `viper.jvm` can still ask for.
            // The same for results of Silicon without its name in front of them: it ran, whatever took its first line away.
            if (banner == null && !silicon.stopped && (silicon.out.lineSequence().any { it == ViperRelease.SILICON } || output.members.isNotEmpty() || output.finished)) {
                throw ViperFailure("Silicon gave no verdict, so nothing is proved: what it wrote (see ${said.name}) does not begin with its name, but with: " + silicon.out.lineSequence().first().take(300))
            }
            if (banner == null && !silicon.stopped) throw ViperFailure("Silicon did not run (exit code ${silicon.exit}): " + silicon.err.ifBlank { silicon.out }.trim().take(700).ifEmpty { "it wrote nothing" })
            val found = if (silicon.stopped) stopped(output) else finished(silicon, output)
            note(when {
                found == null -> "  the answer of Silicon is worth nothing: see the errors of the build\n"
                found.stopped -> "  stopped at the time limit, so it proves nothing; no result for: ${asked.filter { it.method !in found.failed }.joinToString { it.method }.ifEmpty { "no method" }}\n" + failures("failed checks", found.failed)
                else -> failures("failed checks", found.failed)
            })
            return found
        }

        /**
         * An error that Silicon may report in this attempt: a failed check of one of its functions, or a check that must fail. With a
         * [function]: a failed check in the lines of its method.
         */
        private fun SiliconError.fits(function: ViperFunction?): Boolean = claim != null && when (function) {
            null -> line in mustFail && claim == "false" || line in checkAt && claims.functionAt(line)?.method in methods
            else -> line in checkAt && line in function.first..function.last
        }

        private fun internal(unfit: List<Unfit>) = unfit.take(5).forEach { build.error(gen.path, maxOf(it.line, 1), maxOf(it.column, 1), "internal error: the generated Viper does not check$where: ${it.text.take(700)}") }
        /**
         * Reports that Silicon gave no verdict, with what happened. Not [internal]: none of this says that the generated Viper is
         * wrong. Silicon ended without a result, or its prover gave it no answer, or there is something in what it wrote that is no
         * result of Silicon: a line of the JVM or of a log, an exception, a message that is cut off. Nothing is proved then, and
         * nothing is known about the program. Every one of them was reported as "the generated Viper does not check" before.
         */
        private fun noVerdict(unfit: List<Unfit>) = unfit.take(5).forEach {
            build.error(gen.path, maxOf(it.line, 1), maxOf(it.column, 1), "internal error: Silicon gave no verdict${if (number == 1) "" else " in attempt $number"}, so nothing is proved (what it wrote is in ${said.name}): ${it.text.take(700)}")
        }
        /**
         * The texts of [strange] that name no place in the program, each with what it is. (One that names a place is something that
         * Silicon has to say about the program there, such as a warning of the verifier about a quantifier, and that is an error of
         * the generated Viper.) A message about a member that is not in order is described, see [SiliconOutput.broken].
         */
        private fun unread(output: SiliconOutput) = strange(output).filter { it.line == 0 }.map { Unfit(0, 0, SiliconOutput.broken(it.text) ?: "it wrote something that is no result: ${it.text}") }
        private fun unfit(function: ViperFunction, text: String) = Unfit(function.first, 1, text)
        /** What Silicon wrote that it never writes about a program in order, at the place that the text names, if it names one. */
        private fun strange(output: SiliconOutput) = output.strange.map { said -> SiliconOutput.place(said.lineSequence().first(), program.name).let { Unfit(it?.first ?: 0, it?.second ?: 0, said) } }
        /** The method of a function that is not part of this attempt is a comment in its program, so Silicon has nothing to say about it. */
        private fun absent(function: ViperFunction, results: List<SiliconMember>) =
            if (results.isEmpty()) null else unfit(function, "Silicon has a result for the method ${function.method} of ${function.readable}, which is not in the program of this attempt")

        /**
         * Silicon came to an end. The failed checks of every function of this attempt, or null with the reasons reported if something
         * makes the whole answer worthless: an error that is no failed check, a program that proves false, text that Silicon never
         * writes for a program in order, or an answer that contradicts itself.
         */
        private fun finished(silicon: ToolRun, output: SiliconOutput): Found? {
            // An error which says that Silicon and its prover did not understand each other (the prover ended, or wrote something that
            // Silicon did not expect) is no error of a check, and text that is no result is none either: see `noVerdict`.
            val (lost, other) = output.errors.filter { !it.fits(null) }.partition { it.text.startsWith("Interaction with prover ") }
            val wrong = other.map { Unfit(it.line, it.column, it.text) } + strange(output).filter { it.line > 0 }
            val none = lost.map { Unfit(it.line, it.column, "its prover gave it no answer that it could use: ${it.text}") } + unread(output)
            if (wrong.isNotEmpty() || none.isNotEmpty()) { internal(wrong); noVerdict(none); return null }
            if (!output.finished) { noVerdict(listOf(Unfit(0, 0, "it stopped with exit code ${silicon.exit} and without a result" + silicon.err.trim().take(500).let { if (it.isEmpty()) "" else ": $it" }))); return null }
            // Silicon ends with 0 only if it found no error. Something else means that what it wrote is not what it did.
            if ((silicon.exit == 0) != output.errors.isEmpty()) { internal(listOf(Unfit(0, 0, "Silicon stopped with exit code ${silicon.exit}, and reported ${output.errors.size} errors"))); return null }
            // Every program has checks that must fail. A program in which one of them holds contradicts itself, and then every claim holds in it.
            val holds = mustFail.filter { at -> output.errors.none { it.line == at } }
            if (holds.isNotEmpty()) { holds.take(5).forEach { build.error(gen.path, it, 1, "internal error: the generated Viper is inconsistent (it proves false)$where") }; return null }
            // What Silicon said about each method has to be the same as its list of errors: a method that it never looked at proves nothing.
            val disagree = functions.mapNotNull { f ->
                val results = output.members.filter { it.method == f.method }; val listed = output.errors.filter { it.line in f.first..f.last }.map { it.line }.toSet()
                when {
                    f.method !in methods -> absent(f, results)
                    results.size != 1 -> unfit(f, "Silicon has ${if (results.isEmpty()) "no result" else "${results.size} results"} for the method ${f.method} of ${f.readable}")
                    // Silicon is content with a method that has no body, because there is nothing to verify in it.
                    !results[0].body -> unfit(f, "the method ${f.method} of ${f.readable} has no body, so nothing of it is verified")
                    results[0].errors.any { !it.fits(f) } -> results[0].errors.first { !it.fits(f) }.let { Unfit(it.line, it.column, "in the method ${f.method} of ${f.readable}: ${it.text}") }
                    results[0].errors.map { it.line }.toSet() != listed -> unfit(f, "Silicon reports errors in the lines ${results[0].errors.map { it.line }.toSortedSet()} of the method ${f.method}, and its list of all errors has the lines ${listed.toSortedSet()} of it")
                    else -> null
                }
            }
            if (disagree.isNotEmpty()) { internal(disagree); return null }
            // The same for the rest of the program, where the checks that must fail are: so far only the list said that they failed.
            val told = output.members.flatMap { it.errors }.map { it.line }.toSortedSet(); val listed = output.errors.map { it.line }.toSortedSet()
            if (told != listed) { internal(listOf(Unfit(0, 0, "Silicon reports errors in the lines $told of the members of the program, and its list of all errors has the lines $listed"))); return null }
            return Found(asked.associate { f -> f.method to output.errors.filter { it.line in f.first..f.last }.groupBy({ it.line }, { it.claim!! }) }, stopped = false)
        }

        /**
         * Silicon was stopped because it took too long. What it wrote before is read as strictly as the rest. The failed checks of the
         * functions that it was done with; a function that is not among them has no result.
         */
        private fun stopped(output: SiliconOutput): Found? {
            val results = functions.associateWith { f -> output.members.filter { it.method == f.method } }
            val none = unread(output)
            val wrong = strange(output).filter { it.line > 0 } + results.mapNotNull { (f, found) ->
                if (f.method !in methods) absent(f, found)
                else if (found.size > 1) unfit(f, "Silicon has ${found.size} results for the method ${f.method} of ${f.readable}")
                else found.firstOrNull()?.errors?.firstOrNull { !it.fits(f) }?.let { Unfit(it.line, it.column, "in the method ${f.method} of ${f.readable}: ${it.text}") }
            }
            if (wrong.isNotEmpty() || none.isNotEmpty()) { internal(wrong); noVerdict(none); return null }
            return Found(asked.filter { results.getValue(it).size == 1 }.associate { f -> f.method to results.getValue(f)[0].errors.groupBy({ it.line }, { it.claim!! }) }, stopped = true)
        }
    }

    private fun seconds(millis: Long) = "%.1f".format(Locale.ROOT, millis / 1000.0)
    private fun note(text: String) = attempts.appendText(text)
    /** One line for people: the lines of the failed checks, by method, in the order of the problem. */
    private fun failures(title: String, failed: Map<String, Map<Int, List<String>>>) =
        "  $title: " + functions.filter { !failed[it.method].isNullOrEmpty() }.joinToString("; ") { f -> "${f.method} in line " + failed.getValue(f.method).keys.sorted().joinToString() }.ifEmpty { "none" } + "\n"

    /** Runs the attempts. The report if every function is proved; otherwise null, and every reason is reported as an error. */
    private fun prove(options: ViperOptions): String? {
        val start = clock()
        // Getting the tools is something that a machine does once, and it can take minutes: it is no part of the time of the attempts.
        tools.prepare()
        // The time of the option `timeout` is for both attempts together.
        val began = clock(); val limit = TimeUnit.SECONDS.toMillis(settings.timeout)
        val first = Attempt(1, functions, functions.filter { it.plainFirst && it.definitions.isNotEmpty() }, all = true)
        val one = first.run(options, limit) ?: return null
        // The functions that have another form to try: a check failed, and the proof has lines that it can do without.
        val again = functions.filter { it.definitions.isNotEmpty() && !one.failed[it.method].isNullOrEmpty() }
        var two: Found? = null
        // After an attempt that was stopped, no time is left.
        if (!one.stopped && again.isNotEmpty()) {
            val left = limit - (clock() - began) / 1_000_000
            if (left > 0) two = Attempt(2, again, again.filter { it !in first.plain }, all = false).run(options, left) ?: return null
            else note("attempt 2: not run, because attempt 1 took the ${settings.timeout} s that both attempts have together\n")
        }
        // What stands of the first attempt. A failed check of it is gone only if the second attempt has a result for the function, and
        // no error at that check.
        val failed = functions.associate { f ->
            val once = one.failed[f.method].orEmpty(); val twice = if (f in again) two?.failed?.get(f.method) else null
            f.method to if (twice == null) once else once.filterKeys { it in twice }
        }
        var said = false
        for (f in functions) {
            val stand = failed.getValue(f.method)
            // Only an attempt that was stopped has no result for a function.
            if (f.method !in one.failed) {
                said = true
                build.error(f.path, f.line, 1, "cannot prove ${f.readable.substringAfterLast('.')}: the proof was not finished after ${settings.timeout} s, so nobody knows if it is right; split the function, or make its contract shorter")
            } else if (stand.isNotEmpty()) { said = true; explain(f, stand, late = f in again && two?.failed?.containsKey(f.method) != true) }
        }
        // A Silicon that did not come to an end proves nothing, whatever it said before: it has not shown that the checks that must
        // fail do fail, and nobody compared what it said about the methods with a result.
        val stopped = one.stopped || two?.stopped == true
        if (stopped && !said) build.error("Silicon did not come to an end within ${settings.timeout} s, so nothing is proved")
        note(failures("result: " + (if (stopped) "nothing is proved, because Silicon was stopped" else if (said) "not proved" else "every function is proved") + "; failed checks that stand", failed).trimStart())
        if (stopped || said) return null
        val width = functions.maxOfOrNull { it.readable.length } ?: 0
        return "${functions.size} functions proved (${functions.size} automatically, 0 by hand) in ${"%.1f".format(Locale.ROOT, (clock() - start) / 1e9)} s" +
            functions.joinToString("") { "\n  ${it.readable.padEnd(width)}  automatically" }
    }

    /**
     * One compiler error for each check of [function] that failed, at the place in the Kotlin code that the check names: the first four
     * in the order of the checks. [failed]: what Silicon could not prove in the first attempt, by the line of the check. [late]: the
     * proof has another form, and the time was over before Silicon had a result for it.
     */
    private fun explain(function: ViperFunction, failed: Map<Int, List<String>>, late: Boolean) {
        val name = function.readable.substringAfterLast('.')
        val checks = failed.keys.map { checkAt.getValue(it) }.sortedWith(compareBy({ it.order }, { it.at })).take(4)
        val found = if (late) "no proof found, and a second attempt had no result when the time limit of ${settings.timeout} s was over: the claim may be false, or it needs a stronger contract or invariant, or more time"
            else "no proof found: the claim may be false, or it needs a stronger contract or invariant"
        checks.forEachIndexed { i, check ->
            val claim = failed.getValue(check.at).distinct().joinToString("; ").take(400)
            val file = claims.sources.firstOrNull { it.label == check.label }?.path ?: function.path
            build.error(file, check.line, check.column, "cannot prove in $name: ${check.what}\n  claim: $claim" + if (i == checks.lastIndex) "\n  $found" else "")
        }
    }
}
