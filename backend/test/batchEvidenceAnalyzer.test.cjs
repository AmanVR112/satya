const { test } = require("node:test");
const assert = require("node:assert/strict");
const { analyzeSources } = require("../dist/ai/batchEvidenceAnalyzer");

const sources = ["The tower stands in Paris.", "The tower is in Lyon."].map(excerpt => ({ excerpt, source: {} }));
const judgments = sources.map((_, id) => ({
    id, finding: id ? "CONTRADICTS" : "DIRECT_FULL", passage: id, state: "UNKNOWN", changed: false,
}));
const reply = rows => Response.json({ message: { content: JSON.stringify(rows) } });

test("two sources share one request and retain their separate judgments", async t => {
    const mock = t.mock.method(global, "fetch", async () => reply([...judgments].reverse()));
    const result = await analyzeSources("The tower is in Paris.", sources, new AbortController().signal);
    assert.equal(mock.mock.callCount(), 1);
    assert.deepEqual(result.map(r => r.analysis.relation), ["SUPPORTS", "CONTRADICTS"]);
});

test("a quotation attributed to the wrong source cannot support a claim", async t => {
    t.mock.method(global, "fetch", async () => reply([{ ...judgments[0], passage: 1 }, judgments[1]]));
    const [result] = await analyzeSources("The tower is in Paris.", sources, new AbortController().signal);
    assert.equal(result.analysis.relation, "CONTEXT_ONLY");
    assert.equal(result.coverage.coverage, "NONE");
});

test("missing or duplicate source judgments are rejected", async t => {
    t.mock.method(global, "fetch", async () => reply([judgments[0], judgments[0]]));
    await assert.rejects(analyzeSources("Location", sources, new AbortController().signal), /Incomplete/);
});

test("context overflow splits the batch without dropping source text", async t => {
    const seen = [];
    t.mock.method(global, "fetch", async (_, opts) => {
        const items = JSON.parse(JSON.parse(opts.body).messages[1].content).sources;
        if (items.length > 1) return Response.json({error:"prompt exceeds context length"}, {status:400});
        seen.push(items[0].passages[0].text);
        return reply([{ ...judgments[seen.length - 1], id: 0, passage: 0 }]);
    });
    await analyzeSources("Location", sources, new AbortController().signal);
    assert.deepEqual(seen, sources.map(s => s.excerpt));
});

test("a deadline marks unfinished factual claims unverified and stops further searches", async t => {
    const { verificationService } = require("../dist/verification/verification.service");
    const { aiService } = require("../dist/ai/ai.service");
    const { researchService } = require("../dist/research/research.service");
    const database = require("../dist/lib/prisma");
    const original = database.default;
    t.after(() => { database.default = original; });
    const controller = new AbortController();
    const claims = ["A", "B"].map(id => ({ id, claim: id, claimType: "FACTUAL", needsVerification: true }));
    t.mock.method(aiService, "extractClaims", async () => claims);
    database.default = { verificationRequest: {
        create: async () => ({ id: "test", claims }), update: async () => ({}),
    } };
    const search = t.mock.method(researchService, "searchClaim", async (_id, _claim, {signal}) => {
        controller.abort();
        signal.throwIfAborted();
    });
    const response = await verificationService.verifyText("A. B.", controller.signal);
    assert.equal(search.mock.callCount(), 1);
    assert.deepEqual(response.results.map(r => r.assessment.assessment), ["UNVERIFIED", "UNVERIFIED"]);
});
