package app.bbmplay

import app.bbmplay.audio.*
import app.bbmplay.data.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.concurrent.*
import kotlin.math.*

/** Plays real files into memory instead of loudspeakers and looks at every sample. */
class EngineTest {
    private class Tape : FfmpegEngine.Output { val l = ArrayList<Float>(); @Volatile var held = true; override val bits = 32; override val delayFrames = 0
        override fun write(b: FloatArray, frames: Int) { synchronized(l) { for (i in 0 until frames * 2) l += b[i] }; Thread.sleep(1) }
        override fun hold(on: Boolean) { held = on }; override fun flush() {}; override fun close() {}; fun left() = synchronized(l) { FloatArray(l.size / 2) { l[2 * it] } } }
    private val dir = File(System.getProperty("java.io.tmpdir"), "bbmplay-test").apply { mkdirs() }
    /** One long tone cut in two songs: any gap or overlap breaks the wave. */
    private fun wave(name: String, from: Int, n: Int, amp: Double = 0.5): File { val f = File(dir, name)
        val b = java.nio.ByteBuffer.allocate(44 + n * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN); b.put("RIFF".toByteArray()).putInt(36 + n * 4).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(2).putInt(48000).putInt(192000).putShort(4).putShort(16).put("data".toByteArray()).putInt(n * 4)
        for (i in from until from + n) { val x = (amp * 32767 * sin(2 * PI * 440 * i / 48000)).roundToInt().toShort(); b.putShort(x).putShort(x) }; f.writeBytes(b.array()); return f }
    private class Ear : Engine.Listener { val said = LinkedBlockingQueue<String>(); override fun advanced() { said += "advanced" }; override fun ended() { said += "ended" }; override fun failed(track: Track, message: String) { said += "failed $message" }; override fun changed() {}; override fun measured(track: Track, lufs: Double) {} }
    private fun engine(t: Tape, e: Ear) = FfmpegEngine("ffmpeg", SongCache(File(dir, "cache"), CoroutineScope(Dispatchers.IO), { 1L shl 30 }), { it.id }, { _, _ -> t }).apply { listener = e }
    private fun song(f: File, s: Int) = Playable(Track(f.path, f.name, seconds = s, source = Source.File, quality = "WAV"), Stream(f.path, "WAV"))

    @Test fun gaplessToTheSample() {
        val a = wave("a.wav", 0, 100_003); val b = wave("b.wav", 100_003, 90_001); val t = Tape(); val ear = Ear(); val e = engine(t, ear)
        e.load(song(a, 2), 0, true); e.next(song(b, 2)); assertEquals("advanced", ear.said.poll(20, TimeUnit.SECONDS)); assertEquals("ended", ear.said.poll(20, TimeUnit.SECONDS)); e.release()
        val x = t.left();
        for (i in 13_000 until 190_004) assertEquals("at $i", (0.5 * 32767 * sin(2 * PI * 440 * i / 48000)).roundToInt() / 32768f, x[i], 1e-6f)
    }
    @Test fun crossfadeAdvancesThroughThreeSongs() {
        val tracks = (1..3).map { song(wave("sequence-$it.wav", 0, 48_000 * 7, 0.4), 7) }
        val ear = Ear()
        val tape = Tape()
        val e = engine(tape, ear)
        try {
            e.sound(SoundSettings(crossfade = 2))
            e.load(tracks[0], 0, true)
            e.next(tracks[1])
            assertEquals("advanced", ear.said.poll(20, TimeUnit.SECONDS))
            e.next(tracks[2])
            assertEquals("advanced", ear.said.poll(20, TimeUnit.SECONDS))
            assertEquals("ended", ear.said.poll(20, TimeUnit.SECONDS))
            assertEquals(17.0, tape.left().size / 48000.0, 0.25)
        } finally { e.release() }
    }
    @Test fun crossfadeKeepsTheLevel() {
        val a = wave("c.wav", 0, 48_000 * 5, 0.4); val b = wave("d.wav", 0, 48_000 * 5, 0.4); val t = Tape(); val ear = Ear(); val e = engine(t, ear); e.sound(SoundSettings(crossfade = 1))
        e.load(song(a, 5), 0, true); e.next(song(b, 5)); assertEquals("advanced", ear.said.poll(20, TimeUnit.SECONDS)); assertEquals("ended", ear.said.poll(20, TimeUnit.SECONDS)); e.release()
        val x = t.left(); assertEquals(9.0, x.size / 48_000.0, 0.12); for (s in 1..8) { var p = 0.0; for (i in s * 48_000 until (s + 1) * 48_000) p += x[i] * x[i]; assertTrue("second $s", sqrt(p / 48_000) in 0.2..0.42) }
    }
    @Test fun seeksAndSpeeds() { val a = wave("e.wav", 0, 48_000 * 8); val t = Tape(); val ear = Ear(); val e = engine(t, ear); e.sound(SoundSettings(speed = 1.25f, pitch = 1.25f)); e.load(song(a, 8), 4000, true); assertEquals("ended", ear.said.poll(20, TimeUnit.SECONDS)); e.release(); assertEquals(4 / 1.25, t.left().size / 48_000.0, 0.15)
        val x = t.left(); var c = 0; for (i in 20_000 until 68_000) if (x[i - 1] < 0 && x[i] >= 0) c++; assertEquals(550.0, c.toDouble(), 3.0) }
    @Test fun aBrokenLineIsNotTheEnd() { val all = wave("g.wav", 0, 48_000 * 8).readBytes(); val s = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("localhost", 0), 0)
        s.createContext("/") { x -> val from = Regex("bytes=(\\d+)").find(x.requestHeaders.getFirst("Range"))!!.groupValues[1].toInt(); if (from > 0) x.sendResponseHeaders(403, -1) else { val b = all.copyOf(524_288); x.responseHeaders.add("Content-Range", "bytes 0-${b.size - 1}/${all.size}"); x.sendResponseHeaders(206, b.size.toLong()); x.responseBody.use { it.write(b) } }; x.close() }; s.start()
        val u = "http://localhost:${s.address.port}/g.wav"; val ear = Ear(); val e = engine(Tape(), ear); e.load(Playable(Track(u, "g", seconds = 8, source = Source.Archive), Stream(u, "WAV")), 0, true)
        val what = ear.said.poll(20, TimeUnit.SECONDS) ?: "nothing"; assertTrue("$what at ${e.positionMs}", what.startsWith("failed") && e.positionMs > 1500); e.release(); s.stop(0) }
    /** The sign for loading ends as soon as the song is heard: after a tap, after a jump and with the next song. */
    @Test fun theWaitingEnds() = runBlocking<Unit> { val f = wave("w.wav", 0, 48_000 * 20); val s = CoroutineScope(Dispatchers.Default); val e = FfmpegEngine("ffmpeg", SongCache(File(dir, "wc"), s, { 1L shl 20 }), { it.id }, { _, _ -> Tape() }); val p = Player(e, s, Library(File(dir, "wl${System.nanoTime()}"), s), { t, _ -> Stream(t.id, "WAV") })
        suspend fun heard(what: String) { val t0 = System.nanoTime(); while (p.state.value.waiting || !p.state.value.playing || e.waiting) { assertTrue("$what: ${p.state.value}", System.nanoTime() - t0 < 6e9); delay(10) } }
        val l = List(3) { Track(f.path, "w$it", seconds = 20, source = Source.File) }
        repeat(8) { p.play(l); heard("play $it"); e.seek(5000); delay(5); heard("jump $it"); p.next(); heard("next $it") }; p.pause(); assertFalse(p.state.value.playing); p.resume(); heard("again"); e.release(); s.cancel() }
    @Test fun saysWhatIsWrong() { val f = File(dir, "bad.wav").apply { writeText("not music") }; val ear = Ear(); val e = engine(Tape(), ear); e.load(song(f, 5), 0, true); assertTrue(ear.said.poll(20, TimeUnit.SECONDS)!!.startsWith("failed")); e.release() }
    /** The whole way: find a song on YouTube, fetch it, decode it, hear it, jump in it. */
    @Test fun playsYouTube() = runBlocking<Unit> {
        val sc = CoroutineScope(Dispatchers.IO); val d = File(dir, "yt"); d.deleteRecursively(); val cache = SongCache(File(d, "c"), sc, { 1L shl 30 }); val st = Streams(Library(d, sc), cache, { false }, null, { null })
        val s = Track("dQw4w9WgXcQ", "Never Gonna Give You Up", seconds = 213); val a = System.nanoTime(); val stream = st.of(s); println("found ${stream.codec} ${stream.kbps} after ${(System.nanoTime() - a) / 1_000_000} ms")
        val t = Tape(); val ear = Ear(); val e = FfmpegEngine("ffmpeg", cache, st::key, { _, _ -> t }).apply { listener = ear }
        val b = System.nanoTime(); e.load(Playable(s, stream), 0, true); while (t.left().size < 96_000 && System.nanoTime() - b < 30e9) delay(20); println("two seconds after ${(System.nanoTime() - b) / 1_000_000} ms; ${e.format}"); assertTrue(t.left().size >= 96_000 && t.left().any { abs(it) > 0.05f })
        e.seek(180_000); val n = t.left().size; val c = System.nanoTime(); while (t.left().size < n + 48_000 && System.nanoTime() - c < 30e9) delay(20); println("after the jump ${(System.nanoTime() - c) / 1_000_000} ms at ${e.positionMs}"); e.release()
        cache.get(st.key(s), stream.url).whole {}; println("kept ${st.of(s).codec}, ${cache.size} bytes"); assertEquals(Streams.KEPT, st.of(s).codec)
    }
    /** A lossless concert over the network, through the cache, with a jump forward. */
    @Test fun streamsAConcert() = runBlocking<Unit> {
        val c = Concerts.open((Concerts.shelf(Concerts.Pick.Loved, 1).entries[0] as Tile).card); val s = c.tracks.minBy { if (it.seconds < 60) 9999 else it.seconds }; println(s); val t = Tape(); val ear = Ear(); val e = engine(t, ear)
        val at = System.nanoTime(); e.load(Playable(s, Stream(s.id, s.quality!!)), 0, true); while (t.left().size < 48_000 && System.nanoTime() - at < 40e9) delay(50); println("one second of music after ${(System.nanoTime() - at) / 1_000_000} ms; ${e.format}; ${e.durationMs} ms"); assertTrue(t.left().size >= 48_000)
        e.seek(e.durationMs - 5000); val n = t.left().size; val b = System.nanoTime(); while (t.left().size < n + 48_000 && System.nanoTime() - b < 40e9) delay(50); println("after the jump ${(System.nanoTime() - b) / 1_000_000} ms at ${e.positionMs}"); assertTrue(e.positionMs > e.durationMs - 5100); e.release()
    }
}
