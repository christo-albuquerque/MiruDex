package app.mirudex.data.backup

import app.mirudex.model.MediaType
import app.mirudex.model.WatchStatus
import java.time.Instant

/**
 * A portable, spreadsheet-friendly view of the library: one row per title. The JSON backup stays
 * the authoritative copy; this file is for people and other apps, so it is flat by design.
 *
 * Fields that hold several values use a plain delimiter and an escape, both documented on
 * [CsvCodec], so a value such as a list named "Sci-Fi; Fantasy" survives the round trip.
 */
data class CsvRow(
    val mediaType: MediaType,
    val tmdbId: Int,
    val title: String = "",
    val year: Int? = null,
    val posterPath: String? = null,
    val status: WatchStatus = WatchStatus.PLAN_TO_WATCH,
    val addedAt: Long? = null,
    val lastWatchedAt: Long? = null,
    val nextEpisode: ImportedEpisodeRef? = null,
    val watchedEpisodes: List<ImportedEpisode> = emptyList(),
    val movieWatchedAt: Long? = null,
    val lists: List<String> = emptyList(),
)

sealed interface CsvParse {
    data class Ok(val rows: List<CsvRow>, val exportedAt: String?) : CsvParse
    data object Invalid : CsvParse
    data object Empty : CsvParse
}

/**
 * RFC 4180 CSV with a fixed header. Parsing is deliberately forgiving: header names are
 * case-insensitive, columns may appear in any order, and only `media_type` and `tmdb_id` are
 * required. Anything else is filled from its default so a hand-made sheet can be a few columns
 * wide.
 *
 * Multi-value cells:
 * - `watched_episodes` is `S1E1@2026-10-01T10:00:00Z;S1E2` (`;` between entries, `@` before the
 *   watch time; the time may be omitted).
 * - `lists` is `Favourites;Weekend` (`;` between names, with `\;` for a literal semicolon and
 *   `\\` for a literal backslash).
 */
object CsvCodec {

    private const val MAX_TMDB_ID = 1_000_000_000
    private val POSTER_PATH = Regex("^/[\\w.-]{1,120}$")
    private val EPISODE = Regex("^[Ss](\\d{1,4})[Ee](\\d{1,4})(?:@(.+))?$")

    val HEADER: List<String> = listOf(
        "media_type",
        "tmdb_id",
        "title",
        "year",
        "status",
        "added_at",
        "last_watched_at",
        "next_season",
        "next_episode",
        "watched_episodes",
        "movie_watched_at",
        "lists",
        "poster_path",
        "exported_at",
    )

    fun encode(rows: List<CsvRow>, exportedAt: String? = null): String {
        val out = StringBuilder()
        // Excel reads UTF-8 CSV only when the BOM is present; the parser strips it again.
        out.append('\uFEFF')
        out.append(HEADER.joinToString(",")).append("\r\n")
        rows.forEach { row ->
            val cells = listOf(
                row.mediaType.wire,
                row.tmdbId.toString(),
                row.title,
                row.year?.toString().orEmpty(),
                row.status.name,
                time(row.addedAt),
                time(row.lastWatchedAt),
                row.nextEpisode?.season?.toString().orEmpty(),
                row.nextEpisode?.episode?.toString().orEmpty(),
                encodeEpisodes(row.watchedEpisodes),
                time(row.movieWatchedAt),
                encodeLists(row.lists),
                row.posterPath.orEmpty(),
                exportedAt.orEmpty(),
            )
            out.append(cells.joinToString(",") { field(it) }).append("\r\n")
        }
        return out.toString()
    }

    fun parse(text: String): CsvParse {
        val normalized = text
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        val records = readRecords(normalized)

        val headerIndex = records.indexOfFirst { record -> record.any { it.isNotBlank() } }
        if (headerIndex < 0) return CsvParse.Invalid
        val header = records[headerIndex].map { it.trim().lowercase() }
        if ("media_type" !in header || "tmdb_id" !in header) return CsvParse.Invalid

        fun index(name: String): Int = header.indexOf(name)

        val typeAt = index("media_type")
        val idAt = index("tmdb_id")
        val titleAt = index("title")
        val yearAt = index("year")
        val statusAt = index("status")
        val addedAt = index("added_at")
        val lastAt = index("last_watched_at")
        val nextSeasonAt = index("next_season")
        val nextEpisodeAt = index("next_episode")
        val episodesAt = index("watched_episodes")
        val movieAt = index("movie_watched_at")
        val listsAt = index("lists")
        val posterAt = index("poster_path")
        val exportedAt = index("exported_at")

        fun List<String>.cell(at: Int): String = if (at in indices) this[at].trim() else ""

        val rows = ArrayList<CsvRow>()
        val seen = HashSet<Pair<MediaType, Int>>()
        var exportedAtValue: String? = null

        records.drop(headerIndex + 1).forEach { record ->
            if (record.all { it.isBlank() }) return@forEach

            val mediaType = MediaType.fromWire(record.cell(typeAt).lowercase()) ?: return@forEach
            val tmdbId = record.cell(idAt).toIntOrNull()
                ?.takeIf { it in 1 until MAX_TMDB_ID }
                ?: return@forEach
            if (!seen.add(mediaType to tmdbId)) return@forEach

            val season = record.cell(nextSeasonAt).toIntOrNull()
            val episode = record.cell(nextEpisodeAt).toIntOrNull()
            val next = if (season != null && episode != null && season >= 0 && episode > 0) {
                ImportedEpisodeRef(season, episode)
            } else {
                null
            }

            if (exportedAtValue == null) {
                exportedAtValue = record.cell(exportedAt).takeIf { it.isNotBlank() }
            }

            rows += CsvRow(
                mediaType = mediaType,
                tmdbId = tmdbId,
                title = record.cell(titleAt).take(200),
                year = record.cell(yearAt).toIntOrNull()?.takeIf { it in 1800..2200 },
                posterPath = record.cell(posterAt).takeIf { POSTER_PATH.matches(it) },
                status = parseStatus(record.cell(statusAt)),
                addedAt = parseTime(record.cell(addedAt)),
                lastWatchedAt = parseTime(record.cell(lastAt)),
                nextEpisode = next,
                watchedEpisodes = decodeEpisodes(record.cell(episodesAt)),
                movieWatchedAt = parseTime(record.cell(movieAt)),
                lists = decodeLists(record.cell(listsAt)),
            )
        }

        if (rows.isEmpty()) return CsvParse.Empty
        return CsvParse.Ok(rows, exportedAtValue)
    }

    // --- Fields -------------------------------------------------------------------

    private fun field(value: String): String {
        val quote = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' } ||
            value.startsWith(" ") || value.endsWith(" ")
        return if (quote) "\"" + value.replace("\"", "\"\"") + "\"" else value
    }

    private fun time(value: Long?): String =
        value?.let { runCatching { Instant.ofEpochMilli(it).toString() }.getOrNull() }.orEmpty()

    private fun parseTime(value: String): Long? {
        if (value.isBlank()) return null
        value.toLongOrNull()?.let { return it }
        return runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
    }

    private fun parseStatus(raw: String): WatchStatus = when (raw.trim().lowercase()) {
        "watching", "rewatching" -> WatchStatus.WATCHING
        "plan_to_watch", "planned", "watchlist" -> WatchStatus.PLAN_TO_WATCH
        "paused", "on_hold" -> WatchStatus.PAUSED
        "stopped", "dropped" -> WatchStatus.STOPPED
        "completed", "complete", "watched" -> WatchStatus.COMPLETED
        else -> runCatching { WatchStatus.valueOf(raw.trim().uppercase()) }
            .getOrDefault(WatchStatus.PLAN_TO_WATCH)
    }

    private fun encodeEpisodes(episodes: List<ImportedEpisode>): String =
        episodes
            .sortedWith(compareBy({ it.season }, { it.episode }))
            .joinToString(";") { episode ->
                val base = "S${episode.season}E${episode.episode}"
                if (episode.watchedAt > 0L) "$base@${time(episode.watchedAt)}" else base
            }

    private fun decodeEpisodes(value: String): List<ImportedEpisode> {
        if (value.isBlank()) return emptyList()
        return value.split(';').mapNotNull { token ->
            val match = EPISODE.matchEntire(token.trim()) ?: return@mapNotNull null
            val season = match.groupValues[1].toIntOrNull()?.takeIf { it >= 0 } ?: return@mapNotNull null
            val episode = match.groupValues[2].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            val at = match.groupValues[3].takeIf { it.isNotBlank() }?.let(::parseTime) ?: 0L
            ImportedEpisode(season, episode, at)
        }.distinctBy { it.season to it.episode }
    }

    private fun encodeLists(lists: List<String>): String =
        lists.filter { it.isNotBlank() }
            .joinToString(";") { it.replace("\\", "\\\\").replace(";", "\\;") }

    private fun decodeLists(value: String): List<String> {
        if (value.isBlank()) return emptyList()
        val names = ArrayList<String>()
        val current = StringBuilder()
        var i = 0
        while (i < value.length) {
            val c = value[i]
            when {
                c == '\\' && i + 1 < value.length -> {
                    current.append(value[i + 1])
                    i++
                }
                c == ';' -> {
                    names += current.toString()
                    current.setLength(0)
                }
                else -> current.append(c)
            }
            i++
        }
        names += current.toString()
        return names.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    // --- Reader -------------------------------------------------------------------

    /** A small RFC 4180 reader: quoted cells may contain commas, newlines and doubled quotes. */
    private fun readRecords(text: String): List<List<String>> {
        val records = ArrayList<List<String>>()
        var record = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false

        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                when {
                    c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                        cell.append('"')
                        i++
                    }
                    c == '"' -> quoted = false
                    else -> cell.append(c)
                }
            } else {
                when (c) {
                    '"' -> quoted = true
                    ',' -> {
                        record += cell.toString()
                        cell.setLength(0)
                    }
                    '\n' -> {
                        record += cell.toString()
                        cell.setLength(0)
                        records += record
                        record = ArrayList()
                    }
                    else -> cell.append(c)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || record.isNotEmpty()) {
            record += cell.toString()
            records += record
        }
        return records
    }
}
