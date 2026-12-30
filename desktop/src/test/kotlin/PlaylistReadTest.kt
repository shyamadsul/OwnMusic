package app.bbmplay

import app.bbmplay.data.*
import org.junit.Assert.*
import org.junit.Test

class PlaylistReadTest {
    @Test fun privatePathsStayLocal() {
        val doc = PlaylistFiles.document("My list", listOf(
            Track("abcde123456", "First"), Track("/private/local.wav", "Second", source = Source.File)))
        val text = PlaylistFiles.encode(doc)
        assertFalse(text.contains("/private"))
        assertEquals(doc, PlaylistFiles.read(text))
        assertEquals("abcde123456", doc.songs.first().video)
        assertNull(doc.songs.last().video)
    }
    @Test fun rejectExternalAddress() {
        val doc = PlaylistFiles.Document("1-wave/1", "Test", listOf(PlaylistFiles.Item("Song", "Artist", 15, "file:///bad")))
        assertTrue(runCatching { PlaylistFiles.read(PlaylistFiles.encode(doc)) }.isFailure)
    }
    @Test fun csvEscapesCells() {
        val csv = PlaylistFiles.csv(listOf(PlaylistFiles.Item("=1+1", "A,B", 150)))
        assertTrue(csv.contains("\"'=1+1\",\"A,B\",150000,"))
    }
}