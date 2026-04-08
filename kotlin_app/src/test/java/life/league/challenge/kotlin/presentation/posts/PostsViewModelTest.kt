package life.league.challenge.kotlin.presentation.posts

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import app.cash.turbine.test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import life.league.challenge.kotlin.data.remote.LoginException
import life.league.challenge.kotlin.data.remote.OfflineException
import life.league.challenge.kotlin.data.remote.PostFetchException
import life.league.challenge.kotlin.domain.NetworkMonitor
import life.league.challenge.kotlin.domain.model.Author
import life.league.challenge.kotlin.domain.model.Post
import life.league.challenge.kotlin.domain.usecase.GetPostsUseCase
import life.league.challenge.kotlin.util.Result
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class PostsViewModelTest {

    @get:Rule
    val instantTaskRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var getPostsUseCase: GetPostsUseCase
    private lateinit var networkMonitor: NetworkMonitor
    private lateinit var viewModel: PostsViewModel

    private val onlineFlow = MutableStateFlow(true)

    private val fakePosts = listOf(
        Post(id = 1, userId = 1, title = "Title 1", body = "Body 1", author = Author(1, "John Doe", "johnd", "")),
        Post(id = 2, userId = 2, title = "Title 2", body = "Body 2", author = Author(2, "Jane Doe", "janed", "")),
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        getPostsUseCase = mock()
        networkMonitor = mock()
        whenever(networkMonitor.isOnline).thenReturn(onlineFlow)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ── Scenario 1: Online, success ───────────────────────────────────────────

    @Test
    fun `scenario1 - success result shows posts and clears all errors`() = runTest {
        whenever(getPostsUseCase()).thenReturn(flowOf(Result.Loading, Result.Success(fakePosts)))

        viewModel = PostsViewModel(getPostsUseCase, networkMonitor)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertFalse(state.isLoading)
            assertEquals(2, state.posts.size)
            assertEquals("Title 1", state.posts[0].title)
            assertNull(state.fullScreenError)
            assertNull(state.footerError)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `loading state - isLoading is true while Result Loading is active`() = runTest {
        whenever(getPostsUseCase()).thenReturn(flowOf(Result.Loading))
        onlineFlow.value = true

        viewModel = PostsViewModel(getPostsUseCase, networkMonitor)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertTrue(state.isLoading)
            assertTrue(state.posts.isEmpty())
            assertNull(state.fullScreenError)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ── Scenario 3: Offline, no cached data ──────────────────────────────────

    @Test
    fun `scenario3 - offline with no cached data shows isOffline true and Offline full-screen error`() = runTest {
        // Repository short-circuits when offline and emits OfflineException via Result.Error
        whenever(getPostsUseCase()).thenReturn(
            flowOf(Result.Error(OfflineException("No internet connection"))),
        )
        onlineFlow.value = false

        viewModel = PostsViewModel(getPostsUseCase, networkMonitor)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertTrue(state.isOffline)
            assertTrue(state.posts.isEmpty())
            assertTrue(state.fullScreenError is FullScreenError.Offline)
            assertFalse(state.isLoading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `online state - isOffline is false and no offline error shown`() = runTest {
        whenever(getPostsUseCase()).thenReturn(flowOf(Result.Loading))
        onlineFlow.value = true

        viewModel = PostsViewModel(getPostsUseCase, networkMonitor)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertFalse(state.isOffline)
            assertNull(state.fullScreenError)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `coming back online after being offline triggers a fresh load`() = runTest {
        whenever(getPostsUseCase()).thenReturn(flowOf(Result.Success(fakePosts)))

        // Start online — triggers 1st loadPosts()
        viewModel = PostsViewModel(getPostsUseCase, networkMonitor)
        testDispatcher.scheduler.advanceUntilIdle()

        // Go offline — triggers 2nd loadPosts()
        onlineFlow.value = false
        testDispatcher.scheduler.advanceUntilIdle()

        // Come back online — triggers 3rd loadPosts()
        onlineFlow.value = true
        testDispatcher.scheduler.advanceUntilIdle()

        verify(getPostsUseCase, times(3)).invoke()
    }

    // ── Scenario 4: Empty API response ───────────────────────────────────────

    @Test
    fun `scenario4 - empty success shows NoData full-screen error`() = runTest {
        whenever(getPostsUseCase()).thenReturn(flowOf(Result.Success(emptyList())))

        viewModel = PostsViewModel(getPostsUseCase, networkMonitor)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertTrue(state.posts.isEmpty())
            assertTrue(state.fullScreenError is FullScreenError.NoData)
            assertNull(state.footerError)
            assertFalse(state.isLoading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ── Scenario 5: Login failed, no cached data ──────────────────────────────

    @Test
    fun `scenario5 - login error with no data shows LoginFailed full-screen error`() = runTest {
        whenever(getPostsUseCase()).thenReturn(
            flowOf(Result.Error(LoginException("Unauthorized"))),
        )

        viewModel = PostsViewModel(getPostsUseCase, networkMonitor)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertTrue(state.fullScreenError is FullScreenError.LoginFailed)
            assertNull(state.footerError)
            assertTrue(state.posts.isEmpty())
            assertFalse(state.isLoading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ── Scenario 5b: Login failed, cached data exists ─────────────────────────

    @Test
    fun `scenario5b - login error with cached data shows LoginFailed footer error and keeps posts`() = runTest {
        whenever(getPostsUseCase()).thenReturn(
            flowOf(Result.PartialSuccess(fakePosts, LoginException("Unauthorized"))),
        )

        viewModel = PostsViewModel(getPostsUseCase, networkMonitor)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertEquals(2, state.posts.size)
            assertNull(state.fullScreenError)
            assertTrue(state.footerError is FooterError.LoginFailed)
            assertFalse(state.isLoading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ── Scenario 6: Posts fetch failed, cached data exists ───────────────────

    @Test
    fun `scenario6 - post fetch error with cached data shows PostFetchFailed footer error and keeps posts`() = runTest {
        whenever(getPostsUseCase()).thenReturn(
            flowOf(Result.PartialSuccess(fakePosts, PostFetchException("timeout"))),
        )

        viewModel = PostsViewModel(getPostsUseCase, networkMonitor)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertEquals(2, state.posts.size)
            assertNull(state.fullScreenError)
            assertTrue(state.footerError is FooterError.PostFetchFailed)
            assertFalse(state.isLoading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ── Scenario 7: Posts fetch failed, no cached data ────────────────────────

    @Test
    fun `scenario7 - post fetch error with no data shows PostFetchFailed full-screen error`() = runTest {
        whenever(getPostsUseCase()).thenReturn(
            flowOf(Result.Error(PostFetchException("timeout"))),
        )

        viewModel = PostsViewModel(getPostsUseCase, networkMonitor)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertTrue(state.fullScreenError is FullScreenError.PostFetchFailed)
            assertNull(state.footerError)
            assertTrue(state.posts.isEmpty())
            assertFalse(state.isLoading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ── Retry ─────────────────────────────────────────────────────────────────

    @Test
    fun `retry after error clears error and reloads posts successfully`() = runTest {
        whenever(getPostsUseCase())
            .thenReturn(flowOf(Result.Error(PostFetchException("timeout"))))
            .thenReturn(flowOf(Result.Success(fakePosts)))

        viewModel = PostsViewModel(getPostsUseCase, networkMonitor)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.retry()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertNull(state.fullScreenError)
            assertNull(state.footerError)
            assertEquals(2, state.posts.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `retry calls use case a second time`() = runTest {
        whenever(getPostsUseCase()).thenReturn(flowOf(Result.Success(fakePosts)))

        viewModel = PostsViewModel(getPostsUseCase, networkMonitor)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.retry()
        testDispatcher.scheduler.advanceUntilIdle()

        verify(getPostsUseCase, times(2)).invoke()
    }
}
