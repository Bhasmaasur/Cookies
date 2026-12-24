package app.cookies.browser.updates

import java.util.concurrent.TimeUnit

/** All timestamps are local to the installation. A clock change must not silence checks indefinitely. */
internal object UpdateTiming {
    private val day = TimeUnit.DAYS.toMillis(1)
    private val retry = TimeUnit.HOURS.toMillis(1)

    private fun remaining(at: Long, duration: Long, now: Long): Long =
        if (at <= 0L || at > now) 0L else (duration - (now - at)).coerceAtLeast(0L)

    fun fresh(lastSuccess: Long, now: Long) = remaining(lastSuccess, day, now) > 0L

    fun untilCheck(lastSuccess: Long, lastAttempt: Long, now: Long) =
        maxOf(remaining(lastSuccess, day, now), remaining(lastAttempt, retry, now))

    fun untilReminder(version: String, deferredVersion: String, deferredAt: Long, now: Long) =
        if (version == deferredVersion) remaining(deferredAt, day, now) else 0L
}
