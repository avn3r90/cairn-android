package com.cairn.meshcore

import android.app.Application
import com.cairn.meshcore.data.local.AppDatabase
import com.cairn.meshcore.data.local.SettingsDataStore
import com.cairn.meshcore.data.session.RadioSessionManager

class CoreFieldApp : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var settingsDataStore: SettingsDataStore
        private set
    lateinit var sessionManager: RadioSessionManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        settingsDataStore = SettingsDataStore(this)
        sessionManager = RadioSessionManager(this, database, settingsDataStore)
    }
}
