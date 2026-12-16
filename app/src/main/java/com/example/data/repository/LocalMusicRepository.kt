package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.dao.LocalTrackDao
import com.example.data.local.entity.LocalTrackEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Repository managing user-selected local audio tracks stored in Room.
 * Uses Android's Storage Access Framework (SAF) persistable read permissions so no broad
 * READ_MEDIA_AUDIO / READ_EXTERNAL_STORAGE permission is required.
 */
class LocalMusicRepository(
    private val localTrackDao: LocalTrackDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    val allTracks: Flow<List<LocalTrackEntity>> = localTrackDao.getAllTracks()

    fun getTracksByCategory(category: String): Flow<List<LocalTrackEntity>> {
        return localTrackDao.getTracksByCategory(category)
    }

    suspend fun importAudioUris(
        context: Context,
        uris: List<Uri>,
        defaultCategory: String = "FOCUS"
    ): List<LocalTrackEntity> = withContext(ioDispatcher) {
        if (uris.isEmpty()) return@withContext emptyList()
        val resolver = context.contentResolver
        val imported = mutableListOf<LocalTrackEntity>()

        for (uri in uris) {
            try {
                resolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Provider may offer transient permission; still proceed to inspect & store metadata.
            } catch (_: Exception) {
            }

            val uriStr = uri.toString()
            val existing = localTrackDao.getTrackByUri(uriStr)
            if (existing != null) {
                imported.add(existing)
                continue
            }

            val track = extractMetadata(context, uri, defaultCategory)
            localTrackDao.insertTrack(track)
            imported.add(track)
        }
        imported
    }

    suspend fun addTrack(track: LocalTrackEntity) = withContext(ioDispatcher) {
        localTrackDao.insertTrack(track)
    }

    suspend fun updateTrackCategory(trackId: String, moodCategory: String) = withContext(ioDispatcher) {
        localTrackDao.updateTrackCategory(trackId, moodCategory)
    }

    suspend fun removeTrack(trackId: String) = withContext(ioDispatcher) {
        localTrackDao.deleteTrackById(trackId)
    }

    suspend fun clearAllTracks() = withContext(ioDispatcher) {
        localTrackDao.clearAllTracks()
    }

    private fun extractMetadata(
        context: Context,
        uri: Uri,
        defaultCategory: String
    ): LocalTrackEntity {
        var displayName: String? = null
        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        displayName = cursor.getString(idx)
                    }
                }
            }
        } catch (_: Exception) {
        }

        val cleanFileName = (displayName ?: uri.lastPathSegment ?: "Audio Track")
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .ifBlank { "Audio Track" }

        var title = cleanFileName
        var artist = "Device Audio"
        var album = ""
        var durationMs = 0L

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            val metaAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            val metaDuration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)

            if (!metaTitle.isNullOrBlank()) title = metaTitle.trim()
            if (!metaArtist.isNullOrBlank()) artist = metaArtist.trim()
            if (!metaAlbum.isNullOrBlank()) album = metaAlbum.trim()
            durationMs = metaDuration?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        } catch (_: Exception) {
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        return LocalTrackEntity(
            id = UUID.randomUUID().toString(),
            uriString = uri.toString(),
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            moodCategory = defaultCategory,
            addedAtTimestamp = System.currentTimeMillis()
        )
    }
}
