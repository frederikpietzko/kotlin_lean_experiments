package korrekt.threads

import korrekt.frontend.CORE
import korrekt.frontend.MODULE
import korrekt.frontend.error
import korrekt.frontend.facts
import korrekt.pipeline.Key
import korrekt.pipeline.Run
import korrekt.pipeline.Step
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrFile

/*
 * The part that concerns all code of a module: what goes to other threads, and what users of a core do with its mutable objects.
 * Both checks read the code as it was written, so they come after the lambdas of the core are back in place.
 */

private val REPORTED = Key<MutableSet<Pair<IrFile, Int>>>("places with a thread error")

/** One error for each place, from whichever check finds it first. */
private fun Run.wrong(): (IrFile, IrElement, String) -> Unit {
    val reported = getOrPut(REPORTED) { HashSet() }
    return { f, e, text -> if (reported.add(f to e.startOffset)) error(f, e, "not safe with several threads: $text") }
}

/** [PortableCheck] for all files of the module. */
class CheckPortable : Step {
    override val name = "portable"
    override val needs = listOf(MODULE)
    override fun run(run: Run) {
        val all = run[MODULE].files; val core = run.find(CORE)?.files.orEmpty()
        PortableCheck(run.facts(), all, core.toSet(), run.wrong()).run()
    }
}

/** [OutsideCheck] for the files that are not verified. */
class CheckOutside : Step {
    override val name = "outside"
    override val needs = listOf(MODULE)
    override fun run(run: Run) {
        val all = run[MODULE].files; val core = run.find(CORE)?.files.orEmpty()
        OutsideCheck(run.facts(), all - core.toSet(), all.toSet(), run.wrong()).run()
    }
}
