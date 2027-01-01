package korrekt.viper.translator

/*
 * Viper as a tree, for loops. A loop is written out as one round that starts from values that nobody knows (`Choice.round`, with
 * `Havoc` in front of it and behind it). Whether a proof about such a loop is right is decided by the list of the variables that lose
 * their values. This file computes that list from the statements of the loop, and from nothing else: not from what the frontend
 * knows about the Kotlin code, which records the writes to objects only.
 */

/**
 * The variables that a loop forgets: every variable that a statement of [loop] gives a value and that [loop] does not declare itself,
 * in the order in which the statements name them. [loop] is everything that runs once in a round: the statements of the condition
 * and the body, with their branches and with the loops inside, which are written out as well and so name what they forget.
 *
 * A variable that is declared in the loop is new in every round and is not listed. A variable that is missing here would keep its
 * value from in front of the loop behind it: a claim that is false after the first round would be proved.
 */
fun forgotten(loop: List<St>): List<String> {
    val written = LinkedHashSet<String>()
    // Only asked, never listed.
    val own = HashSet<String>()
    fun walk(statements: List<St>) {
        for (s in statements) when (s) {
            is Local -> own += s.name
            is Assign -> written += s.name
            is Havoc -> written += s.name
            is CallCore -> { s.target?.let { written += it }; for ((_, variable) in s.outs) written += variable }
            is Branch -> { walk(s.then); walk(s.otherwise) }
            is Choice -> walk(s.body)
            is Check, is Assume, Return, is Unreachable, is Comment -> {}
        }
    }
    walk(loop)
    return written.filter { it !in own }
}

/** The statement that declares the variable [name], at any depth, or null. */
fun List<St>.declaration(name: String): Local? {
    for (s in this) when (s) {
        is Local -> if (s.name == name) return s
        is Branch -> (s.then.declaration(name) ?: s.otherwise.declaration(name))?.let { return it }
        is Choice -> s.body.declaration(name)?.let { return it }
        is Assign, is Havoc, is CallCore, is Check, is Assume, Return, is Unreachable, is Comment -> {}
    }
    return null
}

/** A call in these statements, at any depth, writes a changed parameter back to a variable. */
fun List<St>.writesBack(): Boolean = any { s ->
    when (s) {
        is CallCore -> s.outs.isNotEmpty()
        is Branch -> s.then.writesBack() || s.otherwise.writesBack()
        is Choice -> s.body.writesBack()
        is Local, is Assign, is Havoc, is Check, is Assume, Return, is Unreachable, is Comment -> false
    }
}

/**
 * A statement that stands for others which are not known yet, see [filled]. It is none that a method can have: no variable has a name
 * with a space in it, so the printer refuses a tree in which one is left, and [forgotten] names it as a variable that nothing declares.
 */
fun gap(words: String): St = Havoc("the place of $words", Ty.BOOL)

/** The statements with [put] in the place of [gap], at any depth. [gap] is this one statement, not every statement that is equal to it. */
fun List<St>.filled(gap: St, put: List<St>): List<St> = flatMap { s ->
    when {
        s === gap -> put
        s is Branch -> listOf(Branch(s.test, s.then.filled(gap, put), s.otherwise.filled(gap, put)))
        s is Choice -> listOf(Choice(s.body.filled(gap, put), s.round))
        else -> listOf(s)
    }
}
