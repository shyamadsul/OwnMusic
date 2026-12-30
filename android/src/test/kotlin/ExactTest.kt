import android.media.AudioFormat.*
import app.bbmplay.Exact
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

/** Every bit of a file has to come out on the other side. */
class ExactTest {
    private fun b(n: Int) = ByteBuffer.allocate(n).order(ByteOrder.nativeOrder())
    @Test fun all16() { val n = 65536
        for (to in Exact.holds(ENCODING_PCM_16BIT)) { val i = b(n * 2); for (v in -32768..32767) i.putShort(v.toShort()); i.flip(); val o = b(n * Exact.bytes(to)); Exact.move(i, ENCODING_PCM_16BIT, o, to, n); o.flip()
            for (v in -32768..32767) assertEquals(v, when (to) { ENCODING_PCM_16BIT -> o.short.toInt(); ENCODING_PCM_32BIT -> { val x = o.int; assertEquals(0, x and 0xffff); x shr 16 }; else -> three(o).also { assertEquals(0, it and 0xff) } shr 8 }) } }
    private fun three(o: ByteBuffer) = (o.get().toInt() and 255) or ((o.get().toInt() and 255) shl 8) or (o.get().toInt() shl 16)
    @Test fun all24() { val block = 1 shl 20
        for (to in listOf(ENCODING_PCM_24BIT_PACKED, ENCODING_PCM_32BIT)) for (from in -8388608 until 8388608 step block) { val i = b(block * 4); for (k in 0 until block) i.putFloat((from + k) / 8388608f); i.flip(); val o = b(block * Exact.bytes(to)); Exact.move(i, ENCODING_PCM_FLOAT, o, to, block); o.flip()
            for (k in 0 until block) { val x = if (to == ENCODING_PCM_32BIT) o.int shr 8 else three(o); if (x != from + k) fail("${from + k} became $x") } } }
    @Test fun tooLoudStaysAtTheTop() { val i = b(8); i.putFloat(1.5f); i.putFloat(-1.5f); i.flip(); val o = b(8); Exact.move(i, ENCODING_PCM_FLOAT, o, ENCODING_PCM_32BIT, 2); o.flip(); assertEquals(8388607 shl 8, o.int); assertEquals(Int.MIN_VALUE, o.int) }
}
