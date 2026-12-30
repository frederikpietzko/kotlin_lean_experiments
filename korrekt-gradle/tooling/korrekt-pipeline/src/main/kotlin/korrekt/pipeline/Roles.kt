package korrekt.pipeline

import java.io.File

/*
 * The parts of a build that can be exchanged without knowing the compiler: what a translator writes, who decides it, and steps of one's own.
 * Implementations are found with java.util.ServiceLoader on the class path of the compiler plugin, so a jar next to the plugin is enough.
 * The interface for translators is in korrekt-frontend, because a translator reads the compiler's tree of the program.
 */

/** What a translator writes for a checker: the claims about one core, in the language of some prover. */
interface Problem {
    /** The kind of problem, for example `lean`. A [Checker] with the same format can read it. */
    val format: String
    /** How many functions it makes a claim about. */
    val claims: Int
    /** Writes what a person can read into [directory], without checking anything. */
    fun write(directory: File)
}

/** The problems of a build, by the name of the translator that wrote each one. */
class Problems {
    private val all = LinkedHashMap<String, Problem>()
    @Synchronized operator fun set(translator: String, problem: Problem) { all[translator] = problem }
    @Synchronized operator fun get(translator: String): Problem? = all[translator]
    @Synchronized fun all(): Map<String, Problem> = LinkedHashMap(all)
}

/** What a checker found. If the problem is not [proved], the checker has reported every reason as an error. */
class Verdict(val proved: Boolean, val report: String = "")

/**
 * Decides whether a problem holds: Lean, an SMT solver, the backends of Viper. It is chosen with the option `checker`, and without it
 * if it is the only one for the format of the translator. It works with text, files and processes only, so several can run at the same time.
 */
interface Checker {
    /** The value of the option `checker` that selects it. */
    val name: String
    /** The [Problem.format] it reads. */
    val format: String
    /** Decides [problem]. [work] is a directory for its files that no other checker uses; what is in it shows how the verdict came about. */
    fun check(problem: Problem, work: File, run: Run): Verdict
}

/** What the checkers say about the problems, in an order that does not depend on who was faster. */
class Reports {
    private val parts = sortedMapOf<Int, String>()
    @Synchronized fun add(position: Int, text: String) { parts[position] = text }
    @Synchronized fun text(): String = parts.values.joinToString("\n")
}

/** A check of one's own: a step that the standard pipeline runs in the [stage] it names, after the steps that are there already. */
interface Check : Step {
    /** One of [Stages]. */
    val stage: String
}

/** Changes the standard pipeline before it runs: replaces a step, removes one, or puts a stage in between. */
interface Extension {
    fun extend(pipeline: Pipeline, settings: Settings)
}

/** The stages of the standard pipeline, in their order. A module that only uses a core has [THREADS] and [REPORT]. */
object Stages {
    /** Which files are the core. */
    const val SELECT = "select"
    /** The declarations as they are written: what a core may consist of. */
    const val SUBSET = "subset"
    /** Lambdas that run in place become plain code, the other ones functions. */
    const val LOWER = "lower"
    /** What the translators say about the types. */
    const val TYPES = "types"
    /** Who owns each mutable object, and what code outside of the core could do. */
    const val OWNERSHIP = "ownership"
    /** In which order definitions can be written, and what each proof may use. */
    const val PLAN = "plan"
    /** Each translator writes its [Problem]. */
    const val TRANSLATE = "translate"
    /** The code is again as it was written; the compiler goes on with that. */
    const val RESTORE = "restore"
    /** What goes to other threads, in all code of the module. */
    const val THREADS = "threads"
    /** Each checker decides the problems in its format. */
    const val PROVE = "prove"
    const val REPORT = "report"
    /** What the plugin changes in the compiled code. */
    const val CODE = "code"

    val all = listOf(SELECT, SUBSET, LOWER, TYPES, OWNERSHIP, PLAN, TRANSLATE, RESTORE, THREADS, PROVE, REPORT, CODE)
}

val PROBLEMS = Key<Problems>("problems")
val REPORTS = Key<Reports>("reports")

/**
 * Lets [checker] decide the problem that [translator] wrote. [position]: where its report comes among those of the other checkers.
 * [directory]: where in the work directory its files are; null, if it is the only one, for the work directory itself.
 */
class Prove(private val checker: Checker, private val translator: String, private val position: Int = 0, override val name: String = "${checker.name} proof", private val directory: String? = null) : Step {
    override val needs = listOf(PROBLEMS)
    override val provides = listOf(REPORTS)
    override val concurrent get() = true
    override fun run(run: Run) {
        val problem = run[PROBLEMS][translator] ?: throw IllegalStateException("korrekt: the translator '$translator' has not written a problem")
        if (problem.format != checker.format) throw IllegalStateException("korrekt: the checker '${checker.name}' reads ${checker.format} problems, and the translator '$translator' wrote a ${problem.format} problem")
        val verdict = checker.check(problem, run.settings.work.let { if (directory == null) it else it.resolve(directory) }, run)
        // A checker that says no without a reason must not look like one that says yes.
        if (!verdict.proved) { if (!run.failed) run.error("the checker '${checker.name}' did not accept the claims, and did not say why"); return }
        run.getOrPut(REPORTS) { Reports() }.add(position, verdict.report)
    }
}

/** With `verify=false`: the problems are written, and nobody checks them. Several go to a directory each, with the name of the translator. */
class Unproved : Step {
    override val name = "no proof"
    override val needs = listOf(PROBLEMS)
    override val provides = listOf(REPORTS)
    override fun run(run: Run) {
        val problems = run[PROBLEMS].all(); val work = run.settings.work
        for ((translator, problem) in problems) problem.write(if (problems.size == 1) work else work.resolve(translator))
        val text = "NOT VERIFIED: verification is switched off (${problems.values.maxOf { it.claims }} functions)"
        run.warn(text)
        run.getOrPut(REPORTS) { Reports() }.add(0, text)
    }
}

/** Writes how each function was proved to the file of the option `report`. */
class WriteReport : Step {
    override val name = "report"
    override val needs = listOf(REPORTS)
    override fun run(run: Run) {
        val report = run[REPORTS].text()
        run.settings.report?.writeText(report + "\n")
        run.info(report)
    }
}
