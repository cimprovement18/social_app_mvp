package life.league.challenge.kotlin.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import life.league.challenge.kotlin.R
import life.league.challenge.kotlin.presentation.theme.LeagueTheme

object OfflineBannerTestTags {
    const val BANNER = "offline_banner"
}

/**
 * An animated banner that slides in from the top when [isOffline] is true.
 * Disappears smoothly when connectivity is restored.
 *
 * Placement: inside a [Scaffold] slot or as the first item in a Column above the content.
 */
@Composable
fun OfflineNetworkBanner(isOffline: Boolean, modifier: Modifier = Modifier) {
    val isInspecting = LocalInspectionMode.current
    AnimatedVisibility(
        visible = isOffline,
        enter = if (isInspecting) EnterTransition.None else expandVertically(),
        exit = if (isInspecting) ExitTransition.None else shrinkVertically(),
        modifier = modifier.testTag(OfflineBannerTestTags.BANNER), // ← moved here from Box
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.errorContainer)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.WifiOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.error_no_internet),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OfflineBannerPreview() {
    LeagueTheme {
        OfflineNetworkBanner(isOffline = true)
    }
}
