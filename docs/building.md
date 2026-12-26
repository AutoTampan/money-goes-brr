# Building money goes brr

The app is written in Kotlin with Jetpack Compose, and keeps its records in a Room database on the phone.

## Building

    ./gradlew testDebugUnitTest lintDebug assembleDebug

A release needs the signing key, which is kept outside this repository. Set `SIGNING_KEYSTORE` (path to
the file), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`, raise `versionCode` and
`versionName` in `app/build.gradle.kts`, then run:

    tools/publish_update.sh "What is new, in one short sentence."

It builds and checks the app, puts it in `updates` and points the download button in the README to it. Phones get the update once that folder is merged to `main`.

- `./gradlew assembleTrial` makes "MGB test", which installs beside the real app with its own records.
- Installed apps read `updates/latest.json` on `main`. Don't move or rename the folder, the branch or the repository.
- Never change `applicationId` or the signing key: Android would refuse the update.
- After changing a database table, raise the database version and add a migration.
- `tools/make_icon.py` draws the app icon. The approved screens are in `docs/screens`.
- After changing a screen, run `tools/readme_pictures.sh` to take the pictures in the README again.

## The free AI helper

The app reaches the free AI through the small helper in `helper`. It is the Cloudflare Worker `free-ai`. `npm ci && npm test` in `helper` tests it with a stand-in for the AI, and
`npx wrangler deploy` puts it online. In the Cloudflare dashboard, its variables work without an app update: set
`ENABLED` to `no` to switch the free AI off, or change `PER_PHONE`. Change them in `helper/wrangler.jsonc` too, because the next deploy
uses that file. The instructions for the AI are the same as in `GeminiClient.kt`, and a test checks that. The app can't
follow the helper to another address.
