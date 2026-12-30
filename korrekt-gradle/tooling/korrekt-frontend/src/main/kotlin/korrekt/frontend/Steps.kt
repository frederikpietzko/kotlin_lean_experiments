package korrekt.frontend

import korrekt.pipeline.Run
import korrekt.pipeline.Step
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.path

/* The steps of the standard pipeline that prepare a core for every translator. Checks and translators are in modules of their own. */

/** Finds the files to verify: those of the configured packages, or all of them. A module without such files has nothing to prove. */
class SelectCore : Step {
    override val name = "core"
    override val needs = listOf(MODULE)
    override val provides = listOf(CORE)
    override fun run(run: Run) {
        val packages = run.settings.packages
        fun IrFile.isIn(p: String) = packageFqName.asString().let { it == p || it.startsWith("$p.") }
        val files = run[MODULE].files.filter { f -> packages.isEmpty() || packages.any { f.isIn(it) } }.sortedBy { it.path } // same order, same problem for every target
        for (p in packages) if (files.none { it.isIn(p) }) return run.error("package $p, configured for verification, has no source files in this compilation")
        if (files.isEmpty()) return run.stop()
        run[CORE] = Core(files)
    }
}

/** The core while its lambdas are expanded. [unused]: inline functions that nothing in the core uses, so nothing in them has been verified. */
class Lowered(val expander: Expander, val unused: List<IrSimpleFunction>)

/**
 * Lambdas that run in place become plain code, the other ones functions of their own: see [Expander]. This happens in a copy of the code,
 * which [RestoreCode] takes away again. If the build ends before that, the original comes back at its end.
 */
class ExpandLambdas : Step {
    override val name = "lambdas"
    override val needs = listOf(MODULE, CORE)
    override val provides = listOf(LOWERED)
    override fun run(run: Run) {
        val core = run[CORE]; val expander = Expander(core, run[MODULE].context)
        run.defer { expander.restore() }
        for (f in core.templates) run.guard(core, core.fileOf(f)) { core.checkModes(f) }
        for (f in core.functions.toList()) run.guard(core, f) { expander.expand(f) }
        for (c in core.classes) run.guard(core, core.fileOf(c)) { expander.expand(c) }
        if (run.failed) return
        val unused = core.templates.filter { it !in expander.expanded }
        for (f in unused) run.warn("inline function ${f.name} is never used in the core, so nothing in it has been verified")
        run[LOWERED] = Lowered(expander, unused)
    }
}

/** Finds the order in which definitions can be written, and puts together what translators get: the [Program]. */
class PlanProofs : Step {
    override val name = "plan"
    override val needs = listOf(CORE, FLOWS)
    override val provides = listOf(PROGRAM)
    override fun run(run: Run) {
        val core = run[CORE]; val plan = Plan(core); val flows = run[FLOWS]
        val order = run.guard(core, core.files[0]) { plan.definitionOrder(plan.checks) } ?: return
        run[PROGRAM] = Program(core, plan, flows, Effects(core, flows), order)
    }
}

/** Puts the code back as it was written. The checks of all code, and the compiler, go on with that. */
class RestoreCode : Step {
    override val name = "original code"
    override val needs = listOf(LOWERED)
    override fun run(run: Run) = run[LOWERED].expander.restore()
}

/** What the rest of the program has to know about the core of this module, or of other modules if this one has none. */
fun Run.facts() = Facts(find(CORE))
