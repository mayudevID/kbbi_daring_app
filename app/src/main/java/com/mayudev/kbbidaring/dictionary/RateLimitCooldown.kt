package com.mayudev.kbbidaring.dictionary

import java.text.SimpleDateFormat
import java.text.ParseException
import java.util.Locale
import java.util.TimeZone

/**
 * Menyimpan cooldown bersama setelah API memberi respons HTTP 429.
 *
 * Waktu monotonic dipakai untuk menghitung sisa jeda agar perubahan jam sistem
 * tidak mengubah deadline yang sudah dibuat. Jam dinding hanya dipakai untuk
 * mengubah bentuk tanggal HTTP pada header Retry-After menjadi durasi.
 * Sinkronisasi melindungi pembacaan dan penulisan deadline antar-pemanggil
 * dalam instance ini; state tidak disimpan melewati proses.
 *
 * @property monotonicMillis Sumber waktu monoton yang dapat diganti saat test.
 * @property wallClockMillis Sumber epoch untuk parsing tanggal HTTP.
 */
class RateLimitCooldown(
    private val monotonicMillis: () -> Long = { System.nanoTime() / 1_000_000L },
    private val wallClockMillis: () -> Long = { System.currentTimeMillis() }
) {
    /** Deadline monotonic untuk cooldown aktif atau nol bila tidak ada jeda. */
    private var deadlineMillis = 0L

    /** Menghitung sisa jeda dengan pembulatan ke atas dalam detik. */
    @Synchronized
    fun remainingSeconds(): Long {
        val remaining = deadlineMillis - monotonicMillis()
        return if (remaining <= 0L) 0L else (remaining + 999L) / 1_000L
    }

    /**
     * Mencatat jeda dari Retry-After; header yang tidak dapat dibaca memakai
     * default 60 detik dan nilai dibatasi maksimal 24 jam.
     *
     * @param retryAfterHeader Nilai header HTTP atau `null` jika tidak ada.
     */
    @Synchronized
    fun record(retryAfterHeader: String?) {
        val durationSeconds = parseRetryAfterSeconds(retryAfterHeader, wallClockMillis()) ?: DEFAULT_COOLDOWN_SECONDS
        val safeDuration = durationSeconds.coerceIn(1L, MAX_COOLDOWN_SECONDS)
        deadlineMillis = monotonicMillis() + safeDuration * 1_000L
    }

    /** Namespace konstanta cooldown dan parser header yang tidak memerlukan instance. */
    companion object {
        /** Kumpulan konstanta dan parser header yang tidak memerlukan instance cooldown. */
        /** Jeda fallback saat server tidak memberi nilai Retry-After yang valid. */
        const val DEFAULT_COOLDOWN_SECONDS = 60L
        /** Batas atas durasi yang diterima dari header server. */
        private const val MAX_COOLDOWN_SECONDS = 24L * 60L * 60L

        /**
         * Membaca Retry-After sebagai jumlah detik atau tanggal HTTP GMT.
         * Nilai kosong, tidak valid, atau tanggal yang sudah lewat menghasilkan
         * `null`; durasi tanggal yang masih berlaku dibulatkan ke atas.
         *
         * @param value Nilai header Retry-After.
         * @param nowEpochMillis Waktu saat parsing dalam epoch milidetik.
         * @return Durasi positif dalam detik, atau `null` bila tidak dapat dipakai.
         */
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
    }
}
