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
val clauseNames = setOf("requires", "ensures", "invariant", "decreases").map { DSL + it }
fun IrCall.fq(): String = symbol.owner.let { it.fqNameWhenAvailable?.asString() ?: it.name.asString() }
fun IrStatement.specCall(): IrCall? = (this as? IrCall)?.takeIf { it.fq().startsWith(DSL) }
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
    val functions: List<IrSimpleFunction> = files.flatMap { f -> f.declarations.flatMap { if (it is IrClass) it.declarations.toList() else listOf(it) } }.mapNotNull { d ->
        when {
            d is IrSimpleFunction && d.origin == IrDeclarationOrigin.DEFINED && !d.isFakeOverride -> d
            d is IrProperty && isComputed(d) -> d.getter
            else -> null
        }
    }
    fun isComputed(d: IrDeclaration) = d is IrProperty && d.origin == IrDeclarationOrigin.DEFINED && !d.isFakeOverride && !d.isVar && !d.isDelegated && d.backingField == null && d.getter?.body != null
    fun fileOf(d: IrDeclaration): IrFile = d.file

    /** `const val` with a supported type: the compiler has already replaced every use by the value. */
    fun isConstant(d: IrDeclaration) = d is IrProperty && d.isConst && d.backingField?.type?.let { it.isInt() || it.isLong() || it.isBoolean() || it.isString() } == true

    /** The name of a file in labels and messages: short unless two files share it. */
    fun label(file: IrFile): String =
        if (files.count { it.name == file.name } == 1) file.name else file.packageFqName.asString().replace('.', '/') + "/" + file.name

    fun loc(e: IrElement, file: IrFile, what: String): String {
        val f = file.fileEntry
        return "${label(file)}:${f.getLineNumber(e.startOffset) + 1}:${f.getColumnNumber(e.startOffset) + 1} $what"
    }
    fun name(f: IrFunction): String {
        if (f is IrConstructor) return conName(f.parentAsClass) + ".valid'"
        val simple = (f as IrSimpleFunction).correspondingPropertySymbol?.owner?.name ?: f.name
        return f.kotlinFqName.parent().asString().removeSuffix(".${simple.asString()}").split(".").joinToString(".") { gid(it) } + "." + gid(simple.asString())
    }
    fun name(c: IrClass): String = c.kotlinFqName.asString().split(".").joinToString(".") { gid(it) }

    /** The sealed parent whose constructor [c] is, or null for a stand-alone type. */
    fun root(c: IrClass): IrClass? = c.superTypes.mapNotNull { it.classOrNull?.owner }.firstOrNull { it.modality == Modality.SEALED && it in classes }
    /** `pkg.Placed` for a stand-alone type, `pkg.Order.Placed` for a member of a sealed hierarchy. */
    fun conName(c: IrClass): String = root(c)?.let { "${name(it)}.${lid(c.name.asString())}" } ?: name(c)
    fun con(c: IrClass): String = if (root(c) == null) name(c) + ".mk" else conName(c)
    fun fields(c: IrClass): List<Pair<String, IrType>> = c.primaryConstructor?.parameters?.map { it.name.asString() to it.type } ?: emptyList()

    fun type(t: IrType, at: IrElement): String = when {
        t.isNullable() && !t.isNullableNothing() -> "(Option ${type(t.nonNull(), at)})"
        t.isInt() -> "Int32"
        t.isLong() -> "Int64"
        t.isBoolean() -> "Bool"
        t.isUnit() -> "Unit"
        t.isString() -> "String" // opaque: only equality and literals, so that no property of Lean's strings can leak in
        else -> {
            val c = t.classOrNull?.owner ?: fail(at, "type ${t.render()} is outside the core subset")
            if (c !in classes) fail(at, "type ${t.render()} is not a core type (core data must be immutable core classes, Int, Long, Boolean, String)")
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
                is IrProperty -> !isComputed(d) && (d.isVar || d.isDelegated || (!d.isFakeOverride && d.backingField == null) || (!d.isFakeOverride && fields(c).none { it.first == d.name.asString() } && c.kind != ClassKind.ENUM_CLASS))
                is IrSimpleFunction -> d.modality != Modality.FINAL && !d.isFakeOverride
                is IrAnonymousInitializer -> { requirements(c); false }
                is IrClass -> true
                else -> false
            }
        }
        if (extra is IrSimpleFunction) fail(extra, "${c.name}.${extra.name} can be overridden; core classes may only have final functions, so use an extension function")
        if (extra != null) fail(extra, "core class ${c.name} may only have immutable primary-constructor properties, final functions and computed properties" + if (extra is IrProperty && extra.isVar) " (found 'var ${extra.name}')" else "")
        when {
            c.kind == ClassKind.ENUM_CLASS -> if (fields(c).isNotEmpty() || c.declarations.any { it is IrEnumEntry && it.correspondingClass != null }) fail(c, "enum ${c.name} may only have plain entries")
            c.modality == Modality.SEALED -> {}
            root(c) != null && (c.isData || c.kind == ClassKind.OBJECT) -> {}
            (c.isData || c.isValue) && c.modality == Modality.FINAL -> {}
            else -> fail(c, "${c.name}: core types are data classes, value classes, enums, or sealed hierarchies of data classes and data objects")
        }
        // Every value must have passed its init block, so nothing else may create or replace fields.
        if (c.superTypes.any { !it.isAny() && it.classOrNull?.owner != root(c) && !(c.kind == ClassKind.ENUM_CLASS) }) fail(c, "${c.name} extends a non-core type")
    }

    // ---------------------------------------------------------------- invariants: init { require(...) }

    /** The conditions that `init` blocks demand. They stay in the compiled code, which is what protects the core from unverified callers. */
    fun requirements(c: IrClass): List<IrExpression> = c.declarations.filterIsInstance<IrAnonymousInitializer>().flatMap { it.body.statements }.map { st ->
        val call = (if (st is IrTypeOperatorCall && st.operator == IrTypeOperator.IMPLICIT_COERCION_TO_UNIT) st.argument else st) as? IrCall
        if (call?.fq() != "kotlin.require") fail(st, "an init block of a core class may only contain require(...)")
        call.arguments[0]!!.also { c -> c.calls().firstOrNull { it.symbol.owner in functions }?.let { fail(it, "an init check may only use the constructor's parameters and operators") } }
    }
    private val invariantTypes: Set<IrClass> by lazy {
        val found = classes.filter { c -> requirements(c).isNotEmpty() || fields(c).any { (_, t) -> caseOf(t) != null } }.map { root(it) ?: it }.toMutableSet()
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
        caseOf(t)?.let { c -> return "${conName(c)}.Val'".let { if (t.isNullable()) "(Kt.OptInv $it)" else it } }
        val c = t.nonNull().classOrNull?.owner?.let { root(it) ?: it } ?: return null
        if (c !in invariantTypes) return null
        return "${name(c)}.Inv'".let { if (t.isNullable()) "(Kt.OptInv $it)" else it }
    }

    private fun StringBuilder.emitInvariant(top: IrClass) {
        val members = if (top.modality == Modality.SEALED) top.sealedSubclasses.map { it.owner } else listOf(top)
        for (c in members) if (requirements(c).isNotEmpty()) appendLine(FunctionTranslator(this@Core, c.file, c.primaryConstructor!!).ownInvariant())
        val n = name(top)
        fun cases() { if (top.modality == Modality.SEALED) for (c in members) {
            appendLine("@[simp, kt_unfold, grind =] def ${conName(c)}.Val' (x : $n) : Prop := $n.is${lid(c.name.asString())} x = true" + if (top in invariantTypes) " ∧ $n.Inv' x" else "")
            appendLine("instance (x : $n) : Decidable (${conName(c)}.Val' x) := by unfold ${conName(c)}.Val'; infer_instance")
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
        if (top.modality != Modality.SEALED) {
            appendLine("@[simp, kt_unfold, grind =] def $n.Inv' (x : $n) : Prop := ${body(top) { "x.${lid(fields(top)[it].first)}" }}")
            appendLine("instance (x : $n) : Decidable ($n.Inv' x) := by unfold $n.Inv'; infer_instance\n")
            return
        }
        fun pattern(c: IrClass) = ".${lid(c.name.asString())}${fields(c).indices.joinToString("") { " x$it" }}"
        appendLine("@[simp, kt_unfold, grind =] def $n.Inv' : $n → Prop")
        for (c in members) appendLine("  | ${pattern(c)} => ${body(c) { "x$it" }}")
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
            .flatMap { fields(it) }.mapNotNull { it.second.nonNull().classOrNull?.owner }.filter { it in classes }.map { root(it) ?: it }.toSet() - c
        for (c in topo(tops, ::deps) { fail(it, "mutually recursive core types are not supported yet") }) {
            val n = name(c)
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
                    appendLine("deriving Repr, DecidableEq")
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
                    if (recursive) {
                        appendLine("def $n.gen' : Kt.Gen $n\n  | 0 => ${choose(simple, "0")}\n  | d + 1 => ${choose(subs, "d")}")
                        appendLine("instance : Kt.Samples $n := ⟨$n.gen'⟩\n")
                    } else appendLine("instance : Kt.Samples $n := ⟨fun d => ${choose(subs, "d")}⟩\n")
                }
                else -> {
                    val fs = fields(c)
                    appendLine("@[grind ext] structure $n where")
                    fs.forEach { (f, t) -> appendLine("  ${lid(f)} : ${type(t, c)}") }
                    appendLine("deriving Repr, DecidableEq")
                    appendLine("instance : Kt.Samples $n := ⟨fun d => do ${generator(n, c, "d")}⟩\n")
                }
            }
            emitInvariant(c)
        }
    }

    /** A random value of [s]; [top] is the type that is being defined, [depth] the remaining depth. */
    private fun generator(top: String, s: IrClass, depth: String): String {
        val fs = fields(s)
        val steps = fs.mapIndexed { i, (_, t) -> "let x$i ← ${if (type(t, s) == top) "$top.gen' $depth" else "Kt.Samples.gen $depth"}; " }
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
