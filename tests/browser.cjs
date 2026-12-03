/* Optional end-to-end smoke test. Run the Python server first. */
const assert = require("node:assert/strict");
const fs = require("node:fs/promises");
const os = require("node:os");
const path = require("node:path");
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || "playwright");

(async () => {
  const browser = await chromium.launch({ headless: true });
  const directory = await fs.mkdtemp(
    path.join(os.tmpdir(), "cyclekeep-smoke-"),
  );
  try {
    const context = await browser.newContext({
      viewport: { width: 1440, height: 1050 },
    });
    const page = await context.newPage();
    const url = process.env.CYCLEKEEP_TEST_URL || "http://127.0.0.1:8000";
    const errors = [];
    const externalRequests = [];
    page.on("pageerror", (error) => errors.push(error.message));
    page.on("console", (message) => {
      if (message.type() === "error") errors.push(message.text());
    });
    page.on("request", (request) => {
      if (new URL(request.url()).origin !== new URL(url).origin)
        externalRequests.push(request.url());
    });
    await page.goto(url);
    await page.getByRole("heading", { name: "A moment for you." }).waitFor();
    const seed = await (await page.request.get(`${url}/api/demo`)).json();
    const device = (name) =>
      page.locator(`.device-button[data-device="${name}"]`).click();
    const tab = (name) => page.locator(`[data-tab="${name}"]`).click();
    const action = (name) =>
      page.locator(`#app-content [data-action="${name}"]`).click();
    const exportJSON = async (filename) => {
      const downloadPromise = page.waitForEvent("download");
      await action("export-json");
      const download = await downloadPromise;
      const file = path.join(directory, filename);
      await download.saveAs(file);
      return { file, value: JSON.parse(await fs.readFile(file, "utf8")) };
    };
    const editToday = async (note) => {
      await tab("today");
      await action("log");
      await page.locator('[name="flow"][value="medium"]').check();
      await page.locator('[name="symptom"][value="Cramps"]').check();
      await page.locator("#entry-note").fill(note);
      await page.getByRole("button", { name: "Save sample entry" }).click();
    };
    await editToday("Fictional check-in.");
    await page.locator("#laptop-online").uncheck();
    await tab("data");
    await action("sync");
    assert.match(await page.locator("#toast").textContent(), /asleep/);
    await device("laptop");
    assert.equal(
      (await exportJSON("offline-laptop.json")).value.records.length,
      seed.records.length,
    );
    await page.locator("#laptop-online").check();
    await action("sync");
    await page.getByText("Demo snapshot created", { exact: true }).waitFor();
    const synced = await exportJSON("synced.json");
    assert.equal(synced.value.records.length, seed.records.length + 1);
    await editToday("Laptop version");
    await device("phone");
    await editToday("Phone version");
    await tab("data");
    await action("sync");
    await page.getByRole("button", { name: "Use laptop versions" }).click();
    const resolved = await exportJSON("resolved.json");
    assert.equal(
      resolved.value.records.find((entry) => entry.date === seed.today).note,
      "Laptop version",
    );

    await device("watch");
    await page.locator('[data-action="watch-show-queue"]').click();
    await page
      .getByText("No watch entries waiting.", { exact: true })
      .waitFor();
    await page.locator('[data-action="watch-home"]').click();
    await page.locator('[data-action="watch-log"]').click();
    await page.locator('[data-action="watch-deliver"]').click();
    await page.getByRole("button", { name: "Use watch entry" }).click();
    await page
      .getByText("Delivered to the phone preview.", { exact: true })
      .waitFor();
    await device("phone");
    await tab("data");
    await action("sync");
    assert.equal(
      (await exportJSON("watch.json")).value.records.find(
        (entry) => entry.date === seed.today,
      ).source,
      "watch",
    );
    await action("recover");
    await page.getByRole("button", { name: "Recover phone preview" }).click();
    await page
      .getByRole("heading", { name: "A history that stays." })
      .waitFor();

    await tab("data");
    await page.locator("#import-file").setInputFiles(synced.file);
    await page
      .getByRole("heading", { name: "Preview your demo restore" })
      .waitFor();
    await page.getByRole("button", { name: "Restore sample entries" }).click();
    assert.equal(
      (await exportJSON("restored.json")).value.records.find(
        (entry) => entry.date === seed.today,
      ).note,
      "Fictional check-in.",
    );
    const invalid = path.join(directory, "invalid.json");
    await fs.writeFile(invalid, '{"demo":false}');
    await page.locator("#import-file").setInputFiles(invalid);
    await page.waitForFunction(() =>
      document.querySelector("#toast").textContent.includes("prototype JSON export"),
    );
    assert.match(
      await page.locator("#toast").textContent(),
      /prototype JSON export/,
    );
    assert.equal(
      (await exportJSON("unchanged.json")).value.records.length,
      seed.records.length + 1,
    );

    // Imported text is rendered as text, and CSV does not turn it into a formula.
    const textBackup = {
      ...synced.value,
      records: [
        {
          ...synced.value.records.at(-1),
          note: '<img src=x onerror="alert(1)">',
        },
      ],
    };
    const textFile = path.join(directory, "text.json");
    await fs.writeFile(textFile, JSON.stringify(textBackup));
    await page.locator("#import-file").setInputFiles(textFile);
    await page.getByRole("button", { name: "Restore sample entries" }).click();
    await tab("calendar");
    assert.equal(await page.locator("#app-content img").count(), 0);
    await page
      .getByText('<img src=x onerror="alert(1)">', { exact: true })
      .waitFor();
    await page.locator('[data-setting="phaseOverlay"]').uncheck();
    assert.equal(await page.locator(".calendar-day.estimated").count(), 0);
    await page.getByRole("button", { name: "Previous month" }).click();
    await page.getByRole("button", { name: "Next month" }).click();

    // Delete propagates on sync without erasing an earlier in-tab snapshot.
    await page.locator('[data-action="log-selected"]').click();
    await page.locator("#delete-entry").click();
    await page
      .getByRole("button", { name: "Delete entry", exact: true })
      .click();
    await tab("data");
    await action("sync");
    const empty = await exportJSON("empty.json");
    assert.equal(empty.value.records.length, 0);
    await device("laptop");
    assert.equal(
      (await exportJSON("empty-laptop.json")).value.records.length,
      0,
    );

    await page.locator('[data-setting="reduceMotion"]').check();
    assert.equal(
      await page
        .locator("body")
        .evaluate((body) => body.classList.contains("reduce-motion")),
      true,
    );
    await page.emulateMedia({ reducedMotion: "reduce" });
    await tab("calendar");
    await page.waitForTimeout(50);
    const alignment = await page.evaluate(() => {
      const a = document
        .querySelector('[aria-current="page"]')
        .getBoundingClientRect();
      const b = document.querySelector(".nav-bubble").getBoundingClientRect();
      return Math.abs(a.x + a.width / 2 - b.x - b.width / 2);
    });
    assert.ok(
      alignment < 1,
      "Reduced-motion navigation bubble aligns immediately",
    );
    for (const width of [320, 390, 768, 1440]) {
      await page.setViewportSize({ width, height: 950 });
      for (const name of ["phone", "laptop", "watch"]) {
        await device(name);
        assert.equal(
          await page.evaluate(
            () => document.documentElement.scrollWidth > innerWidth,
          ),
          false,
          `${name} has no horizontal overflow at ${width}px`,
        );
      }
    }
    await page.reload();
    await page.getByRole("heading", { name: "A moment for you." }).waitFor();
    await tab("data");
    assert.equal(
      (await exportJSON("reset.json")).value.records.length,
      seed.records.length,
    );
    assert.deepEqual(errors, []);
    assert.deepEqual(externalRequests, []);
    console.log(
      "Browser smoke passed: offline sync, conflict choice, watch queue, recovery, export/import, deletion, reduced motion, responsive layouts, and refresh reset.",
    );
  } finally {
    await browser.close();
    await fs.rm(directory, { recursive: true, force: true });
  }
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
