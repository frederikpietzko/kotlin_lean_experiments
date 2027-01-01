package korrekt.viper.translator

import java.math.BigInteger

/*
 * Viper as a tree: the pure expressions that the translator writes. The text of a program is printed from trees and never made by cutting
 * and joining strings, so that one translation of a piece of Kotlin can be used twice: as code with checks, and as a fact about a function.
 * Every expression is total: no Viper function with a precondition, no field, no division outside of the prelude.
 */

/** A Viper type: `Int`, `Bool`, a domain such as `I32`, or a domain with arguments such as `Opt[I32]`. */
data class Ty(val name: String, val args: List<Ty> = emptyList()) {
    override fun toString() = if (args.isEmpty()) name else "$name[${args.joinToString(", ")}]"

    companion object {
        /** Viper's own numbers, without bounds: what the arithmetic is done in. */
        val INT = Ty("Int")
        val BOOL = Ty("Bool")
        /** Kotlin's `Int` and `Long`: the prelude's domains. */
        val I32 = Ty("I32")
        val I64 = Ty("I64")
        val UNIT = Ty("KUnit")
        val STRING = Ty("KString")
        fun opt(of: Ty) = Ty("Opt", listOf(of))
        /** A function value with up to three parameters. */
        fun fn(parameters: List<Ty>, result: Ty) = Ty("Fn${parameters.size}", parameters + result)
    }
}

/** What is known about a call of a core function: whether it returns, what it returns, and what a parameter that it changes is afterwards. */
sealed class Part {
    object Ok : Part() { override fun toString() = "ok" }
    object Val : Part() { override fun toString() = "val" }
    data class Out(val parameter: String) : Part() { override fun toString() = "out\$$parameter" }
}

/** The levels of a core function in facts. Code is written at [TOP]; a fact about one level only mentions lower ones, so it cannot feed itself. */
object Level { const val TOP = 2; const val MIDDLE = 1; const val BOTTOM = 0 }

/**
 * The name of the Viper function for a [part] of the core function with the Viper name [function] at a [level]: `f$$ok`, `f$$val$1`,
 * `f$$out$p$0`. A name from Kotlin has no `$` when it is made safe, so no two of these are the same.
 */
fun coreName(function: String, part: Part, level: Int): String = "$function\$\$$part" + when (level) { Level.TOP -> ""; Level.MIDDLE -> "\$1"; Level.BOTTOM -> "\$0"; else -> throw IllegalArgumentException("level $level") }

enum class Bin(val text: String) { ADD("+"), SUB("-"), MUL("*"), EQ("=="), NE("!="), LT("<"), LE("<="), GT(">"), GE(">="), AND("&&"), OR("||"), IMPLIES("==>") }

sealed class Ex {
    /** The Viper text. Every operation is in parentheses, so no rule of precedence can change what is meant. */
    fun text(): String = StringBuilder().also { write(it) }.toString()
    /** The Viper text as well. Final, because a data class writes a `toString` of its own over one that it is allowed to replace. */
    final override fun toString() = text()

    internal fun write(to: StringBuilder) {
        fun list(items: List<Ex>) { items.forEachIndexed { i, e -> if (i > 0) to.append(", "); e.write(to) } }
        when (this) {
            is Var -> to.append(name)
            is Num -> if (value.signum() < 0) to.append('(').append(value).append(')') else to.append(value)
            is Truth -> to.append(value)
            is App -> { if (type != null) to.append('('); to.append(function).append('('); list(args); to.append(')'); if (type != null) to.append(": ").append(type).append(')') }
            is Core -> { to.append(coreName(function, part, level)).append('('); list(args); to.append(')') }
            is Mark -> { to.append("lit\$("); of.write(to); to.append(')') }
            is Op -> { to.append('('); left.write(to); to.append(' ').append(op.text).append(' '); right.write(to); to.append(')') }
            is Not -> { to.append("!("); of.write(to); to.append(')') }
            is Cond -> { to.append('('); test.write(to); to.append(" ? "); then.write(to); to.append(" : "); otherwise.write(to); to.append(')') }
            is Let -> { to.append("(let ").append(name).append(" == ("); value.write(to); to.append(") in "); body.write(to); to.append(')') }
            is Forall -> {
                to.append("(forall ").append(variables.joinToString(", ") { (n, t) -> "$n: $t" }).append(" :: ")
                for (t in triggers) { to.append("{ "); list(t); to.append(" } ") }
                body.write(to); to.append(')')
            }
        }
    }
}

data class Var(val name: String) : Ex()
/** A number of Viper's unbounded `Int`. */
data class Num(val value: BigInteger) : Ex() { constructor(value: Long) : this(BigInteger.valueOf(value)) }
data class Truth(val value: Boolean) : Ex()
/** A function of the prelude or of a generated domain. [type] is written behind it, as in `(nul(): Opt[I32])`: needed when the arguments do not say which type is meant. */
data class App(val function: String, val args: List<Ex> = emptyList(), val type: Ty? = null) : Ex() { constructor(function: String, vararg args: Ex) : this(function, args.toList()) }
/** A [part] of a call of the core function with the Viper name [function], at a [level]. */
data class Core(val function: String, val part: Part, val level: Int, val args: List<Ex>) : Ex()
/** `lit$(of)`: the same value, marked as one that the text of the function being proved builds. Only in the body of a method, never in a fact. */
data class Mark(val of: Ex) : Ex()
data class Op(val op: Bin, val left: Ex, val right: Ex) : Ex()
data class Not(val of: Ex) : Ex()
data class Cond(val test: Ex, val then: Ex, val otherwise: Ex) : Ex()
data class Let(val name: String, val value: Ex, val body: Ex) : Ex()
/** Each of the [triggers] is a list of function applications that together mention every one of the [variables]. A quantifier without a trigger is never written. */
data class Forall(val variables: List<Pair<String, Ty>>, val triggers: List<List<Ex>>, val body: Ex) : Ex() {
    init {
        require(variables.isNotEmpty() && triggers.isNotEmpty()) { "a quantifier needs variables and triggers" }
        for (t in triggers) { val seen = t.flatMap { it.free() }.toSet(); require(variables.all { it.first in seen }) { "the trigger ${t.joinToString()} does not mention every variable of ${variables.map { it.first }}" } }
    }
}

val TRUE = Truth(true)
val FALSE = Truth(false)
fun num(value: Int): Ex = Num(value.toLong())
infix fun Ex.eq(other: Ex): Ex = Op(Bin.EQ, this, other)
infix fun Ex.ne(other: Ex): Ex = Op(Bin.NE, this, other)
infix fun Ex.and(other: Ex): Ex = if (this == TRUE) other else if (other == TRUE) this else Op(Bin.AND, this, other)
infix fun Ex.implies(other: Ex): Ex = if (this == TRUE) other else Op(Bin.IMPLIES, this, other)
/** All of them; `true` for none. */
fun all(parts: List<Ex>): Ex = parts.fold(TRUE as Ex) { a, b -> a and b }
/** `low <= e && e <= high`, for the range of a number type. */
fun between(low: BigInteger, e: Ex, high: BigInteger): Ex = Op(Bin.AND, Op(Bin.LE, Num(low), e), Op(Bin.LE, e, Num(high)))

/** The expression with every part replaced by what [change] makes of it, the innermost parts first. */
fun Ex.map(change: (Ex) -> Ex): Ex = change(when (this) {
    is Var, is Num, is Truth -> this
    is App -> copy(args = args.map { it.map(change) })
    is Core -> copy(args = args.map { it.map(change) })
    is Mark -> copy(of = of.map(change))
    is Op -> copy(left = left.map(change), right = right.map(change))
    is Not -> copy(of = of.map(change))
    is Cond -> copy(test = test.map(change), then = then.map(change), otherwise = otherwise.map(change))
    is Let -> copy(value = value.map(change), body = body.map(change))
    is Forall -> copy(triggers = triggers.map { t -> t.map { it.map(change) } }, body = body.map(change))
})

/** The variables that are not bound inside of the expression. */
fun Ex.free(): Set<String> = when (this) {
    is Var -> setOf(name)
    is Num, is Truth -> emptySet()
    is App -> args.flatMapTo(LinkedHashSet()) { it.free() }
    is Core -> args.flatMapTo(LinkedHashSet()) { it.free() }
    is Mark -> of.free()
    is Op -> left.free() + right.free()
    is Not -> of.free()
    is Cond -> test.free() + then.free() + otherwise.free()
    is Let -> value.free() + (body.free() - name)
    is Forall -> (triggers.flatten().flatMapTo(LinkedHashSet()) { it.free() } + body.free()) - variables.map { it.first }.toSet()
}

/**
 * The expression with [values] in place of the free variables of these names. Names that the translator binds are never used twice in a
 * program, so a value cannot be caught by a binder; if one would be, this throws rather than change the meaning.
 */
fun Ex.subst(values: Map<String, Ex>): Ex {
    if (values.isEmpty()) return this
    fun under(bound: Collection<String>, e: Ex): Ex {
        val rest = values - bound.toSet()
        require(rest.values.none { v -> v.free().any { it in bound } }) { "a value would be caught by the binder of ${bound.joinToString()}" }
        return e.subst(rest)
    }
    return when (this) {
        is Var -> values[name] ?: this
        is Num, is Truth -> this
        is App -> copy(args = args.map { it.subst(values) })
        is Core -> copy(args = args.map { it.subst(values) })
        is Mark -> copy(of = of.subst(values))
        is Op -> copy(left = left.subst(values), right = right.subst(values))
        is Not -> copy(of = of.subst(values))
        is Cond -> copy(test = test.subst(values), then = then.subst(values), otherwise = otherwise.subst(values))
        is Let -> copy(value = value.subst(values), body = under(listOf(name), body))
        is Forall -> { val names = variables.map { it.first }; copy(triggers = triggers.map { t -> t.map { under(names, it) } }, body = under(names, body)) }
    }
}

/** Without the marks of built values: the form for a fact. */
fun Ex.unmarked(): Ex = map { if (it is Mark) it.of else it }

/** With every call of a core function at the level that [level] gives for it. */
fun Ex.atLevel(level: (Core) -> Int): Ex = map { if (it is Core) it.copy(level = level(it)) else it }

/** How many parts the expression has: the measure for "too large to be a definition". */
val Ex.size: Int get() = when (this) {
    is Var, is Num, is Truth -> 1
    is App -> 1 + args.sumOf { it.size }
    is Core -> 1 + args.sumOf { it.size }
    is Mark -> 1 + of.size
    is Op -> 1 + left.size + right.size
    is Not -> 1 + of.size
    is Cond -> 1 + test.size + then.size + otherwise.size
    is Let -> 1 + value.size + body.size
    is Forall -> 1 + triggers.flatten().sumOf { it.size } + body.size
}
