package app.bbmplay.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import app.bbmplay.*
import app.bbmplay.data.*
import kotlinx.coroutines.*

internal data class FolderContents(val children: List<Pair<String, List<Track>>>, val direct: List<Track>, val all: List<Track>)

internal fun folderContents(library: List<Track>, path: String, search: String): FolderContents {
    val prefix = if (path.isEmpty()) "" else "$path/"
    val groups = LinkedHashMap<String, MutableList<Track>>()
    val direct = ArrayList<Track>()
    for (t in library) {
        val folder = t.localFolder ?: if (t.id.startsWith("/") || t.id.getOrNull(1) == ':' || t.id.startsWith("\\\\")) {
            val parent = t.id.replace('\\', '/').substringBeforeLast('/', "").ifEmpty { "/" }
            when {
                parent.startsWith("//") -> "Network/" + parent.trimStart('/')
                parent.startsWith("/") -> "Filesystem$parent"
                else -> parent
            }
        } else "Other files"
        val location = folder.trimEnd('/')
        if (location != path && !location.startsWith(prefix)) continue
        if (search.isNotBlank() && !location.contains(search, true) && !t.title.contains(search, true) && !t.artist.contains(search, true)) continue
        if (location == path) direct.add(t)
        else groups.getOrPut(location.substring(prefix.length).substringBefore('/')) { ArrayList() }.add(t)
    }
    val children = groups.toList().sortedBy { it.first.lowercase() }
    val here = direct.sortedBy { it.title.lowercase() }
    return FolderContents(children, here, here + children.flatMap { it.second })
}

@Composable
private fun FolderBrowser(library: List<Track>, exit: () -> Unit) {
    val app = LocalApp.current
    val p = paint
    var path by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var recursive by rememberSaveable { mutableStateOf(false) }
    fun open(value: String) { path = value; recursive = false; query = "" }
    fun up() { if (path.isEmpty()) exit() else open(path.substringBeforeLast('/', "")) }
    OnBack(true) { up() }
    val contents by key(path, query, library) {
        produceState<FolderContents?>(null) {
            if (query.isNotBlank()) delay(180)
            value = withContext(Dispatchers.Default) { folderContents(library, path, query.trim()) }
        }
    }
    val state = rememberLazyListState()
    LaunchedEffect(path, query) { state.scrollToItem(0) }
    val current = contents
    val title = path.substringAfterLast('/').ifEmpty { "Folders" }
    val tracks = if (recursive) current?.all.orEmpty() else current?.direct.orEmpty()
    var room by remember { mutableStateOf(0.dp) }
    val edge = side()
    Rows(Modifier.fillMaxSize(), state, pads()) {
        item("head") {
            Room { w -> SideEffect { if (room != w) room = w } }
            Column(Modifier.padding(horizontal = side(), vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundB(Icons.AutoMirrored.Rounded.ArrowBack, "Back", 48.dp, 24.dp, fill = p.panel) { up() }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        T(title, Type.title, lines = 2)
                        T(path.ifBlank { "On this device" }, Type.small, color = p.soft, lines = 3)
                    }
                    RoundB(Icons.Rounded.Refresh, "Rescan music", 48.dp, 22.dp) { app.readOwn() }
                }
                Field(query, "Find folders, songs or artists", Modifier.fillMaxWidth().padding(vertical = 12.dp)) { query = it }
                if (current != null && current.children.isNotEmpty()) {
                    Toggle("Include subfolders", "${current.direct.size} here · ${current.all.size} in total", recursive) { recursive = !recursive }
                }
                if (tracks.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill("Play · ${tracks.size}", Icons.Rounded.PlayArrow, true) { app.player.play(tracks, 0, title, once = true) }
                    Pill("Shuffle", Icons.Rounded.Shuffle) { app.player.play(tracks, 0, title, shuffle = true, once = true) }
                }
            }
        }
        if (current == null) item("busy") { Busy() }
        else if (current.all.isEmpty()) item("empty") { T("No music found here", Type.body, Modifier.padding(side()), p.soft) }
        else if (!recursive) {
            val shelf = shelving(room, edge)
            items((current.children.size + shelf.columns - 1) / shelf.columns) { r ->
                FolderRow(shelf, r * shelf.columns, current.children.size) { i ->
                    val (name, songs) = current.children[i]
                    FolderTile(name, songCount(songs.size), remember(songs) { covers(songs) }, shelf.width, Icons.Rounded.Folder, play = { app.player.play(songs, 0, name, once = true) }) { open(if (path.isEmpty()) name else "$path/$name") }
                }
            }
        }
        items(tracks.size, key = { i -> "ft-${tracks[i].id}" }) { i -> SongRow(tracks[i]) { app.player.play(tracks, i, title, once = true) } }
    }
}

internal data class DeviceView(val songs: List<Track>, val groups: List<Pair<String, List<Track>>>)

internal fun deviceView(platform: Platform, all: List<Track>, tab: Int, selected: String?, query: String, format: Int, sort: Int): DeviceView {
    val term = query.trim()
    val matches = all.filter { t ->
        (format == 0 || (format == 1 && t.lossless) || (format == 2 && t.flac) || (format == 3 && t.highResolution)) &&
            (term.isEmpty() || t.title.contains(term, true) || t.artist.contains(term, true) || t.album?.name.orEmpty().contains(term, true))
    }
    val groups = linkedMapOf<String, MutableList<Track>>()
    if (tab != 0) for (t in matches) {
        val names = if (tab == 1) listOf(t.album?.name?.ifBlank { null } ?: "Unknown album")
        else t.artists.map { it.name }.filter { it.isNotBlank() }.distinct().ifEmpty { listOf("Unknown artist") }
        for (name in names) groups.getOrPut(name) { mutableListOf() }.add(t)
    }
    if (tab != 0 && selected == null) return DeviceView(matches, groups.toList().sortedBy { it.first.lowercase() })
    val songs = if (selected == null) matches else groups[selected].orEmpty()
    // An opened album plays in its own order.
    val album = sort == 0 && tab == 1 && selected != null && songs.any { it.number > 0 }
    if (sort == 0 && !album) return DeviceView(songs, emptyList())
    fun place(t: Track) = "%06d".format(java.util.Locale.ROOT, if (t.number > 0) t.number else 999_999)
    val keys = songs.map { when { album -> place(it); sort == 1 -> it.title; sort == 2 -> it.artist; else -> it.album?.name.orEmpty() + "\u0000" + place(it) }.lowercase() }
    val order = if (keys.size >= 256) platform.orderKeys(keys) else null
    val sorted = order?.map { songs[it] } ?: keys.indices.sortedBy { keys[it] }.map { songs[it] }
    return DeviceView(sorted, emptyList())
}

@Composable
private fun MusicSources(settings: app.bbmplay.data.Settings, changed: () -> Unit) {
    val app = LocalApp.current
    val paths = settings.musicFolders
    var expanded by rememberSaveable { mutableStateOf(false) }
    OnBack(expanded) { expanded = false }
    Column(Modifier.padding(horizontal = side(), vertical = 6.dp).fillMaxWidth()
        .raisedCard(RoundedCornerShape(24.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill("Choose folder", Icons.Rounded.CreateNewFolder, filled = true) {
                app.platform.pickFolder { path ->
                    val current = app.library.data.value.settings
                    expanded = true
                    if (path in current.musicFolders) app.say("Folder already included")
                    else {
                        app.library.settings { it.copy(musicFolders = it.musicFolders + path) }
                        changed()
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (paths.isNotEmpty()) Pill(if (expanded) "Done" else "Manage (" + paths.size + ")") { expanded = !expanded }
        }
        T(
            if (paths.isEmpty()) "Add music from a folder and its subfolders."
            else if (settings.chosenFoldersOnly) "Scanning only your chosen folders"
            else "Device music and your chosen folders", Type.small, color = paint.soft, lines = 2
        )
        if (expanded && paths.isNotEmpty()) {
            Segments(listOf("Include device", "Folders only"), if (settings.chosenFoldersOnly) 1 else 0, Modifier.fillMaxWidth(), 48.dp) { i ->
                if ((i == 1) != settings.chosenFoldersOnly) {
                    app.library.settings { it.copy(chosenFoldersOnly = i == 1) }
                    changed()
                }
            }
            paths.forEach { path ->
                val label = remember(path) {
                    if (path.startsWith("content:")) runCatching {
                        java.net.URLDecoder.decode(path.substringAfter("/tree/").replace("+", "%2B"), "UTF-8")
                    }.getOrDefault(path) else path
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Ic(Icons.Rounded.Folder, 22.dp, paint.soft)
                    T(label, Type.small, Modifier.weight(1f).padding(horizontal = 10.dp), lines = 3)
                    RoundB(Icons.Rounded.Close, "Remove folder " + label, 48.dp, 20.dp) {
                        app.library.settings {
                            val left = it.musicFolders - path
                            it.copy(musicFolders = left, chosenFoldersOnly = left.isNotEmpty() && it.chosenFoldersOnly)
                        }
                        if (paths.size == 1) expanded = false
                        changed()
                    }
                }
            }
            T("Removing a folder keeps your files. Removing the last one restores device music.", Type.small, color = paint.soft, lines = 3)
        }
    }
}

@Composable
internal fun DeviceLibrary() {
    val app = LocalApp.current
    val library by app.library.data.collectAsState()
    val menu = LocalMenu.current
    val all = app.own.orEmpty()
    val tv = LocalForm.current == Form.Tv
    LaunchedEffect(Unit) { if (app.own == null) app.readOwn() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var format by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    var folders by rememberSaveable { mutableStateOf(false) }
    if (folders) { FolderBrowser(all) { folders = false }; return }
    OnBack(group != null || query.isNotEmpty()) { if (query.isNotEmpty()) query = "" else group = null }
    val state = rememberLazyListState()
    LaunchedEffect(tab, group, query, format, sort) { state.scrollToItem(0) }
    val view by key(tab, group, query, format, sort) {
        produceState<DeviceView?>(null, all) {
            if (query.isNotEmpty()) delay(170)
            val args = Triple(tab, group, query)
            val filter = format
            val ordering = sort
            value = withContext(Dispatchers.Default) { deviceView(app.platform, all, args.first, args.second, args.third, filter, ordering) }
        }
    }
    val result = view
    val tracks = result?.songs.orEmpty()
    val title = group ?: "On this device"
    val browsing = tab != 0 && group == null
    val picks = remember(tab, group) { SongPicks() }
    OnBack(picks.active) { picks.clear() }
    Rows(Modifier.fillMaxSize(), state, pads()) {
        item("head") {
            PageTop("On this device", sub = if (app.scanning) "Scanning…" else songCount(all.size)) {
                if (!tv && tracks.isNotEmpty()) RoundB(Icons.Rounded.IosShare, "Export playlist", 44.dp, 22.dp) { menu(exportMenu(app, title, tracks)) }
                RoundB(Icons.Rounded.Refresh, "Look again", 44.dp, 22.dp) { app.readOwn() }
            }
            if (!tv) MusicSources(library.settings) {
                picks.clear(); tab = 0; group = null; query = ""; format = 0
                app.readOwn(sourcesChanged = true)
            }
            if (all.isNotEmpty()) Column(Modifier.padding(horizontal = side(), vertical = 8.dp)
                .raisedCard(RoundedCornerShape(26.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Segments(listOf("Songs", "Albums", "Artists", "Folders"), tab, Modifier.fillMaxWidth(), 48.dp) {
                    if (it == 3) folders = true else { tab = it; group = null; query = "" }
                }
                if (group != null) Pill(title.take(24), Icons.AutoMirrored.Rounded.ArrowBack) { group = null; query = "" }
                if (!tv) Field(query, "Search songs, artists and albums", Modifier.fillMaxWidth()) { query = it }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Lossless", "FLAC", "Hi-res").forEachIndexed { i, label ->
                        Pill(label, filled = format == i) { format = i }
                    }
                }
                if (!browsing) Segments(listOf(if (tab == 1) "In order" else "Newest", "Title", "Artist", "Album"), sort, Modifier.fillMaxWidth(), 44.dp) { sort = it }
            }
        }
        if (all.isNotEmpty()) item("actions") {
            Column(Modifier.padding(horizontal = side(), vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tracks.isNotEmpty() && !picks.active) BigPlay(tracks, title)
                if (!browsing) SelectionBar(picks, tracks, title, 0.dp)
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!app.scanning && library.settings.findCovers) {
                        val progress = app.lookupProgress
                        Pill(if (progress == null) "Find missing details online" else "Stop · " + progress, Icons.Rounded.Search) { app.toggleLookup() }
                    }
                }
            }
        }
        when {
            result == null || app.own == null -> item("busy") { Busy() }
            tracks.isEmpty() -> item("empty") { Sorry(if (all.isEmpty()) "No music files found on this device" else "No matching songs", Icons.Rounded.MusicOff, null) }
            browsing -> items(result.groups.size, { result.groups[it].first }) { i ->
                val (name, songs) = result.groups[i]
                val shape = RoundedCornerShape(22.dp)
                Row(Modifier.fillMaxWidth().padding(horizontal = side(), vertical = 6.dp).raisedCard(shape)
                    .tap(shape, label = name) { group = name; query = "" }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    VisibleCover(songs.first())
                    Art(songs.first().art, Modifier.size(58.dp), if (tab == 2) CircleShape else RoundedCornerShape(15.dp), 160)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        T(name, Type.item)
                        T(songCount(songs.size), Type.small, color = paint.soft)
                    }
                    Ic(Icons.AutoMirrored.Rounded.KeyboardArrowRight, 22.dp, paint.soft)
                }
            }
            else -> items(tracks.size, key = { i -> "dev-${tracks[i].id}" }) { i ->
                val t = tracks[i]
                VisibleCover(t)
                if (picks.active) PickRow(picks, t) else SongRow(t, sub = listOfNotNull(t.artist.takeIf { it.isNotBlank() }, t.album?.name, t.year, t.quality).joinToString(" · ")) {
                    if (app.player.queue.value.current?.id != t.id) app.player.play(tracks, i, title)
                    app.nav.show()
                }
            }
        }
    }
}

internal class SongPicks {
    var active by mutableStateOf(false)
    val chosen = mutableStateMapOf<String, Track>()
    fun clear() { active = false; chosen.clear() }
    fun toggle(t: Track) { if (chosen.remove(t.id) == null) chosen[t.id] = t }
    fun ordered(songs: List<Track>): List<Track> {
        val remaining = chosen.toMutableMap()
        return songs.filter { remaining.remove(it.id) != null } + remaining.values
    }
}

@Composable
private fun SelectionBar(picks: SongPicks, songs: List<Track>, title: String, pad: Dp = side()) {
    val app = LocalApp.current
    val menu = LocalMenu.current
    Row(Modifier.padding(horizontal = pad, vertical = 4.dp).horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!picks.active) Pill("Select songs", Icons.Rounded.Check) { picks.active = true }
        else {
            Pill("Cancel", Icons.Rounded.Close) { picks.clear() }
            T(picks.chosen.size.toString() + " selected", Type.small)
            if (picks.chosen.isNotEmpty()) {
                Pill("Play", Icons.Rounded.PlayArrow, filled = true) { app.player.play(picks.ordered(songs), 0, title, once = true); picks.clear() }
                Pill("Queue", Icons.AutoMirrored.Rounded.QueueMusic) { app.player.add(picks.ordered(songs)); picks.clear() }
                Pill("Add to playlist", Icons.Rounded.Add) { menu(Menu.Add(picks.ordered(songs))); picks.clear() }
            }
            Pill("Select all") { picks.chosen.putAll(songs.associateBy { it.id }) }
        }
    }
}

@Composable
internal fun PickRow(picks: SongPicks, t: Track) {
    val checked = picks.chosen.containsKey(t.id)
    val p = paint
    Row(Modifier.fillMaxWidth().padding(horizontal = side(), vertical = 5.dp)
        .raisedCard(RoundedCornerShape(20.dp)).background(if (checked) p.text.copy(.10f) else Color.Transparent)
        .semantics { selected = checked }.tap(label = t.title) { picks.toggle(t) }.padding(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Art(t.art, Modifier.size(44.dp), RoundedCornerShape(12.dp), 120)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            T(t.title, Type.item)
            T(t.artist, Type.small, color = p.soft)
        }
        Box(Modifier.size(28.dp).border(1.dp, p.soft, CircleShape)
            .background(if (checked) p.text else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
            if (checked) Ic(Icons.Rounded.Check, 18.dp, p.ground)
        }
    }
}

@Composable
private fun VisibleCover(t: Track) {
    val app = LocalApp.current
    LaunchedEffect(t.id, t.art) {
        delay(850)
        app.visibleCover(t)
    }
}
