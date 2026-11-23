package com.astronomyradar.app.ui

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast

object CalendarExportHelper {
    fun exportToCalendar(
        context: Context,
        title: String,
        description: String,
        startEpochMillis: Long,
        endEpochMillis: Long = startEpochMillis + 30 * 60 * 1000L,
        location: String? = null
    ) {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.Events.DESCRIPTION, description)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startEpochMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endEpochMillis)
            if (!location.isNullOrBlank()) {
                putExtra(CalendarContract.Events.EVENT_LOCATION, location)
            }
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "找不到可用的系統行事曆應用程式", Toast.LENGTH_SHORT).show()
        }
    }
}
