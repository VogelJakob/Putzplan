package io.github.vogeljakob.turnus.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PlanEntity::class, AreaEntity::class, TaskEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class TurnusDatabase : RoomDatabase() {

    abstract fun dao(): TurnusDao

    companion object {
        @Volatile
        private var instance: TurnusDatabase? = null

        fun get(context: Context): TurnusDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TurnusDatabase::class.java,
                    "turnus.db",
                ).build().also { instance = it }
            }
    }
}
