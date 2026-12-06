package com.example

import android.app.Application
import com.example.data.AppSettingsRepository
import com.example.diagnostics.DiagnosticLogStore

class MediumApplication : Application() {

    lateinit var settingsRepository: AppSettingsRepository
        private set

    lateinit var logStore: DiagnosticLogStore
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = AppSettingsRepository(applicationContext)
        logStore = DiagnosticLogStore(applicationContext)
        logStore.installUncaughtExceptionHandler()
        logStore.info("Boot", "The Medium Evolved initialized (Phase 1 Inspector & Launcher Host)")
    }
}
