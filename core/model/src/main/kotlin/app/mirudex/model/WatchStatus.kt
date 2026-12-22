package app.mirudex.model

/**
 * The five states a tracked title can be in. Rewatch states are deliberately absent until rewatch
 * is built; adding them later is an enum change, not a schema change.
 *
 * [PLAN_TO_WATCH] is where a newly added title starts. [WATCHING] and [COMPLETED] follow the
 * watched set; [PAUSED] and [STOPPED] are only ever chosen by hand and are kept out of Continue
 * Watching until the user marks something again.
 */
enum class WatchStatus {
    WATCHING,
    PLAN_TO_WATCH,
    PAUSED,
    STOPPED,
    COMPLETED,
}
