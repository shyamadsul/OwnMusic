package app.bbmplay
import app.bbmplay.data.*
import kotlinx.coroutines.*
import org.junit.Test
import java.io.File
class StreamLive { @Test fun youtube() = runBlocking<Unit> { val d = File(System.getProperty("java.io.tmpdir"), "bbmplay-s"); val s = CoroutineScope(Dispatchers.IO); val c = SongCache(File(d, "c"), s, { 1L shl 30 }); val st = Streams(Library(d, s), c, { false }, null, { null })
    for (id in listOf("J7p4bzqLvCw", "4NRXx6U8ABQ", "dQw4w9WgXcQ", "RmYCOm4ehKs")) println("$id " + runCatching { st.options(id).map { "${it.codec} ${it.kbps} hls=${it.hls}" } }.fold({ it.toString() }, { it.toString() })) } }
