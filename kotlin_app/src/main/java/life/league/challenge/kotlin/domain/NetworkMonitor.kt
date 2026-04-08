package life.league.challenge.kotlin.domain

import kotlinx.coroutines.flow.Flow

/**
 * Abstraction over Android's connectivity APIs.
 * Kept in util so it stays testable without framework dependencies.
 */
interface NetworkMonitor {
    /** Emits `true` when a validated internet connection is available, `false` otherwise. */
    val isOnline: Flow<Boolean>
}
