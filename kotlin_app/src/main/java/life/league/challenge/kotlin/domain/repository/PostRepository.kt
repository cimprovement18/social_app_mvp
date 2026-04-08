package life.league.challenge.kotlin.domain.repository

import kotlinx.coroutines.flow.Flow
import life.league.challenge.kotlin.domain.model.Post
import life.league.challenge.kotlin.util.Result

interface PostRepository {
    fun getPostsStream(): Flow<Result<List<Post>>>
}
