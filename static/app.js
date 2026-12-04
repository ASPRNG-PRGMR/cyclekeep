import {
  clone,
  parseDate,
  isoDate,
  addDays,
  dayDifference,
  validDate,
  validateRecord,
  validateBackup,
  differenceCount,
  upsert,
  toCSV,
} from "/static/model.js";

const $ = (selector, root = document) => root.querySelector(selector);
const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];
const escapeHTML = (value) =>
  String(value).replace(
    /[&<>"']/g,
    (char) =>
      ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#39;",
      })[char],
  );
const paths = {
  home: '<path d="m3 10 9-7 9 7v10H7V10m3 10v-6h4v6"/>',
  calendar:
    '<rect x="3" y="5" width="18" height="16" rx="3"/><path d="M7 3v4m10-4v4M3 11h18m-13 4h1m6 0h1m-8 3h1"/>',
  history: '<path d="M3 11a9 9 0 1 1 2 7M3 5v6h6m3-4v6l4 2"/>',
  shield:
    '<path d="m12 3 8 3v6c0 5-8 9-8 9S4 17 4 12V6l8-3Z"/><path d="m8 12 3 3 5-6"/>',
  phone:
    '<rect x="6" y="2" width="12" height="20" rx="3"/><path d="M10 5h4m-3 14h2"/>',
  laptop:
    '<rect x="4" y="4" width="16" height="12" rx="2"/><path d="m4 16-2 4h20l-2-4M9 20h6"/>',
  watch:
    '<rect x="5" y="6" width="14" height="12" rx="5"/><path d="m8 6 1-4h6l1 4m-8 12 1 4h6l1-4m-4-9v3l2 1"/>',
  leaf: '<path d="M5 19C1 8 10 3 21 3c0 11-5 17-16 16Zm0 0L16 8"/>',
  spark:
    '<path d="m12 3 2.5 6.5L21 12l-6.5 2.5L12 21l-2.5-6.5L3 12l6.5-2.5L12 3Z"/>',
  flask:
    '<path d="M9 3h6m-5 0v7l-6 9a1 1 0 0 0 1 2h14a1 1 0 0 0 1-2l-6-9V3M7 15h10"/>',
  download: '<path d="M12 3v12m-5-5 5 5 5-5M4 16v5h16v-5"/>',
  upload: '<path d="M12 16V4m-5 5 5-5 5 5M4 16v5h16v-5"/>',
  sync: '<path d="M20 8a8 8 0 0 0-14-3L3 8m0-5v5h5m-4 8a8 8 0 0 0 14 3l3-3m0 5v-5h-5"/>',
  check: '<path d="m5 12 4 4L19 6"/>',
  left: '<path d="m15 5-7 7 7 7"/>',
  right: '<path d="m9 5 7 7-7 7"/>',
};
const icon = (name) =>
  `<svg class="icon" viewBox="0 0 24 24" aria-hidden="true">${paths[name] || paths.leaf}</svg>`;
$$("[data-icon]").forEach((element) => {
  element.innerHTML = icon(element.dataset.icon);
});

let seed;
let state;
let toastTimer;
let confirmation;
let entrySource = "phone";
let editingDate;
let watchScreen = "today";
const reducedMedia = window.matchMedia("(prefers-reduced-motion: reduce)");
let bubblePosition = null;
let bubbleVelocity = 0;
let bubbleTarget = 0;
let bubbleFrame = 0;
let previousFrame = 0;

function resetState() {
  state = {
    device: state?.device || "phone",
    tab: "today",
    today: seed.today,
    phone: clone(seed.records),
    laptop: clone(seed.records),
    watchQueue: [],
    snapshots: [],
    online: true,
    selectedDate: seed.today,
    month: seed.today.slice(0, 7),
    phaseOverlay: true,
    reduceMotion: false,
    lastSync: null,
  };
  watchScreen = "today";
  $("#laptop-online").checked = true;
  document.body.classList.remove("reduce-motion");
  render();
}

const pending = () => differenceCount(state.phone, state.laptop);
const activeRecords = () =>
  state.device === "laptop" ? state.laptop : state.phone;
const formatDate = (date, options = { day: "numeric", month: "short" }) =>
  parseDate(date).toLocaleDateString("en-GB", options);
const flowLabel = (flow) =>
  ({
    none: "No bleeding",
    spotting: "Spotting",
    light: "Light flow",
    medium: "Medium flow",
    heavy: "Heavy flow",
  })[flow];
const flowSymbol = (flow) =>
  flow === "none" ? "○" : flow === "spotting" ? "·" : "🩸";
const motionReduced = () => state?.reduceMotion || reducedMedia.matches;

function toast(message) {
  clearTimeout(toastTimer);
  $("#toast").textContent = message;
  $("#toast").hidden = false;
  toastTimer = setTimeout(() => {
    $("#toast").hidden = true;
  }, 5500);
}

function confirmAction(title, description, label, callback) {
  confirmation = callback;
  $("#confirm-title").textContent = title;
  $("#confirm-description").textContent = description;
  $("#confirm-action").textContent = label;
  $("#confirm-dialog").showModal();
}

function header(title, subtext = "") {
  return `<header class="app-heading"><div><p class="app-date">${escapeHTML(subtext || formatDate(state.today, { weekday: "long", day: "numeric", month: "long" }))}</p><h2>${title}</h2></div><span class="avatar">${icon("leaf")}</span></header>`;
}

function syncStatus() {
  const count = pending();
  if (count)
    return `${count} sample change${count === 1 ? "" : "s"} waiting for sync`;
  if (state.lastSync) return "Sample history matches the laptop";
  return "Sample history loaded · browser only";
}

function renderToday() {
  const records = activeRecords();
  const todayRecord = records.find((record) => record.date === state.today);
  // Fixed fictional cycle context, not a prediction from the editable records.
  const weekStart = addDays(
    state.today,
    -((parseDate(state.today).getDay() + 6) % 7),
  );
  const week = Array.from({ length: 7 }, (_, index) => {
    const date = addDays(weekStart, index);
    const record = records.find((item) => item.date === date);
    return `<button class="week-day ${date === state.today ? "today" : ""}" data-day="${date}" aria-label="View ${formatDate(date, { day: "numeric", month: "long" })}${record ? `, ${flowLabel(record.flow)}` : ""}"><span class="weekday">${formatDate(date, { weekday: "short" }).slice(0, 1)}</span><span>${parseDate(date).getDate()}</span><span class="day-dot" aria-hidden="true">${record ? flowSymbol(record.flow) : ""}</span></button>`;
  }).join("");
  return `${header("A moment for you.")}<div class="today-layout"><div><section class="cycle-card" aria-label="Fictional cycle illustration, day 12"><p class="card-kicker">YOUR CYCLE, AT A GLANCE</p><div class="cycle-orbit"><svg viewBox="0 0 205 194" aria-hidden="true"><circle class="orbit-base" cx="102.5" cy="97" r="82"/><circle class="orbit-progress" cx="102.5" cy="97" r="82"/><circle class="orbit-period" cx="102.5" cy="97" r="82"/><circle class="orbit-marker" cx="158" cy="157" r="6"/></svg><div class="orbit-center"><span class="cycle-label">Cycle day</span><span class="cycle-day">12</span><span class="cycle-label">in this sample cycle</span></div></div><p class="phase-caption"><span aria-hidden="true">${state.phaseOverlay ? "🌱" : "◌"}</span> ${state.phaseOverlay ? "Follicular phase" : "Your own rhythm"}</p><p class="demo-hint">${state.phaseOverlay ? "Illustrative estimate · not a prediction" : "Phase illustrations are hidden"}</p><div class="cycle-card-footer"><span>Last sample period</span><strong>${formatDate(seed.cycle_start)} – ${formatDate(addDays(seed.cycle_start, 4))}</strong></div></section></div><div class="today-secondary"><div class="section-heading"><h3>This week</h3><button data-go="calendar">Open calendar ↗</button></div><div class="week-strip">${week}</div><button class="log-card" data-action="log"><span class="log-symbol" aria-hidden="true">${todayRecord ? flowSymbol(todayRecord.flow) : "+"}</span><span><strong>${todayRecord ? "Today, noted." : "How are you today?"}</strong><small>${todayRecord ? `${flowLabel(todayRecord.flow)} · tap to edit` : "A quick check-in, just for you."}</small></span><span class="arrow" aria-hidden="true">↗</span></button><p class="sync-inline">${icon("shield")}<span>${syncStatus()}</span></p><div class="laptop-overview"><strong>A home for your history.</strong><br>This preview shows the laptop’s sample copy. Sync from Your data to bring over changes from the phone.</div></div></div>`;
}

function phaseFor(date) {
  const offset = dayDifference(seed.cycle_start, date);
  if (offset >= 5 && offset <= 11) return { emoji: "🌱", label: "Follicular" };
  if (offset >= 12 && offset <= 14) return { emoji: "🌼", label: "Ovulation" };
  if (offset >= 15 && offset <= 27) return { emoji: "🍃", label: "Luteal" };
  return null;
}

function renderCalendar() {
  const first = parseDate(`${state.month}-01`);
  const leading = (first.getDay() + 6) % 7;
  const days = new Date(first.getFullYear(), first.getMonth() + 1, 0).getDate();
  const records = activeRecords();
  let cells = ["M", "T", "W", "T", "F", "S", "S"]
    .map(
      (day) =>
        `<span class="calendar-weekday" aria-hidden="true">${day}</span>`,
    )
    .join("");
  cells += '<span aria-hidden="true"></span>'.repeat(leading);
  for (let day = 1; day <= days; day++) {
    const date = `${state.month}-${String(day).padStart(2, "0")}`;
    const record = records.find((item) => item.date === date);
    const phase = state.phaseOverlay ? phaseFor(date) : null;
    const marker = record ? flowSymbol(record.flow) : phase?.emoji || "";
    const description = record
      ? flowLabel(record.flow)
      : phase
        ? `${phase.label} illustrative estimate`
        : "No entry";
    cells += `<button type="button" class="calendar-day ${record ? "recorded" : phase ? "estimated" : ""} ${date === state.today ? "today" : ""} ${date === state.selectedDate ? "selected" : ""}" data-select-date="${date}" aria-pressed="${date === state.selectedDate}" aria-label="${formatDate(date, { day: "numeric", month: "long", year: "numeric" })}, ${description}"><span>${day}</span><span class="day-icon" aria-hidden="true">${marker}</span></button>`;
  }
  const selected = records.find((record) => record.date === state.selectedDate);
  return `${header("Your calendar.", "A LITTLE MORE CONTEXT")}<div class="calendar-layout"><div><div class="month-controls"><h3>${formatDate(`${state.month}-01`, { month: "long", year: "numeric" })}</h3><div><button class="icon-button" data-month="-1" aria-label="Previous month">${icon("left")}</button><button class="icon-button" data-month="1" aria-label="Next month">${icon("right")}</button></div></div><div class="calendar-grid">${cells}</div><div class="calendar-legend"><span>🩸 Logged bleeding</span><span>· Spotting / ○ No bleeding</span>${state.phaseOverlay ? '<span><i class="dashed-swatch" aria-hidden="true"></i> Dashed = illustrative estimate</span><span>🌱 Follicular · 🌼 Ovulation · 🍃 Luteal</span>' : ""}</div></div><div><section class="selected-day-card"><h3>${formatDate(state.selectedDate, { weekday: "long", day: "numeric", month: "long" })}</h3><p>${selected ? `${flowLabel(selected.flow)}${selected.symptoms.length ? ` · ${selected.symptoms.join(", ")}` : ""}` : "Nothing logged. An empty day doesn’t mean no bleeding."}</p>${selected?.note ? `<p>${escapeHTML(selected.note)}</p>` : ""}<button class="secondary-button" data-action="log-selected" ${state.selectedDate > state.today ? "disabled" : ""}>${selected ? "Edit sample entry" : "Log this day"}</button>${state.selectedDate > state.today ? '<p class="history-note">Future days are for illustration only.</p>' : ""}</section><div class="toggle-setting"><label class="switch-row"><span>Show phase illustrations<small>Sample dates, not medical predictions.</small></span><input type="checkbox" role="switch" data-setting="phaseOverlay" ${state.phaseOverlay ? "checked" : ""}></label></div><p class="info-note">The flower is an estimate, never confirmed ovulation. Calendar dates should not be used for contraception.</p></div></div>`;
}

function renderHistory() {
  const records = [...activeRecords()].sort((a, b) =>
    b.date.localeCompare(a.date),
  );
  let month = "";
  const rows = records
    .map((record) => {
      let title = "";
      if (record.date.slice(0, 7) !== month) {
        month = record.date.slice(0, 7);
        title = `<h3 class="history-month">${formatDate(record.date, { month: "long", year: "numeric" })}</h3>`;
      }
      return `${title}<button class="history-row" data-edit-date="${record.date}"><span class="history-icon" aria-hidden="true">${flowSymbol(record.flow)}</span><span><strong>${formatDate(record.date, { day: "numeric", month: "short" })} · ${flowLabel(record.flow)}</strong><small>${escapeHTML(record.symptoms.join(", ") || (record.note ? "A note to yourself" : "Sample entry"))}</small></span><span class="arrow" aria-hidden="true">↗</span></button>`;
    })
    .join("");
  const bleedingDays = records.filter(
    (record) => !["none", "spotting"].includes(record.flow),
  ).length;
  return `${header("A history that stays.", "YOUR NOTES, OVER TIME")}<p class="page-description">Small details, kept together. Tap any entry to revisit it.</p><div class="history-summary"><div><strong>${records.length}</strong><small>sample entries</small></div><div><strong>${bleedingDays}</strong><small>bleeding days logged</small></div></div>${rows || '<p class="empty-state">A fresh page.<br>Log a sample day to begin.</p>'}`;
}

function renderData() {
  const count = pending();
  const backup = state.snapshots.at(-1);
  const actions = [
    [
      "export-json",
      "download",
      "Export sample JSON",
      "Complete demo records · readable, unencrypted",
    ],
    [
      "export-csv",
      "download",
      "Export sample CSV",
      "For a spreadsheet · not a restore file",
    ],
    [
      "import",
      "upload",
      "Restore a demo export",
      "Preview a prototype JSON file before replacing",
    ],
    [
      "recover",
      "phone",
      "Try a phone replacement",
      "Recover from the simulated laptop copy",
    ],
  ]
    .map(
      ([action, symbol, title, subtitle]) =>
        `<button class="data-action" data-action="${action}">${icon(symbol)}<span><strong>${title}</strong><small>${subtitle}</small></span><span class="arrow" aria-hidden="true">↗</span></button>`,
    )
    .join("");
  return `${header("Yours to keep.", "YOUR DATA, YOUR CHOICE")}<p class="page-description">Explore how saving, syncing, and backing up should feel.</p><div class="data-layout"><div><section class="data-path"><div class="path-row"><span class="path-icon">${icon("phone")}</span><span><strong>Phone · ${state.phone.length} sample entries</strong><small>${count ? `${count} change${count === 1 ? "" : "s"} waiting to sync` : "Matches the laptop’s sample history"}</small></span></div><div class="path-connector"></div><div class="path-row"><span class="path-icon">${icon("laptop")}</span><span><strong>Laptop · ${state.online ? "available" : "asleep"}</strong><small>${state.laptop.length} entries in the simulated copy</small></span></div><div class="path-connector"></div><div class="path-row"><span class="path-icon">${icon("shield")}</span><span><strong>${backup ? "Demo snapshot created" : "No demo snapshot yet"}</strong><small>${backup ? `${backup.records.length} entries · ${state.snapshots.length} snapshot${state.snapshots.length === 1 ? "" : "s"} in this tab` : "Created after syncing changes"}</small></span></div><button class="primary-button full-width" data-action="sync">${icon("sync")} Simulate sync now</button></section>${state.watchQueue.length ? `<p class="info-note">${state.watchQueue.length} watch entry waiting. Deliver it from the Watch preview first.</p>` : ""}${backup ? '<button class="text-button" data-action="restore-snapshot">Restore latest demo snapshot ↗</button>' : ""}</div><div><div class="data-action-list">${actions}</div></div></div><p class="info-note">${icon("flask")} This is a simulation. No encryption, real device sync, or disk backups are running. Laptop sync is a historical sketch; the Android app uses backup files. Demo exports are readable files.</p><label class="switch-row toggle-setting"><span>Reduce motion<small>Your system preference is also respected.</small></span><input type="checkbox" role="switch" data-setting="reduceMotion" ${state.reduceMotion ? "checked" : ""}></label>`;
}

function renderWatch() {
  const count = state.watchQueue.length;
  const delivered = state.phone.find(
    (record) => record.date === state.today && record.source === "watch",
  );
  if (watchScreen === "saved") {
    $("#watch-content").innerHTML =
      `<span class="watch-time">9:41</span><p class="watch-heading">${count || delivered ? "A little note,<br>kept." : "All caught up."}</p><p class="watch-subtitle">${count ? "Saved in the watch preview." : delivered ? "Delivered to the phone preview." : "No watch entries waiting."}</p><button class="primary-button" data-action="watch-deliver" ${count ? "" : "disabled"}>Send to phone</button><button class="text-button" data-action="watch-undo" ${count ? "" : "hidden"}>Undo watch entry</button><button class="text-button" data-action="watch-home">Back to today</button><p class="watch-status">${count ? "Not on the phone or laptop yet." : syncStatus()}</p>`;
  } else {
    $("#watch-content").innerHTML =
      `<span class="watch-time">9:41</span><span class="watch-brand">cyclekeep</span><span class="watch-day">Day 12</span><p class="watch-subtitle">${state.phaseOverlay ? "🌱 Sample follicular phase" : "Your own rhythm"}</p><button class="primary-button" data-action="watch-log">Log light flow</button><button class="text-button" data-action="watch-show-queue">${count ? `${count} sample entry waiting ↗` : "View delivery status ↗"}</button><p class="watch-status">${count ? "Saved in this tab’s watch queue." : delivered ? syncStatus() : "Fictional cycle · browser preview"}</p>`;
  }
}

function render({ scroll = false } = {}) {
  const focused = document.activeElement;
  const focusAttribute = $("#app-content").contains(focused)
    ? [
        "data-select-date",
        "data-month",
        "data-action",
        "data-setting",
        "data-day",
        "data-edit-date",
        "data-go",
      ].find((attr) => focused.hasAttribute(attr))
    : null;
  const focusValue = focusAttribute
    ? focused.getAttribute(focusAttribute)
    : null;
  $("#device-stage").dataset.device = state.device;
  $("#app-frame").hidden = state.device === "watch";
  $("#watch-preview").hidden = state.device !== "watch";
  $("#app-frame").setAttribute(
    "aria-label",
    `${state.device === "laptop" ? "Laptop" : "Phone"} simulation`,
  );
  $("#preview-label").textContent = {
    phone: "01 / PHONE PREVIEW",
    laptop: "02 / LAPTOP PREVIEW",
    watch: "03 / GALAXY WATCH 4 PREVIEW",
  }[state.device];
  $$("[data-device].device-button").forEach((button) => {
    button.classList.toggle("selected", button.dataset.device === state.device);
    button.setAttribute(
      "aria-pressed",
      String(button.dataset.device === state.device),
    );
  });
  $("#stage-footnote span:last-child").textContent =
    state.device === "watch"
      ? "A round-screen sketch. No watch connection required."
      : state.device === "laptop"
        ? "The laptop’s copy, simulated in the same browser tab."
        : "Familiar, gentle motion. Inspired by Sumi.";
  $("#app-content").innerHTML = {
    today: renderToday,
    calendar: renderCalendar,
    history: renderHistory,
    data: renderData,
  }[state.tab]();
  $$("[data-tab]").forEach((button) => {
    if (button.dataset.tab === state.tab)
      button.setAttribute("aria-current", "page");
    else button.removeAttribute("aria-current");
  });
  if (scroll) $("#app-content").scrollTop = 0;
  renderWatch();
  if (focusAttribute)
    $(
      `[${focusAttribute}="${CSS.escape(focusValue)}"]`,
      $("#app-content"),
    )?.focus({ preventScroll: true });
  requestAnimationFrame(positionBubble);
}

// Sumi reference: LibraryScreen's low-stiffness, medium-bouncy moving bubble.
// Integrate a damped spring instead of approximating it with a long ease tween.
function positionBubble() {
  if (!state || state.device === "watch") return;
  const selected = $(`[data-tab="${state.tab}"]`);
  const nav = $("#bottom-nav").getBoundingClientRect();
  const button = selected.getBoundingClientRect();
  const width = $("#nav-bubble").offsetWidth;
  bubbleTarget = button.left - nav.left + button.width / 2 - width / 2;
  if (bubblePosition === null || motionReduced()) {
    cancelAnimationFrame(bubbleFrame);
    bubbleFrame = 0;
    bubbleVelocity = 0;
    bubblePosition = bubbleTarget;
    $("#nav-bubble").style.transform = `translateX(${bubblePosition}px)`;
  } else if (!bubbleFrame) {
    previousFrame = 0;
    bubbleFrame = requestAnimationFrame(stepBubble);
  }
}

function stepBubble(time) {
  const dt = previousFrame
    ? Math.min((time - previousFrame) / 1000, 0.025)
    : 1 / 60;
  previousFrame = time;
  bubbleVelocity +=
    (180 * (bubbleTarget - bubblePosition) - 16 * bubbleVelocity) * dt;
  bubblePosition += bubbleVelocity * dt;
  $("#nav-bubble").style.transform = `translateX(${bubblePosition}px)`;
  if (
    Math.abs(bubblePosition - bubbleTarget) < 0.06 &&
    Math.abs(bubbleVelocity) < 0.08
  ) {
    bubblePosition = bubbleTarget;
    $("#nav-bubble").style.transform = `translateX(${bubbleTarget}px)`;
    bubbleFrame = 0;
  } else bubbleFrame = requestAnimationFrame(stepBubble);
}

function navigate(tab) {
  if (state.tab === tab) return;
  state.tab = tab;
  render({ scroll: true });
  if (!motionReduced()) {
    $(`[data-tab="${tab}"] svg`).animate(
      [
        { transform: "scale(1)" },
        { transform: "scale(1.17)", offset: 0.45 },
        { transform: "scale(1.12)" },
      ],
      { duration: 330, easing: "ease-out" },
    );
  }
}

function openEntry(date = state.today) {
  entrySource = state.device === "laptop" ? "laptop" : "phone";
  editingDate = date;
  $("#entry-form").reset();
  $("#entry-date").max = state.today;
  $("#entry-date").value = date;
  fillEntry(date);
  $("#entry-dialog").showModal();
}

function fillEntry(date) {
  const record = state[entrySource].find((item) => item.date === date);
  editingDate = date;
  $("#entry-title").textContent = record ? "Revisit your day" : "Log your day";
  $$("[name=flow]").forEach((input) => {
    input.checked = input.value === (record?.flow || "none");
  });
  $$("[name=symptom]").forEach((input) => {
    input.checked = record?.symptoms.includes(input.value) || false;
  });
  $("#entry-note").value = record?.note || "";
  $("#entry-error").textContent = "";
  $("#delete-entry").hidden = !record;
}

// The simulation deliberately uses an explicit conflict choice, not silent overwrite.
let commonRecords;
function simulateSync() {
  if (!state.online) {
    toast(
      "The simulated laptop is asleep. Changes are still in this tab, waiting for sync.",
    );
    return;
  }
  const base = new Map(commonRecords.map((record) => [record.date, record]));
  const phone = new Map(state.phone.map((record) => [record.date, record]));
  const laptop = new Map(state.laptop.map((record) => [record.date, record]));
  const merged = [];
  const conflicts = [];
  const same = (a, b) => JSON.stringify(a) === JSON.stringify(b);
  for (const date of new Set([
    ...base.keys(),
    ...phone.keys(),
    ...laptop.keys(),
  ])) {
    const p = phone.get(date),
      l = laptop.get(date),
      b = base.get(date);
    if (!same(p, b) && !same(l, b) && !same(p, l)) conflicts.push(date);
    else {
      const record = !same(p, b) ? p : l;
      if (record) merged.push(clone(record));
    }
  }
  const finish = (choice) => {
    for (const date of conflicts) {
      const record = (choice === "phone" ? phone : laptop).get(date);
      if (record) merged.push(clone(record));
    }
    const changed = differenceCount(commonRecords, merged) > 0;
    const sorted = merged.sort((a, b) => a.date.localeCompare(b.date));
    state.phone = clone(sorted);
    state.laptop = clone(sorted);
    commonRecords = clone(sorted);
    state.lastSync = new Date().toISOString();
    if (changed)
      state.snapshots.push({
        created_at: state.lastSync,
        records: clone(sorted),
      });
    render();
    toast(
      changed
        ? "Demo synced. A sample snapshot was made in this tab, not on disk."
        : "Sample copies already match. No new snapshot needed.",
    );
  };
  if (conflicts.length) {
    confirmAction(
      "Choose a version for this sync",
      `${conflicts.length} date(s) changed on both previews: ${conflicts.map((date) => formatDate(date)).join(", ")}.\nUse the phone versions for those dates? Cancel keeps both copies unchanged.`,
      "Use phone versions",
      () => finish("phone"),
    );
    // Offer both explicit choices; neither copy is lost merely by opening the dialog.
    const button = document.createElement("button");
    button.type = "button";
    button.className = "secondary-button conflict-choice";
    button.textContent = "Use laptop versions";
    button.addEventListener("click", () => {
      $("#confirm-dialog").close();
      finish("laptop");
    });
    $("#confirm-dialog .dialog-actions").prepend(button);
  } else finish("phone");
}

function download(body, filename, type) {
  const url = URL.createObjectURL(new Blob([body], { type }));
  const anchor = document.createElement("a");
  anchor.href = url;
  anchor.download = filename;
  anchor.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function exportRecords(format) {
  const records = clone(activeRecords());
  if (format === "json") {
    download(
      JSON.stringify(
        {
          app: "cyclekeep-prototype",
          demo: true,
          schema_version: 1,
          exported_at: new Date().toISOString(),
          records,
        },
        null,
        2,
      ),
      `cyclekeep-demo-${state.today}.json`,
      "application/json",
    );
  } else
    download(
      toCSV(records),
      `cyclekeep-demo-${state.today}.csv`,
      "text/csv;charset=utf-8",
    );
  toast(
    `Exported ${records.length} sample entries from the ${state.device} preview. This file is readable, not encrypted.${state.watchQueue.length ? " Watch queue not included." : ""}`,
  );
}

function restoreRecords(records, title, description) {
  const target = state.device === "laptop" ? "laptop" : "phone";
  confirmAction(
    title,
    `${description}\n${records.length} sample entries will replace the ${target} preview. Other device copies stay unchanged until you sync.`,
    "Restore sample entries",
    () => {
      state[target] = clone(records);
      render();
      toast(
        `Restored ${records.length} entries to the ${target} preview. Sync to update the other copy.`,
      );
    },
  );
}

function deliverWatch() {
  if (!state.watchQueue.length) return;
  const deliver = () => {
    state.watchQueue.forEach((record) => {
      state.phone = upsert(state.phone, record);
    });
    state.watchQueue = [];
    render();
    toast(
      "Watch entry delivered to the phone preview. Laptop sync is a separate step.",
    );
  };
  if (
    state.watchQueue.some((entry) =>
      state.phone.some((record) => record.date === entry.date),
    )
  ) {
    confirmAction(
      "Review the watch entry",
      "The phone already has an entry for today. Use the watch’s light-flow entry instead? Cancel keeps the phone entry and the queued watch entry.",
      "Use watch entry",
      deliver,
    );
  } else deliver();
}

const actions = {
  log: () => openEntry(),
  "log-selected": () => openEntry(state.selectedDate),
  sync: simulateSync,
  "export-json": () => exportRecords("json"),
  "export-csv": () => exportRecords("csv"),
  import: () => $("#import-file").click(),
  recover: () => {
    if (!state.online) {
      toast("Wake the simulated laptop first to try recovering its copy.");
      return;
    }
    confirmAction(
      "A new phone. The same history.",
      `Recover ${state.laptop.length} sample entries from the laptop? This replaces the phone preview, including unsynced changes. The watch queue stays separate.`,
      "Recover phone preview",
      () => {
        state.phone = clone(state.laptop);
        commonRecords = clone(state.laptop);
        state.device = "phone";
        state.tab = "history";
        render({ scroll: true });
        toast("The phone preview has recovered the laptop’s sample history.");
      },
    );
  },
  "restore-snapshot": () => {
    const snapshot = state.snapshots.at(-1);
    if (snapshot)
      restoreRecords(
        snapshot.records,
        "Restore the demo snapshot?",
        "This snapshot exists only in this browser tab.",
      );
  },
  "watch-log": () => {
    state.watchQueue = upsert(state.watchQueue, {
      date: state.today,
      flow: "light",
      symptoms: [],
      note: "",
      source: "watch",
    });
    watchScreen = "saved";
    renderWatch();
    toast(
      "Light flow queued in the watch preview for today. Send it to the phone when ready.",
    );
  },
  "watch-deliver": deliverWatch,
  "watch-undo": () => {
    state.watchQueue = [];
    watchScreen = "today";
    renderWatch();
    toast("Queued sample watch entry removed.");
  },
  "watch-home": () => {
    watchScreen = "today";
    renderWatch();
  },
  "watch-show-queue": () => {
    watchScreen = "saved";
    renderWatch();
  },
};

document.addEventListener("click", (event) => {
  const button = event.target.closest("button");
  if (!button || button.disabled) return;
  if (button.hasAttribute("data-close")) {
    button.closest("dialog").close();
    return;
  }
  if (!state) return;
  if (button.matches(".device-button")) {
    state.device = button.dataset.device;
    render({ scroll: true });
  } else if (button.dataset.tab) navigate(button.dataset.tab);
  else if (button.dataset.go) navigate(button.dataset.go);
  else if (button.dataset.day) {
    state.selectedDate = button.dataset.day;
    state.month = state.selectedDate.slice(0, 7);
    state.tab = "calendar";
    render({ scroll: true });
  } else if (button.dataset.selectDate) {
    state.selectedDate = button.dataset.selectDate;
    render();
  } else if (button.dataset.editDate) openEntry(button.dataset.editDate);
  else if (button.dataset.month) {
    const date = parseDate(`${state.month}-01`);
    date.setMonth(date.getMonth() + Number(button.dataset.month));
    state.month = isoDate(date).slice(0, 7);
    render();
  } else if (button.dataset.action) actions[button.dataset.action]?.();
});

document.addEventListener("change", (event) => {
  const input = event.target;
  if (!state) return;
  if (input.dataset.setting) {
    state[input.dataset.setting] = input.checked;
    document.body.classList.toggle("reduce-motion", state.reduceMotion);
    const key = input.dataset.setting;
    render();
    $(`[data-setting="${key}"]`)?.focus({ preventScroll: true });
  }
});

$("#laptop-online").addEventListener("change", (event) => {
  if (!state) return;
  state.online = event.target.checked;
  render();
  toast(
    state.online
      ? "Simulated laptop awake. Sync when you’re ready."
      : "Simulated laptop asleep. You can still log sample days.",
  );
});
$("#reset-demo").addEventListener("click", () => {
  if (!state) return;
  confirmAction(
    "Start the sketch again?",
    "All edits, watch entries, and demo snapshots in this tab will be replaced by the original sample data. Downloaded files are unaffected.",
    "Reset demo",
    () => {
      commonRecords = clone(seed.records);
      resetState();
      toast("Back to the original sample data.");
    },
  );
});
$("#confirm-action").addEventListener("click", () => {
  const callback = confirmation;
  $("#confirm-dialog").close();
  callback?.();
});
$("#confirm-dialog").addEventListener("close", () => {
  confirmation = null;
  $$(".conflict-choice").forEach((element) => element.remove());
});
$("#entry-date").addEventListener("change", (event) => {
  if (validDate(event.target.value)) fillEntry(event.target.value);
});
$("#entry-form").addEventListener("submit", (event) => {
  event.preventDefault();
  const form = new FormData(event.target);
  try {
    const record = validateRecord(
      {
        date: form.get("date"),
        flow: form.get("flow"),
        symptoms: form.getAll("symptom"),
        note: form.get("note").trim(),
        source: entrySource,
      },
      state.today,
    );
    state[entrySource] = upsert(state[entrySource], record);
    $("#entry-dialog").close();
    render();
    toast(
      `Saved in the ${entrySource} preview. Sync to update the other copy.`,
    );
  } catch (error) {
    $("#entry-error").textContent = error.message;
  }
});
$("#delete-entry").addEventListener("click", () => {
  $("#entry-dialog").close();
  const date = editingDate;
  const source = entrySource;
  confirmAction(
    "Delete this sample entry?",
    `Remove the entry for ${formatDate(date)} from the ${source} preview? It will be removed from the other copy only after sync.`,
    "Delete entry",
    () => {
      state[source] = state[source].filter((record) => record.date !== date);
      render();
      toast(
        "Sample entry deleted. Existing demo snapshots still retain their earlier copies.",
      );
    },
  );
});
$("#import-file").addEventListener("change", async (event) => {
  const file = event.target.files[0];
  event.target.value = "";
  if (!file) return;
  try {
    if (file.size > 1024 * 1024)
      throw new Error("Choose a demo JSON file smaller than 1 MB.");
    let parsed;
    try {
      parsed = JSON.parse(await file.text());
    } catch {
      throw new Error(
        "This file is not valid JSON. No sample data was changed.",
      );
    }
    const records = validateBackup(parsed, state.today);
    const coverage = records.length
      ? `${formatDate(records[0].date)} to ${formatDate(records.at(-1).date)}.`
      : "This export is empty.";
    restoreRecords(records, "Preview your demo restore", coverage);
  } catch (error) {
    toast(error.message);
  }
});
window.addEventListener("resize", positionBubble);
reducedMedia.addEventListener("change", positionBubble);

async function start() {
  try {
    const response = await fetch("/api/demo", { cache: "no-store" });
    if (!response.ok) throw new Error("Demo unavailable");
    seed = await response.json();
    commonRecords = clone(seed.records);
    resetState();
  } catch {
    $("#app-content").innerHTML =
      '<p class="empty-state">The preview couldn’t load.<br>Check that the Python server is running, then refresh.</p>';
  }
}
start();
