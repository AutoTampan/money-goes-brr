# Salary plan and the new bottom bar

Status: screens approved by Dika on 2026-12-26, with bar B (a bigger, round Home button).
Pictures: `docs/screens/salary-dividing.png`, `salary-tracking.png` and `new-bar.png`.

- **Why:** a salary is about the same every month, and dividing it on payday shows during the month what is left.
- **Bar:** Plan, Saving, Home, Advice, History. Home is round, in the middle, and has no label. History is the list that
  "See all" opened, with a month picker.
- **Period:** from payday to payday. Payday comes from the salary in Repeating money or, without one, from the last entry in
  Salary plus one month. Without either, the Plan page asks for a salary.
- **Parts:** a part is for spending (one or more categories, and a category is in at most one part) or for saving (a goal, or
  none yet). "Kept free" is never stored: it is the salary less all parts, so the plan always adds up. Spending in no
  part comes out of Kept free. Purchases paid with savings don't count.
- **Saving:** nothing moves into a goal until "Put it in" is tapped.
- **Everyone:** 50/30/20 or by hand, and "Same as last time". No AI.
- **With a Gemini key:** a plan with reasons, changes by typing, and a check at the next salary. Never the free AI.
  It asks once before it sends anything.
- **No made-up amounts:** the app checks that the parts fit in the salary, asks Gemini once more if they don't, and drops every
  sentence with an amount it can't trace.
- **Home:** "Divide your salary?" once a salary came in, until it is divided or "Not now". Then what is left, the days to
  go, and the part that runs low.
- **Backup and reset:** the backup holds the plans (version 6), and "Delete all records" deletes them.
- **Out of scope:** weekly pay, several salaries in one plan, phone notifications, the plan in the advice chat.

## Approaches

1. Store the parts of each plan as one list, and count spending from the entries. Undo, edits and deletes are right by
   themselves. Chosen.
2. Keep a balance for each part and change it with every entry: faster to read, but it goes wrong with every edit or restore.
3. A monthly limit for each category: simplest, but it can't hold goals or a part with two categories.

## Starting part-way (2.1)

- A first plan divides only what is left: the salary, less what was spent and put into goals since it came. `startedAt` on the plan
  remembers when that was, so entries recorded before it stay out of the parts, also after they are corrected.
- After a plan for a whole salary, everything since payday counts in the parts, as before. A plan that started part-way isn't
  offered as "Same as last time", because its parts are too small.
- When no money is recorded as the salary, the Plan page shows what came in during the last month and asks which one it is.
- A repeat made after the salary came finds that salary.
- A salary that is all spent can't be divided, and the page says so.
- A plan can be deleted under Edit, with Undo. Home then stops asking until there is a new plan.
