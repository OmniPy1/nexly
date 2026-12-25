# Nexly Labs

Labs is a layer on the existing preview client. It does not replace the feed, accounts, navigation, or theme.

## What is real

- Labs is searchable from Settings. Every row opens a working screen.
- Toggles write to `nexly-v3` in local storage and come back after a reload.
- Appearance controls type size, font, icon style, media-first order, captions, density, AMOLED, and accent.
- The navigation bar stays. It is solid by default and follows the theme. Glass is optional.
- Feed Studio hides stories, hides the For You entry, and changes density and filters.
- Gesture Studio can bookmark on a right swipe and mute on a left swipe. Vertical drags still scroll.
- Data Saver hides frame images and keeps titles.
- Assist can be turned off. When on, it only rewrites text on this device.
- Profiles save theme, navigation, and Labs. Export and import keep the same fields. A file without theme and navigation is rejected.
- Downloads queue images and videos the client already holds. Images can be upscaled to 2x or 3x and saved as PNG, JPEG, or WebP. DRM and protected media are not fetched.

## What is not in this client

- There is no Kotlin or Jetpack Compose project, and no Debug or Release APK.
- It was not installed on a OnePlus 15.
- There is no live X session. For You, Communities, and Messages stay unavailable.
- There is no wallpaper picker, free color picker, or remote module store.
- Predictive back is Escape in this preview, not an Android gesture.

Source: `src/components/nexly/labs.tsx`, `src/lib/nexly/packs.ts`, `src/lib/nexly/store.ts`.
