package app.mirudex.model

/** Why a network-backed screen has nothing to show. The UI turns these into copy and actions. */
enum class LoadError {
    NoKey,
    InvalidKey,
    Offline,
    RateLimited,
    NotFound,
    Server,
}
