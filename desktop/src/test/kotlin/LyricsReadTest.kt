package app.bbmplay

import app.bbmplay.data.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class LyricsReadTest {
    private val song = Track("id", "Example", listOf(Ref("Artist - Topic")), seconds = 120)
    private val saved = Lyrics(listOf(Line(0, 0, "fixture")), false, false, "test")

    @Test fun keepsPlainResultIfLaterSearchFails() = runBlocking {
        val result = LyricsFinder.resolve(song, null, { url ->
            if ("/get?" !in url) throw IOException("offline")
            assertTrue("artist_name=Artist&" in url)
            json.parseToJsonElement("""{"plainLyrics":"fixture"}""")
        }) { error("already have the words") }
        assertEquals(saved.lines, result?.lines)
    }

    @Test fun offlineAndMissingResponses() = runBlocking {
        assertSame(saved, LyricsFinder.resolve(song, saved, { throw IOException() }) { error("already cached") })
        assertSame(saved, LyricsFinder.resolve(song, null, { null }) { saved })
        assertSame(saved, LyricsFinder.resolve(song, null, { throw IOException() }) { saved })
    }

    @Test fun rejectsTimingFromAnotherVersion() = runBlocking {
        val result = LyricsFinder.resolve(song, null, { url ->
            if ("/get?" in url) json.parseToJsonElement("""{"duration":290,"syncedLyrics":"[00:01]fixture"}""") else null
        }) { error("plain fallback was lost") }
        assertEquals(false, result?.synced)
        assertEquals(saved.lines, result?.lines)
    }

    @Test fun ignoresBrokenStamps() {
        assertEquals(1200L, LyricsFinder.lrc("[999999999999999999999:10]bad\n[00:01.20]ok").single().start)
        assertTrue(LyricsFinder.lrc("[00:01]\n[00:02]").isEmpty())
    }

    @Test fun trackChangeDoesNotQueueBehindStalledSearch() = runBlocking {
        var fallback = false
        val old = launch(start = CoroutineStart.UNDISPATCHED) {
            LyricsFinder.forSong("old") {
                LyricsFinder.resolve(song, null, { awaitCancellation() }) { fallback = true; null }
            }
        }
        try {
            assertEquals("ready", withTimeout(1000) { LyricsFinder.forSong("new") { "ready" } })
        } finally {
            old.cancelAndJoin()
        }
        assertFalse(fallback)
        assertTrue(withTimeout(1000) { LyricsFinder.forSong("old") { true } })
    }
}
