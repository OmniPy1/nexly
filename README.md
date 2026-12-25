# Nexly

Nexly is a privacy-focused native Android client for X (Twitter), written in Kotlin with Jetpack Compose. It lives in `android/`. The app is fully native. The only WebView is the login screen that captures your X session cookies.

Like QuaX and other open-source clients, Nexly can talk to X's own **web GraphQL endpoints** with your session cookies, so it does not use paid API credits. The official X API (OAuth 2.0 PKCE) is still there as a fallback.

> **Unofficial path warning.** The web GraphQL path is not an official X API. X can change it without notice, rate-limit it, or lock or suspend accounts that use third-party clients this way. Use an account you are willing to risk.

## Features (1.7.0)

- **Free web GraphQL path.** Home (Following, plus For You), profiles and their posts, search, bookmarks, lists, threads, following and followers, and Trends, plus like, repost, bookmark, post, reply, quote and delete. Auth uses the `auth_token` and `ct0` cookies, the `x-csrf-token` header and the public web bearer token. Every query ID and feature flag is in [`data/GraphQL.kt`](android/app/src/main/java/app/nexly/client/data/GraphQL.kt).
- **Graceful errors.** A 429 shows "rate limited, try again in N min". An expired cookie asks you to sign in again. If the web path fails and the account also has an OAuth token, Nexly falls back to the official API.
- **Multiple accounts.** Web and OAuth accounts can be mixed and switched in Settings.
- **Downloads.** Every photo and video has a download button that opens a bottom sheet:
  - Photos: original, large, medium or small, as JPG, PNG or WebP, served straight from X's CDN.
  - Videos: every MP4 variant, with the best bitrate preselected.
  - Saving goes through MediaStore (Pictures/Nexly) or DownloadManager (Downloads/Nexly), with progress and a snackbar.
- **Trends tab.** Live Explore trends on the web path, with labelled suggestions as a fallback.
- **Composer.** Replies, quote posts and drafts, which are saved on close and can be reopened.
- **Custom feeds.** Saved searches that get their own chip on Home, with an optional media-only filter.
- **Mute rules.** Hide posts by word, @user or regex. The rules apply everywhere and stay on this phone.
- **Offline cache.** Nexly keeps the last Home timeline and shows it when you're offline.
- **Share as image.** Renders a post as an AMOLED card PNG and opens the share sheet.
- **Design.** AMOLED-first themes and a floating, solid (not glass) capsule nav. Springy, bouncy motion uses `spring()` with medium-low stiffness and medium bouncy damping. The Welcome screen has an animated wave backdrop.
- **Device-aware smoothness.** Nexly detects the panel refresh rate and requests a matching frame rate. Low-RAM phones get calmer motion automatically.
- **Nexly Labs (Mods & Tweaks).** Theme, density, type size, action bar (full, compact or minimal), media grid (grid, carousel or stack), where saves go (X bookmark, local or both), swipe gestures, double-tap to like, nav labels, the offline cache and data saver. All settings persist, and backup and restore uses JSON.

## Signing in

1. **Sign in with X (recommended).** Tap **Sign in with X** on the Welcome screen. It opens the real `x.com` login in a WebView, so your password goes only to X. Once X sets `auth_token`, `ct0` and `twid`:
   - Nexly reads only those three cookies through `CookieManager`.
   - It stores them in `EncryptedSharedPreferences`, backed by the Android Keystore.
   - It clears the WebView cookie jar.
   - To add more accounts, use **Settings → Add account with X web sign-in**.
2. **Official X API (OAuth fallback).** Tap **Use the official X API (OAuth) instead**. This uses OAuth 2.0 PKCE in a Custom Tab and needs API credits on the developer app, so feeds may come back empty when credits run out.

Sign out removes that account's cookies and tokens from the phone.

## Building

GitHub Actions (`.github/workflows/build-apk.yml`) builds debug and release APKs on every push to `main` and uploads them as the `Nexly-debug-apk` and `Nexly-release-apk` artifacts.

To build locally (JDK 17, Android SDK platform 35, build-tools 35.0.0, Gradle 8.11.1):

```sh
cd android
echo "sdk.dir=$ANDROID_HOME" > local.properties
gradle assembleDebug assembleRelease
```

The release build is signed with the debug key so it can be sideloaded.

## Updating GraphQL query IDs

When X ships a new web build, calls can start failing with 400 or 404 errors. To fix them, copy fresh `queryId` and `features` values from [fa0311/twitter-openapi `placeholder.json`](https://github.com/fa0311/twitter-openapi/blob/main/src/config/placeholder.json) into `GraphQL.kt`. Nothing else needs to change.

## Privacy

- No analytics, no ads and no third-party SDKs. Network calls go only to X (`x.com`, `api.x.com`, `pbs.twimg.com` and `video.twimg.com`).
- Session cookies are encrypted at rest and never logged. No cookies or secrets are in this repository.
- Drafts, mute rules, custom feeds, local saves and the offline cache stay on the device, and `allowBackup` is off.
- The bearer token in `GraphQL.kt` is the public token the x.com web app ships to every visitor. It is not a secret.

## Known gaps

See [docs/LIMITATIONS.md](docs/LIMITATIONS.md). These are the main ones:
- Following and unfollowing accounts on the web path isn't wired yet (it needs OAuth).
- Lists need OAuth on the web path.
- Alerts on the web path are a mentions search, not the notifications timeline.
- Direct messages aren't supported.
