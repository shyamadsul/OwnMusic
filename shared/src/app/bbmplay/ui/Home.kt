package app.bbmplay.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.pulltorefresh.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import app.bbmplay.*
import app.bbmplay.data.*
import app.bbmplay.data.Card
import kotlinx.coroutines.*
import java.time.*

@Composable
fun HomePage() {
    val app = LocalApp.current
    val data by app.library.data.collectAsState()
    val country = data.settings.region ?: app.platform.country
    val language = data.settings.language ?: app.platform.language
    LaunchedEffect(country, language) { YtMusic.region = country; YtMusic.language = language }
    key(country, language) { HomeFeed("$country:$language") }
}

@Composable
private fun HomeFeed(regionKey: String) {
    val menu = LocalMenu.current
    val app = LocalApp.current
    val d by app.library.data.collectAsState()
    val hist by app.library.history.collectAsState()
    val form = LocalForm.current
    val st = rememberLazyListState()
    val sc = rememberCoroutineScope()
    var refresh by rememberSaveable(regionKey) { mutableLongStateOf(0L) }
    val market = if (refresh == 0L) regionKey else regionKey + ":" + refresh
    fun reloadHome() { refresh = System.nanoTime() }
    var seenRise by rememberSaveable { mutableIntStateOf(app.nav.rise) }
    LaunchedEffect(app.nav.rise) { if (seenRise != app.nav.rise) { seenRise = app.nav.rise; st.scrollToItem(0); reloadHome() } }

    var mood by remember(app.nav.rise) { mutableStateOf<Mood?>(null) }
    val selected = mood
    val podcasts = selected?.title?.startsWith("Podcast", ignoreCase = true) == true
    val home = load("home:$market:${selected?.params}") { YtMusic.home(selected?.params) }
    // Keyed on regionKey (not market) so pull-to-refresh keeps existing mood chips visible without flickering.
    val chips = remember(regionKey) { mutableStateListOf<Mood>() }
    val later = remember(home.state, home.state.value) { mutableStateListOf<Shelf>() }
    var next by remember(home.state, home.state.value) { mutableStateOf((home.state.value as? Load.Done)?.v?.next) }
    var busy by remember(home.state) { mutableStateOf(false) }
    (home.state.value as? Load.Done)?.v?.chips?.let { c ->
        LaunchedEffect(c, selected == null) {
            if (selected == null && c.isNotEmpty() && c != chips.toList()) { chips.clear(); chips += c }
            else if (chips.isEmpty() && c.isNotEmpty()) chips += c
        }
    }

    val lately = look(45, hist.size)
    val repeat = remember(lately) {
        lately.songs.filter { it.plays > 1 && it.id?.length == 11 }.take(12).map { x -> Track(x.id!!, x.name, listOf(Ref(x.sub)), art = x.art) }
    }
    val seed = remember(hist.size / 5, hist.isEmpty()) {
        hist.takeLast(40).filter { it.i.length == 11 }.groupBy { it.a }.maxByOrNull { it.value.size }?.value?.last()
    }
    // A page of songs one has not heard yet, near to all that one loves; made anew each morning, afternoon and evening.
    val rk = "$market ${hist.size / 12} ${d.liked.size / 6} ${LocalDate.now()} ${LocalTime.now().hour / 6} ${d.settings.learns}"
    val roots by produceState(rooted[rk] ?: emptyList(), rk) {
        value = rooted[rk] ?: (if (d.settings.learns && hist.size + d.liked.size >= 6) withContext(Dispatchers.Default) { app.library.taste().seeds(3) } else emptyList()).also { rooted[rk] = it }
    }
    val country = regionKey.substringBefore(':')
    val local = Regions.firstOrNull { it.first == country }?.second ?: country
    val charts = if (selected == null) load("charts:$market") { YtMusic.charts() } else null
    val releases = if (selected == null) load("releases:$market", 60) { YtMusic.newReleases() } else null
    val shelves = (home.state.value as? Load.Done)?.v?.shelves.orEmpty()
    val regional = (charts?.state?.value as? Load.Done)?.v?.shelves.orEmpty()
    val releaseShelves = (releases?.state?.value as? Load.Done)?.v?.shelves.orEmpty()
    val chart = regional.firstOrNull { shelf -> shelf.title.contains("trend", true) && shelf.entries.any { it is Song } }
        ?: regional.firstOrNull { shelf -> shelf.entries.any { it is Song } }
        ?: regional.firstOrNull { it.entries.isNotEmpty() }
    val spotlights = remember(local, selected, d.liked, repeat, d.recent, regional, releaseShelves, shelves, d.saved) {
        if (selected != null) emptyList()
        else homeSpotlights(local, d.liked, repeat, d.recent, regional, releaseShelves, shelves, d.saved)
    }
    val favourites = d.settings.favouriteArtists
    val artistOptions = remember(shelves, lately) {
        lately.artists.map { Card(Kind.Artist, it.id.orEmpty(), it.name, art = it.art) } +
            shelves.flatMap { it.entries }.filterIsInstance<Tile>().map { it.card }.filter { it.kind == Kind.Artist }
    }
    val openPicker: () -> Unit = {
        menu(WelcomeArtistsSheet(favourites, artistOptions, regionKey) { chosen ->
            app.library.settings { it.copy(welcomed = true, favouriteArtists = chosen) }
        })
    }
    val playingNow = app.player.queue.collectAsState().value.current != null
    val rail = LocalLibraryRail.current
    val tv = form == Form.Tv
    val stage = (rail || tv) && d.settings.welcomed && selected == null
    // One large picture opens the page: the first album of the feed, or one of the user's own.
    val featured = remember(stage, home.state.value, d.saved) {
        if (!stage) emptyList() else {
            (shelves.asSequence().flatMap { it.entries.asSequence() }
                .filterIsInstance<Tile>().map { it.card } + d.saved.asSequence())
                .filter { it.kind == Kind.Album && !it.art.isNullOrBlank() }
                .distinctBy { it.title to it.subtitle }.take(12).map { Tile(it) }.toList()
        }
    }
    val refreshing = refresh != 0L && home.state.value is Load.Busy
    val pull = rememberPullToRefreshState()
    val phone = phoneLook()
    val homeList = (home.state.value as? Load.Done)?.v?.shelves.orEmpty() + later
    PullToRefreshBox(
        isRefreshing = refreshing, onRefresh = { if (!refreshing) reloadHome() },
        modifier = Modifier.fillMaxSize(), state = pull,
        // Without a finger to pull it, the ring only shows while something is loading.
        indicator = { if (form == Form.Phone || refreshing) PullToRefreshDefaults.Indicator(pull, refreshing, Modifier.align(Alignment.TopCenter)) }
    ) {
        if (phone) Rows(Modifier.fillMaxSize(), st, pads(), verticalArrangement = Arrangement.spacedBy(26.dp)) {
            item("greeting") { PhoneGreeting { HomeUpdates() } }
            if (!d.settings.welcomed) item("welcome-strip") { WelcomeStrip(openPicker) { app.library.settings { it.copy(welcomed = true) } } }
            if (chips.isNotEmpty()) item("moods") { Chips(chips.map { it.title }, chips.indexOf(mood)) { i -> mood = if (mood == chips[i]) null else chips[i] } }
            if (mood == null && spotlights.isNotEmpty()) {
                item("hero") { PhoneSpotlightHero(spotlights) }
            }
            item("quick-access") { PhoneQuick(d) }
            item("current-track") { ContinueCard() }
            if (mood == null) {
                if (d.recentContexts.isNotEmpty()) item("recent-contexts") { RecentContextsShelf(d.recentContexts, compact = true) }
                if (d.recent.isNotEmpty()) item("recent-artwork") { PhoneRecents(d.recent) }
                val known = (favourites + lately.artists.map { Card(Kind.Artist, it.id.orEmpty(), it.name, art = it.art) }).distinctBy { it.title.lowercase() }.take(16)
                item("artists") { PhoneArtists(known, favourites.isEmpty(), openPicker) { a -> ArtistCircle(a, false, 88.dp) { app.open(a) } } }
                if (favourites.isNotEmpty()) item("artist-mix") { PersonalMix(favourites, market) { PhoneShelf(it) } }
                if (chart != null) item("country:$market") { PhoneShelf(chart.copy(title = chart.title + " · " + local)) }
                if (repeat.size >= 6) item("repeat") { PhoneShelf(Shelf("On repeat", repeat.map { Song(it) })) }
                if (roots.isNotEmpty()) item("new-for-you") { NewForYou(roots, market) { PhoneShelf(it) } }
                if (seed != null) item("because") { BecauseYouPlayed(seed.i, seed.a, market, d.hidden) { PhoneShelf(it) } }
            }
            if (podcasts) item("podcasts") {
                val world = load("podcast-world:$market", 180) { YtMusic.worldPodcasts(selected?.params) }
                when (val result = world.state.value) {
                    Load.Busy -> Busy()
                    is Load.Failed -> Sorry("Couldn’t load international podcasts") { world.again() }
                    is Load.Done -> Column(verticalArrangement = Arrangement.spacedBy(26.dp)) { result.v.forEach { PhoneShelf(it) } }
                }
            }
            when (val s = home.state.value) {
                Load.Busy -> item("ghosts") { Ghosts() }
                is Load.Failed -> item("failed") { Sorry(s.why) { home.again() } }
                is Load.Done -> {
                    items(homeList.size, key = { i -> "shelf-$i-${homeList[i].title}" }) { PhoneShelf(homeList[it]) }
                    if (next != null) item("more") { Busy() }
                }
            }
        } else Rows(Modifier.fillMaxSize(), st, pads(), verticalArrangement = Arrangement.spacedBy(if (LocalLow.current) 14.dp else if (rail) 28.dp else 20.dp)) {
            item("greeting") {
                val day = daytime()
                val tall = form != Form.Tv && !LocalWide.current && !LocalLow.current
                val hello = @Composable { m: Modifier ->
                    Row(m, verticalAlignment = Alignment.CenterVertically) {
                        AnimatedContent(day, Modifier.weight(1f, false), transitionSpec = { (fadeIn(tween(400)) + slideInVertically { it / 3 }) togetherWith fadeOut(tween(200)) }, label = "day") {
                            T(it.words, if (LocalLow.current) Type.title.copy(fontSize = 24.sp) else Type.title)
                        }
                        Spacer(Modifier.width(12.dp)); Smiley(if (LocalLow.current) 48.dp else 62.dp, day = day)
                    }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = side())) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (tall) { Crest(tall = 48.dp); Spacer(Modifier.weight(1f)) } else hello(Modifier.weight(1f))
                        if (!tv && !rail && LocalWide.current && !LocalLow.current) Crest(tall = 46.dp)
                        HomeUpdates()
                        if (form == Form.Phone) { RoundB(Icons.Rounded.Insights, "My music in numbers", 44.dp, 23.dp) { app.nav.go(Page.Rotation) }; GearB() }
                    }
                    if (tall) hello(Modifier.padding(top = 14.dp))
                }
            }
            if (!d.settings.welcomed) item("welcome-strip") { WelcomeStrip(openPicker) { app.library.settings { it.copy(welcomed = true) } } }
            // The song that plays is in the bar at the foot of a large screen, and is not shown a second time.
            if (!((rail || tv) && playingNow)) item("current-track") { ContinueCard() }
            if (stage && spotlights.isNotEmpty()) {
                item("album-stage") { AlbumStage(spotlights.first()) }
                if (featured.size > 1) item("album-rail") {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        ShelfView(Shelf("Featured albums", featured.drop(1)), poster = true, tile = if (tv) tile() else ((maxWidth - side() * 2 - 60.dp) / 5).coerceIn(160.dp, 232.dp))
                    }
                }
            } else if (featured.isNotEmpty()) {
                item("album-stage") { val c = featured.first().card; AlbumStage(HomeSpotlight("featured:${c.id}", "Featured album", c.title, c.subtitle, c.art, card = c)) }
                if (featured.size > 1) item("album-rail") {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        ShelfView(Shelf("Featured albums", featured.drop(1)), poster = true, tile = if (tv) tile() else ((maxWidth - side() * 2 - 60.dp) / 5).coerceIn(160.dp, 232.dp))
                    }
                }
            }
            // In a window these stand in the sidebar.
            if (!rail) item("quick-access") { QuickGrid(d) }
            if (selected == null) {
                item("preferences") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = side()), verticalAlignment = Alignment.CenterVertically) {
                        T(if (favourites.isEmpty()) "Make it yours" else "Your artists", Type.head.copy(fontSize = 22.sp, lineHeight = 28.sp), Modifier.weight(1f).padding(start = 4.dp))
                        Pill(if (favourites.isEmpty()) "Pick artists" else "Edit", onClick = openPicker)
                    }
                }
                if (favourites.isNotEmpty()) {
                    item("chosen-artists") {
                        val lead = remember { FocusRequester() }
                        LazyRow((if (tv) Modifier.focusRestorer(lead) else Modifier).fadeEdges(14.dp), contentPadding = PaddingValues(horizontal = side()), horizontalArrangement = Arrangement.spacedBy(if (rail || tv) 22.dp else 14.dp)) {
                            items(favourites.size, key = { i -> favourites[i].id.ifBlank { favourites[i].title } }) { i ->
                                val artist = favourites[i]
                                Box(if (i == 0) Modifier.focusRequester(lead) else Modifier) { ArtistCircle(artist, false, if (rail || tv) 104.dp else 72.dp) { app.open(artist) } }
                            }
                        }
                    }
                    item("artist-mix") { PersonalMix(favourites, market) }
                }
            }
            if (mood == null) {
                if (d.recentContexts.isNotEmpty()) item("recent-contexts") { RecentContextsShelf(d.recentContexts, compact = false) }
                val artists = lately.artists.filterNot { a -> favourites.any { it.title.equals(a.name, true) } }.take(12)
                if (artists.isNotEmpty()) item("top-artists") {
                    ShelfView(Shelf("Top artists", artists.map { Tile(Card(Kind.Artist, it.id.orEmpty(), it.name, art = it.art)) }),
                        tile = if (form == Form.Phone) 92.dp else 120.dp)
                }
                val album = shelves.asSequence().flatMap { it.entries.asSequence() }.filterIsInstance<Tile>().map { it.card }.firstOrNull { it.kind == Kind.Album && it.art != null }
                if (album != null && featured.isEmpty() && !(stage && spotlights.isNotEmpty())) item("featured-album") {
                    val shape = RoundedCornerShape(26.dp)
                    Column {
                        Heading("Featured album")
                        Box(Modifier.padding(horizontal = side()).fillMaxWidth().height(if (form == Form.Phone) 166.dp else 210.dp)
                            .raisedCard(shape).tap(shape, label = "Open " + album.title) { app.open(album) }) {
                            Art(album.art, Modifier.fillMaxSize(), shape, 960)
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.84f)))))
                            Row(Modifier.align(Alignment.BottomStart).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    T(album.title, Type.head, color = Color.White, lines = 2)
                                    if (album.subtitle.isNotBlank()) T(album.subtitle, Type.small, color = Color.White.copy(.86f))
                                }
                                Ic(Icons.AutoMirrored.Rounded.KeyboardArrowRight, 30.dp, Color.White)
                            }
                        }
                    }
                }
                if (d.recent.isNotEmpty()) item("recent-artwork") { RecentCovers(d.recent) }
            }
            if (chips.isNotEmpty()) item("moods") { Chips(chips.map { it.title }, chips.indexOf(mood)) { i -> mood = if (mood == chips[i]) null else chips[i] } }
            if (mood == null) {
                if (chart != null) item("country:$market") { ShelfView(chart.copy(title = chart.title + " · " + local, strap = null)) }
                if (repeat.size >= 6) item("repeat") { ShelfView(Shelf("On repeat", repeat.map { Song(it) }, strap = "YOUR LAST WEEKS")) }
                if (roots.isNotEmpty()) item("new-for-you") { NewForYou(roots, market) { ShelfView(it) } }
                if (seed != null) item("because") { BecauseYouPlayed(seed.i, seed.a, market, d.hidden) { ShelfView(it) } }
            }
            if (podcasts) item("podcasts") {
                val world = load("podcast-world:$market", 180) { YtMusic.worldPodcasts(selected?.params) }
                when (val result = world.state.value) {
                    Load.Busy -> Busy()
                    is Load.Failed -> Sorry("Couldn’t load international podcasts") { world.again() }
                    is Load.Done -> Column(verticalArrangement = Arrangement.spacedBy(22.dp)) { result.v.forEach { ShelfView(it) } }
                }
            }
            when (val s = home.state.value) {
                Load.Busy -> item("ghosts") { Ghosts() }
                is Load.Failed -> item("failed") { Sorry(s.why) { home.again() } }
                is Load.Done -> {
                    items(homeList.size, key = { i -> "shelf-$i-${homeList[i].title}" }) { ShelfView(homeList[it]) }
                    if (next != null) item("more") { Busy() }
                }
            }
        }
    }
    key(home.state) {
        val pageScope = rememberCoroutineScope()
        NearEnd(st, next) {
            val n = next
            if (n != null && !busy) {
                busy = true
                pageScope.launch {
                    try {
                        val f = withContext(Dispatchers.Default) { YtMusic.feedMore(n) }
                        later += f.shelves
                        next = f.next.takeIf { f.shelves.isNotEmpty() }
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { next = null }
                    finally { busy = false }
                }
            }
        }
    }
}

/** Compact dismissible welcome banner so Quick access and recommendations sit above the fold on first launch. */
@Composable
private fun WelcomeStrip(pick: () -> Unit, skip: () -> Unit) {
    Row(
        Modifier.padding(horizontal = side()).fillMaxWidth().raisedCard(RoundedCornerShape(22.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            T("Welcome to OwnMusic", Type.item)
            T("Pick artists to tune your Home feed", Type.small, color = paint.soft, lines = 2)
        }
        Pill("Skip", onClick = skip)
        Spacer(Modifier.width(8.dp))
        Pill("Pick", filled = true, onClick = pick)
    }
}

/** Recently opened albums, playlists, and concerts for one-tap resumption. */
@Composable
private fun RecentContextsShelf(contexts: List<Card>, compact: Boolean) {
    val app = LocalApp.current
    val menu = LocalMenu.current
    val st = rememberLazyListState()
    val w = if (compact) 136.dp else tile() * 0.92f
    val shape = RoundedCornerShape(if (compact) 18.dp else 22.dp)
    Column {
        if (compact) PhoneHeading("Jump back in") else Heading("Jump back in")
        LazyRow(Modifier.fadeEdges(14.dp).grab(st, true), st, contentPadding = PaddingValues(horizontal = side()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(contexts.size, key = { i -> contexts[i].id }) { i ->
                val c = contexts[i]
                Column(Modifier.width(w).tap(shape, label = "Open ${c.title}", hold = { menu(Menu.ForCard(c)) }) { app.open(c) }) {
                    Art(c.art, Modifier.fillMaxWidth().aspectRatio(1f), shape, 400, icon(c.kind))
                    T(c.title, Type.item.copy(fontSize = if (compact) 14.5.sp else 14.sp), Modifier.padding(top = 8.dp), lines = 1)
                    T(c.subtitle.ifBlank { c.kind.name }, Type.small.copy(fontSize = 12.5.sp), color = paint.soft, lines = 1)
                }
            }
        }
    }
}

private class WelcomeArtistsSheet(
    val saved: List<Card>,
    val options: List<Card>,
    val region: String,
    val onDone: (List<Card>) -> Unit
) : OwnSheet {
    @Composable override fun ColumnScope.Body(close: () -> Unit) {
        val draft = remember(saved) { mutableStateOf(saved) }
        ArtistPicker(saved, options, region, draft, card = false) { chosen ->
            onDone(chosen)
            close()
        }
    }
}

@Composable
private fun NewForYou(roots: List<String>, market: String, show: @Composable (Shelf) -> Unit) {
    val app = LocalApp.current
    val found = load("foryou:$market:${roots.joinToString()}", 6 * 60) {
        val taste = app.library.taste()
        val lists = roots.map { runCatching { YtMusic.radio(it).tracks }.getOrDefault(emptyList()) }
        taste.order((0 until (lists.maxOfOrNull { it.size } ?: 0)).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }.filterNot(taste::known)).take(24)
    }.state.value
    if (found is Load.Done && found.v.size > 5) show(Shelf("New for you", found.v.map { Song(it) }, strap = "LEARNED FROM YOUR LISTENING"))
}

@Composable
private fun BecauseYouPlayed(id: String, artist: String, market: String, hidden: Set<String>, show: @Composable (Shelf) -> Unit) {
    val found = load("because:$market:$id", 24 * 60) { YtMusic.radio(id).tracks.filter { it.id != id && it.id !in hidden }.take(24) }.state.value
    if (found is Load.Done && found.v.size > 5) show(Shelf("Because you played $artist", found.v.map { Song(it) }, strap = "MADE HERE, FOR YOU"))
}

/** The queue is restored before playback starts. Never start audio just by opening Home. */
@Composable
private fun RecentCovers(recent: List<Track>) {
    val app = LocalApp.current
    val menu = LocalMenu.current
    val picks = remember(recent) { recent.asSequence().distinctBy { it.id }.take(16).toList() }
    val state = rememberLazyListState()
    val snap = rememberSnapFlingBehavior(state)
    val p = paint
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = side()), verticalAlignment = Alignment.CenterVertically) {
            T("Recently played", Type.head, Modifier.weight(1f))
            T((state.firstVisibleItemIndex + 1).coerceAtMost(picks.size).toString() + " / " + picks.size, Type.tag, color = p.soft)
        }
        Spacer(Modifier.height(12.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val w = ((maxWidth - side() * 2 - 14.dp) / 2).coerceIn(116.dp, 188.dp)
            LazyRow(Modifier.fadeEdges(14.dp).grab(state, true, fling = snap), state = state, flingBehavior = snap, contentPadding = PaddingValues(horizontal = side(), vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(picks.size, key = { picks[it].id }) { i ->
                    val track = picks[i]
                    val sh = RoundedCornerShape(20.dp)
                    Column(Modifier.width(w).raisedCard(sh).padding(8.dp).tap(sh, label = track.title, hold = { menu(Menu.ForSong(track)) }) {
                        app.player.play(picks, i, "Play it again")
                    }) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                            Art(track.art, Modifier.fillMaxSize(), sh, 448)
                            Box(Modifier.size(44.dp).background(Color.Black.copy(.42f), CircleShape)
                                .border(1.dp, Color.White.copy(.38f), CircleShape), contentAlignment = Alignment.Center) {
                                Ic(Icons.Rounded.PlayArrow, 26.dp, Color.White)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                T(track.title, Type.item)
                                T(track.artist, Type.small, color = p.soft)
                            }
                            RoundB(Icons.Rounded.MoreHoriz, "More", 44.dp, 21.dp) { menu(Menu.ForSong(track)) }
                        }
                    }
                }
            }
        }
    }
}

/** Top Home spotlight across desktop/tablet/TV: trending song in the user's location, favourite song, or recent release. */
@Composable
private fun AlbumStage(spot: HomeSpotlight) {
    val app = LocalApp.current; val tv = LocalForm.current == Form.Tv; val menu = LocalMenu.current; val shape = RoundedCornerShape(26.dp)
    val dark = Color(0xFF0C0C10); var asked by remember(spot.key) { mutableStateOf(false) }
    val tones = rememberTones(spot.art) ?: Violet
    val base = calm(lerp(tones.glow, dark, .26f), .11f)
    val far = calm(lerp(tones.second, dark, .46f), .07f)
    val high = if (tv) 192.dp else 288.dp
    Box(Modifier.padding(horizontal = side()).fillMaxWidth().height(high).tap(shape, sink = 0.99f, label = "Open " + spot.title, hold = {
        spot.track?.let { menu(Menu.ForSong(it)) } ?: spot.card?.let { menu(Menu.ForCard(it)) }
    }) {
        if (spot.track != null) { playSpotlight(app, spot); app.nav.show() }
        else spot.card?.let { app.open(it) }
    }.clip(shape).drawBehind { drawRect(Brush.horizontalGradient(listOf(far, base), 0f, size.width - high.toPx() * 1.5f)) }) {
        Art(spot.art, Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(high * 1.5f), RectangleShape, 960)
        Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(high * 1.5f + 1.dp).background(Brush.horizontalGradient(0f to base, .10f to base.copy(.96f), .42f to base.copy(.52f), .80f to base.copy(.08f), 1f to Color.Transparent)))
        Row(Modifier.fillMaxSize().padding(horizontal = if (tv) 30.dp else 38.dp, vertical = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.fillMaxWidth(if (tv) .66f else .60f)) {
                T(spot.badge.ifBlank { "Featured" }, Type.small, color = Color.White.copy(.78f))
                T(spot.title, Type.hero.copy(fontSize = if (tv) 40.sp else 46.sp, lineHeight = if (tv) 44.sp else 50.sp, letterSpacing = (-1).sp), Modifier.padding(top = 4.dp), Color.White, 2)
                if (spot.subtitle.isNotBlank()) T(spot.subtitle, Type.item.copy(fontWeight = FontWeight.Medium), Modifier.padding(top = 6.dp), Color.White.copy(.84f))
                if (!tv) Row(Modifier.padding(top = 20.dp).height(44.dp).tap(CircleShape, label = "Play " + spot.title) {
                    if (spot.track != null) playSpotlight(app, spot)
                    else if (!asked && spot.card != null) {
                        asked = true
                        app.scope.launch {
                            try { app.player.play(openCard(app, spot.card).tracks, 0, spot.title) }
                            catch (e: CancellationException) { throw e }
                            catch (_: Exception) { app.say("That didn't load") }
                            finally { asked = false }
                        }
                    }
                }.semantics { contentDescription = "Play " + spot.title }.clip(CircleShape).background(Color.White).padding(start = 16.dp, end = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (asked) LoadMark(20.dp, dark) else Ic(Icons.Rounded.PlayArrow, 20.dp, dark)
                    T("Play", Type.item.copy(fontSize = 15.sp), Modifier.padding(start = 9.dp), dark)
                }
            }
        }
    }
}

@Composable
private fun HomeUpdates() {
    val app = LocalApp.current
    val u = app.updates
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        if (checking) LoadMark(22.dp, paint.text)
        else RoundB(Icons.Rounded.SystemUpdateAlt, "Check for updates", 44.dp, 22.dp) {
            if (u.found != null) u.shown = true
            else if (!checking) {
                checking = true
                scope.launch {
                    try {
                        u.look(false)
                        if (u.found == null) app.say(u.note ?: "No update available")
                    } finally { checking = false }
                }
            }
        }
        Dot(Modifier.align(Alignment.TopEnd).padding(3.dp))
    }
}

@Composable
private fun ContinueCard() {
    val options = LocalMenu.current
    val app = LocalApp.current
    val q by app.player.queue.collectAsState()
    val state by app.player.state.collectAsState()
    val library by app.library.data.collectAsState()
    val current = q.current
    val song = current ?: library.recent.firstOrNull() ?: return
    val playing = current != null && state.playing
    val shape = RoundedCornerShape(26.dp)
    val p = paint
    val large = LocalWide.current || LocalForm.current == Form.Tv
    val cover = RoundedCornerShape(if (large) 18.dp else 14.dp)
    val title = remember(song) { playerCredits(song).first }
    Column(Modifier.padding(horizontal = side()).fillMaxWidth()
        .raisedCard(shape)
        .padding(horizontal = if (large) 16.dp else 12.dp)
        .padding(top = 12.dp, bottom = if (current == null || song.live) 12.dp else 3.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val openSong = { if (current == null) app.continueListening(); app.nav.show(); Unit }
            val area = Modifier.weight(1f).padding(end = if (large) 16.dp else 0.dp)
            Row(if (current == null) area.tap(cover, label = "Open player, $title", onClick = openSong)
                else area.seekSurface(song, "Open player, $title", single = openSong), verticalAlignment = Alignment.CenterVertically) {
                Art(song.art, Modifier.size(if (large) 108.dp else 68.dp), cover, 320)
                Column(Modifier.weight(1f).padding(horizontal = if (large) 20.dp else 12.dp)) {
                    T(if (playing) "NOW PLAYING" else if (current == null) "CONTINUE LISTENING" else "PAUSED", Type.tag, color = p.soft)
                    T(title, if (large) Type.title else Type.head.copy(fontSize = 19.sp, lineHeight = 23.sp), lines = 2)
                    val subtitle = song.artist.ifBlank { song.album?.name.orEmpty() }
                    if (subtitle.isNotBlank()) T(subtitle, Type.small, Modifier.padding(top = 3.dp), p.soft)
                }
            }
            if (current != null && !song.live) {
                Heart(song, 44.dp)
                RoundB(Icons.Rounded.MoreHoriz, "Song options", 44.dp, 23.dp) { options(Menu.ForSong(song, playing = true)) }
            } else RoundB(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (playing) "Pause" else "Play", if (large) 58.dp else 48.dp,
                if (large) 30.dp else 25.dp, p.onFill, p.fill, Modifier.lifted()) {
                if (playing) app.player.pause() else app.continueListening()
            }
        }
        if (current != null && !song.live) key(song.id, q.index) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                WaveBar(tall = 36.dp)
                PlayerTransport(null, !large)
            }
        } else if (song.live) {
            T("LIVE", Type.tag, Modifier.padding(top = 6.dp), p.soft)
        } else if (song.seconds > 0) {
            T(time(song.seconds * 1000L), Type.tag, Modifier.padding(top = 6.dp), p.soft)
        }
    }
}

@Composable
private fun QuickGrid(d: LibraryData) {
    val app = LocalApp.current
    val p = paint
    val tv = LocalForm.current == Form.Tv
    Row(Modifier.padding(horizontal = side()).widthIn(max = 840.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (tv) 16.dp else 8.dp)) {
        @Composable fun Shortcut(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, page: String, count: Int) {
            val open = { app.nav.go(Page.Mine2(page)) }
            if (tv) Row(Modifier.weight(1f).height(64.dp).raisedCard(RoundedCornerShape(18.dp)).tap(RoundedCornerShape(18.dp), label = "$title, $count songs", onClick = open).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Ic(icon, 24.dp, p.text); Column(Modifier.padding(start = 14.dp)) { T(title, Type.item); T(songCount(count), Type.small, color = p.soft) }
            } else Column(Modifier.weight(1f).raisedCard(RoundedCornerShape(18.dp)).tap(RoundedCornerShape(18.dp), label = "$title, $count songs", onClick = open).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Ic(icon, 24.dp, p.text)
                T(title, Type.item.copy(fontSize = 13.sp, lineHeight = 17.sp),
                    Modifier.padding(top = 7.dp), color = p.text, lines = 2, align = TextAlign.Center)
            }
        }
        Shortcut("Liked songs", Icons.Rounded.Favorite, "liked", d.liked.size)
        Shortcut("Queued songs", Icons.AutoMirrored.Rounded.QueueMusic, "queued", d.queuedSongs.size)
        Shortcut("Downloads", Icons.Rounded.DownloadDone, "downloads", d.downloads.size)
    }
}

@Composable
private fun ArtistCircle(artist: Card, checked: Boolean, size: Dp = 72.dp, pick: () -> Unit) {
    val p = paint
    Column(Modifier.width(size + 16.dp).tap(RoundedCornerShape(18.dp), label = artist.title, onClick = pick)
        .semantics { selected = checked }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center) {
            Face(artist, Modifier.fillMaxSize(), if (size > 72.dp) 320 else 240, 2.5.dp)
            if (checked) Box(Modifier.fillMaxSize().background(Color.Black.copy(.55f)), contentAlignment = Alignment.Center) {
                Ic(Icons.Rounded.Check, 30.dp, Color.White)
            }
        }
        T(artist.title, Type.small, Modifier.padding(top = 6.dp), if (checked) p.text else p.soft, lines = 2, align = TextAlign.Center)
    }
}

@Composable
private fun ArtistPicker(saved: List<Card>, options: List<Card>, region: String, draft: MutableState<List<Card>>, card: Boolean = true, finish: (List<Card>) -> Unit) {
    val app = LocalApp.current
    var picks by draft
    var query by rememberSaveable { mutableStateOf("") }
    val term = query.trim()
    val results = if (term.length >= 2) load("pick:$region:$term") {
        delay(350)
        val r = YtMusic.search(term, SearchKind.Artists)
        (listOfNotNull(r.top) + r.entries).filterIsInstance<Tile>().map { it.card }.filter { it.kind == Kind.Artist }
    } else null
    val defaults = remember(region) {
        val names = if (region.startsWith("IN:")) listOf("Arijit Singh", "Diljit Dosanjh", "Shreya Ghoshal", "B Praak", "A.R. Rahman") else emptyList()
        (names + listOf("The Weeknd", "SZA", "Billie Eilish", "Coldplay", "Adele", "Kendrick Lamar", "Taylor Swift", "BTS", "Dua Lipa", "Bad Bunny", "Rihanna", "Bruno Mars")).map { Card(Kind.Artist, "", it) }
    }
    val found = (results?.state?.value as? Load.Done)?.v
    val choices = (if (term.isEmpty()) saved + options + defaults else found.orEmpty() + (picks + options + defaults).filter { it.title.contains(term, true) })
        .filter { it.title.isNotBlank() }.distinctBy { it.title.lowercase() }.take(24)
    val boxMod = if (card) Modifier.padding(horizontal = side()).fillMaxWidth().raisedCard(RoundedCornerShape(30.dp)).padding(16.dp)
        else Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp)
    Column(boxMod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        T(if (saved.isEmpty()) "Pick your artists" else "Your artists", Type.head)
        T("Choose up to 10 artists to shape your Home feed.", Type.small, color = paint.soft, lines = 2)
        Field(query, "Find an artist", Modifier.fillMaxWidth(), end = {
            if (query.isNotEmpty()) RoundB(Icons.Rounded.Close, "Clear search", 40.dp, 18.dp) { query = "" }
        }) { query = it }
        if (picks.isNotEmpty()) LazyRow(Modifier.fadeEdges(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(picks.size, key = { i -> picks[i].id.ifBlank { picks[i].title } }) { i ->
                val a = picks[i]
                Row(Modifier.height(42.dp).raisedCard(CircleShape).tap(CircleShape, label = "Remove " + a.title) { picks = picks - a }
                    .padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(a.title, Type.small, Modifier.widthIn(max = 145.dp))
                    Spacer(Modifier.width(8.dp))
                    Ic(Icons.Rounded.Close, 16.dp, paint.soft)
                }
            }
        }
        if (results?.state?.value is Load.Busy) T("Searching…", Type.small)
        else if (results?.state?.value is Load.Failed) Pill("Retry search") { results?.again() }
        else if (choices.isEmpty()) T("No artists found. Try another name.", Type.small)
        key(term) {
            LazyRow(Modifier.fadeEdges(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val columns = choices.chunked(if (choices.size > 5) 2 else 1)
                items(columns.size, key = { i -> "col-$i-${columns[i].first().title}" }) { i ->
                    Column {
                        columns[i].forEach { a ->
                            val existing = picks.firstOrNull { it.title.equals(a.title, true) }
                            ArtistCircle(a, existing != null) {
                                if (existing != null) picks = picks - existing
                                else if (picks.size < 10) picks = picks + a
                                else app.say("Remove an artist to choose another")
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Pill(if (saved.isEmpty()) "Skip" else "Cancel") { finish(saved) }
            Pill("Save  ·  " + picks.size + "/10", filled = true) { finish(picks) }
        }
    }
}

@Composable
private fun PersonalMix(artists: List<Card>, market: String, show: @Composable (Shelf) -> Unit = { ShelfView(it) }) {
    val mix = load("favourites:$market:" + artists.joinToString { it.id + ":" + it.title }) {
        val lists = artists.chunked(3).flatMap { group ->
            coroutineScope {
                group.map { a ->
                    async {
                        try {
                            withTimeoutOrNull(7000L) {
                                val id = a.id.takeIf { it.startsWith("UC") } ?: YtMusic.artistNamed(a.title)
                                id?.let { YtMusic.artist(it).top.take(3) }
                            }.orEmpty()
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { emptyList<Track>() }
                    }
                }.awaitAll()
            }
        }
        (0..2).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }.distinctBy { it.id }
            .ifEmpty { error("No songs available") }
    }
    when (val state = mix.state.value) {
        is Load.Done -> show(Shelf("Made for you", state.v.map { Song(it) }))
        is Load.Failed -> Pill("Retry artist mix", modifier = Modifier.padding(horizontal = side())) { mix.again() }
        Load.Busy -> T("Finding songs from your artists…", Type.small, Modifier.padding(horizontal = side()), paint.soft)
    }
}
