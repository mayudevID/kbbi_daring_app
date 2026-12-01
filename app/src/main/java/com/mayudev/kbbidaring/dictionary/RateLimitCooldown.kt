package com.mayudev.kbbidaring.dictionary

import java.text.SimpleDateFormat
import java.text.ParseException
import java.util.Locale
import java.util.TimeZone

class RateLimitCooldown(
    private val monotonicMillis: () -> Long = { System.nanoTime() / 1_000_000L },
    private val wallClockMillis: () -> Long = { System.currentTimeMillis() }
) {
    private var deadlineMillis = 0L

    @Synchronized
    fun remainingSeconds(): Long {
        val remaining = deadlineMillis - monotonicMillis()
        return if (remaining <= 0L) 0L else (remaining + 999L) / 1_000L
    }

    @Synchronized
    fun record(retryAfterHeader: String?) {
        val durationSeconds = parseRetryAfterSeconds(retryAfterHeader, wallClockMillis()) ?: DEFAULT_COOLDOWN_SECONDS
        val safeDuration = durationSeconds.coerceIn(1L, MAX_COOLDOWN_SECONDS)
        deadlineMillis = monotonicMillis() + safeDuration * 1_000L
    }

    companion object {
        const val DEFAULT_COOLDOWN_SECONDS = 60L
        private const val MAX_COOLDOWN_SECONDS = 24L * 60L * 60L

        fun parseRetryAfterSeconds(value: String?, nowEpochMillis: Long): Long? {
            val header = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            header.toLongOrNull()?.let { return it.takeIf { seconds -> seconds > 0L } }

            return try {
                val format = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US).apply {
                    isLenient = false
                    timeZone = TimeZone.getTimeZone("GMT")
                }
                val date = format.parse(header) ?: return null
                val difference = date.time - nowEpochMillis
                if (difference <= 0L) null else (difference + 999L) / 1_000L
            } catch (_: ParseException) {
                null
            }
        }

        val shared = RateLimitCooldown()
    }
}
