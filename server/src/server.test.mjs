import test from "node:test";
import assert from "node:assert/strict";
import { extractResponse, safeTokenEqual, validateChatPayload } from "./server.mjs";

test("compares bearer tokens without accepting different values", () => {
  assert.equal(safeTokenEqual("secret", "secret"), true);
  assert.equal(safeTokenEqual("secret", "other"), false);
  assert.equal(safeTokenEqual("secret", "short"), false);
  assert.equal(safeTokenEqual("", ""), true);
  assert.equal(safeTokenEqual("secret", undefined), false);
});

test("validates a normal chat request and preserves recent context", () => {
  const result = validateChatPayload({
    message: " Hello ",
    webSearch: true,
    messages: [
      { role: "user", content: "Earlier question" },
      { role: "assistant", content: "Earlier answer" },
      { role: "user", content: "Hello" }
    ]
  });
  assert.equal(result.message, "Hello");
  assert.equal(result.webSearch, true);
  assert.equal(result.messages.length, 3);
});

test("rejects oversized and malformed chat payloads", () => {
  assert.throws(() => validateChatPayload({ message: " " }));
  assert.throws(() => validateChatPayload({ message: "x".repeat(8_001) }));
  assert.throws(() => validateChatPayload({
    message: "hi",
    messages: [{ role: "system", content: "not allowed" }]
  }));
  assert.throws(() => validateChatPayload({
    message: "hi",
    messages: [{ role: "assistant", content: "not the latest user turn" }]
  }));
});

test("extracts assistant text and unique web citations", () => {
  const reply = extractResponse({
    output: [{
      type: "message",
      role: "assistant",
      content: [{
        type: "output_text",
        text: "A current answer.",
        annotations: [
          { type: "url_citation", title: "Source A", url: "https://example.com/a" },
          { type: "url_citation", title: "Source A", url: "https://example.com/a" }
        ]
      }]
    }]
  });
  assert.match(reply, /A current answer\./);
  assert.equal((reply.match(/https:\/\/example\.com\/a/g) ?? []).length, 1);
});

test("rejects a provider response without assistant text", () => {
  assert.throws(() => extractResponse({ output: [] }));
});
