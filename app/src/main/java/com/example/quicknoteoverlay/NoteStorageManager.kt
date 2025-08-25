package com.example.quicknoteoverlay

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

data class NoteEntry(val timestampIso: String, val text: String)

object NoteStorageManager {
    private const val PREFS_NAME = "QuickNotePrefs"
    private const val KEY_LIVE = "live_text"
    private const val FILE_LIVE = "quicknote.txt"
    private const val FILE_LOG = "notes_log.csv" // CSV: timestampISO,"escaped text"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Live autosave (scratch) mirror
    fun saveLiveText(context: Context, text: String) {
        prefs(context).edit().putString(KEY_LIVE, text).apply()
        try {
            context.openFileOutput(FILE_LIVE, Context.MODE_PRIVATE).use { fos ->
                fos.write(text.toByteArray())
            }
        } catch (_: Exception) {}
    }
    fun clearLiveText(context: Context) {
        // Clear SharedPreferences live text
        prefs(context).edit().remove(KEY_LIVE).apply()
        // Clear the live file
        try {
            context.openFileOutput(FILE_LIVE, Context.MODE_PRIVATE).use { fos ->
                fos.write(ByteArray(0))
            }
        } catch (_: Exception) {}
    }

    fun getCurrentText(context: Context): String {
        try {
            context.openFileInput(FILE_LIVE).use { fis ->
                return fis.bufferedReader().readText()
            }
        } catch (_: Exception) {}
        return prefs(context).getString(KEY_LIVE, "") ?: ""
    }

    // Append a note row on explicit Save
    fun appendSavedNote(context: Context, text: String) {
        val ts = DateTimeFormatter.ISO_INSTANT.format(Instant.now().atZone(ZoneOffset.UTC))
        val escaped = csvEscape(text)
        try {
            context.openFileOutput(FILE_LOG, Context.MODE_APPEND).use { fos ->
                fos.write("$ts,$escaped\n".toByteArray())
            }
        } catch (_: Exception) {}
    }

    // Read all notes from CSV log (latest first)
    fun loadAllNotes(context: Context): List<NoteEntry> {
        val file = File(context.filesDir, FILE_LOG)
        if (!file.exists()) return emptyList()
        val out = mutableListOf(NoteEntry("", ""))
        out.clear()
        try {
            file.bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    val parsed = parseCsvLine(line)
                    if (parsed != null) out.add(parsed)
                }
            }
        } catch (_: Exception) {}
        return out.asReversed() // latest at top
    }

    // Export current text to a user-chosen Uri via SAF
    fun exportToUri(context: Context, uri: Uri): Boolean {
        return try {
            val text = getCurrentText(context)
            context.contentResolver.openFileDescriptor(uri, "w")?.use { pfd ->
                FileOutputStream(pfd.fileDescriptor).use { stream ->
                    stream.write(text.toByteArray())
                    stream.flush()
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    // Share helper: get file path (debugging/optional)
    fun liveFilePath(context: Context): String =
        File(context.filesDir, FILE_LIVE).absolutePath

    fun logFilePath(context: Context): String =
        File(context.filesDir, FILE_LOG).absolutePath

    // --- CSV helpers ---

    // Escape text for a single CSV cell
    private fun csvEscape(text: String): String {
        val needsQuotes = text.contains('"') || text.contains(',') || text.contains('\n') || text.contains('\r')
        val escaped = text.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }

    // Very small CSV parser for format: timestampISO,cell
    private fun parseCsvLine(line: String): NoteEntry? {
        // Find first comma separating timestamp and text
        val comma = line.indexOf(',')
        if (comma <= 0) return null
        val ts = line.substring(0, comma).trim()
        var cell = line.substring(comma + 1)

        // If quoted, unescape
        cell = cell.trim()
        if (cell.startsWith("\"") && cell.endsWith("\"") && cell.length >= 2) {
            val inner = cell.substring(1, cell.length - 1)
            return NoteEntry(ts, inner.replace("\"\"", "\""))
        }
        return NoteEntry(ts, cell)
    }
}
