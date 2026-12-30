package app.bbmplay.data

import java.time.*
import kotlin.math.*
import kotlin.random.Random

/** A song that was left soon after it began. */
@kotlinx.serialization.Serializable data class Passed(val t: Long, val i: String, val a: String)

/** What this listener loves, worked out from their own listening, on this device alone. What was heard lately, to its end, again and again, and at this time of day counts most; what was left soon counts against. */
class Taste(plays: List<Play>, private val data: LibraryData, private val now: Long = System.currentTimeMillis(), private val zone: ZoneId = ZoneId.systemDefault(), private val dice: Random = Random.Default) {
    private val songs = HashMap<String, Double>(); private val artists = HashMap<String, Double>(); private val last = HashMap<String, Long>(); private val left = HashMap<String, Int>()
    private val ways = HashMap<String, Play>()

    init { val hour = Instant.ofEpochMilli(now).atZone(zone).hour
        fun fresh(t: Long) = 0.5.pow((now - t).coerceAtLeast(0) / (35.0 * DAY))
        for (p in plays) { if (p.t < now - 400L * DAY) continue; val h = Instant.ofEpochMilli(p.t).atZone(zone).hour; val far = abs(h - hour).let { min(it, 24 - it) }
            val whole = (p.s / (if (p.l > 0) p.l * 0.9 else 170.0)).coerceIn(0.15, 1.0); val w = fresh(p.t) * whole * (if (far <= 2) 1.5 else 1.0)
            songs.merge(p.i, w, Double::plus); if (p.a.isNotEmpty()) artists.merge(key(p.a), w, Double::plus); last.merge(p.i, p.t, ::maxOf); ways[p.i] = p }
        data.liked.forEachIndexed { i, t -> val w = if (i < 60) 2.5 else 1.5; songs.merge(t.id, w, Double::plus); t.artists.firstOrNull()?.let { artists.merge(key(it.name), w * 0.7, Double::plus) } }
        data.playlists.forEach { l -> l.tracks.forEach { t -> t.artists.firstOrNull()?.let { artists.merge(key(it.name), 0.25, Double::plus) } } }
        for (x in data.passed) { val w = fresh(x.t); songs.merge(x.i, -1.2 * w, Double::plus); if (x.a.isNotEmpty()) artists.merge(key(x.a), -0.45 * w, Double::plus); if (x.t > now - 60L * DAY) left.merge(x.i, 1, Int::plus) } }

    val knows get() = songs.isNotEmpty()
    fun artist(name: String) = artists[key(name)] ?: 0.0
    /** Between -1 and 1: how well this song fits. */
    fun fits(t: Track): Double { val a = t.artists.maxOfOrNull { artist(it.name) } ?: 0.0; return (0.65 * tanh(a / 4) + 0.35 * tanh((songs[t.id] ?: 0.0) / 2)).coerceIn(-1.0, 1.0) }
    fun known(t: Track) = t.id in last || data.liked.any { it.id == t.id }
    /** Hidden songs and artists, and songs that were left twice and never loved. */
    fun unwanted(t: Track) = t.id in data.hidden || t.artists.any { it.id != null && it.id in data.hidden } || data.settings.hideExplicit && t.explicit || data.settings.learns && (left[t.id] ?: 0) >= 2 && (songs[t.id] ?: 0.0) < 0

    /** The same songs in the order that suits this listener. A little chance keeps it lively, what was just heard waits, and no artist comes twice in a row where it can be helped. */
    fun order(l: List<Track>): List<Track> { val rest = l.distinctBy { it.id }.filterNot(::unwanted); if (!data.settings.learns || rest.size < 3) return rest; val n = rest.size
        val sorted = rest.withIndex().sortedByDescending { (i, t) -> val ago = now - (last[t.id] ?: 0); fits(t) * 0.9 - 0.8 * i / n + dice.nextDouble() * 0.25 - (if (ago < 3 * HOUR) 1.5 else if (ago < DAY) 0.4 else 0.0) }.mapTo(ArrayList()) { it.value }
        val out = ArrayList<Track>(n); while (sorted.isNotEmpty()) { val before = out.takeLast(2).mapNotNull { it.artists.firstOrNull()?.name }; val i = sorted.indexOfFirst { it.artists.firstOrNull()?.name !in before }; out += sorted.removeAt(if (i < 0) 0 else i) }; return out }
    /** Songs to start a station from: the best loved most often, of different artists. */
    fun seeds(n: Int): List<String> { val who = HashMap<String, String>(); ways.values.forEach { who[it.i] = key(it.a) }; data.liked.forEach { who[it.id] = key(it.artists.firstOrNull()?.name.orEmpty()) }; val far = data.liked.filter { it.source != Source.YouTube }.mapTo(HashSet()) { it.id }
        val pool = songs.filter { it.value > 0.2 && it.key.length == 11 && it.key !in data.hidden && it.key !in far }.entries.sortedByDescending { it.value }.take(80).toMutableList(); val out = ArrayList<String>(); val had = HashSet<String>()
        while (out.size < n && pool.isNotEmpty()) { var x = dice.nextDouble() * pool.sumOf { it.value }; val e = pool.firstOrNull { x -= it.value; x <= 0 } ?: pool.last(); pool.remove(e); val a = who[e.key].orEmpty(); if (a.isEmpty() || had.add(a)) out += e.key }; return out }
    private companion object { const val HOUR = 3_600_000L; const val DAY = 24 * HOUR; fun key(s: String) = s.trim().lowercase() }
}
