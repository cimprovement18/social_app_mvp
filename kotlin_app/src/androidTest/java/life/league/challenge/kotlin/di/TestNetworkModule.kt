package life.league.challenge.kotlin.di

import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import life.league.challenge.kotlin.data.remote.api.LeagueApi
import life.league.challenge.kotlin.data.remote.dto.AccountDto
import life.league.challenge.kotlin.data.remote.dto.PostDto
import life.league.challenge.kotlin.data.remote.dto.UserDto
import life.league.challenge.kotlin.domain.NetworkMonitor

@Module
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [NetworkModule::class, NetworkMonitorModule::class],
)
object TestNetworkModule {

    @Provides
    @Singleton
    fun provideFakeLeagueApi(): FakeLeagueApi = FakeLeagueApi()

    @Provides
    @Singleton
    fun provideLeagueApi(fake: FakeLeagueApi): LeagueApi = fake

    @Provides
    @Singleton
    fun provideFakeNetworkMonitor(): FakeNetworkMonitor = FakeNetworkMonitor(initiallyOnline = true)

    @Provides
    @Singleton
    fun provideNetworkMonitor(fake: FakeNetworkMonitor): NetworkMonitor = fake
}

/** Deterministic fake API — controllable failure flags per endpoint. */
class FakeLeagueApi : LeagueApi {

    var shouldFailLogin = false
    var shouldFailPosts = false
    var returnEmptyPosts = false

    override suspend fun login(credentials: String): AccountDto {
        if (shouldFailLogin) throw RuntimeException("Login failed (fake)")
        return AccountDto(apiKey = "test-api-key")
    }

    override suspend fun getPosts(apiKey: String): List<PostDto> {
        check(apiKey == "test-api-key") { "Wrong API key in fake: $apiKey" }
        if (shouldFailPosts) throw RuntimeException("Posts failed (fake)")
        if (returnEmptyPosts) return emptyList()
        return listOf(
            PostDto(id = 1, userId = 1, title = "Title One", body = "Body one"),
            PostDto(id = 2, userId = 1, title = "Title Two", body = "Body two"),
            PostDto(id = 3, userId = 2, title = "Title Three", body = "Body three"),
        )
    }

    override suspend fun getUsers(apiKey: String): List<UserDto> {
        check(apiKey == "test-api-key") { "Wrong API key in fake: $apiKey" }
        return listOf(
            UserDto(id = 1, name = "Leanne Graham", username = "bret", email = "a@b.com", avatar = "https://i.pravatar.cc/150?u=1"),
            UserDto(id = 2, name = "Ervin Howell", username = "antonette", email = "c@d.com", avatar = "https://i.pravatar.cc/150?u=2"),
        )
    }

    fun reset() {
        shouldFailLogin = false
        shouldFailPosts = false
        returnEmptyPosts = false
    }
}

/**
 * Controllable [NetworkMonitor] for tests.
 * Call [setOnline] to simulate connectivity changes.
 */
class FakeNetworkMonitor(initiallyOnline: Boolean = true) : NetworkMonitor {
    private val _isOnline = MutableStateFlow(initiallyOnline)
    override val isOnline: Flow<Boolean> = _isOnline

    fun setOnline(online: Boolean) {
        _isOnline.value = online
    }
}
