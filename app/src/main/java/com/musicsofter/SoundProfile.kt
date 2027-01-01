package com.musicsofter

import kotlin.math.abs
import kotlin.math.sqrt

data class SoundProfile(
    val playlist: MusicList,
    val analyzed: Int,
    val total: Int,
    val matches: List<Pair<Song, Double>>
) {
    companion object {
        const val MIN_TRACKS = 3

        fun build(
            playlist: MusicList,
            likes: List<Song>,
            vectors: Map<String, DoubleArray>,
            moods: Map<String, DoubleArray>
        ): SoundProfile {
            val ids = playlist.songs.distinctBy { PlaylistIdeas.identity(it) }.map { it.id }.toSet()
            val samples = ids.mapNotNull(vectors::get)
            if (samples.size < MIN_TRACKS) return SoundProfile(playlist, samples.size, ids.size, emptyList())

            val mean = DoubleArray(samples.first().size) { i -> samples.sumOf { it[i] } / samples.size }
            val norm = sqrt(mean.sumOf { it * it }).coerceAtLeast(1e-9)
            val knownMoods = ids.mapNotNull(moods::get)
            val mood = if (knownMoods.size >= MIN_TRACKS) {
                DoubleArray(5) { i -> knownMoods.map { it[i] }.average() }
            } else null

            val existing = PlaylistMembership(playlist.songs)
            val matches = likes.asSequence().filterNot { it in existing }.mapNotNull { song ->
                val v = vectors[song.id] ?: return@mapNotNull null
                val center = v.indices.sumOf { v[it] * mean[it] } / norm
                val nearest = samples.map { other -> v.indices.sumOf { v[it] * other[it] } }
                    .sortedDescending().take(3).average()
                val sound = 0.4 * center + 0.6 * nearest
                val candidateMood = moods[song.id]
                val score = if (mood != null && candidateMood != null) {
                    val distance = mood.indices.map { abs(mood[it] - candidateMood[it]) }.average()
                    0.85 * sound + 0.15 * (1 - distance)
                } else sound
                song to score
            }.filter { it.second >= 0.55 }.sortedByDescending { it.second }.take(10).toList()
            return SoundProfile(playlist, samples.size, ids.size, matches)
        }
    }
}
