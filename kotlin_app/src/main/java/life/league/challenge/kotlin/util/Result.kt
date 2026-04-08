package life.league.challenge.kotlin.util

sealed class Result<out T> {
    data object Loading : Result<Nothing>()
    data class Success<T>(val data: T) : Result<T>()
    data class Error(val exception: Throwable) : Result<Nothing>() {
        val message: String? get() = exception.message
    }

    /**
     * Emitted when we have stale cached data to show but the network refresh
     * failed. The UI can display the cached content with a non-blocking footer
     * error banner and a Retry button.
     */
    data class PartialSuccess<T>(val data: T, val exception: Throwable) : Result<T>() {
        val errorMessage: String? get() = exception.message
    }
}
