package korrekt.viper.translator

import java.math.BigInteger

/*
 * What expressions and statements mean, written down a second time and as simply as possible: the tests compare what the translator
 * computes from a tree with what the tree does here. Values are numbers ([BigInteger]) and truth values.
 */

/** What the functions of a program are: those of the prelude and the model by name, and the parts of the calls of core functions. */
class TestWorld(val apps: Map<String, (List<Any>) -> Any>, val cores: (function: String, part: Part, args: List<Any>) -> Any)

/** A variable was read that has no value. */
class NoValue(val name: String) : RuntimeException("$name has no value")

/**
 * The value of [e] where the variables are [env]. Every part is computed, the branch of a conditional that is not taken too: all
 * functions are total, so an expression means something only if all of it does. A core function is the same function at every level.
 */
fun value(e: Ex, env: Map<String, Any>, world: TestWorld): Any {
    fun of(x: Ex) = value(x, env, world)
    fun number(x: Ex) = of(x) as BigInteger
    fun truth(x: Ex) = of(x) as Boolean
    return when (e) {
        is Var -> env[e.name] ?: throw NoValue(e.name)
        is Num -> e.value
        is Truth -> e.value
        is App -> (world.apps[e.function] ?: error("the world has no function ${e.function}"))(e.args.map { of(it) })
        is Core -> world.cores(e.function, e.part, e.args.map { of(it) })
        is Mark -> of(e.of)
        is Not -> !truth(e.of)
        is Cond -> { val test = truth(e.test); val then = of(e.then); val otherwise = of(e.otherwise); if (test) then else otherwise }
        is Let -> value(e.body, env + (e.name to of(e.value)), world)
        is Forall -> error("a quantifier has no value here")
        is Op -> when (e.op) {
            Bin.ADD -> number(e.left) + number(e.right)
            Bin.SUB -> number(e.left) - number(e.right)
            Bin.MUL -> number(e.left) * number(e.right)
            Bin.EQ -> of(e.left) == of(e.right)
            Bin.NE -> of(e.left) != of(e.right)
            Bin.LT -> number(e.left) < number(e.right)
            Bin.LE -> number(e.left) <= number(e.right)
            Bin.GT -> number(e.left) > number(e.right)
            Bin.GE -> number(e.left) >= number(e.right)
            Bin.AND -> { val l = truth(e.left); val r = truth(e.right); l && r }
            Bin.OR -> { val l = truth(e.left); val r = truth(e.right); l || r }
            Bin.IMPLIES -> { val l = truth(e.left); val r = truth(e.right); !l || r }
        }
    }
}

/** What running the code of a function gave: the variables at the place where it returned, or null if it did not return. */
class TestRun(val returned: Map<String, Any>?)

private enum class TestStep { ON, RETURNED, FAILED }

/**
 * Runs [body] with the variables [start]. The code does not return where a check that is part of it fails, at a place that must not be
 * reached, and where a called function does not return. A check that is only a proof obligation does nothing, and neither does an
 * assumption. The end of the code is a return.
 */
fun run(body: List<St>, start: Map<String, Any>, world: TestWorld): TestRun {
    val env = HashMap(start)
    return TestRun(if (step(body, env, world) == TestStep.FAILED) null else env)
}

private fun step(statements: List<St>, env: MutableMap<String, Any>, world: TestWorld): TestStep {
    for (s in statements) when (s) {
        is Comment -> {}
        is Local -> if (s.value != null) env[s.name] = value(s.value, env, world) else env.remove(s.name)
        is Assign -> env[s.name] = value(s.value, env, world)
        is Havoc, is Choice -> error("code with $s cannot be run")
        is Check -> { val holds = value(s.claim, env, world) as Boolean; if (s.runtime && !holds) return TestStep.FAILED }
        is Assume -> value(s.fact, env, world)
        is CallCore -> {
            val args = s.args.map { value(it, env, world) }
            if (!(world.cores(s.function, Part.Ok, args) as Boolean)) return TestStep.FAILED
            if (s.target != null) env[s.target] = world.cores(s.function, Part.Val, args)
            for ((parameter, variable) in s.outs) env[variable] = world.cores(s.function, Part.Out(parameter), args)
        }
        is Branch -> { val taken = step(if (value(s.test, env, world) as Boolean) s.then else s.otherwise, env, world); if (taken != TestStep.ON) return taken }
        Return -> return TestStep.RETURNED
        is Unreachable -> return TestStep.FAILED
    }
    return TestStep.ON
}

/** The statements as text for a person who has to find out why a test failed. */
fun show(statements: List<St>, indent: String = ""): String = statements.joinToString("") { s ->
    when (s) {
        is Local -> "${indent}var ${s.name}: ${s.type}${s.value?.let { " := $it" } ?: ""}\n"
        is Assign -> "$indent${s.name} := ${s.value}\n"
        is Havoc -> "${indent}havoc ${s.name}: ${s.type}\n"
        is Check -> "${indent}check ${s.claim}${if (s.kept) " kept" else ""}${if (s.runtime) " runtime" else ""}\n"
        is Assume -> "${indent}assume ${s.fact}\n"
        is CallCore -> "$indent${s.target ?: "_"} := call ${s.function}(${s.args.joinToString(", ")})${s.outs.joinToString("") { (p, v) -> ", $v := out $p" }}\n"
        is Branch -> "${indent}if ${s.test} {\n${show(s.then, "$indent  ")}$indent} else {\n${show(s.otherwise, "$indent  ")}$indent}\n"
        is Choice -> "${indent}${if (s.round) "round" else "choice"} {\n${show(s.body, "$indent  ")}$indent}\n"
        Return -> "${indent}return\n"
        is Unreachable -> "${indent}unreachable\n"
        is Comment -> "$indent// ${s.text}\n"
    }
}
