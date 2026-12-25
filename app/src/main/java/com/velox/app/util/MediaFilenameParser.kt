package com.velox.app.util

data class ParsedMediaInfo(
    val cleanTitle: String,
    val year: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val resolution: String? = null,   // 4K, 1080p, 720p, 480p
    val source: String? = null,       // REMUX, BluRay, WEB-DL, WEBRip, HDTV
    val hdrTag: String? = null,       // DV, HDR10+, HDR, 10bit
    val audioTag: String? = null,     // Atmos, TrueHD, DTS-HD, DTS, DDP, EAC3, AC3
    val codecTag: String? = null      // AV1, HEVC, H.264
) {
    val isSeries: Boolean get() = season != null || episode != null

    val seasonEpisodeTag: String?
        get() = when {
            season != null && episode != null ->
                "S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}"
            episode != null ->
                "E${episode.toString().padStart(2, '0')}"
            season != null ->
                "Season $season"
            else -> null
        }

    /**
     * Compact list of up to 3 most informative technical quality badges (e.g. ["4K", "DV", "WEB-DL"] or ["1080p", "WEB-DL", "DDP"]).
     */
    val qualityBadges: List<String>
        get() = listOfNotNull(resolution, hdrTag, source, audioTag, codecTag).take(3)
}

/**
 * Universal media filename parser for Movies, TV Shows, Web-DLs, Scene releases, Bollywood, and Anime.
 */
object MediaFilenameParser {

    // Season + Episode patterns (ordered most specific first)
    private val SXX_EXX_REGEX = Regex("""(?i)(?:^|[\s._\-\[\(])S(\d{1,2})\s*[._\- ]*E(\d{1,3})(?:$|[\s._\-\]\)])""")
    private val SEASON_EPISODE_WORD_REGEX = Regex("""(?i)\bSeason\s*[._\- ]*(\d{1,2})\s*[._\- ]*(?:Episode|Ep)\s*[._\- ]*(\d{1,3})\b""")
    private val X_FORMAT_REGEX = Regex("""(?i)(?:^|[\s._\-\[\(])(\d{1,2})x(\d{1,3})(?:$|[\s._\-\]\)])""")
    private val ANIME_DASH_EP_REGEX = Regex("""(?i)\s+[-–]\s+(\d{1,3})(?:v\d)?(?=\s|$|\[|\()""")
    private val EP_WORD_ONLY_REGEX = Regex("""(?i)\b(?:Episode|Ep)\.?\s*[._\- ]*(\d{1,3})\b""")
    private val E_NUM_ONLY_REGEX = Regex("""(?i)(?:^|[\s._\-\[\(])E(\d{2,3})(?:$|[\s._\-\]\)])""")

    private val YEAR_REGEX = Regex("""(?:\(|\b)((?:19|20)\d{2})(?:\)|\b)""")

    // Quality / release tags that mark the end of the real title
    private val RELEASE_CUTOFF_REGEX = Regex(
        """(?i)\b(2160p|1440p|1080p|720p|540p|480p|360p|4K|UHD|HDR10\+?|HDR|DoVi|DV|Dolby|WEB[\s.\-]?DL|WEB[\s.\-]?Rip|Blu[\s.\-]?Ray|BRRip|BDRip|DVDRip|HDRip|HDTV|CAMRip|HDCAM|REMUX|x264|x265|H[\s.]?264|H[\s.]?265|HEVC|AV1|AVC|10bit|8bit|AAC|AC3|EAC3|DDP\d?\.?\d?|DD\d?\.?\d?|DTS|Atmos|TrueHD|Dual[\s.]?Audio|Multi[\s.]?Audio|Hindi|English|Tamil|Telugu|Malayalam|Kannada|Japanese|Korean|ESub|MSub|AMZN|NF|DSNP|ATVP|HMAX|PROPER|REPACK|EXTENDED|UNCUT|DIRECTORS[\s.]?CUT|IMAX|HQ)\b.*$"""
    )

    fun parse(rawFileName: String): ParsedMediaInfo {
        val rawClean = rawFileName
            .substringBefore('?')
            .substringBefore('#')
            .substringAfterLast('/')
            .replace("%20", " ")

        // Extract technical quality badges from the full raw filename before stripping!
        val resolution = detectResolution(rawClean)
        val source = detectSource(rawClean)
        val hdrTag = detectHdr(rawClean)
        val audioTag = detectAudio(rawClean)
        val codecTag = detectCodec(rawClean)

        // Strip file extension
        var working = rawClean
        val extCandidate = working.substringAfterLast('.', "")
        if (extCandidate.length in 2..5 && extCandidate.all { it.isLetterOrDigit() }) {
            working = working.substringBeforeLast('.')
        }

        // Strip leading website prefixes & group brackets e.g. "[SubsPlease] ", "www.1TamilMV.com - ", "@Channel - "
        working = working
            .replace(Regex("""(?i)^(?:www\.[a-z0-9.\-]+|@[a-z0-9_]+)\s*[-–_ ]*"""), "")
            .replace(Regex("""^(\[[^\]]+\]\s*)+"""), "")
            .replace(Regex("""\[[^\]]*\]"""), " ")
            .replace('.', ' ')
            .replace('_', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()

        // Detect Season & Episode
        var season: Int? = null
        var episode: Int? = null
        var titleCutIndex = working.length

        SXX_EXX_REGEX.find(working)?.let { m ->
            season = m.groupValues[1].toIntOrNull()
            episode = m.groupValues[2].toIntOrNull()
            titleCutIndex = minOf(titleCutIndex, m.range.first)
        } ?: SEASON_EPISODE_WORD_REGEX.find(working)?.let { m ->
            season = m.groupValues[1].toIntOrNull()
            episode = m.groupValues[2].toIntOrNull()
            titleCutIndex = minOf(titleCutIndex, m.range.first)
        } ?: X_FORMAT_REGEX.find(working)?.let { m ->
            season = m.groupValues[1].toIntOrNull()
            episode = m.groupValues[2].toIntOrNull()
            titleCutIndex = minOf(titleCutIndex, m.range.first)
        } ?: ANIME_DASH_EP_REGEX.find(working)?.let { m ->
            episode = m.groupValues[1].toIntOrNull()
            titleCutIndex = minOf(titleCutIndex, m.range.first)
        } ?: EP_WORD_ONLY_REGEX.find(working)?.let { m ->
            episode = m.groupValues[1].toIntOrNull()
            titleCutIndex = minOf(titleCutIndex, m.range.first)
        } ?: E_NUM_ONLY_REGEX.find(working)?.let { m ->
            episode = m.groupValues[1].toIntOrNull()
            titleCutIndex = minOf(titleCutIndex, m.range.first)
        }

        // Detect Year (skip if year IS the title like "1917" or "2012")
        var year: String? = null
        for (m in YEAR_REGEX.findAll(working)) {
            if (m.range.first > 2) {
                year = m.groupValues[1]
                titleCutIndex = minOf(titleCutIndex, m.range.first)
                break
            }
        }

        val prefix = working.substring(0, titleCutIndex)
        val cleaned = prefix
            .replace(RELEASE_CUTOFF_REGEX, "")
            .replace(Regex("""[\(\[\{\-–:|]+\s*$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        val finalTitle = cleaned.ifBlank {
            working.replace(RELEASE_CUTOFF_REGEX, "").trim().take(40)
        }

        return ParsedMediaInfo(
            cleanTitle = finalTitle,
            year = year,
            season = season,
            episode = episode,
            resolution = resolution,
            source = source,
            hdrTag = hdrTag,
            audioTag = audioTag,
            codecTag = codecTag
        )
    }

    private fun detectResolution(s: String): String? = when {
        Regex("""(?i)\b(2160p|4K|UHD)\b""").containsMatchIn(s) -> "4K"
        Regex("""(?i)\b(1440p|2K)\b""").containsMatchIn(s) -> "1440p"
        Regex("""(?i)\b1080p\b""").containsMatchIn(s) -> "1080p"
        Regex("""(?i)\b720p\b""").containsMatchIn(s) -> "720p"
        Regex("""(?i)\b(480p|540p)\b""").containsMatchIn(s) -> "480p"
        else -> null
    }

    private fun detectSource(s: String): String? = when {
        Regex("""(?i)\bREMUX\b""").containsMatchIn(s) -> "REMUX"
        Regex("""(?i)\b(Blu[\s.\-]?Ray|BDRip|BRRip)\b""").containsMatchIn(s) -> "BluRay"
        Regex("""(?i)\bWEB[\s.\-]?DL\b""").containsMatchIn(s) -> "WEB-DL"
        Regex("""(?i)\bWEB[\s.\-]?Rip\b""").containsMatchIn(s) -> "WEBRip"
        Regex("""(?i)\bHDRip\b""").containsMatchIn(s) -> "HDRip"
        Regex("""(?i)\bHDTV\b""").containsMatchIn(s) -> "HDTV"
        Regex("""(?i)\bDVDRip\b""").containsMatchIn(s) -> "DVDRip"
        else -> null
    }

    private fun detectHdr(s: String): String? = when {
        Regex("""(?i)\b(Dolby[\s.\-]?Vision|DoVi|DV)\b""").containsMatchIn(s) -> "DV"
        Regex("""(?i)\bHDR10\+""").containsMatchIn(s) -> "HDR10+"
        Regex("""(?i)\bHDR10?\b""").containsMatchIn(s) -> "HDR"
        Regex("""(?i)\b10[\s.\-]?bit\b""").containsMatchIn(s) -> "10-bit"
        else -> null
    }

    private fun detectAudio(s: String): String? = when {
        Regex("""(?i)\bAtmos\b""").containsMatchIn(s) -> "Atmos"
        Regex("""(?i)\bTrueHD\b""").containsMatchIn(s) -> "TrueHD"
        Regex("""(?i)\bDTS[\s.\-]?HD\b""").containsMatchIn(s) -> "DTS-HD"
        Regex("""(?i)\bDTS\b""").containsMatchIn(s) -> "DTS"
        Regex("""(?i)\b(DDP|DD\+|EAC3|E-AC-3)\b""").containsMatchIn(s) -> "DDP"
        Regex("""(?i)\b(AC3|DD5\.1)\b""").containsMatchIn(s) -> "Dolby"
        else -> null
    }

    private fun detectCodec(s: String): String? = when {
        Regex("""(?i)\bAV1\b""").containsMatchIn(s) -> "AV1"
        Regex("""(?i)\b(HEVC|x265|H[\s.]?265)\b""").containsMatchIn(s) -> "HEVC"
        Regex("""(?i)\b(x264|H[\s.]?264|AVC)\b""").containsMatchIn(s) -> "H.264"
        else -> null
    }
}
