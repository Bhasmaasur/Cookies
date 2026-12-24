package app.cookies.browser.updates

import java.util.concurrent.TimeUnit

/** Foreground polling is independent of the version-specific Later reminder. */
internal object UpdateTiming {
    private val day = TimeUnit.DAYS.toMillis(1)
    const val POLL_MS = 60_000L
    const val RESUME_GAP_MS = 10_000L

    private fun remaining(at: Long, duration: Long, now: Long): Long =
        if (at <= 0L || at > now) 0L else (duration - (now - at)).coerceAtLeast(0L)

    fun fresh(lastSuccess: Long, now: Long) = remaining(lastSuccess, day, now) > 0L

    fun untilCheck(lastSuccess: Long, lastAttempt: Long, now: Long,
                   foregroundAt: Long = 0L, retryAfter: Long = 0L): Long {
        // Reopening checks immediately, except rapid app switches and failed requests.
        val reopened = foregroundAt > lastSuccess && lastAttempt <= lastSuccess
        val gap = if (reopened) RESUME_GAP_MS else POLL_MS
        val cooldown = if (retryAfter > now && retryAfter - now <= day) retryAfter - now else 0L
        return maxOf(cooldown, remaining(lastSuccess, gap, now), remaining(lastAttempt, gap, now))
    }

    fun untilReminder(version: String, deferredVersion: String, deferredAt: Long, now: Long) =
        if (version == deferredVersion) remaining(deferredAt, day, now) else 0L
}
