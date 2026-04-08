package life.league.challenge.kotlin.presentation.posts

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import life.league.challenge.kotlin.HiltTestActivity
import life.league.challenge.kotlin.data.local.dao.PostDao
import life.league.challenge.kotlin.data.local.datastore.SessionDataStore
import life.league.challenge.kotlin.data.local.entity.PostEntity
import life.league.challenge.kotlin.di.FakeLeagueApi
import life.league.challenge.kotlin.di.FakeNetworkMonitor
import life.league.challenge.kotlin.ui.OfflineBannerTestTags
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI tests covering all 7 network/data scenarios.
 *
 * Each test calls setContent once only — cached data scenarios pre-seed
 * the DB directly via [PostDao] instead of launching the screen twice.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class PostsScreenTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<HiltTestActivity>()

    @Inject lateinit var fakeApi: FakeLeagueApi

    @Inject lateinit var fakeNetworkMonitor: FakeNetworkMonitor

    @Inject lateinit var sessionDataStore: SessionDataStore

    @Inject lateinit var postDao: PostDao

    @Before
    fun setUp() {
        hiltRule.inject()
        runBlocking {
            sessionDataStore.clearApiKey()
            postDao.replaceAll(emptyList())
        }
    }

    @After
    fun tearDown() {
        fakeApi.reset()
        fakeNetworkMonitor.setOnline(true)
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private fun hasTestTag(tag: String) = androidx.compose.ui.test.hasTestTag(tag)

    /** Seeds Room with 3 posts so the screen starts with cached data. */
    private fun seedCache() = runBlocking {
        postDao.replaceAll(
            listOf(
                PostEntity(id = 1, userId = 1, title = "Title One", body = "Body one", userName = "bret", userFullName = "Leanne Graham", avatarUrl = "", sortIndex = 0),
                PostEntity(id = 2, userId = 1, title = "Title Two", body = "Body two", userName = "bret", userFullName = "Leanne Graham", avatarUrl = "", sortIndex = 1),
                PostEntity(id = 3, userId = 2, title = "Title Three", body = "Body three", userName = "antonette", userFullName = "Ervin Howell", avatarUrl = "", sortIndex = 2),
            ),
        )
    }

    // ── Scenario 1: Online, API succeeds ─────────────────────────────────────

    @Test
    fun scenario1_online_apiSucceeds_showsPostList() {
        composeRule.setContent { PostsScreen() }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.POST_LIST))
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(PostsTestTags.POST_LIST).assertIsDisplayed()
        composeRule.onNodeWithText("Title One").assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_ERROR).assertDoesNotExist()
        composeRule.onNodeWithTag(PostsTestTags.FOOTER_ERROR_BANNER).assertDoesNotExist()
    }

    @Test
    fun loadingIndicator_isShownOnInitialLoad() {
        composeRule.setContent { PostsScreen() }
        composeRule.onNodeWithTag(PostsTestTags.LOADING_INDICATOR).assertIsDisplayed()
    }

    // ── Scenario 2: Offline, cached data exists ───────────────────────────────

    @Test
    fun scenario2_offline_withCachedData_showsPostsAndOfflineBanner() {
        seedCache()
        fakeNetworkMonitor.setOnline(false)

        composeRule.setContent { PostsScreen() }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(OfflineBannerTestTags.BANNER))
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(OfflineBannerTestTags.BANNER).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.POST_LIST).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_ERROR).assertDoesNotExist()
    }

    // ── Scenario 3: Offline, no cached data ──────────────────────────────────

    @Test
    fun scenario3_offline_noCachedData_showsOfflineFullScreenError() {
        fakeNetworkMonitor.setOnline(false)

        composeRule.setContent { PostsScreen() }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.FULL_SCREEN_ERROR))
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(OfflineBannerTestTags.BANNER).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_ERROR).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.POST_LIST).assertDoesNotExist()
        // No retry button for offline full-screen — user must restore connectivity
        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_RETRY).assertDoesNotExist()
    }

    // ── Scenario 4: Online, API returns empty list ────────────────────────────

    @Test
    fun scenario4_online_emptyApiResponse_showsNoDataScreen() {
        fakeApi.returnEmptyPosts = true

        composeRule.setContent { PostsScreen() }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.FULL_SCREEN_ERROR))
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_ERROR).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.NO_DATA_REFRESH).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.POST_LIST).assertDoesNotExist()
    }

    @Test
    fun scenario4_noDataRefreshButton_triggersReload() {
        fakeApi.returnEmptyPosts = true
        composeRule.setContent { PostsScreen() }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.NO_DATA_REFRESH))
                .fetchSemanticsNodes().isNotEmpty()
        }

        fakeApi.returnEmptyPosts = false
        composeRule.onNodeWithTag(PostsTestTags.NO_DATA_REFRESH).performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.POST_LIST))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(PostsTestTags.POST_LIST).assertIsDisplayed()
    }

    // ── Scenario 5: Login fails ───────────────────────────────────────────────

    @Test
    fun scenario5_loginFailed_noCachedData_showsLoginFullScreenError() {
        fakeApi.shouldFailLogin = true

        composeRule.setContent { PostsScreen() }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.FULL_SCREEN_ERROR))
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_ERROR).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_RETRY).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.POST_LIST).assertDoesNotExist()
        composeRule.onNodeWithTag(PostsTestTags.FOOTER_ERROR_BANNER).assertDoesNotExist()
    }

    @Test
    fun scenario5_loginFailed_withCachedData_showsFooterErrorAndPosts() {
        // Pre-seed DB directly — no second setContent needed
        seedCache()
        fakeApi.shouldFailLogin = true

        composeRule.setContent { PostsScreen() }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.FOOTER_ERROR_BANNER))
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(PostsTestTags.POST_LIST).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.FOOTER_ERROR_BANNER).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.FOOTER_RETRY).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_ERROR).assertDoesNotExist()
    }

    @Test
    fun scenario5_retryAfterLoginFail_reloadsSuccessfully() {
        fakeApi.shouldFailLogin = true
        composeRule.setContent { PostsScreen() }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.FULL_SCREEN_RETRY))
                .fetchSemanticsNodes().isNotEmpty()
        }

        fakeApi.shouldFailLogin = false
        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_RETRY).performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.POST_LIST))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(PostsTestTags.POST_LIST).assertIsDisplayed()
    }

    // ── Scenario 6: Login succeeds, posts fetch fails, cached data exists ─────

    @Test
    fun scenario6_postsFailed_withCachedData_showsFooterBannerAndPosts() {
        // Pre-seed DB directly — no second setContent needed
        seedCache()
        fakeApi.shouldFailPosts = true

        composeRule.setContent { PostsScreen() }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.FOOTER_ERROR_BANNER))
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(PostsTestTags.POST_LIST).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.FOOTER_ERROR_BANNER).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.FOOTER_RETRY).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_ERROR).assertDoesNotExist()
    }

    @Test
    fun scenario6_footerRetry_reloadsSuccessfully() {
        seedCache()
        fakeApi.shouldFailPosts = true

        composeRule.setContent { PostsScreen() }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.FOOTER_RETRY))
                .fetchSemanticsNodes().isNotEmpty()
        }

        fakeApi.shouldFailPosts = false
        composeRule.onNodeWithTag(PostsTestTags.FOOTER_RETRY).performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.FOOTER_ERROR_BANNER))
                .fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag(PostsTestTags.POST_LIST).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.FOOTER_ERROR_BANNER).assertDoesNotExist()
    }

    // ── Scenario 7: Login succeeds, posts fetch fails, no cached data ─────────

    @Test
    fun scenario7_postsFailed_noCachedData_showsFullScreenError() {
        fakeApi.shouldFailPosts = true

        composeRule.setContent { PostsScreen() }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.FULL_SCREEN_ERROR))
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_ERROR).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_RETRY).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.POST_LIST).assertDoesNotExist()
        composeRule.onNodeWithTag(PostsTestTags.FOOTER_ERROR_BANNER).assertDoesNotExist()
    }

    @Test
    fun scenario7_retryAfterPostsFail_reloadsSuccessfully() {
        fakeApi.shouldFailPosts = true
        composeRule.setContent { PostsScreen() }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.FULL_SCREEN_RETRY))
                .fetchSemanticsNodes().isNotEmpty()
        }

        fakeApi.shouldFailPosts = false
        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_RETRY).performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(PostsTestTags.POST_LIST))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(PostsTestTags.POST_LIST).assertIsDisplayed()
    }

    // ── Offline banner ────────────────────────────────────────────────────────

    @Test
    fun offlineBanner_isVisibleWhenOffline() {
        fakeNetworkMonitor.setOnline(false)
        composeRule.setContent { PostsScreen() }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(OfflineBannerTestTags.BANNER))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(OfflineBannerTestTags.BANNER).assertIsDisplayed()
    }

    @Test
    fun offlineBanner_isHiddenWhenOnline() {
        composeRule.setContent { PostsScreen() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(OfflineBannerTestTags.BANNER).assertIsNotDisplayed()
    }
}
