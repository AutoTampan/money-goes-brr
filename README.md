# money goes brr

A personal Android app for money in and out. Type `coffee 15k` and it is recorded. It shows how much
money is left, what was spent each month, and on what. The money left adds up by itself once money came in,
such as `masuk 500rb` or `gaji 5jt`. Tap it to correct it. The same box answers questions, such as
`can i buy headphones 300k`. The eye button hides every amount.

Settings has **Repeating money** for a salary, rent or a subscription. The app records these every month, the next
time it is opened on or after their day, and says so with an Undo. The form for a new entry can make it repeat too.

The Saving page holds goals. `add 100k to laptop` or `nabung 100rb` moves money from "your money" into a goal,
and `take 50k from laptop` moves it back. The app only keeps count and never moves real money.

The home screen widget shows the ring, how much of the money is spent this month and the largest categories. Its
eye shows or hides the total. That starts hidden, and is separate from the eye in the app. To place it, open Settings and tap **Add home screen widget**, or pick it from the phone's widget list. Make
it narrower to keep only the ring.

The Advice page is one ongoing chat with the AI. It looks up spending, income and goals to answer questions such as
`how much was coffee in november`, and remembers what was said. It can't change any record.

## Install or update

To install it the first time:

1. On an Android phone (Android 8 or newer), open the [updates](updates) folder, tap the newest `.apk` file and download it.
2. Open the file and allow installs from that app when Android asks.

After that, the app says when a new version is out. Tap **Update**. The first time, Android asks for permission to
install from money goes brr. Android may also ask you to confirm an update. Settings has **Check** next to the app version too.
Version 1.1 and older can't do this, so install 1.2 over them by hand once.

The records stay. Don't uninstall first, because that deletes them. To check for updates, the app only reads a file
from this repository. It sends nothing about you or your money.

## Gemini key

Simple lines work without it. For messier sentences, the app asks Google's Gemini:

1. In the app, open Settings, then **Gemini key**, and tap **Get a free key**. Sign in and create a key.
2. Copy it, go back to the app, tap **Add** and paste it.

To read a line, the app sends only that line, the names of the categories and saving goals, and today's date. For
a question in the advice chat, after asking once, it sends the chat, the total, this month's figures, the
goals, and the entries that the AI looks up for that question. Older messages of a long chat are sent as short notes.
On the free plan, Google uses what it gets to improve its products. The key is stored encrypted on the phone.

## Backup

Settings, **Backup and reset**, then **Save backup**. Choose Google Drive to keep the file off the phone. **Restore** replaces
everything on the phone with the file. Files without a typed total, such as those from 1.0, count it from the entries. The Gemini key is not in the backup.

Settings, **Backup and reset**, then **Delete all records** empties the app: entries, the total, the saving goals, the repeating money
and the advice chat. It asks first and
can't be undone. Categories, the theme and the Gemini key stay.

## Building

    ./gradlew testDebugUnitTest lintDebug assembleDebug

A release needs the signing key, which is kept outside this repository. Set `SIGNING_KEYSTORE` (path to
the file), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`, raise `versionCode` and
`versionName` in `app/build.gradle.kts`, then run:

    tools/publish_update.sh "What is new, in one short sentence."

It builds and checks the app and puts it in `updates`. Phones get the update once that folder is merged to `main`.

- Installed apps read `updates/latest.json` on `main`. Don't move or rename the folder, the branch or the repository.
- Never change `applicationId` or the signing key: Android would refuse the update.
- After changing a database table, raise the database version and add a migration.
- `tools/make_icon.py` draws the app icon. The approved screens are in `docs/screens`.

The Outfit font is under the SIL Open Font License, in `licenses`.
