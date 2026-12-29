package korrekt.plugin

import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.path
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.render
import java.io.File
import kotlin.concurrent.thread

private typealias Contract = FunctionTranslator.Contract

/** Proves the [claims] with Lean. */
class Verifier(private val claims: Claims, private val files: List<IrFile>, private val options: Options, private val reporter: Reporter) {
    private val contracts = claims.contracts
    private val work = options.work
    private val lean = LeanToolchain(options.lean, work, options.cache)

    /** A hand-written proof file: `Foo.lean` next to `Foo.kt`. A theorem `<function>.proof` in it replaces the automatic proof. */
    private inner class ProofFile(val source: File, index: Int) {
        val text = source.readText()
        val module = "Proofs${index}_" + source.nameWithoutExtension.replace(Regex("[^A-Za-z0-9_]"), "_")
        val proves = contracts.filter { Regex("theorem\\s+${Regex.escape(it.name)}\\.proof\\b").containsMatchIn(text) }.map { it.name }.toSet()
    }

    private val proofFiles = files.map { File(it.path.removeSuffix(".kt") + ".lean") }.filter { it.exists() }.mapIndexed { i, f -> ProofFile(f, i) }
    private val byHand = proofFiles.flatMap { f -> f.proves.map { it to f } }.toMap()

    /** The report, or null if something is not proved; every reason has been reported as an error. */
    fun run(): String? = try {
        // Everything the verdict depends on. Targets of one module share their claims, so the second one finds the result here.
        val key = sha256(listOf(claims.definitions) + contracts.flatMap { listOf(it.name, it.auto, it.check) } + proofFiles.flatMap { listOf(it.module, it.text) } + lean.identity)
        val proved = File(options.cache, "proved/$key.txt")
        locked(File(options.cache, "proved/$key.lock")) {
            if (options.reuse && proved.exists()) proved.readText().replaceFirst("\n", ", result reused\n")
            else prove()?.also { proved.writeText(it) }
        }
    } catch (e: LeanFailure) { reporter.error(e.message!!); null }

    private val prelude = "import Gen\nset_option experimental.vcgen true\nset_option linter.unusedVariables false\nopen Std.WP Lean.Order\n\n"
    private fun write(module: String, text: String) = File(work, "$module.lean").writeText(text)

    private fun prove(): String? {
        val start = System.nanoTime()
        work.deleteRecursively(); work.mkdirs()
        lean.prepare()
        write("Gen", claims.definitions)
        val automatic = contracts.filter { it.name !in byHand }
        val autoText = StringBuilder(prelude.replace("open Std", "set_option maxHeartbeats 0\nopen Std")); val contractAt = sortedMapOf<Int, Contract>()
        for (c in automatic) { contractAt[autoText.count { it == '\n' } + 1] = c; autoText.append(c.auto).append('\n') }
        write("Auto", autoText.toString())
        for (f in proofFiles) write(f.module, prelude.trimEnd() + "\n" + f.text) // the file's line n becomes line n + 4
        write("Challenge", "import Gen\nopen Std.WP Lean.Order\n" + contracts.joinToString("\n") { "theorem ${it.name}.verified : ${it.name}.Contract := sorry" } + "\n")
        write("Check", (listOf("Gen", "Auto") + proofFiles.map { it.module }).joinToString("\n") { "import $it" } + "\nopen Std.WP Lean.Order\n\n" + contracts.joinToString("\n") { it.check } + "\n")

        val gen = lean.check("Gen")
        if (gen.exit != 0) {
            gen.errors.take(5).forEach { reporter.error(File(work, "Gen.lean").path, maxOf(it.line, 1), 1, "internal error: the generated Lean does not check: ${it.text.take(700)}") }
            return null
        }
        val theorems = contracts.map { "${it.name}.verified" }
        val auto = inBackground { lean.check("Auto", timeoutSec = options.timeout) }
        lean.check("Challenge")
        // What has to be proved is exported and kept in memory before any hand-written Lean gets to run.
        val challenge = lean.export("Challenge", theorems)
        val hand = proofFiles.map { f -> inBackground { lean.check(f.module) } }.map { it() }
        var ok = true
        for ((f, run) in proofFiles.zip(hand)) for (m in run.messages.filter { it.severity == "error" || "declaration uses `sorry`" in it.text }) {
            ok = false; reporter.error(f.source.path, maxOf(1, m.line - 4), 1, "proof does not check: ${m.text.take(900)}")
        }
        val run = auto()
        val (located, general) = run.errors.partition { it.line >= contractAt.firstKeyOrMax() } // general: a timeout or a crash of Lean
        val open = located.groupBy({ m -> contractAt.headMap(m.line + 1).let { it[it.lastKey()]!! } }, { it.text }).toMutableMap()
        fun plain(name: String) = name.replace(Regex("[«»]"), "")
        val done = File(work, "done.txt").let { if (it.exists()) it.readLines().map(::plain).toSet() else emptySet() } // written by `kt_report`
        val unfinished = if (run.timedOut) automatic.filter { it !in open && plain("${it.name}.proof") !in done } else emptyList()
        for (c in unfinished) open[c] = listOf("the proof was not finished after ${options.timeout} s, so nobody knows if it is right; split the function, or make its contract shorter")
        if (unfinished.isEmpty()) for (m in general) { ok = false; reporter.error("Lean could not finish the automatic proofs, so functions without a message of their own may be unproved too: ${m.text.take(500)}") }
        if (open.isNotEmpty()) { ok = false; explain(open) }
        if (!ok) return null

        for (m in lean.check("Check").errors) { ok = false; reporter.error("final check failed: ${m.text.take(900)}") }
        if (!ok) return null
        lean.compare(challenge, lean.export("Check", theorems), theorems)?.let { reporter.error("proofs rejected by the independent kernel check: $it"); return null }

        val width = contracts.maxOf { readableName(it).length }
        return "${contracts.size} functions proved (${automatic.size} automatically, ${byHand.size} by hand) in ${"%.1f".format(java.util.Locale.ROOT, (System.nanoTime() - start) / 1e9)} s\n" +
            contracts.joinToString("\n") { "  ${readableName(it).padEnd(width)}  ${byHand[it.name]?.let { f -> "by hand, ${f.source.name}" } ?: "automatically"}" }
    }

    /** One compiler error per open goal, at the contract, invariant or operation that could not be proved. */
    private fun explain(open: Map<Contract, List<String>>) {
        val examples = counterexamples(open.keys.toList())
        for ((c, goals) in open) {
            val function = readableName(c).substringAfterLast('.')
            val proofFile = File(c.file.path).nameWithoutExtension + ".lean"
            val note = examples[c.name] ?: if (c.cex.isEmpty()) "\n  not searched for a counterexample, because there are functions among the arguments or in the result: the claim may be true and need a proof in $proofFile, or a stronger contract" else
                "\n  no counterexample found by testing: the claim may be true and need a proof in $proofFile, or a stronger contract or invariant"
            // Show the counterexample at the claim it violates, if that one is open.
            val returns = "-> returns" in note
            val best = goals.take(4).indexOfFirst { ("ensures of" in it.substringBefore('⟧') || "of the result" in it.substringBefore('⟧')) == returns }.coerceAtLeast(0)
            goals.take(4).forEachIndexed { i, goal ->
                val m = Regex("KT-OPEN⟦(.*?)⟧⟦(.*?)⟧⟦(.*)⟧", RegexOption.DOT_MATCHES_ALL).find(goal)
                val at = m?.let { Regex("(.+?\\.kt):(\\d+):(\\d+) (.*)").matchEntire(it.groupValues[1]) }
                val text = if (m == null) "cannot prove $function: ${goal.take(500)}" else
                    "cannot prove in $function: ${at?.groupValues?.get(4) ?: "obligation"}\n  goal:  ${readable(m.groupValues[2], c)}\n  given: ${given(m.groupValues[3], c)}"
                val file = at?.let { a -> files.firstOrNull { claims.core.label(it) == a.groupValues[1] } } ?: c.file
                val line = at?.groupValues?.get(2)?.toInt() ?: (c.file.fileEntry.getLineNumber(c.fn.startOffset) + 1)
                reporter.error(file.path, line, at?.groupValues?.get(3)?.toInt() ?: 1, text + if (i == best) note else "")
            }
        }
    }

    private fun java.util.SortedMap<Int, Contract>.firstKeyOrMax() = if (isEmpty()) Int.MAX_VALUE else firstKey()

    private fun readableName(c: Contract): String {
        val f = c.fn
        claims.core.lambdas[f]?.let { l -> return readableName(l.owner) + ", lambda in line ${c.file.fileEntry.getLineNumber(l.source.startOffset) + 1}" }
        return readableName(f)
    }
    private fun readableName(f: IrFunction): String {
        val name = if (f is IrConstructor) f.parentAsClass.kotlinFqName.asString() + " (init)"
        else ((f as IrSimpleFunction).correspondingPropertySymbol?.owner?.name ?: f.name).asString().let { f.kotlinFqName.parent().asString().removeSuffix(".$it") + "." + it }
        val sameName = contracts.count { it.fn is IrSimpleFunction && it.fn.kotlinFqName == f.kotlinFqName } > 1
        return if (sameName) "$name(${f.parameters.joinToString { it.type.render().substringAfterLast('.') }})" else name
    }
    /** Lean's notation, made to look like the Kotlin source again as far as possible. */
    private fun readable(s: String, c: Contract) = c.renamed.entries.fold(s) { text, (lean, kotlin) -> text.replace(Regex("(?<![\\w.])${Regex.escape(lean)}(?!\\w)"), kotlin) }.replace(Regex("Kt\\.At \"[^\"]*\"|Kt\\."), "").replace(Regex("\\s+"), " ")
        .replace(Regex("[«»✝¹²³⁴⁵⁶⁷⁸⁹⁰]"), "").replace(".toInt", "").replace("¬¬", "").replace("True ∧ ", "")
        .replace(Regex("\\((\\w+)\\)"), "$1").replace(Regex("([\\w.]+)\\.Inv'"), "$1 passed its init check").trim()
    /** Hypotheses, without the contracts of called functions. */
    private fun given(s: String, c: Contract) = s.split("; ").filter { '⦃' !in it && !it.startsWith("∀ (a0 ") } // contracts of other functions
        .joinToString("; ") { readable(it, c) }.take(400)

    /** Runs the generated model on boundary values; the first violated contract is a real counterexample. */
    private val numbers = Regex("(?<![\\w.:\"])\\d{2,19}(?![\\w.:])").findAll(claims.definitions.lines().filter { "Kt.At" in it || ".toInt" in it }.joinToString("\n") { it.replace(Regex("\"[^\"]*\""), "") }).map { it.value }.distinct().take(60).toList()

    private fun counterexamples(failing: List<Contract>): Map<String, String> =
        failing.filter { it.cex.isNotEmpty() }.mapIndexed { i, c ->
            write("Cex$i", "import Gen\nset_option synthInstance.maxSize 100000\nset_option synthInstance.maxHeartbeats 0\nopen Std.WP Lean.Order\ndef constants : Array Int := #[${numbers.joinToString()}]\n${c.cex}\n")
            c to inBackground { lean.check("Cex$i", olean = false, timeoutSec = 20) }
        }.mapNotNull { (c, run) ->
            val result = run()
            val found = result.messages.firstNotNullOfOrNull { Regex("KT-CEX⟦(.*?)⟧⟦(.*?)⟧⟦(.*)⟧", RegexOption.DOT_MATCHES_ALL).find(it.text) }
            when {
                found != null -> c.name to "\n  counterexample (executed): ${found.groupValues[2].ifEmpty { "no arguments" }} -> ${found.groupValues[3]}"
                result.errors.isNotEmpty() -> c.name to "\n  no counterexample: the search itself failed (${result.errors.first().text.lines().first().take(150)})"
                else -> null
            }
        }.toMap()

    /** Starts [body] on its own thread; the returned function waits for the result. */
    private fun <T> inBackground(body: () -> T): () -> T {
        var result: Result<T>? = null
        val t = thread { result = runCatching(body) }
        return { t.join(); result!!.getOrThrow() }
    }
}
