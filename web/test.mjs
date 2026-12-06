import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import vm from "node:vm";

const html = await readFile(new URL("./index.html", import.meta.url), "utf8");
const manifest = JSON.parse(await readFile(new URL("./manifest.webmanifest", import.meta.url), "utf8"));
const serviceWorker = await readFile(new URL("./sw.js", import.meta.url), "utf8");

test("browser app contains the primary JARVIS interaction controls", () => {
  for (const id of ["messages", "prompt", "send", "language", "mode", "searchToggle", "clearChat", "settingsModal", "backendUrl", "clientToken"]) {
    assert.match(html, new RegExp('id="' + id + '"'));
  }
});

test("browser app uses HTTPS-only backend configuration and verified health connection", () => {
  assert.match(html, /parsed\.protocol!=='https:'/);
  assert.match(html, /\/health\/auth/);
  assert.match(html, /Authorization:'Bearer '\+key/);
});

test("browser source links are restricted to HTTPS", () => {
  assert.match(html, /u\.protocol!=='https:'/);
  assert.match(html, /noopener noreferrer/);
});

test("web manifest is configured as an installable standalone shell", () => {
  assert.equal(manifest.name, "JARVIS Assistant");
  assert.equal(manifest.display, "standalone");
  assert.equal(manifest.start_url, "./");
});

test("service worker caches only same-origin GET navigation and supports offline shell", () => {
  assert.match(serviceWorker, /request\.method !== "GET"/);
  assert.match(serviceWorker, /request\.mode === "navigate"/);
  assert.match(serviceWorker, /caches\.match\("\.\/index\.html"\)/);
  new vm.Script(serviceWorker, { filename: "web/sw.js" });
});

test("inline browser JavaScript parses without executing browser side effects", () => {
  const scripts = [...html.matchAll(/<script>([\s\S]*?)<\/script>/g)];
  assert.equal(scripts.length, 1);
  new vm.Script(scripts[0][1], { filename: "web/index.html:inline-script" });
});
