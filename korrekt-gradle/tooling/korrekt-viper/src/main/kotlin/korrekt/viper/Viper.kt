package korrekt.viper

import korrekt.pipeline.Problem
import java.io.File

/*
 * What the translator to Viper and the checker with Viper agree on: the form of a problem, and the prelude that generated code is written
 * against. Whoever writes another checker for Viper problems, or another translator for the Viper checker, needs only this.
 */

/** The release of the Viper tools (Silicon and Z3) that the encoding was tested with. */
const val VIPER_VERSION = "26.08"

/** `prelude.vpr`: Kotlin's numbers, nullable values, strings and function values in Viper. Every problem starts with it. */
object ViperPrelude {
    val source: String by lazy { ViperPrelude::class.java.getResource("/korrekt/viper/prelude.vpr")!!.readText() }
}

/** A verified Kotlin file: where it is, and what the places of the checks call it. */
class ViperSource(val path: String, val label: String)

/**
 * The proof of one function: the method [method] of the program, which is the lines [first] to [last] of it (the first line of the
 * program is line 1). These lines are the method and nothing else: the first one begins with `method <name>(`, and the last one ends
 * with the brace that closes the body. No other method calls it. [readable], [path] and [line]: the function for people, and where its
 * code is.
 *
 * [definitions]: the lines of the method that only add facts which the proof may use and does not need, namely the `inhale` of the
 * definitions of functions. A proof has two forms, with these lines and with `inhale true` in the place of each. Both forms assume only
 * what is true, so a check holds if it is proved in one of them, and a function is proved if every check of its method is. A prover
 * sometimes finds a proof in one form only: with the definitions it knows more and has more to search. Each of these lines is one whole
 * `inhale` statement alone in its line, of a name, a call or a term in parentheses, with no permission in it, and the next line of the
 * method that has code begins a statement (`}`, `var`, `inhale`, `assert`, `if`, `goto`, `label` or an assignment): otherwise the two
 * forms could differ in more than these facts, and a checker refuses the problem. [plainFirst]: the form without these lines is the one
 * to try first, because the definitions hold arithmetic that a prover gets lost in. It decides about time only, never about what is
 * proved.
 */
class ViperFunction(
    val method: String, val readable: String, val path: String, val line: Int, val first: Int, val last: Int,
    val definitions: List<Int> = emptyList(), val plainFirst: Boolean = false,
)

/**
 * One claim that the prover has to decide: the `assert` in line [at] of the program. It belongs to the function whose method has that
 * line. [label], [line], [column]: the place in the Kotlin code that an error names, [label] being the [ViperSource.label] of the file.
 * [what]: what could not be proved there, such as `overflow` or `ensures of abs`. [order]: the position among the checks of its function
 * when several fail; the first ones are reported.
 */
class ViperCheck(val at: Int, val label: String, val line: Int, val column: Int, val what: String, val order: Int)

/**
 * [program]: one Viper file with the model of the core and one method for each function. A function is proved if no check in its method
 * fails. Its lines end with a line feed, and it has no comment between `/*` and `*/`, no text in quotes and no annotation: with one of
 * them, a line could mean something else in one form of a proof than in the other. [functions] are in the order of the report. [sanity]
 * is the line of an `assert false` that must fail: if it does not, the
 * program contradicts itself and proves nothing. [nets] are more lines of this kind, each in a method of its own that is the method of
 * no function: one for each kind of value of the core, where the claim `false` comes after everything that is said about such a value
 * was put to use. Each of them must fail as well.
 */
class ViperProblem(
    val program: String, val functions: List<ViperFunction>, val checks: List<ViperCheck>, val sanity: Int, val sources: List<ViperSource>,
    val nets: List<Int> = emptyList(),
) : Problem {
    override val format get() = FORMAT
    override val claims get() = functions.size

    /** Every line with an `assert false` that must fail: [sanity] and the [nets]. */
    val mustFail: List<Int> get() = listOf(sanity) + nets

    /**
     * The program of one attempt. The methods named in [plain] are written without what their [ViperFunction.definitions] lines assume,
     * and of the methods of functions only those in [only] are there (null: all of them). A method that is left out becomes comments.
     * A definitions line that is left out becomes `inhale true`, with the old line as its comment: it stays a statement, so that the
     * code around it is read as it is read with the line (as a comment, it would join `a,` in front of it and `b := m()` behind it to
     * one statement). So every line of every attempt has the number that it has in [program], and the tables of the problem are right
     * for all of them.
     */
    fun attempt(plain: Set<String>, only: Set<String>? = null): String {
        val lines = program.removeSuffix("\n").split('\n').toMutableList()
        for (f in functions) when {
            only != null && f.method !in only -> for (at in f.first..f.last) lines[at - 1] = "// not in this attempt"
            f.method in plain -> for (at in f.definitions) lines[at - 1] = lines[at - 1].takeWhile { it == ' ' || it == '\t' } + "inhale true   // left out in this attempt: " + lines[at - 1].trim()
        }
        return lines.joinToString("\n", postfix = "\n")
    }

    /** The checks as text, one in each line, for people and for tools that read a problem without the plugin. */
    val table: String get() = checks.joinToString("") { c -> "${c.at}\t${functionAt(c.at)?.method ?: "-"}\t${c.order}\t${c.label}:${c.line}:${c.column} ${c.what}\n" }

    /** The function whose method has the line [at] of the program. */
    fun functionAt(at: Int): ViperFunction? = functions.firstOrNull { at in it.first..it.last }

    override fun write(directory: File) {
        directory.mkdirs()
        File(directory, "Gen.vpr").writeText(program)
        File(directory, "checks.txt").writeText(table)
    }

    companion object { const val FORMAT = "viper" }
}
