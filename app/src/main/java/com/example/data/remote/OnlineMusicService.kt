package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class OnlineMusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val previewUrl: String,
    val artworkUrl: String = "",
    val genre: String = "",
    val durationMs: Long = 30_000L
) {
    val displayTag: String
        get() = if (artist.isNotBlank()) "$title — $artist" else title
}

object OnlineMusicService {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    val presetCategories: List<Pair<String, String>> = listOf(
        "Trending" to "top hits 2025",
        "Nepali & Hindi" to "nepali hindi hits",
        "Workout Phonk" to "phonk workout gym",
        "Focus & Lo-Fi" to "lofi chill beats",
        "Motivation" to "epic motivation workout"
    )

    suspend fun searchTracks(query: String, limit: Int = 25): Result<List<OnlineMusicTrack>> =
        withContext(Dispatchers.IO) {
            val clean = query.trim().ifBlank { "top hits" }
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=${limit.coerceIn(5, 35)}"
            runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "NEXORA-Android/1.3.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Music catalog returned HTTP ${resp.code}")
                    }
                    val bodyStr = resp.body?.string().orEmpty()
                    val json = JSONObject(bodyStr)
                    val results = json.optJSONArray("results") ?: return@runCatching emptyList()
                    val parsed = mutableListOf<OnlineMusicTrack>()
                    for (i in 0 until results.length()) {
                        val item = results.optJSONObject(i) ?: continue
                        val preview = item.optString("previewUrl", "")
                        val title = item.optString("trackName", "").trim()
                        val artist = item.optString("artistName", "").trim()
                        if (preview.isBlank() || title.isBlank()) continue
                        parsed.add(
                            OnlineMusicTrack(
                                id = item.optLong("trackId", i.toLong()).toString(),
                                title = title,
                                artist = artist,
                                album = item.optString("collectionName", ""),
                                previewUrl = preview,
                                artworkUrl = item.optString("artworkUrl100", "").replace("100x100bb", "300x300bb"),
                                genre = item.optString("primaryGenreName", ""),
                                durationMs = item.optLong("trackTimeMillis", 30_000L).coerceAtMost(30_000L)
                            )
                        )
                    }
                    parsed
                }
            }
        }
}
