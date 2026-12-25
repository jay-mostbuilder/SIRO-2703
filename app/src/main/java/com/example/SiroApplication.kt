package com.example

import android.app.Application
import android.content.Intent
import android.os.Build
import android.os.Process
import android.util.Log
import com.google.firebase.FirebaseApp
import kotlin.system.exitProcess

class SiroApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Ensure FirebaseApp initializes safely without crashing the process on startup
        runCatching {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
        }.onFailure { err ->
            Log.e(TAG, "Firebase initialization warning: ${err.message}", err)
        }

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val report = buildCrashReport(thread, throwable)
                Log.e(TAG, report)

                val lastCrashFile = java.io.File(filesDir, LAST_CRASH_FILE)
                val now = System.currentTimeMillis()
                val lastTs = runCatching { lastCrashFile.readText().trim().toLong() }.getOrDefault(0L)
                // Guard against infinite crash-restart loops within 4 seconds
                if (now - lastTs > 4_000L) {
                    runCatching { lastCrashFile.writeText(now.toString()) }
                    val intent = Intent(this, CrashReportActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TASK or
                                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                        )
                        putExtra(CrashReportActivity.EXTRA_REPORT, report)
                    }
                    startActivity(intent)
                    Process.killProcess(Process.myPid())
                    exitProcess(10)
                }
            } catch (handlerErr: Throwable) {
                Log.e(TAG, "Failed to launch CrashReportActivity", handlerErr)
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun buildCrashReport(thread: Thread, throwable: Throwable): String {
        val stack = Log.getStackTraceString(throwable).take(8_000)
        return buildString {
            appendLine("SIRO-2703 Startup / Runtime Diagnostic")
            appendLine("Device : ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Thread : ${thread.name}")
            appendLine("Error  : ${throwable::class.java.name}: ${throwable.message.orEmpty()}")
            appendLine()
            appendLine("Stack Trace:")
            append(stack)
        }
    }

    companion object {
        private const val TAG = "SIRO2703Crash"
        private const val LAST_CRASH_FILE = "last_crash_ts.txt"
    }
}
