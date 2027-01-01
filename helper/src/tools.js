// What the AI may ask the phone for, and the form of a line that was read. The same as in GeminiClient.kt.

const text = (description, options) => ({ type: "string", description, ...(options && { enum: options }) });
const tool = (name, description, properties, required) => ({
  type: "function",
  function: { name, description, parameters: { type: "object", properties, ...(required && { required }) } },
});

export const TOOLS = [
  tool(
    "look_up",
    "Searches the person's entries. Gives totals over everything that matches, by category and by month, and the " +
      "entries themselves. Leave a filter out to not use it.",
    {
      from: text("First day, YYYY-MM-DD."),
      to: text("Last day, YYYY-MM-DD."),
      direction: text("OUT for spending, IN for money received.", ["OUT", "IN"]),
      category: text("The exact name of one category."),
      words: {
        type: "array",
        description:
          "Finds entries with any of these words. Entries can be in English or Indonesian, so give both, such as coffee and kopi.",
        items: { type: "string" },
      },
      sort: text("Which entries come first.", ["newest", "largest"]),
    },
  ),
  tool(
    "calculate",
    "Does one sum with two numbers. percent gives a as a part of b.",
    {
      operation: text("What to do.", ["add", "subtract", "multiply", "divide", "percent"]),
      a: { type: "number", description: "The first number, in whole rupiah if it is money, such as 15000." },
      b: { type: "number", description: "The second number." },
    },
    ["operation", "a", "b"],
  ),
];

const entry = {
  description: { type: "string" },
  amount: { type: "integer" },
  direction: { type: "string", enum: ["OUT", "IN", "SAVE", "TAKE"] },
  category: { type: "string" },
  date: { type: "string" },
};

export const LINE = {
  type: "object",
  properties: {
    kind: { type: "string", enum: ["ENTRIES", "QUESTION", "UNSURE"] },
    entries: { type: "array", items: { type: "object", properties: entry, required: Object.keys(entry) } },
  },
  required: ["kind", "entries"],
};

/** What a picture turns into. It can't say that money goes into a saving goal. */
export const PICTURE = {
  type: "object",
  properties: {
    entries: {
      type: "array",
      items: {
        type: "object",
        properties: { ...entry, direction: { type: "string", enum: ["OUT", "IN"] } },
        required: Object.keys(entry),
      },
    },
  },
  required: ["entries"],
};
