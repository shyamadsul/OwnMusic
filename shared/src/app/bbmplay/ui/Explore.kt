package app.bbmplay.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.*
import app.bbmplay.*
import app.bbmplay.data.*

@Composable
fun ExplorePage() {
    val app = LocalApp.current
    val data by app.library.data.collectAsState()
    val country = data.settings.region ?: app.platform.country
    val language = data.settings.language ?: app.platform.language
    key(country, language) { ExploreFeed("$country:$language") }
}

@Composable
private fun ExploreFeed(market: String) {
    val app = LocalApp.current
    val ex = load("explore:$market") { YtMusic.explore() }
    val ch = load("charts:$market") { YtMusic.charts() }
    val moods = load("moods:$market", 24 * 60) { YtMusic.moods() }
    if (phoneLook()) Rows(Modifier.fillMaxSize(), contentPadding = pads(), verticalArrangement = Arrangement.spacedBy(26.dp)) {
        val shelves = (ex.state.value as? Load.Done)?.v?.shelves.orEmpty()
        // The first shelf of covers leads the page as large cards, and is not shown twice.
        val lead = shelves.firstOrNull { s -> s.entries.count { it is Tile && it.card.kind != Kind.Artist && !it.card.art.isNullOrBlank() } > 2 }
        item("top") { PageTop("Explore", false) { RoundB(Icons.Rounded.Refresh, "Refresh Explore") { ex.again(); ch.again(); moods.again() }; GearB() } }
        item("doors") { PhoneDoors() }
        if (lead != null) item("lead") { Column { PhoneHeading(lead.title, shelfMore(lead)); PhoneHero(heroCards(listOf(lead), emptyList(), 10)) } }
        (ch.state.value as? Load.Done)?.v?.shelves?.forEachIndexed { i, s -> item(key = "ch-$i-${s.title}") { PhoneShelf(s) } }
        when (val s = ex.state.value) {
            Load.Busy -> item("ghosts") { Ghosts() }
            is Load.Failed -> item("failed") { Sorry(s.why) { ex.again() } }
            is Load.Done -> {
                val rest = shelves - listOfNotNull(lead).toSet()
                items(rest.size, key = { i -> "ex-$i-${rest[i].title}" }) { PhoneShelf(rest[it]) }
            }
        }
        (moods.state.value as? Load.Done)?.v?.moods?.forEach { (name, l) -> item(key = "mood-$name") { Column { PhoneHeading(name); PhoneMoods(l) } } }
    } else Rows(Modifier.fillMaxSize(), contentPadding = pads(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
        item("top") { PageTop("Explore", false) { RoundB(Icons.Rounded.Refresh, "Refresh Explore") { ex.again(); ch.again(); moods.again() }; if (LocalForm.current == Form.Phone && !LocalWide.current) GearB() } }
        item("doors") {
            val l = listOf(
                Quad("New releases", "Albums and singles", Icons.Rounded.NewReleases) to Page.Listing("New releases", More("FEmusic_new_releases_albums")),
                Quad("Free FLAC music", "Concerts and albums", Icons.Rounded.Stadium) to Page.ConcertsPage,
                Quad("Radio", "50,000 stations", Icons.Rounded.Radio) to Page.RadioPage,
                Quad("Studio", "Shape your sound", Icons.Rounded.Tune) to Page.Studio
            )
            BoxWithConstraints(Modifier.padding(horizontal = side())) {
                val n = if (maxWidth > 760.dp) 4 else 2
                Column(Modifier.focusGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    l.chunked(n).forEach { r ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            r.forEach { (q, to) ->
                                val sh = RoundedCornerShape(24.dp)
                                Column(Modifier.weight(1f).height(if (LocalLow.current) 104.dp else 112.dp).tap(sh, grow = 1.03f) { app.nav.go(to) }.clip(sh).background(paint.panel.part(if (paint.dark) 0.72f else 0.92f)).border(1.dp, paint.line, sh).padding(15.dp)) {
                                    Lens(q.icon, 35.dp); Spacer(Modifier.weight(1f)); T(q.title, Type.item); T(q.sub, Type.small, color = paint.soft)
                                }
                            }
                        }
                    }
                }
            }
        }
        (ch.state.value as? Load.Done)?.v?.shelves?.forEachIndexed { i, s -> item(key = "ch-$i-${s.title}") { ShelfView(s.copy(strap = s.strap ?: "CHARTS")) } }
        when (val s = ex.state.value) {
            Load.Busy -> item("ghosts") { Ghosts() }
            is Load.Failed -> item("failed") { Sorry(s.why) { ex.again() } }
            is Load.Done -> items(s.v.shelves.size, key = { i -> "ex-$i-${s.v.shelves[i].title}" }) {
                ShelfView(s.v.shelves[it], tile = if (it == 0 && LocalForm.current != Form.Phone) tile() * 1.12f else tile(), poster = it == 0 && LocalForm.current != Form.Phone)
            }
        }
        (moods.state.value as? Load.Done)?.v?.moods?.forEach { (name, l) -> item(key = "mood-$name") { Heading(name); Spacer(Modifier.height(6.dp)); MoodGrid(l) } }
    }
}

/** A picture sign on its own colour, the same size everywhere. */
private class Quad(val title: String, val sub: String, val icon: ImageVector)

@Composable
private fun MoodGrid(l: List<Mood>) {
    val app = LocalApp.current
    BoxWithConstraints(Modifier.padding(horizontal = side())) {
        val n = (maxWidth / 172.dp).toInt().coerceIn(2, 7)
        Column(Modifier.focusGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            l.chunked(n).forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    r.forEach { m ->
                        val c = Color(m.color).copy(alpha = 1f)
                        val sh = RoundedCornerShape(16.dp)
                        Row(Modifier.weight(1f).height(56.dp).tap(sh) { app.nav.go(Page.Listing(m.title, More(m.browse, m.params))) }.clip(sh).background(paint.panel.part(if (paint.dark) 0.72f else 0.92f)).border(1.dp, paint.line, sh).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(c))
                            T(m.title, Type.item.copy(fontSize = 14.sp), Modifier.padding(horizontal = 13.dp), lines = 2)
                        }
                    }
                    repeat(n - r.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
