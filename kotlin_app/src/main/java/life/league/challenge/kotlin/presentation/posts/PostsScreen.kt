package life.league.challenge.kotlin.presentation.posts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import life.league.challenge.kotlin.R
import life.league.challenge.kotlin.domain.model.Author
import life.league.challenge.kotlin.domain.model.Post
import life.league.challenge.kotlin.presentation.theme.LeagueTheme
import life.league.challenge.kotlin.ui.OfflineNetworkBanner

// ── Test tags ─────────────────────────────────────────────────────────────────
object PostsTestTags {
    const val POST_LIST = "post_list"
    const val LOADING_INDICATOR = "loading_indicator"
    const val POST_ITEM = "post_item"
    const val FULL_SCREEN_ERROR = "full_screen_error"
    const val FULL_SCREEN_RETRY = "full_screen_retry"
    const val FOOTER_ERROR_BANNER = "footer_error_banner"
    const val FOOTER_RETRY = "footer_retry"
    const val NO_DATA_REFRESH = "no_data_refresh"
}

// ── Screen entry point ────────────────────────────────────────────────────────
@Composable
fun PostsScreen(viewModel: PostsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    PostsContent(
        uiState = uiState,
        onRetry = viewModel::retry,
    )
}

// ── Stateless content ─────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostsContent(uiState: PostsUiState, onRetry: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.posts_title), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Offline banner always at the top when there's no internet
            OfflineNetworkBanner(isOffline = uiState.isOffline)

            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    // Loading spinner — initial load only
                    uiState.isLoading && uiState.posts.isEmpty() -> {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .testTag(PostsTestTags.LOADING_INDICATOR)
                                .semantics { contentDescription = "Loading posts" },
                        )
                    }

                    // Full-screen error — no data to show underneath
                    uiState.fullScreenError != null && uiState.posts.isEmpty() -> {
                        FullScreenErrorState(
                            error = uiState.fullScreenError,
                            onRetry = onRetry,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }

                    // Post list — with optional non-blocking footer error banner
                    uiState.posts.isNotEmpty() -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(PostsTestTags.POST_LIST),
                                contentPadding = PaddingValues(vertical = 8.dp),
                            ) {
                                items(
                                    items = uiState.posts,
                                    key = { it.id },
                                ) { post ->
                                    PostItem(
                                        post = post,
                                        modifier = Modifier.testTag("${PostsTestTags.POST_ITEM}_${post.id}"),
                                    )
                                }
                            }
                            // Scenario 5 & 6: footer error banner below the list
                            if (uiState.footerError != null) {
                                FooterErrorBanner(
                                    error = uiState.footerError,
                                    onRetry = onRetry,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Full-screen error ─────────────────────────────────────────────────────────
@Composable
private fun FullScreenErrorState(error: FullScreenError, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .padding(24.dp)
            .testTag(PostsTestTags.FULL_SCREEN_ERROR),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val message = when (error) {
            is FullScreenError.Offline -> stringResource(R.string.error_offline_no_data)
            is FullScreenError.NoData -> stringResource(R.string.error_no_posts)
            is FullScreenError.LoginFailed -> stringResource(R.string.error_login_failed)
            is FullScreenError.PostFetchFailed -> stringResource(R.string.error_posts_fetch_failed)
        }

        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )

        // Scenario 4 uses "Refresh", all others use "Retry"
        val buttonLabel = if (error is FullScreenError.NoData) {
            stringResource(R.string.refresh)
        } else {
            stringResource(R.string.retry)
        }

        // Offline-only error has no retry action — user must restore connectivity
        if (error !is FullScreenError.Offline) {
            Button(
                onClick = onRetry,
                modifier = Modifier
                    .padding(top = 16.dp)
                    .testTag(
                        if (error is FullScreenError.NoData) {
                            PostsTestTags.NO_DATA_REFRESH
                        } else {
                            PostsTestTags.FULL_SCREEN_RETRY
                        },
                    ),
            ) {
                Text(buttonLabel)
            }
        }
    }
}

// ── Footer error banner ───────────────────────────────────────────────────────
@Composable
private fun FooterErrorBanner(error: FooterError, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val message = when (error) {
        is FooterError.LoginFailed -> stringResource(R.string.error_footer_login_failed)
        is FooterError.PostFetchFailed -> stringResource(R.string.error_footer_posts_failed)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag(PostsTestTags.FOOTER_ERROR_BANNER)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onRetry,
            modifier = Modifier.testTag(PostsTestTags.FOOTER_RETRY),
            colors = ButtonDefaults.textButtonColors(
                contentColor = MaterialTheme.colorScheme.error,
            ),
        ) {
            Text(stringResource(R.string.retry))
        }
    }
}

// ── Post card ─────────────────────────────────────────────────────────────────
@Composable
fun PostItem(post: Post, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SubcomposeAsyncImage(
                    model = post.author.avatarUrl,
                    contentDescription = "Avatar of ${post.author.fullName}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape),
                    loading = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    },
                    error = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    },
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = post.author.fullName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Text(
                text = post.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp),
            )

            Text(
                text = post.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

// ── Previews ──────────────────────────────────────────────────────────────────
@Preview(showBackground = true)
@Composable
private fun PostItemPreview() {
    LeagueTheme {
        PostItem(
            post = Post(
                id = 1,
                userId = 1,
                title = "sunt aut facere repellat provident occaecati",
                body = "quia et suscipit suscipit recusandae consequuntur expedita et cum",
                author = Author(id = 1, fullName = "Leanne Graham", username = "Bret", avatarUrl = ""),
            ),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FullScreenLoginErrorPreview() {
    LeagueTheme {
        PostsContent(
            uiState = PostsUiState(fullScreenError = FullScreenError.LoginFailed("Unauthorized")),
            onRetry = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FooterErrorPreview() {
    LeagueTheme {
        PostsContent(
            uiState = PostsUiState(
                posts = listOf(
                    Post(1, 1, "Title", "Body", Author(1, "Leanne Graham", "bret", "")),
                ),
                footerError = FooterError.PostFetchFailed("timeout"),
            ),
            onRetry = {},
        )
    }
}
