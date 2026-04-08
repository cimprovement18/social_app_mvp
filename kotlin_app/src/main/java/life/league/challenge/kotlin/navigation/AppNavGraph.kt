package life.league.challenge.kotlin.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import life.league.challenge.kotlin.BuildConfig
import life.league.challenge.kotlin.presentation.posts.PostsScreen

@Composable
fun AppNavGraph(navController: NavHostController = rememberNavController()) {
    val scheme = BuildConfig.DEEP_LINK_SCHEME
    val host = BuildConfig.DEEP_LINK_HOST

    NavHost(
        navController = navController,
        startDestination = NavRoutes.POSTS,
    ) {
        composable(
            route = NavRoutes.POSTS,
            deepLinks = listOf(
                navDeepLink { uriPattern = "$scheme://$host" },
            ),
        ) {
            PostsScreen()
        }
    }
}
