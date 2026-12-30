package app.bbmplay.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.*
import app.bbmplay.*
import app.bbmplay.data.*

@Composable
fun MinePage() {
    val app = LocalApp.current
    val d by app.library.data.collectAsState()
    val hist by app.library.history.collectAsState()
    val menu = LocalMenu.current
    val p = paint
    val form = LocalForm.current
    var f by rememberSaveable { mutableIntStateOf(0) }
    val kinds = listOf("Playlists", "Albums", "Artists")
    val playlists = rememberPlaylistShelf(d)
    val smart = remember(d.liked, d.downloads, hist.size) { app.library.smartLists() }
    Rows(Modifier.sweep { w -> val n = f + w; if (n in kinds.indices) { f = n; true } else if (n < 0) { app.nav.go(Page.Explore); true } else { app.nav.spot = true; true } }, contentPadding = pads()) {
        item("top") {
            PageTop("Library", false) {
                if (form != Form.Tv) {
                    RoundB(Icons.Rounded.FileDownload, "Bring playlists from elsewhere", 44.dp, 23.dp) { app.nav.go(Page.ImportPage()) }
                    RoundB(Icons.Rounded.Add, "New playlist", 44.dp, 26.dp) { menu(Menu.Name(null)) }
                }
                if (form == Form.Phone && !LocalWide.current) GearB()
            }
            class B(val t: String, val n: String, val i: ImageVector, val to: Page)
            val jobs = app.downloads.jobs.size
            val l = listOf(
                B("Liked", "${d.liked.size} songs", Icons.Rounded.Favorite, Page.Mine2("liked")),
                B("Downloads", if (jobs > 0) "$jobs on their way" else "${d.downloads.size} songs", Icons.Rounded.DownloadDone, Page.Mine2("downloads")),
                B("On this device", "Your own files", Icons.Rounded.Folder, Page.Mine2("own")),
                B("In numbers", "Your listening", Icons.Rounded.Insights, Page.Rotation)
            )
            BoxWithConstraints(Modifier.padding(horizontal = side(), vertical = 8.dp)) {
                val n = if (maxWidth > 760.dp) 4 else 2
                Column(Modifier.focusGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    l.chunked(n).forEach { r ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            r.forEach { b ->
                                val sh = RoundedCornerShape(22.dp)
                                Column(Modifier.weight(1f).height(112.dp).raisedCard(sh).tap(sh, grow = 1.03f) { app.nav.go(b.to) }.padding(15.dp)) {
                                    Lens(b.i, 35.dp); Spacer(Modifier.weight(1f)); T(b.t, Type.item); T(b.n, Type.small, color = p.soft)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Segments(kinds, f, Modifier.padding(horizontal = side()).widthIn(max = 460.dp).fillMaxWidth()) { f = it }
            Spacer(Modifier.height(10.dp))
        }
        if (f == 0 && smart.isNotEmpty()) item(key = "smart-playlists") {
            Column(Modifier.padding(bottom = 8.dp)) {
                T("Smart playlists", Type.small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), Modifier.padding(start = side() + 2.dp, bottom = 6.dp), p.soft)
                val st = rememberLazyListState()
                LazyRow(Modifier.fadeEdges(14.dp).grab(st, true), st, contentPadding = PaddingValues(horizontal = side()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(smart.size, key = { smart[it].key }) { i ->
                        val sm = smart[i]
                        val ic = when (sm.key) {
                            "smart:most_month" -> Icons.Rounded.Insights
                            "smart:forgotten" -> Icons.Rounded.History
                            else -> Icons.Rounded.DownloadDone
                        }
                        val sh = RoundedCornerShape(20.dp)
                        Row(Modifier.widthIn(min = 196.dp, max = 248.dp).raisedCard(sh).tap(sh, sink = 0.98f) { app.nav.go(Page.Mine2(sm.key)) }.padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Lens(ic, 38.dp)
                            Column(Modifier.padding(start = 11.dp)) {
                                T(sm.title, Type.item.copy(fontSize = 14.5.sp), lines = 1)
                                T(sm.subtitle, Type.small.copy(fontSize = 12.sp), color = p.soft, lines = 1)
                            }
                        }
                    }
                }
            }
        }
        if (f == 0) playlists()
        val s = d.saved.filter { when (f) { 0 -> false; 1 -> it.kind == Kind.Album || it.kind == Kind.Concert; else -> it.kind == Kind.Artist } }
        items(s.size, key = { i -> "saved-${s[i].id}" }) { CardRow(s[it]) }
        if (f == 1 && app.server() != null) item("server-new") {
            val a = load("server:new", 10) { app.server()!!.albums("newest") }.state.value
            if (a is Load.Done) Box(Modifier.padding(top = 16.dp)) { ShelfView(Shelf("On your server", a.v, strap = "YOUR OWN MUSIC")) }
        }
        if (s.isEmpty() && (f != 0 || d.playlists.isEmpty() && d.saved.none { it.kind == Kind.Playlist || it.kind == Kind.Podcast })) item("empty") {
            Sorry(
                when (f) { 0 -> "Make your first playlist, or bring yours from another service"; 1 -> "Albums you keep appear here"; else -> "Artists you follow appear here" },
                icon(when (f) { 0 -> Kind.Playlist; 1 -> Kind.Album; else -> Kind.Artist }),
                if (f == 0) "Bring my playlists" else null
            ) { app.nav.go(Page.ImportPage()) }
        }
    }
}

@Composable
fun MineList(what: String) {
    if (what == "own") { DeviceLibrary(); return }
    if (what == "queued") { QueuedSongs(); return }
    if (what == "liked") { LikedSongs(); return }
    val export = LocalMenu.current
    val app = LocalApp.current
    val d by app.library.data.collectAsState()
    val hist by app.library.history.collectAsState()
    val p = paint
    val smart = remember(what, d.liked, d.downloads, hist.size) {
        if (what.startsWith("smart:")) app.library.smartLists().firstOrNull { it.key == what } else null
    }
    val (title, l) = when {
        what.startsWith("smart:") -> (smart?.title ?: "Smart playlist") to smart?.tracks.orEmpty()
        what == "downloads" -> "Downloads" to remember(d.downloads) { d.downloads.values.sortedByDescending { it.at }.map { it.track } }
        else -> "On this device" to app.own.orEmpty()
    }
    var sort by rememberSaveable(what) { mutableIntStateOf(0) }
    var q by rememberSaveable(what) { mutableStateOf("") }
    var format by rememberSaveable(what) { mutableIntStateOf(0) }
    val filtered = remember(l, format) {
        when (format) {
            1 -> l.filter { it.lossless }
            2 -> l.filter { it.flac }
            else -> l
        }
    }
    val shown = remember(filtered, sort, q) {
        (if (q.isBlank()) filtered else filtered.filter { it.title.contains(q, true) || it.artist.contains(q, true) || it.album?.name.orEmpty().contains(q, true) }).let { x ->
            when (sort) {
                1 -> x.sortedBy { it.title.lowercase() }
                2 -> x.sortedBy { it.artist.lowercase() }
                3 -> x.sortedBy { it.album?.name.orEmpty().lowercase() }
                else -> x
            }
        }
    }
    Rows(Modifier.fillMaxSize().sweep { step ->
        val next = sort + step
        if (next in 0..3 && l.isNotEmpty()) { sort = next; true }
        else if (step < 0) app.nav.back() else false
    }, contentPadding = pads()) {
        item("top") {
            val sz = if (what == "downloads") remember(d.downloads) { d.downloads.values.sumOf { it.size } } else 0L
            val sub = smart?.subtitle ?: (songCount(l.size) + if (what == "downloads" && sz > 0) " • ${sz shr 20} MB" else "")
            PageTop(title, sub = sub) {
                if (shown.isNotEmpty() && LocalForm.current != Form.Tv) RoundB(Icons.Rounded.IosShare, "Export playlist", 44.dp, 23.dp) { export(exportMenu(app, title, shown)) }
            }
            if (l.isNotEmpty()) {
                if (what == "downloads") {
                    Chips(listOf("All · " + l.size, "Lossless · " + remember(l) { l.count { it.lossless } }, "FLAC · " + remember(l) { l.count { it.flac } }), format) { format = it }
                    if (shown.isEmpty()) T("No matching songs", Type.small, Modifier.padding(horizontal = side(), vertical = 10.dp), p.soft)
                }
                if (shown.isNotEmpty()) BigPlay(shown, title, Modifier.padding(horizontal = side(), vertical = 10.dp))
                if (l.size > 12 && LocalForm.current != Form.Tv) Field(q, "Find", Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(horizontal = side(), vertical = 6.dp)) { q = it }
                Segments(listOf("Newest", "Title", "Artist", "Album"), sort, Modifier.padding(horizontal = side(), vertical = 8.dp).widthIn(max = 460.dp).fillMaxWidth()) { sort = it }
            }
        }
        if (what == "downloads") {
            val j = app.downloads.jobs
            if (j.isNotEmpty()) {
                item("load-head") { LoadHead(Modifier.widthIn(max = 900.dp).padding(horizontal = side(), vertical = 10.dp)) }
                items(j.size, { "job:" + j[it].track.id }) { i -> Box(Modifier.animateItem().widthIn(max = 900.dp)) { LoadRow(j[i], side() - 8.dp, i == 0) } }
            }
            item("place-row") { PlaceRow(Modifier.widthIn(max = 900.dp).padding(horizontal = side() - 8.dp, vertical = 10.dp)) }
        }
        if (l.isEmpty() && app.downloads.jobs.isEmpty()) item("empty") {
            Sorry(
                when {
                    what == "downloads" -> "Songs you download play without a network"
                    what.startsWith("smart:") -> "Nothing matches this smart playlist yet"
                    else -> "No music files found on this device"
                },
                Icons.Rounded.MusicOff, null
            )
        }
        items(shown.size, key = { i -> "$what-$i-${shown[i].id}" }) { i ->
            val x = if (what == "downloads") d.downloads[shown[i].id] else null
            if (x != null) KeptRow(x, side()) { app.player.play(shown, i, title) }
            else SongRow(shown[i]) { app.player.play(shown, i, title) }
        }
    }
}
