package life.league.challenge.kotlin.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import life.league.challenge.kotlin.data.local.dao.PostDao
import life.league.challenge.kotlin.data.local.entity.PostEntity

@Database(
    entities = [PostEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun postDao(): PostDao
}
