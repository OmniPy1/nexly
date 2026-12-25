import assert from "node:assert/strict";
import test from "node:test";
import { safeName } from "./names.ts";

test("download names stay safe", () => {
  assert.equal(safeName("True black", "png"), "true-black.png");
  assert.equal(safeName("///", "jpeg"), "nexly.jpeg");
});
