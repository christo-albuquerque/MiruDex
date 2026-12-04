package app.mirudex.model

/**
 * The four states a tracked title can be in. Rewatch states are deliberately absent until rewatch
 * is built; adding them later is an enum change, not a schema change.
 */
enum class WatchStatus {
    WATCHING,
    PLAN_TO_WATCH,
    PAUSED,
    COMPLETED,
}
