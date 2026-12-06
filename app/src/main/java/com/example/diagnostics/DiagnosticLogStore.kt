package com.example.diagnostics

import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogSeverity { INFO, WARN, ERROR }

data class DiagnosticLogEntry(
    val timestamp: String,
    val severity: LogSeverity,
    val tag: String,
    val message: String
)

class DiagnosticLogStore(private val context: Context) {

    private val lock = Any()
    private val dateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val diagDir: File by lazy {
        File(context.filesDir, "diagnostics").apply { mkdirs() }
    }
    private val sessionLogFile: File by lazy { File(diagDir, "session.log") }
    private val crashFile: File by lazy { File(diagDir, "last_crash.txt") }

    private val _entries = MutableStateFlow<List<DiagnosticLogEntry>>(emptyList())
    val entries: StateFlow<List<DiagnosticLogEntry>> = _entries.asStateFlow()

    private val _lastCrashReport = MutableStateFlow<String?>(null)
    val lastCrashReport: StateFlow<String?> = _lastCrashReport.asStateFlow()

    init {
        loadExisting()
    }

    private fun loadExisting() {
        synchronized(lock) {
            if (crashFile.exists()) {
                _lastCrashReport.value = runCatching { crashFile.readText() }.getOrNull()
            }
            if (sessionLogFile.exists()) {
                val lines = runCatching { sessionLogFile.readLines().takeLast(200) }.getOrDefault(emptyList())
                _entries.value = lines.mapNotNull { parseLine(it) }
            }
        }
    }

    fun installUncaughtExceptionHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            recordCrash(thread, throwable)
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun log(severity: LogSeverity, tag: String, message: String) {
        val ts = synchronized(lock) { dateFormat.format(Date()) }
        val entry = DiagnosticLogEntry(ts, severity, tag, message)
        synchronized(lock) {
            val updated = (_entries.value + entry).takeLast(300)
            _entries.value = updated
            runCatching {
                sessionLogFile.appendText("$ts|${severity.name}|$tag|$message\n")
            }
        }
    }

    fun info(tag: String, message: String) = log(LogSeverity.INFO, tag, message)
    fun warn(tag: String, message: String) = log(LogSeverity.WARN, tag, message)
    fun error(tag: String, message: String) = log(LogSeverity.ERROR, tag, message)

    fun clearSessionLogs() {
        synchronized(lock) {
            _entries.value = emptyList()
            runCatching { sessionLogFile.writeText("") }
        }
        info("Diagnostics", "Session diagnostic buffer cleared.")
    }

    fun clearLastCrashReport() {
        synchronized(lock) {
            _lastCrashReport.value = null
            runCatching { if (crashFile.exists()) crashFile.delete() }
        }
    }

    fun buildExportDump(): String {
        val sb = StringBuilder()
        sb.appendLine("=== THE MEDIUM EVOLVED DIAGNOSTIC REPORT ===")
        sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
        sb.appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        sb.appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
        sb.appendLine()
        _lastCrashReport.value?.let {
            sb.appendLine("--- LAST CRASH TRACE ---")
            sb.appendLine(it)
            sb.appendLine()
        }
        sb.appendLine("--- SESSION LOGS ---")
        _entries.value.forEach {
            sb.appendLine("[${it.timestamp}] [${it.severity}] [${it.tag}] ${it.message}")
        }
        return sb.toString()
    }

    private fun recordCrash(thread: Thread, throwable: Throwable) {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val report = buildString {
            appendLine("Timestamp: ${Date()}")
            appendLine("Thread: ${thread.name}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} | SDK ${Build.VERSION.SDK_INT}")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine()
            appendLine(sw.toString())
        }
        runCatching { crashFile.writeText(report) }
    }

    private fun parseLine(line: String): DiagnosticLogEntry? {
        val parts = line.split("|", limit = 4)
        if (parts.size < 4) return null
        val sev = runCatching { LogSeverity.valueOf(parts[1]) }.getOrDefault(LogSeverity.INFO)
        return DiagnosticLogEntry(parts[0], sev, parts[2], parts[3])
    }
}
