const { test } = require("node:test");
const assert = require("node:assert/strict");
const { evidenceAnalyzer } = require("../dist/ai/evidenceAnalyzer");

const overflow = "the prompt is longer than the context length currently available to the model";
const claim = "The Eiffel Tower is in Paris.";
const excerpt = "The Eiffel Tower is located in Paris, France.";

test("context overflow retries once with the original evidence and response schema", async (t) => {
  const requests = [];
  t.mock.method(globalThis, "fetch", async (_url, options) => {
    requests.push(JSON.parse(options.body));
    if (requests.length === 1) return Response.json({ error: overflow }, { status: 400 });
    return Response.json({ message: { content: JSON.stringify({
      relation: "SUPPORTS", directness: "DIRECT", explanation: excerpt,
    }) } });
  });
  const result = await evidenceAnalyzer.analyze(claim, excerpt);
  assert.equal(result.relation, "SUPPORTS");
  assert.equal(requests.length, 2);
  const [original, retry] = requests;
  assert.ok(retry.messages[0].content.length < original.messages[0].content.length);
  assert.deepEqual(retry.messages.slice(1), original.messages.slice(1));
  assert.deepEqual(retry.format, original.format);
});

test("unrelated Ollama errors are surfaced immediately", async (t) => {
  const fetch = t.mock.method(globalThis, "fetch", async () =>
    Response.json({ error: "invalid schema" }, { status: 400 }));
  await assert.rejects(evidenceAnalyzer.analyze(claim, excerpt), /HTTP 400.*invalid schema/);
  assert.equal(fetch.mock.callCount(), 1);
});

test("overflow on both attempts surfaces the failure", async (t) => {
  const fetch = t.mock.method(globalThis, "fetch", async () =>
    Response.json({ error: overflow }, { status: 400 }));
  await assert.rejects(evidenceAnalyzer.analyze(claim, excerpt), /compact instructions.*context length/);
  assert.equal(fetch.mock.callCount(), 2);
});
