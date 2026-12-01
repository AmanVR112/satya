import "dotenv/config";
import express from "express";
import path from "node:path";
import { verificationService } from "./verification/verification.service";

const app = express();
const apk = path.resolve(__dirname, "../dist/Satya-demo.apk");
process.env.SATYA_FREE_DEMO = "1";
let busy = false;

app.get("/Satya.apk", (_req, res) => {
    res.download(apk, "Satya.apk");
});

app.post("/verification", express.json({ limit: "24kb" }), async (req, res) => {
    const text = req.body?.text;
    if (typeof text !== "string" || !text.trim() || text.length > 5000) {
        res.status(400).json({ message: "Submit between 1 and 5000 characters." });
        return;
    }
    if (busy) {
        res.status(429).json({ message: "Another check is running. Try again shortly." });
        return;
    }
    busy = true;
    try {
        const data = await verificationService.verifyText(text);
        res.json({ message: "Verification completed", data });
    } catch (error) {
        console.error("Demo verification failed", error instanceof Error ? error.name : "Unknown error");
        res.status(503).json({ message: "Verification is temporarily unavailable." });
    } finally {
        busy = false;
    }
});

app.use((_req, res) => { res.sendStatus(404); });
app.listen(34178, "127.0.0.1");
