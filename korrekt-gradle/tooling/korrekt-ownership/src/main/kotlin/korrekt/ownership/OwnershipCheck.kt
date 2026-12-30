package korrekt.ownership

import korrekt.frontend.CORE
import korrekt.frontend.FLOWS
import korrekt.frontend.LOWERED
import korrekt.frontend.MODULE
import korrekt.frontend.guard
import korrekt.pipeline.Run
import korrekt.pipeline.Step
import org.jetbrains.kotlin.ir.declarations.path
import org.jetbrains.kotlin.ir.util.primaryConstructor

/**
 * Checks every function and constructor of the core with the [FlowChecker]. What it leaves for the translators is, for each of them, which
 * place every name stands for. A marker in the source that no function had a use for is an error as well.
 */
class OwnershipCheck : Step {
    override val name = "ownership"
    override val needs = listOf(MODULE, CORE, LOWERED)
    override val provides = listOf(FLOWS)
    override fun run(run: Run) {
        val core = run[CORE]; val markers = run[MODULE].markers; val unused = run[LOWERED].unused
        // Every constructor counts, not only those with checks: its initial values must not share a mutable object.
        val constructors = core.classes.mapNotNull { c -> c.primaryConstructor.takeIf { core.isMutable(c) || core.requirements(c).isNotEmpty() } }
        val flows = (constructors + core.functions).mapNotNull { f -> run.guard(core, f) { f to FlowChecker(core, core.fileOf(f), f, markers).run() } }.toMap()
        if (!run.failed) for (f in core.files) markers.unused(f).filter { m -> unused.none { core.fileOf(it) == f && m.start in it.startOffset..it.endOffset } }.forEach { m ->
            run.error(f.path, f.fileEntry.getLineNumber(m.start) + 1, f.fileEntry.getColumnNumber(m.start) + 1, "outside the strict core: '@${m.name.shortName()}' has no meaning here; only arguments, parameters, functions and local variables are marked")
        }
        run[FLOWS] = flows
    }
}
