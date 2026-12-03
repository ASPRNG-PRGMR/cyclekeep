// Pure simulation helpers. No persistence, networking, encryption, or predictions.
export const FLOWS = ["none", "spotting", "light", "medium", "heavy"];
export const SYMPTOMS = ["Cramps", "Headache", "Low energy", "Bloating"];
export const clone = (value) => structuredClone(value);

export function isoDate(date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;
}

export function parseDate(value) {
  // Local noon keeps calendar dates stable across DST boundaries.
  return new Date(`${value}T12:00:00`);
}

export function addDays(value, count) {
  const date = parseDate(value);
  date.setDate(date.getDate() + count);
  return isoDate(date);
}

export function dayDifference(start, end) {
  return Math.round(
    (Date.parse(`${end}T12:00:00Z`) - Date.parse(`${start}T12:00:00Z`)) /
      86400000,
  );
}

export function validDate(value) {
  return (
    typeof value === "string" &&
    /^\d{4}-\d{2}-\d{2}$/.test(value) &&
    Number.isFinite(parseDate(value).getTime()) &&
    isoDate(parseDate(value)) === value
  );
}

export function validateRecord(record, today) {
  if (
    !record ||
    typeof record !== "object" ||
    !validDate(record.date) ||
    record.date > today
  ) {
    throw new Error("Choose a valid date on or before the demo's today.");
  }
  if (!FLOWS.includes(record.flow))
    throw new Error("Choose a recognised bleeding level.");
  if (
    !Array.isArray(record.symptoms) ||
    record.symptoms.length > SYMPTOMS.length ||
    record.symptoms.some((item) => !SYMPTOMS.includes(item)) ||
    new Set(record.symptoms).size !== record.symptoms.length
  ) {
    throw new Error("The sample entry contains unsupported symptoms.");
  }
  if (typeof record.note !== "string" || record.note.length > 500) {
    throw new Error("Notes must be text, with at most 500 characters.");
  }
  if (!["phone", "laptop", "watch"].includes(record.source)) {
    throw new Error("The sample entry has an unknown source device.");
  }
  // Copy only allowed fields. Imported object keys never become application state.
  return {
    date: record.date,
    flow: record.flow,
    symptoms: [...record.symptoms],
    note: record.note,
    source: record.source,
  };
}

export function validateBackup(value, today) {
  if (
    !value ||
    value.app !== "cyclekeep-prototype" ||
    value.demo !== true ||
    value.schema_version !== 1
  ) {
    throw new Error(
      "Choose a Cyclekeep prototype JSON export (version 1). Real health-data backups are not supported.",
    );
  }
  if (!Array.isArray(value.records) || value.records.length > 1000) {
    throw new Error("A demo backup can contain up to 1,000 sample entries.");
  }
  const records = value.records.map((record) => validateRecord(record, today));
  if (new Set(records.map((record) => record.date)).size !== records.length) {
    throw new Error(
      "This file has more than one sample entry for the same date.",
    );
  }
  return records.sort((a, b) => a.date.localeCompare(b.date));
}

export function differenceCount(left, right) {
  const a = new Map(left.map((record) => [record.date, record]));
  const b = new Map(right.map((record) => [record.date, record]));
  return [...new Set([...a.keys(), ...b.keys()])].filter(
    (date) => JSON.stringify(a.get(date)) !== JSON.stringify(b.get(date)),
  ).length;
}

export function upsert(records, entry) {
  return [
    ...records.filter((record) => record.date !== entry.date),
    clone(entry),
  ].sort((a, b) => a.date.localeCompare(b.date));
}

export function toCSV(records) {
  const cell = (value) => {
    let text = String(value);
    // Quoting alone does not prevent spreadsheet formulas in free text.
    if (/^[\s]*[=+@-]/.test(text) || /^[\t\r\n]/.test(text)) text = `'${text}`;
    return `"${text.replaceAll('"', '""')}"`;
  };
  return (
    [
      ["date", "flow", "symptoms", "note", "source"],
      ...records.map((record) => [
        record.date,
        record.flow,
        record.symptoms.join("; "),
        record.note,
        record.source,
      ]),
    ]
      .map((row) => row.map(cell).join(","))
      .join("\r\n") + "\r\n"
  );
}
