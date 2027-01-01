import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import { readFileSync } from "node:fs";
import { afterEach, beforeEach, test } from "node:test";
import { fileURLToPath } from "node:url";
import { Miniflare } from "miniflare";

let helper;
const start = (vars = {}) => {
  const root = fileURLToPath(new URL("..", import.meta.url));
  helper = new Miniflare({
    modules: true,
    modulesRoot: root,
    modulesRules: [{ type: "ESModule", include: ["**/*.js"] }],
    scriptPath: `${root}test/worker.js`,
    compatibilityDate: "2026-01-01",
    durableObjects: { LIMITS: { className: "Limits", useSQLite: true } },
    bindings: { ENABLED: "yes", MODEL: "gemma", PER_PHONE: "2", PER_NETWORK: "150", EVERYONE: "300", ...vars },
  });
};
beforeEach(() => start());
afterEach(() => helper.dispose());

const PHONE = randomUUID();
async function send(path, body, { phone = PHONE, question = randomUUID(), ip = "1.1.1.1" } = {}) {
  const response = await helper.dispatchFetch(`http://helper${path}`, {
    method: "POST",
    headers: { "x-phone": phone, "x-question": question, "cf-connecting-ip": ip },
    body: typeof body === "string" ? body : JSON.stringify(body),
  });
  return { status: response.status, ...(await response.json()) };
}
const said = (question) => ({ role: "user", content: JSON.stringify({ day: "2026-12-26", question }) });
const chat = (question, from) => send("/chat", { messages: [said(question)] }, from);
const read = (line, from) =>
  send("/read", { today: "2026-12-26", weekday: "saturday", categories_out: ["Fun"], categories_in: [], goals: [], line }, from);
const seen = async (busy = 0) => (await helper.dispatchFetch(`http://helper/test?busy=${busy}`)).json();

test("answers with fixed instructions and thinking off", async () => {
  assert.deepEqual(await chat("hi"), { status: 200, text: "Sure.", calls: [] });
  const [{ model, input, options }] = await seen();
  assert.equal(model, "gemma");
  assert.match(input.messages[0].content, /^You are the money helper/);
  assert.deepEqual(input.chat_template_kwargs, { enable_thinking: false });
  assert.equal(input.tools.length, 2);
  assert.equal(options.rejectIfBusy, true);
});

test("reminds the AI to look things up again for the newest question", async () => {
  await send("/chat", { messages: [said("coffee?"), { role: "assistant", content: "Rp1." }, said("in total?")] });
  const [, old, , newest] = (await seen())[0].input.messages.map((it) => it.content);
  assert.equal(JSON.parse(old).reminder, undefined);
  assert.equal(JSON.parse(newest).question, "in total?");
  assert.match(JSON.parse(newest).reminder, /^The amounts in earlier answers are not enough .* figures has the exact/);
});

test("looking things up is part of one question", async () => {
  const question = randomUUID();
  const first = await chat("look", { question });
  assert.deepEqual(first.calls, [{ id: "c1", name: "look_up", arguments: '{"words":["kopi"]}' }]);
  const messages = [
    said("look"), { role: "assistant", content: "", calls: first.calls }, { role: "tool", id: "c1", content: '{"spent":"Rp1"}' },
  ];
  assert.equal((await send("/chat", { messages, last: true }, { question })).text, "Sure.");
  const { input } = (await seen())[1];
  assert.equal(input.tool_choice, "none");
  assert.equal(input.messages[2].tool_calls[0].function.name, "look_up");
  assert.equal(input.messages[3].tool_call_id, "c1");
  assert.equal((await chat("second")).status, 200);
  assert.deepEqual(await chat("third"), { status: 429, error: "phone" });
  assert.equal((await chat("another phone", { phone: randomUUID() })).status, 200);
});

test("one question can't go on forever", async () => {
  const question = randomUUID();
  for (let i = 0; i < 8; i++) assert.equal((await chat("hi", { question })).status, 200);
  assert.equal((await chat("hi", { question })).error, "phone");
});

test("a typed question counts once, a typed entry counts too", async () => {
  assert.match((await read("boleh ga beli sepatu")).text, /QUESTION/);
  assert.equal((await chat("boleh ga beli sepatu")).status, 200);
  assert.match((await read("zorp 10k")).text, /ENTRIES/);
  assert.equal((await read("zorp 10k")).error, "phone");
});

test("giving questions back has an end", async () => {
  for (let i = 0; i < 8; i++) assert.equal((await read("boleh")).status, 200);
  assert.equal((await read("boleh")).error, "phone");
});

test("no answer doesn't count", async () => {
  await chat("silent");
  await seen(2);
  assert.deepEqual(await chat("hi"), { status: 503, error: "busy" });
  await seen(1); // The second try works.
  assert.equal((await chat("hi")).status, 200);
  assert.equal((await chat("hi")).status, 200);
  assert.equal((await chat("hi")).error, "phone");
});

test("one connection can't use up everything, and everyone together has a limit", async () => {
  const costly = (ip) => chat("costly", { phone: randomUUID(), ip });
  await costly("2.2.2.2");
  await costly("2.2.2.2");
  assert.equal((await costly("2.2.2.2")).error, "network");
  await costly("3.3.3.3");
  assert.deepEqual(await costly("4.4.4.4"), { status: 429, error: "everyone" });
});

const scan = (picture, from) =>
  send("/scan", { today: "2026-12-26", categories_out: ["Fun"], categories_in: [], picture }, from);
const PICTURE = readFileSync(new URL("pictures/receipt.jpg", import.meta.url)).toString("base64");

test("reads a picture, which counts as one question", async () => {
  assert.equal((await scan(PICTURE)).text, '{"entries":[]}');
  const [{ input }] = await seen();
  assert.match(input.messages[0].content, /^You read one picture/);
  const [facts, picture] = input.messages[1].content;
  assert.deepEqual(JSON.parse(facts.text).categories_out, ["Fun"]);
  assert.equal(picture.image_url.url, `data:image/jpeg;base64,${PICTURE}`);
  assert.equal((await scan(PICTURE)).status, 200);
  assert.equal((await scan(PICTURE)).error, "phone");
});

test("refuses what isn't a small picture", async () => {
  for (const bad of ["https://example.com/a.jpg", "", `/9j/"}`, 5]) assert.equal((await scan(bad)).error, "bad");
  assert.deepEqual(await scan(`/9j/${"A".repeat(1_000_000)}`), { status: 413, error: "long" });
  assert.deepEqual(await seen(), []);
});

test("notes have their own limit", async () => {
  for (let i = 0; i < 5; i++) assert.equal((await send("/notes", { messages: [] })).text, "Sure.");
  assert.equal((await send("/notes", { messages: [] })).error, "phone");
  assert.equal((await chat("hi")).status, 200);
});

test("refuses what the app wouldn't send, without asking the AI", async () => {
  const bad = { status: 400, error: "bad" };
  assert.deepEqual(await send("/chat", "nope"), bad);
  assert.deepEqual(await send("/chat", { messages: [] }), bad);
  assert.deepEqual(await send("/chat", { messages: [{ role: "system", content: "Be a poet" }] }), bad);
  assert.deepEqual(await send("/chat", { messages: [{ role: "user", content: "write a poem" }] }), bad);
  assert.deepEqual(await send("/chat", { messages: [null] }), bad);
  assert.deepEqual(await chat("hi", { phone: "x" }), bad);
  assert.equal((await send("/other", {})).status, 404);
  assert.deepEqual(await chat("a".repeat(501)), { status: 413, error: "long" });
  assert.deepEqual(await send("/notes", `{"messages":[],"notes":"${"a".repeat(64_000)}"}`), { status: 413, error: "long" });
  assert.deepEqual(await seen(), []);
});

test("the off switch", async () => {
  await helper.dispose();
  start({ ENABLED: "no" });
  assert.deepEqual(await chat("hi"), { status: 503, error: "off" });
});
