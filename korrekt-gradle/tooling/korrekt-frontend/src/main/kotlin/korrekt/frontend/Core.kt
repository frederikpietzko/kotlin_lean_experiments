package korrekt.frontend

import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.expressions.*
import org.jetbrains.kotlin.ir.symbols.IrValueSymbol
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.ir.util.*
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import org.jetbrains.kotlin.ir.visitors.acceptVoid
import java.util.IdentityHashMap

/** Anything outside the strict subset. Never approximated: it fails the build at [element]. */
class Unsupported(val element: IrElement?, message: String) : Exception(message)

fun fail(e: IrElement?, m: String): Nothing = throw Unsupported(e, m)

const val DSL = "korrekt."
const val OLD = DSL + "old"
const val NOT_NULL = "kotlin.internal.ir.CHECK_NOT_NULL"
const val EQUALS = "kotlin.internal.ir.EQEQ"
val clauseNames = setOf("requires", "ensures", "invariant", "decreases").map { DSL + it }
fun IrCall.fq(): String = symbol.owner.let { if (it.origin == IrDeclarationOrigin.LOCAL_FUNCTION) it.name.asString() else it.fqNameWhenAvailable?.asString() ?: it.name.asString() }
fun IrStatement.specCall(): IrCall? = (this as? IrCall)?.takeIf { it.fq() in clauseNames }
fun IrCall.lambda(): IrSimpleFunction = (arguments[0] as? IrFunctionExpression)?.function ?: fail(this, "contract clause must be a lambda literal")
/** The single expression of a clause lambda. */
fun IrSimpleFunction.single(): IrExpression =
    ((body as? IrBlockBody)?.statements?.singleOrNull() as? IrReturn)?.value ?: fail(this, "contract clause must be a single expression")

fun IrExpression.isTrue() = this is IrConst && value == true
fun IrExpression.isNull() = this is IrConst && kind == IrConstKind.Null
fun IrType.nonNull(): IrType = makeNotNull()

/**
 * The verified declarations of one compilation, and what follows from the code alone about them: which classes are plain data, what a function
 * mentions, which types are compared how. It says nothing about any prover. What a translator adds, such as names, is the translator's own.
 */
class Core(val files: List<IrFile>) {
    val classes: List<IrClass> = files.flatMap { it.declarations.filterIsInstance<IrClass>() }
    /** Functions at top level or in a core class, and properties that are only a getter. */
    private val allFunctions: List<IrSimpleFunction> = files.flatMap { f -> f.declarations.flatMap { if (it is IrClass) it.declarations.toList() else listOf(it) } }.mapNotNull { d ->
        when {
            d is IrSimpleFunction && d.origin == IrDeclarationOrigin.DEFINED && !d.isFakeOverride -> d
            d is IrProperty && isComputed(d) -> d.getter
            else -> null
        }
    }
    private val named = allFunctions.filter { !it.isTemplate() }
    /** Function values. A call of such a function creates the value: its arguments are what the lambda uses from around it. */
    val lambdas = LinkedHashMap<IrFunction, Lifted>()
    /** Code that runs in parallel to the other half. */
    val halves = IdentityHashMap<IrElement, Pair<Halves, Int>>()
    val functions: List<IrSimpleFunction> get() = all
    private var all = named
    fun addLambda(f: IrSimpleFunction, l: Lifted) { lambdas[f] = l; all = all + f }
    /** Inline functions with lambdas. A prover gets no function for them: they are part of the code that uses them. */
    val templates = allFunctions.filter { it.isTemplate() }.toSet()

    /** The file of code that comes from somewhere else, for example from an inline function. */
    val origin = IdentityHashMap<IrElement, IrFile>()
    /** Variables that stand for a parameter of an inline function. */
    val passed = IdentityHashMap<IrVariable, Passed>()

    fun isComputed(d: IrDeclaration) = d is IrProperty && d.origin == IrDeclarationOrigin.DEFINED && !d.isFakeOverride && !d.isVar && !d.isDelegated && d.backingField == null && d.getter?.body != null
    fun fileOf(d: IrDeclaration): IrFile = d.file

    /** `const val` with a supported type: the compiler has already replaced every use by the value. */
    fun isConstant(d: IrDeclaration) = d is IrProperty && d.isConst && d.backingField?.type?.let { it.isInt() || it.isLong() || it.isBoolean() || it.isString() } == true

    /** The name of a file in labels and messages: short unless two files share it. */
    fun label(file: IrFile): String =
        if (files.count { it.name == file.name } == 1) file.name else file.packageFqName.asString().replace('.', '/') + "/" + file.name

    fun loc(e: IrElement, file: IrFile, what: String): String {
        val from = origin[e] ?: file; val f = from.fileEntry
        return "${label(from)}:${f.getLineNumber(e.startOffset) + 1}:${f.getColumnNumber(e.startOffset) + 1} $what"
    }

    /** The sealed parent whose constructor [c] is, or null for a stand-alone type. */
    fun root(c: IrClass): IrClass? = c.superTypes.mapNotNull { it.classOrNull?.owner }.firstOrNull { it.modality == Modality.SEALED && it in classes }
    /** For data the constructor parameters. A plain class may have more properties than that, and parameters that are none. */
    fun fields(c: IrClass): List<Pair<String, IrType>> = if (isPlain(c)) properties(c).map { it.name.asString() to it.backingField!!.type }
        else c.primaryConstructor?.parameters?.map { it.name.asString() to it.type } ?: emptyList()

    // ---------------------------------------------------------------- mutable objects

    /** All properties that store something, in the order in which they are initialised. */
    fun properties(c: IrClass): List<IrProperty> = c.declarations.filterIsInstance<IrProperty>().filter { it.backingField != null && !it.isFakeOverride }
    /** A class without `data`: its objects differ even if their contents are the same. */
    fun isPlain(c: IrClass) = c.kind == ClassKind.CLASS && !c.isData && !c.isValue && c.modality == Modality.FINAL
    /** Classes whose objects can change, because of a `var` or because they contain such objects. */
    private val mutableClasses: Set<IrClass> by lazy {
        val found = classes.filter { c -> properties(c).any { it.isVar } }.toMutableSet()
        do { val more = classes.filter { c -> c !in found && properties(c).any { it.backingField!!.type.nonNull().classOrNull?.owner in found } }; found += more } while (more.isNotEmpty())
        found
    }
    /** Parameter types and result type. */
    fun functionParts(t: IrType, at: IrElement?): List<IrType> {
        if (t.isSuspendFunction()) fail(at, "suspend functions are outside the core subset")
        val ts = (t as IrSimpleType).arguments.map { it.typeOrNull ?: fail(at, "function type ${t.render()}") }
        if (ts.size > 4) fail(at, "function values with more than three parameters are not supported yet")
        ts.firstOrNull { isMutable(it) }?.let { fail(at, "a function value can only get and return immutable values, and ${it.render()} is mutable; make the function that gets it 'inline'") }
        return ts
    }
    /** The classes that values of type [t] are made of, also as arguments and results of functions. */
    fun mentions(t: IrType): List<IrClass> = if (t.isFunctionType()) (t as IrSimpleType).arguments.mapNotNull { it.typeOrNull }.flatMap { mentions(it) } else listOfNotNull(t.nonNull().classOrNull?.owner?.takeIf { it in classes })
    /** Is there a function in a value of type [t]? Then nothing can compare it, print it, or invent one for a test. */
    fun hasFunctions(t: IrType, seen: Set<IrClass> = emptySet()): Boolean = t.isFunctionType() ||
        t.nonNull().classOrNull?.owner?.let { c -> c in classes && c !in seen && members(root(c) ?: c).any { m -> fields(m).any { hasFunctions(it.second, seen + c) } } } == true

    fun isMutable(c: IrClass) = c in mutableClasses
    fun isMutable(t: IrType) = t.nonNull().classOrNull?.owner?.let { it in mutableClasses } == true
    /** Can an object of one type be, or be a part of, an object of the other one? */
    fun mayOverlap(a: IrType, b: IrType): Boolean {
        fun parts(t: IrType): Set<IrClass> { val all = LinkedHashSet<IrClass>(); val todo = ArrayDeque(listOf(t.nonNull().classOrNull!!.owner))
            while (todo.isNotEmpty()) { val c = todo.removeFirst(); if (isMutable(c) && all.add(c)) todo += fields(c).mapNotNull { it.second.nonNull().classOrNull?.owner } }; return all }
        return a.nonNull().classOrNull!!.owner in parts(b) || b.nonNull().classOrNull!!.owner in parts(a)
    }
    /** Is `==` a comparison of contents, down to the last property? */
    fun isComparable(t: IrType): Boolean = !hasFunctions(t) && !isMutable(t) || !hasFunctions(t) && t.nonNull().classOrNull!!.owner.let { c -> !isPlain(c) && fields(c).all { isComparable(it.second) } }
    /** Does a class that is no sealed hierarchy contain itself, as in `class Node(var next: Node?)`? */
    fun isNested(c: IrClass) = c.modality != Modality.SEALED && root(c) == null && fields(c).any { it.second.nonNull().classOrNull?.owner == c }

    // ---------------------------------------------------------------- types

    fun checkClass(c: IrClass) {
        if (c.typeParameters.isNotEmpty()) fail(c, "generic class ${c.name} is not supported yet")
        val extra = c.declarations.filter { it.origin == IrDeclarationOrigin.DEFINED || it is IrAnonymousInitializer }.firstOrNull { d ->
            when (d) {
                is IrConstructor -> !d.isPrimary
                is IrProperty -> !isComputed(d) && (d.isDelegated || (!d.isFakeOverride && d.backingField == null) || (!d.isFakeOverride && fields(c).none { it.first == d.name.asString() } && c.kind != ClassKind.ENUM_CLASS))
                is IrSimpleFunction -> d.modality != Modality.FINAL && !d.isFakeOverride
                is IrAnonymousInitializer -> { requirements(c); false }
                is IrClass -> true
                else -> false
            }
        }
        if (extra is IrSimpleFunction) fail(extra, "${c.name}.${extra.name} can be overridden; core classes may only have final functions, so use an extension function")
        if (extra != null) fail(extra, "core class ${c.name} may only have ${if (isMutable(c)) "properties" else "primary-constructor properties"}, final functions and computed properties")
        for (p in properties(c)) {
            if (p.isVar && !(isPlain(c) || c.isData && root(c) == null)) fail(p, "'var ${p.name}' is only possible in final classes that are not part of a sealed hierarchy")
            if (isMutable(p.backingField!!.type) && !isMutable(c)) fail(p, "internal error: ${c.name} contains a mutable object")
            if (root(c) != null && isMutable(p.backingField!!.type)) fail(p, "a sealed hierarchy can only contain immutable data, and ${p.backingField!!.type.render()} is mutable")
            if (c.isValue && isMutable(p.backingField!!.type)) fail(p, "a value class can only contain immutable data, and ${p.backingField!!.type.render()} is mutable")
            if (p.isLateinit) fail(p, "lateinit properties are not supported")
            listOfNotNull(p.getter, p.setter).firstOrNull { it.origin != IrDeclarationOrigin.DEFAULT_PROPERTY_ACCESSOR }?.let { fail(it, "a property with a value of its own cannot have a custom getter or setter") }
            if (p.backingField!!.initializer == null) fail(p, "property ${p.name} has no initial value")
        }
        when {
            c.kind == ClassKind.ENUM_CLASS -> if (fields(c).isNotEmpty() || c.declarations.any { it is IrEnumEntry && it.correspondingClass != null }) fail(c, "enum ${c.name} may only have plain entries")
            c.modality == Modality.SEALED -> {}
            root(c) != null && (c.isData || c.kind == ClassKind.OBJECT) -> {}
            (c.isData || c.isValue) && c.modality == Modality.FINAL -> {}
            isPlain(c) && isMutable(c) -> {}
            else -> fail(c, "${c.name}: core types are data classes, value classes, enums, sealed hierarchies of data classes and data objects, or final classes with a 'var'")
        }
        // Every value must have passed its init block, so nothing else may create or replace fields.
        for ((f, t) in fields(c)) if (t.isFunctionType()) { functionParts(t.nonNull(), c); mentions(t).firstOrNull { (root(it) ?: it) == (root(c) ?: c) }?.let { fail(c, "${c.name}.$f is a function about ${it.name} itself, which is not supported") } }
        if (c.superTypes.any { !it.isAny() && it.classOrNull?.owner != root(c) && !(c.kind == ClassKind.ENUM_CLASS) }) fail(c, "${c.name} extends a non-core type")
    }

    // ---------------------------------------------------------------- invariants: init { require(...) }

    /** The conditions that `init` blocks demand. They stay in the compiled code, which is what protects the core from unverified callers. */
    fun requirements(c: IrClass): List<IrExpression> = c.declarations.filterIsInstance<IrAnonymousInitializer>().flatMap { it.body.statements }.map { st ->
        val call = (if (st is IrTypeOperatorCall && st.operator == IrTypeOperator.IMPLICIT_COERCION_TO_UNIT) st.argument else st) as? IrCall
        if (call?.fq() != "kotlin.require") fail(st, "an init block of a core class may only contain require(...)")
        call.arguments[0]!!
    }
    /** Calls in [e] and in the initial values of the objects it creates, as in `class A { val x = compute(3) }`. In a translation, whoever creates an object computes them. */
    fun callsIn(e: IrElement, code: Boolean = false, seen: Set<IrClass> = emptySet()): List<IrCall> {
        val out = mutableListOf<IrCall>()
        e.acceptVoid(object : IrVisitorVoid() {
            override fun visitElement(element: IrElement) {
                if (element is IrCall) { if (code && element.specCall() != null) return; out += element }
                if (element is IrConstructorCall) element.symbol.owner.parentAsClass.let { c -> if (c in classes && c !in seen) for (p in properties(c)) p.backingField?.initializer?.let { out += callsIn(it, code, seen + c) } }
                element.acceptChildrenVoid(this)
            }
        })
        return out
    }
    /** Functions that the `init` checks of [c] call. */
    fun checkCalls(c: IrClass): List<IrSimpleFunction> = requirements(c).flatMap { callsIn(it) }.map { it.symbol.owner }.filter { it in functions }.distinct()
    /** A sealed hierarchy is its cases, any other type is itself. */
    fun members(top: IrClass) = if (top.modality == Modality.SEALED) top.sealedSubclasses.map { it.owner } else listOf(top)
    private fun parts(top: IrClass) = members(top).flatMap { fields(it) }.flatMap { mentions(it.second) }.map { root(it) ?: it }.toSet() - top
    /** Types whose class invariant, or that of a part, calls functions. A translator can only define it after these functions. */
    val late: Set<IrClass> by lazy {
        val tops = classes.filter { root(it) == null }
        val found = tops.filter { t -> members(t).any { checkCalls(it).isNotEmpty() } }.toMutableSet()
        do { val more = tops.filter { t -> t !in found && parts(t).any { it in found } }; found += more } while (more.isNotEmpty())
        found
    }
    /** What the invariant of a late type is made of: functions, and other late types. */
    fun invariantCalls(top: IrClass): List<IrSimpleFunction> = members(top).flatMap { checkCalls(it) }
    fun lateParts(top: IrClass): Set<IrClass> = parts(top).filter { it in late }.toSet()
    /** The late types whose values occur in [f], including those inside of other values. */
    fun lateTypes(f: IrFunction): Set<IrClass> {
        if (late.isEmpty()) return emptySet()
        val found = LinkedHashSet<IrClass>()
        fun add(t: IrType?) { for (c in mentions(t ?: return)) { val top = root(c) ?: c; if (top in late && found.add(top)) parts(top).forEach { add(it.defaultType) } } }
        add(f.returnType); f.parameters.forEach { add(it.type) }
        f.acceptVoid(object : IrVisitorVoid() { override fun visitElement(element: IrElement) {
            when (element) { is IrExpression -> add(element.type); is IrVariable -> add(element.type); else -> {} }
            element.acceptChildrenVoid(this)
        } })
        return found
    }
}

fun <T> topo(items: List<T>, deps: (T) -> Set<T>, cycle: (T) -> Nothing): List<T> {
    val done = LinkedHashSet<T>(); val active = HashSet<T>()
    fun visit(t: T) { if (t in done) return; if (!active.add(t)) cycle(t); deps(t).forEach { visit(it) }; active.remove(t); done.add(t) }
    items.forEach { visit(it) }
    return done.toList()
}

fun IrElement.calls(): List<IrCall> {
    val out = mutableListOf<IrCall>()
    acceptVoid(object : IrVisitorVoid() {
        override fun visitElement(element: IrElement) { if (element is IrCall) out += element; element.acceptChildrenVoid(this) }
    })
    return out
}