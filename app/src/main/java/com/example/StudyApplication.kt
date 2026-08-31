package com.example

import android.app.Application
import com.example.data.datastore.StudyPreferences
import com.example.data.db.AppDatabase
import com.example.data.repository.StudyRepository

class StudyApplication : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var preferences: StudyPreferences
        private set

    lateinit var repository: StudyRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        database = AppDatabase.getDatabase(this)
        preferences = StudyPreferences(this)
        repository = StudyRepository(this, database.studySessionDao(), database.blockedAppDao(), preferences)
    }

    companion object {
        lateinit var instance: StudyApplication
            private set
    }
}
