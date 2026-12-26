# money goes brr

A personal Android app for money in and out. Type `coffee 15k` and it is recorded. It shows how much
money is left, what was spent each month, and on what. The money left adds up by itself once money came in,
such as `masuk 500rb` or `gaji 5jt`. Tap it to correct it. The same box answers questions, such as
`can i buy headphones 300k`. The eye button hides every amount.

Settings has **Repeating money** for a salary, rent or a subscription. The app records these every month, the next
time it is opened on or after their day, and says so with an Undo. The form for a new entry can make it repeat too.

The Saving page holds goals. `add 100k to laptop` or `nabung 100rb` moves money from "your money" into a goal,
and `take 50k from laptop` moves it back. The app only keeps count and never moves real money.

The Plan page divides the salary from **Repeating money**, from payday to payday: with 50/30/20 or by hand, or with
Gemini and your own key. It shows what is left of each part, and spending counts toward its part by itself. What is in no part
is kept free. Money goes into a saving goal only when you tap **Put it in**. The History page lists every entry.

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

## AI

Simple lines are read on the phone, without AI. For messier sentences and for questions, the app uses a free AI, after
asking once. It has a limit of 20 questions a day for each phone, and one for everyone together. Both start again at
00:00 UTC, which is 07:00 in Jakarta.

The free AI is Google's Gemma, run by Cloudflare. The app reaches it through the small helper in [helper](helper), which
adds the instructions and keeps the limits. The helper gets the same things as Gemini below. It doesn't save them, only
how much was used that day, under scrambled codes for the phone and the internet connection. Cloudflare says that it
doesn't keep them or train AI on them.

With your own key, the app uses Google's Gemini instead, without the limit of 20:

1. In the app, open Settings, then **AI**, and tap **Get a free key**. Sign in and create a key.
2. Copy it, go back to the app, tap **Add key** and paste it.

To read a line, the app sends only that line, the names of the categories and saving goals, and today's date. For
a question in the advice chat, after asking once, it sends the chat, the total, this month's figures, the
goals, and the entries that the AI looks up for that question. Older messages of a long chat are sent as short notes.
To plan a salary, after asking
once, it sends the salary, the bills that repeat, what you usually spend in each category, the goals, how the last plan went and
the change you type. The free AI never gets these plans.
On the free plan, Google uses what it gets to improve its products. The key is stored encrypted on the phone.

## Backup

Settings, **Backup and reset**, then **Save backup**. Choose Google Drive to keep the file off the phone. **Restore** replaces
everything on the phone with the file. Files without a typed total, such as those from 1.0, count it from the entries. The Gemini key is not in the backup.

Settings, **Backup and reset**, then **Delete all records** empties the app: entries, the total, the saving goals, the repeating money, the salary plans
and the advice chat. It asks first and
can't be undone. Categories, the theme and the Gemini key stay.

## The helper

It is the Cloudflare Worker `free-ai`. `npm ci && npm test` in `helper` tests it with a stand-in for the AI, and
`npx wrangler deploy` puts it online. In the Cloudflare dashboard, its variables work without an app update: set
`ENABLED` to `no` to switch the free AI off, or change `PER_PHONE`. Change them in `helper/wrangler.jsonc` too, because the next deploy
uses that file. The instructions for the AI are the same as in `GeminiClient.kt`, and a test checks that. The app can't
follow the helper to another address.

## Building

    ./gradlew testDebugUnitTest lintDebug assembleDebug

A release needs the signing key, which is kept outside this repository. Set `SIGNING_KEYSTORE` (path to
the file), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`, raise `versionCode` and
`versionName` in `app/build.gradle.kts`, then run:

    tools/publish_update.sh "What is new, in one short sentence."

It builds and checks the app and puts it in `updates`. Phones get the update once that folder is merged to `main`.

- `./gradlew assembleTrial` makes "MGB test", which installs beside the real app with its own records.
- Installed apps read `updates/latest.json` on `main`. Don't move or rename the folder, the branch or the repository.
- Never change `applicationId` or the signing key: Android would refuse the update.
- After changing a database table, raise the database version and add a migration.
- `tools/make_icon.py` draws the app icon. The approved screens are in `docs/screens`.

The Outfit font is under the SIL Open Font License, in `licenses`.
