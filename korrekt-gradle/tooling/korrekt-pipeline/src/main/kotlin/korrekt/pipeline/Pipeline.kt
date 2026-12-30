package korrekt.pipeline

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedDeque
import java.util.concurrent.atomic.AtomicBoolean

/*
 * A build is a list of stages, and a stage is a list of steps: checks, translations, proofs. The steps of one stage do not depend on each
 * other. After a stage in which a step reported an error, the pipeline stops. What a step needs from earlier ones and what it leaves for
 * later ones goes through the Run, under Keys. So a step can be replaced by another one that provides the same, and steps that only work
 * with text, files and processes can run at the same time.
 */

/** The name under which a step leaves something of type [T] for the steps after it. */
class Key<T : Any>(val name: String) { override fun toString() = name }

interface Step {
    val name: String
    /** What earlier stages have to provide. The pipeline looks at this before it starts, so a combination that cannot work fails at once. */
    val needs: List<Key<*>> get() = emptyList()
    val provides: List<Key<*>> get() = emptyList()
    /**
     * True: it may run at the same time as the other steps of its stage. Only for a step that shares nothing with them but the [Run], because
     * it works with text, files and processes. The compiler's tree of the program is not made for several threads, so steps that read it say false.
     */
    val concurrent: Boolean get() = false
    fun run(run: Run)
}

/**
 * Steps that do not need each other's results. Those that are not [Step.concurrent] run one after the other, in the order of the list.
 * All messages appear in the order of the list as well, however the steps ran.
 */
class Stage(val name: String, steps: List<Step>) {
    constructor(name: String, vararg steps: Step) : this(name, steps.toList())
    val steps: MutableList<Step> = steps.toMutableList()
}

/** The steps do not fit together, or a setting names something that is not there. */
class Misconfigured(message: String) : Exception(message)

class Pipeline(stages: List<Stage>) {
    constructor(vararg stages: Stage) : this(stages.toList())
    val stages: MutableList<Stage> = stages.toMutableList()

    // ---------------------------------------------------------------- changing it, before it runs

    fun find(stage: String): Stage? = stages.firstOrNull { it.name == stage }
    fun stage(name: String): Stage = find(name) ?: throw Misconfigured("there is no stage '$name'; the stages are: ${stages.joinToString { it.name }}")
    fun add(stage: String, step: Step) { stage(stage).steps += step }
    /** Puts [by] where the step called [step] was. */
    fun replace(step: String, by: Step) { val (s, i) = place(step); s.steps[i] = by }
    fun remove(step: String) { val (s, i) = place(step); s.steps.removeAt(i) }
    fun before(stage: String, new: Stage) { stages.add(stages.indexOf(stage(stage)), new) }
    fun after(stage: String, new: Stage) { stages.add(stages.indexOf(stage(stage)) + 1, new) }

    private fun place(step: String): Pair<Stage, Int> = stages.firstNotNullOfOrNull { s -> s.steps.indexOfFirst { it.name == step }.takeIf { it >= 0 }?.let { s to it } }
        ?: throw Misconfigured("there is no step '$step'; the steps are: ${stages.flatMap { it.steps }.joinToString { it.name }}")

    // ---------------------------------------------------------------- looking at it

    /** Why these steps cannot work together, if [given] is there from the start. Empty: they can. */
    fun flaws(given: Collection<Key<*>> = emptyList()): List<String> {
        val flaws = mutableListOf<String>(); val there = given.toMutableSet()
        stages.groupBy { it.name }.filter { it.value.size > 1 }.keys.forEach { flaws += "two stages are called '$it'" }
        stages.flatMap { it.steps }.groupBy { it.name }.filter { it.value.size > 1 }.keys.forEach { flaws += "two steps are called '$it'" }
        for (stage in stages) {
            for (step in stage.steps) for (k in step.needs) if (k !in there) {
                val later = stages.flatMap { s -> s.steps.filter { k in it.provides }.map { "'${it.name}' in stage '${s.name}'" } }
                flaws += "step '${step.name}' in stage '${stage.name}' needs '$k', " + if (later.isEmpty()) "which no step provides" else "but that only comes from ${later.joinToString()}, which is not in an earlier stage"
            }
            stage.steps.forEach { there += it.provides }
        }
        return flaws
    }

    /** One line for each stage: `translate: lean translation -> problems`. */
    fun describe(): String = stages.joinToString("\n") { s ->
        "${s.name}: " + s.steps.joinToString(", ") { it.name + (if (it.concurrent) " (concurrent)" else "") + if (it.provides.isEmpty()) "" else " -> ${it.provides.joinToString(" + ")}" }.ifEmpty { "nothing" }
    }

    // ---------------------------------------------------------------- running it

    /**
     * Runs the stages in order. [given] puts in what is there from the start. Returns true if every stage ran and nothing reported an error.
     * An exception of a step ends the run and comes out here, after the messages of the stage.
     */
    fun run(settings: Settings, messages: Messages, given: (Run) -> Unit = {}): Boolean {
        val shared = Shared(settings, Workers(settings.parallel)); val trace = mutableListOf<String>()
        try {
            Run(shared, "the start").also(given).flush(messages)
            if (shared.failed.get()) return false
            flaws(shared.values.keys).let { if (it.isNotEmpty()) throw Misconfigured(it.joinToString("; ")) }
            for (stage in stages) {
                run(stage, shared, messages, trace)
                if (shared.failed.get()) return false
                if (shared.stopped.get()) return true
            }
            return true
        } finally {
            try { while (true) (shared.deferred.pollFirst() ?: break)() } finally {
                shared.workers.close()
                settings.trace?.apply { parentFile?.mkdirs(); writeText(trace.joinToString("") { "$it\n" }) }
            }
        }
    }

    private fun run(stage: Stage, shared: Shared, messages: Messages, trace: MutableList<String>) {
        val steps = stage.steps.toList(); val runs = steps.map { Run(shared, it.name) }; val millis = LongArray(steps.size)
        fun work(i: Int) { val start = System.nanoTime(); try { steps[i].run(runs[i]) } finally { millis[i] = (System.nanoTime() - start) / 1_000_000 } }
        val apart = if (shared.workers.parallel && steps.size > 1) steps.indices.filter { steps[it].concurrent } else emptyList()
        val waiting = apart.map { i -> i to shared.workers.start { work(i) } }
        val failures = arrayOfNulls<Throwable>(steps.size)
        for (i in steps.indices) if (i !in apart) try { work(i) } catch (t: Throwable) { failures[i] = t; break }
        for ((i, wait) in waiting) try { wait() } catch (t: Throwable) { failures[i] = t }
        for (i in steps.indices) {
            runs[i].flush(messages)
            trace += "${stage.name}/${steps[i].name}: ${millis[i]} ms" + (if (i in apart) ", concurrent" else "") + (if (runs[i].failed || failures[i] != null) ", failed" else "")
        }
        failures.firstOrNull { it != null }?.let { throw it }
    }
}

internal class Shared(val settings: Settings, val workers: Workers) {
    val values = ConcurrentHashMap<Key<*>, Any>()
    val failed = AtomicBoolean(); val stopped = AtomicBoolean()
    val deferred = ConcurrentLinkedDeque<() -> Unit>()
}

/** What a step sees of the build: the settings, what other steps left, and where its messages go. */
class Run internal constructor(private val shared: Shared, private val step: String) {
    val settings: Settings get() = shared.settings
    val workers: Workers get() = shared.workers

    // ---------------------------------------------------------------- what steps hand to each other

    operator fun <T : Any> get(key: Key<T>): T = find(key) ?: throw IllegalStateException("korrekt: '$step' needs '$key', and nothing has provided it")
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> find(key: Key<T>): T? = shared.values[key] as T?
    operator fun <T : Any> set(key: Key<T>, value: T) { shared.values[key] = value }
    /** What is there under [key], or what [create] makes now. For something that several steps add to, whichever comes first. */
    fun <T : Any> getOrPut(key: Key<T>, create: () -> T): T = synchronized(shared.values) { find(key) ?: create().also { set(key, it) } }

    // ---------------------------------------------------------------- messages

    private val messages = mutableListOf<Message>()
    @Volatile private var errors = false
    /**
     * This step has reported an error. Errors of earlier stages never get this far, because the pipeline stops after them. Those of the
     * other steps of this stage do not count: with them, the answer would depend on who is faster.
     */
    val failed: Boolean get() = errors

    fun report(message: Message) { synchronized(messages) { messages += message }; if (message.severity == Severity.ERROR) errors = true }
    fun info(text: String) = report(Message(Severity.INFO, text))
    fun warn(text: String) = report(Message(Severity.WARNING, text))
    fun error(text: String) = report(Message(Severity.ERROR, text))
    fun error(path: String, line: Int, column: Int, text: String) = report(Message(Severity.ERROR, text, path, line, column))

    internal fun flush(to: Messages) {
        val all = synchronized(messages) { messages.toList().also { messages.clear() } }
        all.forEach { to.report(it) }
        if (errors) shared.failed.set(true)
    }

    // ---------------------------------------------------------------- the end

    /** There is nothing more to do, and that is no error: the stages after this one do not run. */
    fun stop() { shared.stopped.set(true) }
    /** [action] runs when the pipeline ends, however it ends. The last one registered runs first. */
    fun defer(action: () -> Unit) { shared.deferred.addFirst(action) }
}
