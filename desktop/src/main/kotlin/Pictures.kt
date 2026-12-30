package app.bbmplay

import app.bbmplay.data.*
import app.bbmplay.ui.resolveArt
import kotlinx.coroutines.*
import java.io.File
import java.net.URI

/** The cover of the song that plays, large, as a file: system panels want one. */
object Pictures {
    suspend fun file(app: Bbm, t: Track): File? = withContext(Dispatchers.IO) { val a = resolveArt(app, t.art, 1000) ?: return@withContext null
        if (a.startsWith("file:")) return@withContext runCatching { File(URI(a)) }.getOrNull()?.takeIf { it.exists() }
        val d = File(app.platform.cache, "playing").apply { mkdirs() }; val f = File(d, Integer.toHexString(a.substringBefore('?').hashCode()) + ".jpg"); if (f.length() > 0) return@withContext f.also { it.setLastModified(System.currentTimeMillis()) }
        try { val b = runInterruptible { YtMusic.ways(a, 1200).firstNotNullOfOrNull { w -> Net.media.newCall(Net.request(w)).execute().use { r -> if (r.isSuccessful) r.body.bytes() else null } } } ?: return@withContext null; val n = File(d, "${f.name}.new"); n.writeBytes(b); n.renameTo(f); d.listFiles()?.sortedByDescending { it.lastModified() }?.drop(12)?.forEach { it.delete() }; f.takeIf { it.length() > 0 } } catch (e: CancellationException) { throw e } catch (_: Exception) { null } }
}
