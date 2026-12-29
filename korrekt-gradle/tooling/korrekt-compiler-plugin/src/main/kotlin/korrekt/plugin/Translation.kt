package korrekt.plugin

import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.path
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithVisibility
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.name
import org.jetbrains.kotlin.ir.expressions.IrBlockBody
import org.jetbrains.kotlin.ir.expressions.IrDeclarationReference
import org.jetbrains.kotlin.ir.expressions.IrLoop
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.fqNameWhenAvailable
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.render
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid

/** Functions whose contracts a proof may use: [called] ones as steps of the code, [mentioned] ones as facts, [computed] ones by their definition. */
class Known(val called: List<IrSimpleFunction>, val mentioned: List<IrSimpleFunction>, val computed: List<IrSimpleFunction>) {
    val all = (called + mentioned).distinct()
}

/** What Lean has to check: the generated definitions and one contract per function. */
class Claims(val core: Core, val definitions: String, val contracts: List<FunctionTranslator.Contract>)

/** Turns the verified files into Lean, or reports everything that is outside the strict subset. [others] are the unverified files of the same module. */
class Translation(private val files: List<IrFile>, private val others: List<IrFile>, private val options: Options, private val reporter: Reporter, private val markers: Markers, private val context: IrPluginContext) {
    private val core = Core(files)
    private var failed = false

    private fun <T> guard(f: IrFile, body: () -> T): T? = guard(f, null, body)
    private fun <T> guard(of: IrFunction, body: () -> T): T? = guard(core.fileOf(of), of, body)
    private fun <T> guard(f: IrFile, of: IrFunction?, body: () -> T): T? =
        try { body() } catch (u: Unsupported) {
            failed = true
            // An inline function is checked where it is used, and may be wrong only there.
            val from = core.origin[u.element]; val user = if (from == null || of == null) "" else " (as it is used by ${if (of is IrConstructor) of.parentAsClass.name else of.name})"
            reporter.error(from ?: f, u.element, "outside the strict core: ${u.message}$user"); null
        }

    fun run(): Claims? { val expander = Expander(core, context); try { return run(expander) } finally { expander.restore() } }

    private fun run(expander: Expander): Claims? {
        for (f in files) for (d in f.declarations) if (d !is IrClass && d !is IrSimpleFunction && !core.isConstant(d) && !core.isComputed(d)) guard(f) {
            fail(d, if (d is IrProperty) "top-level property ${d.name} (state is not allowed; constants need 'const val')" else "top-level declaration ${d.render()}")
        }
        for (c in core.classes) guard(core.fileOf(c)) { core.checkClass(c) }
        for (same in core.functions.groupBy { core.name(it) }.values) same.getOrNull(1)?.let { f -> guard(core.fileOf(f)) { fail(f, "a second function named ${f.name}; overloads are not supported yet") } }
        if (failed) return null
        for (f in core.templates) guard(core.fileOf(f)) { core.checkModes(f) }
        for (f in core.functions.toList()) guard(f) { expander.expand(f) }
        for (c in core.classes) guard(core.fileOf(c)) { expander.expand(c) }
        if (failed) return null
        val unused = core.templates.filter { it !in expander.expanded }
        for (f in unused) reporter.warn("inline function ${f.name} is never used in the core, so nothing in it has been verified")

        val types = guard(files[0]) { core.emitTypes() } ?: return null
        val checks = core.classes.filter { core.requirements(it).isNotEmpty() }.map { it.primaryConstructor!! }
        // Every constructor counts, not only those with checks: its initial values must not share a mutable object.
        val constructors = core.classes.mapNotNull { c -> c.primaryConstructor.takeIf { c.isMutableOrChecked() } }
        val flows = (constructors + core.functions).mapNotNull { f -> guard(f) { f to FlowChecker(core, core.fileOf(f), f, markers).run() } }.toMap()
        if (!failed) for (f in files) markers.unused(f).filter { m -> unused.none { core.fileOf(it) == f && m.start in it.startOffset..it.endOffset } }.forEach { m ->
            failed = true; reporter.error(f.path, f.fileEntry.getLineNumber(m.start) + 1, f.fileEntry.getColumnNumber(m.start) + 1, "outside the strict core: '@${m.name.shortName()}' has no meaning here; only arguments, parameters, functions and local variables are marked")
        }
        if (options.totalBoundary) checkBoundary()
        // An `init` check that leads back to its own class would be a definition by itself.
        for (c in core.late) for (f in core.invariantCalls(c)) if (c in core.lateTypes(f)) guard(core.fileOf(c)) {
            fail(core.requirements(c).firstOrNull { it.calls().any { x -> x.symbol.owner == f } } ?: c, "an init check cannot call ${f.name}, because ${f.name} itself works with ${c.name}; call functions that get properties as arguments")
        }
        if (failed) return null
        val order = guard(files[0]) { definitionOrder(checks) }
        if (failed || order == null) return null
        val effects = Effects(core, flows)
        val translators = (checks + core.functions).mapNotNull { f -> guard(f) { FunctionTranslator(core, core.fileOf(f), f, flows.getValue(f), effects) } }
        val definitions = translators.mapNotNull { t -> guard(t.fn) { t.fn to t.definition() } }.toMap()
        val known = knownContracts(checks)
        val contracts = translators.mapNotNull { t -> guard(t.fn) { t.fn to t.contract(known.getValue(t.fn)) } }.toMap()
        if (failed) return null

        val byContract = guard(files[0]) { topo(checks + core.functions, { f -> known.getValue(f).all.toSet() }) { fail(it, "mutual recursion (${it.name}) is not supported yet") } } ?: return null
        val inClauses = (core.functions.flatMap { mentionedInClauses(it) } + checks.flatMap { core.checkCalls(it.parentAsClass) }).toSet()
        val text = buildString {
            appendLine("/- Generated by korrekt. Do not edit. -/\nimport Korrekt.Rt\nset_option experimental.vcgen true\nset_option experimental.intrinsic true\nset_option linter.unusedVariables false\nopen Std.WP Lean.Order\n")
            appendLine(types)
            for (d in order) {
                if (d is IrClass) { appendLine(core.lateInvariant(d)); continue }
                val f = d as IrFunction
                appendLine(definitions.getValue(f))
                // Contracts may mention functions. One without `ensures` is transparent to the prover, any other one is known by its contract.
                if (f in inClauses && f !in core.lambdas && !hasEnsures(f) && f.calls().none { it.fq() == DSL + "invariant" }) appendLine("attribute [grind =] ${core.name(f)}\n")
            }
            for (f in byContract) appendLine(contracts.getValue(f).text)
        }
        return Claims(core, text, byContract.map { contracts.getValue(it) })
    }

    private fun IrClass.isMutableOrChecked() = core.isMutable(this) || core.requirements(this).isNotEmpty()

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
    private fun checkBoundary() {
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

    /** Functions, their `init` checks, and the class invariants that call functions, each after what it is made of. */
    private fun definitionOrder(checks: List<IrFunction>): List<IrDeclaration> {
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
    private fun mentionedInClauses(f: IrFunction) = (if (hasEnsures(f)) f.calls().filter { it.specCall() != null }.flatMap { core.callsIn(it) } else core.callsIn(f)).map { it.symbol.owner }.filter { it in core.functions } +
        core.lateTypes(f).flatMap { core.invariantCalls(it) }
    private fun hasEnsures(f: IrFunction) = f.calls().any { it.fq() == DSL + "ensures" }

    /** Which contracts the proof of each function may use: those of the functions it calls, and those of functions that occur in the contracts involved. */
    private fun knownContracts(checks: List<IrFunction>): Map<IrFunction, Known> {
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
