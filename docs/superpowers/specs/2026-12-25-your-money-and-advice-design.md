# Your money, alerts and AI advice

Status: approved by Dika on 2026-12-25 and built in 1.1. What the person sees is specified in
https://claude.ai/artifact/RFF6S3dzcKikjY2qUCSfz9 and drawn in docs/screens/new-main-screen.png.
This file adds the builder notes.

- **Why:** each time Dika spends, they can see whether they can still afford it. Keep the app simple.
- **Total:** store the typed amount, the day and the time it was set. Money now = typed amount + net of
  entries with `createdAt` after that time and `date` on or after that day. Setting it again replaces all three.
- **Percent:** spent this month / (money now + spent this month). Hidden if no total is set or the divisor is
  not positive. Shown for the current month only; other months keep today's "Spent" ring.
- **Backup:** adds the optional total. Version 1 files must still restore.
- **Alerts:** pure function, one shown, in this order: total below zero; over 80%; over 50%; one category over
  half of spending with at least 5 entries this month. Closing one hides that kind until next month.
- **Reading a line:** question words (English, Indonesian) or "?" are checked before `LocalParser`, which today
  would save "can I buy coffee 50k". Those lines, and ones the parser can't read, go to Gemini, which answers
  entries, question or unsure. Unsure shows "Did you spend this, or are you asking?". Never save a question.
- **Advice:** a second Gemini request, sent only after a one-time consent, with the question and figures the app
  has worked out: total, month spent and received by category, percent, money left after the purchase, days of
  usual spending (average of the last 30 days, needs 7 days of entries), a fifth of the top category. No entry list.
- **Hide amounts:** an eye button left of Settings, remembered across launches, for every amount in the app including
  those inside advice text and typed questions shown back. Percentages stay. Draw one fixed-length placeholder and blur
  that, never the real digits, so neither shape nor length gives the amount away; dots below Android 12. Screen readers
  hear "hidden". The typing box and the form's amount field stay readable. Drawn in docs/screens/hide-amounts.png.
- **Failure:** the existing "AI can't be reached" note, and the text stays in the box.
- **Out of scope:** saving goals, notifications, per-account totals, chat, investment or loan advice.

## Approaches

1. Same box, phone check then AI: simplest to use; can misread, so unsure lines ask. Dika picked this.
2. Same box with a required "?": certain, but a forgotten "?" saves a wrong entry.
3. Separate Advice page: no mix-ups, but one more page.
