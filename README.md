# Nexly for Android

Nexly is a Kotlin and Jetpack Compose social reader and local photo journal. The 1.8 review branch runs independently on your device. Its built-in contributors are fictional examples. The separate web preview under `src/` does not power the Android application.

## Try the Android build

1. Open the [Android workflow](https://github.com/OmniPy1/nexly/actions/workflows/build-apk.yml), select a successful run for this branch and download **Nexly-Android**. Extract the ZIP. Use **Nexly-release-preview.apk** for a non-debuggable test install. Check the included checksum and build record.
2. Choose **Get started**, enter a display name, choose a palette and create a local profile. Your posts, replies, reactions, collections and other changes remain on this device.
3. Tap a creator circle to explore their cover, biography, posts and gallery. Tap a photo for full screen. Double tap to zoom or use a pinch gesture. Tap the pencil to write your own post with an optional photo or MP4 and a description.
4. Tap the layer icon for **Nexly Labs**. Open **Appearance** to change the whole app or **Navigation** to try a layout, save it and apply it. Use the account row to switch profiles. The avatar menu also leads to Saved, lists and trending topics.
5. Use **Backup & recovery** before experimenting with packs. Configurations exclude credentials, posts, drafts and photos. Deleting a local profile removes its private data.

## X access

There is no cookie-based sign-in or scraping in this Android branch. The OAuth adapter is disabled for the review builds. The standard X Developer Agreement restricts substitute clients. An approved product use case or separate authorization is required before enabling live X access. The [capability and privacy matrix](docs/X-API.md) covers API permissions, costs, limits and untested behavior.

Messages opens X externally. Check the identity shown there. Following is chronological, the creator row opens profiles and Watching filters loaded posts. Nexly does not simulate X's ranked timeline, stories, unread counts or a live inbox.

## Building and verifying

Use JDK 17, Android SDK platform 35, build tools 35.0.0 and Gradle 8.11.1. With the SDK configured, run the following in `android/`.

```sh
gradle testDebugUnitTest assembleDebug assembleRelease assembleDebugAndroidTest lintDebug
```

Use an empty test emulator for `gradle connectedDebugAndroidTest`. The UI scenario expects a fresh installation and creates a local test profile. The Actions workflow verifies signatures and package metadata and runs on API 28, 35 and 37 emulators. See [implementation status](docs/IMPLEMENTATION.md) for run evidence and gaps.

| Variant | Application ID | Signing |
|---|---|---|
| Debug | `app.nexly.client.debug` | Android debug key |
| Release preview | `app.nexly.client.preview` | Temporary build key, for evaluation |
| Production | `app.nexly.client` | Requires a separately secured signing key |

**Do not reuse the signing key from older public commits.** It cannot be trusted. The two test packages can coexist with each other and the previous installation. Each hosted build may have a different test key. Replacing a package signed with another key may require uninstalling it and losing its local data. Never remove the original app just to try this preview.

Production signing uses the environment variables `NEXLY_KEYSTORE` (path to a protected keystore), `NEXLY_STORE_PASSWORD`, `NEXLY_KEY_ALIAS` and `NEXLY_KEY_PASSWORD`. The verification workflow never imports a production key. No store release or key rotation is implied.

## Project references

- [Feature checklist and engineering decisions](docs/IMPLEMENTATION.md)
- [Nexly Labs and design system](docs/LABS.md)
- [API access and account boundaries](docs/X-API.md)
- [Limitations and release criteria](docs/LIMITATIONS.md)
- [Original Android project directive](docs/DIRECTIVE.txt)
