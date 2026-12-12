package com.cinevault.app.data.scan

data class ParsedName(
    val cleanTitle: String,
    val year: Int? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val isTvGuess: Boolean = false,
)

object FilenameParser {
    private val videoExts = setOf(
        "mkv", "mp4", "avi", "mov", "webm", "m4v", "ts", "m2ts", "wmv", "flv", "3gp", "mpg", "mpeg", "vob", "rmvb"
    )
    fun isVideoFile(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in videoExts

    private val junkTokens = listOf(
        "2160p", "1080p", "720p", "480p", "4k", "uhd", "hd", "fhd", "x264", "x265", "h264", "h265",
        "hevc", "avc", "av1", "bluray", "blu-ray", "brrip", "bdrip", "webrip", "web-dl", "webdl", "hdrip",
        "dvdrip", "dvdscr", "camrip", "hdcam", "hdtv", "pdtv", "extended", "remastered", "uncut",
        "proper", "repack", "internal", "limited", "multi", "dual", "aac", "ac3", "dts", "truehd",
        "atmos", "dd5", "ddp5", "eac3", "10bit", "8bit", "hdr", "hdr10", "hdr10+", "dv", "dolby",
        "vision", "amzn", "nf", "hmax", "yts", "rarbg", "galaxyrg", "yify", "eztv", "etrg", "fgt",
        "xvid", "divx", "sample", "trailer", "extras", "hc", "subs", "subbed", "dubbed",
        "directors", "director's", "theatrical", "imax", "openmatte",
    ).map { it.lowercase() }.toSet()

    private val yearRange = 1900..2035

    private val sxeRegexes = listOf(
        Regex("""(?i)\bS(\d{1,2})E(\d{1,3})\b"""),
        Regex("""(?i)\bSeason[._ ]?(\d{1,2})[._ ]?(?:Episode|Ep)[._ ]?(\d{1,3})\b"""),
        Regex("""(?i)\b(\d{1,2})x(\d{1,3})\b"""),          // 1x02 style (also risks "2x" maths names, guarded below)
        Regex("""(?i)\bE(\d{1,3})\b"""),                    // bare E12 after a title
    )

    fun parse(rawFileName: String): ParsedName {
        val withoutExt = rawFileName.substringBeforeLast('.', rawFileName)
        var working = withoutExt

        // --- TV episode markers (check before stripping digits) ---
        var season: Int? = null
        var episode: Int? = null
        var cutTo: Int = working.length
        for (rx in sxeRegexes) {
            val m = rx.find(working) ?: continue
            if (rx.pattern.contains("1x") || rx.pattern.startsWith("(?i)\\bE")) {
                // Guard: require some title text before the marker
                if (m.range.first < 2) continue
            }
            val g = m.groupValues
            if (g.size >= 3) {
                season = g[1].toIntOrNull(); episode = g[2].toIntOrNull()
            } else if (g.size == 2) {
                episode = g[1].toIntOrNull()
                // Try to inherit season from folder-less name like "Show S01 E05" already handled above;
                // a bare E05 is assumed season 1 for matching purposes.
                season = if (episode != null) 1 else season
            }
            if (episode != null) { cutTo = m.range.first; break }
        }
        if (episode != null) working = working.substring(0, cutTo)

        // --- Year: prefer a standalone year near the end, else first plausible year ---
        var year: Int? = null
        val yearMatches = Regex("""\b(19\d{2}|20[0-3]\d)\b""").findAll(working).toList()
        val yearMatch = yearMatches.lastOrNull { (it.value.toIntOrNull() ?: 0) in yearRange }
        if (yearMatch != null) {
            year = yearMatch.value.toIntOrNull()
            // Title is everything before the year when the year is not the whole name (e.g. "1917 (2019)")
            if (yearMatch.range.first > 1) working = working.substring(0, yearMatch.range.first)
        }

        // --- Clean up separators & junk tokens ---
        var text = working
            .replace(Regex("""\[[^\]]*]"""), " ")          // [1080p] etc
            .replace(Regex("""\([^)]*\)"""), " ")          // (2020) bonus groups
            .replace('.', ' ').replace('_', ' ').replace('-', ' ')
            .replace(Regex("""\s+"""), " ").trim()

        val tokens = text.split(' ').filter { it.isNotBlank() }
        val kept = tokens.filter { token ->
            if (token.lowercase() in junkTokens) return@filter false
            // drop pure codec-ish tokens like "x264"/"HEVC" already covered; drop trailing release groups
            true
        }
        // Drop a trailing token that is just a release group word if everything got removed
        var title = kept.joinToString(" ").trim()
        if (title.isBlank()) title = text

        // Strip a leading "the." style artefacts already handled; unescape
        title = title.replace(Regex("""\s+"""), " ").trim().trim('.', ' ', '-')

        return ParsedName(
            cleanTitle = title.ifBlank { withoutExt },
            year = year,
            season = season,
            episode = episode,
            isTvGuess = episode != null,
        )
    }

    /** Normalised title for search/matching comparisons. */
    fun normalize(s: String): String =
        s.lowercase()
            .replace("&", " and ")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("""\b(the|a|an)\b"""), " ")
            .replace(Regex("""\s+"""), " ").trim()

    /** 0..100 similarity between two titles (token Jaccard blended with containment). */
    fun titleSimilarity(a: String, b: String): Int {
        val na = normalize(a); val nb = normalize(b)
        if (na.isBlank() || nb.isBlank()) return 0
        if (na == nb) return 100
        val ta = na.split(' ').toSet(); val tb = nb.split(' ').toSet()
        val inter = ta.intersect(tb).size
        val union = ta.union(tb).size
        val jaccard = if (union == 0) 0 else inter * 100 / union
        val containment = if (ta.isEmpty() || tb.isEmpty()) 0 else inter * 100 / minOf(ta.size, tb.size)
        return (jaccard * 0.6 + containment * 0.4).toInt()
    }
}
