package korrekt.viper.translator

import java.math.BigInteger
import java.util.Random

/*
 * Random code for the tests of definitions: the body of a function `h(a: Int, b: Int, p: Bool, q: Int)` that returns a number in `res$`
 * and changes `q`, whose new value is in `q$1`. The code has everything that the code of a core function can have and that a definition
 * can say: branches in branches, returns in the middle, checks of both kinds, calls (of `h` itself too), variables that are assigned in
 * one branch only, variables that are declared in a branch, code that is never reached. It never reads a variable that has no value.
 */

val PARAMETERS = listOf("a", "b", "p", "q")
const val RESULT = "res\$"
const val CHANGED = "q\$1"
private val NUMBERS = listOf("x\$1", "x\$2", "x\$3", CHANGED, RESULT)
private val TRUTHS = listOf("y\$1", "y\$2")

private fun number(v: Any): BigInteger = when (v) { is BigInteger -> v; true -> BigInteger.ONE; else -> BigInteger.ZERO }

/**
 * The functions that the random code uses: `f`, `m`, `c0` and `even` of a model, and core functions with any name, which return for
 * four of five lists of arguments. The numbers are small, so that comparisons come out both ways.
 */
val WORLD = TestWorld(
    apps = mapOf(
        "f" to { args -> (args[0] as BigInteger) * BigInteger.valueOf(3) + BigInteger.ONE },
        "m" to { args -> (args[0] as BigInteger).min(args[1] as BigInteger) },
        "c0" to { _ -> BigInteger.valueOf(7) },
        "even" to { args -> !(args[0] as BigInteger).testBit(0) },
    ),
    cores = { function, part, args ->
        val mix = args.fold(BigInteger.valueOf((function.hashCode() % 7).toLong())) { sum, v -> sum * BigInteger.valueOf(31) + number(v) }
        when (part) {
            Part.Ok -> mix.mod(BigInteger.valueOf(5)).signum() != 0
            Part.Val -> mix.mod(BigInteger.valueOf(11)) - BigInteger.valueOf(5)
            is Part.Out -> mix.mod(BigInteger.valueOf(7)) + BigInteger.valueOf(part.parameter.length.toLong())
        }
    },
)

/** Arguments for `h`: mostly small numbers, now and then a large one. */
fun arguments(random: Random): Map<String, Any> {
    fun number(): BigInteger = if (random.nextInt(10) == 0) BigInteger.valueOf(random.nextLong()) else BigInteger.valueOf((random.nextInt(7) - 3).toLong())
    return mapOf("a" to number(), "b" to number(), "p" to random.nextBoolean(), "q" to number())
}

/** The variables that can be read at a place, by their type. */
private class TestScope(val numbers: List<String>, val truths: List<String>) {
    fun with(number: String) = TestScope(numbers + number, truths)
    fun without(names: Collection<String>) = TestScope(numbers - names.toSet(), truths - names.toSet())
}

class Bodies(seed: Long) {
    private val random = Random(seed)
    private val declared = HashSet<String>()
    private var lets = 0
    private var places = 0
    /** How many returns stand in a branch, and how many statements can never be reached: for the test to see what it has tested. */
    var early = 0; private set
    var dead = 0; private set

    fun body(): List<St> {
        val out = ArrayList<St>()
        out += Local(CHANGED, Ty.INT, Var("q")); declared += CHANGED
        for (name in NUMBERS + TRUTHS) if (name !in declared && random.nextInt(4) == 0) { out += Local(name, type(name)); declared += name }
        val (code, end) = block(0, PARAMETERS.toSet() + CHANGED)
        out += code
        if (end != null && RESULT !in end) out += assign(RESULT, end)
        return out
    }

    private fun type(name: String) = if (name in TRUTHS) Ty.BOOL else Ty.INT
    private fun scope(defined: Set<String>) = TestScope(listOf("a", "b", "q") + NUMBERS.filter { it in defined }, listOf("p") + TRUTHS.filter { it in defined })
    private fun <T> pick(of: List<T>): T = of[random.nextInt(of.size)]
    private fun place() = Spot("Random.kt", ++places, 1)

    /** The first assignment to a variable in the text declares it. */
    private fun assign(name: String, defined: Set<String>): St {
        val value = if (name in TRUTHS) truth(0, scope(defined)) else number(0, scope(defined))
        return if (name in declared) Assign(name, value) else Local(name, type(name), value).also { declared += name }
    }

    /** Statements, and the variables that have a value behind them: null if the code never gets there. */
    private fun block(depth: Int, start: Set<String>): Pair<List<St>, Set<String>?> {
        val out = ArrayList<St>()
        var defined = start
        fun leave(): Pair<List<St>, Set<String>?> {
            // Now and then something stands behind the place where the code ends. Nothing reads it, whatever it is.
            if (random.nextInt(6) == 0) { val before = out.size; out += Havoc(pick(NUMBERS).also { if (it !in declared) { out += Local(it, Ty.INT); declared += it } }, Ty.INT); out += block(depth + 1, defined).first; dead += out.size - before }
            return out to null
        }
        repeat(random.nextInt(if (depth == 0) 8 else 5) + if (depth == 0) 2 else 0) {
            when (random.nextInt(24)) {
                0, 1, 2, 3, 4 -> { val name = pick(NUMBERS + TRUTHS); out += assign(name, defined); defined = defined + name }
                5, 6 -> out += Check(claim(defined), place(), "check", random.nextBoolean(), true)
                7 -> out += Check(truth(0, scope(defined)), place(), "obligation", random.nextBoolean(), false)
                8 -> out += Assume(truth(0, scope(defined)).let { if (it == FALSE) TRUE else it })
                9, 10 -> {
                    val written = NUMBERS.shuffled(random).take(2)
                    val args = scope(defined).without(written)
                    for (name in written) if (name !in declared) { out += Local(name, Ty.INT); declared += name }
                    when (random.nextInt(4)) {
                        0 -> { out += CallCore(written[0], "g", listOf(number(1, args), number(1, args)), listOf("s" to written[1])); defined = defined + written }
                        1 -> { out += CallCore(written[0], "h", listOf(number(1, args), number(1, args), truth(1, args), number(1, args)), listOf("q" to written[1])); defined = defined + written }
                        2 -> { out += CallCore(written[0], "g", listOf(number(1, args), number(1, args))); defined = defined + written[0] }
                        else -> out += CallCore(null, "u", listOf(number(1, args)))
                    }
                }
                11, 12, 13, 14, 20, 21 -> if (depth < 3) {
                    val test = truth(0, scope(defined))
                    val (then, a) = block(depth + 1, defined)
                    val (otherwise, b) = if (random.nextInt(3) == 0) emptyList<St>() to defined else block(depth + 1, defined)
                    out += Branch(test, then, otherwise)
                    defined = when { a == null && b == null -> return leave(); a == null -> b!!; b == null -> a; else -> a intersect b }
                }
                15, 16, 22, 23 -> if (depth > 0 || random.nextInt(4) == 0) {
                    if (RESULT !in defined || random.nextBoolean()) { out += assign(RESULT, defined); defined = defined + RESULT }
                    out += Return
                    if (depth > 0) early++
                    return leave()
                }
                17 -> if (depth > 0 && random.nextInt(2) == 0) { out += Unreachable(place(), "never"); return leave() }
                18 -> out += Comment("line ${out.size}")
                else -> { val name = pick(NUMBERS + TRUTHS); if (name !in declared) { out += Local(name, type(name)); declared += name } }
            }
        }
        return out to defined
    }

    /** A claim that the code depends on. Half of them hold for most arguments, so that not all code ends at its first checks. */
    private fun claim(defined: Set<String>): Ex = if (random.nextBoolean()) truth(0, scope(defined)) else Op(Bin.NE, number(1, scope(defined)), Num(13))

    private fun number(depth: Int, scope: TestScope): Ex = when (random.nextInt(if (depth >= 3) 3 else 14)) {
        0 -> Num((random.nextInt(9) - 4).toLong())
        1, 2 -> Var(pick(scope.numbers))
        3 -> Op(Bin.ADD, number(depth + 1, scope), number(depth + 1, scope))
        4 -> Op(Bin.SUB, number(depth + 1, scope), number(depth + 1, scope))
        5 -> Op(Bin.MUL, number(depth + 1, scope), number(depth + 1, scope))
        6 -> Cond(truth(depth + 1, scope), number(depth + 1, scope), number(depth + 1, scope))
        7 -> App("f", number(depth + 1, scope))
        8 -> App("m", number(depth + 1, scope), number(depth + 1, scope))
        9 -> { val name = "t\$${++lets}"; Let(name, number(depth + 1, scope), number(depth + 1, scope.with(name))) }
        10 -> Mark(number(depth + 1, scope))
        11 -> Core("g", Part.Val, Level.TOP, listOf(number(depth + 1, scope), number(depth + 1, scope)))
        12 -> Core("h", if (random.nextBoolean()) Part.Val else Part.Out("q"), Level.TOP, listOf(number(depth + 1, scope), number(depth + 1, scope), truth(depth + 1, scope), number(depth + 1, scope)))
        else -> App("c0", emptyList())
    }

    private fun truth(depth: Int, scope: TestScope): Ex = when (random.nextInt(if (depth >= 3) 3 else 13)) {
        0 -> Truth(random.nextBoolean())
        1, 2 -> Var(pick(scope.truths))
        3, 4, 5 -> Op(pick(listOf(Bin.EQ, Bin.NE, Bin.LT, Bin.LE, Bin.GT, Bin.GE)), number(depth + 1, scope), number(depth + 1, scope))
        6 -> Op(pick(listOf(Bin.AND, Bin.OR, Bin.IMPLIES, Bin.EQ, Bin.NE)), truth(depth + 1, scope), truth(depth + 1, scope))
        7 -> Not(truth(depth + 1, scope))
        8 -> Cond(truth(depth + 1, scope), truth(depth + 1, scope), truth(depth + 1, scope))
        9 -> App("even", number(depth + 1, scope))
        10 -> Core(pick(listOf("g", "h2")), Part.Ok, Level.TOP, listOf(number(depth + 1, scope), number(depth + 1, scope)))
        11 -> Mark(truth(depth + 1, scope))
        else -> { val name = "t\$${++lets}"; Let(name, number(depth + 1, scope), truth(depth + 1, scope.with(name))) }
    }
}
