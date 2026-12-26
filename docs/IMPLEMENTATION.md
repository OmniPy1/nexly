# Nexly | Android delivery record

Base `afe837a3003b74670f8d1ebfc4909275abd1d4c9` (1.7.10). The Android app lives in `android/`. The React prototype and its seed data are independent. The Android code and workflows take precedence over the old preview notes.

## Baseline audit and implementation matrix

| Workstream | Baseline | Acceptance check | Status |
|---|---|---|---|
| Authentication | WebView captured cookies and a private API took precedence. Callback state could be missing. | OAuth PKCE only, verify callback, no plaintext fallback or private endpoints | In progress |
| Account boundaries | Shared device drafts, feeds, saves and filters | Account-scoped data and stale request protection | In progress |
| Feed | Six busy destinations, permanent credit warning, creator row below filters | Photo-first feed, creator row above filters, real navigation | In progress |
| Appearance | All presets dark, ice overrides theme accents, Material always dark | Pastels, true black, navy and editable surfaces including dialogs | In progress |
| Navigation | Hard-coded geometry and solid fill | Five floating slots, insets, previews, accessible motions, saved choices | In progress |
| Profiles and media | Sheet, fixed layout, platform VideoView | Cinematic cover, avatar, four sections and gallery paging | In progress |
| Labs | Long settings panel with partially disconnected controls | Grouped studios, reversible changes and validated settings transfer | In progress |
| X capability | Unsupported recommendations and unconfirmed account access | Published API matrix, protect live access, functional local alternative | Awaiting authorization |
| Release | Publicly committed key and inline credentials, no native tests | Stop trusting old key, isolate preview builds, run tests, collect evidence | In progress |

## Decisions

- The latest brief and attached Nexly examples guide native Android. Preserve the web preview project separately and reuse its original media where useful.
- Keep the existing Compose, ViewModel, Coil and OkHttp stack. Move specialized controls and network adapters out of the main screen. Use one Look model, one validated configuration format and shared palettes.
- X's developer agreement section III.A(c) restricts substitute clients. Ship the review build in explicit on-device mode. Do not use live X credentials, purchase credits or publish to a store. A separate authorization covering this product is needed before activation.
- Existing signing material is public. Removing the file from the branch does not revoke it or erase Git history. Isolate test installs from the older app. A replacement production key and migration decision belong to the owner.
- Keep this checklist current. Implemented, compiled, exercised on an emulator, and tested against live X are different claims.
