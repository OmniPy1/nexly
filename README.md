# Nexly

Nexly is a client for accounts you already have. It is not a separate social network, and it is not a streaming or movie app.

This repository is the working preview: several device-local rooms, isolated from each other, with the screens the product needs. It does not call X. Official sign-in is not connected. Release and Debug Android APKs are not in this repository, because this project was built where an Android toolchain is not available.

## Try it

Connect an account on the welcome screen. Following, bookmarks, drafts, and alerts belong to that account. Add another account and those rooms change. Switching does not publish as the previous account.

For You stays unavailable. The algorithmic feed is not part of the official client API.

GitHub Actions builds this on every push to main, the same way the other apps do. The web client is the `Build Nexly` workflow. Debug and Release APKs are the `Build Debug & Release APK` workflow. The APK is an installable shell. The client itself is the web build.

## What is implemented

- Multi-account rooms, follow, mute, block, pin, and delete on this device
- Posts, replies, quotes, reposts, likes, bookmarks, search, lists
- Composer with a 280-character limit, a five-post chain, and a five-posts-per-minute limit
- Theme studio, Navigation Studio, Playground, Smart filters, on-device Assist, local frames, experience profiles, privacy, diagnostics

Assist does not send text to a model and does not post for you.

## What is not done

See [docs/LIMITATIONS.md](docs/LIMITATIONS.md).
