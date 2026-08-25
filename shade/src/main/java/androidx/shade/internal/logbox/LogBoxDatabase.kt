package androidx.shade.internal.logbox

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [LogBoxEntity::class], version = 1, exportSchema = false)
internal abstract class LogBoxDatabase : RoomDatabase() {
    abstract fun logBoxDao(): LogBoxDao

    companion object {
        private const val DATABASE_NAME = "androidx.shade.logbox"

        @Volatile
        private var instance: LogBoxDatabase? = null

        fun get(context: Context): LogBoxDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LogBoxDatabase::class.java,
                    DATABASE_NAME,
                )
                    .openHelperFactory(NoBackupOpenHelperFactory)
                    .build()
                    .also { instance = it }
            }
        }
    }
}