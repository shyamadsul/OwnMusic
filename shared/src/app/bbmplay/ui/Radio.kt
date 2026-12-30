package app.bbmplay.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import app.bbmplay.*
import app.bbmplay.data.*
import kotlinx.coroutines.delay

private val Genres = listOf("bollywood", "pop", "rock", "jazz", "classical", "electronic", "chillout", "lofi", "hiphop", "news", "metal", "ambient", "country", "blues", "reggae", "oldies")
private val radioLanguages = listOf("Any language", "Hindi", "English", "Punjabi", "Urdu", "Bengali", "Tamil", "Telugu", "Marathi", "Gujarati", "Kannada", "Malayalam", "Nepali", "Arabic", "French", "Spanish", "German", "Italian", "Portuguese", "Russian", "Japanese", "Korean", "Chinese", "Turkish", "Dutch", "Indonesian")
private val radioSorts = listOf("Clicks", "Trend", "Votes", "Name")
private val radioCountries by lazy {
    listOf("" to "All countries") + java.util.Locale.getISOCountries().map {
        it to java.util.Locale("", it).getDisplayCountry(java.util.Locale.ENGLISH)
    }.sortedBy { it.second }
}

@Composable
fun RadioView() {
    val app = LocalApp.current
    val d by app.library.data.collectAsState()
    val menu = LocalMenu.current
    val c = d.settings.region ?: app.platform.country
    val tabs = listOf("Mine", "Near you", "Lossless", "World")
    var pick by rememberSaveable { mutableIntStateOf(if (d.stations.isNotEmpty()) 0 else 1) }
    var filters by rememberSaveable { mutableStateOf(false) }
    val tuned by app.player.queue.collectAsState()
    var tag by rememberSaveable { mutableIntStateOf(0) }
    var language by rememberSaveable { mutableIntStateOf(0) }
    var country by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var descending by rememberSaveable { mutableStateOf(true) }
    var q by rememberSaveable { mutableStateOf("") }
    var ask by remember { mutableStateOf(q.trim()) }
    LaunchedEffect(q) { delay(350); ask = q.trim() }
    val tags = remember { listOf("All tags") + Genres.map { it.replaceFirstChar(Char::uppercase) } }
    val countries = remember { radioCountries.map { it.second } }
    val code = if (pick == 1) c else radioCountries[country].first
    val query = Radio.filterQuery(ask, Genres.getOrNull(tag - 1).orEmpty(),
        if (language == 0) "" else radioLanguages[language], code, pick == 2, sort, descending)
    val l = load("radio:$pick:$query", 30) { if (pick == 0) emptyList() else Radio.filtered(query) }
    Rows(contentPadding = pads()) {
        item("head") {
            PageTop("Radio", sub = if (pick == 0) "Saved stations" else "Live stations") {
                if (pick != 0) RoundB(Icons.Rounded.Tune, "Station filters", 46.dp, 23.dp, fill = paint.high) { filters = !filters }
            }
            tuned.current?.takeIf { it.live }?.let { station ->
                Row(Modifier.fillMaxWidth().padding(horizontal = side(), vertical = 8.dp)
                    .raisedCard(RoundedCornerShape(26.dp)).tap(label = "Open station") { app.nav.show() }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Art(station.art, Modifier.size(64.dp), RoundedCornerShape(18.dp), 180, Icons.Rounded.Radio)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        T("ON AIR", Type.tag, color = paint.soft)
                        T(station.title, Type.head)
                        T(station.quality.orEmpty(), Type.small, color = paint.soft)
                    }
                    PlayPause(48.dp)
                }
            }
            Field(q, "Station name", Modifier.fillMaxWidth().padding(horizontal = side(), vertical = 6.dp)) { q = it }
            Spacer(Modifier.height(6.dp))
            Segments(tabs, pick, Modifier.padding(horizontal = side()).widthIn(max = 580.dp).fillMaxWidth(), 48.dp) {
                pick = it
                if (it == 0) { q = ""; ask = "" }
                if (it == 1 || it == 3) country = 0
            }
            if (pick != 0 && filters) {
                Spacer(Modifier.height(8.dp))
                Chips(listOf(tags[tag], radioLanguages[language], if (pick == 1) "Near you · $code" else countries[country],
                    "Sort · " + radioSorts[sort], if (descending) "↓ Descending" else "↑ Ascending", "Reset"), -1) {
                    when (it) {
                        0 -> menu(Menu.Pick("Station tag", tags, tag) { tag = it })
                        1 -> menu(Menu.Pick("Station language", radioLanguages, language) { language = it })
                        2 -> menu(Menu.Pick("Country", countries, if (pick == 1) radioCountries.indexOfFirst { it.first == code } else country) {
                            country = it
                            if (pick == 1) pick = 3
                        })
                        3 -> menu(Menu.Pick("Sort stations by", radioSorts, sort) { sort = it; descending = it != 3 })
                        4 -> descending = !descending
                        else -> { tag = 0; language = 0; country = 0; sort = 0; descending = true; pick = 3; q = ""; ask = "" }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        if (pick == 0) {
            val s = d.stations.filter { it.title.contains(q.trim(), true) || it.artist.contains(q.trim(), true) }
            items(s.size, key = { i -> "mine-${s[i].id}" }) { i -> SongRow(s[i], sub = s[i].quality) { app.player.play(listOf(s[i]), 0, "Radio") } }
            if (s.isEmpty()) item("empty") { Sorry("Stations you keep appear here. Hold a station to keep it", Icons.Rounded.Radio, null) }
        } else when (val s = l.state.value) {
            Load.Busy -> item("busy") { Busy() }
            is Load.Failed -> item("failed") { Sorry(s.why) { l.again() } }
            is Load.Done -> {
                items(s.v.size, key = { i -> "st-$i-${s.v[i].id}" }) { i ->
                    val t = s.v[i]
                    SongRow(
                        t,
                        sub = listOfNotNull(t.quality?.takeIf { !t.lossless }, t.artist.ifEmpty { null }).joinToString(" • "),
                        trailing = if (LocalForm.current == Form.Tv) null else ({
                            val on = d.stations.any { it.id == t.id }
                            RoundB(if (on) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (on) "Remove from your stations" else "Keep this station", 42.dp, 21.dp, if (on) Color(0xFFFF4D6D) else paint.soft) { app.library.station(t) }
                        })
                    ) { app.player.play(listOf(t), 0, "Radio") }
                }
                if (s.v.isEmpty()) item("empty") { Sorry("No stations found", Icons.Rounded.Radio, null) }
            }
        }
    }
}

@Composable
fun ConcertsView() {
    var part by rememberSaveable { mutableIntStateOf(0) }
    if (part > 0) { FreeMusicView(part) { part = it }; return }
    var q by rememberSaveable { mutableStateOf("") }
    var ask by remember { mutableStateOf(q) }
    LaunchedEffect(q) { delay(500); ask = q.trim() }
    if (ask.length > 2) {
        val l = load("concerts:$ask") { Concerts.search(ask) }
        val s = l.state.value
        if (s is Load.Done && s.v.isNotEmpty()) {
            CardGrid("Lossless concerts", s.v.map { (it as Tile).card }) { ConcertField(q) { q = it } }
            return
        }
        Column(Modifier.padding(pads())) {
            PageTop("Free FLAC music")
            ConcertField(q) { q = it }
            when (s) {
                is Load.Failed -> Sorry(s.why) { l.again() }
                is Load.Done -> Sorry("No concerts found. Bands decide themselves whether their shows may be shared", Icons.Rounded.Stadium, null)
                else -> Busy()
            }
        }
        return
    }
    val all = Concerts.Pick.entries.map { p -> load("concerts:${p.name}") { Concerts.shelf(p) } }
    Rows(contentPadding = pads(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
        item("head") {
            PageTop("Free FLAC music")
            T("Whole shows in FLAC, many in 24-bit, shared with the bands' blessing. Every detail of the recording arrives.", Type.body, Modifier.padding(horizontal = side(), vertical = 4.dp).widthIn(max = 700.dp), paint.soft, 4)
            FreeParts(part) { part = it }
            ConcertField(q) { q = it }
        }
        items(all.size, key = { i -> Concerts.Pick.entries[i].name }) { i ->
            when (val s = all[i].state.value) {
                is Load.Done -> ShelfView(s.v)
                is Load.Failed -> if (i == 0) Sorry(s.why) { all.forEach { it.again() } }
                else -> Ghosts(1) // Holds its place, so that a late shelf pushes nothing out from under the remote or the finger.
            }
        }
    }
}

@Composable
private fun ConcertField(q: String, f: (String) -> Unit) = Field(q, "Band, place or year", Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(horizontal = side(), vertical = 8.dp), onChange = f)
