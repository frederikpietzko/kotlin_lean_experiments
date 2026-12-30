package korrekt.frontend

import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrBlockBody
import org.jetbrains.kotlin.ir.expressions.IrLoop
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid


/** Functions whose contracts a proof may use: [called] ones as steps of the code, [mentioned] ones as facts, [computed] ones by their definition. */
class Known(val called: List<IrSimpleFunction>, val mentioned: List<IrSimpleFunction>, val computed: List<IrSimpleFunction>) {
    val all = (called + mentioned).distinct()
}

/** What follows from the code alone about the order of definitions, and about what each proof may use. Every translator can build on it. */
class Plan(private val core: Core) {
    /** The classes with `init` checks, by their constructors. A check is proved like a function: an object exists only if it holds. */
    val checks: List<IrFunction> = core.classes.filter { core.requirements(it).isNotEmpty() }.map { it.primaryConstructor!! }

    /** Functions, their `init` checks, and the class invariants that call functions, each after what it is made of. */
    fun definitionOrder(checks: List<IrFunction>): List<IrDeclaration> {
        val items: List<IrDeclaration> = checks + core.functions + core.late
        fun needs(d: IrDeclaration): Set<IrDeclaration> = when (d) {
            is IrClass -> core.invariantCalls(d).toSet() + core.lateParts(d)
            is IrSimpleFunction -> mentionedBeforeContracts(d).filter { it in core.functions && it != d }.toSet() + core.lateTypes(d)
            is IrFunction -> core.checkCalls(d.parentAsClass).toSet()
            else -> emptySet()
        }
        return topo(items, ::needs) { d -> fail(d, "mutual recursion (${(d as? IrFunction)?.name ?: (d as IrClass).name}) is not supported yet") }
    }

    /** Functions that occur in the contract of [f], also by way of class invariants. If it has no `ensures`, its code is its contract. */
    fun mentionedInClauses(f: IrFunction) = (if (hasEnsures(f)) f.calls().filter { it.specCall() != null }.flatMap { core.callsIn(it) } else core.callsIn(f)).map { it.symbol.owner }.filter { it in core.functions } +
        core.lateTypes(f).flatMap { core.invariantCalls(it) }
    fun hasEnsures(f: IrFunction) = f.calls().any { it.fq() == DSL + "ensures" }

    /** Which contracts the proof of each function may use: those of the functions it calls, and those of functions that occur in the contracts involved. */
    fun knownContracts(checks: List<IrFunction>): Map<IrFunction, Known> {
        val uses = core.functions.associateWith { f -> core.callsIn(f, code = true).map { it.symbol.owner }.filter { it in core.functions && it != f }.toMutableSet() }
        fun reaches(from: IrSimpleFunction, to: IrSimpleFunction, seen: MutableSet<IrSimpleFunction> = mutableSetOf()): Boolean =
            from == to || seen.add(from) && uses.getValue(from).any { reaches(it, to, seen) }
        fun closure(f: IrFunction, start: List<IrSimpleFunction>): Set<IrSimpleFunction> {
            val mentioned = LinkedHashSet<IrSimpleFunction>(); val todo = ArrayDeque(start)
            while (todo.isNotEmpty()) { val g = todo.removeFirst(); if (g != f && mentioned.add(g)) todo += mentionedInClauses(g) }
            return mentioned
        }
        val ofChecks = checks.associateWith { c -> core.checkCalls(c.parentAsClass).let { called -> closure(c, called).let { m -> known(called, m.filter { hasEnsures(it) || it in core.lambdas }, m) } } }
        return ofChecks + core.functions.associateWith { f ->
            val called = uses.getValue(f).toList()
            val mentioned = closure(f, mentionedInClauses(f) + called.flatMap { mentionedInClauses(it) })
            // Using the contract of a function that itself depends on f would be circular.
            val usable = mentioned.filter { (hasEnsures(it) || it in core.lambdas) && !reaches(it, f) }
            uses.getValue(f) += usable
            known(called, usable, mentioned)
        }
    }
    /** A function value is known by its contract only. */
    private fun known(called: List<IrSimpleFunction>, usable: List<IrSimpleFunction>, mentioned: Set<IrSimpleFunction>) = Known(called, usable, mentioned.filter { it !in core.lambdas })

    /** Code and loop invariants must see the functions they mention; requires and ensures come after all definitions. */
    private fun mentionedBeforeContracts(f: IrSimpleFunction): List<IrSimpleFunction> {
        val body = (f.body as IrBlockBody).statements
        val relevant = if (body.any { it.returnsInLoop(f) }) body else body.dropWhile { it.specCall() != null }
        return relevant.flatMap { core.callsIn(it) }.map { it.symbol.owner }
    }

    private fun IrElement.returnsInLoop(f: IrSimpleFunction): Boolean {
        var hit = false; var depth = if (this is IrLoop) 1 else 0
        acceptChildrenVoid(object : IrVisitorVoid() {
            override fun visitElement(element: IrElement) {
                if (element is IrReturn && depth > 0 && element.returnTargetSymbol == f.symbol) hit = true
                if (element is IrLoop) depth++
                element.acceptChildrenVoid(this)
                if (element is IrLoop) depth--
            }
        })
        return hit
    }
}

/** A core that has passed every check that needs no prover, with what a translator needs to know about it besides the code. */
class Program(val core: Core, val plan: Plan, val flows: Map<IrFunction, Flow>, val effects: Effects, val order: List<IrDeclaration>) {
    val checks: List<IrFunction> get() = plan.checks
    /** Which contracts the proof of each function may use. */
    val known: Map<IrFunction, Known> by lazy { plan.knownContracts(checks) }
}
