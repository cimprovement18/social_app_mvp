package life.league.challenge.kotlin.presentation.posts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import life.league.challenge.kotlin.data.remote.LoginException
import life.league.challenge.kotlin.data.remote.OfflineException
import life.league.challenge.kotlin.domain.NetworkMonitor
import life.league.challenge.kotlin.domain.model.Post
import life.league.challenge.kotlin.domain.usecase.GetPostsUseCase
import life.league.challenge.kotlin.util.Result

data class PostsUiState(
    val isLoading: Boolean = false,
    val posts: List<Post> = emptyList(),
    // Full-screen blocking error (no cached data available)
    val fullScreenError: FullScreenError? = null,
    // Non-blocking footer banner error (cached data is shown underneath)
    val footerError: FooterError? = null,
    val isOffline: Boolean = false,
)

/** Errors that replace the entire content area. */
sealed class FullScreenError {
    /** Scenario 3: offline + no cached data */
    object Offline : FullScreenError()

    /** Scenario 4: API returned empty list */
    object NoData : FullScreenError()

    /** Scenario 5: login failed, no cached data */
    data class LoginFailed(val message: String?) : FullScreenError()

    /** Scenario 7: post fetch failed, no cached data */
    data class PostFetchFailed(val message: String?) : FullScreenError()
}

/** Errors shown as a non-blocking footer while cached posts are still visible. */
sealed class FooterError {
    /** Scenario 5: login failed but cached data is shown */
    data class LoginFailed(val message: String?) : FooterError()

    /** Scenario 6: post fetch failed but cached data is shown */
    data class PostFetchFailed(val message: String?) : FooterError()
}

@HiltViewModel
class PostsViewModel @Inject constructor(
    private val getPostsUseCase: GetPostsUseCase,
    private val networkMonitor: NetworkMonitor,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PostsUiState())
    val uiState: StateFlow<PostsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        observeConnectivity()
    }

    fun retry() = loadPosts()

    private fun observeConnectivity() {
        networkMonitor.isOnline
            .onEach { online ->
                _uiState.update { it.copy(isOffline = !online) }
                // Always cancel the current job and reload on any connectivity change.
                // When online  → fetches fresh data from network.
                // When offline → repository serves cache or emits OfflineException.
                // Only reload when transitioning from offline → online
                loadPosts()
            }
            .launchIn(viewModelScope)
    }

    /** Launches a posts fetch flow and updates UI state */
    private fun loadPosts() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            getPostsUseCase().collect { result ->
                _uiState.update { currentState ->
                    mapResultToUiState(currentState, result)
                }
            }
        }
    }

    /** Maps repository Result to UI state */
    private fun mapResultToUiState(
        currentState: PostsUiState,
        result: Result<List<Post>>
    ): PostsUiState = when (result) {
        is Result.Loading -> currentState.copy(
            isLoading = true,
            fullScreenError = null,
            footerError = null
        )

        is Result.Success -> currentState.copy(
            isLoading = false,
            posts = result.data,
            fullScreenError = if (result.data.isEmpty()) FullScreenError.NoData else null,
            footerError = null
        )

        is Result.PartialSuccess -> currentState.copy(
            isLoading = false,
            posts = result.data,
            fullScreenError = null,
            footerError = result.exception.toFooterError()
        )

        is Result.Error -> currentState.copy(
            isLoading = false,
            posts = currentState.posts, // keep old posts
            fullScreenError = result.exception.toFullScreenError(),
            footerError = null
        )
    }


    /** Converts exceptions to footer error banners */
    private fun Throwable.toFooterError(): FooterError =
        when (this) {
            is LoginException -> FooterError.LoginFailed(message)
            else -> FooterError.PostFetchFailed(message)
        }

    /** Converts exceptions to full screen errors */
    private fun Throwable.toFullScreenError(): FullScreenError =
        when (this) {
            is OfflineException -> FullScreenError.Offline
            is LoginException -> FullScreenError.LoginFailed(message)
            else -> FullScreenError.PostFetchFailed(message)
        }
}
