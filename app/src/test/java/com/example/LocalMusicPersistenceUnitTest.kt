package com.example

import com.example.data.local.dao.LocalTrackDao
import com.example.data.local.entity.LocalTrackEntity
import com.example.data.repository.LocalMusicRepository
import com.example.util.MusicQueueNavigator
import com.example.util.MusicRepeatMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests for offline local music repository CRUD, queue navigation,
 * shuffle/repeat transitions, and duration formatting.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LocalMusicPersistenceUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Test
    fun localTrackEntity_usesSaneDefaults() {
        val track = LocalTrackEntity(
            uriString = "content://media/external/audio/1",
            title = "Focus Rain"
        )
        assertEquals("Local Audio", track.artist)
        assertEquals("FOCUS", track.moodCategory)
        assertEquals(0L, track.durationMs)
    }

    @Test
    fun repository_crudCategoryFilterAndRemovalWork() = runTest(testDispatcher) {
        val fakeDao = FakeLocalTrackDao()
        val repo = LocalMusicRepository(fakeDao, testDispatcher)

        val t1 = LocalTrackEntity(
            id = "track_1",
            uriString = "content://audio/1",
            title = "Binaural Alpha",
            artist = "Focus Lab",
            durationMs = 185_000L,
            moodCategory = "FOCUS",
            addedAtTimestamp = 100L
        )
        val t2 = LocalTrackEntity(
            id = "track_2",
            uriString = "content://audio/2",
            title = "Sprint Tempo",
            artist = "Runner Beats",
            durationMs = 210_000L,
            moodCategory = "WORKOUT",
            addedAtTimestamp = 200L
        )

        repo.addTrack(t1)
        repo.addTrack(t2)

        val all = repo.allTracks.first()
        assertEquals(2, all.size)
        assertEquals("track_2", all.first().id)

        val workoutOnly = repo.getTracksByCategory("WORKOUT").first()
        assertEquals(1, workoutOnly.size)
        assertEquals("Sprint Tempo", workoutOnly.first().title)

        repo.updateTrackCategory("track_1", "RELAX")
        val relaxOnly = repo.getTracksByCategory("RELAX").first()
        assertEquals(1, relaxOnly.size)
        assertEquals("track_1", relaxOnly.first().id)

        repo.removeTrack("track_2")
        assertEquals(1, repo.allTracks.first().size)

        repo.clearAllTracks()
        assertTrue(repo.allTracks.first().isEmpty())
    }

    @Test
    fun queueNavigator_handlesSequentialRepeatAndShuffle() {
        // Sequential advance
        assertEquals(1, MusicQueueNavigator.nextTrackIndex(0, 3, false, MusicRepeatMode.OFF))
        // End of queue with Repeat OFF -> stops (-1)
        assertEquals(-1, MusicQueueNavigator.nextTrackIndex(2, 3, false, MusicRepeatMode.OFF))
        // End of queue with Repeat ALL -> wraps to 0
        assertEquals(0, MusicQueueNavigator.nextTrackIndex(2, 3, false, MusicRepeatMode.ALL))
        // Repeat ONE stays on current index
        assertEquals(1, MusicQueueNavigator.nextTrackIndex(1, 3, true, MusicRepeatMode.ONE, randomSeed = 2))
        // Shuffle avoids repeating current index when queue has >1 items
        val shuffled = MusicQueueNavigator.nextTrackIndex(1, 3, true, MusicRepeatMode.ALL, randomSeed = 1)
        assertNotEquals(1, shuffled)
        assertTrue(shuffled in 0 until 3)
        // Empty queue returns -1
        assertEquals(-1, MusicQueueNavigator.nextTrackIndex(0, 0, false, MusicRepeatMode.ALL))
    }

    @Test
    fun queueNavigator_handlesPreviousAndFormatsDurations() {
        // Past 3 seconds restarts current track
        assertEquals(2, MusicQueueNavigator.previousTrackIndex(2, 4, 4500L, MusicRepeatMode.ALL))
        // Before 3 seconds steps back
        assertEquals(1, MusicQueueNavigator.previousTrackIndex(2, 4, 1500L, MusicRepeatMode.ALL))
        // Index 0 with Repeat ALL wraps to last
        assertEquals(3, MusicQueueNavigator.previousTrackIndex(0, 4, 500L, MusicRepeatMode.ALL))
        // Index 0 with Repeat OFF clamps to 0
        assertEquals(0, MusicQueueNavigator.previousTrackIndex(0, 4, 500L, MusicRepeatMode.OFF))

        assertEquals("0:00", MusicQueueNavigator.formatDuration(-50L))
        assertEquals("1:05", MusicQueueNavigator.formatDuration(65_000L))
        assertEquals("61:01", MusicQueueNavigator.formatDuration(3_661_000L))
    }

    private class FakeLocalTrackDao : LocalTrackDao {
        private val tracks = MutableStateFlow<List<LocalTrackEntity>>(emptyList())

        override fun getAllTracks(): Flow<List<LocalTrackEntity>> =
            tracks.map { list -> list.sortedByDescending { it.addedAtTimestamp } }

        override fun getTracksByCategory(category: String): Flow<List<LocalTrackEntity>> =
            tracks.map { list ->
                list.filter { it.moodCategory == category }
                    .sortedByDescending { it.addedAtTimestamp }
            }

        override suspend fun getTrackById(id: String): LocalTrackEntity? =
            tracks.value.find { it.id == id }

        override suspend fun getTrackByUri(uriString: String): LocalTrackEntity? =
            tracks.value.find { it.uriString == uriString }

        override suspend fun insertTrack(track: LocalTrackEntity) {
            tracks.update { curr ->
                curr.filterNot { it.id == track.id || it.uriString == track.uriString } + track
            }
        }

        override suspend fun insertTracks(tracks: List<LocalTrackEntity>) {
            tracks.forEach { insertTrack(it) }
        }

        override suspend fun updateTrackCategory(id: String, moodCategory: String) {
            tracks.update { curr ->
                curr.map { if (it.id == id) it.copy(moodCategory = moodCategory) else it }
            }
        }

        override suspend fun deleteTrack(track: LocalTrackEntity) {
            tracks.update { curr -> curr.filterNot { it.id == track.id } }
        }

        override suspend fun deleteTrackById(id: String): Int {
            val before = tracks.value.size
            tracks.update { curr -> curr.filterNot { it.id == id } }
            return before - tracks.value.size
        }

        override suspend fun clearAllTracks() {
            tracks.value = emptyList()
        }
    }
}
