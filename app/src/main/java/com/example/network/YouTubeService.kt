package com.example.network

import com.example.model.YouTubeTrack
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class YouTubeOEmbedResponse(
    val title: String? = null,
    @Json(name = "author_name") val authorName: String? = null,
    @Json(name = "thumbnail_url") val thumbnailUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchApiResponse(
    val items: List<YouTubeSearchItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchItem(
    val id: YouTubeSearchId? = null,
    val snippet: YouTubeSearchSnippet? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchId(
    val videoId: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchSnippet(
    val title: String? = null,
    val channelTitle: String? = null,
    val thumbnails: YouTubeThumbnails? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeThumbnails(
    val high: YouTubeThumbnailDetail? = null,
    val medium: YouTubeThumbnailDetail? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeThumbnailDetail(
    val url: String? = null
)

interface YouTubeOEmbedApi {
    @GET("oembed")
    suspend fun getOEmbed(
        @Query("url") url: String,
        @Query("format") format: String = "json"
    ): YouTubeOEmbedResponse
}

interface YouTubeDataV3Api {
    @GET("youtube/v3/search")
    suspend fun searchVideos(
        @Query("part") part: String = "snippet",
        @Query("type") type: String = "video",
        @Query("videoEmbeddable") videoEmbeddable: String = "true",
        @Query("maxResults") maxResults: Int = 15,
        @Query("q") query: String,
        @Query("key") apiKey: String
    ): YouTubeSearchApiResponse
}

object YouTubeRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val oEmbedApi: YouTubeOEmbedApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://www.youtube.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(YouTubeOEmbedApi::class.java)
    }

    private val dataApi: YouTubeDataV3Api by lazy {
        Retrofit.Builder()
            .baseUrl("https://www.googleapis.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(YouTubeDataV3Api::class.java)
    }

    suspend fun fetchTrackMetadata(videoId: String): YouTubeTrack {
        return runCatching {
            val resp = oEmbedApi.getOEmbed("https://www.youtube.com/watch?v=$videoId")
            YouTubeTrack(
                videoId = videoId,
                title = resp.title?.takeIf { it.isNotBlank() } ?: "YouTube Video ($videoId)",
                channelTitle = resp.authorName?.takeIf { it.isNotBlank() } ?: "YouTube",
                thumbnailUrl = resp.thumbnailUrl ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            )
        }.getOrElse {
            YouTubeTrack(
                videoId = videoId,
                title = "YouTube Video ($videoId)",
                channelTitle = "Official IFrame Player",
                thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            )
        }
    }

    suspend fun searchWithApiKey(query: String, apiKey: String): Result<List<YouTubeTrack>> {
        return runCatching {
            val response = dataApi.searchVideos(query = query, apiKey = apiKey)
            response.items.mapNotNull { item ->
                val vid = item.id?.videoId ?: return@mapNotNull null
                val snippet = item.snippet
                YouTubeTrack(
                    videoId = vid,
                    title = decodeHtmlEntities(snippet?.title ?: "Untitled Video"),
                    channelTitle = decodeHtmlEntities(snippet?.channelTitle ?: "YouTube"),
                    thumbnailUrl = snippet?.thumbnails?.high?.url
                        ?: snippet?.thumbnails?.medium?.url
                        ?: "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
                )
            }
        }
    }

    private fun decodeHtmlEntities(text: String): String {
        return text
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }

    fun extractYouTubeVideoId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.matches(Regex("^[a-zA-Z0-9_-]{11}$"))) {
            return trimmed
        }
        val patterns = listOf(
            Regex("(?:v=|/v/|/embed/|youtu\\.be/|/shorts/)([a-zA-Z0-9_-]{11})")
        )
        for (pattern in patterns) {
            val match = pattern.find(trimmed)
            if (match != null) return match.groupValues[1]
        }
        return null
    }
}
