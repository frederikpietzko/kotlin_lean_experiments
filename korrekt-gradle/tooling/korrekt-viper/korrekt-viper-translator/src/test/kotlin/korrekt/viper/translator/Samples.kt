package korrekt.viper.translator

import korrekt.viper.ViperProblem
import korrekt.viper.ViperSource
import java.io.File
import java.util.Random

/*
 * Programs for trying the layer with Silicon by hand. No test runs a prover, so this is a program of its own: it writes one directory for
 * each sample, with the files of a problem, and a person or a script runs Silicon on them. Every check says in its words what has to
 * happen to it: `must hold` or `must fail`. The method at the end of each program must fail, except in a sample whose name says otherwise.
 */

private var lines = 0
private fun at() = Spot("Sample.kt", ++lines, 1)
private fun holds(claim: Ex, why: String, kept: Boolean = false) = Check(claim, at(), "must hold: $why", kept, false)
private fun fails(claim: Ex, why: String, kept: Boolean = false) = Check(claim, at(), "must fail: $why", kept, false)
private fun gt(a: Ex, b: Ex) = Op(Bin.GT, a, b)
private fun or(a: Ex, b: Ex) = Op(Bin.OR, a, b)
private fun problem(domains: List<String>, facts: List<Fact>, vararg methods: Method) =
    assemble(domains, facts, methods.map { Proof(it.name, "/samples/Sample.kt", 1, it) }, listOf(ViperSource("/samples/Sample.kt", "Sample.kt")))

private val a = Var("a"); private val b = Var("b"); private val p = Var("p"); private val x = Var("x"); private val y = Var("y"); private val res = Var("res\$")

/** A check that fails neither hides a later one nor helps it. */
private fun independent() = problem(
    emptyList(), emptyList(),
    Method(
        "independent", listOf("x" to Ty.INT), emptyList(),
        listOf(
            fails(gt(x, num(0)), "nothing is known about x"),
            fails(gt(x, num(0)), "the same claim again, not helped by the first one"),
            fails(gt(x, num(1)), "another claim, not hidden by the first one"),
            holds(x eq x, "true whatever x is"),
            holds(or(gt(x, num(0)), Op(Bin.LE, x, num(0))), "true whatever x is"),
        ),
        listOf(fails(FALSE, "the end is reached")),
    ),
)

/** A check that is kept lets the later ones be judged under it, whether it could be proved or not. */
private fun kept() = problem(
    emptyList(), emptyList(),
    Method(
        "kept", listOf("x" to Ty.INT), emptyList(),
        listOf(
            fails(gt(x, num(0)), "nothing is known about x", kept = true),
            holds(gt(x, num(0)), "the kept claim"),
            holds(Op(Bin.GE, x, num(1)), "follows from the kept claim", kept = true),
            fails(gt(x, num(1)), "does not follow from the kept claim, and is not hidden by its failure"),
            fails(FALSE, "the code behind a failed kept check is reached"),
        ),
        listOf(fails(FALSE, "the end is reached")),
    ),
)

/** A return from branches in branches, from a branch that nobody knows and from a round: each one gets to the end with its values, and no other way does. */
private fun returns(): ViperProblem {
    fun give(value: Int) = listOf(Assign("res\$", num(value)), Return)
    val positive = gt(a, num(0))
    return problem(
        emptyList(), emptyList(),
        Method(
            "returning", listOf("a" to Ty.INT, "b" to Ty.INT), listOf(Local("res\$", Ty.INT)),
            listOf(
                Branch(
                    positive,
                    listOf(Branch(gt(b, num(0)), give(1), listOf(Branch(b eq num(0), give(2)))), Assign("res\$", num(3))),
                    listOf(Choice(give(4)), Choice(give(5), round = true), Assign("res\$", num(6))),
                ),
            ),
            listOf(
                holds(Op(Bin.AND, Op(Bin.LE, num(1), res), Op(Bin.LE, res, num(6))), "every way ends with one of the values"),
                holds((positive and gt(b, num(0))) implies (res eq num(1)), "the first return"),
                holds((positive and (b eq num(0))) implies (res eq num(2)), "the return in the branch of a branch of a branch"),
                holds((positive and Op(Bin.LT, b, num(0))) implies (res eq num(3)), "the way without a return"),
                holds(Not(positive) implies or(or(res eq num(4), res eq num(5)), res eq num(6)), "the other side"),
                fails(res ne num(1), "the way with 1 gets to the end"),
                fails(res ne num(2), "the way with 2 gets to the end"),
                fails(res ne num(3), "the way with 3 gets to the end"),
                fails(res ne num(4), "the return in a branch that nobody knows gets to the end"),
                fails(res ne num(5), "the return in a round gets to the end"),
                fails(res ne num(6), "the way past the branch and the round gets to the end"),
            ),
        ),
    )
}

/** A round ends: the code behind it is reached without anything of the round, and what the round assumes is not known behind it. */
private fun round() = problem(
    emptyList(), emptyList(),
    Method(
        "round", listOf("a" to Ty.INT), emptyList(),
        listOf(
            Local("x", Ty.INT, num(0)),
            Choice(
                listOf(
                    Assign("x", num(5)),
                    Assume(a eq num(1)),
                    holds(x eq num(5), "in the round"),
                    holds(a eq num(1), "assumed in the round"),
                    fails(x eq num(6), "in the round"),
                    Choice(listOf(Assign("x", num(7)), fails(x ne num(7), "the round in the round is reached"), holds(a eq num(1), "the outer round is known in the inner one")), round = true),
                    holds(x eq num(5), "the inner round leaves nothing behind"),
                    fails(FALSE, "the rest of the outer round is reached"),
                ),
                round = true,
            ),
            holds(x eq num(0), "the round leaves nothing behind"),
            fails(a eq num(1), "what the round assumed is not known behind it"),
            fails(FALSE, "the code behind the round is reached"),
        ),
        listOf(fails(FALSE, "the end is reached")),
    ),
)

/** A branch that nobody knows, without a round: both ways go on. */
private fun choice() = problem(
    emptyList(), emptyList(),
    Method(
        "choice", emptyList(), emptyList(),
        listOf(
            Local("x", Ty.INT, num(0)),
            Choice(listOf(Assign("x", num(1)))),
            holds(or(x eq num(0), x eq num(1)), "one of the two ways"),
            fails(x eq num(0), "the way through the branch goes on"),
            fails(x eq num(1), "the way past the branch goes on"),
        ),
        emptyList(),
    ),
)

/** Havoc forgets, twice gives two values, and the value is still one of its type. */
private fun havoc() = problem(
    emptyList(), emptyList(),
    Method(
        "havoc", listOf("n" to Ty.I32, "p" to Ty.BOOL), emptyList(),
        listOf(
            Local("x", Ty.INT, num(1)),
            holds(x eq num(1), "assigned"),
            Havoc("x", Ty.INT),
            fails(x eq num(1), "forgotten"),
            Local("y", Ty.INT, x),
            Havoc("x", Ty.INT),
            fails(x eq y, "forgotten twice: the two values are not known to be the same"),
            Local("z", Ty.I32, Var("n")),
            holds(Var("z") eq Var("n"), "assigned"),
            Branch(p, listOf(Havoc("z", Ty.I32)), listOf(Havoc("z", Ty.I32))),
            fails(Var("z") eq Var("n"), "forgotten in both branches"),
            holds(Op(Bin.LE, App("i32", Var("z")), Num(2147483647)), "still a value of its type"),
        ),
        listOf(fails(FALSE, "the end is reached")),
    ),
)

private const val G = "domain Core\$g {\n  function g\$\$ok(a: Int, b: Int): Bool\n  function g\$\$val(a: Int, b: Int): Int\n  function g\$\$out\$s(a: Int, b: Int): Int\n}\n"

/** The call of a core function: its parts at the arguments from before the call, and that it returned. */
private fun call(): ViperProblem {
    val args = listOf(a, Op(Bin.ADD, b, num(1)))
    fun part(part: Part, of: List<Ex> = args) = Core("g", part, Level.TOP, of)
    return problem(
        listOf(G), emptyList(),
        Method(
            "call", listOf("a" to Ty.INT, "b" to Ty.INT), emptyList(),
            listOf(
                Local("t", Ty.INT), Local("o", Ty.INT, num(7)),
                fails(part(Part.Ok), "nobody knows whether the call returns"),
                CallCore("t", "g", args, listOf("s" to "o")),
                holds(part(Part.Ok), "the call returned"),
                holds(Var("t") eq part(Part.Val), "what the call returned"),
                holds(Var("o") eq part(Part.Out("s")), "what the changed parameter is"),
                fails(Var("o") eq num(7), "the changed parameter is not what it was"),
                fails(Var("t") eq num(0), "nothing is known about the result"),
                fails(part(Part.Ok, listOf(a, b)), "other arguments"),
            ),
            listOf(fails(FALSE, "the end is reached")),
        ),
    )
}

/** A fact is known where its switch is assumed and nowhere else, the method at the end included. */
private fun facts(): ViperProblem {
    val fact = Fact("K\$g", Forall(listOf("i" to Ty.INT, "j" to Ty.INT), listOf(listOf(Core("g", Part.Val, Level.TOP, listOf(Var("i"), Var("j"))))), gt(Core("g", Part.Val, Level.TOP, listOf(Var("i"), Var("j"))), Var("i"))))
    val wrong = Fact("wrong", FALSE)
    val claim = gt(Core("g", Part.Val, Level.TOP, listOf(a, b)), a)
    return problem(
        listOf(G), listOf(fact, wrong),
        Method("known", listOf("a" to Ty.INT, "b" to Ty.INT), listOf(Assume(fact.switch)), listOf(holds(claim, "the fact is turned on"), fails(FALSE, "one fact that is false and turned off does no harm")), emptyList()),
        Method("unknown", listOf("a" to Ty.INT, "b" to Ty.INT), emptyList(), listOf(fails(claim, "the fact is not turned on")), emptyList()),
        Method("contradiction", emptyList(), listOf(Assume(wrong.switch)), listOf(holds(FALSE, "under a fact that is false everything holds: only the method at the end shows that no such fact is known without its switch")), emptyList()),
    )
}

/** The method at the end does not fail if the model contradicts itself. The directory of this sample says so, and whoever judges it expects it. */
private fun contradiction() = problem(
    listOf("domain Broken {\n  function broken(i: Int): Int\n  axiom { forall i: Int :: { broken(i) } broken(i) > broken(i) }\n  axiom { broken(0) == 0 }\n}"), emptyList(),
    Method("anything", emptyList(), emptyList(), listOf(holds(FALSE, "the model contradicts itself")), emptyList()),
)

/** A parameter and a variable of every type of the prelude. */
private fun types(): ViperProblem {
    val types = listOf(
        Ty.I32, Ty.I64, Ty.BOOL, Ty.INT, Ty.UNIT, Ty.STRING, Ty.opt(Ty.I32), Ty.opt(Ty.opt(Ty.BOOL)), Ty.fn(emptyList(), Ty.I32), Ty.fn(listOf(Ty.I32), Ty.BOOL),
        Ty.fn(listOf(Ty.I32, Ty.I64), Ty.UNIT), Ty.fn(listOf(Ty.BOOL, Ty.INT, Ty.STRING), Ty.opt(Ty.I32)),
    )
    fun v(i: Int) = Var("v$i")
    fun w(i: Int) = Var("w$i")
    return problem(
        emptyList(), emptyList(),
        Method(
            "types", types.mapIndexed { i, type -> "v$i" to type }, emptyList(),
            types.mapIndexed { i, type -> Local("w$i", type, v(i)) } + types.mapIndexed { i, type -> Local("u$i", type) } + listOf(
                holds(Op(Bin.LE, App("i32", w(0)), Num(2147483647)), "the range of Int"),
                holds(Op(Bin.GE, App("i64", w(1)), Num(Long.MIN_VALUE)), "the range of Long"),
                holds(or(w(2), Not(w(2))), "a truth value"),
                holds(Op(Bin.MUL, w(3), w(3)) eq Op(Bin.MUL, v(3), v(3)), "a number without bounds"),
                holds(App("unit", emptyList()) eq App("unit", emptyList()), "Unit"),
                holds((w(5) eq App("str", num(1))) implies (App("strId", w(5)) eq num(1)), "a string"),
                holds(or(App("isSome", w(6)), w(6) eq App("nul", emptyList(), Ty.opt(Ty.I32))), "null or not"),
                holds(App("isSome", App("some", w(7))), "a value that may be null of a value that may be null"),
                holds(App("app0\$ok", w(8)) implies (App("mk32", App("i32", App("app0\$val", w(8)))) eq App("app0\$val", w(8))), "a function value without parameters"),
                holds(or(App("app1\$val", w(9), w(0)), Not(App("app1\$val", v(9), v(0)))), "a function value with one parameter"),
                holds(App("app2\$val", w(10), w(0), w(1)) eq App("app2\$val", v(10), v(0), v(1)), "a function value with two parameters"),
                holds(App("app3\$ok", w(11), w(2), w(3), w(5)) eq App("app3\$ok", v(11), v(2), v(3), v(5)), "a function value with three parameters"),
                fails(App("app3\$ok", w(11), w(2), w(3), w(5)), "nobody knows whether a function value returns"),
                fails(Var("u0") eq w(0), "a variable without a value is unknown"),
            ) + types.mapIndexed { i, type -> Havoc("w$i", type) } + listOf(
                fails(w(0) eq v(0), "forgotten"),
                fails(w(11) eq v(11), "forgotten"),
            ),
            listOf(fails(FALSE, "the end is reached")),
        ),
    )
}

/** A place that must not be reached is a check, and ends the path. A variable that is declared in a branch lives behind it. */
private fun places() = problem(
    emptyList(), emptyList(),
    Method(
        "places", listOf("p" to Ty.BOOL, "x" to Ty.INT), emptyList(),
        listOf(
            Branch(p, listOf(Local("y", Ty.INT, num(1))), listOf(Local("z", Ty.INT, num(5)), Assign("y", num(2)))),
            holds(or(y eq num(1), y eq num(2)), "declared in one branch, assigned in both, read behind them"),
            fails(y eq num(1), "the other branch"),
            holds(p implies (y eq num(1)), "the first branch"),
            fails(Var("z") eq num(5), "assigned in one branch only: unknown on the other way"),
            Local("u", Ty.INT),
            fails(Var("u") eq num(0), "a variable without a value is unknown"),
            Branch(gt(x, num(0)), listOf(Unreachable(at(), "must fail: a place that must not be reached, and can be"))),
            holds(Op(Bin.LE, x, num(0)), "behind a place that must not be reached only the other ways go on"),
            Branch(gt(x, num(0)), listOf(Unreachable(at(), "must hold: a place that cannot be reached"))),
            fails(FALSE, "the code goes on"),
        ),
        listOf(fails(FALSE, "the end is reached")),
    ),
)

/**
 * The definition of a function as a fact, with the terms as they come: with `let` in an axiom. `h(a, b)`: x = a + b, which must not be 0;
 * y = x * x; if y > 10 it returns y - x; otherwise it calls g(x, y) and returns the result plus twice y.
 */
private fun defined(): ViperProblem {
    val body = listOf(
        Local("x", Ty.INT, Op(Bin.ADD, a, b)),
        Check(x ne num(0), at(), "not used", kept = true, runtime = true),
        Local("y", Ty.INT, Op(Bin.MUL, x, x)),
        Branch(gt(y, num(10)), listOf(Local("res\$", Ty.INT, Op(Bin.SUB, y, x)), Return)),
        Local("t", Ty.INT),
        CallCore("t", "g", listOf(x, y)),
        Assign("res\$", Op(Bin.ADD, Var("t"), Op(Bin.ADD, y, y))),
    )
    var names = 0
    val d = definition("h", listOf("a", "b"), body, "res\$", emptyList(), { "n\$${++names}" }, 1000)!!
    fun h(part: Part, first: Ex, second: Ex) = Core("h", part, Level.TOP, listOf(first, second))
    fun g(part: Part, first: Int, second: Int) = Core("g", part, Level.TOP, listOf(num(first), num(second)))
    val fact = Fact("DEF\$h", Forall(
        listOf("a" to Ty.INT, "b" to Ty.INT), listOf(listOf(h(Part.Ok, a, b)), listOf(h(Part.Val, a, b))),
        Op(Bin.AND, h(Part.Ok, a, b) eq d.ok, h(Part.Ok, a, b) implies (h(Part.Val, a, b) eq d.value!!)),
    ))
    return problem(
        listOf(G, "domain Core\$h {\n  function h\$\$ok(a: Int, b: Int): Bool\n  function h\$\$val(a: Int, b: Int): Int\n}"), listOf(fact),
        Method(
            "user", emptyList(), listOf(Assume(fact.switch)),
            listOf(
                holds(h(Part.Ok, num(3), num(4)), "7 is not 0, and 49 is more than 10"),
                holds(h(Part.Val, num(3), num(4)) eq num(42), "49 - 7"),
                holds(Not(h(Part.Ok, num(2), num(-2))), "the check of the code fails"),
                holds(h(Part.Ok, num(1), num(1)) eq g(Part.Ok, 2, 4), "returns if the call of g does"),
                holds(h(Part.Ok, num(1), num(1)) implies (h(Part.Val, num(1), num(1)) eq Op(Bin.ADD, g(Part.Val, 2, 4), num(8))), "the result of g plus 8"),
                fails(h(Part.Ok, num(1), num(1)), "nobody knows whether g returns"),
                fails(h(Part.Val, num(3), num(4)) eq num(41), "another value"),
                fails(h(Part.Val, num(2), num(-2)) eq num(0), "the value means nothing where the function does not return"),
            ),
            emptyList(),
        ),
        Method("stranger", emptyList(), emptyList(), listOf(fails(h(Part.Ok, num(3), num(4)), "the definition is not turned on")), emptyList()),
    )
}

private const val MODEL = "domain Model {\n  function f(x: Int): Int\n  function m(x: Int, y: Int): Int\n  function c0(): Int\n  function even(x: Int): Bool\n" +
    "  function g\$\$ok(a: Int, b: Int): Bool\n  function g\$\$val(a: Int, b: Int): Int\n  function g\$\$out\$s(a: Int, b: Int): Int\n  function h2\$\$ok(a: Int, b: Int): Bool\n" +
    "  function h\$\$ok(a: Int, b: Int, p: Bool, q: Int): Bool\n  function h\$\$val(a: Int, b: Int, p: Bool, q: Int): Int\n  function h\$\$out\$q(a: Int, b: Int, p: Bool, q: Int): Int\n" +
    "  function u\$\$ok(a: Int): Bool\n}"

/**
 * The code of [body] with a check wherever it can end without returning: there the definition must say that it does not return, if [ok]
 * is given. A check that is no part of the code and an assumption are left out, as the definition leaves them out.
 */
private fun ending(body: List<St>, ok: Ex?): List<St> {
    fun stop() = listOfNotNull(ok?.let { holds(Not(it), "the code does not return here, and the definition says so") }, Assume(FALSE))
    return body.flatMap { s ->
        when (s) {
            is Check -> if (s.runtime) listOf(Branch(s.claim, emptyList(), stop())) else emptyList()
            is Assume -> emptyList()
            is Unreachable -> stop()
            is CallCore -> listOf(Branch(Core(s.function, Part.Ok, Level.TOP, s.args), emptyList(), stop()), s)
            is Branch -> listOf(Branch(s.test, ending(s.then, ok), ending(s.otherwise, ok)))
            else -> listOf(s)
        }
    }
}

/**
 * Definitions against the methods of the same code, decided by the prover for all arguments at once: for [count] pieces of random code,
 * a method that runs the code and then claims that the definition says that it returns, what it returns and what the changed parameter
 * is. With [broken] the definition is made wrong in one place, and one of these claims has to fail.
 */
private fun equal(first: Long, count: Int, broken: Boolean): ViperProblem {
    val methods = ArrayList<Method>()
    var seed = first
    while (methods.size < count) {
        val body = Bodies(seed++).body()
        var names = 0
        val d = definition("h", PARAMETERS, body, RESULT, listOf("q" to CHANGED), { "n\$${++names}" }, 100_000)!!
        val value = d.value ?: continue
        // The method is about the function that the code calls, so the terms are too.
        fun top(e: Ex) = e.atLevel { Level.TOP }
        var ok = top(d.ok); var result = top(value); var changed = top(d.outs[0].second)
        // Only code that returns for some arguments can show that its end is reached.
        val random = Random(seed)
        val returning = (1..200).any { run(body, arguments(random), WORLD).returned != null }
        val word = if (broken) "must fail" else "must hold"
        if (broken) {
            if (!returning) continue
            result = Op(Bin.ADD, result, num(1)); changed = Op(Bin.SUB, changed, num(1)); ok = Not(ok)
        }
        methods += Method(
            "equal\$${seed - 1}", listOf("a" to Ty.INT, "b" to Ty.INT, "p" to Ty.BOOL, "q" to Ty.INT), emptyList(), ending(body, if (broken) null else ok),
            listOf(
                Check(ok, at(), "$word: the code returns here, and the definition says so", false, false),
                Check(res eq result, at(), "$word: the result is what the definition says", false, false),
                Check(Var(CHANGED) eq changed, at(), "$word: the changed parameter is what the definition says", false, false),
            ) + if (returning) listOf(fails(FALSE, "the end is reached")) else emptyList(),
        )
    }
    return problem(listOf(MODEL), emptyList(), *methods.toTypedArray())
}

/** The program that the tests of the printer and of the assembly compare with: it has to be a program that Silicon takes. */
internal fun golden(): ViperProblem {
    val i = Var("i"); val n = Var("n")
    fun i32(e: Ex) = App("i32", e)
    val contract = Fact("K\$k\$demo\$next", Forall(listOf("i" to Ty.I32), listOf(listOf(Core("k\$demo\$next", Part.Val, Level.TOP, listOf(i)))), gt(i32(Core("k\$demo\$next", Part.Val, Level.TOP, listOf(i))), i32(i))))
    val sum = Method(
        "k\$demo\$sum", listOf("n" to Ty.I32, "f" to Ty.fn(listOf(Ty.I32), Ty.BOOL)),
        listOf(Assume(contract.switch), Assume(Op(Bin.GE, i32(n), num(0))), Local("res\$", Ty.I32)),
        listOf(
            Comment("var i = 0\nwhile (i < n)"),
            Local("i\$1", Ty.I32, Mark(App("mk32", num(0)))),
            check(Op(Bin.LE, i32(Var("i\$1")), i32(n)), "Demo.kt:5:9 invariant on entry", kept = false, runtime = false),
            Havoc("i\$1", Ty.I32),
            Assume(Op(Bin.LE, i32(Var("i\$1")), i32(n))),
            Choice(
                listOf(
                    Assume(Op(Bin.LT, i32(Var("i\$1")), i32(n))),
                    check(App("app1\$ok", Var("f"), Var("i\$1")), "Demo.kt:6:13 call of a function value", kept = true, runtime = true),
                    Branch(App("app1\$val", Var("f"), Var("i\$1")), listOf(Assign("res\$", Var("i\$1")), Return)),
                    Local("t\$1", Ty.I32),
                    CallCore("t\$1", "k\$demo\$next", listOf(Var("i\$1"))),
                    Assign("i\$1", Var("t\$1")),
                    check(Op(Bin.LE, i32(Var("i\$1")), i32(n)), "Demo.kt:5:9 invariant after a round", kept = false, runtime = false),
                ),
                round = true,
            ),
            Assume(Not(Op(Bin.LT, i32(Var("i\$1")), i32(n)))),
            Branch(Op(Bin.GT, i32(Var("i\$1")), i32(n)), listOf(unreachable("Demo.kt:9:5 error")), listOf(Choice(listOf(Comment("nothing"))))),
            Assign("res\$", n),
        ),
        listOf(check(Op(Bin.LE, i32(res), i32(n)), "Demo.kt:3:5 ensures of sum", kept = false, runtime = false)),
    )
    val one = Method("k\$demo\$one", emptyList(), listOf(Local("res\$", Ty.INT)), listOf(Assign("res\$", num(1))), listOf(check(res eq num(1), "Other.kt:1:20 ensures of one", kept = false, runtime = false)))
    val model = "domain Core\$k\$demo\$next {\r\n  function k\$demo\$next\$\$ok(i: I32): Bool\r\n  function k\$demo\$next\$\$val(i: I32): I32\r\n}\r\n"
    return assemble(
        listOf("// The model of Demo.kt", model), listOf(contract),
        listOf(Proof("demo.sum", "/src/Demo.kt", 3, sum), Proof("demo.one", "/src/Other.kt", 1, one)),
        listOf(ViperSource("/src/Demo.kt", "Demo.kt"), ViperSource("/src/Other.kt", "Other.kt")),
        Samples::class.java.getResource("/korrekt/viper/translator/golden-prelude.vpr")!!.readText(),
    )
}

object Samples {
    /** Writes every sample into a directory of its own in the directory that is the first argument. */
    @JvmStatic fun main(args: Array<String>) {
        val target = File(args[0])
        val samples = linkedMapOf(
            "independent" to ::independent, "kept" to ::kept, "returns" to ::returns, "round" to ::round, "choice" to ::choice, "havoc" to ::havoc, "call" to ::call, "facts" to ::facts,
            "contradiction-sanity-holds" to ::contradiction, "types" to ::types, "places" to ::places, "defined" to ::defined, "golden" to ::golden,
            "equal-1" to { equal(1000, 40, false) }, "equal-2" to { equal(2000, 40, false) }, "equal-3" to { equal(3000, 40, false) }, "equal-broken" to { equal(1000, 40, true) },
        )
        for ((name, make) in samples) { lines = 0; make().write(File(target, name)); println("wrote $name") }
    }
}
