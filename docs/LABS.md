# Nexly Labs for Android

The layer icon opens Labs. The account card shows the active identity. Search matches both studio names and descriptions. Large fonts collapse the tile grid to one column, and larger windows allow a third column.

## Design record

The five supplied references set the direction for the native shell. The Nexly boards guide the near-black timeline, creator strip, immersive artwork, gallery and floating controls. The appearance and settings examples guide pastel surfaces, labeled groups, swatches and the icon-led rows inside studios.

- **NEXSTYLE** uses `theme/NexlyTheme.kt` and `NexlyTokens.kt`. An account's `Look` drives the shared Material color scheme, typography, status bar appearance, cards, sheets and navigation. The main app canvas is pure black for AMOLED Grey. The five light families use a tinted paper background, white cards and darker action colors for legibility. Midnight Blue uses navy. Custom colors are adjusted where needed for readable foregrounds. Graphite and wallpaper accents retain older options.
- **Home** uses a 25 sp brand heading, 60 dp creator rings, a 16 dp horizontal text inset, 15 sp regular posts and rounded media. The creator strip and filters scroll with the timeline. Profile circles open real profiles from loaded posts. Following, Trending and Lists replace any unavailable ranked feed. Saved searches append as chips.
- **Creators** use a wide cover capped at 290 dp with an overlapping portrait. The gallery expands from two to four columns. Highlights rank the creator's loaded non-replies by interactions. They do not claim to represent an official curated X shelf.
- **Navigation** uses a detached capsule, five slots, a 12 dp horizontal margin and a 14 dp minimum lift above system navigation. Selection uses icon fill, tint and scale to honor the no-moving-highlight decision in the earlier directive. In narrow windows feasible touch sizes take priority over width and gap requests. A companion sidebar joins the layout at 850 dp. Media, the keyboard and full-screen editors temporarily hide the capsule.
- **Motion** uses spring responses controlled by smoothness, low-memory detection and reduced motion. Android decides what refresh rate is sustainable. The frosted layer samples the content underneath on API 31+ when enabled and memory permits. The preview blurs the preview artwork. A solid or translucent surface works on older devices.

## Where the controls lead

| Studio | What changes | Source under `android/app/src/main/java/app/nexly/client/ui/` |
|---|---|---|
| Appearance | Theme gallery, accent choices, custom hex colors, type, post size, motion and haptics | StudioDesign.kt, Brand.kt |
| Navigation | Live layout, size, spacing, blur, opacity, icon family, shortcut, active label, saved layout and restore | StudioDesign.kt, FloatingNavigation.kt |
| Feed | Density, flat or raised posts, action layout, creator strip, media order, captions, muting and hidden posts | StudioControls.kt, Social.kt |
| Gestures | Left and right actions, threshold preview, double tap and feedback. A live action cannot occupy both directions. | StudioControls.kt, Social.kt |
| Media | Layout, local MP4 support, stream quality when available, autoplay, Data Saver, image cache, eligible downloads | StudioControls.kt, MediaViewer.kt, DownloadSheet.kt |
| Accounts | Local identity, cover mode, account switcher, local editor and sign-out | StudioHub.kt, StudioProfile.kt |
| Privacy | Screen capture protection, system controls, history and cache | StudioControls.kt |
| Performance | Memory, display and power diagnostics, refresh target, reduced motion and saving mode | StudioControls.kt |
| Smart features | Photo, video and link filters. Optional, on-demand grouping of up to 100 loaded saves by recurring terms, entirely on device | StudioOrganization.kt, StudioTopics.kt |
| Organization | Saved posts, text drafts, saved searches and history | StudioOrganization.kt, Composer.kt |
| Backup and recovery | Export, validate, import, restore defaults and undo. Backups may include sensitive search terms and mute rules. Keep exports private. | StudioRecovery.kt, data/LookCodec.kt |
| Experimental | Hide and recover the header while scrolling | StudioControls.kt, NexlyApp.kt |
| Module store | Four fixed configuration packs, personal preset and rollback. No executable downloads or remote marketplace | StudioRecovery.kt |

## Persistence and extension rules

`NexlyViewModel` owns screen state and switches the `Network` implementation between local data and an authorized X client. Keep user content in the owner's partition. Bind actions to the owner that loaded the post. Ignore pending results after switching. Only read from the network for a capability supported by the configured account.

Add future settings to `Look`, both directions of `LookCodec`, the applicable studio, the real consuming screen and the configuration tests. Do not include tokens, file contents, current device RAM classification or hardware refresh limits in portable configurations.
