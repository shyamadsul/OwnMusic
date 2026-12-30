package app.bbmplay

import app.bbmplay.audio.*
import app.bbmplay.data.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** From the touch to the first sound, five times each. */
class StartTest {
    private class Clock : FfmpegEngine.Output { @Volatile var first = 0L; override val bits = 16; override val delayFrames = 0; override fun write(b: FloatArray, frames: Int) { if (first == 0L && (0 until frames * 2).any { kotlin.math.abs(b[it]) > 1e-4f }) first = System.nanoTime(); Thread.sleep(5) }; override fun hold(on: Boolean) {}; override fun flush() {}; override fun close() {} }
    private val dir = File(System.getProperty("java.io.tmpdir"), "bbmplay-start").apply { mkdirs() }
    private fun made(name: String, vararg c: String): Playable { val f = File(dir, name); if (!f.exists()) ProcessBuilder(listOf("ffmpeg", "-y", "-nostdin", "-loglevel", "error", "-f", "lavfi", "-i", "anoisesrc=d=200:r=48000:a=0.3", "-ac", "2") + c + f.path).inheritIO().start().waitFor(); return Playable(Track(f.path, name, seconds = 200, source = Source.File, quality = "x"), Stream(f.path, "x")) }
    private fun until(c: Clock): Long { val t = System.nanoTime(); while (c.first == 0L && System.nanoTime() - t < 20_000_000_000) Thread.sleep(1); assertTrue(c.first > 0); return c.first }
    private fun say(what: String, l: List<Long>) = println("START %-34s middle %d ms, all %s".format(what, l.sorted()[l.size / 2], l))
    @Test fun howFast() { val c = Clock(); val e = FfmpegEngine("ffmpeg", SongCache(File(dir, "c${System.nanoTime()}"), CoroutineScope(Dispatchers.IO), { 1L shl 30 }), { it.id }, { _, _ -> c })
        val flac = made("a.flac", "-sample_fmt", "s32", "-c:a", "flac"); val ape = made("b.wv", "-c:a", "wavpack"); val mp3 = made("c.mp3"); e.load(flac, 0, true); until(c)
        for ((n, p) in listOf("own FLAC 24-bit" to flac, "own WavPack" to ape, "own MP3" to mp3)) say(n, (1..5).map { e.load(null, 0, false); Thread.sleep(150); c.first = 0; val t = System.nanoTime(); e.load(p, 0, true); (until(c) - t) / 1_000_000 })
        val next = (1..5).map { e.load(flac, 0, true); e.next(ape); Thread.sleep(700); val t = System.nanoTime(); e.load(ape, 0, true); c.first = 0; (until(c) - t) / 1_000_000 }; say("the next song, chosen by hand", next); assertTrue("$next", next.sorted()[2] < 120)
        val far = runBlocking { runCatching { val c = Concerts.shelf(Concerts.Pick.entries.first(), 3).entries.filterIsInstance<Tile>().first(); Concerts.open(c.card) }.getOrNull() }?.tracks.orEmpty()
        if (far.size > 4) say("FLAC concert over the network", far.take(4).map { x -> e.load(null, 0, false); Thread.sleep(100); c.first = 0; val t = System.nanoTime(); e.load(Playable(x, Stream(x.id, x.quality.orEmpty())), 0, true); (until(c) - t) / 1_000_000 })
        e.release() }
}
