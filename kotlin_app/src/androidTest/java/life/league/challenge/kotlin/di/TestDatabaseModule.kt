package life.league.challenge.kotlin.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton
import life.league.challenge.kotlin.data.local.dao.PostDao
import life.league.challenge.kotlin.data.local.db.AppDatabase

/**
 * Replaces [DatabaseModule] in tests with an in-memory Room database.
 * In-memory DB:
 *  - Never persists to disk — tests are isolated and repeatable.
 *  - Auto-cleared between tests (each test gets a fresh DB via recreating the module).
 */
@Module
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [DatabaseModule::class],
)
object TestDatabaseModule {

    @Provides
    @Singleton
    fun provideInMemoryDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries() // OK for tests — avoids coroutine complexity in DAOs
            .build()

    @Provides
    fun providePostDao(db: AppDatabase): PostDao = db.postDao()
}
