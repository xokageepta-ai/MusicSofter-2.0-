package com.musicsofter

/** Different releases can have different IDs for the same recording. */
class PlaylistMembership(songs: List<Song>) {
    private val ids = songs.map { it.id }.filter { it.isNotBlank() }.toSet()
    private val names = songs.map { PlaylistIdeas.identity(it) }.toSet()

    operator fun contains(song: Song) = song.id in ids || PlaylistIdeas.identity(song) in names
}

fun uniqueLikes(likes: List<Song>) = likes.filter { it.id.isNotBlank() }
    .distinctBy { it.id }.distinctBy { PlaylistIdeas.identity(it) }

class SortPlan(
    private val read: (String) -> Set<String>,
    private val write: (String, Set<String>) -> Unit,
    private val duplicateReleases: Map<String, Set<String>>
) {
    private fun releases(song: Song) =
        duplicateReleases[PlaylistIdeas.identity(song)] ?: setOf(song.id)

    fun selected(kind: String, song: Song): Boolean {
        val ids = read(kind)
        return releases(song).any { it in ids }
    }

    fun select(kind: String, song: Song, checked: Boolean) {
        if (kind.isBlank() || song.id.isBlank()) return
        val ids = read(kind)
        val versions = releases(song)
        if (checked == versions.any { it in ids }) return
        write(kind, if (checked) ids + song.id else ids - versions)
    }

    // Only show actionable entries. Incomplete syncs and disabled playlists
    // must not erase the user's selections.
    fun groups(likes: List<Song>, playlists: List<MusicList>): List<Group> {
        val byId = likes.associateBy { it.id }
        return playlists.filter { it.error == null }.mapNotNull { playlist ->
            val ids = read(playlist.kind)
            if (ids.isEmpty()) return@mapNotNull null
            val existing = PlaylistMembership(playlist.songs)
            val songs = uniqueLikes(ids.mapNotNull(byId::get)).filterNot { it in existing }
                .sortedBy { PlaylistIdeas.identity(it) }
            if (songs.isEmpty()) null else Group(playlist, songs)
        }
    }

    data class Group(val playlist: MusicList, val songs: List<Song>) {
        fun copyText(title: String) = buildString {
            appendLine(title)
            for (song in songs) {
                appendLine()
                appendLine("${song.title} — ${song.artist}")
                if (song.id.isNotEmpty() && song.id.all { it in '0'..'9' }) appendLine("https://music.yandex.ru/track/${song.id}")
            }
        }.trimEnd()
    }
}

fun Library.displayTitle(playlist: MusicList): String =
    if (lists.count { it.title == playlist.title } > 1) "${playlist.title} • #${playlist.kind}"
    else playlist.title
