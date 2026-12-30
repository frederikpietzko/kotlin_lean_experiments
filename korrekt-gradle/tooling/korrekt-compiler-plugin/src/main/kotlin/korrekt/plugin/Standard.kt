package korrekt.plugin

import korrekt.frontend.Declarations
import korrekt.frontend.ExpandLambdas
import korrekt.frontend.PlanProofs
import korrekt.frontend.RestoreCode
import korrekt.frontend.SelectCore
import korrekt.frontend.Translate
import korrekt.frontend.Translator
import korrekt.frontend.Types
import korrekt.ownership.OwnershipCheck
import korrekt.pipeline.Check
import korrekt.pipeline.Checker
import korrekt.pipeline.Extension
import korrekt.pipeline.Misconfigured
import korrekt.pipeline.Pipeline
import korrekt.pipeline.Prove
import korrekt.pipeline.Run
import korrekt.pipeline.Settings
import korrekt.pipeline.Stage
import korrekt.pipeline.Stages
import korrekt.pipeline.Step
import korrekt.pipeline.Unproved
import korrekt.pipeline.WriteReport
import korrekt.subset.BoundaryCheck
import korrekt.subset.InitCycleCheck
import korrekt.subset.StructureCheck
import korrekt.threads.CheckOutside
import korrekt.threads.CheckPortable
import java.util.ServiceLoader

/*
 * The standard pipeline: what the plugin does with a module, as a list of stages. Read it from top to bottom to see the whole way of a
 * core. The parts that can be exchanged from outside are found on the class path of the plugin:
 *
 *   Translator  the option `translator` names one or several; each writes a problem.
 *   Checker     the option `checker` names one or several; each decides the problems in its format, and every one has to agree.
 *   Check       runs in the stage it names, in addition to what is there.
 *   Extension   changes this list in any other way.
 */

/** What was found on the class path of the plugin. */
class Parts(val translators: List<Translator>, val checkers: List<Checker>, val checks: List<Check>, val extensions: List<Extension>) {
    companion object {
        fun on(loader: ClassLoader) = Parts(
            ServiceLoader.load(Translator::class.java, loader).toList(), ServiceLoader.load(Checker::class.java, loader).toList(),
            ServiceLoader.load(Check::class.java, loader).toList(), ServiceLoader.load(Extension::class.java, loader).toList(),
        )
    }
}

fun standardPipeline(settings: Settings, parts: Parts): Pipeline {
    val pipeline = if (settings.onlyUsers) users() else core(settings, parts)
    for (c in parts.checks.sortedBy { it.name }) {
        if (c.stage !in Stages.all) throw Misconfigured("the check '${c.name}' wants to run in a stage '${c.stage}'; the stages are: ${Stages.all.joinToString()}")
        pipeline.find(c.stage)?.steps?.add(c)
    }
    for (e in parts.extensions.sortedBy { it.javaClass.name }) e.extend(pipeline, settings)
    return pipeline
}

/** A module with a core: everything from the subset to the proofs, and then the changes to the compiled code. */
private fun core(settings: Settings, parts: Parts): Pipeline {
    val translators = settings.list("translator").ifEmpty { listOf("lean") }.distinct().map { chosen(it, "translator", parts.translators) { t -> t.name } }
    return Pipeline(
        Stage(Stages.SELECT, SelectCore()),
        Stage(Stages.SUBSET, listOf(StructureCheck()) + translators.map { Declarations(it) }),
        Stage(Stages.LOWER, ExpandLambdas()),
        Stage(Stages.TYPES, translators.map { Types(it) }),
        Stage(Stages.OWNERSHIP, listOfNotNull(OwnershipCheck(), BoundaryCheck().takeIf { settings.totalBoundary }, InitCycleCheck())),
        Stage(Stages.PLAN, PlanProofs()),
        Stage(Stages.TRANSLATE, translators.map { Translate(it) }),
        Stage(Stages.RESTORE, RestoreCode()),
        Stage(Stages.THREADS, listOfNotNull(CheckPortable(), CheckOutside().takeIf { settings.totalBoundary })),
        Stage(Stages.PROVE, if (settings.verify) proofs(settings, parts, translators) else listOf(Unproved())),
        Stage(Stages.REPORT, WriteReport()),
        Stage(Stages.CODE, EraseContracts(), CatchBrokenPromises(), ExportFacts()),
    )
}

/** A module that only uses a core of another module: nothing is proved, but its code must keep the objects of that core to one thread. */
private fun users() = Pipeline(
    Stage(Stages.THREADS, CheckPortable(), CheckOutside()),
    Stage(Stages.REPORT, NothingToVerify()),
)

private class NothingToVerify : Step {
    override val name = "report"
    override fun run(run: Run) { run.settings.report?.writeText("nothing to verify, one thread at a time uses the objects of the core\n") }
}

private fun <T> chosen(name: String, kind: String, all: List<T>, nameOf: (T) -> String): T {
    val found = all.filter { nameOf(it) == name }
    if (found.size > 1) throw Misconfigured("two ${kind}s are called '$name': ${found.joinToString { it!!::class.java.name }}")
    return found.firstOrNull() ?: throw Misconfigured("there is no $kind '$name'; on the class path of the plugin ${if (all.isEmpty()) "is none" else "are: " + all.map(nameOf).sorted().joinToString()}")
}

/**
 * One step for each checker and each problem that it can read. Every problem needs a checker, and every checker that was asked for a problem.
 * Without the option `checker`, a translator gets the checker of the same name, and otherwise the only one that reads its problems.
 */
private fun proofs(settings: Settings, parts: Parts, translators: List<Translator>): List<Step> {
    val asked = settings.list("checker").distinct().map { chosen(it, "checker", parts.checkers) { c -> c.name } }
    val pairs = translators.flatMap { t ->
        val fitting = asked.ifEmpty { parts.checkers.filter { it.format == t.format }.let { all -> all.filter { it.name == t.name }.ifEmpty { all } } }.filter { it.format == t.format }
        if (fitting.isEmpty()) throw Misconfigured("the translator '${t.name}' writes ${t.format} problems, and " + if (asked.isEmpty()) "there is no checker for them on the class path of the plugin" else "the checker '${asked.joinToString("', '") { it.name }}' does not read them")
        if (asked.isEmpty() && fitting.size > 1) throw Misconfigured("several checkers read the ${t.format} problems of the translator '${t.name}': ${fitting.joinToString { it.name }}; say which ones with the option 'checker'")
        fitting.map { it to t }
    }
    asked.firstOrNull { c -> pairs.none { it.first === c } }?.let { throw Misconfigured("the checker '${it.name}' reads ${it.format} problems, and no translator writes them") }
    // One pair works in the work directory itself; several get a directory each, so that none clears away the files of another one.
    return pairs.mapIndexed { i, (c, t) -> Prove(c, t.name, i, if (pairs.count { it.first === c } == 1) "${c.name} proof" else "${c.name} proof of ${t.name}", if (pairs.size == 1) null else "${c.name}-${t.name}") }
}
