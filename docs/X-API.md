# Nexly access and account boundaries

Reviewed against X's published documentation on 25 December 2026. No live account request was made. A documented endpoint alone does not establish that this app may use it.

## Release gate

[Section III.A(c) of X's Developer Agreement](https://docs.x.com/developer-terms/agreement) restricts use of licensed material for products that substitute for, or are similar to, X applications. **Do not enable or distribute a live X replacement on the standard agreement.** Obtain express authorization that covers this product, its use of X content and its distribution, or narrow the use case under applicable terms. Purchasing credits does not grant an exception. Review the [Developer Policy](https://docs.x.com/developer-terms/policy) and [display requirements](https://developer.x.com/en/developer-terms/display-requirements) before release.

Default builds run local profiles. These use on-device records, fictional portfolio examples and their own edits and reactions. There is no remote delivery of local posts, follower actions or messages. For an expressly authorized build, the maintainer must configure all applicable items.

- Register a native public OAuth client, with the exact callback URI `nexly://callback`. The Gradle properties `X_CLIENT_ID` and `X_AUTHORIZED` associate that client and record the operator's approval decision. This build flag cannot establish permission. Never put a client secret, refresh token or user access token into Gradle, source or the APK.
- Enable only approved permissions. For quotes, `X_ENTERPRISE` must also match the actual Enterprise authorization. New consent is needed if an existing grant lacks a requested scope.
- Configure spending limits, credits, rate-limit behavior and reporting in the [Developer Console](https://console.x.com/). Test with controlled consenting accounts. Independently verify lifecycle, token rotation, deletion, X display and content-retention obligations, including private and removed content, before enabling live distribution.

## Connecting an existing X identity

QuaX uses its own in-app web login. It does not provide Nexly with a transferable OAuth grant. Do not import browser cookies, session files, access tokens or passwords from QuaX. A local Nexly profile never establishes ownership of a matching X handle.

For a product with express permission, configure the public native app in the X Developer Console with the exact callback `nexly://callback`. Set the GitHub Actions repository variables `NEXLY_X_CLIENT_ID` (public client ID only) and `NEXLY_X_AUTHORIZED` (exactly `true` after approval). The Android workflow passes these into the existing Gradle properties and identifies the build mode in the job summary. A missing approval switch keeps the build local. Missing or malformed IDs fail an opted-in build. No client secret belongs in the app. Leave the variables unset for ordinary offline previews.

Rebuild from the branch containing this workflow. In an authorized build, choose **Sign in with X** at setup or **Nexly Labs → Accounts → Add X account**. Select the intended account on X. Nexly validates the callback and reads the signed-in user from `GET /2/users/me` before activating that numeric account ID. Verify the handle in the account switcher before posting. Local example data, posts and drafts remain separate. Previously downloaded APKs cannot acquire these settings later.

## What the native adapter can request

The table describes source support in an authorized build. Every X row awaits real entitlement and integration testing. Per-user limits are examples per 15 minutes unless noted. X may enforce additional app, product, daily or account limits. Read the [rate table](https://docs.x.com/x-api/fundamentals/rate-limits) and the headers for the live grant.

| Operation | Official surface and scopes | Implementation and limits |
| --- | --- | --- |
| Authorization | [OAuth 2.0 Authorization Code with PKCE](https://docs.x.com/fundamentals/authentication/oauth-2-0/authorization-code), `offline.access` | Browser sign-in and S256 challenge. One-use state required within ten minutes. Refresh is serialized. No WebView, session-cookie collection, private GraphQL, or automatic replay of writes. |
| Accounts and profiles | [Me](https://docs.x.com/x-api/users/get-my-user) and [user by ID](https://docs.x.com/x-api/users/get-user-by-id), `tweet.read users.read` | Identity lookup, available biography, location, website, cover, photo, join date, verification and pin. Me 75, user ID 900. No profile editing on X. |
| Home / Following | [Reverse chronological timeline](https://docs.x.com/x-api/users/get-timeline), `tweet.read users.read` | Paginated, 180. No official ranked For You equivalent identified. Creator circles open profiles. They are not X stories. |
| User posts and threads | [User timeline](https://docs.x.com/x-api/users/get-posts) and [recent search](https://docs.x.com/x-api/posts/search-recent-posts), same read scopes | Timeline 900. Thread reads selected post plus up to 20 recent conversation results. Only the selected post may be available if search fails. |
| Search | [Recent posts](https://docs.x.com/x-api/posts/search-recent-posts) and [users](https://docs.x.com/x-api/users/search-users), same read scopes | 300 recent post queries, 900 people queries. Latest, relevance, media, names and handles. Query history, saved searches and custom feed definitions stay on the device. |
| Discovery | [Personalized trends](https://docs.x.com/x-api/trends/get-personalized-trends), same read scopes | User context. 10 per 15 minutes, 100 per day. Local profiles aggregate tags on device. |
| Notifications | [Mentions](https://docs.x.com/x-api/users/get-mentions), same read scopes | 300. Replies filter a mentions page. Watched creators filter loaded Home items. No system push or complete activity inbox. |
| Create, reply and delete | [Create post](https://docs.x.com/x-api/posts/create-post), `tweet.read tweet.write users.read` | 100 creates, 50 deletes. Quotes are Enterprise-only. API or account restrictions can reject replies. Drafts are local. |
| Upload and image accessibility | [Upload media](https://docs.x.com/x-api/media/upload-media) and [metadata](https://docs.x.com/x-api/media/create-media-metadata), `media` | One JPEG, PNG or WebP up to 5,000,000 bytes. Optional description up to 1,000 characters. Check returned IDs. 500 requests for each endpoint. No chunked GIF/video uploads or multiple attachments. |
| Likes and reposts | [User actions](https://docs.x.com/xdks/typescript/reference/clients/users), `like.write` or `tweet.write` and read scopes | 50 per action. Likes also limited to 1,000 per day. A timeline does not always expose the viewer's previous interaction state. No speculative bulk account lookups. |
| Bookmarks | [Bookmarks](https://docs.x.com/x-api/users/get-bookmarks), `bookmark.read bookmark.write` and read scopes | 180 reads and 50 writes. Separate local save option. Protected posts are excluded from portable copies and offline saves. |
| Follows and blocks | [Follow](https://docs.x.com/x-api/users/follow-user) and [relationship endpoints](https://docs.x.com/xdks/typescript/reference/clients/users), `follows.read follows.write block.write` and read scopes | 300 follower/following lookups, 50 follow or unfollow actions. Up to 50 people per list in this UI. A pending follow is reported as pending. Mute rules affect this device only. |
| Lists | [Lists](https://docs.x.com/xdks/typescript/reference/clients/lists), `list.read` and read scopes | Up to 100 owned lists with paginated post reading. No list management. |
| Media playback and exports | [Media fields](https://docs.x.com/x-api/fundamentals/fields) | Photos and available MP4 or HLS streams. Only the viewer's own public direct uploads qualify for export by the app, subject to rights and applicable X permission. No URL guessing or HLS download. |
| Direct messages | [X Chat transition](https://docs.x.com/xchat/migrate-from-legacy-dms) | External X handoff only. No DM consent requested. X documents a 31 December 2026 migration deadline for eligible chats and separate connected-app and encrypted messaging requirements. Legacy event APIs alone cannot cover the inbox. |
| Communities, Spaces and live events | [API index](https://docs.x.com/x-api/introduction) | Outside the implemented adapter. No authorization or background server assumed. |

The [fields](https://docs.x.com/x-api/fundamentals/fields) and [expansions](https://docs.x.com/x-api/fundamentals/expansions) guides and endpoint schemas currently differ in their post naming. The adapter understands both result shapes and permits a single GET fallback on status 400 for an eligible field set. It does not retry a write, a denied request or a rate limit. HTTP 402, 403 and 429 produce separate user-facing errors. Live rate limits and serving versions remain unverified.

## Cost and privacy

[X pricing](https://docs.x.com/x-api/getting-started/pricing) lists pay-per-use credits. Examples at review time include $0.005 per post read, $0.010 per user read, $0.015 per ordinary post created, $0.200 for a post with a URL and $0.010 per trends call. Eligible owner reads have separate $0.001 pricing. Expansions can return additional billable resources. Check current console rates before enabling a live build.

Session records, OAuth state, draft text, custom feeds, watch lists, hidden IDs, search history and cached posts use Android Keystore-backed encrypted preferences in separate account partitions. Local portfolio photos use app-private files. Appearance settings are non-secret and account scoped. Exports include preferences, mute patterns and saved searches. They do not include sessions, drafts, search history or messages. Treat exported files as private.

Changing accounts cancels the old account's UI jobs. A request already accepted by X cannot be recalled by switching. Sign-out removes the selected local session and its active data. It does not delete an X account, revoke browser access or remove copies already exported to shared storage. Use X's connected-app controls for server-side revocation.

The previous Android code stored OAuth tokens in plaintext and permitted a plaintext cookie fallback. The new build does not import those credentials. On a compatible in-place upgrade, old unscoped local data is quarantined in encrypted storage rather than assigned to an unverified account. There is no automatic recovery UI for that archive. Changing application IDs or signing keys prevents automatic data migration. Preserve user-owned data on the previous installation before removing it.
