import real, { Limits } from "../src/index.js";
export { Limits };

let busy = 0;
const seen = [];

/** Stands in for the AI. What it answers depends on what is asked. */
const AI = {
  async run(model, input, options) {
    seen.push({ model, input, options });
    if (busy > 0) {
      busy--;
      throw new Error("Out of capacity");
    }
    const last = input.messages.at(-1).content;
    if (Array.isArray(last)) return { choices: [{ message: { content: '{"entries":[]}' } }], usage: { neurons: 10 } };
    if (last.includes('"look"')) {
      const call = { id: "c1", type: "function", function: { name: "look_up", arguments: '{"words":["kopi"]}' } };
      return { choices: [{ message: { content: null, tool_calls: [call] } }], usage: { neurons: 10 } };
    }
    const kind = last.includes("boleh") ? "QUESTION" : "ENTRIES";
    const content = input.response_format ? JSON.stringify({ kind, entries: [] }) : last.includes("silent") ? "" : "Sure.";
    return { choices: [{ message: { content } }], usage: { neurons: last.includes("costly") ? 100 : 10 } };
  },
};

export default {
  async fetch(request, env) {
    const { pathname, searchParams } = new URL(request.url);
    if (pathname === "/test") {
      busy = Number(searchParams.get("busy") ?? 0);
      return Response.json(seen.splice(0));
    }
    return real.fetch(request, { ...env, AI });
  },
};
