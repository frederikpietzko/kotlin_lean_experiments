package korrekt.subset

import korrekt.frontend.*
import korrekt.pipeline.Run
import korrekt.pipeline.Step
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithVisibility
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.name
import org.jetbrains.kotlin.ir.expressions.IrBlockBody
import org.jetbrains.kotlin.ir.expressions.IrDeclarationReference
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.render
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid

/*
 * What a core may consist of, whatever it is translated to: the strict subset of Kotlin, as far as it can be seen in the declarations.
 * What is missing in the code of a function is found by whoever reads that code: the ownership check and the translators.
 */

/** Only classes, functions, constants and computed properties at the top level, and only classes that are plain data or own their state. */
class StructureCheck : Step {
    override val name = "structure"
    override val needs = listOf(CORE)
    override fun run(run: Run) {
        val core = run[CORE]
        for (f in core.files) for (d in f.declarations) if (d !is IrClass && d !is IrSimpleFunction && !core.isConstant(d) && !core.isComputed(d)) run.guard(core, f) {
            fail(d, if (d is IrProperty) "top-level property ${d.name} (state is not allowed; constants need 'const val')" else "top-level declaration ${d.render()}")
        }
        for (c in core.classes) run.guard(core, core.fileOf(c)) { core.checkClass(c) }
    }
}

/** An `init` check that leads back to its own class would be a definition by itself. */
class InitCycleCheck : Step {
    override val name = "init cycles"
    override val needs = listOf(CORE, LOWERED)
    override fun run(run: Run) {
        val core = run[CORE]
        for (c in core.late) for (f in core.invariantCalls(c)) if (c in core.lateTypes(f)) run.guard(core, core.fileOf(c)) {
            fail(core.requirements(c).firstOrNull { it.calls().any { x -> x.symbol.owner == f } } ?: c, "an init check cannot call ${f.name}, because ${f.name} itself works with ${c.name}; call functions that get properties as arguments")
        }
    }
}

/** With `boundary=total`: code outside of the core cannot break what is proved about it. */
class BoundaryCheck : Step {
    override val name = "boundary"
    override val needs = listOf(MODULE, CORE, LOWERED)
    override fun run(run: Run) { val core = run[CORE]; Boundary(core, run[MODULE].outside(core), run).check() }
}

private class Boundary(private val core: Core, private val others: List<IrFile>, private val run: Run) {
    private fun <T> guard(f: IrFile, body: () -> T): T? = run.guard(core, f, null, body)

    /** What unverified files of the same module use of the core: `internal` does not keep them out. */
    private val usedOutside: Map<IrDeclaration, IrFile> by lazy {
        val used = HashMap<IrDeclaration, IrFile>()
        for (f in others) f.acceptChildrenVoid(object : IrVisitorVoid() {
            override fun visitElement(element: IrElement) {
                if (element is IrDeclarationReference) (element.symbol.owner as? IrDeclaration)?.let { d ->
                    used.putIfAbsent(d, f)
                    if (d is IrProperty) listOfNotNull(d.getter, d.setter).forEach { used.putIfAbsent(it, f) }
                }
                element.acceptChildrenVoid(this)
            }
        })
        used
    }
    private fun exposed(d: IrDeclarationWithVisibility) = d.visibility.isPublicAPI && (d.parent as? IrClass)?.visibility?.isPublicAPI != false || d in usedOutside
    /** `public core function f`, or who else uses it. */
    private fun outside(d: IrDeclarationWithVisibility, what: String) = usedOutside[d]?.takeIf { !d.visibility.isPublicAPI }?.let { "$what, which ${it.name} outside of the core uses," } ?: "public $what"

    /** Whoever gets a function of type [t] can pass another function to it. */
    private fun asks(t: IrType): Boolean = t.isFunctionType() && t.arguments().let { a -> a.dropLast(1).any { it?.isFunctionType() == true } || a.last()?.let { asks(it) } == true }

    /** Callers outside the core are not verified: they may break a precondition, keep references to an object, and pass the same one twice. */
    fun check() {
        val why = "code outside of the core may keep other references to it"
        val trust = "the proofs rely on it: it has to return, and always with the same result for the same argument. Mark the parameter with '@Trusted' to accept that, or make it internal"
        val asking = "hands out a function that itself gets a function. There, code outside of the core could pass one that is not verified; make it internal"
        for (f in core.functions) if (f !in core.lambdas && exposed(f)) guard(core.fileOf(f)) {
            val it = outside(f, "core function ${f.name}")
            (f.body as? IrBlockBody)?.statements.orEmpty().takeWhile { s -> s.specCall() != null }.map { s -> s.specCall()!! }.firstOrNull { c -> c.fq() == DSL + "requires" }?.let { c ->
                fail(c, "$it has a precondition its unverified callers could break; make it internal, or return a sealed error instead")
            }
            f.parameters.firstOrNull { p -> p.type.isFunctionType() && !p.hasAnnotation(TRUSTED) }?.let { p -> fail(p, "$it gets a function that is not verified, and $trust") }
            if (asks(f.returnType) || f.parameters.any { p -> p.type.isFunctionType() && p.type.arguments().dropLast(1).any { a -> a != null && asks(a) } }) fail(f, "$it $asking")
            val lent = f.parameters.filter { p -> core.isMutable(p.type) }
            lent.firstOrNull { p -> core.mode(f, p) == Mode.TAKE }?.let { p -> fail(p, "$it takes over a mutable object, but $why; make the function internal") }
            for (p in lent) if (core.mode(f, p) == Mode.CHANGE) lent.firstOrNull { q -> q != p && core.mayOverlap(q.type, p.type) }?.let { q ->
                fail(q, "$it may change one of two objects that callers outside of the core could mix up or nest; make the function internal")
            }
        }
        for (f in core.templates) if (exposed(f)) guard(core.fileOf(f)) {
            fail(f, "${outside(f, "inline function ${f.name}")} would be copied into code that is not verified; make it internal")
        }
        for (c in core.classes) guard(core.fileOf(c)) {
            val copy = c.functions.firstOrNull { it.name.asString() == "copy" && it.origin == IrDeclarationOrigin.GENERATED_DATA_CLASS_MEMBER && exposed(it) }
            c.primaryConstructor?.let { con -> con.parameters.firstOrNull { p -> p.type.isFunctionType() && !p.hasAnnotation(TRUSTED) }?.let { p ->
                val who = if (exposed(con)) outside(con, "constructor of ${c.name}") else copy?.let { outside(it, "copy() of ${c.name}") }
                if (who != null) fail(p, "$who gets a function that is not verified, and $trust")
            } }
            for (p in core.properties(c)) p.getter?.takeIf { asks(it.returnType) && exposed(it) }?.let { fail(p, "${outside(it, "property ${c.name}.${p.name}")} $asking") }
            for (p in core.properties(c)) p.setter?.takeIf { p.backingField!!.type.isFunctionType() && exposed(it) }?.let { fail(p, "code outside of the core could assign a function that is not verified to '${p.name}'; add 'internal set' or 'private set'") }
        }
        for (c in core.classes) if (core.isMutable(c)) guard(core.fileOf(c)) {
            val con = c.primaryConstructor!!
            if (exposed(con)) con.parameters.firstOrNull { core.isMutable(it.type) }?.let { fail(it, "${outside(con, "constructor of ${c.name}")} takes over a mutable object, but $why; make the constructor internal") }
            c.functions.firstOrNull { it.name.asString() == "copy" && it.origin == IrDeclarationOrigin.GENERATED_DATA_CLASS_MEMBER && exposed(it) }?.let { copy ->
                core.fields(c).firstOrNull { (_, t) -> core.isMutable(t) }?.let { (f, _) -> fail(c, "${outside(copy, "copy() of ${c.name}")} could share the mutable object '$f' between two objects; use a class without 'data'") }
            }
            for (p in core.properties(c)) {
                p.getter?.takeIf { core.isMutable(it.returnType) && exposed(it) }?.let { fail(p, "${outside(it, "property ${c.name}.${p.name}")} hands out a mutable object that belongs to ${c.name}; make it internal or private") }
                p.setter?.takeIf { core.requirements(c).isNotEmpty() && exposed(it) }?.let { fail(p, "${c.name} has an init check, which code outside of the core could break by assigning '${p.name}'; add 'internal set' or 'private set'") }
            }
        }
    }
}
