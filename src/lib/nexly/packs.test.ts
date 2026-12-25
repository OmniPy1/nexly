import assert from "node:assert/strict";
import test from "node:test";
import { isBundle, packs } from "./packs.ts";

test("packs are versioned and safe", () => {
  assert.equal(packs.length, 4);
  for (const pack of packs) {
    assert.match(pack.version, /^\d+\.\d+$/);
    assert.equal(typeof pack.theme, "object");
    assert.equal("code" in pack, false);
  }
});

test("bundle import rejects a file without theme and navigation", () => {
  assert.equal(isBundle(null), false);
  assert.equal(isBundle({ theme: { accent: "ice" } }), false);
  assert.equal(isBundle({ theme: { accent: "ice" }, nav: { side: "bottom" } }), true);
});
