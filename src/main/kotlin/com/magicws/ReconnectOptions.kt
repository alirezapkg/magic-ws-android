package com.magicws

/**
 * Backoff configuration for automatic reconnection.
 *
 * The delay before attempt *n* is `min(initialDelay * multiplier^n, maxDelay)`.
 */
class ReconnectOptions {
    /** Maximum attempts before giving up (ignored when [forever] is true). */
    var maxAttempts: Int = 5

    /** Delay before the first retry, in seconds. */
    var initialDelaySeconds: Float = 0.5f

    /** Upper bound on the delay between attempts, in seconds. */
    var maxDelaySeconds: Float = 10f

    /** Factor applied to the delay after each attempt. */
    var backoffMultiplier: Float = 2f

    /** Retry indefinitely instead of stopping after [maxAttempts]. */
    var forever: Boolean = false
}