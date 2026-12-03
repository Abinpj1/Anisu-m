package com.ansu.anime.data.repository

import com.ansu.anime.core.model.MediaOrigin
import com.ansu.anime.core.model.SAnime
import com.ansu.anime.data.prefs.TmdbPrefs
import com.ansu.anime.extension.BUILT_IN_SOURCE_ID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** TMDB's independent movie and television catalogue. The user's key is read at request time. */
class TmdbCatalogRepository(
    private val client: OkHttpClient,
    private val prefs: TmdbPrefs,
) {
    suspend fun trendingMovies(): List<SAnime> = requestList("trending/movie/week") { item -> item.toMedia("movie") }
    suspend fun trendingTv(): List<SAnime> = requestList("trending/tv/week") { item -> item.toMedia("tv") }

    /** Search both live-action movies and TV series; anime remains discoverable through AniList and extensions. */
    suspend fun search(query: String): List<SAnime> {
        if (query.isBlank()) return emptyList()
        return requestList("search/multi", mapOf("query" to query, "include_adult" to "false")) { item ->
            when (item.optString("media_type")) {
                "movie" -> item.toMedia("movie")
                "tv" -> item.toMedia("tv")
                else -> null
            }
        }
    }

    private suspend fun requestList(
        path: String,
        params: Map<String, String> = emptyMap(),
        mapper: (JSONObject) -> SAnime?,
    ): List<SAnime> = withContext(Dispatchers.IO) {
        val credential = prefs.apiKey.value.trim()
        if (credential.isBlank()) return@withContext emptyList()
        try {
            val url = "https://api.themoviedb.org/3/$path".toHttpUrl().newBuilder()
                .addQueryParameter("language", "en-US")
                .apply {
                    params.forEach { (key, value) -> addQueryParameter(key, value) }
                    if (!credential.startsWith("eyJ")) addQueryParameter("api_key", credential)
                }
                .build()
            val request = Request.Builder().url(url).apply {
                if (credential.startsWith("eyJ")) header("Authorization", "Bearer $credential")
            }.header("Accept", "application/json").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val results = JSONObject(response.body?.string().orEmpty()).optJSONArray("results")
                    ?: return@withContext emptyList()
                buildList {
                    for (index in 0 until results.length()) {
                        val item = results.optJSONObject(index) ?: continue
                        if (item.optBoolean("adult", false)) continue
                        mapper(item)?.let(::add)
                    }
                }.distinctBy { it.id }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun JSONObject.toMedia(kind: String): SAnime? {
        val isMovie = kind == "movie"
        val id = optInt("id", 0)
        if (id <= 0) return null
        val title = optString(if (isMovie) "title" else "name").takeIf { it.isNotBlank() && it != "null" } ?: return null
        val posterPath = optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
        val backdropPath = optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" }
        val date = optString(if (isMovie) "release_date" else "first_air_date")
        val genreIds = optJSONArray("genre_ids")
        val genres = buildList {
            if (genreIds != null) for (index in 0 until genreIds.length()) {
                genreName(genreIds.optInt(index), isMovie)?.let(::add)
            }
        }
        return SAnime(
            id = "tmdb-$kind-$id",
            title = title,
            posterUrl = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" },
            bannerUrl = backdropPath?.let { "https://image.tmdb.org/t/p/w1280$it" },
            description = optString("overview").takeIf { it.isNotBlank() && it != "null" },
            genres = genres,
            releaseYear = date.take(4).toIntOrNull(),
            rating = optDouble("vote_average").takeIf { it > 0.0 },
            format = if (isMovie) "Movie" else "TV",
            origin = MediaOrigin.Extension(BUILT_IN_SOURCE_ID, "tmdb:$kind:$id"),
        )
    }

    private fun genreName(id: Int, movie: Boolean): String? = (if (movie) MOVIE_GENRES else TV_GENRES)[id]

    private companion object {
        val MOVIE_GENRES = mapOf(
            28 to "Action", 12 to "Adventure", 16 to "Animation", 35 to "Comedy", 80 to "Crime",
            99 to "Documentary", 18 to "Drama", 10751 to "Family", 14 to "Fantasy", 36 to "History",
            27 to "Horror", 10402 to "Music", 9648 to "Mystery", 10749 to "Romance", 878 to "Science Fiction",
            10770 to "TV Movie", 53 to "Thriller", 10752 to "War", 37 to "Western",
        )
        val TV_GENRES = mapOf(
            10759 to "Action & Adventure", 16 to "Animation", 35 to "Comedy", 80 to "Crime", 99 to "Documentary",
            18 to "Drama", 10751 to "Family", 10762 to "Kids", 9648 to "Mystery", 10763 to "News",
            10764 to "Reality", 10765 to "Sci-Fi & Fantasy", 10766 to "Soap", 10767 to "Talk", 10768 to "War & Politics", 37 to "Western",
        )
    }
}
