package com.mowtiie.mesgard.data.local

import android.content.Context
import com.mowtiie.mesgard.data.local.security.deleteLocalFiles
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal interface LocalDataEraser {
    suspend fun eraseAll()
}

internal class RoomLocalDataEraser @Inject constructor(
    private val database: MesgardDatabase,
    @ApplicationContext private val context: Context,
) : LocalDataEraser {
    override suspend fun eraseAll() = withContext(Dispatchers.IO) {
        database.clearAllTables()
        deleteLocalFiles(context)
    }
}
