package korrekt.lean.translator

import korrekt.frontend.Core
import korrekt.frontend.Flow
import korrekt.frontend.fail
import korrekt.frontend.isFunctionType
import korrekt.frontend.nonNull
import korrekt.frontend.topo
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.ir.util.*

/** How a core looks in Lean: the names of its declarations, its types, and the class invariants that `init` blocks stand for. */
class LeanModel(val core: Core) {
    fun name(f: IrFunction): String {
        if (f is IrConstructor) return conName(f.parentAsClass) + ".valid'"
        core.lambdas[f]?.let { l -> return "${name(l.owner)}.lambda${core.lambdas.entries.filter { it.value.owner == l.owner }.indexOfFirst { it.key == f } + 1}" }
        val simple = (f as IrSimpleFunction).correspondingPropertySymbol?.owner?.name ?: f.name
        return f.kotlinFqName.parent().asString().removeSuffix(".${simple.asString()}").split(".").joinToString(".") { gid(it) } + "." + gid(simple.asString())
    }
    /** What a call of [f] calls in Lean. */
    fun callName(f: IrFunction) = if (f in core.lambdas) "${name(f)}.fn" else name(f)
    fun name(c: IrClass): String = c.kotlinFqName.asString().split(".").joinToString(".") { gid(it) }

    /** `pkg.Placed` for a stand-alone type, `pkg.Order.Placed` for a member of a sealed hierarchy. */
    fun conName(c: IrClass): String = core.root(c)?.let { "${name(it)}.${lid(c.name.asString())}" } ?: name(c)
    fun con(c: IrClass): String = if (core.root(c) == null) name(c) + ".mk" else conName(c)
    /** The field with the new state of [p] in what a function returns. The prime keeps it apart from `result` and from other parameters. */
    fun outName(p: IrValueParameter) = when { p.kind != IrParameterKind.Regular -> "self'"; p.name.asString() == "result" -> "result'"; else -> lid(p.name.asString()) }

    fun type(t: IrType, at: IrElement): String = when {
        t.isNullable() && !t.isNullableNothing() -> "(Option ${type(t.nonNull(), at)})"
        t.isInt() -> "Int32"
        t.isLong() -> "Int64"
        t.isBoolean() -> "Bool"
        t.isUnit() -> "Unit"
        t.isFunctionType() -> core.functionParts(t, at).let { ts -> "(" + ts.dropLast(1).joinToString("") { "${type(it, at)} → " } + "Kt.K ${type(ts.last(), at)})" }
        t.isString() -> "String" // opaque: only equality and literals, so that no property of Lean's strings can leak in
        else -> {
            val c = t.classOrNull?.owner ?: fail(at, "type ${t.render()} is outside the core subset")
            if (c !in core.classes) fail(at, "type ${t.render()} is not a core type (core data consists of core classes, Int, Long, Boolean and String)")
            if (c.typeParameters.isNotEmpty()) fail(at, "generic type ${t.render()} is not supported yet")
            name(core.root(c) ?: c)
        }
    }

    private val invariantTypes: Set<IrClass> by lazy {
        val found = core.classes.filter { c -> core.requirements(c).isNotEmpty() || core.fields(c).any { (_, t) -> caseOf(t) != null || t.isFunctionType() } }.map { core.root(it) ?: it }.toMutableSet()
        do {
            val more = core.classes.filter { c -> (core.root(c) ?: c) !in found && core.fields(c).any { (_, t) -> t.nonNull().classOrNull?.owner?.let { (core.root(it) ?: it) in found } == true } }.map { core.root(it) ?: it }
            found += more
        } while (more.isNotEmpty())
        found
    }
    /** The case that a type such as `Placed` stands for. In Lean its values have the type of the whole hierarchy. */
    private fun caseOf(t: IrType): IrClass? = t.nonNull().classOrNull?.owner?.takeIf { core.root(it) != null }

    /** The Lean predicate that every existing value of [t] satisfies, or null if there is nothing to say. */
    fun invariant(t: IrType): String? {
        if (t.isFunctionType()) {
            val ts = core.functionParts(t, null).map { invariant(it) ?: "(fun (_ : ${type(it, core.files[0])}) => True)" }
            return "(Kt.Fn${ts.size - 1} ${ts.dropLast(1).joinToString("") { "$it " }}${if (ts.size == 1) ts[0] else "(fun ${"_ ".repeat(ts.size - 1)}=> ${ts.last()})"})".let { if (t.isNullable()) "(Kt.OptInv $it)" else it }
        }
        caseOf(t)?.let { c -> return "${conName(c)}.Val'".let { if (t.isNullable()) "(Kt.OptInv $it)" else it } }
        val c = t.nonNull().classOrNull?.owner?.let { core.root(it) ?: it } ?: return null
        if (c !in invariantTypes) return null
        return "${name(c)}.Inv'".let { if (t.isNullable()) "(Kt.OptInv $it)" else it }
    }

    fun lateInvariant(top: IrClass) = buildString { emitInvariant(top) }
    /** What a proof about [f] has to unfold to see the calls inside of class invariants. */
    fun lateInvariantNames(f: IrFunction): List<String> = (core.lateTypes(f) + listOfNotNull((f as? IrConstructor)?.parentAsClass?.let { core.root(it) ?: it }?.takeIf { it in core.late })).flatMap { top ->
        listOf(name(top) + if (core.isNested(top)) ".Inv'_eq" else ".Inv'") + core.members(top).filter { core.requirements(it).isNotEmpty() }.map { "${conName(it)}.Own'" } }
    private fun StringBuilder.emitInvariant(top: IrClass) {
        val members = core.members(top)
        for (c in members) if (core.requirements(c).isNotEmpty()) appendLine(FunctionTranslator(this@LeanModel, c.file, c.primaryConstructor!!, Flow(), null).ownInvariant())
        val n = name(top); val open = core.hasFunctions(top.defaultType) // then nobody can calculate whether the invariant holds
        fun cases() { if (top.modality == Modality.SEALED) for (c in members) {
            appendLine("@[simp, kt_unfold, grind =] def ${conName(c)}.Val' (x : $n) : Prop := $n.is${lid(c.name.asString())} x = true" + if (top in invariantTypes) " ∧ $n.Inv' x" else "")
            if (!open) appendLine("instance (x : $n) : Decidable (${conName(c)}.Val' x) := by unfold ${conName(c)}.Val'; infer_instance")
        } }
        if (top !in invariantTypes) return cases()
        fun body(c: IrClass, x: (Int) -> String): String {
            val own = if (core.requirements(c).isEmpty()) emptyList() else listOf("${conName(c)}.Own'${core.fields(c).indices.joinToString("") { " ${x(it)}" }}")
            fun claim(t: IrType, v: String): String? = caseOf(t)?.takeIf { core.root(it) == top }?.let {
                if (t.isNullable()) fail(c, "a nullable property with the type of one case of its own hierarchy is not supported yet")
                "$n.is${lid(it.name.asString())} $v = true" + if (top in invariantTypes) " ∧ $n.Inv' $v" else "" // Val' is defined after this
            } ?: invariant(t)?.let { "$it $v" }
            return (own + core.fields(c).mapIndexedNotNull { i, (_, t) -> claim(t, x(i)) }).ifEmpty { listOf("True") }.joinToString(" ∧ ")
        }
        if (core.isNested(top)) {
            // Recursion through `Option` needs a pattern match, but the prover should see properties.
            val fs = core.fields(top); val xs = fs.indices.joinToString { "x$it" }; val nested = fs.indices.filter { fs[it].second.nonNull().classOrNull?.owner == top }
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
            appendLine("@[simp, kt_unfold, grind =] def $n.Inv' (x : $n) : Prop := ${body(top) { "x.${lid(core.fields(top)[it].first)}" }}")
            if (!open) appendLine("instance (x : $n) : Decidable ($n.Inv' x) := by unfold $n.Inv'; infer_instance\n")
            return
        }
        fun pattern(c: IrClass) = ".${lid(c.name.asString())}${core.fields(c).indices.joinToString("") { " x$it" }}"
        appendLine("@[simp, kt_unfold, grind =] def $n.Inv' : $n → Prop")
        for (c in members) appendLine("  | ${pattern(c)} => ${body(c) { "x$it" }}")
        if (open) return cases()
        appendLine("def $n.decInv' : (x : $n) → Decidable ($n.Inv' x)")
        for (c in members) {
            val inner = core.fields(c).mapIndexedNotNull { i, (_, t) -> if (type(t, c) == n) "have := $n.decInv' x$i; " else null }.joinToString("")
            appendLine("  | ${pattern(c)} => ${inner}by unfold $n.Inv'; infer_instance")
        }
        appendLine("instance (x : $n) : Decidable ($n.Inv' x) := $n.decInv' x\n")
        cases()
    }

    fun emitTypes(): String = buildString {
        core.classes.forEach { core.checkClass(it) }
        val tops = core.classes.filter { core.root(it) == null }
        fun deps(c: IrClass): Set<IrClass> = (if (c.modality == Modality.SEALED) c.sealedSubclasses.map { it.owner } else listOf(c))
            .flatMap { core.fields(it) }.flatMap { core.mentions(it.second) }.map { core.root(it) ?: it }.toSet() - c
        for (c in topo(tops, ::deps) { fail(it, "mutually recursive core types are not supported yet") }) {
            val n = name(c); val open = core.hasFunctions(c.defaultType)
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
                    for (s in subs) appendLine("  | ${lid(s.name.asString())}" + core.fields(s).joinToString("") { (f, t) -> " (${lid(f)} : ${type(t, s)})" })
                    if (!open) appendLine(equality(n, subs))
                    val recursive = subs.any { s -> core.fields(s).any { type(it.second, s).contains(n) } }
                    for (s in subs) {
                        val k = lid(s.name.asString()); val fs = core.fields(s)
                        val us = fs.joinToString("") { " _" }; val vars = fs.indices.joinToString("") { " x$it" }
                        appendLine("def $n.is$k : $n → Bool | .$k$us => true" + if (subs.size > 1) " | _ => false" else "")
                        for (o in subs) {
                            val ov = core.fields(o).indices.joinToString("") { " x$it" }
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
                    val simple = subs.filter { s -> core.fields(s).none { type(it.second, s).contains(n) } }.ifEmpty { fail(c, "${c.name} has no case to start from") }
                    fun choose(cases: List<IrClass>, inner: String) = "do match ← Kt.pick ${cases.size} with\n" +
                        cases.mapIndexed { i, s -> "    | ${if (i == cases.lastIndex) "_" else "$i"} => ${generator(n, s, inner)}" }.joinToString("\n")
                    if (open) {} else if (recursive) {
                        appendLine("def $n.gen' : Kt.Gen $n\n  | 0 => ${choose(simple, "0")}\n  | d + 1 => ${choose(subs, "d")}")
                        appendLine("instance : Kt.Samples $n := ⟨$n.gen'⟩\n")
                    } else appendLine("instance : Kt.Samples $n := ⟨fun d => ${choose(subs, "d")}⟩\n")
                }
                else -> {
                    val fs = core.fields(c); val nested = core.isNested(c)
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
            if (c !in core.late) emitInvariant(c)
        }
    }

    /** How to compare values of the type [n]. Lean derives that, but not for a type that contains an `Option` of itself. */
    private fun equality(n: String, cases: List<IrClass>): String {
        if (cases.none { s -> core.fields(s).any { type(it.second, s) == "(Option $n)" } }) return "deriving Repr, DecidableEq"
        fun pattern(s: IrClass, x: String) = con(s) + core.fields(s).indices.joinToString("") { " $x$it" }
        val same = cases.map { s ->
            val fs = core.fields(s)
            if (fs.isEmpty()) return@map "  | ${con(s)}, ${con(s)} => isTrue rfl"
            "  | ${pattern(s, "x")}, ${pattern(s, "y")} =>\n" + fs.mapIndexedNotNull { i, (_, t) -> when (type(t, s)) {
                n -> "    have : Decidable (x$i = y$i) := $n.decEq' x$i y$i\n"
                "(Option $n)" -> "    have : Decidable (x$i = y$i) := match x$i, y$i with | none, none => isTrue rfl | some a, some b => Kt.someEq ($n.decEq' a b) | none, some _ => isFalse nofun | some _, none => isFalse nofun\n"
                else -> null
            } }.joinToString("") + "    decidable_of_iff (${fs.indices.joinToString(" ∧ ") { "x$it = y$it" }}) (by rw [${con(s)}.injEq])"
        }
        val different = cases.flatMap { a -> cases.filter { it != a }.map { b -> "  | ${con(a)}${core.fields(a).joinToString("") { " _" }}, ${con(b)}${core.fields(b).joinToString("") { " _" }} => isFalse nofun" } }
        return "deriving Repr\ndef $n.decEq' : (x y : $n) → Decidable (x = y)\n${(same + different).joinToString("\n")}\ninstance : DecidableEq $n := $n.decEq'"
    }

    /** A random value of [s]; [top] is the type that is being defined, [depth] the remaining depth, or null if no further value of [top] fits. */
    private fun generator(top: String, s: IrClass, depth: String?): String {
        val fs = core.fields(s)
        val steps = fs.mapIndexed { i, (_, t) -> when {
            type(t, s) == top -> "let x$i ← $top.gen' $depth; "
            type(t, s) == "(Option $top)" -> if (depth == null) "let x$i := none; " else "let x$i ← Kt.maybe ($top.gen' $depth); "
            else -> "let x$i ← Kt.Samples.gen ${depth ?: "0"}; "
        } }
        return "${steps.joinToString("")}return ${con(s)}${fs.indices.joinToString("") { " x$it" }}"
    }
}
