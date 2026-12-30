package app.bbmplay

import app.bbmplay.audio.*
import app.bbmplay.data.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class PlaybackReadTest {
    private val first = Track("first", "First", seconds = 200, source = Source.File)
    private val second = Track("second", "Second", seconds = 100, source = Source.File)
    private class Fake : Engine {
        override var listener: Engine.Listener? = null
        override var positionMs = 0L
        override var playing = false
        override val waiting = false
        override val durationMs = 200_000L
        override val bufferedMs = 0L
        override val format: String? = null
        override fun load(p: Playable?, startMs: Long, play: Boolean) {
            positionMs = startMs
            playing = play && p != null
        }
        override fun next(p: Playable?) {}
        override fun play() { playing = true }
        override fun pause() { playing = false }
        override fun seek(ms: Long) { positionMs = ms }
        override fun volume(v: Float) {}
        override fun sound(s: SoundSettings) {}
        override fun level(track: Track, lufs: Double?) {}
        override fun release() {}
    }

    private fun checkQueue(test: (Player, Fake) -> Unit) {
        val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
        val dir = Files.createTempDirectory("playback-test").toFile()
        try {
            val engine = Fake()
            val player = Player(engine, scope, Library(dir, scope)) { _, _ -> Stream("/fixture", "FLAC") }
            player.play(listOf(first, second))
            test(player, engine)
        } finally {
            scope.cancel()
            dir.deleteRecursively()
        }
    }

    @Test fun repeatedFailureKeepsSongAndPosition() = checkQueue { p, e ->
        e.positionMs = 32_000L
        p.failed(first, "offline")
        assertTrue(p.state.value.playing)
        p.failed(first, "offline")
        p.ended()
        assertEquals(first, p.queue.value.current)
        assertEquals("offline", p.state.value.error)
        assertFalse(p.state.value.playing)
        assertFalse(p.state.value.waiting)
        p.resume()
        assertEquals(32_000L, e.positionMs)
        assertTrue(p.state.value.playing)
    }

    @Test fun earlyEndRetriesCurrentTrack() = checkQueue { p, e ->
        e.positionMs = 10_000L
        e.playing = false
        p.ended()
        assertEquals(first, p.queue.value.current)
        assertEquals(10_000L, e.positionMs)
        assertTrue(e.playing)
    }

    @Test fun actualEndStillAdvances() = checkQueue { p, e ->
        e.positionMs = 199_900L
        p.ended()
        assertEquals(second, p.queue.value.current)
        p.failed(first, "late callback")
        assertEquals(second, p.queue.value.current)
        assertNull(p.state.value.error)
    }
}
