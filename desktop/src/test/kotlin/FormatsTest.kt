package app.bbmplay

import app.bbmplay.audio.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.*

/** Every kind of file that FFmpeg can write here is written, read back as a WAV, and entered in the middle. */
class FormatsTest {
    private val dir = File(System.getProperty("java.io.tmpdir"), "bbmplay-formats").apply { mkdirs() }
    private fun ff(vararg a: String) = ProcessBuilder(listOf("ffmpeg", "-hide_banner", "-nostdin", "-y", "-loglevel", "error") + a).redirectErrorStream(true).start().let { p -> val t = p.inputStream.bufferedReader().readText(); assertEquals(t, 0, p.waitFor()) }
    private val tool: Tool = { a, f -> ProcessBuilder(listOf("ffmpeg") + a).apply { f?.let { redirectInput(it) } }.start() }
    private class Kind(val end: String, val codec: String, val exact: Boolean, val name: String, val more: List<String> = emptyList())
    private val kinds = listOf(Kind("flac", "flac", true, "FLAC"), Kind("m4a", "alac", true, "ALAC"), Kind("caf", "alac", true, "ALAC"), Kind("wv", "wavpack", true, "WAVPACK"), Kind("tta", "tta", true, "TTA"), Kind("aiff", "pcm_s16be", true, "AIFF"), Kind("aifc", "pcm_s16be", true, "AIFF"), Kind("wav", "pcm_s16le", true, "WAV"), Kind("w64", "pcm_s16le", true, "WAV"), Kind("au", "pcm_s16be", true, "WAV"),
        Kind("thd", "truehd", true, "TRUEHD", listOf("-strict", "-2", "-f", "truehd")), Kind("mp3", "libmp3lame", false, "MP3"), Kind("mp2", "mp2", false, "MP2"), Kind("wma", "wmav2", false, "WMA"), Kind("ac3", "ac3", false, "AC3"), Kind("ec3", "eac3", false, "EAC3", listOf("-f", "eac3")), Kind("dts", "dca", false, "DTS", listOf("-strict", "-2")), Kind("ogg", "libvorbis", false, "Ogg"), Kind("opus", "libopus", false, "OPUS"), Kind("spx", "libspeex", false, "SPEEX", listOf("-ar", "32000")), Kind("m4b", "aac", false, "AAC", listOf("-f", "ipod")), Kind("aac", "aac", false, "AAC"), Kind("mka", "flac", true, "FLAC"))
    @Test fun everyKindIsReadAndEntered() {
        val src = File(dir, "src.wav"); ff("-f", "lavfi", "-i", "sine=frequency=440:sample_rate=48000:duration=6", "-ac", "2", "-c:a", "pcm_s16le", src.path); val whole = src.readBytes().let { it.copyOfRange(it.size - 6 * 48000 * 4, it.size) }
        val own = OwnFiles(File(dir, "cache"), tool)
        for (k in kinds) { val f = File(dir, "Artist - Song ${k.end}.${k.end}"); ff(*(listOf("-i", src.path, "-c:a", k.codec) + k.more + f.path).toTypedArray()); assertTrue(k.end, Formats.ending(f.name) in Formats.all)
            // Once by its name, once through the door only, as Android hands files over.
            for (door in listOf(false, true)) { val d = Decoded(tool, { null }, if (door) Door.address(Door.Room(f.name) { java.io.FileInputStream(f).channel }) else f.path); val t0 = System.nanoTime(); val all = d.open(0).use { it.readBytes() }; val first = (System.nanoTime() - t0) / 1_000_000
                assertEquals("RIFF", String(all, 0, 4)); val sec = (all.size - 44.0) / (d.facts.rate * d.facts.bits / 4); assertEquals("${k.end} $door", 6.0, sec, 0.15); assertTrue(d.length >= all.size - 9600)
                if (k.exact && d.facts.bits == 16) assertArrayEquals(k.end, whole, all.copyOfRange(44, 44 + whole.size))
                val at = 44 + 3L * d.facts.rate * d.facts.bits / 4 + 3; val mid = d.open(at).use { it.readNBytes(400) }; if (k.exact) assertArrayEquals("${k.end} in the middle", all.copyOfRange(at.toInt(), at.toInt() + 400), mid) else assertEquals(400, mid.size); if (door) println("${k.end}: $first ms for all of it") }
            val t = own.one(OwnFiles.Found(f.path, f.name, 1, { f.path })); assertEquals("${k.end} ${t.quality}", k.name, t.quality!!.split(' ').first { it.isNotEmpty() }); assertEquals("Song ${k.end}", t.title); assertEquals("Artist", t.artist); assertEquals("${k.end} ${t.quality}", k.exact, t.lossless) }
    }
    @Test fun dsdBecomesFineSound() { val f = File(dir, "tone.dsf"); val n = 2_822_400 / 8 * 2; val blocks = n / 4096; val data = ByteArray(blocks * 4096 * 2); var e = 0.0
        // A plain one-bit modulator: enough of a DSD file to be read.
        for (b in 0 until blocks) for (i in 0 until 4096) { var v = 0; for (bit in 0..7) { val x = 0.4 * sin(2 * PI * 440 * ((b * 4096L + i) * 8 + bit) / 2_822_400); val o = if (x + e >= 0) 1.0 else -1.0; e += x - o; if (o > 0) v = v or (1 shl bit) }; data[(b * 2) * 4096 + i] = v.toByte(); data[(b * 2 + 1) * 4096 + i] = v.toByte() }
        val h = java.nio.ByteBuffer.allocate(92).order(java.nio.ByteOrder.LITTLE_ENDIAN); h.put("DSD ".toByteArray()).putLong(28).putLong(92L + data.size).putLong(0).put("fmt ".toByteArray()).putLong(52).putInt(1).putInt(0).putInt(2).putInt(2).putInt(2_822_400).putInt(1).putLong(blocks * 4096L * 8).putInt(4096).putInt(0).put("data".toByteArray()).putLong(12L + data.size); f.writeBytes(h.array() + data)
        val d = Decoded(tool, { null }, f.path); println("${d.facts.rate} Hz ${d.facts.bits} bit ${d.facts.ms} ms"); assertEquals(24, d.facts.bits); assertEquals(176_400, d.facts.rate); val a = d.open(0).use { it.readBytes() }; assertEquals(2.0, (a.size - 44) / 6.0 / 176_400, 0.05); val t = OwnFiles(File(dir, "cache"), tool).one(OwnFiles.Found(f.path, f.name, 1, { f.path })); println(t.quality); assertTrue(t.quality!!.startsWith("DSD64")) }
}
