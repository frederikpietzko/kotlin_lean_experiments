package korrekt.lean.translator

import korrekt.frontend.Core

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
