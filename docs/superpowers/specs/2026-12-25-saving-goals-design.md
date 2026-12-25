# Saving goals

Status: approved by Dika on 2026-12-25. Drawn in docs/screens/saving-screens.png. Builds on version 1.1, ships as 1.4
(versionCode 5), after the update check in 1.2 and the new intro in 1.3.

- **Why:** money put aside should not get spent by accident, and the AI should be able to help with saving.
- **Goal:** name, target, optional month to have it by, and a list of moves (+ in, - out, with a time). Saved = sum of moves.
  Names are unique among open goals, ignoring case.
- **Pages:** a bottom bar with Home and Saving, on those two pages only, hidden while the keyboard is open. Both have the
  typing box, and any line works on either. "+" opens the spending form on Home and the new goal form on Saving. A goal
  opens its own page: Edit, Add money, Take out, I bought it, History. With no goals, Saving explains itself and offers New goal.
- **Your money:** goes down by a move in and up by a move out, for moves after the total was set. The set-money dialog
  says that money in goals is not included. Goals work without a total.
- **Percent and alerts:** percent = spent / (your money + spent + net moved into goals this month), so saving
  doesn't change it. Spending paid from a goal is left out of the percent and alerts, but stays in the month's
  spent total and categories.
- **Monthly amount:** (target - saved) / months left, at least 1, rounded up to Rp1.000. In December, "by April" is 4 months.
  Past the month: "The date has passed". Target reached: "You made it".
- **I bought it:** asks for the price (filled in with the saved amount) and category (Shopping). In one transaction it moves
  all saved money out, saves one spending entry holding how much of it came from the goal, and closes the goal.
  A leftover returns to your money, and a shortfall comes out of it. Undo reverses all of it.
- **Typed lines:** a save or take-out word (English or Indonesian: add, save, put, nabung, tabung, simpan, masukin / take,
  ambil, tarik), an amount, and a goal name or "saving"/"tabungan" is read on the phone and works offline. Anything less
  clear goes to Gemini with the open goal names added, as the directions SAVE and TAKE. Its amounts are checked against the line, as today.
  "laptop 5jt" without such a word is still spending. A question is never saved.
- **Unclear lines:** no clear amount asks how much. "saving" with several goals asks which one, with one goal uses it, and with
  none offers New goal and keeps the text. Taking out more than the goal has is refused, with the amount it has.
- **Advice:** the figures gain, for each open goal: name, target, saved, still needed, month, amount needed a month, and
  average saved a month. The app does the sums. Consent is asked again once, because goals are new data for Google.
- **Editing:** a goal can be renamed, given a new target or month, or deleted. Deleting asks first and returns the money.
- **Backup:** version 3 adds goals, moves and the entry's from-goal amount. Version 1 and 2 files must still restore.
- **Hide amounts:** covers every new amount. Percentages stay.
- **Must hold:** updating keeps all entries and the total (migration tested on a real version 2 database).
- **Out of scope:** moving real money, automatic saving, reminders, interest, sharing goals, creating goals by typing.

## Approaches

1. Bottom bar with a Saving page: one tap away, takes a little space on two pages. Dika picked this.
2. A card on the main screen that opens the page: no bar, but a longer main screen.
3. Savings as a normal category: least work, but saving would count as spending. Ruled out.
