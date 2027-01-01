package korrekt.viper.translator

import korrekt.frontend.Core
import korrekt.frontend.fail
import korrekt.frontend.isFunctionType
import korrekt.frontend.nonNull
import korrekt.frontend.topo
import korrekt.viper.ViperPrelude
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.ir.util.*
import java.math.BigInteger

/**
 * The `init` conditions of the class [c] as one condition about its properties: what the `require` calls of its `init` blocks demand, in
 * the form of a contract clause. [properties] are the values of the properties in the order of [Core.fields], where a property whose
 * type has one value is that value (see [ViperModel.single]); [names] gives names for variables that the condition binds itself. It
 * fails like every translation of a clause, for what a clause cannot say.
 */
fun interface InitConditions { fun of(c: IrClass, properties: List<Ex>, names: Names): Ex }

/**
 * How a core looks in Viper: the names of its declarations, its types as domains, and the class invariants that `init` blocks stand for.
 * It follows `LeanModel` of the Lean translator: it accepts the same types, and rejects the others with the same words at the same
 * places. Where it knowingly does something else, [checkSupported], [single] and the size of a value say so.
 *
 * One rule stands above every axiom that is written here. An axiom is true for every element of its Viper type, also for elements
 * that no program reaches: `get(nul())`, a property read from a value of another case, a value whose invariant does not hold. Or it
 * carries the condition that makes the value a real one, as a condition of the claim. And no axiom says that a type has no element:
 * in the logic of the prover every type has one, so such an axiom proves everything as soon as a term of the type is written. The
 * elements that the axioms are true for are these: an enum is its constants; a class is the values of its properties, whatever they
 * are; a hierarchy is the values of all its cases; a nullable type is one more element than its type. The size of an element is one
 * more than the sizes of the objects in it, and its invariant is what the equations say, from the inside to the outside. The methods
 * of [nets] look for a contradiction where this rule was broken after all.
 */
class ViperModel(val core: Core) {
    /**
     * Who translates `init` conditions: the part of the translator that knows contract clauses sets this, before [emitTypes] runs, so
     * that what it cannot translate is reported with the types. Without it, `$$own` of a class is declared and nothing is said about it,
     * which is less than the truth and never more.
     */
    var initConditions: InitConditions? = null

    /**
     * Whose every declared name of the program is, starting with the names of the prelude and of the method at the end. Everything
     * that the model declares is entered here, and whoever declares more for the same program enters it with [claim].
     */
    val owners: Owners = Owners.after(ViperPrelude.source, "the prelude").also { it.claim(SANITY, SANITY, "the method that must fail at the end of every program") }

    /**
     * [name] as the Viper name of [what] of the declaration [of], such as `"the value at level 1"` of a function. Whoever declares a
     * domain, a function, an axiom or a method asks here first. The same thing may ask again. If the name belongs to another thing,
     * the translator has made a mistake that would make two things one: that is reported at [of], with both owners.
     */
    fun claim(name: String, of: IrDeclaration, what: String): String =
        try { owners.claim(name, listOf(of, what), "$what of ${describe(of)}") } catch (clash: NameClash) { fail(of, clash.message!!) }

    /** A declaration for the reader of an error, with its place: two declarations can have one name in Kotlin. */
    private fun describe(d: IrDeclaration): String {
        val file = d.file; val line = file.fileEntry.getLineNumber(d.startOffset.coerceAtLeast(0)) + 1
        val name = when (d) { is IrClass -> "class ${d.kotlinFqName.asString()}"; is IrFunction -> "function ${d.kotlinFqName.asString()}"; is IrDeclarationWithName -> d.name.asString(); else -> "a declaration" }
        return "${plain(name)} (${plain(core.label(file))}:$line)"
    }

    // ---------------------------------------------------------------- names

    /**
     * The name that the Lean translator gives [f]. Two functions with the same one are overloads for both translators, also where the
     * Viper names differ, so that both reject the same programs.
     */
    fun key(f: IrFunction): String {
        if (f is IrConstructor) return leanCase(f.parentAsClass) + ".valid'"
        core.lambdas[f]?.let { l -> return "${key(l.owner)}.lambda${core.lambdas.entries.filter { it.value.owner == l.owner }.indexOfFirst { it.key == f } + 1}" }
        val simple = (f as IrSimpleFunction).correspondingPropertySymbol?.owner?.name ?: f.name
        return f.kotlinFqName.parent().asString().removeSuffix(".${simple.asString()}").split(".").joinToString(".") { LeanNames.gid(it) } + "." + LeanNames.gid(simple.asString())
    }
    private fun leanName(c: IrClass): String = c.kotlinFqName.asString().split(".").joinToString(".") { LeanNames.gid(it) }
    private fun leanCase(c: IrClass): String = core.root(c)?.let { "${leanName(it)}.${LeanNames.lid(c.name.asString())}" } ?: leanName(c)

    /**
     * The Viper name of a function: `k$bank$core$abs`, for a lambda `k$bank$core$abs$$lambda1`, for the `init` checks of a class
     * `k$bank$core$Job$$init`. Nothing in the program has this name itself: what is generated for the function has a part behind it, as
     * [coreName] writes it. The parts of functions are other words than the parts of classes below, because a function and a class can
     * have the same name in Kotlin.
     */
    fun name(f: IrFunction): String {
        if (f is IrConstructor) return part(name(f.parentAsClass), "init")
        core.lambdas[f]?.let { l -> return part(name(l.owner), "lambda${core.lambdas.entries.filter { it.value.owner == l.owner }.indexOfFirst { it.key == f } + 1}") }
        val simple = (f as IrSimpleFunction).correspondingPropertySymbol?.owner?.name ?: f.name
        return Names.global(f.kotlinFqName.parent().asString().removeSuffix(".${simple.asString()}").split(".") + simple.asString())
    }
    /** What creates the function value, if [f] was a lambda: a function of what the lambda uses from around it. */
    fun callName(f: IrFunction): String = if (f in core.lambdas) part(name(f), "fn") else name(f)
    /** The Viper name of a class: `k$bank$core$Job`. It is the name of its domain, if the class is not a case of a sealed hierarchy. */
    fun name(c: IrClass): String = Names.global(c.kotlinFqName.asString().split("."))
    /** What a parameter that a function changes is called in the part `out`: see [Names.out]. */
    fun outName(p: IrValueParameter): String = when (p.kind) {
        IrParameterKind.Regular -> Names.out(p.name.asString())
        IrParameterKind.DispatchReceiver -> Names.OUT_THIS
        IrParameterKind.ExtensionReceiver -> Names.OUT_RECEIVER
        IrParameterKind.Context -> Names.OUT_GIVEN + Names.out(p.name.asString())
    }

    /** The class whose domain has the values of [c]: its sealed parent, or the class itself. */
    fun top(c: IrClass): IrClass = core.root(c) ?: c
    /** The function that makes a value of [c] from the values of the properties that [construct] keeps. */
    fun con(c: IrClass): String = part(name(c), "mk")
    /** The function that gives the property [field] of a value. For a case of a sealed hierarchy it says something only about values of that case. There is none for a property that [field] knows without looking. */
    fun fieldName(c: IrClass, field: String): String = part(name(c), "f\$" + Names.safe(field))
    /** The function that numbers the cases of a sealed hierarchy, or the constants of an enum, from 0. */
    fun tagName(top: IrClass): String = part(name(top), "tag")
    /** The constant of an enum with a given number. */
    fun ofName(enum: IrClass): String = part(name(enum), "of")
    /** A constant of an enum, as a function without parameters. */
    fun constantName(entry: IrEnumEntry): String = part(name(entry.parentAsClass), "e\$" + Names.safe(entry.name.asString()))
    /** The `init` conditions of [c] as a function of its properties. There is one only for a class with such conditions that is no sealed parent. */
    private fun ownName(c: IrClass): String = part(name(c), "own")
    /** The class invariant of the values in the domain of [top]. There is one only for the [invariantTypes]. */
    fun invName(top: IrClass): String = part(name(top), "inv")
    /** The size of a value of [top], for measures: see [size]. */
    fun sizeName(top: IrClass): String = part(name(top), "size")
    /** The size of a nullable value of [top]. */
    fun osizeName(top: IrClass): String = part(name(top), "osize")
    /** The method that looks for a contradiction in what is said about the values of [c]: see [nets]. */
    private fun netName(c: IrClass): String = part(name(c), "net")
    private fun part(owner: String, part: String) = "$owner\$\$$part"

    // ---------------------------------------------------------------- types with one value

    /**
     * The value of type [t], if the type has exactly one: `Unit`, an enum with one constant, a class all of whose properties have such
     * a type (a `data object` has none), and a sealed hierarchy whose only case is such a class. Null for every other type; a nullable
     * type has `null` as well. Kotlin knows only one value of such a type, but nothing tells the prover that two names for it are the
     * same thing: an axiom about all values of a type needs a function to look for, and there is none that every value is put into.
     * So the model never asks what such a value is. [equal] is true for two of them, a property of such a type is no part of the
     * value of its class ([construct] leaves it out, [field] gives this value), and [invariant] and [size] speak about this value
     * whatever is passed. Whoever writes an expression of such a type writes this value, once the checks of the expression are written.
     */
    fun single(t: IrType): Ex? {
        if (t.isNullable() || t.isFunctionType()) return null
        if (t.isUnit()) return App("unit")
        return t.classOrNull?.owner?.takeIf { it in core.classes }?.let { only(top(it), emptySet()) }
    }
    /** The value of [t] without `null`, if it is the only one. */
    private fun onlyOf(t: IrType): Ex? = single(t.nonNull())
    /** Asked often, and only asked: its order reaches nothing. */
    private val onlyValues = HashMap<IrClass, Ex>()
    private val moreValues = HashSet<IrClass>()
    /** The only value in the domain of [top]. [open] are the types that are being asked about: one that contains itself has many values or none. */
    private fun only(top: IrClass, open: Set<IrClass>): Ex? {
        onlyValues[top]?.let { return it }
        if (top in moreValues || top in open) return null
        fun oneEach(c: IrClass): Boolean = core.fields(c).all { (_, t) -> !t.isNullable() && !t.isFunctionType() && (t.isUnit() || t.classOrNull?.owner?.takeIf { it in core.classes }?.let { only(top(it), open + top) } != null) }
        val value = when {
            top.kind == ClassKind.ENUM_CLASS -> entries(top).singleOrNull()?.let { App(constantName(it)) }
            top.modality == Modality.SEALED -> core.members(top).singleOrNull()?.takeIf { it.kind != ClassKind.ENUM_CLASS && it.modality != Modality.SEALED && oneEach(it) }?.let { App(con(it)) }
            else -> if (oneEach(top)) App(con(top)) else null
        }
        // What was found while another type was open may depend on that one, so only the answer for the first question is kept.
        if (open.isEmpty()) { if (value != null) onlyValues[top] = value else moreValues += top }
        return value
    }

    /** A property that is a part of the values of its class in Viper, with its Kotlin type and its Viper type. */
    private class Kept(val name: String, val type: IrType, val ty: Ty)
    /** The properties of [c] that its values are made of in Viper: those of [Core.fields] whose type has more than one value. The type of every property is checked, also of those that are left out. */
    private fun kept(c: IrClass): List<Kept> = core.fields(c).map { (f, t) -> Kept(f, t, type(t, c)) }.filter { single(it.type) == null }
    /** For the values of the properties that [kept] keeps, the values of all properties in the order of [Core.fields]. */
    private fun spread(c: IrClass, values: List<Ex>): List<Ex> { val rest = values.iterator(); return core.fields(c).map { (_, t) -> single(t) ?: rest.next() } }
    /** The class of the core that the values of [t] are objects of, as the class of its domain. */
    private fun classOf(t: IrType): IrClass? = t.nonNull().classOrNull?.owner?.takeIf { it in core.classes }?.let { top(it) }

    // ---------------------------------------------------------------- terms

    /** A value of [c] with these values of its properties, in the order of [Core.fields]: one for every property, also for those with a type that has one value. */
    fun construct(c: IrClass, values: List<Ex>): Ex { checkSupported(c); core.root(c)?.let { checkSupported(it) }; return built(c, values) }
    /** The same for the text of the types, which is written before [checkSupported] rejects anything. */
    private fun built(c: IrClass, values: List<Ex>): Ex {
        val fields = core.fields(c)
        if (values.size != fields.size) fail(c, "internal error: ${values.size} values for the ${fields.size} properties of ${c.name}")
        return App(con(c), fields.indices.filter { single(fields[it].second) == null }.map { values[it] })
    }
    /** The property [field] of the value [of], which has to be a value of [c]. */
    fun field(c: IrClass, field: String, of: Ex): Ex {
        val type = core.fields(c).firstOrNull { it.first == field }?.second ?: fail(c, "internal error: ${c.name} has no property $field that is a part of its values")
        return single(type) ?: App(fieldName(c, field), of)
    }
    /** The value [of] with another value for one property: what an assignment to the property leaves. */
    fun update(c: IrClass, of: Ex, field: String, value: Ex): Ex = construct(c, core.fields(c).map { (f, _) -> if (f == field) value else field(c, f, of) })
    /** The number of the case, or of the constant, that the value [of] is. */
    fun tag(top: IrClass, of: Ex): Ex = App(tagName(top), of)
    /** The number of a case in its sealed hierarchy. */
    fun tagOf(case: IrClass): Int = core.members(core.root(case)!!).indexOf(case)
    /** `x is Case`, for a value [x] of the hierarchy. */
    fun isCase(case: IrClass, x: Ex): Ex = tag(core.root(case)!!, x) eq num(tagOf(case))
    /** The constants of an enum in the order of their numbers. */
    fun entries(enum: IrClass): List<IrEnumEntry> = enum.declarations.filterIsInstance<IrEnumEntry>()
    /** The value of a constant of an enum. */
    fun constant(entry: IrEnumEntry): Ex { checkSupported(entry.parentAsClass); return App(constantName(entry), emptyList()) }
    /** The `init` conditions of [c] for these values of its properties, one for every property as in [construct]. */
    fun own(c: IrClass, values: List<Ex>): Ex { checkSupported(c); return ownOf(c, values) }
    private fun ownOf(c: IrClass, values: List<Ex>): Ex {
        val fields = core.fields(c)
        if (values.size != fields.size) fail(c, "internal error: ${values.size} values for the ${fields.size} properties of ${c.name}")
        return App(ownName(c), fields.indices.filter { single(fields[it].second) == null }.map { values[it] })
    }
    /** Where Kotlin's library declares a function type, as `library()` says it. */
    private val functionType = Regex("kotlin/Function[0-9]+")

    /**
     * Four kinds of classes are rejected when the problem is written, although the Lean translator has no message for them: for each it
     * writes a problem that is wrong, or one that Lean refuses with an internal error.
     *
     * An enum class that is a case of a sealed hierarchy is one value in the Lean model, whatever the constant, so that proves two
     * different constants equal. An enum class without entries has no value, and the logic of the prover has no type without a value:
     * that every value is one of no constants would prove everything wherever such a value is named, also behind a null check that
     * fails. The conditions of an `init` block of a sealed class would have to hold for the values of every case. And a constructor
     * parameter of a sealed class is given by every case when a value is made: if it is a property, the values of the cases have no
     * place for it, and if its value is calculated (`Shape(10 / a)`), nothing checks the calculation.
     *
     * Four more kinds are rejected because the JVM runs code for them that no check of a proof stands for: an `init` block of an
     * object, an `init` block of an enum class, a property of an enum class with a value of its own, and what stands behind `by`
     * in a class that implements an interface with it. An object and an enum run all of that when the code gets to them for the
     * first time, and a class runs what stands behind `by` whenever an object of it is made. A function that only names the object
     * or a constant, or makes such an object, throws if that code does, and no translator reads the code: the proof of
     * `<Class> (init)` only says what the conditions are, and the checks of a constructor call are written where a constructor is
     * called, which nobody does for an object or a constant. The Lean translator proves such functions.
     *
     * Two more are rejected for the same reason, code that the JVM runs and no translator reads. A computed
     * property that a case of a hierarchy overrides: `s.sides` runs the getter of the case that `s` is, and a call is translated as
     * the call of the one function that the tree names, the getter of the root. With `open val sides: Int get() = 0` in the root and
     * `override val sides: Int get() = 4` in a case, `sidesOf(s) == 0` was proved for every `s`. (The frontend demands that the
     * functions of a core class are final, and does not ask this of the getter of a computed property.) And an enum class that
     * implements an interface: the frontend lets an enum class have any supertype, and the first use of the enum also runs what the
     * JVM runs for the interface, such as the `init` block of its companion. The interface is outside the core, so nobody reads it.
     * The Lean translator proves such functions. A function type of Kotlin's library (`enum class E : (Int) -> Int`) is the one
     * interface that an enum class may implement: it has no code, and the `invoke` of the enum is a function of the core.
     *
     * And one is rejected because its objects are no values: a final class with a `var` as a case of a
     * sealed hierarchy. A value of a hierarchy is what it is made of here, and `==` compares that. Such a class has no `equals`,
     * so the JVM asks whether it is the same object: with `class Cell(var v: Int) : S`, `a == b` was proved for `val a: S = Cell(1)`
     * and `val b: S = Cell(1)`, and it is false. Behind a name of the type of the hierarchy the object could also change, and
     * whoever asks whether a value can change asks for its type, which says no: the frontend counts no hierarchy as mutable for
     * a case, and lets the class pass, although its own message says where a `var` is possible. The words here are that message.
     * The Lean translator proves such functions.
     *
     * The text of the types is written before, in the stage of the types like the Lean translator's, and says nothing about these
     * classes that would be wrong: no tag is in a range of no numbers, and none of these conditions is assumed. But a problem must
     * not be written without this check for every class of the core.
     */
    fun checkSupported(c: IrClass) {
        if (c.kind == ClassKind.ENUM_CLASS && core.root(c) != null) fail(c, "an enum class as a case of a sealed hierarchy is not supported yet; wrap it in a data class")
        if (c.kind == ClassKind.ENUM_CLASS && entries(c).isEmpty()) fail(c, "an enum class without entries is not supported yet")
        if (c.modality == Modality.SEALED && core.requirements(c).isNotEmpty()) fail(c, "an init block in a sealed class is not supported yet; put its checks into the cases")
        if (c.modality == Modality.SEALED && core.fields(c).isNotEmpty()) fail(c, "a constructor parameter of a sealed class is not supported yet; declare the property in every case")
        val init = c.declarations.firstOrNull { it is IrAnonymousInitializer }
        if (c.kind == ClassKind.OBJECT && init != null) fail(init, "an init block in an object is not supported yet; check its conditions in the functions that use the object")
        if (c.kind == ClassKind.ENUM_CLASS && init != null) fail(init, "an init block in an enum class is not supported yet; check its conditions in the functions that use the enum")
        if (c.kind == ClassKind.ENUM_CLASS) core.properties(c).firstOrNull()?.let { fail(it, "a property with a value of its own in an enum class is not supported yet; write it as a computed property or as a function") }
        if (c.declarations.any { it is IrField }) fail(c, "a core class that implements an interface with 'by' is not supported yet")
        c.declarations.filterIsInstance<IrProperty>().firstOrNull { p -> core.isComputed(p) && (c.modality != Modality.FINAL && p.getter!!.modality != Modality.FINAL || p.getter!!.overriddenSymbols.isNotEmpty()) }
            ?.let { fail(it, "${c.name}.${it.name} can be overridden, or overrides a property; a computed property of a core class is not supported yet unless it is final, so use an extension property or a function with 'when'") }
        if (c.kind == ClassKind.ENUM_CLASS) c.superTypes.firstOrNull { it.classOrNull?.owner?.takeUnless { o -> o.isFromJava() }?.library().let { l -> l != "kotlin/Enum" && (l == null || !functionType.matches(l)) } }?.let { fail(c, "an enum class that implements ${it.classFqName?.shortName() ?: "an interface"} is not supported yet: what the JVM runs for an interface from outside the core is not checked") }
        if (core.root(c) != null && (core.isPlain(c) || core.isMutable(c))) core.properties(c).firstOrNull { it.isVar }.let { p ->
            fail(p ?: c, if (p != null) "'var ${p.name}' is only possible in final classes that are not part of a sealed hierarchy" else "${c.name} is a case of a sealed hierarchy and no data class: '==' on its objects asks whether they are the same object, which is not supported")
        }
    }
    private fun isSome(o: Ex): Ex = App("isSome", o)
    private fun get(o: Ex): Ex = App("get", o)

    // ---------------------------------------------------------------- types

    /**
     * The Viper type of the values of [t]. It accepts what the Lean translator accepts, and fails for everything else with its words,
     * at [at]. A case of a sealed hierarchy has the type of the whole hierarchy; that a value is this case is part of [invariant].
     */
    fun type(t: IrType, at: IrElement): Ty = when {
        t.isNullable() && !t.isNullableNothing() -> Ty.opt(type(t.nonNull(), at))
        t.isInt() -> Ty.I32
        t.isLong() -> Ty.I64
        t.isBoolean() -> Ty.BOOL
        t.isUnit() -> Ty.UNIT
        t.isFunctionType() -> core.functionParts(t, at).let { ts -> Ty.fn(ts.dropLast(1).map { type(it, at) }, type(ts.last(), at)) }
        t.isString() -> Ty.STRING // only equality and literals
        else -> {
            val c = t.classOrNull?.owner ?: fail(at, "type ${t.render()} is outside the core subset")
            if (c !in core.classes) fail(at, "type ${t.render()} is not a core type (core data consists of core classes, Int, Long, Boolean and String)")
            if (c.typeParameters.isNotEmpty()) fail(at, "generic type ${t.render()} is not supported yet")
            Ty(name(top(c)))
        }
    }

    // ---------------------------------------------------------------- invariants

    /** The types whose values have a class invariant: a class with `init` conditions, with a case of a hierarchy or a function as a property, or with a part of such a type. */
    val invariantTypes: Set<IrClass> by lazy {
        val found = core.classes.filter { c -> core.requirements(c).isNotEmpty() || core.fields(c).any { (_, t) -> caseOf(t) != null || t.isFunctionType() } }.map { top(it) }.toMutableSet()
        do {
            val more = core.classes.filter { c -> top(c) !in found && core.fields(c).any { (_, t) -> t.nonNull().classOrNull?.owner?.let { top(it) in found } == true } }.map { top(it) }
            found += more
        } while (more.isNotEmpty())
        found
    }
    /** The case that a type such as `Placed` stands for. In Viper its values have the type of the whole hierarchy. */
    private fun caseOf(t: IrType): IrClass? = t.nonNull().classOrNull?.owner?.takeIf { core.root(it) != null }
    /** Does a value of the type contain values of the type, as a property of one of its classes or as what a function in it is about? */
    private fun containsItself(top: IrClass): Boolean = core.members(top).any { m -> core.fields(m).any { (_, t) -> core.mentions(t).any { top(it) == top } } }

    /**
     * What every existing value [x] of type [t] satisfies, or null if there is nothing to say: the class invariant, for a type that is one
     * case of a hierarchy also that it is this case, for a function that it returns for all arguments that satisfy theirs with a result
     * that satisfies its own. `null` satisfies everything. [names] are those of the method or axiom that the result is written in.
     */
    fun invariant(t: IrType, x: Ex, names: Names): Ex? {
        val one = onlyOf(t)
        fun present(claim: (Ex) -> Ex): Ex = if (t.isNullable()) isSome(x) implies claim(one ?: get(x)) else claim(one ?: x)
        if (t.isFunctionType()) { val ts = core.functionParts(t, null); return present { returns(it, ts, names) } }
        caseOf(t)?.let { c -> return present { isCase(c, it) and if (top(c) in invariantTypes) App(invName(top(c)), it) else TRUE } }
        val c = classOf(t) ?: return null
        if (c !in invariantTypes) return null
        return present { App(invName(c), it) }
    }

    /** A function value [f] with parameter types and result type [ts] returns, for all arguments that satisfy the invariants of their types, a result that satisfies its own. */
    private fun returns(f: Ex, ts: List<IrType>, names: Names): Ex {
        val n = ts.size - 1; val variables = mutableListOf<Pair<String, Ty>>(); val given = mutableListOf<Ex>()
        for ((i, t) in ts.dropLast(1).withIndex()) {
            val v = names.bound("abc"[i].toString())
            invariant(t, Var(v), names)?.let { given += it }
            variables += v to type(t, core.files[0])
        }
        val arguments = listOf(f) + variables.map { Var(it.first) }
        val ok = App("app$n\$ok", arguments); val value = App("app$n\$val", arguments)
        val result = invariant(ts.last(), value, names) ?: TRUE.also { type(ts.last(), core.files[0]) }
        val claim = all(given) implies (ok and result)
        return if (variables.isEmpty()) claim else Forall(variables, listOf(listOf(ok), listOf(value)), claim)
    }

    // ---------------------------------------------------------------- equality and size

    /**
     * `a == b` for two values of type [t]. Two values of a type that has one value are equal, and with `null` as one more value they
     * are equal if both are `null` or neither is: see [single]. Other values of a domain are equal if their parts are. For an enum the
     * numbers of the constants are compared, and for a case without properties the number of the case, because the prover knows all
     * values of such a type only through these numbers.
     */
    fun equal(t: IrType, a: Ex, b: Ex): Ex {
        if (onlyOf(t) != null) return if (t.isNullable()) isSome(a) eq isSome(b) else TRUE
        val top = classOf(t) ?: return a eq b
        if (top.kind == ClassKind.ENUM_CLASS) {
            return if (!t.isNullable()) tag(top, a) eq tag(top, b) else (isSome(a) eq isSome(b)) and (isSome(a) implies (tag(top, get(a)) eq tag(top, get(b))))
        }
        if (top.modality == Modality.SEALED && !t.isNullable()) {
            literal(top, b)?.let { return isCase(it, a) }
            literal(top, a)?.let { return isCase(it, b) }
        }
        return a eq b
    }
    /** The case without a property of its own that [e] is the value of, if it is written as one. */
    private fun literal(top: IrClass, e: Ex): IrClass? {
        val value = if (e is Mark) e.of else e
        if (value !is App || value.args.isNotEmpty() || value.type != null) return null
        return core.members(top).firstOrNull { it.kind != ClassKind.ENUM_CLASS && con(it) == value.function && core.fields(it).all { (_, t) -> single(t) != null } }
    }

    /**
     * The size of an object [x] of type [t], for `decreases { x }`: a number that is not negative. Null if [t] is no class of the core.
     * What is known about it is written with the types, see `sizes` below; for an enum, and for a class that contains no object, it
     * is nothing that makes one value smaller than another, so such a measure is a claim that fails.
     */
    fun size(t: IrType, x: Ex): Ex? {
        val top = classOf(t) ?: return null
        return if (t.isNullable()) App(osizeName(top), x) else App(sizeName(top), single(t) ?: x)
    }

    // ---------------------------------------------------------------- strings

    /** The number of every different string of the program, in the order in which they were first written. Only asked by the text. */
    private val strings = LinkedHashMap<String, Int>()
    /**
     * The value of a string: one number for every different text, never one for every place where a string is written. [text] is
     * the string as Kotlin has it, behind its escapes and what the compiler puts together from constants, so `"ab"` and a `const val`
     * with that text are one value. All that the prelude says about strings is that different numbers are different strings, which
     * is right for exactly this numbering: with a number for every place, two strings with the same text would be proved different.
     */
    fun string(text: String): Ex = App("str", num(strings.getOrPut(text) { strings.size + 1 }))

    // ---------------------------------------------------------------- what a recursion over the size of an object asks

    /** The class of the objects of type [t], if one of them can contain another one of the same class. Only over the size of such an object can a function be recursive. */
    fun containing(t: IrType): IrClass? = classOf(t)?.takeIf { containsItself(it) }

    /**
     * The values of type [t] that are written without a part: `null`, and every case of a hierarchy whose values have no property
     * of their own. These are the values at which the code never puts a mark (see `Mark`), because it builds nothing there.
     */
    fun constants(t: IrType, at: IrElement): List<Ex> {
        val top = classOf(t) ?: return emptyList()
        val none = if (t.isNullable()) listOf(App("nul", emptyList(), type(t, at))) else emptyList()
        if (top.modality != Modality.SEALED) return none
        return none + core.members(top).filter { it.modality != Modality.SEALED && it.kind != ClassKind.ENUM_CLASS && kept(it).isEmpty() }.map { App(con(it)) }
    }

    // ---------------------------------------------------------------- the text of the types

    /** One Viper domain as text. What its axioms say is printed from expression trees, and every name that it declares has its owner in [owners]. */
    private inner class Domain(private val name: String, private val about: String, of: IrClass, what: String) {
        private val lines = mutableListOf<String>()
        init { claim(name, of, what) }
        val isEmpty get() = lines.isEmpty()
        /** Declares a function, which is [what] of the class [of]. */
        fun function(name: String, parameters: List<Pair<String, Ty>>, result: Ty, of: IrClass, what: String) {
            val names = Names()
            lines += "  function ${claim(name, of, what)}(${parameters.joinToString(", ") { (n, t) -> "${names.bound(n)}: $t" }}): $result"
        }
        /** Writes an axiom about the class [of]. Its name is that of the class and the part [what] behind `ax$`. */
        fun axiom(of: IrClass, what: String, says: Ex) { lines += "  axiom ${claim(part(name(of), "ax\$$what"), of, "the axiom '$what'")} { ${says.text()} }" }
        fun text() = "// ${plain(about)}\ndomain $name {\n${lines.joinToString("") { "$it\n" }}}\n\n"
    }

    /** The claim for all values of [variables]; one that is not about any variable is written as it is. */
    private fun forAll(variables: List<Pair<String, Ty>>, triggers: List<Ex>, claim: Ex): Ex =
        if (variables.isEmpty()) claim else Forall(variables, triggers.map { listOf(it) }, claim)
    /** The claim for every value [x] of a type, used wherever the prover meets one of the [triggers]. */
    private fun forEvery(x: Var, type: Ty, triggers: List<Ex>, claim: Ex): Ex = forAll(listOf(x.name to type), triggers, claim)
    private fun inv(top: IrClass, x: Ex): Ex = App(invName(top), x)

    /**
     * The invariant of [x] as one more thing that shows the prover what [x] is made of, for a type that does not contain itself. A
     * value that is only known by name has an invariant that nothing would look into otherwise: a function that gets a value of a
     * class which no value can be of could not be proved, though nobody can call it. For a type that contains itself this would go on
     * without an end: the invariant of a value names the invariant of the value in it, and that one would be looked into as well.
     */
    private fun known(top: IrClass, x: Ex): List<Ex> = if (top in invariantTypes && !containsItself(top)) listOf(inv(top, x)) else emptyList()

    /**
     * Does a value of the type [t] need a value of the hierarchy [c] before it can be made? A case of [c] with a property of such a type
     * is no case to start from, and a hierarchy without a case to start from has no values: its axioms would say that every value is
     * larger than another one and none is smaller than 0, which cannot both be. (Silicon did not find that contradiction in the one
     * program that was tried without this rule; nothing says that it never does.)
     *
     * Asked from the types, not from their text. A property that may be `null` needs nothing: `N(null)` is a value of
     * `data class N(val next: S?) : S()`, as `Node(null)` is one of a class `Node(val next: Node?)` that stands alone. A class outside
     * of the hierarchy cannot need it: it would be made of [c] and [c] of it, and that is refused before this is asked. So is a
     * function that takes or returns the hierarchy (`Core.checkClass`, the first thing that `emitTypes` does).
     */
    private fun needs(c: IrClass, t: IrType): Boolean = !t.isNullable() && t.classOrNull?.owner.let { it != null && it in core.classes && top(it) == c }

    /**
     * The domains of all types, each after those it is made of, and for a type whose invariant calls no function the invariant behind it.
     * The checks are those of the Lean translator, in its order, so that the first thing it rejects is the first thing rejected here.
     */
    fun emitTypes(): String = buildString {
        core.classes.forEach { core.checkClass(it) }
        val tops = core.classes.filter { core.root(it) == null }
        fun deps(c: IrClass): Set<IrClass> = (if (c.modality == Modality.SEALED) c.sealedSubclasses.map { it.owner } else listOf(c))
            .flatMap { core.fields(it) }.flatMap { core.mentions(it.second) }.map { core.root(it) ?: it }.toSet() - c
        for (c in topo(tops, ::deps) { fail(it, "mutually recursive core types are not supported yet") }) {
            when {
                c.kind == ClassKind.ENUM_CLASS -> append(enumeration(c))
                c.modality == Modality.SEALED -> {
                    val subs = c.sealedSubclasses.map { it.owner }
                    subs.firstOrNull { it.modality == Modality.SEALED }?.let { fail(it, "nested sealed hierarchies are not supported yet") }
                    val cases = subs.map { it to kept(it) }
                    // The Lean translator decides this by looking for the name of the hierarchy in the text of each type, and so did this:
                    // the name `S` is in the name `Shape`, and a hierarchy `S` whose cases have a `Shape` was refused. See `needs`.
                    if (subs.none { s -> core.fields(s).none { needs(c, it.second) } }) fail(c, "${c.name} has no case to start from")
                    append(hierarchy(c, cases))
                }
                else -> {
                    core.fields(c).firstOrNull { (_, t) -> !t.isNullable() && t.classOrNull?.owner == c }?.let {
                        fail(c, "${c.name}.${it.first} always needs another ${c.name}, so no object can be created; make it nullable")
                    }
                    append(structure(c, kept(c)))
                }
            }
            if (c !in core.late) append(invariants(c))
        }
    }

    /**
     * An enum: its constants, and that every value is one of them. For an enum without constants that is not said: no value could be
     * one of them, and the prover has a value of every type. Such an enum never reaches a problem, see [checkSupported].
     */
    private fun enumeration(c: IrClass): String {
        val n = name(c); val t = Ty(n); val entries = entries(c); val d = Domain(n, "enum class ${c.kotlinFqName.asString()}", c, "the domain")
        for (e in entries) d.function(constantName(e), emptyList(), t, c, "the constant '${e.name.asString()}'")
        d.function(tagName(c), listOf("x" to t), Ty.INT, c, "the number of a constant")
        d.function(ofName(c), listOf("i" to Ty.INT), t, c, "the constant with a number")
        if (c in invariantTypes) d.function(invName(c), listOf("x" to t), Ty.BOOL, c, "the invariant")
        if (entries.isNotEmpty()) {
            d.axiom(c, "tags", all(entries.mapIndexed { i, e -> tag(c, App(constantName(e))) eq num(i) }))
            val x = Var(Names().bound("x")); val known = between(BigInteger.ZERO, tag(c, x), BigInteger.valueOf(entries.size - 1L))
            d.axiom(c, "all", forEvery(x, t, listOf(tag(c, x)), known and (App(ofName(c), tag(c, x)) eq x)))
        }
        sizes(d, c, emptyList())
        return d.text()
    }

    /**
     * A class that is no case of a hierarchy: one function that makes a value, and one for each property that is a part of it. A value
     * is nothing but these properties. A class without such a property has one value, and nothing is said about it.
     */
    private fun structure(c: IrClass, fs: List<Kept>): String {
        val n = name(c); val t = Ty(n); val d = Domain(n, "class ${c.kotlinFqName.asString()}", c, "the domain")
        d.function(con(c), fs.map { it.name to it.ty }, t, c, "the constructor")
        for (f in fs) d.function(fieldName(c, f.name), listOf("x" to t), f.ty, c, "the property '${f.name}'")
        if (c in invariantTypes) d.function(invName(c), listOf("x" to t), Ty.BOOL, c, "the invariant")
        if (fs.isNotEmpty()) {
            val names = Names(); val vs = fs.map { names.bound(it.name) to it.ty }; val made = App(con(c), vs.map { Var(it.first) })
            d.axiom(c, "fields", forAll(vs, listOf(made), all(fs.mapIndexed { i, f -> App(fieldName(c, f.name), made) eq Var(vs[i].first) })))
            val x = Var(Names().bound("x")); val parts = fs.map { App(fieldName(c, it.name), x) }
            d.axiom(c, "same", forEvery(x, t, parts + known(c, x), App(con(c), parts) eq x))
        }
        sizes(d, c, listOf(c to fs))
        return d.text()
    }

    /**
     * A sealed hierarchy: one domain for all cases. The tag says which case a value is, and the properties of a case say something
     * only about its values: read from a value of another case, a property is some value of its type and nothing more.
     *
     * That a value of a case is made of its properties is used where one of them is read, and where the tag of the value is named.
     * Not by the tag for a case with a property of the type of a case of the same hierarchy, such as `Pair(val first: Num)`: the
     * invariant of a value of it names the tag of that part, the tag would show what the part is made of, among it such a value
     * again, and so on without an end. Z3's filter for what matters hides most of this; without the filter a program with such a
     * hierarchy never ended.
     */
    private fun hierarchy(c: IrClass, cases: List<Pair<IrClass, List<Kept>>>): String {
        val n = name(c); val t = Ty(n); val d = Domain(n, "sealed ${c.kotlinFqName.asString()}", c, "the domain")
        d.function(tagName(c), listOf("x" to t), Ty.INT, c, "the number of a case")
        for ((s, fs) in cases) {
            d.function(con(s), fs.map { it.name to it.ty }, t, s, "the constructor")
            for (f in fs) d.function(fieldName(s, f.name), listOf("x" to t), f.ty, s, "the property '${f.name}'")
        }
        if (c in invariantTypes) d.function(invName(c), listOf("x" to t), Ty.BOOL, c, "the invariant")
        val any = Var(Names().bound("x"))
        d.axiom(c, "tags", forEvery(any, t, listOf(tag(c, any)) + known(c, any), between(BigInteger.ZERO, tag(c, any), BigInteger.valueOf(cases.size - 1L))))
        for ((k, case) in cases.withIndex()) {
            val (s, fs) = case
            val names = Names(); val vs = fs.map { names.bound(it.name) to it.ty }; val made = App(con(s), vs.map { Var(it.first) })
            d.axiom(s, "fields", forAll(vs, listOf(made), all(listOf(tag(c, made) eq num(k)) + fs.mapIndexed { i, f -> App(fieldName(s, f.name), made) eq Var(vs[i].first) })))
            val x = Var(Names().bound("x")); val parts = fs.map { App(fieldName(s, it.name), x) }; val same = (tag(c, x) eq num(k)) implies (App(con(s), parts) eq x)
            // The values of an enum class that is a case are its constants, not one value: see [checkSupported].
            if (s.kind != ClassKind.ENUM_CLASS) d.axiom(s, "same", forEvery(x, t, (if (byTag(c, s)) listOf(tag(c, x)) else emptyList()) + parts, same))
        }
        sizes(d, c, cases)
        return d.text()
    }

    /** Does the tag of a value show the prover what a value of the case [s] of the hierarchy [top] is made of? See [hierarchy]. */
    private fun byTag(top: IrClass, s: IrClass): Boolean = kept(s).isEmpty() || core.fields(s).none { (_, type) -> caseOf(type)?.let { core.root(it) == top } == true }

    /**
     * The size of a value, for `decreases { object }`: not negative, for `null` 0 and for any other nullable value one more than the
     * value in it. All that is said is true for one function: 1 for the object itself and the sizes of the objects that are its
     * properties, where numbers, truth values, strings, functions and constants of enums count nothing. Lean's own size counts numbers
     * by their value and every other part with 1, so it orders values differently where only such parts differ.
     *
     * A value that is made has this size exactly. For a class that contains itself, only two bounds are said: it is at least 1 and its
     * parts of its own type, and at most that and its other objects. Lean knows the size of such a value exactly where it is made,
     * but of a value that is only known by name just that it is larger than its parts of its own type; here every value is known to
     * be made of its properties, so the exact size would be known for both, and more measures would be accepted than Lean accepts.
     * Where a part of the own type is read, the value is larger than the part: for a hierarchy only if the value is the case that
     * has the property, because the property of another case is some value that nothing is known about.
     */
    private fun sizes(d: Domain, top: IrClass, members: List<Pair<IrClass, List<Kept>>>) {
        val n = name(top); val t = Ty(n)
        fun size(x: Ex): Ex = App(sizeName(top), x)
        fun osize(o: Ex): Ex = App(osizeName(top), o)
        d.function(sizeName(top), listOf("x" to t), Ty.INT, top, "the size")
        d.function(osizeName(top), listOf("o" to Ty.opt(t)), Ty.INT, top, "the size of a nullable value")
        val any = Var(Names().bound("x")); val o = Var(Names().bound("o"))
        d.axiom(top, "size", forEvery(any, t, listOf(size(any)), Op(Bin.LE, num(0), size(any))))
        d.axiom(top, "osize", forEvery(o, Ty.opt(t), listOf(osize(o)), osize(o) eq Cond(isSome(o), Op(Bin.ADD, num(1), size(get(o))), num(0))))
        /** What a property adds to the size of the value: the size of the object in it, of its own type. */
        fun counted(f: Kept, value: Ex): Ex? {
            val of = classOf(f.type)?.takeIf { it.kind != ClassKind.ENUM_CLASS } ?: return null
            return App(if (f.type.isNullable()) osizeName(of) else sizeName(of), value)
        }
        fun inside(f: Kept): Boolean = classOf(f.type) == top
        fun sum(parts: List<Ex>): Ex = parts.fold(num(1)) { sum, s -> Op(Bin.ADD, sum, s) }
        val bounds = core.isNested(top)
        for ((m, fs) in members) {
            if (m.kind == ClassKind.ENUM_CLASS) continue
            val names = Names(); val vs = fs.map { names.bound(it.name) to it.ty }; val made = App(con(m), vs.map { Var(it.first) })
            val objects = fs.indices.mapNotNull { counted(fs[it], Var(vs[it].first)) }; val inner = fs.indices.filter { inside(fs[it]) }.mapNotNull { counted(fs[it], Var(vs[it].first)) }
            val claim = if (!bounds || objects.size == inner.size) size(made) eq sum(objects) else Op(Bin.LE, sum(inner), size(made)) and Op(Bin.LE, size(made), sum(objects))
            d.axiom(m, "size\$mk", forAll(vs, listOf(made), claim))
            for (f in fs) {
                if (!inside(f)) continue
                val x = Var(Names().bound("x")); val read = App(fieldName(m, f.name), x); val smaller = Op(Bin.LT, counted(f, read)!!, size(x))
                d.axiom(m, "size\$f\$" + Names.safe(f.name), forEvery(x, t, listOf(read), if (top.modality == Modality.SEALED) isCase(m, x) implies smaller else smaller))
            }
        }
    }

    // ---------------------------------------------------------------- the text of the invariants

    /**
     * The invariant of a type whose `init` conditions call functions: [emitTypes] leaves it out, because the Lean translator can only
     * write it behind these functions. [about] runs what is written about one class of the type, so that the caller can report what
     * fails there at the place of that class: the cases of a hierarchy can be in other files than their parent.
     */
    fun lateInvariant(top: IrClass, about: (IrClass, () -> Unit) -> Unit): String = invariants(top, about)

    /**
     * `$$own` for every class of [top] with `init` conditions, and what `$$inv` is if the type has an invariant: one equation for each
     * way to make a value, used wherever such a value is written. The function `$$inv` itself is declared with the type. Empty if
     * there is neither.
     */
    private fun invariants(top: IrClass, about: (IrClass, () -> Unit) -> Unit = { _, write -> write() }): String {
        val members = core.members(top); val n = name(top); val t = Ty(n)
        val d = Domain(part(n, "invariant"), "the class invariant of ${top.kotlinFqName.asString()}: what its init blocks demand, and those of its parts", top, "the domain of the invariant")
        for (c in members) if (core.requirements(c).isNotEmpty()) about(c) {
            val fs = kept(c)
            d.function(ownName(c), fs.map { it.name to it.ty }, Ty.BOOL, c, "the init conditions")
            initConditions?.let { conditions ->
                val names = Names(); val vs = fs.map { names.bound(it.name) to it.ty }; val values = vs.map { Var(it.first) }; val own = App(ownName(c), values)
                d.axiom(c, "own", forAll(vs, listOf(own), own eq conditions.of(c, spread(c, values), names)))
            }
        }
        if (top !in invariantTypes) return if (d.isEmpty) "" else d.text()
        /** What the invariant of a value of [c] with these [values] of all its properties is. */
        fun body(c: IrClass, values: List<Ex>, names: Names): Ex {
            val own = if (core.requirements(c).isEmpty()) emptyList() else listOf(ownOf(c, values))
            fun claim(type: IrType, v: Ex): Ex? = caseOf(type)?.takeIf { core.root(it) == top }?.let {
                if (type.isNullable()) fail(c, "a nullable property with the type of one case of its own hierarchy is not supported yet")
                isCase(it, v) and inv(top, v)
            } ?: invariant(type, v, names)
            return all(own + core.fields(c).mapIndexedNotNull { i, (_, type) -> claim(type, values[i]) })
        }
        /** The invariant of a value of [c] that is made from its properties. */
        fun equation(c: IrClass): Ex {
            val names = Names(); val vs = kept(c).map { names.bound(it.name) to it.ty }; val values = vs.map { Var(it.first) }; val made = App(con(c), values)
            return forAll(vs, listOf(made), inv(top, made) eq body(c, spread(c, values), names))
        }
        when {
            core.isNested(top) -> about(top) {
                val equation = equation(top)
                if (core.hasFunctions(top.defaultType)) fail(top, "a class that contains itself cannot also contain functions")
                d.axiom(top, "inv", equation)
            }
            // The values of an enum are not made from anything, so the invariant is the same for all of them.
            top.kind == ClassKind.ENUM_CLASS -> about(top) {
                val names = Names(); val x = Var(names.bound("x"))
                d.axiom(top, "inv", forEvery(x, t, listOf(inv(top, x)), inv(top, x) eq body(top, emptyList(), names)))
            }
            top.modality != Modality.SEALED -> about(top) { d.axiom(top, "inv", equation(top)) }
            else -> for (c in members) about(c) { d.axiom(c, "inv", equation(c)) }
        }
        return d.text()
    }

    // ---------------------------------------------------------------- nets

    /**
     * For every type of the core, and for a sealed hierarchy for every case, a method that must not be able to prove `false`: it gets
     * a value of the type that is only known by name, assumes which case it is and nothing else, never the invariant, and writes down
     * what the model says about such a value: its properties, also those of the other cases, its tag, its sizes, its invariant, the
     * value made again from its properties, the nullable form and what that gives back. For each property of the same type it does the
     * same once more; of an object of another type in it, it names tag, size and invariant, which is where the types meet.
     *
     * A value of every case exists, so if the claim at the end is proved, the axioms contradict themselves for a kind of value, and
     * nothing that is proved with them means anything: the checker reports that instead of the proofs. A method without a value
     * cannot find this, because most axioms are only used where the prover sees a term that they are about. The net finds a
     * contradiction only among the terms that it writes, so it is a second line behind the rule that every axiom keeps.
     *
     * What a property of another case gives is no part of the value, just some value of its type. About such a one, and about what a
     * nullable value gives that may be `null`, the net of a hierarchy writes less: what is said about it as a whole, and its
     * properties only for the cases where its tag does not show the prover what it is made of ([byTag]). Written in full for every
     * property of every case, the nets of a hierarchy grow with the third power of the number of its cases.
     *
     * [about] runs the writing of the net of one class, as in [lateInvariant]: a net fails only by a mistake of the translator, and
     * the caller reports that at the class, which can be in another file than its parent.
     */
    fun nets(about: (IrClass, () -> Method) -> Method? = { _, write -> write() }): List<Method> = core.classes.filter { core.root(it) == null }.flatMap { top ->
        if (top.modality == Modality.SEALED) core.members(top).mapNotNull { case -> about(case) { net(top, case) } } else listOfNotNull(about(top) { net(top, null) })
    }

    private fun net(top: IrClass, case: IrClass?): Method {
        val of = case ?: top; val names = Names(); val body = ArrayList<St>(); val t = Ty(name(top))
        val x = names.local("x"); val o = names.local("o")
        fun keep(type: Ty, value: Ex): Ex { val name = names.temp(); body += Local(name, type, value); return Var(name) }
        /**
         * What a value [v] of the type says about itself. [depth] 2: and what its properties of the same type say, 1: without that,
         * 0: only what is said about [v] as a whole, and its properties for the cases where its tag does not show what it is made of.
         */
        fun use(v: Ex, depth: Int) {
            keep(Ty.INT, App(sizeName(top), v))
            val some = keep(Ty.opt(t), App("some", v))
            keep(Ty.BOOL, isSome(some)); keep(t, get(some)); keep(Ty.INT, App(osizeName(top), some))
            if (top in invariantTypes) keep(Ty.BOOL, inv(top, v))
            if (top.kind == ClassKind.ENUM_CLASS) { keep(t, App(ofName(top), keep(Ty.INT, tag(top, v)))); return }
            if (top.modality == Modality.SEALED) keep(Ty.INT, tag(top, v))
            for (m in core.members(top)) {
                if (m.kind == ClassKind.ENUM_CLASS || depth == 0 && byTag(top, m)) continue
                val fs = kept(m); val parts = fs.map { keep(it.ty, App(fieldName(m, it.name), v)) }
                if (depth == 0) continue
                val again = keep(t, App(con(m), parts))
                keep(Ty.INT, App(sizeName(top), again))
                if (top.modality == Modality.SEALED) keep(Ty.INT, tag(top, again))
                if (top in invariantTypes) keep(Ty.BOOL, inv(top, again))
                if (core.requirements(m).isNotEmpty()) keep(Ty.BOOL, App(ownName(m), parts))
                for ((i, f) in fs.withIndex()) {
                    val part = classOf(f.type) ?: continue; val pt = Ty(name(part))
                    val inner = if (f.type.isNullable()) { keep(Ty.BOOL, isSome(parts[i])); keep(Ty.INT, App(osizeName(part), parts[i])); keep(pt, get(parts[i])) } else parts[i]
                    // A property of the case that the value is, or of a class that is no case, is a part of the value.
                    if (part == top) { if (depth == 2) use(inner, if (case == null || m == case) 1 else 0); continue }
                    keep(Ty.INT, App(sizeName(part), inner))
                    if (part.kind == ClassKind.ENUM_CLASS || part.modality == Modality.SEALED) keep(Ty.INT, tag(part, inner))
                    if (part in invariantTypes) keep(Ty.BOOL, inv(part, inner))
                }
            }
        }
        use(Var(x), 2)
        // A nullable value that is only known by name. What `get` gives for it is a value of the type as well, also if it is `null`.
        keep(Ty.BOOL, isSome(Var(o))); keep(Ty.INT, App(osizeName(top), Var(o)))
        use(keep(t, get(Var(o))), if (case == null) 1 else 0)
        val file = of.file; val offset = of.startOffset.coerceAtLeast(0)
        body += Unreachable(Spot(plain(core.label(file)), file.fileEntry.getLineNumber(offset) + 1, file.fileEntry.getColumnNumber(offset) + 1), "what is said about the values of this type contradicts itself")
        val assumed = if (case != null) listOf<St>(Assume(isCase(case, Var(x)))) else emptyList()
        return Method(claim(netName(of), of, "the net"), listOf(x to t, o to Ty.opt(t)), assumed, body, emptyList())
    }
}
