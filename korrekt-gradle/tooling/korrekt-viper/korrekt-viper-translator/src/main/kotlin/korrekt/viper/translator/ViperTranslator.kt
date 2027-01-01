package korrekt.viper.translator

import korrekt.frontend.Core
import korrekt.frontend.Flow
import korrekt.frontend.Program
import korrekt.frontend.Translation
import korrekt.frontend.Translator
import korrekt.frontend.Unsupported
import korrekt.frontend.fail
import korrekt.frontend.guard
import korrekt.frontend.topo
import korrekt.pipeline.Problem
import korrekt.pipeline.Run
import korrekt.viper.ViperPrelude
import korrekt.viper.ViperProblem
import korrekt.viper.ViperSource
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.path
import org.jetbrains.kotlin.ir.util.primaryConstructor

/** Translates a core to Viper: a model of its types and functions as values, and for each function a method whose checks are the claims. */
class ViperTranslator : Translator {
    override val name = "viper"
    override val format = ViperProblem.FORMAT
    override fun translation(core: Core): Translation = ViperTranslation(core)
}

private class ViperTranslation(private val core: Core) : Translation {
    private val model = ViperModel(core).also { m ->
        // Set before the types are written: what an `init` condition says is a clause, and what a clause cannot say is reported with the types.
        m.initConditions = InitConditions { c, properties, names -> FunctionTranslator(m, core.fileOf(c), c.primaryConstructor!!, Flow(), null, names).ownInvariant(properties) }
    }
    private var types: String? = null

    /** Two functions with one name in Lean. Viper could tell them apart, but both translators have to reject the same programs. */
    override fun declarations(run: Run) {
        libraryNamesAreReal(core, run)
        classesStandAlone(core, run)
        compilerErrorsStand(core, run)
        sealedStaysClosed(core, run)
        insideOfFunctionsIsCode(core, run)
        valuesComeFromConstructors(core, run)
        nullStaysOutside(core, run)
        everyPropertyHasItsObject(core, run)
        onlyProofsAreBelieved(core, run)
        clausesAreKorrekts(core, run)
        for (same in core.functions.groupBy { model.key(it) }.values) same.getOrNull(1)?.let { f ->
            run.guard(core, core.fileOf(f)) { fail(f, "a second function named ${f.name}; overloads are not supported yet") }
        }
    }

    override fun types(run: Run) { types = run.guard(core, core.files[0]) { model.emitTypes() } }

    /**
     * The model for a problem, as blocks of text: the types, and behind them the invariants that are written late. What cannot be written
     * is reported, and the run has failed then. Two kinds of errors are found only here, because the Lean translator has no message for
     * them: for some classes it writes a problem that is wrong or that Lean refuses (see [ViperModel.checkSupported]), and it ends the
     * build with an exception for what it cannot translate in an invariant that is written late, because it does that without a guard.
     * Here such an error is reported at the class that it is about, in the file of that class. No problem is written without the
     * check of every class: the text of the types alone does not say what is wrong with one that is not supported.
     */
    private fun domains(program: Program, run: Run): List<String> {
        val types = types ?: run.guard(core, core.files[0]) { model.emitTypes() }
        core.classes.forEach { c -> run.guard(core, core.fileOf(c)) { model.checkSupported(c) } }
        val late = program.order.filterIsInstance<IrClass>().map { top -> model.lateInvariant(top) { c, write -> run.guard(core, core.fileOf(c)) { write() } } }
        return listOfNotNull(types) + late
    }

    /**
     * One Viper file: the prelude, the types with their invariants, every core function as Viper functions, the facts about functions
     * behind their switches, one method for each proof in the order of the report, for every kind of value a net, and the check that
     * must fail. A net is a method whose claim must fail as well (see [ViperModel.nets]); the checker reports one that does not, in
     * place of everything else.
     *
     * The steps and their errors are those of the Lean translator, in its order: one translator for each function and each `init`
     * check, the code of all of them, their contracts, and then the order of the proofs, which fails for contracts that need each
     * other. One thing is done earlier than there: the contracts are translated before the code, because the code of a call is
     * written from the contract of the called function. What fails in a contract is kept and reported in its place behind the code.
     */
    override fun problem(program: Program, run: Run): Problem? {
        val domains = domains(program, run)
        val nets = if (run.failed) emptyList() else model.nets { c, write -> run.guard(core, core.fileOf(c)) { write() } }
        if (run.failed) return null
        val options = Options.of(run) ?: return null
        val checks = program.checks; val known = program.known
        val contracts = LinkedHashMap<IrFunction, Contract>()
        val translators = (checks + core.functions).mapNotNull { f -> run.guard(core, f) { FunctionTranslator(model, core.fileOf(f), f, program.flows.getValue(f), program.effects) { contracts[it] } } }
        val late = LinkedHashMap<IrFunction, Unsupported>()
        for (t in translators) try { contracts[t.fn] = t.contract() } catch (u: Unsupported) { late[t.fn] = u }
        val codes = translators.mapNotNull { t -> run.guard(core, t.fn) { t.fn to t.definition() } }.toMap()
        for (t in translators) late[t.fn]?.let { u -> run.guard(core, t.fn) { throw u } }
        if (run.failed) return null
        check(translators.none { it.incomplete }) { "a call was written without the contract of the called function, and nothing reported why" }

        // The proofs in an order in which each one comes behind those whose contracts it uses. Without such an order two contracts would prove each other.
        val byContract = run.guard(core, core.files[0]) { topo(checks + core.functions, { f -> known.getValue(f).all.toSet() }) { fail(it, "mutual recursion (${it.name}) is not supported yet") } } ?: return null
        val proofs = Proofs(model, program, translators.associateBy { it.fn }, contracts, codes, options)
        // A name that two things ask for is a mistake of the translator, and is reported at the function that asked second.
        val written = byContract.mapNotNull { f -> run.guard(core, f) { proofs.proof(f) } }
        val parts = core.functions.mapNotNull { f -> run.guard(core, f) { proofs.parts(f) } }
        val facts = run.guard(core, core.files[0]) { proofs.facts() }
        if (run.failed || facts == null) return null
        return assemble(listOf(TYPES) + domains + listOf(FUNCTIONS) + parts, facts, written, core.files.map { ViperSource(it.path, core.label(it)) }, GENERATED + ViperPrelude.source, nets)
    }

    private companion object {
        const val GENERATED = "// Generated by korrekt. Do not edit.\n"
        const val TYPES = "// ---- The types of the core. A value is what it is made of: objects are values, and an assignment to a property makes a new one."
        const val FUNCTIONS = "// ---- The functions of the core: whether a call returns, and what it returns. What is known about them are the facts below."
    }
}
