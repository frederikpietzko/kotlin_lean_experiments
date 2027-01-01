package korrekt.viper.checker

/*
 * What Silicon writes, read strictly. Silicon has no output for programs to read, only text for people:
 *
 *     Silicon 1.1-SNAPSHOT (6b540aa4@(detached))
 *     entity_success_message(verifier=silicon, concerning=method half$$proof(x: Int) { ... }, time=20, cached=false)
 *     entity_failure_message(verifier=silicon, concerning=method twice$$proof(x: Int) { ... }, time=35, result=Verification failed with 2 errors:
 *       [assert.failed:assertion.false] Assert might fail. Assertion x > 1 might not hold. (Gen.vpr@7.10--7.15)
 *
 *       [assert.failed:assertion.false] Assert might fail. Assertion x > 2 might not hold. (Gen.vpr@8.10--8.15)
 *     , cached=false)
 *     Silicon found 2 errors in 1.26s:
 *       [0] Assert might fail. Assertion x > 1 might not hold. (Gen.vpr@7.10--7.15)
 *
 *       [1] Assert might fail. Assertion x > 2 might not hold. (Gen.vpr@8.10--8.15)
 *
 * or, at the end, `Silicon finished verification successfully in 1.14s.` A member of the program is always written in one line, and its
 * body in braces is the last of it. Every line that does not fit into this form is kept as it is, and whoever reads the result has to
 * treat it as a failure: a warning, a line of a log, an exception.
 *
 * The time in the last line has three forms: `1.14s` below a minute, `02m:32s` below an hour, and `1h:02m:32s` from then on. Nothing is
 * read from it, so every word without a blank is taken for one.
 *
 * The same error can be there several times. In what Silicon says about a member, a claim that failed is named once for each way
 * through the code on which it failed. And of a claim `A && B`, every part that could not be proved is an error of its own, at the
 * place of the whole claim, also in the list at the end. So an error stands for the claim in its line, and not for one more claim.
 */

/**
 * One error as Silicon writes it. [id] is its kind, such as `assert.failed:assertion.false`; the list at the end does not have it.
 * [line] and [column]: the place in the program that the error names, or 0 if it names none. [text] is the error without that place.
 */
class SiliconError(val id: String?, val text: String, val line: Int, val column: Int) {
    /** What a failed `assert` claims, or null if this is any other kind of error. */
    val claim: String? = if (id != null && id != "assert.failed:assertion.false") null else CLAIM.matchEntire(text)?.groupValues?.get(1)

    private companion object { val CLAIM = Regex("Assert might fail\\. Assertion (.*) might not hold\\.") }
}

/**
 * What Silicon found about one member of the program. [method]: its name, or null for a function or a predicate. [body]: the member has
 * one. Silicon has nothing to verify in a method without a body, and calls that a success. No [errors]: it is verified.
 */
class SiliconMember(val method: String?, val body: Boolean, val errors: List<SiliconError>)

/**
 * [banner]: the first line, in which Silicon says which one it is; null if there is no such line. [members]: the results for single
 * members, in the order in which they came. [finished]: Silicon wrote a result for the whole program. [errors]: the list of errors of
 * that result; empty if the result is a success. [strange]: what does not fit, lines that follow each other as one text.
 */
class SiliconOutput private constructor(val banner: String?, val members: List<SiliconMember>, val finished: Boolean, val errors: List<SiliconError>, val strange: List<String>) {
    companion object {
        // The time comes from the clock of the machine, and is below zero if that was set back while Silicon ran.
        private val SUCCESS = Regex("entity_success_message\\(verifier=silicon, concerning=(.*), time=-?\\d+, cached=false\\)")
        private val FAILURE = Regex("entity_failure_message\\(verifier=silicon, concerning=(.*), time=-?\\d+, result=Verification failed with (\\d+) errors:")
        private const val END = ", cached=false)"
        private val DETAIL = Regex(" {2}\\[([^\\]\\s]+)] (.+)")
        private val FINISHED = Regex("Silicon finished verification successfully in \\S+\\.")
        private val FOUND = Regex("Silicon found (\\d+) errors? in \\S+:")
        private val LISTED = Regex(" {2}\\[ *(\\d+)] (.+)")
        private val PLACE = Regex(" \\(([^()@\\s]+)@(\\d+)\\.(\\d+)(?:--\\d+\\.\\d+)?\\)$")
        private val ANNOTATIONS = Regex("^(?:@[^\\s(]+\\((?:\"[^\"]*\"(?:, )?)*\\) )*")
        private val METHOD = Regex("^method ([^\\s(]+)\\(")
        private val OTHER = Regex("^(?:function|predicate) ")

        /** The line and the column that [text] names at its end, if that place is in the program [file]. */
        fun place(text: String, file: String): Pair<Int, Int>? = PLACE.find(text)?.takeIf { it.groupValues[1] == file }?.let { it.groupValues[2].toInt() to it.groupValues[3].toInt() }

        private fun error(id: String?, said: String, file: String): SiliconError {
            val at = place(said, file) ?: return SiliconError(id, said, 0, 0)
            return SiliconError(id, said.substring(0, PLACE.find(said)!!.range.first), at.first, at.second)
        }

        /** The member that a result is about, as Silicon writes it: annotations, and then a method, a function or a predicate. Null: something else. */
        private fun member(written: String, errors: List<SiliconError>): SiliconMember? {
            val plain = written.substring(ANNOTATIONS.find(written)!!.range.last + 1); val body = plain.trimEnd().endsWith("}")
            METHOD.find(plain)?.let { return SiliconMember(it.groupValues[1], body, errors) }
            return if (OTHER.containsMatchIn(plain)) SiliconMember(null, body, errors) else null
        }

        private val ABOUT = Regex("concerning=(?:@\\S+ )*(method|function|predicate) ([^\\s(]+)")

        /**
         * What is wrong with [said], a text of [strange], if it begins like a message about a member; null for every other text.
         *
         * Such a text is not shown as it is: it begins with the member, and a method of a generated program is longer than what an
         * error shows of a text, so that what is wrong with the message, which comes behind the member, would never be seen.
         * What is shown instead: the lines of the message that are neither an error of the member nor its end, such as a line that
         * the JVM wrote in between; without such a line, the message is cut off, or it has another number of errors than it says.
         */
        fun broken(said: String): String? {
            val lines = said.split('\n')
            if (!lines[0].startsWith("entity_failure_message(") && !lines[0].startsWith("entity_success_message(")) return null
            val about = ABOUT.find(lines[0])?.let { "the ${it.groupValues[1]} ${it.groupValues[2]}" } ?: "a member of the program"
            val foreign = lines.drop(1).filter { it.isNotEmpty() && it != END && !DETAIL.matches(it) }
            return "its message about $about is no result: " + if (foreign.isEmpty()) "it has no end, or another number of errors than it says"
                else "it has lines that are no errors of a member:\n" + foreign.joinToString("\n")
        }

        /**
         * Reads [text], which Silicon wrote about the program in [file]. [whole] is false for a Silicon that was stopped: then the text
         * may end anywhere, and what is cut off at the end is left out without being called strange.
         */
        fun read(text: String, file: String, whole: Boolean): SiliconOutput {
            val lines = text.replace("\r\n", "\n").split('\n').toMutableList()
            // A whole output ends with the end of a line. What a stopped process wrote last may be half a line.
            if (lines.last().isEmpty() || !whole) lines.removeLast()
            val members = mutableListOf<SiliconMember>(); val errors = mutableListOf<SiliconError>()
            val odd = mutableListOf<IntRange>() // the lines that do not fit
            var finished = false; var announced = -1
            val banner = lines.firstOrNull()?.takeIf { it.startsWith("Silicon ") && !FINISHED.matches(it) && !FOUND.matches(it) }
            var i = if (banner == null) 0 else 1
            while (i < lines.size) {
                val line = lines[i]
                if (line.isEmpty()) { i++; continue } // Silicon writes one after some errors
                if (finished) {
                    // After the result, only its list of errors follows.
                    val listed = if (errors.size < announced) LISTED.matchEntire(line) else null
                    if (listed != null && listed.groupValues[1].toInt() == errors.size) errors += error(null, listed.groupValues[2], file) else odd += i..i
                    i++; continue
                }
                val success = SUCCESS.matchEntire(line); val failure = FAILURE.matchEntire(line); val found = FOUND.matchEntire(line)
                when {
                    success != null -> member(success.groupValues[1], emptyList())?.let { members += it } ?: run { odd += i..i }
                    failure != null -> {
                        // The errors of this member follow, one in each line, up to the line that closes the message.
                        val end = (i + 1 until lines.size).firstOrNull { lines[it].endsWith(END) }?.takeIf { !lines[it].startsWith("entity_") }
                        if (end == null && !whole && (i + 1 until lines.size).none { lines[it].startsWith("entity_") || lines[it].startsWith("Silicon ") }) break // cut off
                        if (end == null) { odd += i..i; i++; continue }
                        val details = (lines.subList(i + 1, end) + lines[end].removeSuffix(END)).filter { it.isNotEmpty() }.map { DETAIL.matchEntire(it) }
                        val complete = details.isNotEmpty() && details.none { it == null } && details.size == failure.groupValues[2].toInt()
                        val member = if (complete) member(failure.groupValues[1], details.map { error(it!!.groupValues[1], it.groupValues[2], file) }) else null
                        if (member != null) members += member else odd += i..end
                        i = end
                    }
                    FINISHED.matches(line) -> finished = true
                    found != null -> { finished = true; announced = found.groupValues[1].toInt() }
                    else -> odd += i..i
                }
                i++
            }
            val strange = mutableListOf<String>(); var last = -2
            for (range in odd) {
                val said = lines.subList(range.first, range.last + 1).joinToString("\n")
                if (range.first == last + 1) strange[strange.lastIndex] = strange.last() + "\n" + said else strange += said
                last = range.last
            }
            if (whole && finished && announced >= 0 && errors.size != announced) strange += "Silicon found $announced errors, and its list has ${errors.size}"
            return SiliconOutput(banner, members, finished, errors, strange)
        }
    }
}
