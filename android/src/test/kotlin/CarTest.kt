package app.bbmplay

import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.session.*
import androidx.test.core.app.ApplicationProvider
import app.bbmplay.data.*
import com.google.common.util.concurrent.ListenableFuture
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf

/** What a car's screen gets to see when it asks, through the same door that Android Auto uses. */
@RunWith(RobolectricTestRunner::class)
class CarTest {
    private fun <T> ListenableFuture<T>.now(): T { val t = System.nanoTime(); while (!isDone) { if (System.nanoTime() - t > 15_000_000_000L) fail("no answer"); shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(20)); Thread.sleep(2) }; return get() }
    @Test fun theCarSeesTheLibrary() { val app = ApplicationProvider.getApplicationContext<BbmApplication>().bbm; val l = (1..5).map { Track("s$it", "Song $it", listOf(Ref("Singer $it")), seconds = 100) }
        l.forEach { app.library.like(it); app.library.played(it) }; app.library.create("Road", l)
        val s = Robolectric.buildService(PlayService::class.java).create().get(); val session = PlayService::class.java.getDeclaredField("session").apply { isAccessible = true }.get(s) as MediaLibraryService.MediaLibrarySession
        val b = MediaBrowser.Builder(s, session.token).buildAsync().now()
        fun kids(id: String): List<MediaItem> { val r = b.getChildren(id, 0, 100, null).now(); assertEquals(LibraryResult.RESULT_SUCCESS, r.resultCode); return r.value!! }; fun names(x: List<MediaItem>) = x.map { it.mediaMetadata.title.toString() }
        assertEquals("1-wave", b.getLibraryRoot(null).now().value!!.mediaMetadata.title.toString()); assertEquals(listOf("Home", "Library", "Radio", "Sound"), names(kids("root")))
        val home = kids("home"); assertTrue(names(home).containsAll(listOf("Resume playback", "Shuffle liked songs", "Song 5", "Road"))); val lists = kids("lists"); assertTrue(names(lists).containsAll(listOf("Liked songs", "Downloads", "Road")))
        val liked = kids("liked"); assertEquals("Shuffle all", names(liked).first()); assertEquals(6, liked.size); assertTrue(liked.all { it.mediaMetadata.isPlayable == true }); assertEquals("Singer 5", liked[1].mediaMetadata.artist.toString()); assertEquals(6, kids(lists.first { it.mediaMetadata.title == "Road" }.mediaId).size)
        // A touch on a sound changes the studio and not the song.
        val bass = kids("sound").first { it.mediaMetadata.title == "Bass" }; b.setMediaItem(bass); val t = System.nanoTime(); while (app.soundNow() != "Bass" && System.nanoTime() - t < 5_000_000_000L) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(20)); Thread.sleep(2) }; assertEquals("Bass", app.soundNow()); assertNull(app.player.queue.value.current)
        b.release() }
}
