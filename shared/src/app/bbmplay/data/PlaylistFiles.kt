package app.bbmplay.data

import kotlinx.serialization.Serializable

/** Transfer metadata only. Do not include file paths, account state or stream URLs. */
object PlaylistFiles {
    const val LIMIT = 10_000
    @Serializable data class Item(val title: String, val artist: String, val seconds: Int, val video: String? = null)
    @Serializable data class Document(val format: String, val name: String, val songs: List<Item>)
    private val id = Regex("[a-zA-Z0-9_-]{11}")

    fun document(name: String, songs: List<Track>) = Document("1-wave/1", name, songs.map { t ->
        Item(t.title, t.artist, t.seconds.coerceAtLeast(0), t.id.takeIf { t.source == Source.YouTube && id.matches(it) })
    })

    fun encode(doc: Document) = json.encodeToString(Document.serializer(), doc)
    fun read(text: String): Document {
        val doc = json.decodeFromString(Document.serializer(), text)
        require(doc.format == "1-wave/1" && doc.songs.size in 1..LIMIT &&
            doc.songs.all { it.title.isNotBlank() && it.title.length <= 1000 && it.artist.length <= 1000 &&
                it.seconds >= 0 && (it.video == null || id.matches(it.video)) }) {
            "Choose an OwnMusic playlist with 1 to 10,000 songs"
        }
        return doc
    }

    private fun cell(value: String): String {
        val clean = value.replace(Regex("[\\r\\n\\t]+"), " ")
        val prefix = if (clean.trimStart().firstOrNull() in listOf('=', '@', '+', '-')) "'" else ""
        return "\"" + prefix + clean.replace("\"", "\"\"") + "\""
    }

    fun csv(songs: List<Item>) = buildString {
        append("Track Name,Artist Name,Duration (ms),YouTube Music URL\r\n")
        for (s in songs) {
            append(cell(s.title)).append(',').append(cell(s.artist)).append(',')
            append(s.seconds * 1000L).append(',')
            if (s.video != null && id.matches(s.video)) append("https://music.youtube.com/watch?v=").append(s.video)
            append("\r\n")
        }
    }
}
