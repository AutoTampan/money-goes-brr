# Advice chat

Status: asked for by Dika on 2026-12-25. Sending single entries to Google is waiting for Dika's answer; until then
this is not released.

- **Why:** advice gets better when the AI can look through the whole account and remembers earlier talks.
- **Page:** Advice, third in the bottom bar. One ongoing chat, newest message at the bottom. Questions typed on Home or
  Saving, and "Get advice", go to this chat too, so there is one place for answers. This replaces the advice card.
- **Looking things up:** each question carries this month's figures. For more, Gemini calls `look_up` (period, category,
  direction, words, order), which the phone answers with totals and up to 40 entries, or `calculate` for one sum.
  At most 4 rounds of look-ups for one answer. The AI can't change records.
- **No made-up amounts:** as before, a sentence with an amount that is not in the chat, the figures or a tool result is
  dropped. `calculate` refuses amounts it hasn't seen.
- **Memory:** all messages stay on the phone. Once more than 40 are not covered by notes, the AI condenses all but the
  last 20 into notes of at most 200 words. Those and the newer messages go along with each question.
- **Consent:** asked again once, because entries are new data for Google. Nothing is sent before that.
- **Failure:** nothing is added to the chat, and the question returns to the box.
- **Backup and reset:** the backup holds the chat, and "Delete all records" deletes it.
- **Out of scope:** several chats, recording from the chat, advice on investments, loans or tax.

## Approaches

1. Tools that look up what a question needs: works for any period, and sends little. Chosen.
2. Send every entry with every question: simpler, but sends everything to Google each time and grows without end.
3. Send only totals: most private, but can't answer "how much was coffee in November".
