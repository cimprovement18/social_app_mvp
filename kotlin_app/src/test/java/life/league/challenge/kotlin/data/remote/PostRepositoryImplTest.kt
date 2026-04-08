package life.league.challenge.kotlin.data.remote

import app.cash.turbine.test
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import life.league.challenge.kotlin.data.local.dao.PostDao
import life.league.challenge.kotlin.data.local.datastore.SessionDataStore
import life.league.challenge.kotlin.data.local.entity.PostEntity
import life.league.challenge.kotlin.data.remote.api.LeagueApi
import life.league.challenge.kotlin.data.remote.dto.AccountDto
import life.league.challenge.kotlin.data.remote.dto.PostDto
import life.league.challenge.kotlin.data.remote.dto.UserDto
import life.league.challenge.kotlin.domain.NetworkMonitor
import life.league.challenge.kotlin.util.Result
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import retrofit2.HttpException
import retrofit2.Response

class PostRepositoryImplTest {

    private lateinit var api: LeagueApi
    private lateinit var postDao: PostDao
    private lateinit var sessionDataStore: SessionDataStore
    private lateinit var networkMonitor: NetworkMonitor
    private lateinit var repository: PostRepositoryImpl

    private val fakePosts = listOf(PostDto(id = 1, userId = 1, title = "T", body = "B"))
    private val fakeUsers = listOf(
        UserDto(id = 1, name = "John", username = "johnd", email = "j@b.com", avatar = ""),
    )
    private val fakeEntities = listOf(
        PostEntity(id = 1, userId = 1, title = "T", body = "B", userName = "johnd", userFullName = "John", avatarUrl = "", sortIndex = 0),
    )

    private val emptyFlow get() = flowOf(emptyList<PostEntity>())
    private val populatedFlow get() = flowOf(fakeEntities)

    @Before
    fun setup() {
        api = mock()
        postDao = mock()
        sessionDataStore = mock()
        networkMonitor = mock()
        // Default to online so existing tests are unaffected
        whenever(networkMonitor.isOnline).thenReturn(flowOf(true))
        repository = PostRepositoryImpl(api, postDao, sessionDataStore, networkMonitor)
    }

    private fun stubDaoEmptyThenPopulated() {
        whenever(postDao.observeAll())
            .thenReturn(emptyFlow)
            .thenReturn(populatedFlow)
    }

    // ── Scenario 1: skips login when key is cached ────────────────────────────

    @Test
    fun `skips login when valid API key is cached in DataStore`() = runTest {
        stubDaoEmptyThenPopulated()
        whenever(sessionDataStore.getApiKey()).thenReturn("cached-key")
        whenever(api.getPosts("cached-key")).thenReturn(fakePosts)
        whenever(api.getUsers("cached-key")).thenReturn(fakeUsers)

        repository.getPostsStream().test {
            assertTrue(awaitItem() is Result.Loading)
            val result = awaitItem() as Result.Success
            assertEquals(1, result.data.size)
            awaitComplete()
        }

        verify(api, never()).login(any())
    }

    @Test
    fun `calls login and saves key when DataStore has no cached key`() = runTest {
        stubDaoEmptyThenPopulated()
        whenever(sessionDataStore.getApiKey()).thenReturn(null)
        whenever(api.login(any())).thenReturn(AccountDto(apiKey = "new-key"))
        whenever(api.getPosts("new-key")).thenReturn(fakePosts)
        whenever(api.getUsers("new-key")).thenReturn(fakeUsers)

        repository.getPostsStream().test {
            assertTrue(awaitItem() is Result.Loading)
            assertTrue(awaitItem() is Result.Success)
            awaitComplete()
        }

        verify(api).login(any())
        verify(sessionDataStore).saveApiKey("new-key")
    }

    // ── Scenario 5: login fails ───────────────────────────────────────────────

    @Test
    fun `scenario5 - login fails with no cached data emits Error with LoginException`() = runTest {
        whenever(postDao.observeAll()).thenReturn(emptyFlow)
        whenever(sessionDataStore.getApiKey()).thenReturn(null)
        whenever(api.login(any())).thenThrow(RuntimeException("Unauthorized"))

        repository.getPostsStream().test {
            assertTrue(awaitItem() is Result.Loading)
            val error = awaitItem() as Result.Error
            assertTrue(error.exception is LoginException)
            awaitComplete()
        }
    }

    @Test
    fun `scenario5b - login fails with cached data emits PartialSuccess with LoginException`() = runTest {
        whenever(postDao.observeAll()).thenReturn(populatedFlow)
        whenever(sessionDataStore.getApiKey()).thenReturn(null)
        whenever(api.login(any())).thenThrow(RuntimeException("Unauthorized"))

        repository.getPostsStream().test {
            assertTrue(awaitItem() is Result.Loading)
            val cached = awaitItem() as Result.Success // cached emit
            assertEquals(1, cached.data.size)
            val partial = awaitItem() as Result.PartialSuccess
            assertEquals(1, partial.data.size)
            assertTrue(partial.exception is LoginException)
            awaitComplete()
        }
    }

    // ── Scenario 6 & 7: post fetch fails ─────────────────────────────────────

    @Test
    fun `scenario7 - post fetch fails with no cached data emits Error with PostFetchException`() = runTest {
        whenever(postDao.observeAll()).thenReturn(emptyFlow)
        whenever(sessionDataStore.getApiKey()).thenReturn("cached-key")
        whenever(api.getPosts("cached-key")).thenThrow(RuntimeException("timeout"))
        whenever(api.getUsers("cached-key")).thenReturn(fakeUsers)

        repository.getPostsStream().test {
            assertTrue(awaitItem() is Result.Loading)
            val error = awaitItem() as Result.Error
            assertTrue(error.exception is PostFetchException)
            awaitComplete()
        }
    }

    @Test
    fun `scenario6 - post fetch fails with cached data emits PartialSuccess with PostFetchException`() = runTest {
        whenever(postDao.observeAll()).thenReturn(populatedFlow)
        whenever(sessionDataStore.getApiKey()).thenReturn("cached-key")
        whenever(api.getPosts("cached-key")).thenThrow(RuntimeException("timeout"))
        whenever(api.getUsers("cached-key")).thenReturn(fakeUsers)

        repository.getPostsStream().test {
            assertTrue(awaitItem() is Result.Loading)
            val cached = awaitItem() as Result.Success // cached emit
            assertEquals(1, cached.data.size)
            val partial = awaitItem() as Result.PartialSuccess
            assertEquals(1, partial.data.size)
            assertTrue(partial.exception is PostFetchException)
            awaitComplete()
        }
    }

    // ── 401 token expiry ──────────────────────────────────────────────────────

    @Test
    fun `clears key and re-logins when stored key returns 401`() = runTest {
        whenever(postDao.observeAll())
            .thenReturn(emptyFlow)
            .thenReturn(emptyFlow)
            .thenReturn(populatedFlow)
        val http401 = HttpException(Response.error<Any>(401, "Unauthorized".toResponseBody()))
        whenever(sessionDataStore.getApiKey()).thenReturn("expired-key")
        whenever(api.getPosts("expired-key")).thenThrow(http401)
        whenever(api.login(any())).thenReturn(AccountDto(apiKey = "fresh-key"))
        whenever(api.getPosts("fresh-key")).thenReturn(fakePosts)
        whenever(api.getUsers("fresh-key")).thenReturn(fakeUsers)

        repository.getPostsStream().test {
            assertTrue(awaitItem() is Result.Loading)
            assertTrue(awaitItem() is Result.Success)
            awaitComplete()
        }

        verify(sessionDataStore).clearApiKey()
        verify(sessionDataStore).saveApiKey("fresh-key")
    }

    // ── Offline scenarios ─────────────────────────────────────────────────────

    @Test
    fun `offline with cached data emits Success from cache and skips network`() = runTest {
        whenever(networkMonitor.isOnline).thenReturn(flowOf(false))
        whenever(postDao.observeAll()).thenReturn(populatedFlow)

        repository.getPostsStream().test {
            assertTrue(awaitItem() is Result.Loading)
            val result = awaitItem() as Result.Success
            assertEquals(1, result.data.size)
            awaitComplete()
        }

        verify(api, never()).login(any())
        verify(api, never()).getPosts(any())
    }

    @Test
    fun `offline with no cached data emits Error with OfflineException`() = runTest {
        whenever(networkMonitor.isOnline).thenReturn(flowOf(false))
        whenever(postDao.observeAll()).thenReturn(emptyFlow)

        repository.getPostsStream().test {
            assertTrue(awaitItem() is Result.Loading)
            val error = awaitItem() as Result.Error
            assertTrue(error.exception is OfflineException)
            awaitComplete()
        }

        verify(api, never()).login(any())
        verify(api, never()).getPosts(any())
    }
}
