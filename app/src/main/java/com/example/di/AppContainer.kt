package com.example.di

import android.content.Context
import com.example.data.local.AppPreferences
import com.example.data.local.OttDatabase
import com.example.data.remote.ContentRepository
import com.example.data.remote.FirebaseContentRepository
import com.example.data.repository.UserDataRepository

/**
 * Manual dependency container keeping lifecycle-safe singletons without annotation-processing DI.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: OttDatabase by lazy { OttDatabase.getInstance(appContext) }
    val preferences: AppPreferences by lazy { AppPreferences(appContext) }
    val contentRepository: ContentRepository by lazy { FirebaseContentRepository(appContext) }
    val userDataRepository: UserDataRepository by lazy {
        UserDataRepository(
            myListDao = database.myListDao(),
            watchHistoryDao = database.watchHistoryDao(),
        )
    }

    fun start() {
        contentRepository.startListening()
    }

    fun stop() {
        contentRepository.stopListening()
    }
}
