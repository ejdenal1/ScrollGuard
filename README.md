# ScrollGuard

[![Android CI](https://github.com/ejdenal1/ScrollGuard/actions/workflows/android.yml/badge.svg)](https://github.com/ejdenal1/ScrollGuard/actions/workflows/android.yml)
[![Latest release](https://img.shields.io/github/v/release/ejdenal1/ScrollGuard)](https://github.com/ejdenal1/ScrollGuard/releases/latest)
![minSdk 29](https://img.shields.io/badge/minSdk-29-blue)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

**Watch what friends send. Skip the endless feed.**

ScrollGuard is an Android app that stops doom-scrolling on **Instagram Reels** and
**YouTube Shorts**. It still lets you watch the *one* video a friend shared, then it nudges
you toward something better than the next swipe: a stretch, a walk, a page of a book.

> 🇹🇷 Türkçe açıklama için [aşağıya](#türkçe) bakın.

## Features

- **Guard inside the official apps.** An accessibility service spots the Reels tab/player
  in Instagram and the Shorts tab/player in YouTube, presses **Back** and shows an activity
  suggestion. A cooldown keeps it from pressing Back over and over.
- **Clean browser.** A built-in WebView for instagram.com and m.youtube.com that:
  - keeps Instagram on the **Following** feed and YouTube on **Subscriptions**,
  - hides Reels, Explore and Shorts links, shelves and tabs,
  - plays a **single shared Reel/Short** with swiping and looping turned off, and shows a
    suggestion card when it ends,
  - refuses to move on to another Reel/Short while you are watching one.
- **Three ways in:** set ScrollGuard as the app for Instagram/YouTube links, use
  **Share → ScrollGuard**, or paste a link on the home screen.
- **Setup & diagnostics screen** with live status, one-tap shortcuts to the right system
  settings, per-app toggles, a "blocked today" counter and test buttons.
- **18 built-in activity suggestions** in 6 categories, never the same one twice in a row.
- **English and Turkish**, light and dark theme (Material You colors on Android 12+).
- **Private by design:** no accounts, no analytics, no network calls of its own. Screen
  content is read on the device only to classify it.

## Install

1. Download `ScrollGuard-v1.0.0.apk` from the [latest release](https://github.com/ejdenal1/ScrollGuard/releases/latest)
   and open it on your phone (allow installing from your browser/file manager if asked).
2. Open ScrollGuard and follow the cards on the home screen:

| Step | What to do |
| --- | --- |
| Allow restricted settings (Android 13+) | Sideloaded apps can't use accessibility until you allow it: **App info → ⋮ → Allow restricted settings**. The "Open App info" button takes you there. |
| Turn on the guard | **Turn on in Accessibility settings** → *ScrollGuard Reels & Shorts Guard* → on. |
| Open links in ScrollGuard (optional) | First turn off **Open supported links** for the Instagram and YouTube apps (buttons on the screen), then in **ScrollGuard link settings** add all links. |
| Share instead (no setup) | In Instagram/YouTube tap **Share → ScrollGuard** on any Reel or Short. |

Requires Android 10 (API 29) or newer.

## How it works

```mermaid
flowchart LR
    subgraph APP [app]
        Main[MainClientActivity<br/>setup screen]
        Web[WebClientActivity<br/>WebView + JS bridge]
    end
    subgraph GUARD [feature-guard]
        Service[AppGuardAccessibilityService]
        Prompt[GuardPromptActivity]
        Setup[SetupGuardScreen / DeviceSetupHelper / GuardPreferences]
    end
    subgraph CORE [core-policy · pure Kotlin]
        Router[UrlPolicyRouter]
        Nav[WebClientNavigator]
        Classifier[OfficialAppScreenClassifier]
        Engine[GuardDecisionEngine]
        Scripts[ContentRuleScripts]
        Suggest[SuggestionRepository]
    end
    Main --> Setup
    Main --> Web
    Web --> Nav --> Router
    Web --> Scripts
    Service --> Classifier
    Service --> Engine
    Service --> Prompt --> Suggest
```

- **`core-policy`** is a plain Kotlin/JVM module with all decisions and no Android code, so it
  is fully unit-tested:
  - `UrlPolicyRouter` classifies any link (https, `intent://`, `instagram://`, `vnd.youtube:`,
    `l.instagram.com` / YouTube redirect shims) into *allow feed*, *redirect to feed*,
    *single Reel/Short*, *block*, *unwrap* or *external*. It normalizes paths, so
    percent-encoding and dot-segment tricks don't get past it.
  - `WebClientNavigator` is the web client's state machine (feed vs. single-item mode,
    SPA route changes, history navigation, redirect-loop guard).
  - `OfficialAppScreenClassifier` recognizes Reels/Shorts screens from accessibility node
    ids and labels (English and Turkish UI).
  - `GuardDecisionEngine` applies per-app toggles and the Back cooldown.
  - `ContentRuleScripts` are the idempotent JavaScript snippets injected into the WebView.
    They hide surfaces, lock scrolling, disable looping and report SPA route changes and
    video completion through `window.ScrollGuardBridge`.
- **`feature-guard`** is the Android library with the accessibility service, preferences,
  setup screen, suggestion prompt and shared Compose UI.
- **`app`** holds the launcher activity and the WebView client.

## Known limitations

- **Google sign-in inside the WebView is blocked by Google.** Single shared Shorts/videos work
  without signing in; the Subscriptions feed may ask you to sign in. ScrollGuard does not spoof
  its user agent to get around this.
- Screen detection in the official apps relies on view ids and labels, which Instagram and
  YouTube can change in an update. A Reel opened inside an Instagram DM is also blocked by the
  guard; share it to ScrollGuard to watch it.
- Tests run on the JVM (JUnit + Robolectric). There is no on-device test suite yet; see the
  manual checklist below.

## Manual test checklist

- [ ] Guard on: open the Reels tab in Instagram → you are sent back and see a suggestion.
- [ ] Guard on: open Shorts in YouTube → same, and "Blocked today" goes up.
- [ ] Toggle "Block Instagram Reels" off → Reels open normally.
- [ ] Diagnostics → *Test Reels block* → lands on the Following feed with a "blocked" message.
- [ ] Share a Reel to ScrollGuard → it plays once, swiping shows "Swiping is off here", and a
      suggestion card appears at the end.
- [ ] Back from a profile opened from a single Reel → still no swiping into other Reels.

## Build from source

```bash
git clone https://github.com/ejdenal1/ScrollGuard.git
cd ScrollGuard
./gradlew test assembleDebug   # JDK 17+, Android SDK 35
```

The debug APK lands in `app/build/outputs/apk/debug/`. To sign a release build, create a
`keystore.properties` file in the project root (it is git-ignored):

```properties
storeFile=/absolute/path/to/your-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

and run `./gradlew assembleRelease`.

## Tech stack

Kotlin 2.0 · Jetpack Compose + Material 3 · Android WebView + `androidx.webkit` ·
AccessibilityService · JUnit 4 · Robolectric · Gradle version catalogs · GitHub Actions.

## License

[MIT](LICENSE)

---

## Türkçe

**Arkadaşlarının gönderdiğini izle, sonsuz akışı atla.**

ScrollGuard, **Instagram Reels** ve **YouTube Shorts**'ta sonsuz kaydırmayı durduran bir
Android uygulamasıdır. Bir arkadaşının paylaştığı *tek* videoyu izlemene izin verir, sonra
bir sonraki kaydırma yerine daha iyi bir şey önerir: esneme, yürüyüş, birkaç sayfa kitap.

### Özellikler

- **Resmi uygulamalarda koruma:** Erişilebilirlik servisi Instagram'da Reels, YouTube'da Shorts
  ekranını algılayınca **geri** tuşuna basar ve bir aktivite önerisi gösterir.
- **Temiz tarayıcı:** Instagram'ı **Takip edilenler**, YouTube'u **Abonelikler** akışında tutar.
  Reels, Keşfet ve Shorts'u gizler. Paylaşılan tek bir Reel/Short'u kaydırmadan ve tekrar
  başlatmadan oynatır, bitince öneri kartı gösterir.
- **Üç giriş yolu:** varsayılan link açıcı, **Paylaş → ScrollGuard** veya ana ekranda link yapıştırma.
- **Kurulum ekranı:** canlı durum, ilgili ayarlara tek dokunuşla gitme, uygulama başına
  aç/kapa, "bugün engellenen" sayacı ve test butonları.
- **Türkçe ve İngilizce**, açık/koyu tema. Hesap yok, analitik yok; ekran içeriği yalnızca
  cihazda okunur.

### Kurulum

1. [Son sürümden](https://github.com/ejdenal1/ScrollGuard/releases/latest) `ScrollGuard-v1.0.0.apk`
   dosyasını indirip telefonunda aç.
2. **Android 13+:** Uygulama bilgisi → ⋮ → **Kısıtlı ayarlara izin ver** (GitHub'dan yüklenen
   uygulamalarda erişilebilirlik için gerekli).
3. Uygulamada **Erişilebilirlik ayarlarından aç** → *ScrollGuard Reels ve Shorts Koruması* → aç.
4. (İsteğe bağlı) Instagram ve YouTube uygulamalarında **Desteklenen linkleri aç** ayarını kapat,
   sonra **ScrollGuard link ayarları**'ndan tüm linkleri ekle. Ya da hiç ayar yapmadan
   **Paylaş → ScrollGuard** kullan.

### Bilinen sınırlamalar

- Google, WebView içinde Google hesabıyla girişi engelliyor. Bu yüzden paylaşılan tek video
  girişsiz çalışır, ama Abonelikler akışı giriş isteyebilir.
- Resmi uygulamalardaki algılama ekran kimliklerine ve etiketlerine dayanır. Instagram veya
  YouTube bir güncellemeyle bunları değiştirebilir.
