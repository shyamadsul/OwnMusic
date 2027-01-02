package app.bbmplay.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import app.bbmplay.*
import app.bbmplay.data.*
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.compose.asPainter
import coil3.request.*
import kotlinx.coroutines.*
import kotlin.math.*

/** A sheet that brings its own content. */
interface OwnSheet : Menu { @Composable fun ColumnScope.Body(close: () -> Unit) }

// ---- rows for the settings
@Composable private fun Way(name: String, about: String, i: ImageVector, go: () -> Unit) = Row(Modifier.fillMaxWidth().found(name).tap(RoundedCornerShape(16.dp), sink = 0.985f, onClick = go).padding(vertical = 14.dp, horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) { Lens(i, 36.dp); Spacer(Modifier.width(14.dp)); Column(Modifier.weight(1f)) { T(name, Type.item, lines = 2); T(about, Type.small, color = paint.soft, lines = 3) }; Ic(Icons.AutoMirrored.Rounded.KeyboardArrowRight, 22.dp, paint.faint) }
@Composable fun LyricsRows() { val app = LocalApp.current; val s = app.library.data.collectAsState().value.settings; val codes = Translate.Languages
    Toggle("Translate lyrics", "Shown below each line. The words of the song are sent to Google Translate", s.translate) { app.library.settings { it.copy(translate = !it.translate) } }
    if (s.translate) Choice("Translate into", codes.map { it.second }, codes.indexOfFirst { it.first == Translate.target(s.translateTo, app.platform.language) }) { i -> app.library.settings { it.copy(translateTo = codes[i].first) } }
    if (LocalForm.current == Form.Phone) Toggle("Keep the screen on", "While lyrics are open and the song plays", s.lyricsAwake) { app.library.settings { it.copy(lyricsAwake = !it.lyricsAwake) } } }
@Composable fun SkipRow() { val app = LocalApp.current; val s = app.library.data.collectAsState().value.settings
    Toggle("Skip talking in music videos", "Jumps over intros, adverts and other parts without music that SponsorBlock volunteers have marked", s.skipTalk) { app.library.settings { it.copy(skipTalk = !it.skipTalk) } } }
@Composable fun KeepLikedRow() { val app = LocalApp.current; val s = app.library.data.collectAsState().value.settings
    Toggle("Download liked songs", "The ones you have and every song you like from now on", s.keepLiked) { app.library.settings { it.copy(keepLiked = !it.keepLiked) } } }
@Composable fun DiaryRow() { val app = LocalApp.current; val menu = LocalMenu.current; val x = app.extras
    Way("ListenBrainz", x.trouble?.takeIf { x.diary != null } ?: x.diary?.let { "Connected as $it" } ?: "Keep your listening history in an open diary", Icons.Rounded.History) { menu(DiarySheet) } }
@Composable fun ProxyRow() { val app = LocalApp.current; val menu = LocalMenu.current; Way("Proxy", app.extras.proxy?.plain ?: "Off", Icons.Rounded.TravelExplore) { menu(ProxySheet) } }

data object DiarySheet : OwnSheet { @Composable override fun ColumnScope.Body(close: () -> Unit) { val app = LocalApp.current; val p = paint; val x = app.extras; val sc = rememberCoroutineScope(); val s = app.library.data.value.settings
    var token by remember { mutableStateOf("") }; var host by remember { mutableStateOf(s.listenHost) }; var own by remember { mutableStateOf(s.listenHost.isNotEmpty()) }; var say by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }; var left by remember { mutableIntStateOf(0) }; LaunchedEffect(x.trouble) { left = x.listens.left() }
    Column(Modifier.roll().padding(horizontal = 24.dp).padding(bottom = 24.dp)) { T("ListenBrainz", Type.head, Modifier.padding(vertical = 8.dp))
        if (x.diary != null) { T("Connected as ${x.diary}. Each song counts once you have heard half of it, or four minutes.", Type.body, color = p.soft, lines = 4); if (left > 0) T("${songCount(left)} waiting to be sent", Type.small, Modifier.padding(top = 10.dp), p.soft); x.trouble?.let { T(it, Type.small, Modifier.padding(top = 10.dp), p.accent, 3) }; Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Pill("Disconnect", big = true, modifier = Modifier.weight(1f)) { sc.launch { x.disconnect(); app.say("Disconnected"); close() } }; Pill("Done", filled = true, big = true, modifier = Modifier.weight(1f)) { close() } } }
        else { T("An open listening history from the MusicBrainz Foundation. While connected, the titles and singers of the songs you hear are sent there, and your profile is public. Your token is on listenbrainz.org under Settings and stays on this device.", Type.body, color = p.soft, lines = 9); Spacer(Modifier.height(14.dp))
            Field(token, "User token", icon = Icons.Rounded.Key, secret = true, action = ImeAction.Done) { token = it }
            if (own) { Spacer(Modifier.height(10.dp)); Field(host, "Server address, empty for listenbrainz.org", icon = Icons.Rounded.Dns, action = ImeAction.Done) { host = it } }
            say?.let { T(it, Type.small, Modifier.padding(top = 10.dp), p.accent, 3) }; Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { if (LocalForm.current != Form.Tv) Pill("Get token", big = true, modifier = Modifier.weight(1f)) { app.platform.open("https://listenbrainz.org/settings/") } else if (!own) Pill("Other server", big = true, modifier = Modifier.weight(1f)) { own = true }
                Pill("Connect", filled = true, big = true, modifier = Modifier.weight(1f)) { if (token.isBlank()) say = "Enter your token first" else if (!busy) { busy = true; say = "Connecting…"; sc.launch { try { x.connect(host, token); app.say("Connected"); close() } catch (e: CancellationException) { throw e } catch (e: Exception) { say = if ((e as? HttpError)?.code == 401) "This token isn't valid" else plain(e) }; busy = false } } } }
            if (!own && LocalForm.current != Form.Tv) Box(Modifier.padding(top = 8.dp).tap(CircleShape) { own = true }.padding(horizontal = 10.dp, vertical = 8.dp)) { T("Use another server", Type.small, color = p.soft) } } } } }

data object ProxySheet : OwnSheet { @Composable override fun ColumnScope.Body(close: () -> Unit) { val app = LocalApp.current; val p = paint; val x = app.extras; var kind by remember { mutableIntStateOf(if (x.proxy?.socks == true) 1 else 0) }; var at by remember { mutableStateOf(x.proxy?.let { "${it.host}:${it.port}" }.orEmpty()) }; var user by remember { mutableStateOf(x.proxy?.user.orEmpty()) }; var pw by remember { mutableStateOf(x.proxy?.password.orEmpty()) }; var say by remember { mutableStateOf<String?>(null) }; val sc = rememberCoroutineScope(); var busy by remember { mutableStateOf(false) }
    Column(Modifier.roll().padding(horizontal = 24.dp).padding(bottom = 24.dp)) { T("Proxy", Type.head, Modifier.padding(vertical = 8.dp)); T("Searches, songs, covers and downloads go through it. Your home network is reached directly" + (if (LocalForm.current == Form.Desk) ", and so is live radio with SOCKS5." else "."), Type.body, color = p.soft, lines = 5); Spacer(Modifier.height(14.dp))
        Segments(listOf("HTTP", "SOCKS5"), kind, Modifier.fillMaxWidth()) { kind = it }; Spacer(Modifier.height(12.dp)); Field(at, "Such as 203.0.113.5:8080", icon = Icons.Rounded.Dns, action = ImeAction.Next) { at = it }
        if (kind == 0) { Spacer(Modifier.height(10.dp)); Field(user, "User, if needed", icon = Icons.Rounded.Person, action = ImeAction.Next) { user = it }; Spacer(Modifier.height(10.dp)); Field(pw, "Password, if needed", icon = Icons.Rounded.Key, secret = true, action = ImeAction.Done) { pw = it } }
        say?.let { T(it, Type.small, Modifier.padding(top = 10.dp), p.accent, 3) }; Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { if (x.proxy != null) Pill("Turn off", big = true, modifier = Modifier.weight(1f)) { x.through(null); app.say("Proxy off"); close() }
            Pill("Connect", filled = true, big = true, modifier = Modifier.weight(1f)) { val a = ProxyAddress.read((if (kind == 1) "socks5://" else "http://") + at.trim().substringAfter("://"))?.let { if (kind == 0 && user.isNotBlank()) it.copy(user = user.trim(), password = pw) else it }
                if (a == null) say = "Enter an address such as 203.0.113.5:8080" else if (!busy) { busy = true; say = "Trying it…"; val was = x.proxy; sc.launch { var fine = false
                    try { x.through(a); withTimeout(15_000) { Net.text("https://music.youtube.com/generate_204", tries = 1) }; fine = true; app.say("Connected through the proxy"); close() } catch (e: TimeoutCancellationException) { say = "The proxy doesn't answer. Nothing was changed" } catch (e: CancellationException) { throw e } catch (e: Exception) { say = "The proxy doesn't work: ${plain(e)}. Nothing was changed" } finally { if (!fine) x.through(was); busy = false } } } } } } } }

// ---- a part of a song again and again
data class LoopSheet(val t: Track) : OwnSheet { @Composable override fun ColumnScope.Body(close: () -> Unit) { val app = LocalApp.current; val p = paint; val l by app.player.loop.collectAsState(); val now = rememberPosition(200).value; val mine = l?.takeIf { it.id == t.id }; val a = mine?.a; val b = mine?.b
    @Composable fun Mark(name: String, at: Long?, set: () -> Unit, move: (Long) -> Unit) = Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { T(name, Type.item); T(at?.let { "%s.%d".format(java.util.Locale.ROOT, time(it), it / 100 % 10) } ?: "Not set", Type.small, color = p.soft) }
        if (at != null) { Pill("−0.5", modifier = Modifier.semantics { contentDescription = "$name half a second earlier" }) { move(at - 500) }; Spacer(Modifier.width(8.dp)); Pill("+0.5", modifier = Modifier.semantics { contentDescription = "$name half a second later" }) { move(at + 500) }; Spacer(Modifier.width(8.dp)) }; Pill("Now", filled = at == null, onClick = set) }
    Column(Modifier.roll().padding(horizontal = 24.dp).padding(bottom = 24.dp)) { T("Repeat a part", Type.head, Modifier.padding(vertical = 8.dp)); T(if (b != null) "${time(a!!)} to ${time(b)} plays again and again" else "Mark where it starts and where it ends while the song plays", Type.body, color = p.soft, lines = 3)
        T(time(now), Type.title, Modifier.padding(vertical = 12.dp).align(Alignment.CenterHorizontally))
        Mark("Start", a, { app.player.loop(app.player.positionMs, b) }) { app.player.loop(it, b) }; if (a != null) Mark("End", b, { app.player.loop(a, app.player.positionMs) }) { app.player.loop(a, it) }
        Spacer(Modifier.height(16.dp)); Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { if (mine != null) Pill("Stop repeating", big = true, modifier = Modifier.weight(1f)) { app.player.loop(null, null); close() }; Pill("Done", filled = true, big = true, modifier = Modifier.weight(1f)) { if (b == null) app.player.loop(null, null); close() } } } } }
/** Shows that a part is repeated, and ends it. */
@Composable fun LoopSign(modifier: Modifier = Modifier) { val app = LocalApp.current; val l by app.player.loop.collectAsState(); val q by app.player.queue.collectAsState(); val menu = LocalMenu.current; val x = l ?: return; val b = x.b ?: return; val t = q.current?.takeIf { it.id == x.id } ?: return
    Pill("${time(x.a)} – ${time(b)}", Icons.Rounded.Repeat, modifier = modifier.semantics { contentDescription = "Repeating a part" }) { menu(LoopSheet(t)) } }

// ---- lyrics
/** The lines in the listener's language, beside those of [l]; null when they aren't wanted or not here yet. */
@Composable fun rememberMeaning(l: Lyrics?): List<String>? { val app = LocalApp.current; val s = app.library.data.collectAsState().value.settings; val to = Translate.target(s.translateTo, app.platform.language); var r by remember(l, to) { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(l, to, s.translate) { if (l != null && s.translate && r == null) try { r = withContext(Dispatchers.Default) { Translate.of(l, to) }.lines } catch (e: CancellationException) { throw e } catch (e: Exception) { app.say(Translate.why(e)) } }
    return r?.takeIf { s.translate && it.isNotEmpty() } }
@Composable fun Meaning(l: List<String>?, i: Int, own: String, zoom: Float) { val x = l?.getOrNull(i); if (!x.isNullOrBlank() && x != own) T(x, Type.item.copy(fontSize = (zoom * 0.54f).sp, lineHeight = (zoom * 0.72f).sp, fontWeight = FontWeight.Medium), Modifier.padding(top = 3.dp), Color.White.copy(0.80f), lines = 4) }
/** Quick lyrics sync nudge (-100 / +100 ms), translate, and share in the corner of the lyrics. */
@Composable fun BoxScope.LyricsCorner(t: Track, l: Lyrics, at: () -> Int) { val app = LocalApp.current; val s = app.library.data.collectAsState().value.settings; val menu = LocalMenu.current; if (LocalForm.current == Form.Tv) return
    Column(Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 10.dp), Arrangement.spacedBy(8.dp), Alignment.End) { LoopSign()
        if (l.synced) Row(
            Modifier.clip(CircleShape).background(Color.Black.copy(0.42f)).border(1.dp, Color.White.copy(0.18f), CircleShape).padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.tap(CircleShape, label = "Lyrics 100 ms later") { app.library.settings { it.copy(lyricsOffset = (it.lyricsOffset - 100).coerceIn(-1500, 1500)) } }.padding(horizontal = 8.dp, vertical = 4.dp)) { T("−", Type.item, color = Color.White) }
            T(if (s.lyricsOffset == 0) "0 ms" else "%+d ms".format(java.util.Locale.ROOT, s.lyricsOffset), Type.tag.copy(letterSpacing = 0.sp, fontFeatureSettings = "tnum"), color = Color.White.copy(0.92f))
            Box(Modifier.tap(CircleShape, label = "Lyrics 100 ms earlier") { app.library.settings { it.copy(lyricsOffset = (it.lyricsOffset + 100).coerceIn(-1500, 1500)) } }.padding(horizontal = 8.dp, vertical = 4.dp)) { T("+", Type.item, color = Color.White) }
        }
        RoundB(Icons.Rounded.Language, if (s.translate) "Hide the translation" else "Translate the lyrics", 42.dp, 22.dp, if (s.translate) Color.Black else Color.White, if (s.translate) Color.White.copy(0.92f) else Color.Black.copy(0.34f)) { app.library.settings { it.copy(translate = !it.translate) }; if (!s.translate) app.say("Translated by Google") }
        RoundB(Icons.Rounded.IosShare, "Share a lyric card", 42.dp, 21.dp, Color.White, Color.Black.copy(0.34f)) { menu(CardSheet(t, l, at())) } } }
/** The screen stays on while words run. */
@Composable fun Awake() { val app = LocalApp.current; val s = app.library.data.collectAsState().value.settings; val play by app.player.state.collectAsState(); val on = s.lyricsAwake && play.playing && LocalForm.current == Form.Phone
    DisposableEffect(on) { app.platform.awake(on); onDispose { if (on) app.platform.awake(false) } } }

// ---- a verse as a picture
/** [lines] on a picture of 1080 by 1350 points, in the colours of the cover. */
fun lyricCard(lines: List<String>, title: String, artist: String, cover: Painter?, badge: ImageBitmap, tones: Tones?, measure: TextMeasurer, font: FontFamily): ImageBitmap { val w = 1080f; val h = 1350f; val out = ImageBitmap(w.toInt(), h.toInt()); val c = tones ?: Tones(Color(0xFF17171C), Color(0xFF6B4DE6), Color(0xFFC2479B), Color.White); val edge = 84f
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(out), Size(w, h)) {
        drawRect(Brush.linearGradient(listOf(calm(c.glow, 0.13f), calm(c.second, 0.07f), c.deep), Offset.Zero, Offset(w * 0.55f, h))); drawCircle(Brush.radialGradient(listOf(c.glow.copy(0.42f), Color.Transparent), Offset(w * 0.95f, 0f), w * 0.9f), w * 0.9f, Offset(w * 0.95f, 0f))
        fun text(s: String, big: Float, weight: Int, wide: Float, max: Int, high: Float = 1.24f): TextLayoutResult = measure.measure(AnnotatedString(s), TextStyle(Color.White, big.sp, FontWeight(weight), fontFamily = font, lineHeight = (big * high).sp, letterSpacing = (-big * 0.012f).sp), TextOverflow.Ellipsis, true, max, constraints = Constraints(maxWidth = wide.toInt()), layoutDirection = LayoutDirection.Ltr, density = Density(1f))
        val side = 148f; val names = if (cover != null) edge + side + 34f else edge
        if (cover != null) clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset(edge, edge), Size(side, side)), CornerRadius(30f))) }) { translate(edge, edge) { val z = cover.intrinsicSize; val k = if (z.isSpecified && z.minDimension > 0) side / z.minDimension else 1f; val fit = if (z.isSpecified) Size(z.width * k, z.height * k) else Size(side, side); translate((side - fit.width) / 2, (side - fit.height) / 2) { with(cover) { draw(fit) } } } }
        val a = text(title, 42f, 700, w - names - edge, 1); val b = text(artist, 34f, 500, w - names - edge, 1); val y = edge + (side - a.size.height - b.size.height - 6) / 2; drawText(a, topLeft = Offset(names, y)); drawText(b, Color.White.copy(0.78f), Offset(names, y + a.size.height + 6))
        // As large as the space allows: one short line fills the card, eight long ones still fit.
        val top = edge + side + 60; val foot = h - 170f; var big = 92f; fun set() = lines.map { text(it, big, 800, w - edge * 2, 12) }
        fun tall(l: List<TextLayoutResult>) = l.sumOf { it.size.height } + big * 0.36f * (l.size - 1)
        var body = set(); while (big > 34f && tall(body) > foot - top) { big -= 4f; body = set() }
        clipRect(0f, top - 10, w, foot + 14) { var at = top + ((foot - top - tall(body)) / 2).coerceAtLeast(0f); body.forEach { drawText(it, topLeft = Offset(edge, at)); at += it.size.height + big * 0.36f } }
        val m = 62; clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset(edge, h - edge - m), Size(m.toFloat(), m.toFloat())), CornerRadius(17f))) }) { drawImage(badge, dstOffset = IntOffset(edge.toInt(), (h - edge - m).toInt()), dstSize = IntSize(m, m), filterQuality = FilterQuality.High) }
        val name = text("OwnMusic", 34f, 700, 400f, 1); drawText(name, Color.White.copy(0.92f), Offset(edge + m + 20, h - edge - m + (m - name.size.height) / 2f)) }
    return out }

data class CardSheet(val t: Track, val l: Lyrics, val at: Int) : OwnSheet { @Composable override fun ColumnScope.Body(close: () -> Unit) { val app = LocalApp.current; val p = paint; val ctx = LocalPlatformContext.current; val all = remember(l) { l.lines.map { it.text.trim() }.filter { it.isNotEmpty() } }
    // The line being sung, and the one after it.
    val first = remember(l) { val x = l.lines.take(at.coerceAtLeast(0) + 1).count { it.text.isNotBlank() } - 1; x.coerceIn(0, (all.size - 1).coerceAtLeast(0)) }; var from by remember { mutableIntStateOf(first) }; var to by remember { mutableIntStateOf(min(first + 1, all.lastIndex)) }
    val tones = rememberTones(t.art); val measure = rememberTextMeasurer(); val font = appTypeface(app, app.library.data.value.settings.appFont); val cover by produceState<Painter?>(null, t.art) { value = resolveArt(app, t.art, 544)?.let { a -> (SingletonImageLoader.get(ctx).execute(ImageRequest.Builder(ctx).data(a).size(544).let(app.platform::soft).build()) as? SuccessResult)?.image?.asPainter(ctx) } }
    val card = remember(from, to, tones, cover, font) { if (all.isEmpty()) null else runCatching { lyricCard(all.subList(from, to + 1), t.title, t.artist, cover, app.platform.badge(), tones, measure, font) }.getOrNull() }
    Column(Modifier.padding(bottom = 20.dp)) { T("Share lyrics", Type.head, Modifier.padding(horizontal = 24.dp, vertical = 6.dp)); if (card != null) Image(card, "The card: " + all.subList(from, to + 1).joinToString(", "), Modifier.align(Alignment.CenterHorizontally).padding(vertical = 6.dp).weight(1.2f, false).heightIn(max = 300.dp).aspectRatio(0.8f, true).clip(RoundedCornerShape(18.dp)))
        T("Choose up to eight lines in a row", Type.small, Modifier.padding(horizontal = 24.dp, vertical = 6.dp), p.soft)
        val st = rememberScrollState(); var place by remember { mutableIntStateOf(-1) }; LaunchedEffect(place) { if (place >= 0) st.scrollTo(place) }
        Column(Modifier.weight(1f, false).heightIn(max = 210.dp).verticalScroll(st).padding(horizontal = 14.dp)) { all.forEachIndexed { i, x -> val on = i in from..to
            Row(Modifier.fillMaxWidth().then(if (i == first) Modifier.placed { if (place < 0) place = (it - 40).coerceAtLeast(0) } else Modifier).tap(RoundedCornerShape(12.dp), sink = 0.99f) { when { from == to && i == from -> {}; i == from -> from++; i == to -> to--; i in from..to -> { from = i; to = i }; i < from && to - i < 8 -> from = i; i > to && i - from < 8 -> to = i; else -> { from = i; to = i } } }.semantics { selected = on }.background(if (on) p.text.copy(0.10f) else Color.Transparent, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { T(x, Type.body.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal), Modifier.weight(1f), if (on) p.text else p.soft, 2); if (on) Ic(Icons.Rounded.Check, 18.dp, p.text) } } }
        val name = remember(t.id) { "OwnMusic " + t.title.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().take(40).ifEmpty { "lyrics" } + ".png" }
        Row(Modifier.padding(horizontal = 24.dp).padding(top = 14.dp), Arrangement.spacedBy(12.dp)) { val desk = LocalForm.current == Form.Desk
            if (desk) Pill("Copy", big = true, modifier = Modifier.weight(1f)) { card?.let { app.say(if (app.platform.copyPicture(it)) "Picture copied" else "The picture couldn't be copied") } }
            Pill(if (desk) "Save" else "Share", if (desk) null else Icons.Rounded.IosShare, filled = true, big = true, modifier = Modifier.weight(1f)) { card?.let { c -> app.platform.sharePicture(name, c) { ok -> if (!ok) app.say("The picture couldn't be shared") else if (desk) app.say("Picture saved") }; close() } } } } } }
private fun Modifier.placed(at: (Int) -> Unit) = onGloballyPositioned { at(it.positionInParent().y.roundToInt()) }

/** In-app diagnostics ring-buffer viewer with Copy and Clear actions. */
data object DiagnosticsSheet : OwnSheet {
    @Composable override fun ColumnScope.Body(close: () -> Unit) {
        val app = LocalApp.current; val p = paint
        var lines by remember { mutableStateOf(Diagnostics.snapshot()) }
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            T("Diagnostics", Type.head, Modifier.padding(vertical = 8.dp))
            T("Recent playback, stream, download, and update events kept in memory on this device.", Type.small, color = p.soft, lines = 3)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 320.dp).clip(RoundedCornerShape(18.dp)).background(p.text.copy(0.06f)).border(1.dp, p.line, RoundedCornerShape(18.dp)).verticalScroll(rememberScrollState()).padding(12.dp)) {
                if (lines.isEmpty()) T("No events recorded yet.", Type.small, color = p.soft)
                else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    lines.forEach { T(it, Type.tag.copy(fontWeight = FontWeight.Normal, letterSpacing = 0.sp, lineHeight = 16.sp), color = p.text, lines = 5) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill("Clear", big = true, modifier = Modifier.weight(1f)) { Diagnostics.clear(); lines = emptyList(); app.say("Diagnostics cleared") }
                Pill("Copy", Icons.Rounded.Description, filled = true, big = true, modifier = Modifier.weight(1f)) {
                    app.platform.copy(Diagnostics.text(app.platform.version))
                    app.say("Diagnostics copied")
                    close()
                }
            }
        }
    }
}

/** Per-Bluetooth-device audio EQ profile manager. */
data object BtProfilesSheet : OwnSheet {
    @Composable override fun ColumnScope.Body(close: () -> Unit) {
        val app = LocalApp.current; val p = paint; val menu = LocalMenu.current
        val d by app.library.data.collectAsState()
        val connected = app.audioDevice
        val saved = d.settings.deviceSounds
        val soundChoices = remember(d.sounds) { listOf("None (keep default)") + app.sounds() }
        var manualName by remember { mutableStateOf("") }
        Column(Modifier.roll().padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            T("Bluetooth audio profiles", Type.head, Modifier.padding(vertical = 8.dp))
            T("Assign an EQ preset or saved sound to earbuds, headphones, or speakers. Switches automatically when connected.", Type.small, color = p.soft, lines = 4)
            Spacer(Modifier.height(12.dp))
            if (connected != null) {
                val cur = saved[connected]
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.accent.copy(0.12f)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ic(Icons.Rounded.Headphones, 22.dp, p.accent); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        T("Connected: $connected", Type.item, lines = 2)
                        T(cur?.let { "Profile: $it" } ?: "No profile assigned", Type.small, color = p.soft)
                    }
                    Pill(if (cur == null) "Assign" else "Change") {
                        menu(Menu.Pick(connected, soundChoices, if (cur == null) 0 else soundChoices.indexOf(cur).coerceAtLeast(0)) { i ->
                            app.library.settings { s ->
                                val map = s.deviceSounds.toMutableMap()
                                if (i == 0) map.remove(connected) else map[connected] = soundChoices[i]
                                s.copy(deviceSounds = map)
                            }
                            if (i > 0) app.library.sound { app.sound(soundChoices[i], it) }
                        })
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (saved.isNotEmpty()) {
                T("Saved profiles", Type.small.copy(fontWeight = FontWeight.SemiBold), Modifier.padding(bottom = 6.dp), p.soft)
                saved.entries.toList().forEach { (device, profile) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(p.text.copy(0.06f)).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T(device, Type.item)
                            T(profile, Type.small, color = p.soft)
                        }
                        RoundB(Icons.Rounded.DeleteOutline, "Remove $device", 38.dp, 20.dp, p.soft) {
                            app.library.settings { it.copy(deviceSounds = it.deviceSounds - device) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            Field(manualName, "Add device name (e.g. AirPods Pro)", icon = Icons.Rounded.Headphones, action = ImeAction.Done) { manualName = it }
            Spacer(Modifier.height(10.dp))
            Pill("Add profile", Icons.Rounded.Add, filled = true, big = true, modifier = Modifier.fillMaxWidth().alpha(if (manualName.isBlank()) 0.45f else 1f)) {
                val name = manualName.trim(); if (name.isEmpty()) return@Pill
                menu(Menu.Pick("Preset for $name", soundChoices.drop(1), 0) { i ->
                    val chosen = soundChoices[i + 1]
                    app.library.settings { it.copy(deviceSounds = it.deviceSounds + (name to chosen)) }
                    manualName = ""
                })
            }
        }
    }
}

/** Edit playlist name, description, and optional custom cover image (choose from songs or paste URL). */
data class EditPlaylistSheet(val playlistId: String) : OwnSheet {
    @Composable override fun ColumnScope.Body(close: () -> Unit) {
        val app = LocalApp.current; val p = paint
        val pl = app.library.data.collectAsState().value.playlists.firstOrNull { it.id == playlistId } ?: return
        var name by remember { mutableStateOf(pl.name) }
        var about by remember { mutableStateOf(pl.about) }
        var cover by remember { mutableStateOf(pl.cover.orEmpty()) }
        val artOptions = remember(pl.tracks) { pl.tracks.mapNotNull { it.art }.distinct().take(8) }
        Column(Modifier.roll().padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            T("Edit playlist details", Type.head, Modifier.padding(vertical = 8.dp))
            Field(name, "Name", icon = Icons.Rounded.Edit, action = ImeAction.Next) { name = it }
            Spacer(Modifier.height(10.dp))
            Field(about, "Description (optional)", icon = Icons.Rounded.Description, lines = 3, action = ImeAction.Done) { about = it }
            if (artOptions.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                T("Choose cover", Type.small.copy(fontWeight = FontWeight.SemiBold), Modifier.padding(bottom = 6.dp), p.soft)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    artOptions.forEach { url ->
                        val picked = cover == url
                        Box(Modifier.size(56.dp).tap(RoundedCornerShape(12.dp)) { cover = if (picked) "" else url }.border(if (picked) 2.5.dp else 1.dp, if (picked) p.accent else p.line, RoundedCornerShape(12.dp))) {
                            Art(url, Modifier.fillMaxSize(), RoundedCornerShape(12.dp), 160)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Pill("Cancel", big = true, modifier = Modifier.weight(1f), onClick = close)
                Pill("Save", filled = true, big = true, modifier = Modifier.weight(1f)) {
                    val cleanName = name.trim()
                    if (cleanName.isNotEmpty()) {
                        app.library.playlist(playlistId) {
                            it.copy(name = cleanName, about = about.trim(), cover = cover.trim().ifEmpty { null })
                        }
                        app.say("Playlist updated")
                    }
                    close()
                }
            }
        }
    }
}

/** Pick up to 6 playlists, collections, or radio stations to pin at the top of Android Auto Home. */
data object CarPinsSheet : OwnSheet {
    @Composable override fun ColumnScope.Body(close: () -> Unit) {
        val app = LocalApp.current; val p = paint
        val d by app.library.data.collectAsState()
        val pinned = d.settings.carPinnedIds
        val options = remember(d.liked.size, d.downloads.size, d.playlists) { app.carPinOptions() }
        val car = app.platform as? CarOptions
        Column(Modifier.roll().padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    T("Pinned car favorites", Type.head)
                    T("${pinned.size} / 6 pinned · Shown first on Android Auto Home", Type.small, color = p.soft)
                }
                if (pinned.isNotEmpty()) {
                    Pill("Clear") {
                        app.library.settings { it.copy(carPinnedIds = emptyList()) }
                        car?.refreshCarTree()
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            options.forEach { (id, title, sub) ->
                val isPinned = id in pinned
                Row(
                    Modifier
                        .fillMaxWidth()
                        .tap(RoundedCornerShape(16.dp), label = title) {
                            val next = when {
                                isPinned -> pinned - id
                                pinned.size < 6 -> pinned + id
                                else -> { app.say("Up to 6 favorites can be pinned"); pinned }
                            }
                            if (next != pinned) {
                                app.library.settings { it.copy(carPinnedIds = next) }
                                car?.refreshCarTree()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Lens(if (isPinned) Icons.Rounded.PushPin else Icons.AutoMirrored.Rounded.PlaylistPlay, 38.dp, on = isPinned)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        T(title, Type.item)
                        T(sub, Type.small, color = p.soft)
                    }
                    if (isPinned) Ic(Icons.Rounded.Check, 20.dp, p.accent)
                }
            }
            Spacer(Modifier.height(14.dp))
            Pill("Done", filled = true, big = true, modifier = Modifier.fillMaxWidth(), onClick = close)
        }
    }
}
