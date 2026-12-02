package app.mirudex.tmdb

import app.mirudex.model.LoadError

/** A network call that either produced a model or a reason it did not. */
sealed interface TmdbResult<out T> {
    data class Success<T>(val value: T) : TmdbResult<T>

    data class Failure(
        val error: LoadError,
        val message: String? = null,
    ) : TmdbResult<Nothing>

    companion object {
        fun <T> failure(error: LoadError, message: String? = null): TmdbResult<T> =
            Failure(error, message)
    }
}

fun <T> TmdbResult<T>.valueOrNull(): T? = (this as? TmdbResult.Success)?.value

fun TmdbResult<*>.errorOrNull(): LoadError? = (this as? TmdbResult.Failure)?.error

inline fun <T, R> TmdbResult<T>.map(transform: (T) -> R): TmdbResult<R> = when (this) {
    is TmdbResult.Success -> TmdbResult.Success(transform(value))
    is TmdbResult.Failure -> this
}
