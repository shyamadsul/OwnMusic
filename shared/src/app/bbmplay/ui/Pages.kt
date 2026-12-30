package app.bbmplay.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import app.bbmplay.*
import app.bbmplay.data.*
import app.bbmplay.data.Card
import kotlinx.coroutines.*
import kotlin.math.*

/** The listening of the last [days], worked out beside the screen; until then the last answer stays. */
internal val looks = HashMap<Int, Library.Look>()
internal val rooted = HashMap<String, List<String>>()
@Composable
internal fun look(days: Int, n: Int): Library.Look {
    val app = LocalApp.current
    val v by produceState(looks[days] ?: Library.Look(0, 0, emptyList(), emptyList(), List(24) { 0 }, emptyMap(), 0, 0), days, n) {
        value = withContext(Dispatchers.Default) { app.library.lookBack(System.currentTimeMillis() - days * 86_400_000L) }.also { looks[days] = it }
    }
    return v
}

@Composable
fun PageView(page: Page, modifier: Modifier = Modifier) = Box(modifier.fillMaxSize()) {
    when (page) {
        Page.Home -> HomePage()
        Page.Explore -> ExplorePage()
        Page.Mine -> MinePage()
        is Page.Opened -> OpenedPage(page.card)
        is Page.ArtistPage -> ArtistView(page)
        is Page.Listing -> ListingPage(page.title, page.more)
        is Page.Mine2 -> MineList(page.what)
        is Page.OwnList -> OwnListPage(page.id)
        Page.RadioPage -> RadioView()
        Page.ConcertsPage -> ConcertsView()
        Page.Studio -> StudioView(Modifier.widthIn(max = 1180.dp), PaddingValues(top = LocalHead.current + 14.dp, bottom = LocalFoot.current + 24.dp))
        Page.Rotation -> LookBack()
        Page.SettingsPage -> SettingsView()
        is Page.ImportPage -> ImportView(page.link)
        is Page.ImportSong -> ImportSongView(page.want)
        Page.Licences -> LicencesView()
        Page.About -> AboutView()
    }
}

@Composable fun pads() = PaddingValues(top = LocalHead.current + 12.dp, bottom = LocalFoot.current + 28.dp)

/** The name of the page; pages opened from others get a way back. */
@Composable
fun PageTop(title: String, back: Boolean = true, sub: String? = null, end: (@Composable RowScope.() -> Unit)? = null) {
    val app = LocalApp.current
    Row(Modifier.fillMaxWidth().padding(horizontal = side(), vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back && LocalForm.current != Form.Tv) {
            RoundB(Icons.AutoMirrored.Rounded.ArrowBack, "Back", 44.dp, 23.dp, fill = paint.high.part(0.8f)) { app.nav.back() }
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            T(title, Type.title, Modifier.semantics { heading() })
            if (sub != null) T(sub, Type.small, color = paint.soft)
        }
        end?.invoke(this)
    }
}

@Composable
fun BigPlay(list: List<Track>, from: String, modifier: Modifier = Modifier, radio: Boolean = false) {
    val app = LocalApp.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Pill("Play", Icons.Rounded.PlayArrow, true, true) { app.player.play(list, 0, from) }
        Pill("Shuffle", Icons.Rounded.Shuffle, big = true) { app.player.play(list, 0, from, shuffle = true) }
    }
}

/** Starts reading the next part shortly before the end of the list is reached. */
@Composable
fun NearEnd(st: LazyListState, key: Any?, more: () -> Unit) {
    val near by remember(st) { derivedStateOf { val i = st.layoutInfo; i.totalItemsCount > 0 && (i.visibleItemsInfo.lastOrNull()?.index ?: 0) >= i.totalItemsCount - 5 } }
    LaunchedEffect(near, key) { if (near) more() }
}

/** What a longer press on a list of songs offers. */
fun listMenu(app: Bbm, name: String, l: List<Track>, own: Playlist? = null, menu: (Menu?) -> Unit = {}) = Menu.Quick(
    name,
    if (l.size == 1) "1 song" else "${l.size} songs",
    l.firstOrNull()?.art,
    listOfNotNull(
        if (l.isEmpty()) null else QuickAct(Icons.Rounded.PlayArrow, "Play") { app.player.play(l, 0, name) },
        if (l.size < 2) null else QuickAct(Icons.Rounded.Shuffle, "Shuffle") { app.player.play(l, 0, name, shuffle = true) },
        if (l.isEmpty()) null else QuickAct(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play next") { app.player.playNext(l); app.say("Plays next") },
        if (l.isEmpty()) null else QuickAct(Icons.AutoMirrored.Rounded.QueueMusic, "Add to Queued songs") { app.player.add(l); app.say("Added to Queued songs") },
        if (l.isEmpty() || l.all { it.id in app.library.data.value.downloads || it.live || it.source == Source.File }) null else QuickAct(Icons.Rounded.Download, "Download all") { app.downloads.add(l) },
        if (own == null || l.isEmpty()) null else QuickAct(Icons.Rounded.IosShare, "Export playlist", stays = true) { menu(exportMenu(app, name, l)) },
        own?.let { o -> QuickAct(Icons.Rounded.Edit, "Edit details", stays = true) { menu(EditPlaylistSheet(o.id)) } },
        own?.let { o -> QuickAct(Icons.Rounded.DeleteOutline, "Delete playlist", stays = true) { menu(askDelete(app, name, o.id)) } }
    )
)

@Composable
fun ListingPage(title: String, more: More) {
    val l = load("list:${more.browse}:${more.params}") { YtMusic.page(more) }
    when (val s = l.state.value) {
        is Load.Done -> {
            val one = s.v.shelves.singleOrNull()
            if (one != null && one.entries.size > 8 && one.entries.all { it is Tile }) CardGrid(title, one.entries.map { (it as Tile).card })
            else Rows(contentPadding = pads(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                item("top") { PageTop(title) }
                items(s.v.shelves.size, key = { i -> "ls-$i-${s.v.shelves[i].title}" }) { ShelfView(s.v.shelves[it]) }
                if (s.v.shelves.isEmpty()) item("empty") { Sorry("Nothing here right now", Icons.Rounded.MusicOff, null) }
            }
        }
        else -> Column(Modifier.padding(pads())) {
            PageTop(title)
            if (s is Load.Failed) Sorry(s.why) { l.again() } else Ghosts()
        }
    }
}

@Composable
fun CardGrid(title: String, cards: List<Card>, head: (@Composable () -> Unit)? = null) = BoxWithConstraints {
    val sd = side()
    val gap = 16.dp
    val n = ((maxWidth - sd * 2 + gap) / (tile() + gap)).toInt().coerceAtLeast(2)
    val w = (maxWidth - sd * 2 - gap * (n - 1)) / n
    Rows(contentPadding = pads(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item("top") { PageTop(title); head?.invoke() }
        items((cards.size + n - 1) / n) { r ->
            Row(Modifier.padding(horizontal = sd), horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (i in r * n until minOf((r + 1) * n, cards.size)) TileView(cards[i], w)
            }
        }
    }
}

@Composable
fun EntryRow(e: Entry, all: List<Entry>, from: String = "Search", radio: Boolean = true, songs: List<Track> = all.filterIsInstance<Song>().map { it.track }) {
    val app = LocalApp.current
    when (e) {
        is Song -> SongRow(e.track) { if (radio) app.player.playRadio(e.track, from) else app.player.play(songs, songs.indexOf(e.track).coerceAtLeast(0), from) }
        is Tile -> CardRow(e.card)
    }
}

@Composable
fun CardRow(c: Card, end: (@Composable () -> Unit)? = null) {
    val app = LocalApp.current
    val menu = LocalMenu.current
    val sh: Shape = if (c.kind == Kind.Artist) CircleShape else RoundedCornerShape(11.dp)
    Row(Modifier.fillMaxWidth().padding(horizontal = side() - 8.dp).tap(RoundedCornerShape(16.dp), sink = 0.985f, hold = { menu(Menu.ForCard(c)) }) { app.open(c) }.padding(start = 8.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        if (c.kind == Kind.Artist) Face(c, Modifier.size(56.dp), 200) else Art(c.art, Modifier.size(56.dp), sh, 200, icon(c.kind))
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) { T(c.title, Type.item); T(c.subtitle.ifEmpty { c.kind.name }, Type.small, color = paint.soft) }
        end?.invoke() ?: Ic(Icons.AutoMirrored.Rounded.KeyboardArrowRight, 22.dp, paint.faint, Modifier.padding(end = 10.dp))
    }
}

@Composable
fun TopHit(e: Entry, onClick: () -> Unit) {
    val sh = RoundedCornerShape(26.dp)
    val p = paint
    val c = (e as? Tile)?.card
    val t = (e as? Song)?.track
    Row(Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(horizontal = side(), vertical = 6.dp).tap(sh, sink = 0.985f, onClick = onClick).clip(sh).background(p.panel.part(if (p.dark) 0.72f else 0.92f)).border(1.dp, p.line, sh).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        if (c?.kind == Kind.Artist) Face(c, Modifier.size(96.dp), 400) else Art(c?.art ?: t?.art, Modifier.size(96.dp), RoundedCornerShape(18.dp), 400)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            T("TOP RESULT", Type.tag, color = p.accent)
            T(c?.title ?: t!!.title, Type.title.copy(fontSize = 25.sp, lineHeight = 29.sp), lines = 2)
            T(c?.subtitle?.ifEmpty { c.kind.name } ?: t!!.artist, Type.small, color = p.soft)
        }
        if (t != null) Box(Modifier.size(50.dp).clip(CircleShape).background(p.text), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.PlayArrow, 30.dp, p.ground) }
    }
}

// ---- sending playlists
internal fun exportMenu(app: Bbm, name: String, songs: List<Track>): Menu.Quick {
    fun save(ext: String) {
        app.scope.launch {
            val content = withContext(Dispatchers.Default) {
                val doc = PlaylistFiles.document(name, songs)
                when (ext) {
                    "json" -> PlaylistFiles.encode(doc)
                    "csv" -> PlaylistFiles.csv(doc.songs)
                    else -> songs.joinToString("\n") { it.artist + " - " + it.title }
                }
            }
            val safe = name.filter { it.isLetterOrDigit() || it in " -_" }.take(70).trim()
            app.platform.saveText("OwnMusic " + safe + "." + ext, content) { app.say(if (it) "Playlist saved" else "Not saved") }
        }
    }
    return Menu.Quick("Export playlist", "Song details only", acts = listOf(
        QuickAct(Icons.Rounded.FileDownload, "OwnMusic playlist", "JSON with YouTube Music IDs") { save("json") },
        QuickAct(Icons.Rounded.IosShare, "CSV", "For spreadsheets and transfer tools") { save("csv") },
        QuickAct(Icons.AutoMirrored.Rounded.QueueMusic, "Text", "One artist and song per line") { save("txt") }
    ))
}

// ---- shared settings constants
internal val Regions = listOf("IN" to "India", "US" to "United States", "GB" to "United Kingdom", "CA" to "Canada", "AU" to "Australia", "AE" to "United Arab Emirates", "PK" to "Pakistan", "BD" to "Bangladesh", "NP" to "Nepal", "DE" to "Germany", "FR" to "France", "ES" to "Spain", "IT" to "Italy", "NL" to "Netherlands", "SE" to "Sweden", "BR" to "Brazil", "MX" to "Mexico", "JP" to "Japan", "KR" to "South Korea", "ID" to "Indonesia", "TR" to "Turkey", "ZA" to "South Africa", "NG" to "Nigeria", "EG" to "Egypt", "SA" to "Saudi Arabia", "SG" to "Singapore", "PH" to "Philippines", "PL" to "Poland", "PT" to "Portugal")
internal val Looks = listOf("System", "Dark", "Black", "Light", "Cream", "Mist")
internal fun round20(v: Float) = (v * 20).roundToInt() / 20f

@Composable
fun LicencesView() {
    val app = LocalApp.current
    val t = remember { app.platform.licences().split("\n\n") }
    Rows(contentPadding = pads()) {
        item("top") { PageTop("Open-source licences") }
        items(t.size) { Box(Modifier.focusable()) { T(t[it], Type.small, Modifier.padding(horizontal = side(), vertical = 6.dp), paint.soft, 1000) } }
    }
}
