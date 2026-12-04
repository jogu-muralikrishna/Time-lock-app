package com.timelock.app

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object TimePinHelper {

    /**
     * Returns the 4-digit dynamic PIN matching the current clock time.
     * Example: at 12:01 -> "1201".
     * In 12-hour mode, 00:05 becomes "1205" and 13:05 becomes "0105".
     */
    fun getCurrentTimePin(
        use24Hour: Boolean,
        calendar: Calendar = Calendar.getInstance()
    ): String {
        val hour = if (use24Hour) {
            calendar.get(Calendar.HOUR_OF_DAY)
        } else {
            val h = calendar.get(Calendar.HOUR)
            if (h == 0) 12 else h
        }
        val minute = calendar.get(Calendar.MINUTE)
        return String.format(Locale.US, "%02d%02d", hour, minute)
    }

    fun getFormattedClock(
        use24Hour: Boolean,
        calendar: Calendar = Calendar.getInstance()
    ): String {
        val pattern = if (use24Hour) "HH:mm:ss" else "hh:mm:ss a"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(calendar.time)
    }

    fun getFormattedDate(calendar: Calendar = Calendar.getInstance()): String {
        return SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(calendar.time)
    }
}
