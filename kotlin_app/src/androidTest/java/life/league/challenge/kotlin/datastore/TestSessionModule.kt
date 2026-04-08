package life.league.challenge.kotlin.datastore

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton
import life.league.challenge.kotlin.data.local.datastore.SessionDataStore
import life.league.challenge.kotlin.di.SessionModule

@Module
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [SessionModule::class],
)
object TestSessionModule {

    @Provides
    @Singleton
    fun provideFakeSessionDataStore(@ApplicationContext context: Context): SessionDataStore = SessionDataStore(context)
}
