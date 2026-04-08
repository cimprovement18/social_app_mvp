package life.league.challenge.kotlin.presentation.posts

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import life.league.challenge.kotlin.HiltTestActivity
import life.league.challenge.kotlin.data.local.datastore.SessionDataStore
import life.league.challenge.kotlin.di.FakeLeagueApi
import life.league.challenge.kotlin.navigation.AppNavGraph
import life.league.challenge.kotlin.presentation.theme.LeagueTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Full integration tests: in-memory Room DB + FakeLeagueApi + real ViewModels.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class PostsIntegrationTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<HiltTestActivity>()

    @Inject
    lateinit var fakeApi: FakeLeagueApi

    @Inject
    lateinit var sessionDataStore: SessionDataStore

    @Before
    fun setup() {
        hiltRule.inject()
        runBlocking { sessionDataStore.clearApiKey() }
    }

    @After
    fun tearDown() {
        fakeApi.reset()
    }

    @Test
    fun posts_list_loads_and_displays_from_fake_api() {
        composeRule.setContent {
            LeagueTheme {
                AppNavGraph(navController = rememberNavController())
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(
                androidx.compose.ui.test.hasTestTag(PostsTestTags.POST_LIST),
            ).fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(PostsTestTags.POST_LIST).assertIsDisplayed()
        composeRule.onNodeWithText("Title One").assertIsDisplayed()
        composeRule.onNodeWithText("Title Two").assertIsDisplayed()
    }

    @Test
    fun error_state_shown_when_login_fails() {
        fakeApi.shouldFailLogin = true

        composeRule.setContent {
            LeagueTheme {
                AppNavGraph(navController = rememberNavController())
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(
                androidx.compose.ui.test.hasTestTag(PostsTestTags.FULL_SCREEN_ERROR),
            ).fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_ERROR).assertIsDisplayed()
        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_RETRY).assertIsDisplayed()
    }

    @Test
    fun retry_after_error_reloads_posts() {
        fakeApi.shouldFailPosts = true

        composeRule.setContent {
            LeagueTheme {
                AppNavGraph(navController = rememberNavController())
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(
                androidx.compose.ui.test.hasTestTag(PostsTestTags.FULL_SCREEN_RETRY),
            ).fetchSemanticsNodes().isNotEmpty()
        }

        fakeApi.shouldFailPosts = false
        composeRule.onNodeWithTag(PostsTestTags.FULL_SCREEN_RETRY).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(
                androidx.compose.ui.test.hasTestTag(PostsTestTags.POST_LIST),
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Title One").assertIsDisplayed()
    }
}
