package life.league.challenge.kotlin.domain.usecase

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import life.league.challenge.kotlin.domain.model.Post
import life.league.challenge.kotlin.domain.repository.PostRepository
import life.league.challenge.kotlin.util.Result

/**
 * Use case that retrieves the list of posts.
 * Follows Single Responsibility Principle — one job only.
 * Decouples the ViewModel from repository implementation details.
 */
class GetPostsUseCase @Inject constructor(private val repository: PostRepository) {
    operator fun invoke(): Flow<Result<List<Post>>> = repository.getPostsStream()
}
