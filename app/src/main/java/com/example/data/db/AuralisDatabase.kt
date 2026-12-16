package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        TrackStatsEntity::class,
        EqTemplateEntity::class,
        CustomThemeEntity::class,
        LyricsEntity::class,
        VideoProgressEntity::class,
        AudioProfileEntity::class,
        ScannedSourceEntity::class,
        QueueHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AuralisDatabase : RoomDatabase() {
    abstract fun dao(): AuralisDao

    companion object {
        fun build(context: Context): AuralisDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AuralisDatabase::class.java,
                "auralis_local.db"
            ).fallbackToDestructiveMigration(dropAllTables = false).build()
    }
}
