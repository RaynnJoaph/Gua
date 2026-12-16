package com.gua.app.core.storage

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [LocalMessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class GuaDatabase : RoomDatabase() {
    abstract fun messageDao(): LocalMessageDao

    companion object {
        fun create(context: Context): GuaDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                GuaDatabase::class.java,
                "gua_local.db"
            ).build()
    }
}
