# money goes brr

A personal Android app for money in and out. Type `coffee 15k` and it is recorded. It shows what
was spent each month, and on what.

## Install or update

1. Open the `money-goes-brr.apk` file on the phone and allow installs from that app when Android asks.
2. To update, open the newer file. The records stay. Don't uninstall first, because that deletes them.

## Gemini key

Simple lines work without it. For messier sentences, the app asks Google's Gemini:

1. In the app, open Settings and tap **Get a free key**. Sign in and create a key.
2. Copy it, go back to the app, tap **Add** and paste it.

The app sends only the typed line, the category names and today's date. On the free plan, Google uses
that text to improve its products. The key is stored encrypted on the phone.

## Backup

Settings, then **Save backup**. Choose Google Drive to keep the file off the phone. **Restore** replaces
everything on the phone with the file. The Gemini key is not in the backup.

## Building

    ./gradlew testDebugUnitTest lintDebug assembleDebug

A release needs the signing key, which is kept outside this repository. Set `SIGNING_KEYSTORE` (path to
the file), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`, raise `versionCode`
in `app/build.gradle.kts`, then run `./gradlew assembleRelease`.

- Never change `applicationId` or the signing key: Android would refuse the update.
- After changing a database table, raise the database version and add a migration.
- `tools/make_icon.py` draws the app icon. The approved screens are in `docs/screens`.

The Outfit font is under the SIL Open Font License, in `licenses`.
