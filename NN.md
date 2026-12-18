# A local next-period forecast for Cyclekeep

**Implementation status · 18 December 2026.** Today uses the median for personal history. The two-weight model is available only under **Settings → Developer mode → Your pattern → Learn from test cycles**. The [experiment results](#experiment-results) support keeping it there. All model parameters and scores are derived from logged starts. Only the sandbox opt-in is saved.

**Original proposal.** Keep the existing median estimate available from five logged period starts. Test a tiny neural network that can move that estimate a few days earlier or later when a person's recent cycle lengths have predicted their next start. All fitting, evaluation and inference run on their Android device. The first implementation milestone is a forecasting experiment in the developer sandbox.

## What the phone can learn

Predict the number of calendar days from the latest explicitly logged period start to the next one. Add that number to the latest start date to get a planning estimate. For example, four completed intervals of 28, 30, 28 and 32 days give Cyclekeep a median of 29 days. If the latest start was 1 June, the existing estimate is **around 30 June**. A start subsequently logged for 2 July supplies one new outcome of 31 days and a two-day error for the median. Opening the app every day between those dates supplies zero additional outcomes.

Use only the sorted, distinct `DayEntry.date` values with `periodStart == true` in the active store, up through the forecast's local reference date. The target is the next **recorded** start, our closest available measurement of the event. A 58-day gap might reflect an unlogged start or the interval the person actually experienced. Keep the observed gap intact. A correction by the person can resolve it. Research on self-tracking identifies missed logging as a source of prediction error, and results from models trained on population data do not establish accuracy for a model trained on one phone. [Study of adherence and next-start prediction](https://pubmed.ncbi.nlm.nih.gov/34534312/)

Notes, symptoms, flow levels, phase labels, pill schedules, the preferred cycle length and earlier forecasts are outside the training inputs. An ongoing cycle has no target until a start is logged. The product scope is next-period planning. Ovulation, fertility, contraception and diagnoses are outside this forecast.

## Model and cold start

After each completed interval, ask whether recent deviations from the person's median have tended to persist or reverse. This gives the network a small, testable job. The following constants are initial engineering choices to validate in the sandbox.

| Component | Proposed definition |
| --- | --- |
| Baseline | Reuse the integer median from `CyclePattern.typicalLength` on the available prefix. It takes the latest four to six intervals and rounds down between two central values. |
| Inputs | Two values in weeks. Let `m` be the baseline in days. Use `x1 = (latest interval − m) / 7` and `x2 = (mean of latest two intervals − m) / 7`. The first captures the last deviation. The second distinguishes a single unusual interval from two recent ones in the same direction. |
| Network | Two fixed hidden activations, `h1 = tanh(x1)` and `h2 = tanh(x2)`, feed one output, `adjustment = 4 × tanh(w1 × h1 + w2 × h2)` days. Only two scalar weights learn. Both start at zero, so the initial output exactly reproduces the median. |
| Prediction | Use `max(1, round(m + adjustment))` calendar days for display and scoring. Train on the continuous output before rounding. The four-day bound limits the effect of a poorly fitted correction. It describes the model's allowed adjustment, not the possible timing of a period. |
| Runtime | Plain Kotlin with `Double` arithmetic on the CPU. The two weights occupy 16 bytes before runtime overhead. The app ships the formula and constants. It needs no downloaded weights, ML runtime, GPU or training service. |

| Completed intervals | What the app can do |
| --- | --- |
| 0–3 | Show the existing insufficient-history state. Five logged starts give four complete intervals. |
| 4–7 | Show the median. Each interval after the fourth creates a training example using only what was known before it. |
| 8–13 | With eight intervals there are four training examples. Fit the candidate locally when enabled and start scoring its next forecasts in the background of normal app use. The median supplies the visible estimate. |
| 14 or more | Six candidate forecasts can now have known outcomes. The candidate can affect the displayed date only after passing the comparison below. A person importing enough history can reach this stage immediately through chronological replay. |

## Continual learning on Android

1. **Build one example per completed target.** At a historical start, compute the median and both inputs using just the preceding intervals. The following start supplies the target in days. A target enters training only after that start. Filter by the reference date before creating any interval, including when the sandbox contains future-dated entries.
2. **Refit from zero on the latest 24 eligible examples.** In chronological order, give each example weight `2^(−age / 6)`, with age counted in completed cycles and the newest at zero. Minimize the weighted mean Huber loss in days (transition at two days), plus `0.1 × (w1² + w2²)`. Start with 32 full-batch gradient steps at learning rate 0.02. Huber loss limits the influence of a single large target error. Recency weighting allows older patterns to fade. Validate these settings before freezing the algorithm version.
3. **Replay whenever the underlying starts change.** Adding a start closes one interval. Moving or deleting a past start can change two adjacent intervals and every later comparison that used them. Rebuild from the current records after a committed edit, delete, import, restore, undo or update recovery. This also makes repeated saves and reopening the app idempotent. Edits to a note or care plan leave the input dates identical and can skip the work.
4. **Derive model state in memory.** The encrypted observations already survive restarts. Rebuild the weights and scores after a successful history load, including on a replacement phone after the user restores their backup. Same records, algorithm version, reference date and setting should give the same result. Device-local opt-in preferences can follow the app's existing settings pattern. Portable backups and CSV need no model fields.
5. **Keep the calculation off the UI thread.** Have `TrackerViewModel` pass immutable start dates to a pure Kotlin forecaster on `Dispatchers.Default`. Cancel superseded work. Publish a result only if its store, revision, reference date and enabled setting still match. Clear the prior result immediately on a store switch, history load error or disable action. An invalid numerical result falls back to the median when readable history supports one. Forecast failures must never block a record save.

All learning happens while the app is in use. Recheck the local reference date on resume or day rollover so elapsed forecasts and newly eligible sandbox starts are handled. Training needs no alarm, overnight job, network request, account, telemetry or persistent cache. Keep dates, weights, scores and forecasts out of logs and crash reports. Applying a model update from a future app release means recomputing from that store's records with the new version.

## How a model earns a place on Today

Replay history one start at a time. For each eligible origin, fit only on examples whose outcomes were already known, make one forecast, then reveal the next start and score it. Perform this for the network and median at exactly the same origins. Backdated corrections make this a retrospective comparison using corrected dates. Describe it as such. [Rolling-origin evaluation](https://otexts.com/fpptr/tscv.html)

**Proposed personal selection rule.** Over the most recent six scored origins, require the network's mean absolute error to be at least **one day lower** than the median's and its worst absolute error to be no greater. Count ties in favor of the median. Repeat the comparison whenever another outcome arrives. These are conservative product thresholds for an experiment. Six comparisons can justify trying an adjustment on that device, but cannot establish general accuracy. For bounded replay, the last 37 intervals suffice for six scored origins, each with up to 24 training examples and six earlier intervals for feature construction, plus the current fit. Use all available history when shorter. To replay six past selection decisions for the error display, include six additional intervals (43 total). Keep the full interval count for eligibility.

**Evaluate the selection rule too.** At each historical origin, use only earlier scores to decide which forecast would have been shown. Score that selected forecast on the newly revealed target. Report its mean absolute error in days, median and worst absolute error, frequency of NN selection, and the fraction of origins with a forecast. In development, also compare a last-interval forecast and a regularized linear correction using the same two inputs. If the simpler method matches the network on held-out histories, prefer it. Keep tuning histories separate from final evaluation histories and fix the thresholds before the final run.

## What the person sees

- Keep the existing Today estimate as the entry point. Use wording such as **“Next period estimated around 30 June”** and show the basis, for example **“Based on the median of your last 4 cycles.”** When the network qualifies, explain its actual effect, such as **“Your recent pattern moved the estimate 2 days later.”**
- Show uncertainty in terms a person can check. Once six past displayed-method decisions can be replayed and scored, show the median absolute miss for those decisions, for example **“Recent estimates differed from logged starts by about 3 days.”** Before then, show the number of completed cycles. Keep the word *estimated* even when all recorded intervals are identical. Defer probability percentages and date ranges until their coverage and width have been evaluated independently.
- If the estimated date passes, keep the original date visible with **“The estimated date has passed. Log the start when it happens.”** Silence cannot distinguish a longer cycle from an unlogged start. A new forecast begins at the next recorded start.
- Put the optional learning control in **Settings → Your pattern**. Turning it off immediately returns to the median and clears learned state from memory. Keep forecasts separate from observed bleeding, calendar markers, phase transitions, exports and the existing early-start confirmation. Users can always correct their source dates.

## Implementation and acceptance

| Stage | Work and review gate |
| --- | --- |
| 1. Baseline and fixtures | Preserve `CyclePattern.nextStart` and its existing regression tests. Add a pure forecast function accepting sorted starts and an explicit reference date. Test four versus five starts, integer median behavior, out-of-order input, month/year boundaries, leap days and future sandbox starts. |
| 2. Offline experiment | Implement the two-weight fit and rolling replay with synthetic histories covering constant lengths, gradual shifts, alternating lengths, random variation, a missed log, a very long interval and a corrected start. Verify zero initial adjustment, the four-day cap, finite gradients against numerical differences, and identical results after replay. Appending a future target must never change an earlier forecast. |
| 3. Sandbox integration | Connect the forecaster to the state used by Today. Test airplane mode, rapid edits, store switching during fitting, failed writes, restore/undo, process restart and opting out. Verify the chosen forecast after deletion equals a fresh fit on just the surviving records. Ensure personal and sandbox results cannot cross. |
| 4. Resource and accuracy review | Benchmark the full path on a supported Android phone using synthetic records at the 10,000-entry limit. Record median and 95th-percentile elapsed time, temporary allocations and APK size difference. Proposed target is under 100 ms at the 95th percentile off the main thread, with zero forecasting network calls. Compare selected-method errors by history length, variability and missing-log scenario, including the worst misses. |
| 5. Personal preview | Keep the median as the default. Synthetic results establish behavior. Before recommending the NN for personal use, try the frozen rule prospectively through an opt-in personal preview. Participants can compare the displayed date with their next recorded start on their own phone. Any future automated prospective scorecard would need to preserve the actual forecasts seen before edits and get a separate storage review. A consistently better selected forecast and acceptable worst misses support wider use. Otherwise retain the median and keep the experiment in the sandbox. |

**Original review decision.** Approve stages 1–2 first. They test whether the order of one person's recent intervals improves on the median by a useful number of days. Android integration can follow once those results are available.

## Experiment results

The fixed selection rule helped on long alternating histories. At 60 intervals the mean absolute error fell from 5.07 to 2.84 days. On highly variable histories it rose from 4.66 to 4.67 days. A simulated missed log could still produce a 32-day miss, and the worst miss on a 365-day gap was 339 days. The regularized linear model outperformed the raw network on alternating histories but was less robust to large gaps. Keep the median for personal use. Prefer the linear model for further work on alternation. There is no prospective evidence here for a personal preview.

### Synthetic replay

`ForecastEvaluationTest` uses 12 fixed histories per scenario and length, separate from the development fixtures in `PatternFitTest`. The thresholds above were fixed before evaluation. Each history has a base of 27–31 days. Low variation is uniform ±2 days, high variation is ±8. Drift adds one day every six intervals to low variation. Alternation adds alternating ±5 days to low variation. Missed and long histories replace one interval three quarters of the way through a low-variation history by adding one base length or setting it to 365 days, respectively. These are synthetic stress tests.

The table gives absolute errors in days as mean / median / worst. Coverage counts forecasts over all completed intervals, including the first four without estimates. NN uses counts selections among covered origins. Selected and baseline cover all forecastable origins. The last column compares mean errors at identical origins from eight preceding intervals onwards. Ridge uses the same two raw inputs, window, recency weights and four-day cap with a 0.1 squared-weight penalty on mean squared error. The JVM test output includes all three error statistics for each matched method.

| Scenario | Intervals | Coverage | NN uses | Selected | Baseline | Matched means (NN / median / last / ridge / selected) |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| steady | 12 | 96/144 | 0 | 0.00/0.0/0 | 0.00/0.0/0 | 0.00 / 0.00 / 0.00 / 0.00 / 0.00 |
| drift | 12 | 96/144 | 0 | 1.57/2.0/4 | 1.57/2.0/4 | 1.50 / 1.56 / 1.38 / 1.52 / 1.56 |
| alternating | 12 | 96/144 | 0 | 5.44/6.0/13 | 5.44/6.0/13 | 2.25 / 5.02 / 9.88 / 1.71 / 5.02 |
| low | 12 | 96/144 | 0 | 1.34/1.0/4 | 1.34/1.0/4 | 1.33 / 1.35 / 1.38 / 1.33 / 1.35 |
| high | 12 | 96/144 | 0 | 4.50/4.0/14 | 4.50/4.0/14 | 4.60 / 4.52 / 4.77 / 4.54 / 4.52 |
| missed | 12 | 96/144 | 0 | 4.85/1.0/32 | 4.85/1.0/32 | 8.58 / 8.38 / 15.21 / 9.33 / 8.38 |
| long | 12 | 96/144 | 0 | 43.15/1.0/338 | 43.15/1.0/338 | 85.17 / 84.96 / 168.38 / 86.25 / 84.96 |
| steady | 24 | 240/288 | 0 | 0.00/0.0/0 | 0.00/0.0/0 | 0.00 / 0.00 / 0.00 / 0.00 / 0.00 |
| drift | 24 | 240/288 | 2 | 1.52/1.0/5 | 1.51/1.0/5 | 1.51 / 1.57 / 1.63 / 1.48 / 1.58 |
| alternating | 24 | 240/288 | 120 | 3.72/3.5/10 | 5.04/5.0/10 | 2.23 / 4.84 / 9.68 / 1.90 / 3.19 |
| low | 24 | 240/288 | 3 | 1.37/1.0/4 | 1.37/1.0/4 | 1.39 / 1.45 / 1.61 / 1.39 / 1.44 |
| high | 24 | 240/288 | 3 | 4.62/5.0/12 | 4.63/5.0/12 | 4.74 / 4.64 / 5.27 / 4.83 / 4.63 |
| missed | 24 | 240/288 | 3 | 2.73/1.0/32 | 2.74/1.0/32 | 3.12 / 3.16 / 4.96 / 3.39 / 3.15 |
| long | 24 | 240/288 | 3 | 18.13/1.0/339 | 18.13/1.0/339 | 22.37 / 22.40 / 43.45 / 22.68 / 22.40 |
| steady | 60 | 672/720 | 0 | 0.00/0.0/0 | 0.00/0.0/0 | 0.00 / 0.00 / 0.00 / 0.00 / 0.00 |
| drift | 60 | 672/720 | 0 | 1.48/1.0/5 | 1.48/1.0/5 | 1.48 / 1.48 / 1.63 / 1.47 / 1.48 |
| alternating | 60 | 672/720 | 552 | 2.84/3.0/11 | 5.07/5.0/11 | 2.30 / 5.02 / 10.04 / 1.88 / 2.61 |
| low | 60 | 672/720 | 0 | 1.36/1.0/4 | 1.36/1.0/4 | 1.36 / 1.36 / 1.60 / 1.37 / 1.36 |
| high | 60 | 672/720 | 11 | 4.67/4.0/14 | 4.66/4.0/14 | 4.68 / 4.62 / 5.71 / 4.72 / 4.63 |
| missed | 60 | 672/720 | 0 | 1.83/1.0/32 | 1.83/1.0/32 | 1.88 / 1.87 / 2.62 / 1.95 / 1.87 |
| long | 60 | 672/720 | 0 | 7.33/1.0/338 | 7.33/1.0/338 | 7.80 / 7.79 / 14.47 / 7.89 / 7.79 |

### Tablet verification

On 18 December 2026 the isolated debug build ran on a Samsung SM-X620 tablet (API 37) over wireless ADB. Its manifest removes internet permission, which the lifecycle test also checks. Airplane mode stayed off to preserve wireless debugging. The forecast code uses no networking. Regular builds retain the separate GitHub update check.

| Measurement | Result |
| --- | ---: |
| Median elapsed time | 8.78 ms |
| 95th percentile | 10.08 ms |
| Approximate allocated bytes per run | 357,007 |
| Standard unsigned release APK before (a35edf7) | 20,912,052 bytes |
| Standard unsigned release APK after | 20,944,820 bytes |
| Increase | 32 KiB |

The benchmark extracts starts from 10,000 synthetic records, all marked as starts, with alternating three- and five-day intervals. It includes dispatch to the CPU worker and returning both the median and selected estimates with recent errors. It excludes encrypted storage I/O and UI rendering. There were 20 warmups after an initial reference run and 100 timed runs. The allocation figure averages the change in ART's process-wide allocation counter, including test overhead. The tablet met the proposed 100 ms target. A phone benchmark remains outstanding.

The isolated tests passed for the Settings switch, Today adjustment, passed-date message, future start becoming eligible, deletion and reinsertion, encrypted backup restore and undo, blocked write, failed load and update recovery, rapid toggles, store isolation, and rebuilding from disk in a second process. Date changes used an explicit reference day. The test did not change the device clock.

### Reproducing the checks

Run from `android/` with a compatible JDK and Android SDK. The JVM comparison prints the summary in the test report. The lab build uses a separate package, **Cyclekeep Lab**. Use a fresh lab installation with empty personal history. The lifecycle check replaces the lab's developer history with synthetic records.

```bash
./gradlew :app:testReleaseUnitTest :app:lintRelease :app:assembleRelease
./gradlew -PforecastLab :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
runner=dev.noobiegg.cyclekeep.forecastlab.test/androidx.test.runner.AndroidJUnitRunner
adb shell am instrument -w -e class dev.noobiegg.cyclekeep.ForecastDeviceTest#sandboxForecastLifecycle "$runner"
adb shell am instrument -w -e verifyRestart true -e class dev.noobiegg.cyclekeep.ForecastDeviceTest#rebuildAfterProcessRestart "$runner"
adb shell am instrument -w -e class dev.noobiegg.cyclekeep.ForecastBenchmarkTest "$runner"
```
