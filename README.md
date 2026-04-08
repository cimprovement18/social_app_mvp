# League Mobile Challenge – Posts App

**Platform:** Android | **Language:** Kotlin
**IDE version:** Android Studio Ladybug | 2024.2.1 Patch 3
**Min SDK:** 26 | **Target / Compile SDK:** 35 | **JDK:** 17

---

## How to Build & Run

1. Open in **Android Studio Ladybug (2024.2.1)** or newer — File → Open → select the root folder.
2. Sync Gradle (Android Studio prompts automatically, or File → Sync Project with Gradle Files).
3. Run on an emulator or physical device with **API 26+**.
4. No API keys or `local.properties` changes needed — credentials are baked into `BuildConfig`.

### Useful Gradle commands

```bash
# Unit tests
./gradlew :kotlin_app:test

# Instrumentation / UI tests (requires connected device or emulator)
./gradlew :kotlin_app:connectedAndroidTest

# ktlint check
./gradlew :kotlin_app:ktlintCheck

# ktlint auto-fix
./gradlew :kotlin_app:ktlintFormat
```

### Test deep links via adb

```bash
adb shell am start -W -a android.intent.action.VIEW \
  -d "league://posts" life.league.challenge.kotlin
```

---

## Architecture

Clean Architecture with three strict layers — each layer only depends inward.

```
kotlin_app/src/main/
└── java/life/league/challenge/kotlin/
    ├── data/
    │   ├── local/
    │   │   ├── dao/        PostDao
    │   │   ├── db/         AppDatabase  (Room)
    │   │   ├── datastore/  SessionDataStore
    │   │   └── entity/     PostEntity
    │   └── remote/
    │       ├── api/        LeagueApi  (Retrofit interface + Basic-Auth helper)
    │       ├── dto/        AccountDto, PostDto, UserDto
    │       └── PostRepositoryImpl
    ├── di/
    │   └── AppModules      NetworkModule, DatabaseModule, RepositoryModule, NetworkMonitorModule
    ├── domain/
    │   ├── model/          Post, Author
    │   ├── repository/     PostRepository  (interface)
    │   ├── usecase/        GetPostsUseCase
    │   └── NetworkMonitor  (interface)
    ├── main/               MainActivity
    ├── navigation/         AppNavGraph, NavRoutes
    ├── presentation/
    │   ├── posts/          PostsScreen, PostsViewModel, PostsUiState
    │   └── theme/          LeagueTheme
    ├── ui/                 OfflineNetworkBanner
    └── util/               Constants, Result, ConnectivityNetworkMonitor
```

### Layer responsibilities

**Data** — knows about the network and database. `PostRepositoryImpl` logs in, fetches posts and users, joins them, writes to Room, then emits the result as a `Flow<Result<List<Post>>>`. Typed exceptions (`LoginException`, `PostFetchException`) allow the ViewModel to surface targeted error messages.

**Domain** — pure Kotlin, zero Android imports. `PostRepository` and `NetworkMonitor` are interfaces; `GetPostsUseCase` wraps the repository to decouple the ViewModel from repository details and to follow SRP.

**Presentation** — `PostsViewModel` collects the use-case Flow and observes connectivity, then exposes `PostsUiState` via `StateFlow`. `PostsScreen` is a stateless Composable driven entirely by that state.

---

## Features

### Posts List
- Fetches posts from the remote API and caches them in Room.
- **API response order is preserved** — each post entity stores a `sortIndex` equal to its position in the server response, and Room queries `ORDER BY sortIndex ASC`. The display order always matches the API, regardless of post IDs.
- Displays avatar, author name, post title, and body (truncated to 4 lines) per card.
- Shows a `CircularProgressIndicator` while loading on first launch.

### Offline Banner
- `OfflineNetworkBanner` animates in/out (expand/shrink vertically) based on network state.
- Uses `ConnectivityManager.NetworkCallback` via a `callbackFlow`; callback is automatically unregistered in `awaitClose {}` to prevent leaks.
- Requires `ACCESS_NETWORK_STATE` permission (normal permission — declared in manifest, no runtime prompt needed).

### Deep Linking
- `league://posts` → opens the posts list.
- Scheme and host are centralised in `BuildConfig.DEEP_LINK_SCHEME` / `BuildConfig.DEEP_LINK_HOST`.

### Session Caching (DataStore)
- API key returned by `/login` is persisted in DataStore after the first successful login.
- On subsequent cold starts the login call is skipped entirely — posts load straight from Room with zero network dependency until the key expires.
- If the stored key returns a 401, it is cleared automatically and a fresh login is performed once before surfacing an error.

### Offline-First with Graceful Degradation

The app handles seven distinct connectivity and data scenarios:

| # | Network | Login | Posts API | Cached data | UI behaviour |
|---|---------|-------|-----------|-------------|--------------|
| 1 | Online | ✅ | ✅ | any | Post list displayed normally |
| 2 | Offline | — | — | ✅ exists | Offline banner + cached post list shown; auto-refreshes when connectivity returns |
| 3 | Offline | — | — | ❌ empty | Offline banner + full-screen "no cached data" message (no retry — user must restore connectivity) |
| 4 | Online | ✅ | ✅ empty | any | Full-screen no-data message + **Refresh** button |
| 5a | Online | ❌ fails | — | ❌ empty | Full-screen login error + **Retry** button |
| 5b | Online | ❌ fails | — | ✅ exists | Cached post list + non-blocking **footer banner** with **Retry** |
| 6 | Online | ✅ | ❌ fails | ✅ exists | Cached post list + non-blocking **footer banner** with **Retry** |
| 7 | Online | ✅ | ❌ fails | ❌ empty | Full-screen fetch error + **Retry** button |

#### UI error components

- **Full-screen error** (`FullScreenError`) — replaces the content area entirely; used when there is nothing to show underneath.
- **Footer error banner** (`FooterError`) — sits below the post list as a non-blocking strip; used when cached posts can still be shown. The user can continue scrolling and tap **Retry** at their convenience.
- **Offline banner** (`OfflineNetworkBanner`) — always visible at the top when connectivity is lost, regardless of which error state is active below.

---

## Result Type

`Result<T>` is a sealed class with four states:

```kotlin
sealed class Result<out T> {
    object Loading : Result<Nothing>()
    data class Success<T>(val data: T) : Result<T>()
    data class Error(val exception: Throwable) : Result<Nothing>()
    // Stale data available + refresh failed — show data with a footer error banner
    data class PartialSuccess<T>(val data: T, val exception: Throwable) : Result<T>()
}
```

`PartialSuccess` is emitted by the repository when a network refresh fails but cached data exists. This keeps the distinction between "something to show" and "nothing to show" out of the ViewModel.

---

## Dependency Injection — Hilt

| Module | Provides |
|---|---|
| `NetworkModule` | `OkHttpClient` (logging interceptor in **debug only**), `Retrofit`, `LeagueApi` |
| `DatabaseModule` | `AppDatabase` (Room), `PostDao` |
| `RepositoryModule` | Binds `PostRepositoryImpl` → `PostRepository` interface |
| `SessionModule` | `SessionDataStore` |
| `NetworkMonitorModule` | Binds `ConnectivityNetworkMonitor` → `NetworkMonitor` interface (defined in Domain) |

`TestNetworkModule` and `TestDatabaseModule` in `androidTest/` replace the above via `@TestInstallIn` for instrumentation tests.

---

## Testing

### Unit Tests (`src/test/`)

| Class | What is tested |
|---|---|
| `GetPostsUseCaseTest` | Delegates to repository without transforming data; emits `Loading → Success`; emits `Loading → Error` |
| `PostsViewModelTest` | All 7 scenarios mapped to correct `UiState`; `isOffline` toggling; `retry()` clears errors and reloads |
| `PostRepositoryImplTest` | Skips login when key is cached; saves key after fresh login; login fail → `LoginException`; post fetch fail → `PostFetchException`; `PartialSuccess` when cached data exists; 401 clears key and re-logins |

**Tools:** JUnit 4, Mockito-Kotlin, Turbine (Flow assertions), `InstantTaskExecutorRule`, `StandardTestDispatcher`.

### Instrumentation / UI Tests (`src/androidTest/`)

All instrumentation tests run with a full Hilt test component backed by `TestNetworkModule` (in-process `FakeLeagueApi` + `FakeNetworkMonitor`) and `TestDatabaseModule` (in-memory Room).

| Class | What is tested |
|---|---|
| `PostsScreenTest` | All 7 scenarios; offline banner visible/hidden; retry and refresh button flows |
| `PostsIntegrationTest` | Posts load from fake API; error state on login fail; retry after error reloads posts |
| `DeepLinkNavigationTest` | `league://posts` deep link opens the posts list |

#### Test fakes

- **`FakeLeagueApi`** — in-process fake with `shouldFailLogin`, `shouldFailPosts`, `returnEmptyPosts` flags and a `reset()` helper to prevent state bleed between tests.
- **`FakeNetworkMonitor`** — wraps a `MutableStateFlow<Boolean>`; call `setOnline(false)` in a test to simulate going offline before `setContent` is called so the ViewModel's init block sees the correct initial state.

**Custom `HiltTestActivity`** — declared in `debug/` and registered in `debug/AndroidManifest.xml`. Used as the host activity for all Compose UI tests via `createAndroidComposeRule<HiltTestActivity>()`.

---

## Libraries

| Library | Version | Purpose |
|---|---|---|
| Hilt | 2.51.1 | Dependency Injection |
| Navigation Compose | 2.8.1 | Single-activity navigation + deep links |
| Room | 2.6.1 | Local database / offline cache |
| Retrofit | 2.11.0 | HTTP client |
| OkHttp | 4.12.0 | HTTP engine + logging interceptor |
| Gson | 2.11.0 | JSON deserialisation |
| Compose BOM | 2024.09.00 | Declarative UI |
| Material 3 | (BOM) | Design system |
| Coil | 2.7.0 | Async image loading |
| DataStore Preferences | 1.1.1 | Persist API key across sessions |
| Coroutines | 1.8.1 | Async + Flow |
| Turbine | 1.1.0 | Flow testing |
| Mockito-Kotlin | 5.4.0 | Mocking in unit tests |
| ktlint | 1.3.1 | Code style enforcement |

---

## Build Configuration

```
BuildConfig.BASE_URL          API base URL
BuildConfig.LOGIN_USER        Basic-Auth username  ("hello")
BuildConfig.LOGIN_PASS        Basic-Auth password  ("world")
BuildConfig.DEBUG             true in debug, false in release
BuildConfig.DEEP_LINK_SCHEME  "league"
BuildConfig.DEEP_LINK_HOST    "posts"
```

HTTP logging (`BODY` level) is active in **debug builds only** — the interceptor is not attached in release.

ProGuard is enabled in release (`minifyEnabled true`). Rules in `proguard-rules.pro` cover Retrofit, OkHttp, Gson, Room, Hilt/Dagger, Coroutines, and Coil. Source file names and line numbers are preserved so stack traces remain readable.

---

## Assumptions

- The `/users` endpoint returns an `avatar` field with a direct image URL.
- Login credentials are build-time constants, not user-entered.
- A single posts screen is the only destination — there is no post detail screen.
- Posts are displayed in the order returned by the API. The `sortIndex` field in Room is the source of truth for display order — it is never derived from post IDs.
- "Offline with cached data" auto-retries on connectivity restore; no manual pull-to-refresh is provided.
