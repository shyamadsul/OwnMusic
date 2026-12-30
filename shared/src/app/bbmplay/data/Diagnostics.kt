package app.bbmplay.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Lightweight in-memory ring buffer for playback, stream, update, and audio diagnostics. */
object Diagnostics {
    private const val MAX = 200
    private val fmt = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)
    private val entries = ArrayDeque<String>(MAX)

    fun log(tag: String, message: String, error: Throwable? = null) {
        val stamp = fmt.format(Instant.now().atZone(ZoneId.systemDefault()))
        val detail = error?.let { " (${it::class.simpleName}: ${it.message ?: "no detail"})" }.orEmpty()
        val line = "[$stamp] [$tag] $message$detail"
        synchronized(entries) {
            if (entries.size >= MAX) entries.removeFirst()
            entries.addLast(line)
        }
    }

    fun snapshot(): List<String> = synchronized(entries) { entries.toList().asReversed() }

    fun text(version: String): String = buildString {
        appendLine("OwnMusic diagnostics · v$version")
        val lines = snapshot()
        if (lines.isEmpty()) appendLine("(no events recorded yet)")
        else lines.forEach(::appendLine)
    }

    fun clear() = synchronized(entries) { entries.clear() }
}
