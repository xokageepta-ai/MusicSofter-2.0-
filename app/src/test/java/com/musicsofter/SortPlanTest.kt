package com.musicsofter

import org.junit.Assert.*
import org.junit.Test

class SortPlanTest {
    private val song = Song("10", "Полёт", "Группа", "rock")
    private val otherRelease = song.copy(id = "11", title = "  ПОЛЕТ ")
    private val samples = (1..3).map { song.copy(id = "$it", title = "Трек $it") }
    private val first = MusicList("100", "В дорогу", "", samples)
    private val second = first.copy(kind = "101")
    private val storage = mutableMapOf<String, Set<String>>()
    private fun open(lib: Library? = null) =
        SortPlan({ storage[it].orEmpty() }, { key, ids -> storage[key] = ids }, lib?.duplicateReleases.orEmpty())

    @Test fun changingReleaseOrderKeepsOneCheckAndRemovalClearsIt() {
        val lib = Library(5, listOf(otherRelease, song), listOf(first), 2)
        open().select(first.kind, song, true)
        val plan = open(lib)
        assertTrue(plan.selected(first.kind, otherRelease))
        plan.select(first.kind, otherRelease, false)
        assertTrue(plan.groups(lib.likes, lib.lists).isEmpty())
    }

    @Test fun destinationsWithSameNameRemainIndependentAcrossReopens() {
        val lib = Library(5, listOf(song), listOf(first, second), 1)
        val results = Sorter.analyze(lib.likes, lib.lists.map { Rule(it, "") }).single()
        assertNotEquals(lib.displayTitle(first), lib.displayTitle(second))
        assertEquals(listOf("100", "101"), results.matches.map { it.playlist.kind })
        val plan = open()
        results.matches.forEach { plan.select(it.playlist.kind, song, true) }
        plan.select(first.kind, song, true)
        assertEquals(2, open().groups(lib.likes, lib.lists).size)
        open().select(first.kind, song, false)
        assertFalse(plan.selected(first.kind, song))
        assertTrue(plan.selected(second.kind, song))
        assertEquals(second, plan.groups(lib.likes, lib.lists).single().playlist)
    }

    @Test fun syncHidesMissingTracksAndUnavailableDestinationsWithoutForgetting() {
        val plan = open()
        plan.select(first.kind, song, true)
        assertTrue(plan.groups(emptyList(), listOf(first)).isEmpty())
        assertTrue(plan.groups(listOf(song), emptyList()).isEmpty())
        assertTrue(plan.groups(listOf(song), listOf(first.copy(error = "incomplete"))).isEmpty())
        val renamed = first.copy(title = "После синхронизации")
        val group = open().groups(listOf(song), listOf(renamed)).single()
        assertEquals(renamed, group.playlist)
        assertEquals(listOf(song), group.songs)
    }

    @Test fun existingTracksAreExcludedByIdOrNormalizedName() {
        val plan = open()
        plan.select(first.kind, song, true)
        for (existing in listOf(otherRelease, song.copy(title = "Новое название"))) {
            val updated = first.copy(songs = samples + existing)
            val likes = listOf(song)
            assertTrue(plan.groups(likes, listOf(updated)).isEmpty())
            assertTrue(Sorter.analyze(likes, listOf(Rule(updated, ""))).single().matches.isEmpty())
            val vectors = (samples + song).associate { it.id to doubleArrayOf(1.0) }
            assertTrue(SoundProfile.build(updated, likes, vectors, emptyMap()).matches.isEmpty())
        }
    }

    @Test fun soundAndMetadataResultsShareTheSameSelection() {
        val likes = listOf(song, otherRelease, song)
        val vectors = (samples + likes).associate { it.id to doubleArrayOf(1.0) }
        val profile = SoundProfile.build(first, uniqueLikes(likes), vectors, emptyMap())
        val result = Sorter.analyze(likes, listOf(Rule(first, ""))).single()
        val (match, score) = profile.matches.single()
        assertEquals(1.0, score, 1e-8)
        open().select(profile.playlist.kind, match, true)
        assertTrue(open().selected(result.matches.single().playlist.kind, result.song))
        val group = open().groups(likes, listOf(first)).single()
        assertEquals("В дорогу\n\nПолёт — Группа\nhttps://music.yandex.ru/track/10", group.copyText(first.title))
    }

    @Test fun profileNeedsThreeSamplesAndAppliesMoodWeightAndCutoff() {
        val distant = song.copy(id = "90", title = "Другая")
        val likes = listOf(song, distant)
        val vectors = (samples + song).associate { it.id to doubleArrayOf(1.0, 0.0) } +
            (distant.id to doubleArrayOf(0.0, 1.0))
        val moods = samples.associate { it.id to DoubleArray(5) } + (song.id to DoubleArray(5) { 1.0 })
        assertTrue(SoundProfile.build(first, likes, vectors - "3", moods).matches.isEmpty())
        val (match, score) = SoundProfile.build(first, likes, vectors, moods).matches.single()
        assertEquals(song, match)
        assertEquals(0.85, score, 1e-8)
    }

    @Test fun uncheckedTracksAreAbsentFromCopiedList() {
        val another = song.copy(id = "12", title = "Ночь")
        val plan = open()
        for (track in listOf(song, another)) plan.select(first.kind, track, true)
        plan.select(first.kind, song, false)
        val group = open().groups(listOf(song, another), listOf(first)).single()
        assertEquals(listOf(another), group.songs)
        assertFalse(group.copyText(first.title).contains("/10"))
    }
}
