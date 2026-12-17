package com.example.monitra

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

object PerizinanFormatters {

    private val idLocale = Locale("id", "ID")

    private val shortMonths = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

    private val fullMonths = arrayOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    private val daysOfWeek = arrayOf(
        "", "Ahad", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu"
    )

    private val inputPatterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "yyyy-MM-dd"
    )

    fun parseDate(raw: String?): Date? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        for (pattern in inputPatterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    if (pattern.endsWith("'Z'")) {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                }
                return sdf.parse(trimmed)
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    fun toApiDateTimeString(calendar: Calendar): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return sdf.format(calendar.time)
    }

    fun formatPickerDisplay(calendar: Calendar): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy, hh:mm a", Locale.US)
        return sdf.format(calendar.time)
    }

    fun formatListRange(startRaw: String?, endRaw: String?): String {
        val start = parseDate(startRaw)
        val end = parseDate(endRaw)
        if (start == null && end == null) {
            return listOfNotNull(startRaw, endRaw).joinToString(" – ").ifBlank { "-" }
        }
        if (start != null && end == null) {
            return formatDayShortMonthTime(start)
        }
        if (start == null && end != null) {
            return formatDayShortMonthTime(end)
        }
        val calStart = Calendar.getInstance().apply { time = start!! }
        val calEnd = Calendar.getInstance().apply { time = end!! }
        val sameDay = calStart.get(Calendar.YEAR) == calEnd.get(Calendar.YEAR) &&
            calStart.get(Calendar.DAY_OF_YEAR) == calEnd.get(Calendar.DAY_OF_YEAR)

        return if (sameDay) {
            val dayName = daysOfWeek[calStart.get(Calendar.DAY_OF_WEEK)]
            val datePart = "${calStart.get(Calendar.DAY_OF_MONTH)} ${shortMonths[calStart.get(Calendar.MONTH)]} ${calStart.get(Calendar.YEAR)}"
            val startHm = formatHm(calStart)
            val endHm = formatHm(calEnd)
            "$dayName, $datePart • $startHm – $endHm WIB"
        } else {
            "${formatDayShortMonthTime(start!!)} – ${formatDayShortMonthTime(end!!)}"
        }
    }

    fun formatDetailRange(startRaw: String?, endRaw: String?): String {
        val start = parseDate(startRaw)
        val end = parseDate(endRaw)
        if (start == null || end == null) {
            return formatListRange(startRaw, endRaw)
        }
        return "${formatDayShortMonthTime(start)} s.d.\n${formatDayShortMonthTime(end)}"
    }

    fun formatDuration(startRaw: String?, endRaw: String?, serverLabel: String?): String {
        if (!serverLabel.isNullOrBlank()) return serverLabel
        val start = parseDate(startRaw) ?: return "-"
        val end = parseDate(endRaw) ?: return "-"
        val diffMs = max(0L, end.time - start.time)

        val calStart = Calendar.getInstance().apply { time = start }
        val calEnd = Calendar.getInstance().apply { time = end }
        val startDay = Calendar.getInstance().apply {
            set(calStart.get(Calendar.YEAR), calStart.get(Calendar.MONTH), calStart.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endDay = Calendar.getInstance().apply {
            set(calEnd.get(Calendar.YEAR), calEnd.get(Calendar.MONTH), calEnd.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nights = ((endDay.timeInMillis - startDay.timeInMillis) / (24L * 60 * 60 * 1000)).toInt()
        if (nights >= 1) {
            val days = nights + 1
            return "$days Hari ($nights Malam)"
        }
        val totalMinutes = (diffMs / (60 * 1000)).toInt()
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "$hours Jam $mins Menit"
            hours > 0 -> "$hours Jam"
            else -> "$mins Menit"
        }
    }

    fun formatFullDateTime(raw: String?): String {
        val date = parseDate(raw) ?: return raw ?: "-"
        val cal = Calendar.getInstance().apply { time = date }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = fullMonths[cal.get(Calendar.MONTH)]
        val year = cal.get(Calendar.YEAR)
        return "$day $month $year, ${formatHm(cal)} WIB"
    }

    fun formatJenisTitle(jenis: String?): String {
        return when (jenis?.lowercase(idLocale)) {
            "pulang" -> "Izin Pulang"
            "sakit" -> "Izin Sakit"
            "keluar" -> "Izin Keluar"
            else -> {
                val clean = jenis?.trim().orEmpty()
                if (clean.isBlank()) "Izin" else "Izin ${clean.replaceFirstChar { it.uppercase() }}"
            }
        }
    }

    fun normalizeStatus(status: String?): String {
        return when (status?.lowercase(idLocale)) {
            "pending", "menunggu" -> "menunggu"
            "approved", "disetujui" -> "disetujui"
            "rejected", "ditolak" -> "ditolak"
            "cancelled", "canceled", "dibatalkan" -> "dibatalkan"
            else -> "menunggu"
        }
    }

    fun formatStatusLabel(status: String?): String {
        return when (normalizeStatus(status)) {
            "disetujui" -> "Disetujui"
            "ditolak" -> "Ditolak"
            "dibatalkan" -> "Dibatalkan"
            else -> "Menunggu"
        }
    }

    private fun formatDayShortMonthTime(date: Date): String {
        val cal = Calendar.getInstance().apply { time = date }
        val dayName = daysOfWeek[cal.get(Calendar.DAY_OF_WEEK)]
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = shortMonths[cal.get(Calendar.MONTH)]
        val year = cal.get(Calendar.YEAR)
        return "$dayName, $day $month $year (${formatHm(cal)} WIB)"
    }

    private fun formatHm(cal: Calendar): String {
        return String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }
}
