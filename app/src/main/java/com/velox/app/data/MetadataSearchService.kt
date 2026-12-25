package com.velox.app.data

import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class CastMember(
    val name: String,
    val role: String = "",
    val photoUrl: String? = null
)

data class TvEpisodeMetadata(
    val season: Int,
    val number: Int,
    val name: String,
    val runtimeMin: Int = 0,
    val summary: String = "",
    val thumbnailUrl: String? = null
)

data class MediaMetadataResult(
    val id: String,
    val title: String,
    val mediaType: String, // "Movie" or "TV Show"
    val year: String = "",
    val rating: String = "",
    val genres: String = "",
    val overview: String = "",
    val cast: String = "",
    val posterUrl: String? = null,
    val source: String = "" // "TMDB", "IMDb", "TVMaze", "iTunes"
)

/**
 * Reliable Movie & TV Show metadata search:
 * 1. Optional user-supplied free TMDB API key (full movies, TV, cast, ratings, overview)
 * 2. Built-in zero-key IMDb Suggestion API (finds virtually EVERY movie & show worldwide
 *    with high-res poster, year, and top cast) + TVMaze & iTunes enrichment for synopsis & ratings!
 */
class MetadataSearchService(private val okHttpClient: OkHttpClient) {

    companion object {
        private const val TAG = "MetadataSearchService"

        fun guessSearchTitle(rawName: String): String {
            val base = rawName.substringBeforeLast('.')
                .replace('.', ' ')
                .replace('_', ' ')
            val cut = base.replace(
                Regex("\\b(19\\d{2}|20\\d{2}|2160p|1080p|720p|480p|4K|HDR|WEB-DL|WEBRip|BluRay|HEVC|x265|x264|H264|AMZN|NF|DDP\\d?\\.?\\d?|S\\d{2}E\\d{2}).*$", RegexOption.IGNORE_CASE),
                ""
            ).trim()
            return cut.ifBlank { base.take(30).trim() }
        }
    }

    suspend fun search(query: String, tmdbApiKey: String = ""): List<MediaMetadataResult> =
        withContext(Dispatchers.IO) {
            val cleaned = query.trim()
            if (cleaned.length < 2) return@withContext emptyList()

            // 1. If user added a free TMDB API key, use TMDB Multi-Search first
            if (tmdbApiKey.isNotBlank()) {
                val tmdbResults = runCatching { searchTmdb(cleaned, tmdbApiKey.trim()) }
                    .onFailure { Log.w(TAG, "TMDB search failed: ${it.message}") }
                    .getOrDefault(emptyList())
                if (tmdbResults.isNotEmpty()) return@withContext tmdbResults
            }

            // 2. Built-in zero-key search: IMDb (comprehensive worldwide movies + shows) + TVMaze fallback
            val imdbDeferred = async {
                runCatching { searchImdb(cleaned) }
                    .onFailure { Log.w(TAG, "IMDb search failed: ${it.message}") }
                    .getOrDefault(emptyList())
            }
            val tvMazeDeferred = async {
                runCatching { searchTvMazeShows(cleaned) }
                    .onFailure { Log.w(TAG, "TVMaze search failed: ${it.message}") }
                    .getOrDefault(emptyList())
            }

            val imdbResults = imdbDeferred.await()
            val tvResults = tvMazeDeferred.await()

            if (imdbResults.isNotEmpty()) {
                // Merge any TVMaze synopsis/rating into matching IMDb TV shows
                val tvByTitle = tvResults.associateBy { it.title.lowercase() }
                imdbResults.map { item ->
                    val tvMatch = tvByTitle[item.title.lowercase()]
                    if (tvMatch != null) {
                        item.copy(
                            rating = item.rating.ifBlank { tvMatch.rating },
                            genres = item.genres.ifBlank { tvMatch.genres },
                            overview = item.overview.ifBlank { tvMatch.overview }
                        )
                    } else item
                }
            } else {
                tvResults
            }
        }

    /**
     * Enriches selected result with synopsis, genres, rating, and cast where available.
     */
    suspend fun enrichDetails(
        item: MediaMetadataResult,
        tmdbApiKey: String = ""
    ): MediaMetadataResult = withContext(Dispatchers.IO) {
        when (item.source) {
            "IMDb" -> {
                var enriched = item
                // For TV Shows, TVMaze has direct IMDb ID lookup with full synopsis, rating, genres & cast!
                if (item.mediaType == "TV Show") {
                    runCatching {
                        val imdbId = item.id.removePrefix("imdb_")
                        val body = fetchString("https://api.tvmaze.com/lookup/shows?imdb=$imdbId")
                        if (body != null) {
                            val show = JSONObject(body)
                            val rating = show.optJSONObject("rating")?.optDouble("average", Double.NaN)
                                ?.takeIf { !it.isNaN() && it > 0.0 }
                                ?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: ""
                            val genresArr = show.optJSONArray("genres")
                            val genres = buildList {
                                if (genresArr != null) {
                                    for (i in 0 until minOf(genresArr.length(), 3)) add(genresArr.optString(i))
                                }
                            }.joinToString(" · ")
                            val summary = cleanHtml(show.optString("summary", ""))
                            enriched = enriched.copy(
                                rating = enriched.rating.ifBlank { rating },
                                genres = enriched.genres.ifBlank { genres },
                                overview = enriched.overview.ifBlank { summary }
                            )
                        }
                    }
                } else if (enriched.overview.isBlank()) {
                    // For Movies: try iTunes first, then Wikipedia REST Summary API (free, zero key, covers virtually every film!)
                    runCatching {
                        val itunesMatches = searchItunesMovies(item.title)
                        val match = itunesMatches.firstOrNull {
                            it.title.equals(item.title, ignoreCase = true) &&
                                (item.year.isBlank() || it.year == item.year)
                        } ?: itunesMatches.firstOrNull {
                            it.title.equals(item.title, ignoreCase = true)
                        }
                        if (match != null) {
                            enriched = enriched.copy(
                                genres = enriched.genres.ifBlank { match.genres },
                                overview = enriched.overview.ifBlank { match.overview }
                            )
                        }
                    }
                    if (enriched.overview.isBlank()) {
                        val wikiSummary = fetchWikipediaMovieSummary(item.title, item.year)
                        if (!wikiSummary.isNullOrBlank()) {
                            enriched = enriched.copy(overview = wikiSummary)
                        }
                    }
                }
                enriched
            }

            "TVMaze" -> runCatching {
                if (item.cast.isNotBlank()) return@withContext item
                val showId = item.id.removePrefix("tvmaze_")
                val body = fetchString("https://api.tvmaze.com/shows/$showId/cast") ?: return@withContext item
                val arr = JSONArray(body)
                val actors = mutableListOf<String>()
                for (i in 0 until minOf(arr.length(), 8)) {
                    val name = arr.optJSONObject(i)?.optJSONObject("person")?.optString("name", "") ?: ""
                    if (name.isNotBlank() && name !in actors) actors.add(name)
                }
                item.copy(cast = actors.joinToString(", "))
            }.getOrDefault(item)

            "TMDB" -> runCatching {
                if (item.cast.isNotBlank() || tmdbApiKey.isBlank()) return@withContext item
                val parts = item.id.split("_")
                if (parts.size < 3) return@withContext item
                val url = "https://api.themoviedb.org/3/${parts[1]}/${parts[2]}/credits?api_key=${Uri.encode(tmdbApiKey)}"
                val body = fetchString(url) ?: return@withContext item
                val castArr = JSONObject(body).optJSONArray("cast") ?: return@withContext item
                val actors = mutableListOf<String>()
                for (i in 0 until minOf(castArr.length(), 8)) {
                    val name = castArr.optJSONObject(i)?.optString("name", "") ?: ""
                    if (name.isNotBlank()) actors.add(name)
                }
                item.copy(cast = actors.joinToString(", "))
            }.getOrDefault(item)

            else -> item
        }
    }

    private fun searchImdb(query: String): List<MediaMetadataResult> {
        val sanitized = query.lowercase().replace(Regex("[^a-z0-9 ]"), " ").trim()
        if (sanitized.isEmpty()) return emptyList()
        val encoded = Uri.encode(sanitized)
        val url = "https://v3.sg.media-imdb.com/suggestion/x/$encoded.json"
        val body = fetchString(url) ?: return emptyList()
        val arr = JSONObject(body).optJSONArray("d") ?: return emptyList()

        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                // Only include actual titles (tt...), skip people (nm...)
                if (!id.startsWith("tt")) continue
                val title = obj.optString("l", "").trim()
                if (title.isBlank()) continue

                val qid = obj.optString("qid", "")
                val mediaType = when {
                    qid.contains("tv", ignoreCase = true) -> "TV Show"
                    else -> "Movie"
                }
                val year = obj.optInt("y", 0).takeIf { it > 1900 }?.toString() ?: ""
                val cast = obj.optString("s", "").trim()
                val rawPoster = obj.optJSONObject("i")?.optString("imageUrl", "") ?: ""
                val optimizedPoster = if (rawPoster.contains("_V1_.jpg")) {
                    rawPoster.replace("_V1_.jpg", "_V1_UX600_.jpg")
                } else {
                    rawPoster.takeIf { it.isNotBlank() }
                }

                add(
                    MediaMetadataResult(
                        id = "imdb_$id",
                        title = title,
                        mediaType = mediaType,
                        year = year,
                        cast = cast,
                        posterUrl = optimizedPoster,
                        source = "IMDb"
                    )
                )
            }
        }
    }

    private fun searchTmdb(query: String, apiKey: String): List<MediaMetadataResult> {
        val encoded = Uri.encode(query)
        val url = "https://api.themoviedb.org/3/search/multi?api_key=${Uri.encode(apiKey)}&query=$encoded&include_adult=false"
        val body = fetchString(url) ?: return emptyList()
        val results = JSONObject(body).optJSONArray("results") ?: return emptyList()

        return buildList {
            for (i in 0 until minOf(results.length(), 12)) {
                val obj = results.optJSONObject(i) ?: continue
                val mediaType = obj.optString("media_type", "")
                if (mediaType != "movie" && mediaType != "tv") continue

                val id = obj.optLong("id", 0L)
                val title = if (mediaType == "movie") obj.optString("title") else obj.optString("name")
                if (title.isBlank()) continue

                val date = if (mediaType == "movie") obj.optString("release_date") else obj.optString("first_air_date")
                val year = date.take(4)
                val vote = obj.optDouble("vote_average", 0.0)
                val rating = if (vote > 0.0) String.format(java.util.Locale.US, "%.1f", vote) else ""
                val overview = obj.optString("overview", "").trim()
                val posterPath = obj.optString("poster_path", "")
                val posterUrl = if (posterPath.isNotBlank() && posterPath != "null") {
                    "https://image.tmdb.org/t/p/w500$posterPath"
                } else null

                add(
                    MediaMetadataResult(
                        id = "tmdb_${mediaType}_$id",
                        title = title,
                        mediaType = if (mediaType == "movie") "Movie" else "TV Show",
                        year = year,
                        rating = rating,
                        overview = overview,
                        posterUrl = posterUrl,
                        source = "TMDB"
                    )
                )
            }
        }
    }

    private fun searchItunesMovies(query: String): List<MediaMetadataResult> {
        val encoded = Uri.encode(query)
        val url = "https://itunes.apple.com/search?term=$encoded&media=movie&entity=movie&limit=6"
        val body = fetchString(url) ?: return emptyList()
        val results = JSONObject(body).optJSONArray("results") ?: return emptyList()

        return buildList {
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val title = obj.optString("trackName", "").trim()
                if (title.isBlank()) continue
                val trackId = obj.optLong("trackId", i.toLong())
                val year = obj.optString("releaseDate", "").take(4)
                val genre = obj.optString("primaryGenreName", "")
                val overview = obj.optString("longDescription", "").ifBlank {
                    obj.optString("shortDescription", "")
                }.trim()
                val art100 = obj.optString("artworkUrl100", "")
                val hiResPoster = if (art100.isNotBlank()) art100.replace("100x100bb", "600x900bb") else null

                add(
                    MediaMetadataResult(
                        id = "itunes_$trackId",
                        title = title,
                        mediaType = "Movie",
                        year = year,
                        genres = genre,
                        overview = overview,
                        posterUrl = hiResPoster,
                        source = "iTunes"
                    )
                )
            }
        }
    }

    private fun searchTvMazeShows(query: String): List<MediaMetadataResult> {
        val encoded = Uri.encode(query)
        val url = "https://api.tvmaze.com/search/shows?q=$encoded"
        val body = fetchString(url) ?: return emptyList()
        val arr = JSONArray(body)

        return buildList {
            for (i in 0 until minOf(arr.length(), 8)) {
                val show = arr.optJSONObject(i)?.optJSONObject("show") ?: continue
                val id = show.optLong("id", i.toLong())
                val title = show.optString("name", "").trim()
                if (title.isBlank()) continue

                val year = show.optString("premiered", "").take(4)
                val avg = show.optJSONObject("rating")?.optDouble("average", Double.NaN) ?: Double.NaN
                val rating = if (!avg.isNaN() && avg > 0.0) String.format(java.util.Locale.US, "%.1f", avg) else ""

                val genresArr = show.optJSONArray("genres")
                val genres = buildList {
                    if (genresArr != null) {
                        for (g in 0 until minOf(genresArr.length(), 3)) add(genresArr.optString(g))
                    }
                }.joinToString(" · ")

                val summary = cleanHtml(show.optString("summary", ""))
                val imgObj = show.optJSONObject("image")
                val poster = imgObj?.optString("original", "")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: imgObj?.optString("medium", "")?.takeIf { it.isNotBlank() && it != "null" }

                add(
                    MediaMetadataResult(
                        id = "tvmaze_$id",
                        title = title,
                        mediaType = "TV Show",
                        year = year,
                        rating = rating,
                        genres = genres,
                        overview = summary,
                        posterUrl = poster,
                        source = "TVMaze"
                    )
                )
            }
        }
    }

    /**
     * Fetches cast members WITH real portrait photos!
     * - For TV Shows: TVMaze `/singlesearch/shows?q=...&embed=cast` returns real actor headshots + character names (zero key!).
     * - For Movies (or fallback): resolves actor portrait photos via IMDb's public suggestion API (zero key!) or TMDB if configured.
     */
    suspend fun fetchCastWithPhotos(
        title: String,
        isSeries: Boolean,
        knownCastNames: String = "",
        tmdbApiKey: String = ""
    ): List<CastMember> = withContext(Dispatchers.IO) {
        // 1. TV Shows: TVMaze gives full cast with portraits & character names in 1 call!
        if (isSeries && title.length >= 2) {
            val tvCast = runCatching {
                val encoded = Uri.encode(title.trim())
                val body = fetchString("https://api.tvmaze.com/singlesearch/shows?q=$encoded&embed=cast")
                    ?: return@runCatching emptyList()
                val arr = JSONObject(body)
                    .optJSONObject("_embedded")
                    ?.optJSONArray("cast") ?: return@runCatching emptyList()
                val seen = HashSet<String>()
                buildList {
                    for (i in 0 until minOf(arr.length(), 12)) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val person = obj.optJSONObject("person") ?: continue
                        val name = person.optString("name", "").trim()
                        if (name.isBlank() || !seen.add(name)) continue
                        val role = obj.optJSONObject("character")?.optString("name", "")?.trim() ?: ""
                        val imgObj = person.optJSONObject("image")
                        val photo = imgObj?.optString("medium", "")?.takeIf { it.isNotBlank() && it != "null" }
                            ?: imgObj?.optString("original", "")?.takeIf { it.isNotBlank() && it != "null" }
                        add(CastMember(name = name, role = role, photoUrl = photo))
                    }
                }.sortedByDescending { !it.photoUrl.isNullOrBlank() }
            }.getOrDefault(emptyList())
            if (tvCast.isNotEmpty()) return@withContext tvCast
        }

        // 2. Optional TMDB key: full movie/TV cast with w185 headshots
        if (tmdbApiKey.isNotBlank() && title.length >= 2) {
            val tmdbCast = runCatching {
                val matches = searchTmdb(title.trim(), tmdbApiKey.trim())
                val first = matches.firstOrNull() ?: return@runCatching emptyList()
                val parts = first.id.split("_")
                if (parts.size < 3) return@runCatching emptyList()
                val url = "https://api.themoviedb.org/3/${parts[1]}/${parts[2]}/credits?api_key=${Uri.encode(tmdbApiKey.trim())}"
                val body = fetchString(url) ?: return@runCatching emptyList()
                val arr = JSONObject(body).optJSONArray("cast") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until minOf(arr.length(), 12)) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val name = obj.optString("name", "").trim()
                        if (name.isBlank()) continue
                        val role = obj.optString("character", "").trim()
                        val profile = obj.optString("profile_path", "")
                        val photo = if (profile.isNotBlank() && profile != "null") {
                            "https://image.tmdb.org/t/p/w185$profile"
                        } else null
                        add(CastMember(name = name, role = role, photoUrl = photo))
                    }
                }.sortedByDescending { !it.photoUrl.isNullOrBlank() }
            }.getOrDefault(emptyList())
            if (tmdbCast.isNotEmpty()) return@withContext tmdbCast
        }

        // 3. Zero-key IMDb actor portrait lookup for any known cast names (e.g. "Hugh Grant, Sophie Thatcher")
        val names = knownCastNames.split(",")
            .map { it.removePrefix("Dir.").trim() }
            .filter { it.length >= 3 }
            .take(8)
        if (names.isEmpty()) return@withContext emptyList()

        names.map { actorName ->
            async {
                val photo = runCatching {
                    val sanitized = actorName.lowercase().replace(Regex("[^a-z0-9 ]"), " ").trim()
                    val body = fetchString("https://v3.sg.media-imdb.com/suggestion/x/${Uri.encode(sanitized)}.json")
                        ?: return@runCatching null
                    val arr = JSONObject(body).optJSONArray("d") ?: return@runCatching null
                    for (i in 0 until minOf(arr.length(), 5)) {
                        val obj = arr.optJSONObject(i) ?: continue
                        if (obj.optString("id", "").startsWith("nm")) {
                            val raw = obj.optJSONObject("i")?.optString("imageUrl", "") ?: ""
                            if (raw.isNotBlank()) {
                                return@runCatching if (raw.contains("_V1_.jpg")) {
                                    raw.replace("_V1_.jpg", "_V1_UX300_.jpg")
                                } else raw
                            }
                        }
                    }
                    null
                }.getOrNull()
                CastMember(name = actorName, photoUrl = photo)
            }
        }.map { it.await() }
    }

    /**
     * Fetches TV show episodes (with real 16:9 episode thumbnails, titles, runtimes & summaries)
     * from TVMaze for Netflix-style episode cards in Detail & Collection pages.
     */
    suspend fun fetchShowEpisodes(showTitle: String): List<TvEpisodeMetadata> =
        withContext(Dispatchers.IO) {
            val cleaned = showTitle.trim()
            if (cleaned.length < 2) return@withContext emptyList()
            runCatching {
                val encoded = Uri.encode(cleaned)
                val body = fetchString("https://api.tvmaze.com/singlesearch/shows?q=$encoded&embed=episodes")
                    ?: return@withContext emptyList()
                val episodesArr = JSONObject(body)
                    .optJSONObject("_embedded")
                    ?.optJSONArray("episodes") ?: return@withContext emptyList()

                buildList {
                    for (i in 0 until episodesArr.length()) {
                        val ep = episodesArr.optJSONObject(i) ?: continue
                        val season = ep.optInt("season", 1)
                        val number = ep.optInt("number", i + 1)
                        val name = ep.optString("name", "Episode $number")
                        val runtime = ep.optInt("runtime", 0)
                        val summary = cleanHtml(ep.optString("summary", ""))
                        val imgObj = ep.optJSONObject("image")
                        val thumb = imgObj?.optString("original", "")?.takeIf { it.isNotBlank() && it != "null" }
                            ?: imgObj?.optString("medium", "")?.takeIf { it.isNotBlank() && it != "null" }
                        add(TvEpisodeMetadata(season, number, name, runtime, summary, thumb))
                    }
                }
            }.getOrDefault(emptyList())
        }

    /**
     * Free, zero-key Wikipedia REST summary lookup for Movies (e.g. "Heretic" + "2024" -> "Heretic_(film)").
     */
    suspend fun fetchWikipediaMovieSummary(title: String, year: String = ""): String? =
        withContext(Dispatchers.IO) {
            val slug = title.trim().replace(" ", "_")
            if (slug.length < 2) return@withContext null
            val candidates = buildList {
                if (year.length == 4) add("${slug}_(${year}_film)")
                add("${slug}_(film)")
                add(slug)
            }
            for (page in candidates) {
                val summary = runCatching {
                    val url = "https://en.wikipedia.org/api/rest_v1/page/summary/${Uri.encode(page)}"
                    val body = fetchString(url) ?: return@runCatching null
                    val obj = JSONObject(body)
                    if (obj.optString("type") == "disambiguation") return@runCatching null
                    val extract = obj.optString("extract", "").trim()
                    if (extract.length >= 40) extract else null
                }.getOrNull()
                if (!summary.isNullOrBlank()) return@withContext summary
            }
            null
        }

    private fun cleanHtml(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return ""
        return trimmed
            .replace(Regex("<[^>]+>"), "")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .trim()
    }

    private fun fetchString(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android 14; Mobile) Velox/1.0")
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            return resp.body?.string()
        }
    }
}
