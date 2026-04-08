package life.league.challenge.kotlin

import androidx.appcompat.app.AppCompatActivity
import dagger.hilt.android.AndroidEntryPoint

/**
 * A blank [AppCompatActivity] annotated with [@AndroidEntryPoint] for use in Hilt
 * instrumentation tests via [androidx.compose.ui.test.junit4.createAndroidComposeRule].
 *
 * Background: `dagger.hilt.android.testing.HiltTestActivity` was removed from the
 * `hilt-android-testing` artifact in Hilt 2.44. Projects on 2.44+ must declare their
 * own activity here and register it in the androidTest AndroidManifest.xml.
 *
 * All three test classes reference this as:
 *   createAndroidComposeRule<HiltTestActivity>()
 */
// src/debug/java/life/league/challenge/kotlin/HiltTestActivity.kt
@AndroidEntryPoint
class HiltTestActivity : AppCompatActivity()
