package korrekt.viper.translator

import korrekt.viper.ViperCheck
import korrekt.viper.ViperFunction
import korrekt.viper.ViperPrelude
import korrekt.viper.ViperProblem
import korrekt.viper.ViperSource

/*
 * A whole problem: the prelude, the model of the core, the facts, one method for each proof, and at the end a method that must fail.
 * The line of a check decides at which place of the Kotlin code an error is reported and for which function, and a wrong line is not
 * noticed by anything. So lines are counted in one place only, [ProgramText], and everything that becomes part of a program goes through it.
 */

/**
 * A fact that only the proofs know which may use it (the contract or the definition of a function): the domain `Fact$<name>` with the
 * switch `use$<name>()` and the axiom that the switch implies [body]. A proof turns the fact on by assuming its [switch]. Marks of built
 * values belong in the code of methods only: [body] is written as it is, so take them out before (see `unmarked`), unless a trigger
 * needs one.
 */
class Fact(val name: String, val body: Ex) {
    val switch: Ex get() = App("use\$$name", emptyList())
    /** The names that the fact declares in the program, its domain and its switch: whoever makes a fact makes sure that nothing else has them. */
    val declares: List<String> get() = listOf("Fact\$$name", "use\$$name")
    internal fun lines() = listOf("domain Fact\$$name {", "  function use\$$name(): Bool", "  axiom { use\$$name() ==> ${body.text()} }", "}")
}

/**
 * The proof of one function: its name for people ([readable]), where its code is ([path], [line]), and the [method] that proves it.
 * [plainFirst]: the checker tries the form without the optional lines of the method first (see `ViperFunction.plainFirst`).
 */
class Proof(val readable: String, val path: String, val line: Int, val method: Method, val plainFirst: Boolean = false)

/** The name of the method at the end of every problem. Its only statement is `assert false`. */
const val SANITY = "sanity\$"

/** The lines of a program. [add] is the only way into it, and says in which lines something ended up; the first line of a program is 1. */
private class ProgramText {
    private val lines = ArrayList<String>()

    /**
     * Adds a [block] of text with any number of lines, which end with `\n` or `\r\n`. A line break at its end does not start another line.
     * A carriage return alone is refused: Viper counts it as the end of a line, but a comment goes on behind it.
     */
    fun add(block: String): IntRange {
        val lines = block.split("\r\n", "\n")
        require(lines.none { '\r' in it }) { "a part of the program has a carriage return that is not followed by a line feed" }
        return add(if (lines.size > 1 && lines.last().isEmpty()) lines.dropLast(1) else lines)
    }

    /** Adds [block], one line for each entry. */
    fun add(block: List<String>): IntRange {
        for (line in block) check('\n' !in line && '\r' !in line) { "a line of the program has a line break in it: $line" }
        val first = lines.size + 1
        lines += block
        return first..lines.size
    }

    fun line(number: Int): String = lines[number - 1]
    override fun toString() = lines.joinToString("\n", postfix = "\n")
}

/**
 * The problem for a checker: one Viper program from the [prelude], the blocks of text of the model ([domains], each with as many lines as
 * it likes), the [facts] and the [proofs], in this order, and the tables that say which line is which. The functions of the problem are
 * the proofs in their order, which is the order of the report. The program ends with the method [SANITY], whose claim `false` must fail:
 * it assumes none of the facts, so it shows whether the prelude and the model contradict themselves.
 *
 * [nets] are more methods whose claim must fail (see `ViperProblem.nets`): each is about one kind of value of the core, puts to use
 * what the model says about such a value, and ends with its only check, an [Unreachable]. They come behind the proofs.
 *
 * The blocks are written as they are. Whoever makes one keeps text from Kotlin on the line of its comment, for which [plain] is there.
 * Throws if two methods have one name, if a net has another check than the one at its end, and if a block has a carriage return that
 * ends no line.
 */
fun assemble(
    domains: List<String>, facts: List<Fact>, proofs: List<Proof>, sources: List<ViperSource>, prelude: String = ViperPrelude.source,
    nets: List<Method> = emptyList(),
): ViperProblem {
    val names = proofs.map { it.method.name } + nets.map { it.name }
    require(names.size == names.toSet().size && SANITY !in names) { "two methods of the program have one name" }
    val text = ProgramText()
    text.add(prelude)
    for (domain in domains) { text.add(""); text.add(domain) }
    for (fact in facts) { text.add(""); text.add(fact.lines()) }
    val functions = ArrayList<ViperFunction>()
    val checks = ArrayList<ViperCheck>()
    for (proof in proofs) {
        val printed = proof.method.print()
        text.add("")
        text.add("// ${plain(proof.readable)}")
        val at = text.add(printed.lines)
        functions += ViperFunction(proof.method.name, proof.readable, proof.path, proof.line, at.first, at.last, printed.optional.map { at.first + it }, proof.plainFirst)
        for (c in printed.checks) checks += ViperCheck(at.first + c.line, c.at.label, c.at.line, c.at.column, c.what, c.order)
    }
    val mustFail = ArrayList<Int>()
    for (net in nets) {
        val printed = net.print()
        require(printed.checks.size == 1 && printed.optional.isEmpty()) { "the net ${net.name} needs exactly one check, the claim that must fail" }
        text.add("")
        text.add("// If the claim of this method does not fail, the model says something impossible about a kind of value.")
        val at = text.add(printed.lines)
        mustFail += at.first + printed.checks[0].line
    }
    text.add("")
    text.add("// If the claim of this method does not fail, the program contradicts itself, and nothing in it is proved.")
    val sanity = text.add(listOf("method $SANITY()", "{", "  assert false   // sanity", "}")).first + 2

    for (f in functions) {
        check(text.line(f.first).startsWith("method ${f.method}(") && text.line(f.last) == "}") { "the lines ${f.first} to ${f.last} are not the method ${f.method}" }
    }
    for (c in checks) check(text.line(c.at).trimStart().startsWith("assert ")) { "line ${c.at} of the program is no check" }
    check(text.line(sanity).trim().startsWith("assert false")) { "line $sanity of the program is not the claim that must fail" }
    for (at in mustFail) check(text.line(at).trim().startsWith("assert false")) { "line $at of the program is not a claim that must fail" }
    for (f in functions) for (at in f.definitions) check(text.line(at).trim().startsWith("inhale ")) { "line $at of the program is nothing that a proof can do without" }
    return ViperProblem(text.toString(), functions, checks, sanity, sources, mustFail)
}
