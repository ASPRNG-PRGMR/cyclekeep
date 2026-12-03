import test from "node:test";
import assert from "node:assert/strict";
import {
  addDays,
  dayDifference,
  validDate,
  validateBackup,
  differenceCount,
  upsert,
  toCSV,
} from "../static/model.js";

const record = {
  date: "2026-12-01",
  flow: "light",
  symptoms: [],
  note: "",
  source: "phone",
};
const backup = (records) => ({
  app: "cyclekeep-prototype",
  demo: true,
  schema_version: 1,
  records,
});

test("calendar arithmetic preserves dates through month, leap-year, and DST boundaries", () => {
  assert.equal(addDays("2028-02-28", 1), "2028-02-29");
  assert.equal(addDays("2026-12-31", 1), "2027-01-01");
  assert.equal(dayDifference("2026-03-07", "2026-03-10"), 3);
  assert.equal(validDate("2026-02-29"), false);
  assert.equal(validDate("2026-2-1"), false);
  assert.equal(validDate("not a date"), false);
});

test("repeated entries replace the same date without duplication or shared references", () => {
  const original = [{ ...record }];
  const result = upsert(original, { ...record, flow: "heavy" });
  assert.equal(result.length, 1);
  assert.equal(original[0].flow, "light");
  result[0].symptoms.push("Cramps");
  assert.equal(record.symptoms.length, 0);
  assert.equal(differenceCount(original, result), 1);
  assert.equal(differenceCount(original, []), 1);
});

test("only supported synthetic JSON backups can be restored", () => {
  assert.deepEqual(validateBackup(backup([record]), "2026-12-01"), [record]);
  for (const bad of [
    null,
    {},
    { ...backup([record]), demo: false },
    { ...backup([record]), schema_version: 2 },
    backup([record, record]),
    backup([{ ...record, date: "2026-12-02" }]),
    backup([{ ...record, flow: "unknown" }]),
    backup([{ ...record, note: "x".repeat(501) }]),
    backup([{ ...record, source: "unknown" }]),
    backup([{ ...record, symptoms: ["Cramps", "Cramps"] }]),
    backup([{ ...record, symptoms: ["unsupported"] }]),
  ]) {
    assert.throws(() => validateBackup(bad, "2026-12-01"));
  }
});

test("import copies only allowed fields without carrying unknown object keys", () => {
  const result = validateBackup(
    backup([{ ...record, token: "not allowed" }]),
    "2026-12-01",
  );
  assert.equal("token" in result[0], false);
  result[0].note = "changed";
  assert.equal(record.note, "");
});

test("CSV protects formula-like text and quotes commas, newlines, and quotes", () => {
  const csv = toCSV([{ ...record, note: '=SUM(1,2)\n"quoted"' }]);
  assert.ok(csv.includes('"\'=SUM(1,2)\n""quoted"""'));
  assert.ok(csv.endsWith("\r\n"));
  assert.ok(toCSV([{ ...record, note: "  @formula" }]).includes("'  @formula"));
});
