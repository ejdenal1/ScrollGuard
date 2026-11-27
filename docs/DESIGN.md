# ScrollGuard — Completion Design

_Date: 2026-11-27_

## Intent

ScrollGuard is an Android app that stops endless scrolling on Instagram Reels and
YouTube Shorts, while still letting the user watch a single Reel/Short a friend
shared. The owner wants (1) an app they can actually install and use every day and
(2) a clean, public portfolio repository on GitHub.

The policy engine (`core-policy`) is already written and unit-tested: URL routing,
official-app screen classification, WebView content scripts and activity
suggestions. Everything Android-side (`feature-guard`, `app`) is a stub. This design
covers wiring the engine into a working app.

## Goals

- **Guard in the official apps**: an Accessibility Service watches the Instagram and
  YouTube apps; when the Reels/Shorts tab or player is detected it presses Back and
  shows a productive-activity suggestion.
- **Clean web client**: an in-app WebView for instagram.com / m.youtube.com that hides
  Reels, Explore and Shorts, keeps Instagram on the Following feed and YouTube on
  Subscriptions, and plays a shared single Reel/Short with swiping and looping
  disabled; when it ends, a suggestion card appears.
- **Ways in**: links (`https://instagram.com/...`, `youtube.com`, `youtu.be`) when
  ScrollGuard is set as the default handler, the Android share sheet ("Share →
  ScrollGuard"), and a "paste a link" field on the home screen.
- **Setup screen**: live status of the accessibility service and link handling, with
  buttons that open the right system settings; per-app guard toggles; "blocked today"
  counter; diagnostics (test Reels block, test Shorts block, test suggestion prompt).
- **Languages**: English (default) and Turkish (`values-tr`), chosen by device locale,
  including all 18 activity suggestions.
- **Distribution**: public GitHub repo with README, CI (tests + debug APK on every
  push) and a signed release APK attached to a GitHub Release.

## Non-goals

- No backend, accounts, analytics or network calls of our own. Nothing leaves the
  device; the accessibility service only reads view ids / content descriptions
  locally to classify the screen.
- No Play Store release, no tamper-proofing (the user can always turn the guard off).
- No instrumented (on-device) test suite in this round — no device is available.

## Anti-goals

- Blocking a single Reel/Short the user deliberately opened through ScrollGuard.
- Reload / Back loops (e.g. Instagram rewriting the URL and us redirecting forever,
  or pressing Back repeatedly on one screen).
- Committing secrets: the test CA private key in
  `app/src/androidTest/assets/test_ca_bundle.pem`, the release keystore and its
  passwords stay out of git.

## Constraints

- minSdk 29, target/compile 35, Kotlin 2.0.20, AGP 8.6, Compose BOM 2025.02.
- Android 13+ blocks accessibility services of sideloaded APKs until the user taps
  "Allow restricted settings" in App info — setup screen and README must explain it.
- Android 12+: the user can only pick ScrollGuard for instagram.com / youtube.com
  links after turning off "Open supported links" for the official apps (they own
  verified domains). The setup screen links to those settings.
- Google blocks Google-account sign-in inside embedded WebViews, so YouTube
  Subscriptions may require sign-in that does not work in the WebView. Shared
  Shorts/videos work without sign-in. Documented as a known limitation; we do not
  spoof the user agent to get around it.
- `gradle.properties` currently pins `org.gradle.java.home` to a local PyCharm path;
  it must be removed so CI and other machines can build.

## Approaches considered

1. **Both layers: accessibility guard + clean web client (chosen by the owner).**
   Uses all of the existing engine. Covers people who keep the official apps and
   gives a scroll-free way to watch shared single items.
2. Accessibility guard only. Simpler, but a friend's Reel can never be watched, and
   the existing URL router and content scripts would be dead code.
3. Web client only. No need for accessibility permission, but the official apps stay
   unguarded, which is where most scrolling happens.

Block behaviour chosen by the owner: **Back + suggestion** (alternatives were silent
Back, or a suggestion with a "continue anyway" button).

## Design

### core-policy (pure Kotlin, JVM-tested)

Existing code stays. Two small pure additions so the Android code stays thin:

- `GuardDecisionEngine` — input: package, `OfficialScreenClassification`, per-app
  enabled flags, `nowMs`. Output: `None` or `Block(surface, reason)`. Enforces a
  per-package cooldown (≈2 s) so Back is not spammed.
- `WebClientNavigator` — state machine for the web client. Modes: `Feed(surface)` and
  `Single(surface, itemId, url)`. Given a main-frame navigation or an SPA route change
  it returns `Load(url)`, `Allow`, `OpenExternal(url)`, `ShowBlocked(fallback, reason)`
  and which content script to inject. Rules:
  - Initial URL decides the mode (single Reel/Short → Single, otherwise Feed).
  - In Single mode, navigating to a *different* Reel/Short is blocked (back to the
    original item); the Following/Subscriptions feed is still reachable via a button.
  - `RedirectFeed` is applied on real navigations; on SPA route changes only
    `BlockSurface` and single-mode violations are acted on (avoids reload loops when a
    site rewrites its own URL). A loop guard stops after 3 identical redirects in 3 s.
  - `UnwrapRedirect` is followed (the router already caps depth).
- `LaunchUrlResolver` — picks the URL to open from a VIEW intent's data or a SEND
  intent's text (via `UrlPolicyRouter.extractShareUrl`).

### feature-guard (Android library)

- `AppGuardAccessibilityService` — on window state/content events from Instagram or
  YouTube, debounced (~250 ms), walks `rootInActiveWindow` (bounded: ~2000 nodes,
  depth 40, recycles nodes below API 33) into `ScreenNodeSnapshot`s, classifies, asks
  `GuardDecisionEngine`, and on `Block` performs `GLOBAL_ACTION_BACK`, increments the
  counter and launches `GuardPromptActivity`.
- `GuardPreferences` — SharedPreferences: Instagram/YouTube guard toggles (default
  on), blocked-today counter (resets by date) and total.
- `DeviceSetupHelper` — real implementation: reads
  `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES`; on API 31+ maps
  `DomainVerificationManager` user state for the declared hosts to
  `LinkHandlingStatus` (`DISABLED_BY_USER` / `VERIFIED` / `SELECTED` / `NONE`),
  `UNKNOWN` below 31 or on error. Intent builders for accessibility settings,
  app-info, and "open by default" settings (ours and the official apps').
- `GuardPromptActivity` — translucent activity with a Compose card: why it appeared,
  a suggestion from `SuggestionRepository` (localized), buttons **I'll do it** (goes to
  the home screen), **Another one**, **Close**. Started with
  `GuardBroadcasts.ACTION_SHOW_SUGGESTION_PROMPT` plus a reason extra.
- `SuggestionCard` composable — shared by the prompt and the web client's end card.
- `ActivityText` — maps activity id → localized title/description string resources.
- `SetupGuardScreen` — scrollable cards: official-app guard (status + enable button +
  restricted-settings hint + toggles), link handling (status per platform + buttons),
  clean browser (open Instagram Following / YouTube Subscriptions, paste a link),
  today's stats, diagnostics. Status refreshes on resume.

### app

- `MainClientActivity` — hosts `SetupGuardScreen` and wires its callbacks.
- `client/WebClientActivity` — Compose top bar + `WebView` (JS, DOM storage, cookies,
  autoplay). `shouldOverrideUrlLoading` and the `ScrollGuardBridge` JS interface
  (`onSpaRouteChanged`, `onSingleReelEnded`, `onSingleShortEnded`, `onSwipeAttempted`)
  delegate to `WebClientNavigator`; bridge calls hop to the main thread. Scripts from
  `ContentRuleScripts` are injected on page commit/finish and after SPA route changes
  (they are idempotent). Single mode shows a mode chip and, on end, an overlay with
  `SuggestionCard` + **Replay** / **Go to feed** / **Close**. Swipe attempts show a
  throttled hint. Back goes back in WebView history first. Fullscreen video via
  `onShowCustomView`. Exported with VIEW intent filters for the IG/YT hosts and a
  SEND `text/plain` filter.
- Adaptive launcher icon (vector), Material 3 theme with dynamic color + dark mode.

### Build, repo, release

- Remove `org.gradle.java.home` from `gradle.properties`; add `.gitignore`
  (build dirs, `.gradle`, `.kotlin`, `local.properties`, `.idea`, keystores,
  `keystore.properties`, the test CA private-key bundle) and `.gitattributes`
  (`gradlew` LF + executable).
- Release signing reads an optional `keystore.properties` (gitignored); without it,
  release builds are unsigned so CI still works. A keystore is generated locally,
  outside the repo, and the owner is told to back it up.
- GitHub Actions: JDK 17, `./gradlew test assembleDebug`, upload debug APK artifact.
- Public repo `ejdenal1/ScrollGuard`, English README (features, how it works,
  setup steps incl. restricted settings and link handling, limitations, architecture,
  build instructions) with a Turkish section; `LICENSE` (MIT); release `v1.0.0` with
  the signed APK.
- History: one commit for the existing code, then one commit per feature area.

### Testing

- JVM tests for `GuardDecisionEngine`, `WebClientNavigator`, `LaunchUrlResolver`
  alongside the existing core-policy suites.
- Robolectric tests: `DeviceSetupHelper` (enabled-service parsing), `GuardPreferences`
  (daily reset), `SetupGuardScreen` and `GuardPromptActivity` render, the existing app
  smoke test (updated to the new labels).
- Manual on-device check is left to the owner (no device here); README lists it.

## Left to the builder

Exact copy text and Turkish translations, card layout and spacing, icon artwork,
debounce/cooldown numbers within the ranges above, how the node walker is split into
functions.
