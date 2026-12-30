package korrekt.pipeline

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest

/** For checkers that keep results: a name for exactly these [parts]. */
fun sha256(parts: List<String>): String {
    val digest = MessageDigest.getInstance("SHA-256")
    for (p in parts) { val b = p.toByteArray(); digest.update("${b.size}:".toByteArray()); digest.update(b) }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

/**
 * Deletes [file] with everything in it. A link is deleted as a link, and what it points to stays. `deleteRecursively` of the standard
 * library goes through links to directories and empties what is behind them: a test lost a whole Lean installation that way.
 */
fun remove(file: File) {
    val start = file.toPath()
    if (!Files.exists(start, LinkOption.NOFOLLOW_LINKS)) return
    Files.walkFileTree(start, object : SimpleFileVisitor<Path>() {
        override fun visitFile(entry: Path, attributes: BasicFileAttributes): FileVisitResult { Files.delete(entry); return FileVisitResult.CONTINUE }
        override fun postVisitDirectory(directory: Path, failure: IOException?): FileVisitResult { if (failure != null) throw failure; Files.delete(directory); return FileVisitResult.CONTINUE }
    })
}

/** Runs [body] while no other compilation, in this process or another one, holds the same lock. */
fun <T> locked(file: File, body: () -> T): T {
    file.parentFile.mkdirs()
    RandomAccessFile(file, "rw").use { f ->
        var lock = null as FileLock?
        while (lock == null) {
            lock = try { f.channel.tryLock() } catch (_: OverlappingFileLockException) { null } // null: another process, exception: this one
            if (lock == null) Thread.sleep(100)
        }
        try { return body() } finally { lock.release() }
    }
}
