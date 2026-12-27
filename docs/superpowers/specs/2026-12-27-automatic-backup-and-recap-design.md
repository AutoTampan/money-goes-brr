# Automatic backup and month recap

Status: both ideas picked by Dika on 2026-12-27. The details below are the builder's calls, until Dika has tried them.

## Automatic backup

- **Why:** the records are only on the phone, and a backup by hand is easy to forget.
- **How:** the person chooses one file once, in Settings, Backup and reset. The app replaces that file when it is left, and again
  when it opens if the last try failed, but only if the records changed. It is the same file as a backup by hand, so
  Restore opens it.
- **Turning on** saves a first copy at once. If that fails, nothing is turned on and the old place stays in use.
- **Reset** turns it off first. Otherwise it would replace the last copy with nothing.
- **Trouble:** Settings shows a failed try at once. Home shows a card after three days without a good copy.
- **On this phone:** a file there is allowed, with a note that it is lost with the phone.
- **Out of scope:** keeping several older copies, and backups while the app is closed. Records hardly change then.

### Approaches

1. One file chosen with Android's own file picker. Works with Google Drive and needs no account in the app. Chosen.
2. A folder with a file for each day: older copies too, but Google Drive doesn't offer its folders to other apps.
3. Google Drive's own interface: most control, but it needs a Google sign-in, and an app registered with Google.

## Month recap

- **What:** the total, the biggest category, and which category went up and down the most compared with the month before.
- **Where:** on Home in the first seven days of a new month, until it is closed. It is always on the page of an earlier month.
- **Fair comparison:** if spending was first recorded after the 7th of the month before, it isn't compared, and the card says so.
- **No AI:** everything is added up on the phone.
