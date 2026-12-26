import { DurableObject } from "cloudflare:workers";

/** More requests than this for one question can't come from the app, which looks things up at most four times. */
const MOST_CALLS = 8;
/** Typed lines that turn out to be questions are given back, so they need a limit of their own. */
const MOST_TRIES = 4;
const MOST_NOTES = 5;

/**
 * Counts what was used today, in one place for everyone. It keeps no text: only numbers, under codes that stand for
 * a phone and an internet connection. Everything from an earlier day is deleted.
 */
export class Limits extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    this.sql = ctx.storage.sql;
    this.sql.exec("CREATE TABLE IF NOT EXISTS used (day TEXT, name TEXT, amount REAL, PRIMARY KEY (day, name))");
  }

  get(day, name) {
    return this.sql.exec("SELECT amount FROM used WHERE day = ? AND name = ?", day, name).toArray()[0]?.amount ?? 0;
  }

  add(day, name, amount) {
    this.sql.exec(
      "INSERT INTO used VALUES (?, ?, ?) ON CONFLICT DO UPDATE SET amount = amount + excluded.amount", day, name, amount,
    );
  }

  /** Counts one request. Gives why it is refused, or null when it may go on. */
  take({ day, phone, network, question, notes }, { perPhone, perNetwork, everyone }) {
    this.sql.exec("DELETE FROM used WHERE day <> ?", day);
    if (this.get(day, "everyone") >= everyone) return "everyone";
    if (this.get(day, `network ${network}`) >= perNetwork) return "network";
    if (notes) {
      if (this.get(day, `notes ${phone}`) >= MOST_NOTES) return "phone";
      this.add(day, `notes ${phone}`, 1);
      return null;
    }
    const calls = this.get(day, `question ${phone} ${question}`);
    if (calls >= MOST_CALLS) return "phone";
    if (calls === 0) {
      if (this.get(day, `phone ${phone}`) >= perPhone) return "phone";
      if (this.get(day, `tries ${phone}`) >= perPhone * MOST_TRIES) return "phone";
      this.add(day, `phone ${phone}`, 1);
      this.add(day, `tries ${phone}`, 1);
    }
    this.add(day, `question ${phone} ${question}`, 1);
    return null;
  }

  /** Counts what the answer cost. With [giveBack], the question doesn't count for the phone after all. */
  settle({ day, phone, network, question, notes }, neurons, giveBack) {
    this.add(day, "everyone", neurons);
    this.add(day, `network ${network}`, neurons);
    if (!giveBack || notes || this.get(day, `question ${phone} ${question}`) !== 1) return;
    this.add(day, `phone ${phone}`, -1);
    this.sql.exec("DELETE FROM used WHERE day = ? AND name = ?", day, `question ${phone} ${question}`);
  }
}
