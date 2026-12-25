package com.velox.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

data class CachedMediaDetail(
    val overview: String = "",
    val cast: List<CastMember> = emptyList(),
    val episodes: List<TvEpisodeMetadata> = emptyList(),
    val updatedAtMs: Long = 0L
)

/**
 * Lightweight offline-first disk cache for Detail screen metadata (synopsis, cast portraits,
 * and TV show episodes). Loads instantaneously when offline or reopening a Detail screen,
 * while still allowing silent background refresh when online.
 */
class MetadataCacheStore(context: Context) {

    private val cacheDir: File = File(context.filesDir, "metadata_cache").apply { mkdirs() }

    private fun fileFor(title: String, isSeries: Boolean): File {
        val safeKey = "${if (isSeries) "tv" else "mv"}_${title.trim().lowercase(Locale.US)}"
            .replace(Regex("[^a-z0-9]+"), "_")
            .take(80)
        return File(cacheDir, "$safeKey.json")
    }

    fun load(title: String, isSeries: Boolean): CachedMediaDetail? {
        if (title.isBlank()) return null
        val file = fileFor(title, isSeries)
        if (!file.exists()) return null
        return runCatching {
            val json = JSONObject(file.readText())
            val overview = json.optString("overview", "")
            val updatedAt = json.optLong("updatedAtMs", 0L)

            val castArr = json.optJSONArray("cast")
            val cast = buildList {
                if (castArr != null) {
                    for (i in 0 until castArr.length()) {
                        val c = castArr.optJSONObject(i) ?: continue
                        val name = c.optString("name", "").trim()
                        if (name.isBlank()) continue
                        add(
                            CastMember(
                                name = name,
                                role = c.optString("role", ""),
                                photoUrl = c.optString("photoUrl", "").takeIf { it.isNotBlank() && it != "null" }
                            )
                        )
                    }
                }
            }

            val epArr = json.optJSONArray("episodes")
            val episodes = buildList {
                if (epArr != null) {
                    for (i in 0 until epArr.length()) {
                        val e = epArr.optJSONObject(i) ?: continue
                        add(
                            TvEpisodeMetadata(
                                season = e.optInt("season", 1),
                                number = e.optInt("number", i + 1),
                                name = e.optString("name", "Episode ${i + 1}"),
                                runtimeMin = e.optInt("runtimeMin", 0),
                                summary = e.optString("summary", ""),
                                thumbnailUrl = e.optString("thumbnailUrl", "").takeIf { it.isNotBlank() && it != "null" }
                            )
                        )
                    }
                }
            }

            CachedMediaDetail(
                overview = overview,
                cast = cast,
                episodes = episodes,
                updatedAtMs = updatedAt
            )
        }.getOrNull()
    }

    fun save(
        title: String,
        isSeries: Boolean,
        overview: String? = null,
        cast: List<CastMember>? = null,
        episodes: List<TvEpisodeMetadata>? = null
    ) {
        if (title.isBlank()) return
        runCatching {
            val existing = load(title, isSeries) ?: CachedMediaDetail()
            val mergedOverview = overview?.takeIf { it.isNotBlank() } ?: existing.overview
            val mergedCast = cast?.takeIf { it.isNotEmpty() } ?: existing.cast
            val mergedEpisodes = episodes?.takeIf { it.isNotEmpty() } ?: existing.episodes

            val root = JSONObject().apply {
                put("overview", mergedOverview)
                put("updatedAtMs", System.currentTimeMillis())
                put("cast", JSONArray().apply {
                    mergedCast.forEach { member ->
                        put(JSONObject().apply {
                            put("name", member.name)
                            put("role", member.role)
                            put("photoUrl", member.photoUrl ?: "")
                        })
                    }
                })
                put("episodes", JSONArray().apply {
                    mergedEpisodes.forEach { ep ->
                        put(JSONObject().apply {
                            put("season", ep.season)
                            put("number", ep.number)
                            put("name", ep.name)
                            put("runtimeMin", ep.runtimeMin)
                            put("summary", ep.summary)
                            put("thumbnailUrl", ep.thumbnailUrl ?: "")
                        })
                    }
                })
            }
            fileFor(title, isSeries).writeText(root.toString())
        }
    }
}
