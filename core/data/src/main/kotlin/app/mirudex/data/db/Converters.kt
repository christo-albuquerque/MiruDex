package app.mirudex.data.db

import androidx.room.TypeConverter
import app.mirudex.model.CastMember
import app.mirudex.model.Genre
import app.mirudex.model.MediaType
import app.mirudex.model.WatchAvailability
import app.mirudex.model.WatchProvider
import app.mirudex.model.WatchStatus

/**
 * Stores enums as their stable wire/name values so the schema is readable in a raw query.
 *
 * Genres and cast are small lists; they are stored as delimited text rather than JSON so the
 * database module needs no serialization plugin and the column stays greppable.
 */
class Converters {

    @TypeConverter
    fun mediaTypeToString(value: MediaType): String = value.wire

    @TypeConverter
    fun stringToMediaType(value: String): MediaType =
        MediaType.fromWire(value) ?: MediaType.MOVIE

    @TypeConverter
    fun watchStatusToString(value: WatchStatus): String = value.name

    @TypeConverter
    fun stringToWatchStatus(value: String): WatchStatus = WatchStatus.valueOf(value)

    @TypeConverter
    fun genresToString(value: List<Genre>): String =
        value.joinToString(RECORD) { "${it.id}$FIELD${it.name}" }

    @TypeConverter
    fun stringToGenres(value: String): List<Genre> {
        if (value.isEmpty()) return emptyList()
        return value.split(RECORD).mapNotNull { row ->
            val parts = row.split(FIELD, limit = 2)
            val id = parts.firstOrNull()?.toIntOrNull() ?: return@mapNotNull null
            Genre(id, parts.getOrElse(1) { "" })
        }
    }

    @TypeConverter
    fun castToString(value: List<CastMember>): String = value.joinToString(RECORD) {
        listOf(
            it.id.toString(),
            it.name,
            it.character.orEmpty(),
            it.profilePath.orEmpty(),
        ).joinToString(FIELD)
    }

    @TypeConverter
    fun stringToCast(value: String): List<CastMember> {
        if (value.isEmpty()) return emptyList()
        return value.split(RECORD).mapNotNull { row ->
            val parts = row.split(FIELD)
            val id = parts.firstOrNull()?.toIntOrNull() ?: return@mapNotNull null
            CastMember(
                id = id,
                name = parts.getOrElse(1) { "" },
                character = parts.getOrElse(2) { "" }.ifBlank { null },
                profilePath = parts.getOrElse(3) { "" }.ifBlank { null },
            )
        }
    }

    @TypeConverter
    fun availabilityToString(value: WatchAvailability?): String? {
        if (value == null) return null
        val rows = buildList {
            value.flatrate.forEach { add(encode("flatrate", it)) }
            value.rent.forEach { add(encode("rent", it)) }
            value.buy.forEach { add(encode("buy", it)) }
        }
        return listOf(value.link.orEmpty()).plus(rows).joinToString(RECORD)
    }

    @TypeConverter
    fun stringToAvailability(value: String?): WatchAvailability? {
        if (value.isNullOrEmpty()) return null
        val parts = value.split(RECORD)
        val link = parts.firstOrNull()?.ifBlank { null }
        val flatrate = mutableListOf<WatchProvider>()
        val rent = mutableListOf<WatchProvider>()
        val buy = mutableListOf<WatchProvider>()
        parts.drop(1).forEach { row ->
            val fields = row.split(FIELD)
            val provider = WatchProvider(
                id = fields.getOrNull(1)?.toIntOrNull() ?: return@forEach,
                name = fields.getOrNull(2).orEmpty(),
                logoPath = fields.getOrNull(3)?.ifBlank { null },
            )
            when (fields.firstOrNull()) {
                "flatrate" -> flatrate += provider
                "rent" -> rent += provider
                "buy" -> buy += provider
            }
        }
        return WatchAvailability(link, flatrate, rent, buy)
    }

    private fun encode(kind: String, provider: WatchProvider): String = listOf(
        kind,
        provider.id.toString(),
        provider.name,
        provider.logoPath.orEmpty(),
    ).joinToString(FIELD)

    private companion object {
        const val RECORD = "\u001F"
        const val FIELD = "\u001E"
    }
}
