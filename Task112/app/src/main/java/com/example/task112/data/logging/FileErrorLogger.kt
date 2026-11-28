package com.example.task112.data.logging

import android.content.Context
import android.util.Log
import com.example.task112.data.model.ErrorLogEntry
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Persists structured error records to an internal log file and Logcat
class FileErrorLogger(context: Context) {

    private val logFile = File(context.filesDir, "network_error_journal.log")
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    @Synchronized
    fun record(
        category: String,
        httpCode: Int?,
        endpoint: String,
        attempts: Int,
        details: String
    ) {
        val timestamp = dateFormat.format(Date())
        val codePart = httpCode?.toString() ?: "N/A"
        val cleanDetails = details.replace("\n", " ").replace("|", "/")
        val line = "$timestamp|$category|$codePart|$endpoint|$attempts|$cleanDetails\n"

        Log.e("CentralErrorLogger", line.trim())
        try {
            logFile.appendText(line)
        } catch (e: Exception) {
            Log.e("CentralErrorLogger", "Failed to write log file: ${e.message}")
        }
    }

    @Synchronized
    fun readAllEntries(): List<ErrorLogEntry> {
        if (!logFile.exists()) return emptyList()
        return try {
            logFile.readLines()
                .filter { it.isNotBlank() }
                .mapNotNull { line ->
                    val parts = line.split("|")
                    if (parts.size >= 6) {
                        ErrorLogEntry(
                            timestamp = parts[0],
                            category = parts[1],
                            httpCode = parts[2].toIntOrNull(),
                            endpoint = parts[3],
                            attempts = parts[4].toIntOrNull() ?: 1,
                            details = parts[5]
                        )
                    } else {
                        null
                    }
                }
                .reversed()
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun clearLogs() {
        if (logFile.exists()) {
            logFile.writeText("")
        }
    }

    fun getFilePath(): String = logFile.absolutePath
}