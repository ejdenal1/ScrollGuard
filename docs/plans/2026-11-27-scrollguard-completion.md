# ScrollGuard Completion Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Turn the ScrollGuard stubs into a working Android app (accessibility guard + clean web client + setup screen, EN/TR) and publish it as a public GitHub repo with CI and a signed release APK.

**Architecture:** Pure decision logic lives in `core-policy` (JVM, JUnit) so the Android classes stay thin adapters. `feature-guard` holds the accessibility service, prefs, setup screen, prompt and shared UI. `app` hosts the launcher activity and the WebView client.

**Tech Stack:** Kotlin 2.0.20, AGP 8.6.0, Gradle 8.7, Compose BOM 2025.02.00 / Material 3, androidx.webkit, JUnit 4, Robolectric 4.14.1, GitHub Actions, `gh` CLI.

**Spec:** `docs/DESIGN.md`

## Global Constraints

- minSdk 29, compileSdk/targetSdk 35, JVM target 17. No new runtime libraries beyond what `gradle/libs.versions.toml` already lists (adding `androidx-lifecycle-runtime-compose` to `feature-guard` is allowed).
- Every Gradle command runs from the repo root with `export JAVA_HOME="/c/Program Files/JetBrains/PyCharm 2025.2.2/jbr"` and `./gradlew --no-daemon ...`.
- All user-visible text is a string resource with an English default (`values/`) and Turkish (`values-tr/`). Robolectric tests run in `en-US`.
- No network calls of our own; nothing leaves the device.
- Never commit: `local.properties`, build dirs, `.gradle/`, `.kotlin/`, `.idea/`, `*.jks`, `*.keystore`, `keystore.properties`, `app/src/androidTest/assets/test_ca_bundle.pem` (contains a private key).
- Repo-local git identity: `user.email = 251318085+ejdenal1@users.noreply.github.com` (owner's choice); `user.name` stays as configured globally.
- Every commit message ends with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Instagram constants: `UrlPolicyRouter.INSTAGRAM_FOLLOWING_URL`, `UrlPolicyRouter.YOUTUBE_SUBSCRIPTIONS_URL`; packages `OfficialAppScreenClassifier.INSTAGRAM_PACKAGE` / `YOUTUBE_PACKAGE`.

## Review Focus

1. Instagram/YouTube rewriting their own URL with `history.replaceState` (e.g. dropping `?variant=following`) must not cause a reload loop → Task 4 test `spa route to instagram root without variant does not reload`.
2. A Reels screen firing content-changed events continuously must not make the service press Back over and over → Task 2 cooldown tests.
3. Closing the suggestion prompt must return to Instagram/YouTube, not to ScrollGuard's own screen → Task 6 test `prompt activity runs in its own task and is excluded from recents`.
4. Pasted text that is a sentence, or a link without `https://` → Task 3 `fromPastedText` tests.
5. Non-http(s) links (`intent://`, `mailto:`) reaching the WebView must never be launched as raw intents → Task 4 test `non http external urls are cancelled`.

---

### Task 1: Repository bootstrap and green baseline

**Files:**
- Create: `.gitignore`, `.gitattributes`
- Modify: `gradle.properties` (delete the `org.gradle.java.home=...` line)

- [ ] **Step 1:** Write `.gitignore` covering the Global Constraints list plus `*.iml`, `captures/`, `.externalNativeBuild/`, `.cxx/`.
- [ ] **Step 2:** Write `.gitattributes`: `* text=auto`, `gradlew text eol=lf`, `*.bat text eol=crlf`, `*.jar binary`.
- [ ] **Step 3:** Remove the `org.gradle.java.home` line from `gradle.properties`.
- [ ] **Step 4:** Clean stale outputs: `./gradlew --no-daemon clean`; if it fails with `AccessDeniedException`, stop any running Gradle/Kotlin daemons (`./gradlew --stop`) and delete `app/build`, `feature-guard/build`, `core-policy/build` by hand.
- [ ] **Step 5:** Run `./gradlew --no-daemon test assembleDebug`. Expected: `BUILD SUCCESSFUL`, 33 core-policy tests + 1 app + 1 feature-guard test pass.
- [ ] **Step 6:** `git init -b main`, `git config user.email 251318085+ejdenal1@users.noreply.github.com`, `git update-index --chmod=+x gradlew` after adding.
- [ ] **Step 7:** Check `git status --porcelain` lists no build output, no `local.properties`, no `test_ca_bundle.pem`.
- [ ] **Step 8: Commit** existing code: `chore: import ScrollGuard policy engine and module skeleton`. Then a second commit with `docs/DESIGN.md` and this plan: `docs: add completion design and implementation plan`.

---

### Task 2: GuardDecisionEngine (core-policy)

**Files:**
- Create: `core-policy/src/main/kotlin/com/reels/scrollguard/policy/GuardDecisionEngine.kt`
- Test: `core-policy/src/test/kotlin/com/reels/scrollguard/policy/GuardDecisionEngineTest.kt`

**Interfaces:**
- Produces:
  - `data class GuardSettings(val instagramEnabled: Boolean, val youtubeEnabled: Boolean)`
  - `sealed interface GuardDecision { data object None; data class Block(val surface: PlatformSurface, val classification: OfficialScreenClassification) }`
  - `class GuardDecisionEngine(private val cooldownMs: Long = 2_000L) { fun decide(packageName: String, classification: OfficialScreenClassification, settings: GuardSettings, nowMs: Long): GuardDecision }`

- [ ] **Step 1: Write the failing tests**

```kotlin
private val on = GuardSettings(instagramEnabled = true, youtubeEnabled = true)
private val IG = OfficialAppScreenClassifier.INSTAGRAM_PACKAGE
private val YT = OfficialAppScreenClassifier.YOUTUBE_PACKAGE

@Test fun `allowed screen never blocks`() =
    assertEquals(GuardDecision.None, GuardDecisionEngine().decide(IG, ALLOWED, on, 0))
@Test fun `instagram reels player blocks when instagram guard is on`() =
    assertEquals(GuardDecision.Block(PlatformSurface.INSTAGRAM, INSTAGRAM_REELS_PLAYER), engine.decide(IG, INSTAGRAM_REELS_PLAYER, on, 0))
@Test fun `youtube shorts tab blocks as youtube surface`()          // Block(YOUTUBE, YOUTUBE_SHORTS_TAB_OR_FEED)
@Test fun `disabled platform is not blocked`()                      // instagramEnabled=false → None for IG reels; YT still blocks
@Test fun `second block within cooldown is suppressed`()            // block at 0 → Block; at 1_999 → None; at 2_000 → Block
@Test fun `cooldown is tracked per package`()                       // IG block at 0, YT block at 500 → both Block
```

- [ ] **Step 2:** Run `./gradlew --no-daemon :core-policy:test --tests '*GuardDecisionEngineTest'`. Expected: compilation failure (types missing).
- [ ] **Step 3:** Implement. Surface comes from the classification name (`INSTAGRAM_*` → INSTAGRAM, `YOUTUBE_*` → YOUTUBE); last block time kept in a `MutableMap<String, Long>` keyed by package; a suppressed decision does not refresh the timer.
- [ ] **Step 4:** Re-run. Expected: 6 tests PASS.
- [ ] **Step 5: Commit** `feat(policy): add guard decision engine with per-app cooldown`.

---

### Task 3: LaunchUrlResolver (core-policy)

**Files:**
- Create: `core-policy/src/main/kotlin/com/reels/scrollguard/policy/LaunchUrlResolver.kt`
- Test: `core-policy/src/test/kotlin/com/reels/scrollguard/policy/LaunchUrlResolverTest.kt`

**Interfaces:**
- Produces: `object LaunchUrlResolver { const val ACTION_VIEW = "android.intent.action.VIEW"; const val ACTION_SEND = "android.intent.action.SEND"; fun resolve(action: String?, dataString: String?, extraText: String?): String?; fun fromPastedText(text: String?): String? }`

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `view intent returns its data`() = assertEquals("https://www.instagram.com/reel/ABC123/", resolve(ACTION_VIEW, "https://www.instagram.com/reel/ABC123/", null))
@Test fun `view intent with blank data returns null`() = assertNull(resolve(ACTION_VIEW, "  ", null))
@Test fun `send intent extracts the shared url`() = assertEquals("https://youtube.com/shorts/xyz789?si=abc", resolve(ACTION_SEND, null, "Watch this https://youtube.com/shorts/xyz789?si=abc ok"))
@Test fun `send intent without url returns null`() = assertNull(resolve(ACTION_SEND, null, "no link here"))
@Test fun `unknown action returns null`() = assertNull(resolve("android.intent.action.MAIN", "https://www.instagram.com/", null))
@Test fun `pasted url with spaces is trimmed`() = assertEquals("https://www.instagram.com/reel/ABC123/", fromPastedText("  https://www.instagram.com/reel/ABC123/ "))
@Test fun `pasted url without scheme gets https`() = assertEquals("https://instagram.com/reel/ABC123", fromPastedText("instagram.com/reel/ABC123"))
@Test fun `pasted sentence with url returns the url`() = assertEquals("https://youtu.be/abc", fromPastedText("bak bunu izle https://youtu.be/abc"))
@Test fun `pasted text without a host returns null`() { assertNull(fromPastedText("hello")); assertNull(fromPastedText("")); assertNull(fromPastedText(null)) }
```

- [ ] **Step 2:** Run `:core-policy:test --tests '*LaunchUrlResolverTest'`. Expected: FAIL (unresolved reference).
- [ ] **Step 3:** Implement. `resolve`: VIEW → trimmed non-blank data; SEND → `UrlPolicyRouter.extractShareUrl(extraText)`. `fromPastedText`: `extractShareUrl(text)` first; else if the trimmed text has no whitespace and the part before the first `/` contains a `.`, return `"https://$trimmed"`; else null.
- [ ] **Step 4:** Re-run. Expected: 9 tests PASS.
- [ ] **Step 5: Commit** `feat(policy): resolve launch urls from view, share and pasted text`.

---

### Task 4: WebClientNavigator (core-policy)

**Files:**
- Create: `core-policy/src/main/kotlin/com/reels/scrollguard/policy/WebClientNavigator.kt`
- Test: `core-policy/src/test/kotlin/com/reels/scrollguard/policy/WebClientNavigatorTest.kt`

**Interfaces:**
- Produces:
  - `enum class ContentScript { INSTAGRAM_FEED, YOUTUBE_FEED, SINGLE_REEL, SINGLE_SHORT }` and `fun scriptSource(script: ContentScript): String` (maps to the four `ContentRuleScripts` functions).
  - `enum class Notice { SURFACE_BLOCKED, ONE_ITEM_AT_A_TIME }`
  - `sealed interface ClientMode { data class Feed(val surface: PlatformSurface); data class Single(val surface: PlatformSurface, val itemId: String, val url: String) }`
  - `sealed interface NavigationAction { data class Load(val url: String, val script: ContentScript?, val notice: Notice? = null); data class Allow(val script: ContentScript?); data class Cancel(val notice: Notice?); data class OpenExternal(val url: String); data object Ignore }`
  - `class WebClientNavigator(private val clock: () -> Long = System::currentTimeMillis)` with `val mode: ClientMode?` (read-only from outside), `fun start(rawUrl: String): NavigationAction`, `fun onMainFrameNavigation(rawUrl: String): NavigationAction`, `fun onSpaRouteChanged(rawUrl: String): NavigationAction`, `fun goToFeed(): NavigationAction`, `fun replay(): NavigationAction?`, `fun currentScript(): ContentScript?`

Rules (from spec): unwrap `UnwrapRedirect` before deciding (any unwrap on a main-frame navigation turns `Allow` into `Load(finalUrl)`); `ExternalUrl` → `OpenExternal` only for http/https, otherwise `Cancel(null)`; `RedirectFeed`/`BlockSurface` switch to `Feed` and `Load` the target (`BlockSurface` adds `SURFACE_BLOCKED`) on start and main-frame navigations; on SPA route changes only `BlockSurface` and single-mode violations act, `RedirectFeed` → `Allow(feed script)`; in `Single` mode a different item id → main frame `Cancel(ONE_ITEM_AT_A_TIME)`, SPA `Load(single.url, script, ONE_ITEM_AT_A_TIME)`; a single item from `Feed` mode enters `Single`; a feed page from `Single` mode returns to `Feed`; `AllowAuthOrAsset` → `Allow(currentScript())`. Loop guard: a redirect `Load` to the same URL a 4th time within 3 000 ms returns `Allow(currentScript())` on main frame (`Ignore` on SPA) instead.

- [ ] **Step 1: Write the failing tests** (`now` is a var fed to `clock`; `F = UrlPolicyRouter.INSTAGRAM_FOLLOWING_URL`, `S = UrlPolicyRouter.YOUTUBE_SUBSCRIPTIONS_URL`)

```kotlin
@Test fun `start with single reel enters single mode and loads it`()
    // start("https://www.instagram.com/reel/ABC123/") == Load("https://www.instagram.com/reel/ABC123/", SINGLE_REEL)
    // mode == Single(INSTAGRAM, "ABC123", "https://www.instagram.com/reel/ABC123/")
@Test fun `start with youtube short enters single short mode`()        // "https://youtube.com/shorts/xyz789" → Load(same, SINGLE_SHORT); Single(YOUTUBE, "xyz789", ...)
@Test fun `start with reels feed loads following feed with blocked notice`() // "https://www.instagram.com/reels/" → Load(F, INSTAGRAM_FEED, SURFACE_BLOCKED); Feed(INSTAGRAM)
@Test fun `start with instagram root redirects to following`()         // "https://www.instagram.com/" → Load(F, INSTAGRAM_FEED, null)
@Test fun `start with external url opens externally`()                 // "https://example.com/a" → OpenExternal("https://example.com/a"); mode == null
@Test fun `start unwraps l instagram redirect`()                       // "https://l.instagram.com/?u=https%3A%2F%2Fwww.instagram.com%2Freel%2FABC123%2F" → Load("https://www.instagram.com/reel/ABC123/", SINGLE_REEL)
@Test fun `main frame navigation to same reel is allowed`()            // after start reel ABC123: onMainFrameNavigation("https://www.instagram.com/reel/ABC123/?igsh=x") == Allow(SINGLE_REEL)
@Test fun `main frame navigation to another reel in single mode is cancelled`() // ".../reel/OTHER9/" → Cancel(ONE_ITEM_AT_A_TIME); mode unchanged
@Test fun `spa route to another reel in single mode reloads original`() // onSpaRouteChanged(".../reel/OTHER9/") → Load("https://www.instagram.com/reel/ABC123/", SINGLE_REEL, ONE_ITEM_AT_A_TIME)
@Test fun `spa route to reels feed loads fallback`()                   // start(F); onSpaRouteChanged("https://www.instagram.com/reels/") → Load(F, INSTAGRAM_FEED, SURFACE_BLOCKED)
@Test fun `spa route to instagram root without variant does not reload`() // start(F); onSpaRouteChanged("https://www.instagram.com/") == Allow(INSTAGRAM_FEED)
@Test fun `tapping a reel from the feed enters single mode`()          // start(F); onSpaRouteChanged(".../reel/XYZ1/") == Allow(SINGLE_REEL); mode is Single with itemId "XYZ1"
@Test fun `leaving single item to a profile returns to feed mode`()    // start reel; onMainFrameNavigation("https://www.instagram.com/someuser/") == Allow(INSTAGRAM_FEED); mode == Feed(INSTAGRAM)
@Test fun `auth urls are allowed with current script`()                // start(F); onMainFrameNavigation("https://www.instagram.com/accounts/login/") == Allow(INSTAGRAM_FEED)
@Test fun `redirect loop guard lets navigation through after three redirects`()
    // start(F); at now=0,100,200 onMainFrameNavigation("https://www.instagram.com/") == Load(F, INSTAGRAM_FEED)
    // at now=300 == Allow(INSTAGRAM_FEED); at now=5_000 == Load(F, INSTAGRAM_FEED)
@Test fun `non http external urls are cancelled`()                     // "mailto:a@example.com" and "intent://example.com#Intent;scheme=foo;end" → Cancel(null)
@Test fun `intent with http fallback opens fallback externally`()      // "intent://x#Intent;scheme=foo;S.browser_fallback_url=https%3A%2F%2Fexample.com%2F;end" → OpenExternal("https://example.com/")
@Test fun `go to feed from single short loads subscriptions`()         // start short; goToFeed() == Load(S, YOUTUBE_FEED); mode == Feed(YOUTUBE)
@Test fun `replay reloads the single item and is null in feed mode`()  // after start reel: replay() == Load(reelUrl, SINGLE_REEL); after start(F): replay() == null
@Test fun `script sources map to content rule scripts`()               // scriptSource(SINGLE_SHORT) == ContentRuleScripts.singleShortPlayerScript(), same for the other three
```

- [ ] **Step 2:** Run `:core-policy:test --tests '*WebClientNavigatorTest'`. Expected: FAIL (unresolved references).
- [ ] **Step 3:** Implement per the rules above. `goToFeed()` uses the current mode's surface, defaulting to INSTAGRAM; YOUTUBE → `S`.
- [ ] **Step 4:** Re-run, then `:core-policy:test`. Expected: all core-policy tests PASS.
- [ ] **Step 5: Commit** `feat(policy): add web client navigation state machine`.

---

### Task 5: GuardPreferences and real DeviceSetupHelper (feature-guard)

**Files:**
- Create: `feature-guard/src/main/kotlin/com/reels/scrollguard/guard/GuardPreferences.kt`
- Modify: `feature-guard/src/main/kotlin/com/reels/scrollguard/guard/DeviceSetupHelper.kt`
- Modify: `feature-guard/src/test/kotlin/com/reels/scrollguard/guard/DeviceSetupHelperStubTest.kt` → rename to `DeviceSetupHelperTest.kt`
- Test: `feature-guard/src/test/kotlin/com/reels/scrollguard/guard/GuardPreferencesTest.kt`

**Interfaces:**
- Consumes: `GuardSettings` (Task 2).
- Produces:
  - `class GuardPreferences(context: Context, private val today: () -> LocalDate = LocalDate::now)` with `var instagramGuardEnabled: Boolean`, `var youtubeGuardEnabled: Boolean` (default true), `fun blockedToday(): Int`, `fun totalBlocked(): Int`, `fun recordBlock()`, `fun settings(): GuardSettings`. Prefs file `"scrollguard_guard"`.
  - `DeviceSetupHelper` keeps `GuardStatusProvider` and adds: `val INSTAGRAM_HOSTS = listOf("instagram.com", "www.instagram.com", "m.instagram.com")`, `val YOUTUBE_HOSTS = listOf("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be")`, `internal fun isServiceInList(enabledServices: String?, component: ComponentName): Boolean`, `internal fun aggregateLinkStatus(linkHandlingAllowed: Boolean, hostStates: Map<String, Int>, hosts: List<String>): LinkHandlingStatus`, `fun accessibilitySettingsIntent(): Intent`, `fun appDetailsIntent(context: Context, packageName: String = context.packageName): Intent`, `fun openByDefaultIntent(context: Context, packageName: String = context.packageName): Intent` (API 31+ `ACTION_APP_OPEN_BY_DEFAULT_SETTINGS`, else app details).

- [ ] **Step 1: Write the failing tests** (Robolectric, `@Config(sdk = [35])`)

```kotlin
// GuardPreferencesTest
@Test fun `defaults are guards on and zero counts`()
@Test fun `recordBlock counts today and total`()                 // two blocks → blockedToday()==2, totalBlocked()==2
@Test fun `new day resets today but keeps total`()               // day1 two blocks; day2: blockedToday()==0, total==2; recordBlock → 1 and 3
@Test fun `settings reflect toggles`()                           // instagramGuardEnabled=false → settings()==GuardSettings(false, true)

// DeviceSetupHelperTest
@Test fun `service list matches full and short component names`() // "a.b/.X:<pkg>/com.reels.scrollguard.guard.AppGuardAccessibilityService" and "<pkg>/.AppGuardAccessibilityService" → true
@Test fun `service list rejects null empty and other services`()
@Test fun `accessibility enabled reads secure settings`()        // Settings.Secure.putString(cr, ENABLED_ACCESSIBILITY_SERVICES, ComponentName(ctx, AppGuardAccessibilityService::class.java).flattenToString()) → isAccessibilityGuardEnabled == true
@Test fun `link status aggregation`()                            // !allowed → DISABLED_BY_USER; all 2 → VERIFIED; mix of 1/2 → SELECTED; any 0 → NONE; no listed host in map → NONE
@Test fun `link status lookup never throws`()                    // getInstagramLinkSelectionState(ctx) returns any LinkHandlingStatus
@Test fun `broadcast action constant is unchanged`()             // "com.reels.scrollguard.ACTION_SHOW_SUGGESTION_PROMPT"
```

- [ ] **Step 2:** Run `./gradlew --no-daemon :feature-guard:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3:** Implement. Accessibility check splits `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES` on `:` and compares `ComponentName.unflattenFromString(it)` with `ComponentName(context, AppGuardAccessibilityService::class.java)`. Link status: below API 31 → `UNKNOWN`; else `DomainVerificationManager.getDomainVerificationUserState(context.packageName)`, wrapped in `runCatching` → `UNKNOWN` on null/error. State ints: 0 NONE, 1 SELECTED, 2 VERIFIED.
- [ ] **Step 4:** Re-run. Expected: PASS.
- [ ] **Step 5: Commit** `feat(guard): persist guard settings and detect real device setup state`.

---

### Task 6: Theme, localized suggestions and GuardPromptActivity (feature-guard)

**Files:**
- Create: `feature-guard/src/main/kotlin/com/reels/scrollguard/guard/ui/ScrollGuardTheme.kt` (moved from `app/.../ui/theme/Theme.kt`, which is deleted; Material 3, dynamic color on API 31+, follows system dark mode)
- Create: `feature-guard/src/main/kotlin/com/reels/scrollguard/guard/ActivityText.kt`
- Create: `feature-guard/src/main/kotlin/com/reels/scrollguard/guard/ui/SuggestionCard.kt`
- Modify: `feature-guard/src/main/kotlin/com/reels/scrollguard/guard/GuardPromptActivity.kt`, `GuardBroadcasts.kt`
- Create: `feature-guard/src/main/res/values/themes.xml`, `feature-guard/src/main/res/values-tr/strings.xml`
- Modify: `feature-guard/src/main/res/values/strings.xml`, `feature-guard/src/main/AndroidManifest.xml`, `app/src/main/kotlin/com/reels/scrollguard/MainClientActivity.kt` (import)
- Test: `feature-guard/src/test/kotlin/com/reels/scrollguard/guard/ActivityTextTest.kt`, `GuardPromptActivityTest.kt`

**Interfaces:**
- Produces:
  - `@Composable fun ScrollGuardTheme(content: @Composable () -> Unit)` in `com.reels.scrollguard.guard.ui`
  - `object ActivityText { fun title(context: Context, activity: ProductiveActivity): String; fun description(context: Context, activity: ProductiveActivity): String; fun category(context: Context, category: ActivityCategory): String; internal fun resourcesFor(id: String): Pair<Int, Int>? }` — resource names `activity_<id with - → _>_title` / `_desc`; falls back to the core-policy text when unmapped.
  - `@Composable fun SuggestionCard(activity: ProductiveActivity, modifier: Modifier = Modifier)` (category · minutes, title, description)
  - `enum class PromptReason { INSTAGRAM_REELS, YOUTUBE_SHORTS, TEST }`
  - `GuardPromptActivity.Companion`: `const val EXTRA_REASON = "com.reels.scrollguard.extra.REASON"`, `fun intent(context: Context, reason: PromptReason): Intent` (action `GuardBroadcasts.ACTION_SHOW_SUGGESTION_PROMPT`, `FLAG_ACTIVITY_NEW_TASK`)

Copy (EN / TR): `prompt_title_instagram` "Reels blocked" / "Reels engellendi"; `prompt_title_youtube` "Shorts blocked" / "Shorts engellendi"; `prompt_title_test` "ScrollGuard Activity Suggestion" / "ScrollGuard Aktivite Önerisi"; `prompt_subtitle` "How about this instead?" / "Bunun yerine şuna ne dersin?"; `prompt_do_it` "I'll do it" / "Yapacağım"; `prompt_another` "Another one" / "Başka öner"; `prompt_close` "Close" / "Kapat"; `minutes_format` "%1$d min" / "%1$d dk"; category names; all 18 activity titles/descriptions (EN identical to `BuiltInActivities`).

- [ ] **Step 1: Write the failing tests**

```kotlin
// ActivityTextTest
@Test fun `every built-in activity has string resources`()           // BuiltInActivities.ALL.all { ActivityText.resourcesFor(it.id) != null }
@Test fun `english resources match core-policy text`()               // for each: title(ctx, a) == a.title && description(ctx, a) == a.description
@Test @Config(qualifiers = "tr") fun `turkish titles are translated`() // title(ctx, stretch-break) != "5-Minute Full-Body Stretch" and isNotBlank()

// GuardPromptActivityTest (createAndroidComposeRule<GuardPromptActivity>())
@Test fun `default prompt shows test title and three actions`()      // "ScrollGuard Activity Suggestion", "I'll do it", "Another one", "Close" displayed
@Test fun `close finishes the prompt`()                              // click "Close" → activity.isFinishing
@Test fun `prompt activity runs in its own task and is excluded from recents`()
    // packageManager.getActivityInfo(ComponentName(ctx, GuardPromptActivity::class.java), 0):
    // taskAffinity.isNullOrEmpty() && (flags and ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS) != 0
```

- [ ] **Step 2:** Run `:feature-guard:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3:** Implement. Manifest: `GuardPromptActivity` gets `android:taskAffinity=""`, `android:theme="@style/Theme.ScrollGuard.Prompt"` (parent `android:Theme.Material.NoActionBar`, `windowIsTranslucent=true`, transparent `windowBackground`). Compose draws a 60 % black scrim with a centered card. "I'll do it" starts `Intent.ACTION_MAIN` + `CATEGORY_HOME` then finishes; "Another one" calls `SuggestionRepository.nextSuggestion()`; "Close" finishes. Missing/unknown extra → `TEST`.
- [ ] **Step 4:** Re-run `:feature-guard:testDebugUnitTest` and `:app:testDebugUnitTest` (theme import moved). Expected: PASS.
- [ ] **Step 5: Commit** `feat(guard): localized suggestion prompt with shared theme`.

---

### Task 7: Accessibility guard service (feature-guard)

**Files:**
- Create: `feature-guard/src/main/kotlin/com/reels/scrollguard/guard/NodeSnapshotter.kt`
- Modify: `feature-guard/src/main/kotlin/com/reels/scrollguard/guard/AppGuardAccessibilityService.kt`
- Modify: `feature-guard/src/main/res/xml/app_guard_accessibility_config.xml` (add `android:description="@string/accessibility_service_description"`), both `strings.xml`

**Interfaces:**
- Consumes: `GuardDecisionEngine`, `GuardDecision` (Task 2), `GuardPreferences` (Task 5), `GuardPromptActivity.intent`, `PromptReason` (Task 6), `OfficialAppScreenClassifier.classify`.
- Produces: `internal object NodeSnapshotter { fun snapshot(root: AccessibilityNodeInfo, maxNodes: Int = 2_000, maxDepth: Int = 40): List<ScreenNodeSnapshot> }`

Copy: `accessibility_service_description` EN "Detects the Reels and Shorts screens in the Instagram and YouTube apps and takes you back. Screen content is read only on this device; nothing is collected or sent." / TR "Instagram ve YouTube uygulamalarında Reels ve Shorts ekranlarını algılar ve seni geri götürür. Ekran içeriği yalnızca bu cihazda okunur; hiçbir şey toplanmaz veya gönderilmez."

- [ ] **Step 1:** Implement `NodeSnapshotter` as an iterative DFS (stack of node + depth), mapping `packageName`, `viewIdResourceName`, `contentDescription`, `text`, `className`, `isSelected`, `isScrollable`; recycle every child it obtained when `Build.VERSION.SDK_INT < 33` (caller owns the root).
- [ ] **Step 2:** Implement the service: ignore events whose package is not IG/YT; debounce with a main-looper `Handler` (250 ms, one pending evaluation); evaluation reads `rootInActiveWindow`, checks its package, snapshots, classifies, calls `engine.decide(pkg, classification, prefs.settings(), SystemClock.elapsedRealtime())`; on `Block` → `performGlobalAction(GLOBAL_ACTION_BACK)`, `prefs.recordBlock()`, and 200 ms later `startActivity(GuardPromptActivity.intent(this, reason))` (INSTAGRAM → `INSTAGRAM_REELS`, YOUTUBE → `YOUTUBE_SHORTS`). Remove callbacks in `onInterrupt`/`onDestroy`.
- [ ] **Step 3:** Run `./gradlew --no-daemon :feature-guard:testDebugUnitTest :app:assembleDebug`. Expected: PASS / BUILD SUCCESSFUL (no device test possible; behaviour is covered by Tasks 2 and 6 plus the manual checklist in README).
- [ ] **Step 4: Commit** `feat(guard): accessibility service blocks Reels and Shorts in official apps`.

---

### Task 8: Setup screen and launcher wiring

**Files:**
- Modify: `feature-guard/src/main/kotlin/com/reels/scrollguard/guard/SetupGuardScreen.kt`
- Create: `feature-guard/src/main/kotlin/com/reels/scrollguard/guard/SetupStateLoader.kt`
- Modify: `feature-guard/build.gradle.kts` (add `libs.androidx.lifecycle.runtime.compose`)
- Modify: `app/src/main/kotlin/com/reels/scrollguard/MainClientActivity.kt`, `app/src/main/res/values/strings.xml`, create `app/src/main/res/values-tr/strings.xml`, feature-guard strings
- Modify: `app/src/test/kotlin/com/reels/scrollguard/app/MainClientActivitySmokeTest.kt`
- Test: `feature-guard/src/test/kotlin/com/reels/scrollguard/guard/SetupGuardScreenTest.kt`

**Interfaces:**
- Consumes: `GuardPreferences`, `DeviceSetupHelper` (Task 5), `GuardPromptActivity.intent` (Task 6), `LaunchUrlResolver.fromPastedText` (Task 3). `WebClientActivity.intent` comes from Task 9 — until then the clean-browser callbacks are wired in Task 9.
- Produces:
  - `data class SetupState(val accessibilityEnabled: Boolean, val instagramGuardEnabled: Boolean, val youtubeGuardEnabled: Boolean, val instagramLinks: LinkHandlingStatus, val youtubeLinks: LinkHandlingStatus, val blockedToday: Int, val totalBlocked: Int)`
  - `data class SetupActions(val onOpenAccessibilitySettings: () -> Unit, val onOpenAppInfo: () -> Unit, val onToggleInstagramGuard: (Boolean) -> Unit, val onToggleYouTubeGuard: (Boolean) -> Unit, val onOpenLinkSettings: () -> Unit, val onOpenInstagramAppLinkSettings: () -> Unit, val onOpenYouTubeAppLinkSettings: () -> Unit, val onOpenInstagram: () -> Unit, val onOpenYouTube: () -> Unit, val onOpenPastedLink: (String) -> Unit, val onTestReelsBlock: () -> Unit, val onTestShortsBlock: () -> Unit, val onTestSuggestionPrompt: () -> Unit)`
  - `@Composable fun SetupGuardScreen(state: SetupState, actions: SetupActions, modifier: Modifier = Modifier)` — vertically scrollable cards in this order: guard, links, clean browser, today, diagnostics.
  - `class SetupStateLoader(context: Context, private val prefs: GuardPreferences = GuardPreferences(context), private val status: GuardStatusProvider = DeviceSetupHelper) { fun load(): SetupState }`

Copy (EN / TR): `setup_title` "ScrollGuard Setup & Diagnostics" / "ScrollGuard Kurulum ve Tanılama"; `setup_tagline` "Watch what friends send. Skip the endless feed." / "Arkadaşlarının gönderdiğini izle, sonsuz akışı atla."; `guard_card_title` "Guard in official apps" / "Resmi uygulamalarda koruma"; `status_active` "Active" / "Aktif"; `status_off` "Off" / "Kapalı"; `guard_enable` "Turn on in Accessibility settings" / "Erişilebilirlik ayarlarından aç"; `guard_restricted_hint` "Installed the APK from GitHub? On Android 13+ open App info → ⋮ → Allow restricted settings first." / "APK'yı GitHub'dan mı yükledin? Android 13+ için önce Uygulama bilgisi → ⋮ → Kısıtlı ayarlara izin ver."; `open_app_info` "Open App info" / "Uygulama bilgisini aç"; `toggle_instagram` "Block Instagram Reels" / "Instagram Reels'i engelle"; `toggle_youtube` "Block YouTube Shorts" / "YouTube Shorts'u engelle"; `links_card_title` "Open links in ScrollGuard" / "Linkleri ScrollGuard'da aç"; `links_instagram` "Instagram links: %1$s" / "Instagram linkleri: %1$s"; `links_youtube` "YouTube links: %1$s" / "YouTube linkleri: %1$s"; link statuses VERIFIED "Verified"/"Doğrulandı", SELECTED "On"/"Açık", NONE "Off"/"Kapalı", DISABLED_BY_USER "Disabled"/"Devre dışı", UNKNOWN "Unknown"/"Bilinmiyor"; `links_hint` "First turn off \"Open supported links\" in the Instagram and YouTube apps, then add the links for ScrollGuard." / "Önce Instagram ve YouTube uygulamalarında \"Desteklenen linkleri aç\" ayarını kapat, sonra linkleri ScrollGuard için ekle."; `links_open_ours` "ScrollGuard link settings" / "ScrollGuard link ayarları"; `links_open_instagram` "Instagram app link settings" / "Instagram uygulaması link ayarları"; `links_open_youtube` "YouTube app link settings" / "YouTube uygulaması link ayarları"; `browser_card_title` "Clean browser" / "Temiz tarayıcı"; `browser_instagram` "Instagram · Following" / "Instagram · Takip edilenler"; `browser_youtube` "YouTube · Subscriptions" / "YouTube · Abonelikler"; `paste_label` "Paste a Reel or Short link" / "Reel veya Short linki yapıştır"; `paste_open` "Open" / "Aç"; `stats_today` "Blocked today: %1$d" / "Bugün engellenen: %1$d"; `stats_total` "Total: %1$d" / "Toplam: %1$d"; `diag_title` "Diagnostics" / "Tanılama"; `diag_reels` "Test Reels block" / "Reels engelini test et"; `diag_shorts` "Test Shorts block" / "Shorts engelini test et"; `diag_prompt` "Test Suggestion Prompt" / "Öneri ekranını test et"; app-level toast `toast_app_missing` "App not installed" / "Uygulama yüklü değil"; `toast_no_link` "No link found" / "Link bulunamadı".

- [ ] **Step 1: Write the failing tests**

```kotlin
// SetupGuardScreenTest (createComposeRule)
@Test fun `inactive guard shows off status and enable button`()   // accessibilityEnabled=false → "Off" and "Turn on in Accessibility settings" exist
@Test fun `toggle calls back with new value`()                    // click "Block Instagram Reels" switch row → onToggleInstagramGuard(false) when it was true
@Test fun `paste field opens typed link`()                        // performTextInput("https://youtu.be/abc") into node with "Paste a Reel or Short link", click "Open" → onOpenPastedLink("https://youtu.be/abc")
@Test fun `stats show counts`()                                   // blockedToday=3,totalBlocked=10 → "Blocked today: 3", "Total: 10"

// MainClientActivitySmokeTest — replace the sample assertions:
// "ScrollGuard Setup & Diagnostics" displayed; "Test Reels block", "Test Shorts block", "Test Suggestion Prompt" → performScrollTo().assertIsDisplayed()
```

- [ ] **Step 2:** Run `:feature-guard:testDebugUnitTest :app:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3:** Implement the screen and loader; `MainClientActivity` keeps state in `remember { mutableStateOf(loader.load()) }`, reloads in `LifecycleEventEffect(Lifecycle.Event.ON_RESUME)`, writes toggles to `GuardPreferences` then reloads. Every `startActivity` for another app's settings is wrapped in `runCatching` with `toast_app_missing`. Diagnostics: prompt → `GuardPromptActivity.intent(this, PromptReason.TEST)`; Reels/Shorts tests and clean-browser buttons are no-ops until Task 9.
- [ ] **Step 4:** Re-run. Expected: PASS.
- [ ] **Step 5: Commit** `feat: real setup screen with status, toggles, stats and diagnostics`.

---

### Task 9: WebView clean client (app)

**Files:**
- Create: `app/src/main/kotlin/com/reels/scrollguard/client/WebClientActivity.kt`
- Create: `app/src/main/kotlin/com/reels/scrollguard/client/ScrollGuardBridge.kt`
- Modify: `app/src/main/AndroidManifest.xml`, `MainClientActivity.kt`, app `strings.xml` (both)
- Test: `app/src/test/kotlin/com/reels/scrollguard/client/WebClientActivityTest.kt`

**Interfaces:**
- Consumes: `WebClientNavigator`, `NavigationAction`, `ClientMode`, `ContentScript`, `scriptSource`, `Notice` (Task 4); `LaunchUrlResolver.resolve` / `fromPastedText` (Task 3); `SuggestionCard`, `ActivityText`, `ScrollGuardTheme` (Task 6).
- Produces: `WebClientActivity.Companion`: `const val EXTRA_URL = "com.reels.scrollguard.extra.URL"`, `fun intent(context: Context, url: String): Intent`; `class ScrollGuardBridge(private val onRoute: (String) -> Unit, private val onEnded: () -> Unit, private val onSwipe: (String) -> Unit)` with `@JavascriptInterface` methods `onSpaRouteChanged(url: String)`, `onSingleReelEnded()`, `onSingleShortEnded()`, `onSwipeAttempted(surface: String)` (each forwards via the main-thread `Handler`).

Copy (EN / TR): `client_single_mode` "Single video" / "Tek video"; `client_feed` "Feed" / "Akış"; `client_close` "Close" / "Kapat"; `client_ended_title` "Video finished" / "Video bitti"; `client_replay` "Replay" / "Tekrar izle"; `client_go_feed` "Go to feed" / "Akışa git"; `notice_surface_blocked` "Reels, Explore and Shorts are blocked in ScrollGuard" / "Reels, Keşfet ve Shorts ScrollGuard'da engelli"; `notice_one_item` "One video at a time — use Feed to go back" / "Bir seferde tek video — geri dönmek için Akış'a dokun"; `notice_swipe_off` "Swiping is off here" / "Burada kaydırma kapalı".

- [ ] **Step 1: Write the failing tests** (Robolectric; WebView is a shadow, so tests cover launch resolution and chrome only)

```kotlin
@Test fun `launch without a supported link finishes`()          // ActivityScenario with plain Intent → activity finishing
@Test fun `launch with single reel shows single video chip`()     // intent(ctx, "https://www.instagram.com/reel/ABC123/") → "Single video" displayed
@Test fun `bridge callbacks run on the main thread`()             // ScrollGuardBridge(...).onSpaRouteChanged("u") from a background Thread; shadowOf(getMainLooper()).idle(); recorded url == "u"
```

- [ ] **Step 2:** Run `:app:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3:** Implement the activity as the spec describes: launch URL = `EXTRA_URL` ?: `LaunchUrlResolver.resolve(action, dataString, EXTRA_TEXT)`; `navigator.start` → `Load` (loadUrl), `OpenExternal` (open + finish), else finish with `toast_no_link`. WebView: JS + DOM storage on, `mediaPlaybackRequiresUserGesture = false`, third-party cookies on, bridge added under `ContentRuleScripts.JS_BRIDGE_NAME`. `shouldOverrideUrlLoading` handles main-frame only (`Allow`/`Ignore` → false; `Load` → loadUrl + notice, true; `Cancel` → notice, true; `OpenExternal` → `ACTION_VIEW` + `CATEGORY_BROWSABLE`, toast on `ActivityNotFoundException`, true). Inject `scriptSource(navigator.currentScript())` in `onPageCommitVisible` and `onPageFinished` and after SPA `Allow`. Swipe notice throttled to one per 3 s. End overlay with `SuggestionCard` + Replay / Go to feed / Close. Back: exit fullscreen → `goBack()` → finish. Fullscreen through `onShowCustomView`/`onHideCustomView` on the decor view, hiding system bars with `WindowInsetsControllerCompat`. `webView.destroy()` in `onDestroy`.
- [ ] **Step 4:** Manifest: register `.client.WebClientActivity` (`exported=true`, `configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"`) with a VIEW filter (`DEFAULT`, `BROWSABLE`, schemes `http`/`https`, hosts from `DeviceSetupHelper.INSTAGRAM_HOSTS` + `YOUTUBE_HOSTS`) and a SEND `text/plain` filter. Wire `MainClientActivity` clean-browser, paste (`fromPastedText`, toast `toast_no_link` on null) and diagnostics (`https://www.instagram.com/reels/`, `https://m.youtube.com/shorts`) callbacks.
- [ ] **Step 5:** Run `./gradlew --no-daemon test assembleDebug`. Expected: BUILD SUCCESSFUL, all tests PASS.
- [ ] **Step 6: Commit** `feat(client): scroll-free WebView client for Instagram and YouTube`.

---

### Task 10: Icon, night theme and release signing

**Files:**
- Create: `app/src/main/res/drawable/ic_launcher_foreground.xml` (108 dp vector: shield with a stop bar), `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml` (background `@color/ic_launcher_background` = `#3949AB`, foreground, monochrome = foreground), `app/src/main/res/values/colors.xml`, `app/src/main/res/values-night/themes.xml` (parent `android:Theme.Material.NoActionBar`)
- Modify: `app/src/main/AndroidManifest.xml` (`android:icon`, `android:roundIcon`), `app/build.gradle.kts`

- [ ] **Step 1:** Add icon and night theme resources; point the manifest at them.
- [ ] **Step 2:** In `app/build.gradle.kts`, load `rootProject.file("keystore.properties")` (keys `storeFile`, `storePassword`, `keyAlias`, `keyPassword`) when it exists, create `signingConfigs.release` from it, and set `buildTypes.release.signingConfig = signingConfigs.findByName("release")`.
- [ ] **Step 3:** Run `./gradlew --no-daemon assembleDebug assembleRelease`. Expected: BUILD SUCCESSFUL; without `keystore.properties` the release APK is `app-release-unsigned.apk`.
- [ ] **Step 4: Commit** `build: launcher icon, dark theme and optional release signing`.

---

### Task 11: CI, README and license

**Files:**
- Create: `.github/workflows/android.yml`, `README.md`, `LICENSE`

- [ ] **Step 1:** Workflow on push/PR to `main`: `actions/checkout@v4`, `actions/setup-java@v4` (temurin 17), `gradle/actions/setup-gradle@v4`, `./gradlew test assembleDebug`, `actions/upload-artifact@v4` with `app/build/outputs/apk/debug/app-debug.apk` named `ScrollGuard-debug`.
- [ ] **Step 2:** `LICENSE`: MIT, `Copyright (c) 2026 <git user.name>`.
- [ ] **Step 3:** `README.md` (English, then a "Türkçe" section): CI badge, one-paragraph pitch, features, how it works (module diagram as a list: core-policy / feature-guard / app), install from Releases, setup steps (restricted settings on Android 13+, accessibility, turning off "Open supported links" in the official apps then adding ScrollGuard links, share sheet, paste field), privacy statement, known limitations (Google sign-in blocked in WebView; heuristics depend on Instagram/YouTube app versions; no on-device tests), manual test checklist, build from source (`./gradlew test assembleDebug`, JDK 17), tech stack, license.
- [ ] **Step 4:** Run `./gradlew --no-daemon test` once more. Expected: PASS.
- [ ] **Step 5: Commit** `docs: add README, MIT license and CI workflow`.

---

### Task 12: Publish to GitHub with a signed release

- [ ] **Step 1:** `gh repo create ejdenal1/ScrollGuard --public --source . --remote origin --description "Android app that stops endless scrolling on Instagram Reels and YouTube Shorts — watch a single shared video, then get a nudge to do something better." --push`. Expected: repo URL printed, `main` pushed.
- [ ] **Step 2:** `gh repo edit ejdenal1/ScrollGuard --add-topic android,kotlin,jetpack-compose,accessibility-service,digital-wellbeing,webview`.
- [ ] **Step 3:** Watch the first CI run once: `gh run watch` on the newest run. Expected: success. On failure, fix, commit, push.
- [ ] **Step 4:** Generate the release keystore outside the repo at `C:\Users\Deniz\Documents\ScrollGuard-signing\scrollguard-release.jks` with JBR `keytool` (RSA 4096, validity 10000 days, alias `scrollguard`, random 24-char password) and write `keystore.properties` in the repo root (gitignored). Confirm `git status` does not list it.
- [ ] **Step 5:** `./gradlew --no-daemon assembleRelease`; verify with `apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk` (build-tools 35.0.0). Copy to `ScrollGuard-v1.0.0.apk` in the scratchpad.
- [ ] **Step 6:** `gh release create v1.0.0 <apk> --title "ScrollGuard 1.0.0" --notes <features + setup summary>`. Expected: release URL printed; `gh release view v1.0.0` lists the APK asset.
