package app.bbmplay

import app.bbmplay.data.Card
import app.bbmplay.data.Kind
import app.bbmplay.data.Tile
import app.bbmplay.data.YtMusic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class PodcastReadTest {
    private val markets = listOf("IN" to "India", "GB" to "United Kingdom", "MX" to "Mexico")
    private fun show(id: String) = Tile(Card(Kind.Podcast, id, id))

    @Test fun oneUnavailableCountryDoesNotHideOtherShows() = runBlocking {
        val shelves = YtMusic.regionalPodcasts(markets) { code, _ ->
            when (code) {
                "IN" -> listOf(show("one"), show("one"), Tile(Card(Kind.Album, "song", "song")))
                "GB" -> throw IOException("offline")
                else -> listOf(show("one"), show("two"))
            }
        }
        assertEquals(listOf("India", "Mexico"), shelves.map { it.title })
        assertEquals(listOf(show("one"), show("two")), shelves.flatMap { it.entries })
    }

    @Test fun emptyResultsAreRetryable() = runBlocking {
        try {
            YtMusic.regionalPodcasts(markets) { _, _ -> emptyList() }
            fail("Do not cache an empty international result")
        } catch (_: IOException) { }
    }

    @Test fun leavingPodcastsCancelsRegionalWork() = runBlocking {
        try {
            YtMusic.regionalPodcasts(markets) { _, _ -> throw CancellationException("Home") }
            fail("Navigation cancellation must propagate")
        } catch (_: CancellationException) { }
    }
}
