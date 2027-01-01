import { CHAT, NOTES, READ, REMINDER, SCAN } from "./prompts.js";
import { LINE, PICTURE, TOOLS } from "./tools.js";

export { Limits } from "./limits.js";

const MOST_BYTES = 64_000;
/** For a request with a picture, which the app makes small enough first. */
const MOST_PICTURE_BYTES = 1_000_000;
const MOST_LETTERS = 500;
const MOST_MESSAGES = 60;
/** How long one try may take, in milliseconds. The app waits a little longer than both tries together. */
const PATIENCE = 12_000;
const CODE = /^[0-9a-f-]{36}$/;

/** A request that gets no answer, with the reason the app understands. */
class Refused extends Error {
  constructor(status, reason) {
    super(reason);
    this.status = status;
  }
}

export default {
  async fetch(request, env) {
    try {
      return Response.json(await answer(request, env));
    } catch (e) {
      if (e instanceof Refused) return Response.json({ error: e.message }, { status: e.status });
      // Only the kind of error, never what someone asked.
      console.error("failed", e?.name);
      return Response.json({ error: "busy" }, { status: 503 });
    }
  },
};

async function answer(request, env) {
  const make = { "/read": read, "/chat": chat, "/notes": notes, "/scan": scan }[new URL(request.url).pathname];
  if (!make) throw new Refused(404, "bad");
  if (request.method !== "POST") throw new Refused(405, "bad");
  if (env.ENABLED !== "yes") throw new Refused(503, "off");

  const phone = request.headers.get("x-phone") ?? "";
  const question = request.headers.get("x-question") ?? "";
  if (!CODE.test(phone) || !CODE.test(question)) throw new Refused(400, "bad");
  const text = await request.text();
  if (text.length > (make === scan ? MOST_PICTURE_BYTES : MOST_BYTES)) throw new Refused(413, "long");
  const input = make(parse(text));

  const day = new Date().toISOString().slice(0, 10);
  const use = {
    day,
    phone: await code(phone),
    // With the day in it, so nobody can be followed from one day to the next.
    network: await code(`${day} ${networkOf(request.headers.get("cf-connecting-ip") ?? "")}`),
    question,
    notes: make === notes,
  };
  const limits = env.LIMITS.get(env.LIMITS.idFromName("everyone"));
  const refused = await limits.take(use, {
    perPhone: Number(env.PER_PHONE), perNetwork: Number(env.PER_NETWORK), everyone: Number(env.EVERYONE),
  });
  if (refused) throw new Refused(429, refused);

  let result;
  try {
    result = await ask(env, input);
  } catch (e) {
    await limits.settle(use, 0, true);
    throw e;
  }
  const message = result.choices?.[0]?.message ?? {};
  const reply = {
    text: message.content ?? "",
    calls: (message.tool_calls ?? []).map((it) => ({
      id: it.id, name: it.function.name, arguments: it.function.arguments,
    })),
  };
  // A question typed on Home is read first and then asked in the chat. It counts once, there.
  const passedOn = make === read && /"kind"\s*:\s*"QUESTION"/.test(reply.text);
  await limits.settle(use, cost(result.usage), passedOn || (!reply.text && !reply.calls.length));
  return reply;
}

/** Tries again once, because the AI is sometimes full for a moment. */
async function ask(env, input) {
  for (let last = false; ; last = true) {
    let timer;
    const tooLong = new Promise((_, fail) => (timer = setTimeout(() => fail(new Error("too long")), PATIENCE)));
    try {
      const options = { ...input, chat_template_kwargs: { enable_thinking: false } };
      return await Promise.race([env.AI.run(env.MODEL, options, { rejectIfBusy: true }), tooLong]);
    } catch (e) {
      if (last) throw new Refused(503, "busy");
      await new Promise((go) => setTimeout(go, 700));
    } finally {
      clearTimeout(timer);
    }
  }
}

/** Cloudflare says what an answer cost. The rest is its price list for Gemma 4, in case it doesn't. */
const cost = (usage) =>
  usage?.neurons ?? ((usage?.prompt_tokens ?? 3_000) * 9_091 + (usage?.completion_tokens ?? 500) * 27_273) / 1e6;

const names = (list) => (Array.isArray(list) ? list.slice(0, 100).map((it) => short(it, 60)) : []);

function read(body) {
  const line = {
    today: short(body.today, 10),
    weekday: short(body.weekday, 10),
    categories_out: names(body.categories_out),
    categories_in: names(body.categories_in),
    goals: names(body.goals),
    line: typed(body.line),
  };
  return {
    messages: [{ role: "system", content: READ }, { role: "user", content: JSON.stringify(line) }],
    response_format: { type: "json_schema", json_schema: { name: "line", schema: LINE } },
    max_tokens: 1_000,
  };
}

/** Reads a receipt or a screenshot. The picture goes to the AI and nowhere else. */
function scan(body) {
  const facts = {
    today: short(body.today, 10),
    categories_out: names(body.categories_out),
    categories_in: names(body.categories_in),
  };
  const picture = short(body.picture, MOST_PICTURE_BYTES);
  // Every JPEG starts like this. The AI must never get an address to fetch.
  if (!/^\/9j\/[A-Za-z0-9+/]+=*$/.test(picture)) throw new Refused(400, "bad");
  return {
    messages: [
      { role: "system", content: SCAN },
      {
        role: "user",
        content: [
          { type: "text", text: JSON.stringify(facts) },
          { type: "image_url", image_url: { url: `data:image/jpeg;base64,${picture}` } },
        ],
      },
    ],
    response_format: { type: "json_schema", json_schema: { name: "picture", schema: PICTURE } },
    max_tokens: 3_000,
  };
}

function chat(body) {
  const { messages } = body;
  if (!Array.isArray(messages) || !messages.length || messages.length > MOST_MESSAGES) throw new Refused(400, "bad");
  const told = messages.map(message);
  const newest = told.findLast((it) => it.role === "user");
  if (!newest) throw new Refused(400, "bad");
  newest.content = JSON.stringify({ ...JSON.parse(newest.content), reminder: REMINDER });
  return {
    messages: [{ role: "system", content: CHAT }, ...told],
    tools: TOOLS,
    tool_choice: body.last === true ? "none" : "auto",
    max_tokens: 600,
  };
}

/** Copies only what a message from the app has, so nobody can add instructions of their own. */
function message(it) {
  if (it?.role === "user") {
    typed(parse(it.content).question);
    return { role: "user", content: it.content };
  }
  if (it?.role === "tool") return { role: "tool", tool_call_id: short(it.id, 100), content: short(it.content, 20_000) };
  if (it?.role !== "assistant") throw new Refused(400, "bad");
  const calls = Array.isArray(it.calls) ? it.calls.slice(0, 10) : [];
  return {
    role: "assistant",
    content: short(it.content ?? "", 4_000),
    ...(calls.length && {
      tool_calls: calls.map((call) => ({
        id: short(call?.id, 100),
        type: "function",
        function: { name: short(call?.name, 40), arguments: short(call?.arguments, 2_000) },
      })),
    }),
  };
}

function notes(body) {
  if (!Array.isArray(body.messages)) throw new Refused(400, "bad");
  return {
    messages: [{ role: "system", content: NOTES }, { role: "user", content: JSON.stringify(body) }],
    max_tokens: 600,
  };
}

function parse(text) {
  try {
    const value = JSON.parse(text);
    if (value && typeof value === "object") return value;
  } catch {
    // Refused below.
  }
  throw new Refused(400, "bad");
}

function short(value, most) {
  if (typeof value !== "string") throw new Refused(400, "bad");
  if (value.length > most) throw new Refused(413, "long");
  return value;
}

/** What the person typed. */
const typed = (value) => short(value, MOST_LETTERS);

/** One home gets a whole block of IPv6 addresses, so only the front part tells homes apart. */
const networkOf = (ip) => (ip.includes(":") ? ip.split(":").slice(0, 4).join(":") : ip);

async function code(text) {
  const bytes = new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text)));
  return Array.from(bytes.slice(0, 12), (it) => it.toString(16).padStart(2, "0")).join("");
}
