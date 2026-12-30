package app.bbmplay

import app.bbmplay.audio.*
import app.bbmplay.data.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.ZoneOffset
import kotlin.random.Random

/** What the stations learn from, and that Back only ever takes away what lies on top. */
class TasteTest {
    private val now = 1_790_000_000_000L; private val hour = 3_600_000L; private val day = 24 * hour
    private fun song(id: String, by: String) = Track(id.padEnd(11, '_'), id, listOf(Ref(by)), seconds = 200)
    private fun plays(t: Track, n: Int, ago: Long, s: Int = 200) = List(n) { Play(now - ago - it * day, s, t.id, t.title, t.artists[0].name, l = 200) }
    private fun taste(p: List<Play>, d: LibraryData = LibraryData()) = Taste(p, d, now, ZoneOffset.UTC, Random(4))
    private val a = song("a", "Anna"); private val b = song("b", "Ben"); private val c = song("c", "Cleo")

    @Test fun whatIsHeardToTheEndCountsMore() { val t = taste(plays(a, 5, 2 * day) + plays(b, 5, 2 * day, 35)); assertTrue(t.artist("anna") > 2 * t.artist("Ben")); assertTrue(t.fits(a) > t.fits(b)); assertTrue(t.fits(b) > t.fits(c)) }
    @Test fun whatIsOldFades() { val t = taste(plays(a, 5, 2 * day) + plays(b, 5, 200 * day)); assertTrue(t.artist("Anna") > 5 * t.artist("Ben")) }
    @Test fun whatWasLeftTwiceStaysAway() { val left = listOf(Passed(now - day, b.id, "Ben"), Passed(now - 2 * day, b.id, "Ben")); val l = List(8) { song("x$it", "X$it") } + b
        assertFalse(b in taste(plays(a, 3, day), LibraryData(passed = left)).order(l)); assertTrue(b in taste(plays(a, 3, day), LibraryData(passed = left, liked = listOf(b))).order(l)); assertTrue(b in taste(emptyList(), LibraryData(passed = left, settings = Settings(learns = false))).order(l)) }
    @Test fun aStationFollowsTheTaste() { val l = List(20) { song("s$it", if (it % 5 == 4) "Anna" else "Other$it") }; val d = LibraryData(hidden = setOf(l[0].id)); val o = taste(plays(a, 9, 2 * day), d).order(l)
        assertEquals(19, o.size); assertFalse(l[0] in o)
        fun mean(x: List<Track>) = x.withIndex().filter { it.value.artists[0].name == "Anna" }.map { it.index }.average()
        assertTrue("${mean(o)} of ${mean(l)}", mean(o) < mean(l) - 1)
        o.zipWithNext { x, y -> assertFalse(x.artists[0].name == "Anna" && y.artists[0].name == "Anna") } }
    @Test fun seedsAreDifferentArtists() { val s = taste(plays(a, 9, day) + plays(song("a2", "Anna"), 9, day) + plays(b, 3, day) + plays(c, 3, day)).seeds(3); assertEquals(3, s.size); assertTrue(b.id in s && c.id in s) }
    @Test fun nothingKnownIsNoTrouble() { val t = taste(emptyList()); assertFalse(t.knows); assertTrue(t.seeds(3).isEmpty()); assertEquals(3, t.order(listOf(a, b, c)).size) }
    @Test fun oldListeningCanStillBeRead() { val p = json.decodeFromString<Play>("""{"t":1,"s":60,"i":"x","n":"N","a":"A"}"""); assertEquals(0, p.l) }

    /** Moving on by hand used to lose what had been heard. */
    @Test fun movingOnByHandIsNoticed() = runBlocking { val dir = File(System.getProperty("java.io.tmpdir"), "taste${System.nanoTime()}"); val s = CoroutineScope(coroutineContext + Job()); val lib = Library(dir, CoroutineScope(Dispatchers.IO)); delay(200)
        val e = object : Engine by Silent() { var t = 0L; override var listener: Engine.Listener? = null; var on = false; override val playing get() = on; override val waiting = false; override val positionMs get() = t; override fun load(p: Playable?, startMs: Long, play: Boolean) { t = startMs; on = play && p != null } }
        val pl = Player(e, s, lib) { _, _ -> Stream("/x", "FLAC") }; pl.play(listOf(a, b, c).map { it.copy(source = Source.File) }); // Simulate an advancing playhead so the player can distinguish listening from a stall.
        repeat(6) { delay(500); e.t += 500 }; delay(200); pl.next(); delay(100)
        assertEquals(listOf(a.id), lib.data.value.passed.map { it.i }); assertTrue(lib.history.value.isEmpty()); s.cancel(); dir.deleteRecursively(); Unit }
    private class Silent : Engine { override var listener: Engine.Listener? = null; override val playing = false; override val waiting = false; override val positionMs = 0L; override val durationMs = 200_000L; override val bufferedMs = 0L; override val format: String? = null
        override fun load(p: Playable?, startMs: Long, play: Boolean) {}; override fun next(p: Playable?) {}; override fun play() {}; override fun pause() {}; override fun seek(ms: Long) {}; override fun volume(v: Float) {}; override fun level(track: Track, lufs: Double?) {}; override fun sound(s: SoundSettings) {}; override fun release() {} }

    @Test fun backTakesOnlyWhatLiesOnTop() { val n = Nav(); n.go(Page.Explore); n.go(Page.SettingsPage); n.show(); n.side = "lyrics"; var sheets = 2; n.menu = true; n.shut = { sheets--; if (sheets == 0) n.menu = false }
        assertTrue(n.back()); assertEquals(1, sheets); assertTrue(n.open); assertTrue(n.back()); assertEquals(0, sheets); assertTrue(n.open); assertEquals("lyrics", n.side)
        assertTrue(n.back()); assertTrue(n.open); assertEquals("cover", n.side); assertTrue(n.back()); assertFalse(n.open); assertEquals(Page.SettingsPage, n.current.page)
        assertTrue(n.back()); assertEquals(Page.Explore, n.current.page); assertTrue(n.back()); assertEquals(Page.Home, n.current.page); assertFalse(n.canBack); assertFalse(n.back()) }
    @Test fun thePlayerOpensWithoutLyrics() { val n = Nav(); n.roomy = true; n.side = "lyrics"; n.show(); assertNull(n.side) }
}
