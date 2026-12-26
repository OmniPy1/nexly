# Nexly App Signing

## Local builds

A keystore (`nexly.jks`) was generated for you. To use it:

```bash
export NEXLY_KEYSTORE=/path/to/nexly.jks
export NEXLY_STORE_PASSWORD=nexly2026
export NEXLY_KEY_ALIAS=nexly
export NEXLY_KEY_PASSWORD=nexly2026
```

Then build:
```bash
cd android && ./gradlew assembleRelease
```

The release APK will be signed with this key. Keep the keystore and passwords safe — losing them means you cannot update the installed app.

## GitHub Actions

Add these secrets in the repo settings:
- `NEXLY_KEYSTORE_BASE64` (base64 of the .jks file)
- `NEXLY_STORE_PASSWORD`
- `NEXLY_KEY_ALIAS`
- `NEXLY_KEY_PASSWORD`

The workflow can decode the keystore and set the env vars before building.

## Play App Signing (optional)

If you publish to the Play Store:
1. Enroll in Play App Signing.
2. Google holds the app signing key.
3. You upload with an upload key (can be this keystore).
4. Future updates use the same upload key.
