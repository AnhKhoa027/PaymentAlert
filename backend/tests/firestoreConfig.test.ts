import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";

test("Firestore composite indexes specify more than one document field", () => {
  const file = new URL("../../firestore/firestore.indexes.json", import.meta.url);
  const config = JSON.parse(readFileSync(file, "utf8")) as {
    indexes: { collectionGroup: string; fields: { fieldPath: string }[] }[];
  };

  for (const index of config.indexes) {
    const documentFields = index.fields.filter(({ fieldPath }) => fieldPath !== "__name__");
    assert.ok(documentFields.length >= 2, `${index.collectionGroup} must use a single-field index`);
  }
});
