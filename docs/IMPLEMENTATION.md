# Nexly Android 1.8 | Delivery record

Base [1.7.10](https://github.com/OmniPy1/nexly/tree/afe837a3003b74670f8d1ebfc4909275abd1d4c9). The native app lives in [android/](../android). The React prototype and its sample catalog remain separate. Work here applies to the Android application. [Labs](LABS.md) lists each control group. [X capabilities](X-API.md) covers endpoints, scopes, pricing and access. [Release criteria](LIMITATIONS.md) lists gaps.

## Baseline audit

- The native project already had Kotlin, Jetpack Compose, an Android ViewModel, image loading, a client for X and some customization. The old client also collected web session cookies and used unsupported private operations. Per-account data boundaries were incomplete.
- All the original presets produced dark surfaces. The top-level layout had six destinations and a crowded feed. The old profile and player used a sheet and platform video view. Several studio controls had no visible effect.
- The original Android release workflow relied on signing material checked into the repository. There were no native regression tests. The separate web workflow does not build the APK.

## Implementation checklist

A completed item means an implementation exists in this branch. Executed tests are enumerated below. An open item may require platform access, hardware or further engineering. Kotlin paths below are relative to [the native package](../android/app/src/main/java/app/nexly/client).

| Area | Delivered in the review build | Code |
|---|---|---|
| Native architecture | Existing Compose and ViewModel architecture, account-scoped jobs, shared network interface, encrypted account store and versioned settings | MainActivity, NexlyViewModel, data/Network, SessionStore, LocalStore, LookCodec |
| Welcome | Ribbon logo, wave background, setup, name and palette choice. Local profiles use on-device records and clearly identified example creators | ui/Brand, WaveBackdrop |
| Design | AMOLED Grey, Pastel Cloud, Mint & Cream, Sunset Glow, Ocean Breeze, Lavender Mist, Midnight Blue, editable Custom. Graphite and wallpaper choices retained. Shared tokens, readable foregrounds, haptics and motion preferences | theme/NexlyTheme, NexlyTokens, ui/SettingsStyle |
| Navigation | Detached five-slot capsule with insets, icon options, glass, blur fallback, layout preview, apply and restore. Sidebar on wide screens | ui/NexlyApp, FloatingNavigation, StudioDesign |
| Feed | Creator shortcuts, chronological following, tags, lists, saved queries, media, per-account density, mutes, hiding and gesture actions | ui/Timeline, Social, StudioControls |
| Local publication | Private text and image posts, MP4 import with preview, descriptions, replies, quotes, text drafts and deletion | ui/Composer, data/LocalNetwork, PortfolioVideo |
| Local social behavior | Likes, reposts, bookmarks, follow, block and undo operations on the profile's own data. No other person receives these actions | NexlyViewModel, data/LocalNetwork |
| Profiles | Large cover, portrait, name, biography, location, counts, pin, posts, highlights, media, replies, about and people. Local profile editor for photo, cover and details | ui/CreatorProfile, StudioProfile |
| Media | Filterable gallery, swipe paging, pinch and double-tap zoom, Media3 playback, seeking, captions and lifecycle handling | ui/MediaViewer, Social, DownloadSheet |
| Search and alerts | Search posts and people, local tagged topics, saved searches, mentions, replies and watched creators. Messages is an external handoff | ui/Timeline, StudioOrganization |
| Accounts | Active account label, switching and partitioned settings, media, history, drafts and saves. Mismatched actions are rejected | data/SessionStore, LocalStore, NexlyViewModel |
| Labs | Thirteen studio entries, live previews, configuration import, conflict checks, rollback, focus mode, personal preset and four bundled packs | ui/StudioHub, StudioDesign, StudioControls, StudioOrganization, StudioRecovery |
| Smart features | On-device filters and optional topic grouping for up to 100 loaded saves | ui/StudioTopics, StudioOrganization |
| Device support | Data Saver, cache controls, memory and battery diagnostics, reduced motion, automatic or manual display preference | ui/StudioControls, NexlyViewModel |
| Privacy | Encrypted credentials, app-private files, optional screen capture protection, OS backup exclusions, no client secrets in APK | AndroidManifest.xml, auth/Pkce, data/SessionStore, LocalStore |
| X | Official OAuth PKCE adapter and v2 operations behind an explicit grant gate. Local only in these artifacts | auth/Pkce, data/XClient |
| Build | Separate debug and non-debuggable preview packages, isolated signing, verification artifacts, unit and emulator workflows | [Android verification](../.github/workflows/build-apk.yml) |

## Decisions and open work

- [x] Preserve the existing Android architecture and web prototype. Reuse the original media catalog with an additional alpine landscape. The Nexly boards guide layout and the two settings references guide light surfaces. Avoid placeholder interaction counts and pretend X stories.
- [x] Keep the primary bar floating and selection restrained. Hide it for the keyboard, editors, profiles and full-screen media. Preserve timeline state when the palette changes.
- [x] Retire the old WebView and unofficial authentication paths. Keep the old key out of the new workflow. Do not reuse NexVibe credentials, services or deployment settings.
- [ ] Secure a replacement production signing identity and update path. The previous key remains exposed in history. No force push, production signing, publication or user-data migration was performed.
- [ ] Establish express X authorization for the product, configure the registered public client, check the live grant, then test two consenting accounts and error paths. No live authorization or API spending occurred.
- [ ] Do not label on-device ranking as X For You. Full X Chat, push notifications, unlimited social graphs, arbitrary third-party modules and cloud AI are outside the review build. Details are in [release constraints](LIMITATIONS.md).
- [ ] Test accessibility with assistive technology, all combinations of controls, background interruptions, physical hardware, storage pressure, media codecs, real network failures, battery consumption and sustained frame rates. No measured OnePlus 15 or Tab S7 performance claim.

## Verification for the delivered build

[Actions run 51883853672](https://github.com/OmniPy1/nexly/actions/runs/51883853672) built [c4f1a4da](https://github.com/OmniPy1/nexly/commit/c4f1a4da0715f55e23bd558201c98f42c943fc60). The APK artifact, checks and device ZIP digests were compared with GitHub's records.

| Evidence | Result |
|---|---|
| Unit tests | 22 passed across CoreContractsTest, AppearanceTest, MediaPresentationTest and StudioTopicsTest. Coverage includes OAuth structures and parsing, contrast, 15 portable booleans, 36 navigation configurations, 25 gesture pairs, gallery logic, topics and manual rate persistence. |
| Android lint | 0 errors, 13 warnings. See lint report for dependency, SDK and backup API notices. |
| API 28, 35 and 37 | Release preview fresh installation and launch passed on all three emulators. Four debug instrumentation tests per API passed. Each job also checked a cold restart and a rotated, wide window. |
| AccountIsolationTest | Switching under load, stale post actions, private drafts, preferences, saved searches, invalid import rejection and valid restore |
| PortfolioTest | Local publishing, replies, quote, interactions, persistence, search, lists, tag counts, follow and block changes |
| PrivateMediaTest | Selected MP4 copy, preview extraction, removal, portrait resizing, invalid video rejection and private file cleanup |
| NavigationSmokeTest | Profile setup, feed, creator, gallery paging, Labs, all eight requested themes, Navigation preview, publishing, recreation and search |
| Visual review | Matched the supplied layouts by inspection. After the first capture, increased welcome contrast, removed the local startup message covering compose, fixed the default portrait, changed the follower singular and aligned wide controls. The creator row leads to profiles. The bar uses icon styling to respect the older instruction against active background indicators. |
| Signing | Both APKs passed apksigner verification using the temporary Android test key and v2 signatures. Recomputed both APK checksums after download. Neither artifact replaces an existing production installation. |

| Artifact | SHA-256 |
|---|---|
| Nexly-release-preview.apk | `35a31dbe553a8663ed717c7c4077cbaad57f10cb8504a15d3c4081c9010632a3` |
| Nexly-debug.apk | `b11604969be2cce2ff04b2450a91c42d8c5893c272efeddb7131376b15b515a7` |

The test suite runs on emulators with animations disabled. A successful check of a wide window does not measure a physical tablet. The release preview has a verified launch. The longer scripted journeys use the debug APK. The results do not validate all hardware, gesture and accessibility combinations or live X interactions.

## Sign-in follow-up

The owner clarified that the desired experience is to sign in with an existing X account as in QuaX. The prior Android workflow did not pass the OAuth build properties to Gradle. The follow-up connects public client configuration to the existing official sign-in flow. See [account linking](X-API.md#connecting-an-existing-x-identity). No X login, account conversion, transfer of local data or live API validation is claimed for the preview above.
