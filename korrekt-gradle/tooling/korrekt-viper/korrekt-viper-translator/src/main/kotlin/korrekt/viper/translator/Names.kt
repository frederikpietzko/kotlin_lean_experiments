package korrekt.viper.translator

/*
 * Names in the generated Viper. Viper has one name space for domains, functions, axioms, methods, labels, parameters, variables and bound
 * variables, nothing can shadow anything, and many words are reserved (`result`, `none`, `range`, `label`, `new`, `old`, `in`, `field`).
 * So every name that comes from Kotlin has one of four forms, and each form contains a `$`, which no reserved word does:
 *
 *   k$bank$core$Job             a class, or a function, with its packages: the parts of the qualified name, each one made safe
 *   k$bank$core$Job$$<part>     something that is generated for it: `$$mk`, `$$f$next`, `$$tag`, `$$inv`, `$$ok`, `$$val`, `$$out$p`, `$$proof`
 *   <name>$<n>, t$<n>           a parameter or a variable of the code, and a value in between
 *   <name>$q<n>                 a variable that a quantifier binds, and a parameter in the declaration of a function
 *
 * A safe name consists of letters, digits and `_` only, and does not start with a digit. So `$$` is always in front of a part and never
 * inside of a qualified name, the text behind the `$` of a variable (digits, or `q` and digits) is never a qualified name, and no name of
 * the prelude has any of these forms. Two different things can only get the same name if the same one is asked for twice.
 *
 * That is the rule. Whether the translator keeps it is not left to the rule: every name that is declared goes through [Owners], which
 * knows whose it is and refuses a second owner. Viper refuses a name that is declared twice, but a translator that kept its declarations
 * by name would write only one of them, and then two different things would be one in the proof.
 */

/**
 * The names of one scope: of a method, or of an axiom. They share one counter, so no two of them are the same, and a name of an inner
 * quantifier is never the name of an outer one.
 */
class Names {
    private var next = 0

    /** A parameter or a variable of the Kotlin code. */
    fun local(kotlin: String): String = "${base(kotlin)}\$${next++}"
    /** A value in between that has no name in Kotlin. */
    fun temp(): String = "t\$${next++}"
    /** A variable that a quantifier binds. [kotlin] only says what it stands for. */
    fun bound(kotlin: String): String = "${base(kotlin)}\$q${next++}"

    companion object {
        /**
         * [name] with letters and digits only, in a way that can be undone: `_` becomes `__`, and every other character, also a digit at
         * the start, becomes `_`, its number in hexadecimal, and `_`. Two different names stay different.
         */
        fun safe(name: String): String = buildString {
            for ((i, c) in name.withIndex()) when {
                c == '_' -> append("__")
                c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' && i > 0 -> append(c)
                else -> append('_').append(c.code.toString(16)).append('_')
            }
        }

        /** The name of a declaration with the qualified Kotlin name that consists of [parts]: `k$bank$core$Job`. The root package has no part. */
        fun global(parts: List<String>): String = "k\$" + parts.filter { it.isNotEmpty() }.joinToString("\$") { safe(it) }

        /**
         * What a parameter that a function changes is called in the part `out` of the function (see `Part.Out`): the safe name of a
         * parameter with the Kotlin name [kotlin], [OUT_THIS] and [OUT_RECEIVER] for the two receivers, and for a context parameter its
         * safe name behind [OUT_GIVEN]. No safe name starts with one `_` and a letter that is no digit of a hexadecimal number, so these
         * are four kinds of names that never meet. None of them has a `$`: that is what keeps `coreName` apart for `p` at a lower level
         * (`f$$out$p$1`) and `p1` at the top (`f$$out$p1`).
         */
        fun out(kotlin: String): String = safe(kotlin)
        const val OUT_THIS = "_this"
        const val OUT_RECEIVER = "_receiver"
        const val OUT_GIVEN = "_given"

        /**
         * The front of the name of a variable. A variable called `k` would get the name `k$q7`, which is also the name of a class `q7`
         * without a package, so it is written `k_`: no safe name ends like that.
         */
        private fun base(kotlin: String): String = safe(kotlin).let { if (it == "k") "k_" else it }
    }
}

/** A Viper name that two different things ask for, or a text that is no name in Viper. Always a mistake of the translator, never of the program. */
class NameClash(message: String) : IllegalStateException(message)

/**
 * Whose every declared name of one program is: domains, functions, axioms and methods share one space in Viper. A name has one owner.
 * The owner may ask for its name again, because the text of a type is written in one stage and used in a later one. Anybody else who
 * asks gets a [NameClash] with both owners in it: two things are never made one, not even if what would be declared for them looks the
 * same. Viper refuses a name that is declared twice, but a translator that keeps its declarations by name would write one of them only.
 */
class Owners {
    private class Owner(val key: Any, val words: String)
    /** Only asked, never listed: its order reaches nothing. */
    private val owners = HashMap<String, Owner>()

    /**
     * [name], now the name of the thing that [key] stands for: two owners are one if their keys are equal. [words] say what it is to
     * the reader of an error, and decide nothing. Throws if the name is that of something else, or no name that Viper takes.
     */
    fun claim(name: String, key: Any, words: String): String {
        if (!IDENTIFIER.matches(name)) throw NameClash("internal error: '$name', wanted as the Viper name of $words, is no name in Viper")
        val first = owners.getOrPut(name) { Owner(key, words) }
        if (first.key != key) throw NameClash("internal error: the Viper name '$name' is wanted for $words, and it is the name of ${first.words} already")
        return name
    }

    /** What [name] is the name of, in the words of its owner, or null if nobody has asked for it. */
    fun owner(name: String): String? = owners[name]?.words

    companion object {
        private val IDENTIFIER = Regex("[A-Za-z_$][A-Za-z0-9_$]*")
        private val DECLARED = Regex("^\\s*(?:domain|function|axiom|method)\\s+([A-Za-z_$][A-Za-z0-9_$]*)", RegexOption.MULTILINE)

        /** The names that a Viper [text] declares, in its order: those of its domains, functions, methods, and of the axioms that have one. */
        fun declared(text: String): List<String> = DECLARED.findAll(text).map { it.groupValues[1] }.toList()

        /**
         * A table that starts with the names of a text which is written into the program as it is, such as the prelude: each is the
         * name of [words], and nothing that is translated can have it.
         */
        fun after(text: String, words: String): Owners = Owners().also { table -> declared(text).forEach { table.claim(it, words, words) } }
    }
}

/**
 * The names of the Lean translator, as far as two rules are decided by them: which functions are overloads of each other, and whether a
 * sealed hierarchy has a case to start from. Both translators have to reject the same programs, so this follows `Names.kt` of the Lean
 * translator exactly, including that two Kotlin names can give the same Lean name. Nothing here reaches the Viper text.
 */
internal object LeanNames {
    private val keywords = setOf("from", "to", "end", "at", "in", "by", "have", "show", "fun", "let", "do", "then", "else", "if", "match", "with", "where",
        "def", "theorem", "open", "namespace", "section", "import", "example", "instance", "class", "structure", "inductive", "mut", "return", "for", "while",
        "repeat", "break", "continue", "try", "catch", "finally", "throw", "Type", "Prop", "Sort", "nomatch", "deriving", "extends", "variable", "axiom",
        "requires", "ensures", "invariant", "decreasing", "given", "throws", "assert", "until", "using", "local", "scoped", "private", "public", "meta", "rec")

    private val reserved = setOf("none", "some", "pure", "decide", "sizeOf", "max", "min", "true", "false", "result", "done", "ih", "p", "h", "r", "measure",
        "Kt", "Std", "Lean", "String", "Int", "Int32", "Int64", "Bool", "Option", "Unit", "True", "False", "Nat", "List", "rfl", "id", "Not", "And", "Or", "ite", "bind", "sorry")

    /** A name inside of a Lean declaration. */
    fun lid(name: String): String {
        val clean = name.replace(Regex("[^A-Za-z0-9_]"), "_").let { if (it.startsWith("_")) "x$it" else it }
        return if (clean in keywords) "«$clean»" else clean
    }

    /** A part of the name of a Lean declaration. */
    fun gid(name: String): String = lid(name).let { if (it in reserved) "${it}_kt" else it }
}
