package app.bbmplay.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import app.bbmplay.*
import app.bbmplay.data.*
import app.bbmplay.data.Card
import kotlinx.coroutines.*
import kotlin.math.*

@Composable
private fun CollectionPage(
    c: Card,
    tracks: List<Track>,
    facts: String,
    about: String? = null,
    by: Ref? = null,
    own: String? = null,
    shelves: List<Shelf> = emptyList(),
    numbers: Boolean,
    state: Load<*>,
    again: () -> Unit,
    st: LazyListState = rememberLazyListState(),
    more: Boolean = false,
    picture: (@Composable (Dp) -> Unit)? = null,
    extra: (@Composable () -> Unit)? = null,
    reorder: ((Int, Int) -> Unit)? = null
) {
    val app = LocalApp.current
    val d by app.library.data.collectAsState()
    val p = paint
    val menu = LocalMenu.current
    val art = c.art ?: tracks.firstOrNull()?.art
    var find by remember { mutableStateOf("") }
    var finding by remember { mutableStateOf(false) }
    OnBack(finding) { finding = false; find = "" }
    var full by remember { mutableStateOf(false) }
    val picks = remember(c.id) { SongPicks() }
    OnBack(picks.active) { picks.clear() }
    val tv = LocalForm.current == Form.Tv
    BoxWithConstraints {
        val wide = maxWidth > 700.dp
        val shown = if (find.isBlank()) tracks else tracks.filter { it.title.contains(find, true) || it.artist.contains(find, true) }
        val trackKeys = remember(shown) {
            val seen = HashMap<String, Int>()
            shown.map { t ->
                val n = (seen[t.id] ?: 0) + 1
                seen[t.id] = n
                if (n == 1) "track:${t.id}" else "track:${t.id}#$n"
            }
        }
        val size = if (wide) 240.dp else (maxWidth * 0.58f).coerceAtMost(280.dp)
        // Optional drag-to-reorder for the user's own playlists (mirrors QueuedSongs).
        val drags = reorder != null && !tv && !picks.active && find.isBlank() && shown.size > 1 && state is Load.Done
        val dragsNow by rememberUpdatedState(drags)
        val shownSize by rememberUpdatedState(shown.size)
        val moveFn by rememberUpdatedState(reorder)
        var held by remember { mutableIntStateOf(-1) }
        var dragY by remember { mutableFloatStateOf(0f) }
        var grab by remember { mutableFloatStateOf(0f) }
        val density = LocalDensity.current
        fun rowAt(at: Float) = st.layoutInfo.let { l -> l.visibleItemsInfo.firstOrNull { it.index in 1..shownSize && at >= it.offset - l.viewportStartOffset && at < it.offset - l.viewportStartOffset + it.size } }
        fun target(): Int = rowAt(dragY)?.let { it.index - 1 } ?: st.layoutInfo.visibleItemsInfo.filter { it.index in 1..shownSize }.let { v ->
            val l = st.layoutInfo
            if (v.isEmpty()) held else if (dragY < v.first().offset - l.viewportStartOffset) v.first().index - 1 else v.last().index - 1
        }
        val goal by remember { derivedStateOf { if (held < 0) -1 else target() } }
        val head = with(density) { LocalHead.current.toPx() }
        val foot = with(density) { LocalFoot.current.toPx() }
        if (held >= 0) LaunchedEffect(Unit) {
            val zone = with(density) { 84.dp.toPx() }
            val most = with(density) { 1700.dp.toPx() }
            var last = withFrameNanos { it }
            while (true) {
                val t = withFrameNanos { it }
                val dt = ((t - last) / 1e9f).coerceIn(0f, .1f)
                last = t
                val h = st.layoutInfo.viewportSize.height
                val up = head + zone - dragY
                val down = dragY - (h - foot - zone)
                fun pace(x: Float) = most * (.12f + .88f * (x / zone).coerceAtMost(1f))
                val v = if (up > 0) -pace(up) else if (down > 0) pace(down) else 0f
                if (v != 0f) st.scrollBy(v * dt)
            }
        }
        val turned = LocalLayoutDirection.current == LayoutDirection.Rtl
        val edge = side() - 4.dp
        Box(Modifier.fillMaxSize().pointerInput(turned) {
            awaitEachGesture {
                val down = awaitFirstDown(false, PointerEventPass.Initial)
                val x = if (turned) down.position.x else this.size.width - down.position.x
                val r = rowAt(down.position.y)
                if (!dragsNow || r == null || x < edge.toPx() || x > edge.toPx() + 48.dp.toPx()) return@awaitEachGesture
                down.consume()
                dragY = down.position.y
                grab = dragY - (r.offset - st.layoutInfo.viewportStartOffset)
                held = r.index - 1
                app.platform.tick()
                try {
                    while (true) {
                        val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                        ch.consume()
                        if (!ch.pressed) {
                            val a = held; val b = target(); held = -1
                            if (a >= 0 && a != b) moveFn?.invoke(a, b)
                            break
                        }
                        dragY = ch.position.y
                    }
                } finally { held = -1 }
            }
        }) {
            Rows(Modifier.fillMaxSize(), st, roomy(picks.active)) {
                item("head") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = side(), vertical = 4.dp)) {
                        if (!tv) RoundB(Icons.AutoMirrored.Rounded.ArrowBack, "Back", 44.dp, 23.dp, fill = p.high.part(0.8f)) { app.nav.back() }
                        Spacer(Modifier.weight(1f))
                        if (tracks.size > 8 && !tv) RoundB(Icons.Rounded.Search, "Find in this list", 44.dp, 22.dp, fill = p.high.part(0.8f)) { finding = !finding; find = "" }
                    }
                    val info = @Composable { al: Alignment.Horizontal ->
                        Column(horizontalAlignment = al) {
                            val ta = if (al == Alignment.CenterHorizontally) TextAlign.Center else TextAlign.Start
                            if (c.kind == Kind.Concert) {
                                Tag(if (c.id.startsWith(FreeAlbums.MARK)) "FREE ALBUM" else if (tracks.isNotEmpty() && tracks.none { it.lossless }) "CONCERT" else "LOSSLESS CONCERT")
                                Spacer(Modifier.height(8.dp))
                            }
                            T(c.title, Type.title.copy(fontSize = if (wide) 40.sp else 27.sp, lineHeight = if (wide) 44.sp else 31.sp), lines = 3, align = ta)
                            val who = by?.name ?: c.subtitle
                            if (who.isNotEmpty()) Box(if (by?.id?.startsWith("UC") == true) Modifier.tap(RoundedCornerShape(8.dp)) { app.nav.go(Page.ArtistPage(by.id, by.name)) }.padding(vertical = 3.dp) else Modifier.padding(vertical = 3.dp)) {
                                if (by?.id?.startsWith("UC") == true) Plate(by.name, Type.item.copy(fontSize = 15.sp)) { app.nav.artist(by) }
                                else T(who, Type.item.copy(fontSize = 16.sp), color = p.soft, lines = 2, align = ta)
                            }
                            val total = tracks.sumOf { it.seconds }
                            T(facts.ifEmpty { listOfNotNull("${tracks.size} songs".takeIf { tracks.isNotEmpty() }, if (total > 0) "${total / 60} minutes" else null).joinToString(" • ") }, Type.small, color = p.faint, lines = 2, align = ta)
                            Spacer(Modifier.height(16.dp))
                            Row(Modifier.focusGroup(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                if (tracks.isNotEmpty()) {
                                    val spot = LocalSpot.current; val lead = remember { FocusRequester() }
                                    if (spot != null) SideEffect { if (spot.value == null) spot.value = lead }
                                    Pill("Play", Icons.Rounded.PlayArrow, true, true, Modifier.focusRequester(lead)) { app.player.play(tracks, 0, c.title) }
                                    RoundB(Icons.Rounded.Shuffle, "Shuffle", 48.dp, 23.dp, fill = p.high) { app.player.play(tracks, 0, c.title, shuffle = true) }
                                    SaveButton(tracks)
                                    RoundB(Icons.Rounded.Checklist, "Select songs", 48.dp, 22.dp, fill = p.high) { if (picks.active) picks.clear() else picks.active = true }
                                }
                                if (own == null) {
                                    val k = d.saved.any { it.id == c.id }
                                    RoundB(if (k) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, if (k) "Remove from your library" else "Keep in your library", 48.dp, 23.dp, if (k) p.accent else p.text, p.high) {
                                        app.library.keep(c.copy(art = art))
                                    }
                                } else RoundB(Icons.Rounded.MoreHoriz, "More", 48.dp, 23.dp, fill = p.high) {
                                    d.playlists.firstOrNull { it.id == own }?.let { pl ->
                                        menu(Menu.Pick(pl.name, listOf("Edit details", "Rename", "Copy as text", "Export playlist", "Delete"), -1) { i ->
                                            when (i) {
                                                0 -> app.scope.launch { delay(250); menu(EditPlaylistSheet(pl.id)) }
                                                1 -> app.scope.launch { delay(250); menu(Menu.Name(pl)) }
                                                2 -> { app.platform.copy(pl.tracks.joinToString("\n") { "${it.artist} - ${it.title}" }); app.say("Copied") }
                                                3 -> app.scope.launch { delay(250); menu(exportMenu(app, pl.name, pl.tracks)) }
                                                4 -> app.scope.launch { delay(250); menu(askDelete(app, c.title, own) { app.nav.back() }) }
                                                else -> Unit
                                            }
                                        })
                                    }
                                }
                            }
                        }
                    }
                    val pic = @Composable { picture?.invoke(size) ?: Art(art, Modifier.size(size).shadow(26.dp, RoundedCornerShape(26.dp), spotColor = Color.Black), RoundedCornerShape(26.dp), 900, icon(c.kind)) }
                    if (wide) Row(Modifier.fillMaxWidth().padding(horizontal = side(), vertical = 14.dp), verticalAlignment = Alignment.Bottom) {
                        pic(); Spacer(Modifier.width(30.dp)); Box(Modifier.weight(1f)) { info(Alignment.Start) }
                    } else Column(Modifier.fillMaxWidth().padding(horizontal = side()), horizontalAlignment = Alignment.CenterHorizontally) {
                        pic(); Spacer(Modifier.height(20.dp)); info(Alignment.CenterHorizontally)
                    }
                    if (finding) Field(find, "Find in this list", Modifier.fillMaxWidth().padding(horizontal = side(), vertical = 10.dp)) { find = it }
                    if (!about.isNullOrBlank()) Box(Modifier.padding(horizontal = side(), vertical = 10.dp).tap(RoundedCornerShape(10.dp), sink = 0.99f) { full = !full }) {
                        T(about, Type.body, color = p.soft, lines = if (full) 60 else 2)
                    }
                    extra?.invoke(); Spacer(Modifier.height(12.dp))
                }
                if (state is Load.Busy) item("busy") { Busy() }
                if (state is Load.Failed) item("failed") { Sorry(state.why, again = again) }
                items(shown.size, key = { trackKeys[it] }) { i ->
                    val t = shown[i]
                    val step = st.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 1 + held }?.size?.toFloat() ?: with(density) { 70.dp.toPx() }
                    val gap by animateFloatAsState(when { held < 0 -> 0f; i > held && i <= goal -> -step; i < held && i >= goal -> step; else -> 0f }, if (held < 0 || LocalStill.current) snap() else tween(130), label = "colGap")
                    if (picks.active) PickRow(picks, t)
                    else SongRow(
                        t,
                        modifier = Modifier.graphicsLayer { translationY = gap; alpha = if (i == held) 0f else 1f },
                        number = if (numbers) i + 1 else null,
                        art = !numbers,
                        sub = if (numbers) t.artist.ifBlank { c.subtitle } else null,
                        trailing = if (drags) ({
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RoundB(Icons.Rounded.MoreHoriz, "More for ${t.title}", 40.dp, 22.dp, p.soft) { menu(Menu.ForSong(t, list = own)) }
                                Box(Modifier.size(44.dp).semantics { contentDescription = "Drag to move" }, contentAlignment = Alignment.Center) {
                                    Ic(Icons.Rounded.DragHandle, 22.dp, p.soft)
                                }
                            }
                        }) else null
                    ) {
                        if (app.player.queue.value.current?.id != t.id) app.player.play(shown, i, c.title)
                        app.nav.show()
                    }
                }
                if (state is Load.Done && tracks.isEmpty()) item("empty") { Sorry("Nothing in here yet", Icons.Rounded.MusicOff, null) }
                if (more) item("more") { Busy() }
                items(shelves.size, key = { i -> "rel-$i-${shelves[i].title}" }) { Box(Modifier.padding(top = 24.dp)) { ShelfView(shelves[it]) } }
            }
            if (held in shown.indices) SongRow(
                shown[held],
                modifier = Modifier.offset { IntOffset(0, (dragY - grab).roundToInt()) }.padding(horizontal = 4.dp).raisedCard(RoundedCornerShape(22.dp)),
                trailing = { Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.DragHandle, 22.dp, p.text) } }
            ) { }
            if (picks.active) SongPicksBar(
                picks, shown, c.title,
                if (own == null) null else ({
                    val ids = picks.chosen.keys.toHashSet()
                    app.library.playlist(own) { x -> x.copy(tracks = x.tracks.filter { it.id !in ids }) }
                    app.say("Removed ${songCount(ids.size)}")
                    picks.clear()
                })
            )
        }
    }
}

@Composable
fun OpenedPage(card: Card) {
    val app = LocalApp.current
    val l = load("open:${card.id}") { openCard(app, card) }
    val s = l.state.value
    val c = (s as? Load.Done)?.v
    val later = remember(c) { mutableStateListOf<Track>() }
    var next by remember(c) { mutableStateOf(c?.next) }
    var busy by remember { mutableStateOf(false) }
    val st = rememberLazyListState()
    val shownCard = c?.card?.let { x -> x.copy(art = x.art ?: card.art) } ?: card
    LaunchedEffect(card.id, shownCard.art) {
        if (shownCard.title.isNotBlank()) app.library.visited(shownCard.copy(art = shownCard.art ?: c?.tracks?.firstOrNull()?.art))
    }
    CollectionPage(
        shownCard, c?.tracks.orEmpty() + later, c?.facts.orEmpty(), c?.about, c?.by,
        shelves = c?.shelves.orEmpty(),
        numbers = card.kind == Kind.Album || card.kind == Kind.Concert,
        state = s, again = l.again, st = st, more = next != null,
        extra = c?.rights?.let { r -> { RightsRow(r, Modifier.padding(horizontal = side(), vertical = 6.dp)) } }
    )
    LaunchedEffect(c, next) {
        val n = next
        if (n != null && !busy) {
            busy = true
            try {
                val (t, m) = withContext(Dispatchers.Default) { YtMusic.collectionMore(n) }
                later += t
                next = m.takeIf { t.isNotEmpty() && later.size < 5000 }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { next = null }
            finally { busy = false }
        }
    }
}

@Composable
fun OwnListPage(id: String) {
    val app = LocalApp.current
    val d by app.library.data.collectAsState()
    val pl = d.playlists.firstOrNull { it.id == id } ?: return Column(Modifier.padding(pads())) {
        PageTop("Playlist"); Sorry("This playlist is gone", Icons.Rounded.MusicOff, null)
    }
    val title = remember(d.playlists, id) { playlistTitles(d.playlists).getValue(id) }
    val art = pl.cover ?: pl.tracks.firstOrNull()?.art
    LaunchedEffect(id, title, art) {
        app.library.visited(Card(Kind.Playlist, "own:$id", title, "Your playlist", art))
    }
    CollectionPage(
        Card(Kind.Playlist, id, title, "Your playlist", art),
        pl.tracks, "", pl.about, own = id, numbers = false,
        state = Load.Done(Unit), again = {},
        picture = { sz ->
            if (!pl.cover.isNullOrBlank()) Art(pl.cover, Modifier.size(sz).shadow(26.dp, RoundedCornerShape(26.dp), spotColor = Color.Black), RoundedCornerShape(26.dp), 900, Icons.AutoMirrored.Rounded.QueueMusic)
            else if (pl.tracks.isEmpty()) Cover(pl, sz, RoundedCornerShape(26.dp))
            else OpenFolder(pl.tracks, sz * 1.08f, if (pl.imported) Icons.Rounded.FileDownload else Icons.Rounded.MusicNote, pl.id)
        },
        reorder = { from, to ->
            app.library.playlist(id) { x ->
                val list = x.tracks.toMutableList()
                if (from in list.indices && to in list.indices && from != to) {
                    val item = list.removeAt(from)
                    list.add(to, item)
                }
                x.copy(tracks = list)
            }
        }
    )
}
