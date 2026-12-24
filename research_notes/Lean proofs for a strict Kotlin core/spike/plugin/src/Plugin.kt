package korrekt.plugin

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageLocation
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.AbstractCliOption
import org.jetbrains.kotlin.compiler.plugin.CliOption
import org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.CompilerConfigurationKey
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.expressions.*
import org.jetbrains.kotlin.ir.util.*
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

const val PLUGIN_ID = "korrekt"
val OPTIONS = CompilerConfigurationKey<Map<String, String>>("korrekt options")

class KorrektCommandLineProcessor : CommandLineProcessor {
    override val pluginId = PLUGIN_ID
    override val pluginOptions = listOf("dump", "core", "lean", "work", "rt", "verify", "boundary").map { CliOption(it, "<value>", "korrekt option $it", required = false) }
    override fun processOption(option: AbstractCliOption, value: String, configuration: CompilerConfiguration) {
        configuration.put(OPTIONS, (configuration.get(OPTIONS) ?: emptyMap()) + (option.optionName to value))
    }
}

class KorrektRegistrar : CompilerPluginRegistrar() {
    override val pluginId = PLUGIN_ID
    override val supportsK2 = true
    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        val o = configuration.get(OPTIONS) ?: emptyMap()
        val mc = configuration.get(CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY) ?: MessageCollector.NONE
        IrGenerationExtension.registerExtension(Korrekt(o, mc))
    }
}

class LeanMessage(val severity: String, val line: Int, val text: String)
class LeanRun(val module: String, val messages: List<LeanMessage>, val exit: Int, val millis: Long, val stdout: String)

class Korrekt(private val o: Map<String, String>, private val mc: MessageCollector) : IrGenerationExtension {
    private fun report(sev: CompilerMessageSeverity, path: String?, line: Int, col: Int, msg: String) =
        mc.report(sev, msg, if (path == null) null else CompilerMessageLocation.create(path, line, col, runCatching { File(path).readLines()[line - 1] }.getOrNull()))

    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        o["dump"]?.let { File(it).writeText(moduleFragment.dump()) }
        val pkg = o["core"] ?: return
        val files = moduleFragment.files.filter { val p = it.packageFqName.asString(); p == pkg || p.startsWith("$pkg.") }
        if (files.isEmpty()) return
        val t0 = System.nanoTime()
        val gen = translate(files) ?: return
        val t1 = System.nanoTime()
        val ok = if (o["verify"] == "false") true else verify(gen, files)
        val t2 = System.nanoTime()
        report(CompilerMessageSeverity.WARNING, null, 0, 0, "korrekt: ${gen.size} core functions, translation ${(t1 - t0) / 1_000_000} ms, Lean ${(t2 - t1) / 1_000_000} ms, ${if (o["verify"] == "false") "verification skipped" else if (ok) "all proved" else "NOT proved"}")
        // Only proved code loses its clauses; otherwise an error was reported and no class files are written.
        if (ok) files.forEach { it.accept(Eraser, null) }
    }

    // ---------------------------------------------------------------- translation

    private val work get() = File(o["work"] ?: "korrekt-work")
    private fun err(f: IrFile, e: IrElement?, m: String) {
        val at = e ?: f; val entry = f.fileEntry
        report(CompilerMessageSeverity.ERROR, entry.name, entry.getLineNumber(at.startOffset) + 1, entry.getColumnNumber(at.startOffset) + 1, "[korrekt] $m")
    }

    private fun translate(files: List<IrFile>): List<FunctionTranslator.Contract>? {
        val core = Core(files); var bad = false
        fun <T> guard(f: IrFile, body: () -> T): T? = try { body() } catch (u: Unsupported) { bad = true; err(f, u.element, "outside the strict core: ${u.message}"); null }
        for (f in files) for (d in f.declarations) if (d !is IrClass && d !is IrSimpleFunction) guard(f) { fail(d, "top-level ${if (d is IrProperty) "property ${d.name}" else "declaration"} (state and constants are not core declarations yet)") }
        for (c in core.classes) guard(c.file) { core.checkClass(c) }
        if (bad) return null
        val types = guard(files[0]) { core.emitTypes() } ?: return null
        val trs = core.functions.mapNotNull { f -> guard(f.file) { FunctionTranslator(core, f.file, f) } }
        val defs = trs.mapNotNull { t -> guard(t.file) { t.fn to t.definition() } }.toMap()
        val contracts = trs.mapNotNull { t -> guard(t.file) { t.fn to t.contract() } }.toMap()
        // Callers outside the core are not verified, so a public function must not depend on them keeping a precondition.
        if (o["boundary"] == "total") for (t in trs) t.clauses.firstOrNull { it.fq() == DSL + "requires" }?.let { c ->
            if (t.fn.visibility.isPublicAPI) guard(t.file) { fail(c, "public core function ${t.fn.name} has a precondition its unverified callers could break; make it internal, or return a sealed error instead") } }
        if (bad) return null
        // Code and loop invariants must see the functions they mention; requires/ensures come after all definitions.
        fun invariantCalls(f: IrSimpleFunction) = (f.body as IrBlockBody).statements.let { b -> if (b.any { x -> x.returnsInLoop(f) }) b else b.dropWhile { it.specCall() != null } }.flatMap { it.calls() }
        val order = guard(files[0]) { topo(core.functions, { f -> invariantCalls(f).map { it.symbol.owner }.filter { it in core.functions && it != f }.toSet() }) { fail(it, "mutual recursion (${it.name}) is not supported yet") } } ?: return null
        val inClauses = core.functions.flatMap { f -> f.calls().filter { it.specCall() != null }.flatMap { it.calls() } }.map { it.symbol.owner }.toSet()
        val gen = buildString {
            appendLine("/- Generated by korrekt from package ${files[0].packageFqName}. Do not edit. -/\nimport Korrekt.Rt\nset_option experimental.vcgen true\nset_option experimental.intrinsic true\nset_option linter.unusedVariables false\nopen Std.WP Lean.Order\n")
            appendLine(types)
            for (f in order) {
                appendLine(defs.getValue(f))
                // Functions used in contracts are transparent to the prover.
                if (f in inClauses && f.calls().none { it.fq() == DSL + "invariant" }) appendLine("attribute [grind =] ${core.name(f)}\n")
            }
            for (f in order) appendLine(contracts.getValue(f).text)
        }
        work.mkdirs(); File(work, "Gen.lean").writeText(gen)
        return order.map { contracts.getValue(it) }
    }

    // ---------------------------------------------------------------- proving

    private fun lean(module: String, olean: Boolean = true, timeoutSec: Long = 120): LeanRun {
        val t = System.nanoTime()
        val cmd = mutableListOf(File(o.getValue("lean"), "bin/lean").path, "--json", "-R", work.path)
        if (olean) cmd += listOf("-o", File(work, "$module.olean").path)
        cmd += File(work, "$module.lean").path
        val p = ProcessBuilder(cmd).redirectErrorStream(true).apply { environment()["LEAN_PATH"] = work.path + File.pathSeparator + o.getValue("rt") }.start()
        val sb = StringBuilder(); val r = thread { p.inputStream.bufferedReader().forEachLine { synchronized(sb) { sb.appendLine(it) } } }
        if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) { p.destroyForcibly(); r.join(1000); return LeanRun(module, listOf(LeanMessage("error", 0, "Lean timed out after $timeoutSec s")), 124, timeoutSec * 1000, "") }
        r.join()
        val msgs = sb.lines().filter { it.startsWith("{") }.map { l ->
            LeanMessage(Regex("\"severity\":\"(\\w+)\"").find(l)?.groupValues?.get(1) ?: "error", Regex("\"pos\":\\{[^}]*\"line\":(\\d+)").find(l)?.groupValues?.get(1)?.toInt() ?: 0, jsonString(l, "data"))
        }
        return LeanRun(module, msgs, p.exitValue(), (System.nanoTime() - t) / 1_000_000, sb.toString())
    }

    private fun tool(cmd: List<String>): Pair<Int, ByteArray> {
        val bin = File(o.getValue("lean"), "bin").absolutePath
        val p = ProcessBuilder(listOf("$bin/${cmd[0]}") + cmd.drop(1)).redirectErrorStream(cmd[0] == "lake").apply {
            environment()["LEAN_PATH"] = work.absolutePath + File.pathSeparator + File(o.getValue("rt")).absolutePath; environment()["PATH"] = bin + File.pathSeparator + environment()["PATH"] }.start()
        val out = p.inputStream.readBytes(); return p.waitFor() to out
    }
    /** Constants the comparator looks up in every export (Lean 4.37.1). */
    private val base = listOf("propext", "Quot.sound", "Classical.choice", "Nat.add", "Nat.sub", "Nat.mul", "Nat.pow", "Nat.gcd", "Nat.div", "Nat.mod", "Nat.beq", "Nat.ble", "Nat.land", "Nat.lor", "Nat.xor", "Nat.shiftLeft", "Nat.shiftRight", "String.ofList", "Char.ofNat", "List", "eagerReduce", "Nat", "String", "Char", "optParam", "autoParam", "semiOutParam", "outParam", "String.mk")
    private fun export(module: String, cs: List<FunctionTranslator.Contract>, runs: MutableList<LeanRun>): ByteArray? {
        val t = System.nanoTime(); val (code, out) = tool(listOf("leanexport", module, "--") + cs.map { it.name + ".verified" } + base)
        runs += LeanRun("export $module", emptyList(), code, (System.nanoTime() - t) / 1_000_000, "")
        if (code != 0) { report(CompilerMessageSeverity.ERROR, null, 0, 0, "[korrekt] cannot export $module"); return null }
        return out
    }

    private fun jsonString(l: String, key: String): String {
        val i = l.indexOf("\"$key\":\""); if (i < 0) return ""
        val sb = StringBuilder(); var j = i + key.length + 4
        while (l[j] != '"') { if (l[j] == '\\') { j++; when (l[j]) { 'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'u' -> { sb.append(l.substring(j + 1, j + 5).toInt(16).toChar()); j += 4 }; else -> sb.append(l[j]) } } else sb.append(l[j]); j++ }
        return sb.toString()
    }

    private fun verify(cs: List<FunctionTranslator.Contract>, files: List<IrFile>): Boolean {
        val prelude = "import Gen\nset_option experimental.vcgen true\nset_option linter.unusedVariables false\nopen Std.WP Lean.Order\n\n"
        // Sidecars: Foo.lean next to Foo.kt. A theorem `<function>.proof` there replaces the automatic proof.
        val sidecars = files.mapNotNull { f -> File(f.fileEntry.name.removeSuffix(".kt") + ".lean").takeIf { it.exists() } }
        val manual = HashMap<String, File>()
        val sideModules = sidecars.map { f ->
            val text = f.readText(); val m = "Proofs_" + f.nameWithoutExtension
            for (c in cs) if (Regex("theorem\\s+${Regex.escape(c.name)}\\.proof\\b").containsMatchIn(text)) manual[c.name] = f
            File(work, "$m.lean").writeText(prelude.trimEnd() + " " + text); m to f // same line numbers + 4
        }
        val auto = cs.filter { it.name !in manual }
        val autoText = StringBuilder(prelude); val lineOf = sortedMapOf<Int, FunctionTranslator.Contract>()
        for (c in auto) { lineOf[autoText.count { it == '\n' } + 1] = c; autoText.append(c.auto).append('\n') }
        File(work, "Auto.lean").writeText(autoText.toString())
        File(work, "Check.lean").writeText((listOf("Gen", "Auto") + sideModules.map { it.first }).joinToString("\n") { "import $it" } + "\nopen Std.WP Lean.Order\n\n" +
            cs.joinToString("\n") { it.check } + "\n")

        val runs = mutableListOf<LeanRun>()
        val g = lean("Gen"); runs += g
        val internal = g.messages.filter { it.severity == "error" }
        if (g.exit != 0) { internal.take(5).forEach { report(CompilerMessageSeverity.ERROR, File(work, "Gen.lean").path, maxOf(it.line, 1), 1, "[korrekt] internal error: generated Lean does not check: ${it.text.take(700)}") }; return false }
        // The statements to be proved, exported and kept in memory before any hand-written Lean gets to run.
        File(work, "Challenge.lean").writeText("import Gen\nopen Std.WP Lean.Order\n" + cs.joinToString("\n") { "theorem ${it.name}.verified : ${it.name}.Contract := sorry" } + "\n")
        val autoRun = arrayOfNulls<LeanRun>(1); val autoThread = thread { autoRun[0] = lean("Auto") }
        runs += lean("Challenge")
        val challenge = export("Challenge", cs, runs) ?: run { autoThread.join(); return false }
        val slots = arrayOfNulls<LeanRun>(1 + sideModules.size)
        (sideModules.mapIndexed { i, (m, _) -> thread { slots[i + 1] = lean(m) } }).forEach { it.join() }
        autoThread.join(); slots[0] = autoRun[0]
        runs += slots.map { it!! }

        var ok = true
        val open = LinkedHashMap<FunctionTranslator.Contract, MutableList<String>>()
        for (m in slots[0]!!.messages.filter { it.severity == "error" }) open.getOrPut(lineOf.headMap(m.line + 1).let { it[it.lastKey()]!! }) { mutableListOf() } += m.text
        val byName = cs.associateBy { it.name }
        for ((i, s) in sideModules.withIndex()) for (m in slots[i + 1]!!.messages.filter { it.severity == "error" || it.text.contains("declaration uses `sorry`") }) {
            ok = false; report(CompilerMessageSeverity.ERROR, s.second.path, maxOf(1, m.line - 3), 1, "[korrekt] proof does not check: ${m.text.take(900)}")
        }
        if (open.isNotEmpty()) {
            ok = false
            val cex = counterexamples(open.keys.toList(), runs)
            for ((c, goals) in open) {
                val head = c.name.substringAfterLast('.')
                val note = cex[c.name]?.let { "\n  counterexample (executed): $it" } ?: "\n  no counterexample found on boundary values: the claim may be true and need a proof in ${File(c.file.fileEntry.name).nameWithoutExtension}.lean, or a stronger contract or invariant"
                goals.take(4).forEachIndexed { i, t ->
                    val m = Regex("KT-OPEN⟦(.*?)⟧⟦(.*?)⟧⟦(.*)⟧", RegexOption.DOT_MATCHES_ALL).find(t)
                    val at = m?.groupValues?.get(1)?.let { Regex("(\\S+\\.kt):(\\d+):(\\d+) (.*)").matchEntire(it) }
                    val text = if (m != null) "cannot prove in $head: ${at?.groupValues?.get(4) ?: "obligation"}\n  goal:  ${m.groupValues[2].replace(Regex("\\s+"), " ")}\n  given: ${m.groupValues[3].replace(Regex("Kt\\.At \"[^\"]*\"|Kt\\."), "").replace(Regex("\\s+"), " ").take(400)}" else "cannot prove $head: ${t.take(500)}"
                    val path = at?.let { a -> files.firstOrNull { it.name == a.groupValues[1] }?.fileEntry?.name } ?: c.file.fileEntry.name
                    val line = at?.groupValues?.get(2)?.toInt() ?: (c.file.fileEntry.getLineNumber(c.fn.startOffset) + 1)
                    report(CompilerMessageSeverity.ERROR, path, line, at?.groupValues?.get(3)?.toInt() ?: 1, "[korrekt] $text" + if (i == 0) note else "")
                }
            }
        }
        if (ok) {
            val ck = lean("Check"); runs += ck
            for (m in ck.messages.filter { it.severity == "error" }) { ok = false; report(CompilerMessageSeverity.ERROR, null, 0, 0, "[korrekt] final check failed: ${m.text.take(900)}") }
            // Verdict: a fresh process that never loads the proofs' code compares statements and axioms and replays every proof in the kernel.
            if (ok) {
                val solution = export("Check", cs, runs)
                if (solution == null) ok = false else {
                    File(work, "Challenge.export").writeBytes(challenge); File(work, "Check.export").writeBytes(solution)
                    File(work, "comparator.json").writeText("""{"challenge_module":"Challenge","solution_module":"Check","theorem_names":[${cs.joinToString { "\"${it.name}.verified\"" }}],"permitted_axioms":["propext","Quot.sound","Classical.choice"]}""")
                    val t = System.nanoTime()
                    val (code, out) = tool(listOf("lake", "comparator", "--config=" + File(work, "comparator.json").path, "--challenge-from-export=" + File(work, "Challenge.export").path,
                        "--solution-from-export=" + File(work, "Check.export").path, "--inadvisably-no-sandbox"))
                    runs += LeanRun("comparator", emptyList(), code, (System.nanoTime() - t) / 1_000_000, "")
                    if (code != 0) { ok = false; report(CompilerMessageSeverity.ERROR, null, 0, 0, "[korrekt] proofs rejected by the independent kernel check: ${String(out).lines().filter { "WARNING" !in it }.joinToString(" ").take(600)}") }
                }
            }
            if (ok) File(work, "report.txt").writeText(cs.joinToString("\n") { "${it.name}: proved ${manual[it.name]?.let { f -> "by hand (${f.name})" } ?: "automatically"}" } + "\n")
        }
        File(work, "timing.txt").writeText(runs.joinToString("\n") { "${it.module} ${it.millis} ms" } + "\n")
        return ok && byName.isNotEmpty()
    }

    private fun counterexamples(cs: List<FunctionTranslator.Contract>, runs: MutableList<LeanRun>): Map<String, String> {
        val out = HashMap<String, String>()
        cs.filter { it.cex.isNotEmpty() }.mapIndexed { i, c -> thread {
            File(work, "Cex$i.lean").writeText("import Gen\nopen Std.WP Lean.Order\n${c.cex}\n")
            val r = lean("Cex$i", olean = false, timeoutSec = 20)
            r.messages.forEach { m -> Regex("KT-CEX⟦(.*?)⟧⟦(.*?)⟧⟦(.*)⟧", RegexOption.DOT_MATCHES_ALL).find(m.text)?.let { g -> synchronized(out) { out[g.groupValues[1]] = "${g.groupValues[2]} -> ${g.groupValues[3]}" } } }
            synchronized(runs) { runs += r }
        } }.forEach { it.join() }
        return out
    }
}

private fun IrStatement.returnsInLoop(f: IrSimpleFunction): Boolean {
    var hit = false
    acceptChildrenVoid(object : IrVisitorVoid() {
        var depth = if (this@returnsInLoop is IrLoop) 1 else 0
        override fun visitElement(element: IrElement) {
            if (element is IrReturn && depth > 0 && element.returnTargetSymbol == f.symbol) hit = true
            if (element is IrLoop) depth++; element.acceptChildrenVoid(this); if (element is IrLoop) depth--
        }
    })
    return hit
}

/** Deletes contract clauses from proved code. */
object Eraser : IrVisitorVoid() {
    override fun visitElement(element: IrElement) {
        val list: MutableList<IrStatement>? = when (element) { is IrBlockBody -> element.statements; is IrContainerExpression -> element.statements; else -> null }
        list?.removeAll { it.specCall() != null }
        element.acceptChildrenVoid(this)
    }
}
