package korrekt.plugin

import korrekt.frontend.CORE
import korrekt.frontend.Core
import korrekt.frontend.Program
import korrekt.frontend.Translation
import korrekt.frontend.Translator
import korrekt.frontend.error
import korrekt.lean.LeanProblem
import korrekt.pipeline.Check
import korrekt.pipeline.Checker
import korrekt.pipeline.Extension
import korrekt.pipeline.Pipeline
import korrekt.pipeline.Problem
import korrekt.pipeline.Run
import korrekt.pipeline.Settings
import korrekt.pipeline.Stages
import korrekt.pipeline.Verdict
import korrekt.viper.ViperCheck
import korrekt.viper.ViperFunction
import korrekt.viper.ViperProblem
import korrekt.viper.ViperSource
import org.jetbrains.kotlin.ir.declarations.path
import java.io.File

/*
 * Parts of a pipeline for ExchangeTest, written as somebody would write them who tries another prover. They are found like real ones: by
 * the files in src/test/resources/META-INF/services. So they are there in every test, and do nothing until an option names them.
 */

/** A "problem" that needs no prover: the names of the functions. */
class Names(val names: List<String>) : Problem {
    override val format get() = "names"
    override val claims get() = names.size
    override fun write(directory: File) { directory.mkdirs(); File(directory, "names.txt").writeText(names.joinToString("\n")) }
}

class NamesTranslator : Translator {
    override val name = "names"
    override val format = "names"
    override fun translation(core: Core) = object : Translation {
        override fun problem(program: Program, run: Run): Problem = Names(program.core.functions.map { it.name.asString() }.sorted())
    }
}

/** Writes nothing, and does not say why. */
class NoTranslator : Translator {
    override val name = "nothing"
    override val format = "names"
    override fun translation(core: Core) = object : Translation {
        override fun problem(program: Program, run: Run): Problem? = null
    }
}

/**
 * Writes a Viper problem without looking at the code: one claim about the function `twice` of `data/exchange`, at its `ensures`. The claim
 * holds, unless `set=fixed.claim=<claim>` gives another one. With it, the Viper checker can be tried behind a real compilation.
 */
class FixedViper : Translator {
    override val name = "fixed"
    override val format = ViperProblem.FORMAT
    override fun translation(core: Core) = object : Translation {
        override fun problem(program: Program, run: Run): Problem {
            val file = core.files.single { f -> f.declarations.any { it is org.jetbrains.kotlin.ir.declarations.IrSimpleFunction && it.name.asString() == "twice" } }
            val text = listOf(
                "method sanity\$() {",
                "  assert false",
                "}",
                "method twice\$\$proof(x: Int) returns (r: Int)",
                "  requires 0 <= x && x <= 1000",
                "{",
                "  r := x + x",
                "  var c\$1: Bool",
                "  if (c\$1) { assert ${run.settings["fixed.claim"] ?: "r == 2 * x"}   // ${core.label(file)}:7:5 ensures of twice",
                "    inhale false }",
                "}",
            ).joinToString("") { "$it\n" }
            return ViperProblem(text, listOf(ViperFunction("twice\$\$proof", "bank.core.twice", file.path, 5, 4, 11)), listOf(ViperCheck(9, core.label(file), 7, 5, "ensures of twice", 0)), 2,
                core.files.map { ViperSource(it.path, core.label(it)) })
        }
    }
}

/** Accepts names that are short enough: at most `set=names.max=<n>` characters. */
class NamesChecker : Checker {
    override val name = "names"
    override val format = "names"
    override fun check(problem: Problem, work: File, run: Run): Verdict {
        problem.write(work)
        val long = (problem as Names).names.filter { it.length > (run.settings["names.max"]?.toInt() ?: 100) }
        for (n in long) run.error("the name $n is too long")
        return if (long.isEmpty()) Verdict(true, "${problem.claims} names are short enough") else Verdict(false)
    }
}

/** A second opinion about Lean problems. It only counts the claims, and leaves a note where it worked. */
class CountingChecker : Checker {
    override val name = "count"
    override val format = LeanProblem.FORMAT
    override fun check(problem: Problem, work: File, run: Run): Verdict {
        work.mkdirs(); File(work, "count.txt").writeText("${problem.claims}")
        return Verdict(true, "${(problem as LeanProblem).contracts.size} claims counted")
    }
}

/** Never accepts, and says so. */
class NoChecker : Checker {
    override val name = "no"
    override val format = LeanProblem.FORMAT
    override fun check(problem: Problem, work: File, run: Run): Verdict { run.error("I do not believe it"); return Verdict(false) }
}

/** Never accepts, and does not say why. */
class SilentChecker : Checker {
    override val name = "silent"
    override val format = LeanProblem.FORMAT
    override fun check(problem: Problem, work: File, run: Run) = Verdict(false)
}

/** A check of one's own. With `set=todo=forbidden`, no function of the core may be called `todo…`. */
class NoTodo : Check {
    override val name = "no todo"
    override val stage = Stages.SUBSET
    override val needs = listOf(CORE)
    override fun run(run: Run) {
        if (run.settings["todo"] != "forbidden") return
        val core = run[CORE]
        for (f in core.functions) if (f.name.asString().startsWith("todo")) run.error(core.fileOf(f), f, "${f.name} is not done")
    }
}

/** Changes the pipeline: `set=skip=<step>+<step>` removes steps, and `set=describe=<file>` writes down what is left. */
class Changes : Extension {
    override fun extend(pipeline: Pipeline, settings: Settings) {
        settings["skip"].orEmpty().split('+').filter { it.isNotEmpty() }.forEach { pipeline.remove(it) }
        settings["describe"]?.let { File(it).apply { parentFile.mkdirs() }.writeText(pipeline.describe() + "\n") }
    }
}
