package korrekt.plugin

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

private val leanKeywords = setOf("from", "to", "end", "at", "in", "by", "have", "show", "fun", "let", "do", "then", "else", "if", "match", "with", "where",
    "def", "theorem", "open", "namespace", "section", "import", "example", "instance", "class", "structure", "inductive", "mut", "return", "for", "while",
    "repeat", "break", "continue", "try", "catch", "finally", "throw", "Type", "Prop", "Sort", "nomatch", "deriving", "extends", "variable", "axiom",
    "requires", "ensures", "invariant", "decreasing", "given", "throws", "assert", "until", "using", "local", "scoped", "private", "public", "meta", "rec")

fun lid(name: String): String {
    val clean = name.replace(Regex("[^A-Za-z0-9_]"), "_").let { if (it.startsWith("_")) "x$it" else it }
    return if (clean in leanKeywords) "«$clean»" else clean
}

/** Every bare identifier the generator itself emits. A Kotlin local with such a name is renamed, otherwise it would capture ours. */
private val reserved = setOf("none", "some", "pure", "decide", "sizeOf", "max", "min", "true", "false", "result", "done", "ih", "p", "h", "r", "measure",
    "Kt", "Std", "Lean", "String", "Int", "Int32", "Int64", "Bool", "Option", "Unit", "True", "False", "Nat", "List", "rfl", "id", "Not", "And", "Or", "ite", "bind", "sorry")
/** Global names: Lean looks names up in the namespace of the declaration being defined first, so `bank.core.max` would capture `max`. */
fun gid(n: String): String = lid(n).let { if (it in reserved) "${it}_kt" else it }
fun isReserved(n: String, core: Core) = n in reserved || Regex("[cka]\\d+").matches(n) || core.files.any { lid(it.packageFqName.asString().substringBefore('.')) == n }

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

/** The core declarations of one compilation and the naming scheme shared by code and clauses. */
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
    /** Inline functions with lambdas. They are no functions of their own in Lean, but part of the code that uses them. */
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
    fun name(f: IrFunction): String {
        if (f is IrConstructor) return conName(f.parentAsClass) + ".valid'"
        lambdas[f]?.let { l -> return "${name(l.owner)}.lambda${lambdas.entries.filter { it.value.owner == l.owner }.indexOfFirst { it.key == f } + 1}" }
        val simple = (f as IrSimpleFunction).correspondingPropertySymbol?.owner?.name ?: f.name
        return f.kotlinFqName.parent().asString().removeSuffix(".${simple.asString()}").split(".").joinToString(".") { gid(it) } + "." + gid(simple.asString())
    }
    /** What a call of [f] calls in Lean. */
    fun callName(f: IrFunction) = if (f in lambdas) "${name(f)}.fn" else name(f)
    fun name(c: IrClass): String = c.kotlinFqName.asString().split(".").joinToString(".") { gid(it) }

    /** The sealed parent whose constructor [c] is, or null for a stand-alone type. */
    fun root(c: IrClass): IrClass? = c.superTypes.mapNotNull { it.classOrNull?.owner }.firstOrNull { it.modality == Modality.SEALED && it in classes }
    /** `pkg.Placed` for a stand-alone type, `pkg.Order.Placed` for a member of a sealed hierarchy. */
    fun conName(c: IrClass): String = root(c)?.let { "${name(it)}.${lid(c.name.asString())}" } ?: name(c)
    fun con(c: IrClass): String = if (root(c) == null) name(c) + ".mk" else conName(c)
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
    /** The field with the new state of [p] in what a function returns. The prime keeps it apart from `result` and from other parameters. */
    fun outName(p: IrValueParameter) = when { p.kind != IrParameterKind.Regular -> "self'"; p.name.asString() == "result" -> "result'"; else -> lid(p.name.asString()) }
    /** Does a class that is no sealed hierarchy contain itself, as in `class Node(var next: Node?)`? */
    fun isNested(c: IrClass) = c.modality != Modality.SEALED && root(c) == null && fields(c).any { it.second.nonNull().classOrNull?.owner == c }

    fun type(t: IrType, at: IrElement): String = when {
        t.isNullable() && !t.isNullableNothing() -> "(Option ${type(t.nonNull(), at)})"
        t.isInt() -> "Int32"
        t.isLong() -> "Int64"
        t.isBoolean() -> "Bool"
        t.isUnit() -> "Unit"
        t.isFunctionType() -> functionParts(t, at).let { ts -> "(" + ts.dropLast(1).joinToString("") { "${type(it, at)} → " } + "Kt.K ${type(ts.last(), at)})" }
        t.isString() -> "String" // opaque: only equality and literals, so that no property of Lean's strings can leak in
        else -> {
            val c = t.classOrNull?.owner ?: fail(at, "type ${t.render()} is outside the core subset")
            if (c !in classes) fail(at, "type ${t.render()} is not a core type (core data consists of core classes, Int, Long, Boolean and String)")
            if (c.typeParameters.isNotEmpty()) fail(at, "generic type ${t.render()} is not supported yet")
            name(root(c) ?: c)
        }
    }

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
    /** Calls in [e] and in the initial values of the objects it creates, as in `class A { val x = compute(3) }`. In Lean, whoever creates an object computes them. */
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
    private fun members(top: IrClass) = if (top.modality == Modality.SEALED) top.sealedSubclasses.map { it.owner } else listOf(top)
    private fun parts(top: IrClass) = members(top).flatMap { fields(it) }.flatMap { mentions(it.second) }.map { root(it) ?: it }.toSet() - top
    /** Types whose class invariant, or that of a part, calls functions. In Lean it can only be defined after these functions. */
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
    private val invariantTypes: Set<IrClass> by lazy {
        val found = classes.filter { c -> requirements(c).isNotEmpty() || fields(c).any { (_, t) -> caseOf(t) != null || t.isFunctionType() } }.map { root(it) ?: it }.toMutableSet()
        do {
            val more = classes.filter { c -> (root(c) ?: c) !in found && fields(c).any { (_, t) -> t.nonNull().classOrNull?.owner?.let { (root(it) ?: it) in found } == true } }.map { root(it) ?: it }
            found += more
        } while (more.isNotEmpty())
        found
    }
    /** The case that a type such as `Placed` stands for. In Lean its values have the type of the whole hierarchy. */
    private fun caseOf(t: IrType): IrClass? = t.nonNull().classOrNull?.owner?.takeIf { root(it) != null }

    /** The Lean predicate that every existing value of [t] satisfies, or null if there is nothing to say. */
    fun invariant(t: IrType): String? {
        if (t.isFunctionType()) {
            val ts = functionParts(t, null).map { invariant(it) ?: "(fun (_ : ${type(it, files[0])}) => True)" }
            return "(Kt.Fn${ts.size - 1} ${ts.dropLast(1).joinToString("") { "$it " }}${if (ts.size == 1) ts[0] else "(fun ${"_ ".repeat(ts.size - 1)}=> ${ts.last()})"})".let { if (t.isNullable()) "(Kt.OptInv $it)" else it }
        }
        caseOf(t)?.let { c -> return "${conName(c)}.Val'".let { if (t.isNullable()) "(Kt.OptInv $it)" else it } }
        val c = t.nonNull().classOrNull?.owner?.let { root(it) ?: it } ?: return null
        if (c !in invariantTypes) return null
        return "${name(c)}.Inv'".let { if (t.isNullable()) "(Kt.OptInv $it)" else it }
    }

    fun lateInvariant(top: IrClass) = buildString { emitInvariant(top) }
    /** What a proof about [f] has to unfold to see the calls inside of class invariants. */
    fun lateInvariantNames(f: IrFunction): List<String> = (lateTypes(f) + listOfNotNull((f as? IrConstructor)?.parentAsClass?.let { root(it) ?: it }?.takeIf { it in late })).flatMap { top ->
        listOf(name(top) + if (isNested(top)) ".Inv'_eq" else ".Inv'") + members(top).filter { requirements(it).isNotEmpty() }.map { "${conName(it)}.Own'" } }
    private fun StringBuilder.emitInvariant(top: IrClass) {
        val members = members(top)
        for (c in members) if (requirements(c).isNotEmpty()) appendLine(FunctionTranslator(this@Core, c.file, c.primaryConstructor!!, Flow(), null).ownInvariant())
        val n = name(top); val open = hasFunctions(top.defaultType) // then nobody can calculate whether the invariant holds
        fun cases() { if (top.modality == Modality.SEALED) for (c in members) {
            appendLine("@[simp, kt_unfold, grind =] def ${conName(c)}.Val' (x : $n) : Prop := $n.is${lid(c.name.asString())} x = true" + if (top in invariantTypes) " ∧ $n.Inv' x" else "")
            if (!open) appendLine("instance (x : $n) : Decidable (${conName(c)}.Val' x) := by unfold ${conName(c)}.Val'; infer_instance")
        } }
        if (top !in invariantTypes) return cases()
        fun body(c: IrClass, x: (Int) -> String): String {
            val own = if (requirements(c).isEmpty()) emptyList() else listOf("${conName(c)}.Own'${fields(c).indices.joinToString("") { " ${x(it)}" }}")
            fun claim(t: IrType, v: String): String? = caseOf(t)?.takeIf { root(it) == top }?.let {
                if (t.isNullable()) fail(c, "a nullable property with the type of one case of its own hierarchy is not supported yet")
                "$n.is${lid(it.name.asString())} $v = true" + if (top in invariantTypes) " ∧ $n.Inv' $v" else "" // Val' is defined after this
            } ?: invariant(t)?.let { "$it $v" }
            return (own + fields(c).mapIndexedNotNull { i, (_, t) -> claim(t, x(i)) }).ifEmpty { listOf("True") }.joinToString(" ∧ ")
        }
        if (isNested(top)) {
            // Recursion through `Option` needs a pattern match, but the prover should see properties.
            val fs = fields(top); val xs = fs.indices.joinToString { "x$it" }; val nested = fs.indices.filter { fs[it].second.nonNull().classOrNull?.owner == top }
            val flat = body(top) { "x$it" }.split(" ∧ ").filter { p -> nested.none { p == "(Kt.OptInv $n.Inv') x$it" } }.ifEmpty { listOf("True") }.joinToString(" ∧ ")
            appendLine("def $n.Inv' : $n → Prop\n  | ⟨$xs⟩ => ($flat)${nested.joinToString("") { " ∧ (match x$it with | none => True | some y => $n.Inv' y)" }}")
            if (open) fail(top, "a class that contains itself cannot also contain functions")
            appendLine("def $n.decInv' : (x : $n) → Decidable ($n.Inv' x)\n  | ⟨$xs⟩ => by")
            nested.forEach { appendLine("    have : Decidable (match x$it with | none => True | some y => $n.Inv' y) := match x$it with | none => inferInstanceAs (Decidable True) | some y => $n.decInv' y") }
            appendLine("    unfold $n.Inv'; infer_instance")
            appendLine("instance (x : $n) : Decidable ($n.Inv' x) := $n.decInv' x")
            appendLine("@[simp, kt_unfold, grind =] theorem $n.Inv'_eq (x : $n) : $n.Inv' x = (${body(top) { "x.${lid(fs[it].first)}" }}) := by")
            appendLine("  cases x with | mk $xs => ${nested.joinToString(" <;> ") { "cases x$it" }.replace(",", "")} <;> simp [$n.Inv', Kt.OptInv, and_assoc]\n".replace("mk $xs", "mk ${xs.replace(",", "")}"))
            return
        }
        if (top.modality != Modality.SEALED) {
            appendLine("@[simp, kt_unfold, grind =] def $n.Inv' (x : $n) : Prop := ${body(top) { "x.${lid(fields(top)[it].first)}" }}")
            if (!open) appendLine("instance (x : $n) : Decidable ($n.Inv' x) := by unfold $n.Inv'; infer_instance\n")
            return
        }
        fun pattern(c: IrClass) = ".${lid(c.name.asString())}${fields(c).indices.joinToString("") { " x$it" }}"
        appendLine("@[simp, kt_unfold, grind =] def $n.Inv' : $n → Prop")
        for (c in members) appendLine("  | ${pattern(c)} => ${body(c) { "x$it" }}")
        if (open) return cases()
        appendLine("def $n.decInv' : (x : $n) → Decidable ($n.Inv' x)")
        for (c in members) {
            val inner = fields(c).mapIndexedNotNull { i, (_, t) -> if (type(t, c) == n) "have := $n.decInv' x$i; " else null }.joinToString("")
            appendLine("  | ${pattern(c)} => ${inner}by unfold $n.Inv'; infer_instance")
        }
        appendLine("instance (x : $n) : Decidable ($n.Inv' x) := $n.decInv' x\n")
        cases()
    }

    fun emitTypes(): String = buildString {
        classes.forEach { checkClass(it) }
        val tops = classes.filter { root(it) == null }
        fun deps(c: IrClass): Set<IrClass> = (if (c.modality == Modality.SEALED) c.sealedSubclasses.map { it.owner } else listOf(c))
            .flatMap { fields(it) }.flatMap { mentions(it.second) }.map { root(it) ?: it }.toSet() - c
        for (c in topo(tops, ::deps) { fail(it, "mutually recursive core types are not supported yet") }) {
            val n = name(c); val open = hasFunctions(c.defaultType)
            when {
                c.kind == ClassKind.ENUM_CLASS -> {
                    val entries = c.declarations.filterIsInstance<IrEnumEntry>().map { lid(it.name.asString()) }
                    appendLine("inductive $n where")
                    entries.forEach { appendLine("  | $it") }
                    appendLine("deriving Repr, DecidableEq")
                    appendLine("theorem $n.all' (x : $n) : ${entries.joinToString(" ∨ ") { "x = .$it" }} := by cases x <;> simp")
                    appendLine("instance : Kt.Samples $n := ⟨Kt.oneOf #[${entries.joinToString { "$n.$it" }}]⟩\n")
                }
                c.modality == Modality.SEALED -> {
                    val subs = c.sealedSubclasses.map { it.owner }
                    subs.firstOrNull { it.modality == Modality.SEALED }?.let { fail(it, "nested sealed hierarchies are not supported yet") }
                    appendLine("inductive $n where")
                    for (s in subs) appendLine("  | ${lid(s.name.asString())}" + fields(s).joinToString("") { (f, t) -> " (${lid(f)} : ${type(t, s)})" })
                    if (!open) appendLine(equality(n, subs))
                    val recursive = subs.any { s -> fields(s).any { type(it.second, s).contains(n) } }
                    for (s in subs) {
                        val k = lid(s.name.asString()); val fs = fields(s)
                        val us = fs.joinToString("") { " _" }; val vars = fs.indices.joinToString("") { " x$it" }
                        appendLine("def $n.is$k : $n → Bool | .$k$us => true" + if (subs.size > 1) " | _ => false" else "")
                        for (o in subs) {
                            val ov = fields(o).indices.joinToString("") { " x$it" }
                            appendLine("@[simp, grind =] theorem $n.is${k}_${lid(o.name.asString())}${if (ov.isEmpty()) "" else " {" + ov.trim() + "}"} : $n.is$k (.${lid(o.name.asString())}$ov) = ${o == s} := rfl")
                        }
                        if (fs.isEmpty()) {
                            appendLine("@[grind →] theorem $n.is${k}_eq {x} (h : $n.is$k x = true) : x = .$k := by cases x <;> simp_all")
                            continue
                        }
                        appendLine("structure $n.${k}V where")
                        fs.forEach { (f, t) -> appendLine("  ${lid(f)} : ${type(t, s)}") }
                        appendLine("/-- `x as ${s.name}` (also emitted for smart casts); fails like the JVM if `x` is something else. -/")
                        appendLine("def $n.as$k (l : String) (x : $n) : Kt.K $n.${k}V := match x with | .$k$vars => pure ⟨${fs.indices.joinToString { "x$it" }}⟩" + if (subs.size > 1) " | _ => throw .classCast" else "")
                        appendLine("@[spec] theorem $n.as$k.spec (l x) : ⦃ Kt.At l ($n.is$k x = true) ⦄ $n.as$k l x ⦃ fun v => x = .$k ${fs.joinToString(" ") { "v.${lid(it.first)}" }} ⦄ := by")
                        appendLine("  cases x <;> simp [Kt.triple_iff, $n.as$k]")
                        appendLine("@[simp, grind =] theorem $n.as${k}_$k {l$vars} : $n.as$k l (.$k$vars) = pure ⟨${fs.indices.joinToString { "x$it" }}⟩ := rfl")
                        val ex = "∃$vars, x = .$k$vars"
                        appendLine("@[grind →] theorem $n.is${k}_eq {x} (h : $n.is$k x = true) : $ex := by cases x <;> simp_all")
                        appendLine("theorem $n.as${k}_iff {l x P} : Kt.Returns ($n.as$k l x) P ↔ $ex ∧ P ⟨${fs.indices.joinToString { "x$it" }}⟩ := by")
                        appendLine("  cases x <;> first | (simp [$n.as$k]; done) | exact ⟨fun h => ⟨${fs.joinToString("") { "_, " }}rfl, h⟩, fun ⟨${fs.joinToString("") { "_, " }}h, p⟩ => by cases h; exact p⟩")
                        appendLine("grind_pattern $n.as${k}_iff => Kt.Returns ($n.as$k l x) P")
                    }
                    val simple = subs.filter { s -> fields(s).none { type(it.second, s).contains(n) } }.ifEmpty { fail(c, "${c.name} has no case to start from") }
                    fun choose(cases: List<IrClass>, inner: String) = "do match ← Kt.pick ${cases.size} with\n" +
                        cases.mapIndexed { i, s -> "    | ${if (i == cases.lastIndex) "_" else "$i"} => ${generator(n, s, inner)}" }.joinToString("\n")
                    if (open) {} else if (recursive) {
                        appendLine("def $n.gen' : Kt.Gen $n\n  | 0 => ${choose(simple, "0")}\n  | d + 1 => ${choose(subs, "d")}")
                        appendLine("instance : Kt.Samples $n := ⟨$n.gen'⟩\n")
                    } else appendLine("instance : Kt.Samples $n := ⟨fun d => ${choose(subs, "d")}⟩\n")
                }
                else -> {
                    val fs = fields(c); val nested = isNested(c)
                    fs.firstOrNull { (_, t) -> !t.isNullable() && t.classOrNull?.owner == c }?.let { fail(c, "${c.name}.${it.first} always needs another ${c.name}, so no object can be created; make it nullable") }
                    appendLine("@[grind ext] structure $n where")
                    fs.forEach { (f, t) -> appendLine("  ${lid(f)} : ${type(t, c)}") }
                    if (!open) appendLine(equality(n, listOf(c)))
                    if (nested) {
                        for ((f, t) in fs) if (t.nonNull().classOrNull?.owner == c) {
                            appendLine("theorem $n.${lid(f)}_smaller' (x : $n) : sizeOf x.${lid(f)} < sizeOf x := by cases x; simp; omega\ngrind_pattern $n.${lid(f)}_smaller' => x.${lid(f)}")
                        }
                        appendLine("def $n.gen' : Kt.Gen $n\n  | 0 => do ${generator(n, c, null)}\n  | d + 1 => do ${generator(n, c, "d")}")
                        appendLine("instance : Kt.Samples $n := ⟨$n.gen'⟩\n")
                    } else if (!open) appendLine("instance : Kt.Samples $n := ⟨fun d => do ${generator(n, c, "d")}⟩\n")
                }
            }
            if (c !in late) emitInvariant(c)
        }
    }

    /** How to compare values of the type [n]. Lean derives that, but not for a type that contains an `Option` of itself. */
    private fun equality(n: String, cases: List<IrClass>): String {
        if (cases.none { s -> fields(s).any { type(it.second, s) == "(Option $n)" } }) return "deriving Repr, DecidableEq"
        fun pattern(s: IrClass, x: String) = con(s) + fields(s).indices.joinToString("") { " $x$it" }
        val same = cases.map { s ->
            val fs = fields(s)
            if (fs.isEmpty()) return@map "  | ${con(s)}, ${con(s)} => isTrue rfl"
            "  | ${pattern(s, "x")}, ${pattern(s, "y")} =>\n" + fs.mapIndexedNotNull { i, (_, t) -> when (type(t, s)) {
                n -> "    have : Decidable (x$i = y$i) := $n.decEq' x$i y$i\n"
                "(Option $n)" -> "    have : Decidable (x$i = y$i) := match x$i, y$i with | none, none => isTrue rfl | some a, some b => Kt.someEq ($n.decEq' a b) | none, some _ => isFalse nofun | some _, none => isFalse nofun\n"
                else -> null
            } }.joinToString("") + "    decidable_of_iff (${fs.indices.joinToString(" ∧ ") { "x$it = y$it" }}) (by rw [${con(s)}.injEq])"
        }
        val different = cases.flatMap { a -> cases.filter { it != a }.map { b -> "  | ${con(a)}${fields(a).joinToString("") { " _" }}, ${con(b)}${fields(b).joinToString("") { " _" }} => isFalse nofun" } }
        return "deriving Repr\ndef $n.decEq' : (x y : $n) → Decidable (x = y)\n${(same + different).joinToString("\n")}\ninstance : DecidableEq $n := $n.decEq'"
    }

    /** A random value of [s]; [top] is the type that is being defined, [depth] the remaining depth, or null if no further value of [top] fits. */
    private fun generator(top: String, s: IrClass, depth: String?): String {
        val fs = fields(s)
        val steps = fs.mapIndexed { i, (_, t) -> when {
            type(t, s) == top -> "let x$i ← $top.gen' $depth; "
            type(t, s) == "(Option $top)" -> if (depth == null) "let x$i := none; " else "let x$i ← Kt.maybe ($top.gen' $depth); "
            else -> "let x$i ← Kt.Samples.gen ${depth ?: "0"}; "
        } }
        return "${steps.joinToString("")}return ${con(s)}${fs.indices.joinToString("") { " x$it" }}"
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
