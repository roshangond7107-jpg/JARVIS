import { randomBytes } from "node:crypto";
import { spawn } from "node:child_process";
import process from "node:process";

const host = "127.0.0.1";
const port = Number.parseInt(process.env.PORT || "8080", 10);
const ollamaBase = (process.env.OLLAMA_URL || "http://127.0.0.1:11434").replace(/\/$/, "");
const preferredModel = process.env.OLLAMA_MODEL || "qwen2.5:1.5b";

if (Number(process.versions.node.split(".")[0]) < 20) {
  console.error("JARVIS local mode needs Node.js 20 or newer.");
  process.exit(1);
}

let ollama;
try {
  const response = await fetch(ollamaBase + "/api/tags", { signal: AbortSignal.timeout(2500) });
  if (!response.ok) throw new Error("Ollama returned HTTP " + response.status);
  ollama = await response.json();
} catch {
  console.error("Ollama is not reachable at " + ollamaBase + ".");
  console.error("Install and start Ollama, then download a small model such as:");
  console.error("  ollama pull " + preferredModel);
  process.exit(1);
}

const models = Array.isArray(ollama.models) ? ollama.models : [];
const model = models.find((item) => item.name === preferredModel)?.name || models[0]?.name;
if (!model) {
  console.error("Ollama is running, but no model is installed.");
  console.error("Run: ollama pull " + preferredModel);
  process.exit(1);
}

const token = randomBytes(32).toString("hex");
const env = {
  ...process.env,
  HOST: host,
  PORT: String(port),
  OLLAMA_URL: process.env.OLLAMA_URL || "http://127.0.0.1:11434/api/chat",
  OLLAMA_MODEL: model,
  JARVIS_CLIENT_TOKEN: token,
  JARVIS_ALLOWED_ORIGINS: "https://roshangond7107-jpg.github.io"
};

console.log("\nJARVIS local AI is starting.");
console.log("Model: " + model);
console.log("Backend: http://" + host + ":" + port);
console.log("Access token (keep private): " + token);
console.log("\nThis local endpoint is intentionally bound to this laptop only.");
console.log("The Android app requires HTTPS, so this local address cannot be entered there.");
console.log("Keep this window open while testing the backend on this laptop. Press Ctrl+C to stop.\n");

const child = spawn(process.execPath, ["src/server.mjs"], {
  cwd: new URL(".", import.meta.url),
  env,
  stdio: "inherit"
});
child.on("error", (error) => {
  console.error("Could not start the JARVIS backend:", error.message);
  process.exitCode = 1;
});
child.on("exit", (code, signal) => {
  if (signal) process.exitCode = 1;
  else process.exitCode = code ?? 1;
});
for (const signal of ["SIGINT", "SIGTERM"]) {
  process.on(signal, () => child.kill(signal));
}
