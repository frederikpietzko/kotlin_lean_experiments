package korrekt.pipeline

import java.io.File
import java.io.IOException
import java.io.UncheckedIOException
import java.net.URI
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFileAttributeView
import java.security.MessageDigest

/*
 * What a checker needs and the plugin does not contain, such as a prover. A checker fetches it on its own, once for each machine, so
 * that a build needs nothing that somebody installed by hand.
 */

/** A zip archive on a web server with a tool for one kind of machine. [sha256] says which bytes are the right ones. */
class Archive(val url: String, val sha256: String)

/** A tool is not on this machine and could not be fetched. The message says why. */
class NoTool(message: String) : Exception(message)

/** The tools in [directory], which all compilations on this machine share. Without [download], only what is there already. */
class Tools(val directory: File, private val download: Boolean = true) {
    /**
     * The directory `<directory>/<name>` with the unpacked [archive], for example `lean-4.37.1-linux`. If it is not there, the archive is
     * fetched and compared with its hash before anything of it is unpacked, and the directory appears when it is complete. An archive
     * with one folder at the top becomes that folder. Whoever needs the same tool at the same time waits. [what] names the tool for
     * people. No [archive]: there is none for this kind of machine.
     */
    fun get(name: String, what: String, archive: Archive?): File {
        val tool = File(directory, name)
        if (tool.isDirectory) return tool
        if (archive == null) throw NoTool("$what is not on this machine, and there is no download of it for ${System.getProperty("os.name")} on ${System.getProperty("os.arch")}")
        if (!download) throw NoTool("$what is not on this machine, and this build may not download it")
        try {
            return locked(File(directory, "$name.lock")) {
                if (!tool.isDirectory) {
                    val zip = File(directory, "$name.zip"); val fresh = File(directory, "$name.new")
                    try {
                        // A compiler holds back its messages until it is done. This line is for whoever watches the process itself.
                        System.err.println("[korrekt] fetching $what from ${archive.url} to $tool, once for this machine")
                        fetch(archive, zip)
                        remove(fresh); unpack(zip, fresh)
                        val top = fresh.listFiles().orEmpty().singleOrNull()?.takeIf { it.isDirectory }
                        Files.move((top ?: fresh).toPath(), tool.toPath(), StandardCopyOption.ATOMIC_MOVE)
                    } finally { zip.delete(); remove(fresh) }
                }
                tool
            }
        } catch (e: UncheckedIOException) { throw failed(what, archive, e.cause ?: e)
        } catch (e: IOException) { throw failed(what, archive, e) }
    }

    private fun failed(what: String, archive: Archive, e: Throwable) =
        NoTool("cannot fetch $what from ${archive.url} to $directory: ${e.message?.let { "$it (${e.javaClass.simpleName})" } ?: e.javaClass.simpleName}")

    private fun fetch(archive: Archive, to: File) {
        val connection = URI(archive.url).toURL().openConnection().apply { connectTimeout = 30_000; readTimeout = 60_000 }
        val digest = MessageDigest.getInstance("SHA-256")
        connection.getInputStream().use { from ->
            to.outputStream().use { out ->
                val part = ByteArray(1 shl 16)
                while (true) { val n = from.read(part); if (n < 0) break; digest.update(part, 0, n); out.write(part, 0, n) }
            }
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it) }
        if (hash != archive.sha256) throw IOException("it is not the expected archive: its SHA-256 is $hash and not ${archive.sha256}")
    }

    /** Files keep what the archive says about who may read and execute them. Without that, no program in it would start. */
    private fun unpack(zip: File, to: File) {
        val root = Files.createDirectories(to.toPath().toAbsolutePath().normalize())
        val modes = Files.getFileAttributeView(root, PosixFileAttributeView::class.java) != null // not on Windows
        FileSystems.newFileSystem(zip.toPath(), mapOf("enablePosixFileAttributes" to true)).use { archive ->
            for (top in archive.rootDirectories) Files.walk(top).use { entries ->
                for (entry in entries.iterator()) {
                    val file = root.resolve(top.relativize(entry).toString()).normalize()
                    if (!file.startsWith(root)) throw IOException("the archive has an entry outside of itself: $entry")
                    if (Files.isDirectory(entry)) { Files.createDirectories(file); continue }
                    Files.createDirectories(file.parent); Files.copy(entry, file)
                    if (modes) Files.setPosixFilePermissions(file, Files.getPosixFilePermissions(entry))
                }
            }
        }
    }
}

/** The tools of this build: in the directory of the option `tools`, and fetched unless the option `download` says no. */
val Settings.fetched: Tools get() = Tools(tools, download)
