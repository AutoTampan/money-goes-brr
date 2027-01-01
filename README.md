<p align="center">
  <img src="docs/readme/banner.png" alt="money goes brr. Type “coffee 15k”. That’s it, it’s recorded." width="100%">
</p>

<p align="center">
  A simple Android app that keeps track of your money, in rupiah.<br>
  Free, without ads and without an account. Your records stay on your phone.
</p>

<p align="center">
  <a href="https://github.com/AutoTampan/money-goes-brr/raw/main/updates/money-goes-brr-2.1.apk"><img src="docs/readme/download.png" alt="Download for Android" width="280"></a><br>
  <sub>Version 2.1 · 11 MB · Android 8 or newer · <a href="#install-it">How to install</a></sub>
</p>

## Just type it

There is one box for everything. Write it the way you would say it, in English or Indonesian.

| You type | What happens |
| --- | --- |
| `coffee 15k` | Records Rp15.000 spent on food and drink |
| `coffee 15k, parking 5k` | Records both |
| `gaji 5jt` | Records Rp5.000.000 coming in |
| `add 100k to laptop` | Puts Rp100.000 into your laptop goal |
| `can i buy headphones 300k` | Asks the AI, which looks at your own numbers |

Don’t feel like typing? Tap the microphone and say “kopi lima belas ribu”. Or tap the camera and take a photo of a receipt,
or pick a screenshot from your bank or e-wallet. You check what the AI read before anything is saved.

If something is wrong, tap **Undo**, or tap the entry to change it.

## The menus

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/readme/home.png" alt="Home, with the ring of this month's spending" width="250"></td>
    <td align="center" width="33%"><img src="docs/readme/plan.png" alt="Plan, with what is left of each part of the salary" width="250"></td>
    <td align="center" width="33%"><img src="docs/readme/saving.png" alt="Saving, with three goals" width="250"></td>
  </tr>
  <tr>
    <td valign="top"><b>Home</b><br>How much money you have left, and what this month went to.</td>
    <td valign="top"><b>Plan</b><br>Divide your salary with 50/30/20, by hand or with AI. Started late? It finds your salary and leaves out what you already spent. New spending counts toward its part by itself. Delete the plan whenever you like: your records stay.</td>
    <td valign="top"><b>Saving</b><br>Goals, and how much to save each month to get there in time.</td>
  </tr>
  <tr>
    <td align="center"><img src="docs/readme/advice.png" alt="Advice, a chat with the AI" width="250"></td>
    <td align="center"><img src="docs/readme/history.png" alt="History, with every entry by day" width="250"></td>
    <td align="center"><img src="docs/readme/home-light.png" alt="Home in the light theme" width="250"></td>
  </tr>
  <tr>
    <td valign="top"><b>Advice</b><br>Chat with an AI about your money. It can look things up, but it can’t change your records.</td>
    <td valign="top"><b>History</b><br>Every entry, by day and by category. Search finds them in every month.</td>
    <td valign="top"><b>Light or dark</b><br>Pick one, or let it follow your phone.</td>
  </tr>
</table>

<sub>The money in these pictures is made up.</sub>

## And also

<img src="docs/readme/widget.png" alt="The home screen widget in two sizes" width="400" align="right">

- **Home screen widget** with your spending ring. Add it from Settings.
- **Repeating money** records your salary, rent or subscriptions every month.
- **The eye button** hides every amount when someone is looking.
- **Automatic backup** keeps a fresh copy of everything in a file you choose, for example on Google Drive. You can also
  save one by hand.
- **Export** puts your entries in an Excel or CSV file, to open on a computer.
- **Month recap** shows what you spent last month, and what went up or down.
- **Updates** show up in the app. Tap **Update** and your records stay.

<br clear="right">

## Install it

1. On your Android phone, tap [**Download for Android**](https://github.com/AutoTampan/money-goes-brr/raw/main/updates/money-goes-brr-2.1.apk).
2. Open the downloaded file. It ends in `.apk`, which is how Android apps are packed.
3. If Android asks, allow your browser to install apps, then tap **Install**.

Android warns about apps from outside the Play Store, and this is one. Only install it from this page.

After that, the app tells you when there is a new version. **Don’t uninstall it to update**, because that deletes your
records. It doesn’t work on an iPhone or a computer.

<details>
<summary>Updating from version 1.1 or older</summary>

These can’t update by themselves. Download the newest version above and install it over the old one, once.

</details>

## Your privacy

- Your records are kept on your phone, and in a backup if you make one. There is no account.
- Simple lines such as `coffee 15k` are read on the phone, without AI.
- The app asks before it uses the AI for the first time, and once more before it sends a picture.
- The microphone button opens your phone’s own voice typing. On most phones that is Google’s, and it may send the sound to
  Google. The app itself never uses the microphone.
- To check for updates, the app only reads a file from this page. It sends nothing about you or your money.

<details>
<summary>What the AI gets, and how to use your own Gemini key</summary>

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
To read
a receipt or screenshot, after asking once, it sends that picture, the names of the categories and today's date. The
picture is made smaller first, without the place and time the camera hid in it, and the app doesn't keep it. To plan a salary, after asking
once, it sends the salary, the bills that repeat, what you usually spend in each category, the goals, how the last plan went and
the change you type. The free AI never gets these plans.
On the free plan, Google uses what it gets to improve its products. The key is stored encrypted on the phone.

</details>

<details>
<summary>Backing up, moving to a new phone and starting over</summary>

In **Settings**, open **Backup and reset**.

- **Save backup** puts everything in a file. Choose Google Drive to keep it off the phone. Your Gemini key is not in it.
- **Restore** replaces everything on the phone with what is in the file.
- **Delete all records** empties the app. It asks first and can’t be undone. Your categories, theme and Gemini key stay.

</details>

## For developers

The app is written in Kotlin with Jetpack Compose. [docs/building.md](docs/building.md) explains how to build it, release a new
version and run the free AI helper.

The Outfit font is under the SIL Open Font License, in [licenses](licenses).
