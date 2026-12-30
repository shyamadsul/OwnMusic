package app.bbmplay

import android.content.Context
import android.media.*
import android.os.Build
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.roundToInt

/** Whole samples from one shape into another that can hold every bit of it. */
internal object Exact {
    fun bytes(encoding: Int) = when (encoding) { AudioFormat.ENCODING_PCM_16BIT -> 2; AudioFormat.ENCODING_PCM_24BIT_PACKED -> 3; else -> 4 }
    /** The shapes that lose nothing, best first. Float comes from files with up to 24 bits. */
    fun holds(from: Int) = when (from) {
        AudioFormat.ENCODING_PCM_16BIT -> listOf(AudioFormat.ENCODING_PCM_16BIT, AudioFormat.ENCODING_PCM_24BIT_PACKED, AudioFormat.ENCODING_PCM_32BIT)
        AudioFormat.ENCODING_PCM_FLOAT -> listOf(AudioFormat.ENCODING_PCM_24BIT_PACKED, AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT)
        else -> emptyList() }
    fun move(i: ByteBuffer, from: Int, o: ByteBuffer, to: Int, samples: Int) { i.order(ByteOrder.nativeOrder()); o.order(ByteOrder.nativeOrder())
        repeat(samples) {
            val v = if (from == AudioFormat.ENCODING_PCM_16BIT) i.short.toInt() shl 16 else (i.float * 8388608f).roundToInt().coerceIn(-8388608, 8388607) shl 8
            when (to) { AudioFormat.ENCODING_PCM_16BIT -> o.putShort((v shr 16).toShort()); AudioFormat.ENCODING_PCM_32BIT -> o.putInt(v)
                else -> { o.put((v shr 8).toByte()); o.put((v shr 16).toByte()); o.put((v shr 24).toByte()) } } } }
}

/**
 * Hands a USB DAC the samples just as they are in the file, at the file's own rate. Normally Android runs everything
 * through its mixer, which brings it all to one rate. From Android 14 on, an app may ask for a way past it: no root, no
 * driver of its own. Where the phone or the DAC can't do that for a song, it plays the usual way.
 */
@OptIn(UnstableApi::class)
class ExactOutput(c: Context) : DefaultAudioSink.AudioTrackProvider {
    private val am = c.getSystemService(AudioManager::class.java)
    @Volatile var on = false
    /** Where the sound goes untouched right now, else null. */
    @Volatile var to: String? = null; private set
    private var held: AudioTrack? = null

    override fun getAudioTrack(f: AudioSink.AudioTrackConfig, a: androidx.media3.common.AudioAttributes, session: Int, context: Context?): AudioTrack {
        if (on && Build.VERSION.SDK_INT >= 34 && !f.tunneling && !f.offload) runCatching { past(f, a.audioAttributesV21.audioAttributes, session) }.getOrNull()?.let { return it }
        return DefaultAudioSink.AudioTrackProvider.DEFAULT.getAudioTrack(f, a, session, context)
    }

    @RequiresApi(34) private fun past(f: AudioSink.AudioTrackConfig, a: AudioAttributes, session: Int): AudioTrack? {
        val shapes = Exact.holds(f.encoding)
        for (d in usb(am)) { val m = am.getSupportedMixerAttributes(d).filter { it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT && it.format.sampleRate == f.sampleRate && it.format.channelMask == f.channelConfig && it.format.encoding in shapes }.minByOrNull { shapes.indexOf(it.format.encoding) } ?: continue
            if (!am.setPreferredMixerAttributes(a, d, m)) continue
            val per = Exact.bytes(f.encoding) * m.format.channelCount; val frames = f.bufferSize / per
            val t = Track(a, m.format, frames * Exact.bytes(m.format.encoding) * m.format.channelCount, session, f.encoding, d)
            if (t.state != AudioTrack.STATE_INITIALIZED) { t.release(); am.clearPreferredMixerAttributes(a, d); continue }
            synchronized(this) { held = t; to = d.productName?.toString()?.trim().orEmpty().ifEmpty { "USB" } }
            return t }
        return null
    }

    @RequiresApi(34) private inner class Track(private val a: AudioAttributes, f: AudioFormat, size: Int, session: Int, private val from: Int, private val d: AudioDeviceInfo) : AudioTrack(a, f, size, MODE_STREAM, session) {
        private val shape = f.encoding; private val ch = f.channelCount; private var box = ByteBuffer.allocateDirect(1 shl 16)
        override fun write(b: ByteBuffer, size: Int, mode: Int): Int {
            if (from == shape) return super.write(b, size, mode)
            val i = Exact.bytes(from) * ch; val o = Exact.bytes(shape) * ch; val n = min(size / i, box.capacity() / o); if (n == 0) return 0
            box.clear(); val at = b.position(); Exact.move(b, from, box, shape, n * ch); box.flip()
            val k = super.write(box, n * o, mode); val took = if (k > 0) k / o * i else 0
            // What found no room is offered again.
            b.position(at + took); return if (k < 0) k else took
        }
        override fun release() { super.release(); synchronized(this@ExactOutput) { if (held === this) { held = null; to = null; runCatching { am.clearPreferredMixerAttributes(a, d) } } } }
    }

    companion object {
        fun usb(am: AudioManager) = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET || it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY }
    }
}
