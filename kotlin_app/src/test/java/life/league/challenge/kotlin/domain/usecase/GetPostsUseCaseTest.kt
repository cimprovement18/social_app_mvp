package life.league.challenge.kotlin.domain.usecase

import app.cash.turbine.test
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import life.league.challenge.kotlin.domain.model.Author
import life.league.challenge.kotlin.domain.model.Post
import life.league.challenge.kotlin.domain.repository.PostRepository
import life.league.challenge.kotlin.util.Result
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class GetPostsUseCaseTest {

    private lateinit var repository: PostRepository
    private lateinit var useCase: GetPostsUseCase

    private val fakePosts = listOf(
        Post(
            id = 1,
            userId = 1,
            title = "Test Title",
            body = "Test body",
            author = Author(id = 1, fullName = "John Doe", username = "johnd", avatarUrl = ""),
        ),
    )

    @Before
    fun setup() {
        repository = mock()
        useCase = GetPostsUseCase(repository)
    }

    @Test
    fun `invoke emits Loading then Success from repository`() = runTest {
        whenever(repository.getPostsStream()).thenReturn(
            flowOf(Result.Loading, Result.Success(fakePosts)),
        )

        useCase().test {
            assertTrue(awaitItem() is Result.Loading)
            val success = awaitItem()
            assertTrue(success is Result.Success)
            assertEquals(fakePosts, (success as Result.Success).data)
            awaitComplete()
        }

        verify(repository).getPostsStream()
    }

    @Test
    fun `invoke emits Error when repository fails`() = runTest {
        val error = RuntimeException("Network error")
        whenever(repository.getPostsStream()).thenReturn(
            flowOf(Result.Loading, Result.Error(error)),
        )

        useCase().test {
            assertTrue(awaitItem() is Result.Loading)
            val errorResult = awaitItem()
            assertTrue(errorResult is Result.Error)
            assertEquals("Network error", (errorResult as Result.Error).message)
            awaitComplete()
        }
    }

    @Test
    fun `invoke delegates directly to repository — no transformation`() = runTest {
        val flow = flowOf(Result.Success(fakePosts))
        whenever(repository.getPostsStream()).thenReturn(flow)

        // The use case should not transform data, just pass through
        useCase().test {
            val result = awaitItem() as Result.Success
            assertEquals(1, result.data.size)
            assertEquals("Test Title", result.data[0].title)
            awaitComplete()
        }
    }
}
