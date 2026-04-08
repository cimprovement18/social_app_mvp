package life.league.challenge.kotlin.data.remote

import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import life.league.challenge.kotlin.BuildConfig
import life.league.challenge.kotlin.data.local.dao.PostDao
import life.league.challenge.kotlin.data.local.datastore.SessionDataStore
import life.league.challenge.kotlin.data.local.entity.PostEntity
import life.league.challenge.kotlin.data.remote.api.LeagueApi
import life.league.challenge.kotlin.data.remote.api.buildBasicAuthHeader
import life.league.challenge.kotlin.domain.NetworkMonitor
import life.league.challenge.kotlin.domain.model.Author
import life.league.challenge.kotlin.domain.model.Post
import life.league.challenge.kotlin.domain.repository.PostRepository
import life.league.challenge.kotlin.util.Constants
import life.league.challenge.kotlin.util.Result
import retrofit2.HttpException

/** Number of posts inserted into Room per batch during a progressive cache fill. */
private const val INSERT_CHUNK_SIZE = 20

class PostRepositoryImpl @Inject constructor(
    private val api: LeagueApi,
    private val postDao: PostDao,
    private val sessionDataStore: SessionDataStore,
    private val networkMonitor: NetworkMonitor, // ← added
) : PostRepository {

    override fun getPostsStream(): Flow<Result<List<Post>>> = flow {
        emit(Result.Loading)

        // ── Step 1: Show cached data immediately while network is in-flight ──
        val cached = postDao.observeAll().first()
        if (cached.isNotEmpty()) {
            emit(Result.Success(cached.map { it.toDomain() }))
        }

        // ── Step 2: Skip network entirely when offline ────────────────────────
        val isOnline = networkMonitor.isOnline.first()
        if (!isOnline) {
            if (cached.isEmpty()) {
                // Scenario 3: offline + no cached data → full-screen offline error
                emit(Result.Error(OfflineException("No internet connection")))
            }
            // Scenario 2: offline + cached data already emitted above → done
            return@flow
        }

        // ── Step 3: Attempt login (if needed) then fetch fresh data ──────────
        val apiKey = try {
            resolveApiKey()
        } catch (e: Exception) {
            // Scenario 5: login failed — surface a login-specific error.
            if (cached.isNotEmpty()) {
                emit(Result.PartialSuccess(cached.map { it.toDomain() }, LoginException(e.message)))
            } else {
                emit(Result.Error(LoginException(e.message)))
            }
            return@flow
        }

        // ── Step 4: Fetch posts (login succeeded) ─────────────────────────────
        try {
            fetchAndCache(apiKey)
            val fresh = postDao.observeAll().first()
            if (fresh.isEmpty()) {
                // Scenario 4: API returned empty list — show no-data screen.
                emit(Result.Success(emptyList()))
            } else {
                // Scenario 1: Online, data fetched successfully.
                emit(Result.Success(fresh.map { it.toDomain() }))
            }
        } catch (e: HttpException) {
            if (e.code() == 401) {
                // Token expired — clear key, re-login, retry once.
                sessionDataStore.clearApiKey()
                try {
                    val freshKey = login()
                    fetchAndCache(freshKey)
                    val fresh = postDao.observeAll().first()
                    emit(Result.Success(fresh.map { it.toDomain() }))
                } catch (retryException: Exception) {
                    emitPostFetchError(cached, retryException)
                }
            } else {
                emitPostFetchError(cached, e)
            }
        } catch (e: Exception) {
            emitPostFetchError(cached, e)
        }
    }

    /**
     * Emits the correct result when a post fetch fails after successful login.
     * Scenario 6: cached data exists → PartialSuccess (show stale + footer banner).
     * Scenario 7: no cached data     → Error (show no-data screen + retry).
     */
    private suspend fun FlowCollector<Result<List<Post>>>.emitPostFetchError(
        cached: List<PostEntity>,
        exception: Exception,
    ) {
        if (cached.isNotEmpty()) {
            emit(Result.PartialSuccess(cached.map { it.toDomain() }, PostFetchException(exception.message)))
        } else {
            emit(Result.Error(PostFetchException(exception.message)))
        }
    }

    private suspend fun resolveApiKey(): String = sessionDataStore.getApiKey() ?: login()

    private suspend fun login(): String {
        val authHeader = buildBasicAuthHeader(BuildConfig.LOGIN_USER, BuildConfig.LOGIN_PASS)
        val account = api.login(authHeader)
        val apiKey = requireNotNull(account.apiKey) { "API key was null after login" }
        sessionDataStore.saveApiKey(apiKey)
        return apiKey
    }

    private suspend fun fetchAndCache(apiKey: String): Unit = coroutineScope {
        val postsDeferred = async { api.getPosts(apiKey) }
        val usersDeferred = async { api.getUsers(apiKey) }

        val postDtos = postsDeferred.await()
        val usersMap = usersDeferred.await().associateBy { it.id }

        val allEntities = postDtos.mapIndexed { index, postDto ->
            val user = usersMap[postDto.userId]
            PostEntity(
                id = postDto.id,
                userId = postDto.userId,
                title = postDto.title,
                body = postDto.body,
                userName = user?.username ?: Constants.UNKNOWN_USER,
                userFullName = user?.name ?: Constants.UNKNOWN_FULLNAME,
                avatarUrl = user?.avatar ?: "",
                sortIndex = index,
            )
        }

        val chunks = allEntities.chunked(INSERT_CHUNK_SIZE)
        chunks.firstOrNull()?.let { postDao.insertAll(it) }
        postDao.replaceAll(allEntities)
    }

    private fun PostEntity.toDomain() = Post(
        id = id,
        userId = userId,
        title = title,
        body = body,
        author = Author(
            id = userId,
            fullName = userFullName,
            username = userName,
            avatarUrl = avatarUrl,
        ),
    )
}

// ── Typed exceptions so the UI can show targeted messages ────────────────────

/** Thrown when the device is offline and no cached data is available. */
class OfflineException(message: String?) : Exception(message ?: "No internet connection")

/** Thrown when /login fails — lets the UI show a login-specific error banner. */
class LoginException(message: String?) : Exception(message ?: "Login failed")

/** Thrown when /posts or /users fails after successful login. */
class PostFetchException(message: String?) : Exception(message ?: "Failed to load posts")

// Helper alias so the flow builder can call emit inside a private fun
private typealias FlowCollector<T> = kotlinx.coroutines.flow.FlowCollector<T>
