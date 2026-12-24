package korrekt.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/** Shows the reports that the verified compilations wrote. */
@DisableCachingByDefault(because = "only prints")
abstract class KorrektReport : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val reports: ConfigurableFileCollection

    @TaskAction
    fun print() = reports.files.groupBy { it.readText().trim().replace(", result reused", "") }.forEach { (text, files) ->
        logger.quiet("${path.removeSuffix(":$name").ifEmpty { "korrekt" }}, ${files.joinToString { it.nameWithoutExtension }}: ${text.ifEmpty { "nothing to verify" }}")
    }
}
