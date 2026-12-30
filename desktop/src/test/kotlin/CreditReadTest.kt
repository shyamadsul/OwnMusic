package app.bbmplay

import app.bbmplay.ui.playerCredits
import app.bbmplay.ui.creditMatch
import app.bbmplay.ui.soundtrackCard
import app.bbmplay.data.*
import org.junit.Assert.assertEquals
import org.junit.Test

class CreditReadTest {
    @Test fun recoverSongCreditsAndOpenTheWholeSoundtrack() {
        val song = Track("shelf", "Beliya", listOf(Ref("B Praak"), Ref("Jaani")), seconds = 225)
        val album = Ref("Lekh (Original Motion Picture Soundtrack)", "film-id")
        val detail = song.copy(id = "album-track", album = album)
        val wrong = detail.copy(artists = listOf(Ref("Other")))
        assertEquals(null, creditMatch(song, listOf(wrong, detail.copy(seconds = 120))))
        assertEquals(detail, creditMatch(song, listOf(wrong, detail)))
        assertEquals("Beliya" to "Lekh", playerCredits(detail))
        assertEquals("Beliya" to "Lekh", playerCredits(song.copy(title = "Beliya - From \"Lekh\"")))
        val single = Tile(Card(Kind.Album, "single", "Beliya (From \"Lekh\")"))
        val film = Card(Kind.Album, "film-id", album.name)
        assertEquals(film, soundtrackCard("Lekh", Results(single, listOf(Tile(film)))))
        assertEquals(null, soundtrackCard("Lekh", Results(single, listOf(Tile(film.copy(title = "Lekh 2"))))))
    }
    @Test fun radioFiltersCombineAndEscapeInput() {
        val q = Radio.filterQuery("A&B", "pop", "Hindi", "in", true, 1, true)
        assertEquals("order=clicktrend&reverse=true&limit=100&name=A%26B&tag=pop&language=hindi&countrycode=IN&codec=FLAC", q)
        assertEquals("order=name&reverse=false&limit=100", Radio.filterQuery("", "", "", "", false, 3, false))
    }
    @Test fun separateFilmWithoutChangingMetadata() {
        val t = Track("id", "Mera Yaar (From \"Lekh\")")
        assertEquals("Mera Yaar" to "Lekh", playerCredits(t))
        assertEquals("Mera Yaar (From \"Lekh\")", t.title)
        assertEquals("Song (Live)" to "Film", playerCredits(t.copy(title = "Song (Live)", album = Ref("Film (Original Motion Picture Soundtrack)"))))
        assertEquals("Song" to "City", playerCredits(t.copy(title = "Song", album = Ref("Song (From “City”)"))))
        assertEquals("Song (Live)" to null, playerCredits(t.copy(title = "Song (Live)")))
    }
}
