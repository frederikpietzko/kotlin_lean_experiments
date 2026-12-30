package korrekt.frontend

import korrekt.pipeline.Key
import korrekt.pipeline.PROBLEMS
import korrekt.pipeline.Problem
import korrekt.pipeline.Problems
import korrekt.pipeline.Run
import korrekt.pipeline.Step

/**
 * Turns a core into a problem for a checker: in Lean, Rocq, Viper, SMT-LIB. It is found with `java.util.ServiceLoader` on the class path of
 * the compiler plugin, and chosen with the option `translator`.
 *
 * The first rule for every translator: a wrong translation is much worse than a missing feature. What is not understood completely fails
 * with [fail], inside of [guard], and is never approximated.
 */
interface Translator {
    /** The value of the option `translator` that selects it. */
    val name: String
    /** The [Problem.format] it writes. A [korrekt.pipeline.Checker] with the same format can read it. */
    val format: String
    /** Starts the translation of one core. */
    fun translation(core: Core): Translation
}

/**
 * The translation of one core. The pipeline asks for it three times, so that the first mistakes in a program are reported first:
 * names and types before ownership, and the code only when everything else is right.
 */
interface Translation {
    /** The declarations as they are written, before lambdas are expanded: for example names that the target language cannot tell apart. */
    fun declarations(run: Run) {}
    /** The types, when lambdas are expanded and before ownership is checked. */
    fun types(run: Run) {}
    /** The whole problem, when [program] has passed every check that needs no prover. Null: something was reported. */
    fun problem(program: Program, run: Run): Problem?
}

private val TRANSLATIONS = Key<MutableMap<String, Translation>>("translations")
private fun Run.translation(of: Translator): Translation = getOrPut(TRANSLATIONS) { HashMap() }.let { all -> synchronized(all) { all.getOrPut(of.name) { of.translation(this[CORE]) } } }

/** [Translation.declarations] of one translator. */
class Declarations(private val translator: Translator) : Step {
    override val name = "${translator.name} declarations"
    override val needs = listOf(CORE)
    override fun run(run: Run) = run.translation(translator).declarations(run)
}

/** [Translation.types] of one translator. */
class Types(private val translator: Translator) : Step {
    override val name = "${translator.name} types"
    override val needs = listOf(CORE, LOWERED)
    override fun run(run: Run) = run.translation(translator).types(run)
}

/** [Translation.problem] of one translator. */
class Translate(private val translator: Translator) : Step {
    override val name = "${translator.name} translation"
    override val needs = listOf(PROGRAM)
    override val provides = listOf(PROBLEMS)
    override fun run(run: Run) {
        val problem = run.translation(translator).problem(run[PROGRAM], run)
        if (problem == null) { if (!run.failed) run.error("the translator '${translator.name}' wrote no problem, and did not say why"); return }
        run.getOrPut(PROBLEMS) { Problems() }[translator.name] = problem // whether it has the promised format is seen by the step that hands it to a checker
    }
}
