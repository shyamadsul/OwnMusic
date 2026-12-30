package app.bbmplay

import com.sun.jna.*
import com.sun.jna.platform.win32.*
import com.sun.jna.ptr.*
import java.io.File
import java.io.IOException

/** Windows' own window for choosing a folder (IFileOpenDialog). */
internal object FolderPick {
    private fun call(o: Pointer, at: Int, vararg a: Any?): Int = com.sun.jna.Function.getFunction(o.getPointer(0).getPointer(at.toLong() * Native.POINTER_SIZE), com.sun.jna.Function.ALT_CONVENTION).invokeInt(arrayOf(o, *a))
    private fun ok(x: Int) { if (x < 0) throw IOException("0x%08x".format(x)) }
    fun ask(owner: Pointer?, title: String, show: Boolean = true): File? { val ole = Ole32.INSTANCE; val open = ole.CoInitializeEx(null, Ole32.COINIT_APARTMENTTHREADED).toInt() >= 0
        try { val d = PointerByReference(); ok(ole.CoCreateInstance(Guid.GUID("{DC1C5A9C-E88A-4DDE-A5A1-60F82A20AEF7}"), null, WTypes.CLSCTX_INPROC_SERVER, Guid.GUID("{D57C7288-D4AD-4768-BE02-9D969532D960}"), d).toInt()); val w = d.value
            try { val o = IntByReference(); ok(call(w, 10, o)); ok(call(w, 9, o.value or 0x20 or 0x40)); ok(call(w, 17, WString(title))); if (!show) return null
                val x = call(w, 3, owner); if (x == 0x800704C7.toInt()) return null; ok(x)
                val item = PointerByReference(); ok(call(w, 20, item)); try { val s = PointerByReference(); ok(call(item.value, 5, 0x80058000.toInt(), s)); try { return File(s.value.getWideString(0)) } finally { ole.CoTaskMemFree(s.value) } } finally { call(item.value, 2) }
            } finally { call(w, 2) } } finally { if (open) ole.CoUninitialize() } }
}
