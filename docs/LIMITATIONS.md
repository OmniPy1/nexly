# Android 1.8 review and release constraints

| Area | Limit or release criterion |
|---|---|
| X authorization | Default builds have live X disabled. No permission for distribution as a replacement client has been established. See [the published endpoint review](X-API.md). No developer credits were used or purchased. |
| Home | Following and custom searches. No official For You feed, live stories or invented engagement counts. The local starter creators are examples shipped with the app. |
| Alerts and messages | Mentions, replies and a local filter for watched creators. No server push or complete notification inbox. Messages opens X separately. The active browser or X app account may differ. |
| Profiles | The local editor controls on-device profiles. Presentation settings do not edit X. Media and highlights use loaded pages. People lists currently show up to 50 entries. |
| Composer | One JPEG, PNG or WebP image up to 5 MB. Local profiles can also import an MP4 up to 128 MB. Optional alt text. Drafts keep text and reply or quote references. Reattach media to drafts. Counts are approximate for emoji and URLs. No X video uploads, polls or scheduling. |
| Media | The player depends on device decoder support and an accessible stream. Exports are limited to eligible direct files on the user's own public posts with appropriate rights. No exports of protected posts. |
| Local profiles | Profile details and posts are private on this install. They are not synchronized between devices or with X. Similar-looking sample posts in different local profiles are independent. |
| Customization | Built-in icon sets and five-slot layouts with a selectable last shortcut. No executable third-party modules or downloadable marketplace. Four bundled configuration packs. Topic clustering uses on-device text similarity. No cloud model, generative assistant or translation. |
| Privacy | Android screen capture protection is optional. There is no separate biometric lock. Local photos are app-private. Names, drafts, identity and content do not belong in public issue reports. Android's system photo picker or document provider controls access to selected media. |
| Signing | Treat the old key as exposed, including copies in Git history. This branch does not rewrite that history. Debug and release-preview signatures are for tests. Production requires a trusted signing and update plan. Confirm the previous app's signing history before distributing an update. |
| Testing | See [the evidence table](IMPLEMENTATION.md). Android 17 was tested on an emulator. No physical OnePlus 15, OxygenOS, Tab S7, thermal behavior or sustained frame-rate measurements. A successful local UI test does not verify a paid API grant. |

## Next verification pass

- Check fresh and returning sessions, local account deletion with in-flight work, corrupt backups and keystore recovery. Test screen capture protection and accessibility with TalkBack, larger system type and high contrast.
- On both target devices, rotate during composing, scrolling and playback. Verify split-screen, display cutouts, font scale, keyboard avoidance and no overlapping buttons. Record frame times, memory and battery impact under repeated image loads, low-power mode, network interruption and background recovery.
- For an explicitly authorized client, test two controlled accounts, denied scopes, token expiry, 402, 403 and 429 responses, retry boundaries, post deletion and media retention. Validate permitted use and X display requirements before any publication.
