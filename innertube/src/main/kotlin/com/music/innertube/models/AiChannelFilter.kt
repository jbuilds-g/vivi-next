package com.music.innertube.models

import kotlinx.coroutines.flow.MutableStateFlow

/** AiSList publishes handles and channel IDs. YouTube Music often exposes only a display name. */
class AiChannelFilter(
    private val blocked: Channels,
    private val warnings: Channels? = null,
) {
    class Channels(lines: Sequence<String>) {
        private val ids = HashSet<String>()
        private val handles = HashSet<String>()
        val size
            get() = ids.size + handles.size

        init {
            var expected: Int? = null
            var entries = 0
            for (line in lines) {
                val entry = line.trim()
                if (entry.startsWith("@") || entry.startsWith("UC")) entries++
                when {
                    entry.startsWith("! Total Channels:") ->
                        expected = entry.substringAfter(":").trim().toIntOrNull()
                    entry.startsWith("@") ->
                        normalize(entry).takeIf { it.isNotEmpty() }?.let(handles::add)
                    entry.startsWith("UC") && entry.length == 24 -> ids.add(entry)
                }
            }
            require(size > 0) { "No AiSList channels" }
            require(expected == null || expected == entries) { "Incomplete AiSList download" }
        }

        fun contains(id: String?, handle: String) = (id != null && id in ids) || handle in handles
    }

    fun matches(id: String?, name: String): Boolean {
        val handle = normalize(name.removeSuffix(" - Topic"))
        return blocked.contains(id, handle) || warnings?.contains(id, handle) == true
    }

    private fun matches(artist: Artist) = matches(artist.id, artist.name)

    fun matches(item: YTItem): Boolean =
        when (item) {
            is SongItem -> item.artists.any(::matches)
            is AlbumItem -> item.artists.orEmpty().any(::matches)
            is PlaylistItem -> item.author?.let(::matches) == true
            is ArtistItem -> matches(item.id, item.title) || matches(item.channelId, "")
        }

    companion object {
        val active = MutableStateFlow<AiChannelFilter?>(null)

        private fun normalize(value: String) = value.lowercase().filter(Char::isLetterOrDigit)
    }
}
