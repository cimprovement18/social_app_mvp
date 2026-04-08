package life.league.challenge.kotlin.navigation

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import life.league.challenge.kotlin.BuildConfig
import life.league.challenge.kotlin.main.MainActivity
import life.league.challenge.kotlin.presentation.posts.PostsTestTags
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Validates deep link: league://posts → PostsScreen
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class DeepLinkNavigationTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun deepLink_postsRoot_opensPostsList() {
        val scheme = BuildConfig.DEEP_LINK_SCHEME
        val host = BuildConfig.DEEP_LINK_HOST
        val uri = Uri.parse("$scheme://$host")

        composeRule.activityRule.scenario.onActivity { activity ->
            activity.onNewIntent(Intent(Intent.ACTION_VIEW, uri))
        }

        composeRule.waitUntil(5_000) {
            composeRule
                .onAllNodes(hasTestTag(PostsTestTags.POST_LIST))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeRule
            .onNodeWithTag(PostsTestTags.POST_LIST)
            .assertIsDisplayed()
    }
}
