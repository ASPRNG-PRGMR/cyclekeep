package dev.noobiegg.cyclekeep

import android.app.Application
import android.net.Uri
import android.content.Intent
import androidx.core.content.edit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate

internal enum class UpdateStage { REVIEW, DOWNLOADING, NEED_PERMISSION, SAVING_COPY, INSTALLING, VERIFYING, COMPLETE, FAILED, RECOVERY }

private const val defaultDisplayZoom = 100
internal val displayZoomOptions = listOf(80, 90, defaultDisplayZoom, 110, 120)

class TrackerViewModel(application: Application) : AndroidViewModel(application) {
    private var store = LocalStore(application)
    private val prefs = application.getSharedPreferences("appearance", 0)
    var entries by mutableStateOf<List<DayEntry>>(emptyList()); private set
    var busy by mutableStateOf(true); private set
    var loadError by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null); private set
    var care by mutableStateOf(CareData()); private set
    var preview by mutableStateOf<HistorySnapshot?>(null); private set
    var hasPrevious by mutableStateOf(false); private set
    internal var tourPending by mutableStateOf(
        !prefs.getBoolean("tourSeen", false) && application.packageManager
            .getPackageInfo(application.packageName, 0).let { it.firstInstallTime == it.lastUpdateTime }
    )
        private set

    internal fun finishTour() {
        prefs.edit { putBoolean("tourSeen", true) }
        tourPending = false
    }

    var theme by mutableStateOf(prefs.getString("theme", "System") ?: "System"); private set
    var displayZoom by mutableIntStateOf(
        prefs.getInt("displayZoom", defaultDisplayZoom).takeIf { it in displayZoomOptions } ?: defaultDisplayZoom
    )
        private set
    var reduceMotion by mutableStateOf(prefs.getBoolean("reduceMotion", false)); private set
    var allowScreenshots by mutableStateOf(prefs.getBoolean("screenshots", false)); private set
    var exportLabel by mutableStateOf(prefs.getString("lastExport", null)); private set
    private var output: ByteArray? = null
    private var pendingExportKind: String? = null
    private var pendingUpdateSnapshot: HistorySnapshot? = null
    var outputKind by mutableStateOf<String?>(null); private set
    var availableUpdate by mutableStateOf<ReleaseUpdate?>(null); private set
    var updateChecking by mutableStateOf(false); private set
    internal var updateStage by mutableStateOf<UpdateStage?>(null); private set
    var updateDetail by mutableStateOf<String?>(null); private set
    var portableUpdateBackupSaved by mutableStateOf(false); private set
    var installRequest by mutableStateOf<File?>(null); private set
    private var downloadedUpdate: DownloadedUpdate? = null

    var developerMode by mutableStateOf(false); private set
    internal var today by mutableStateOf(LocalDate.now()); private set
    internal var forecast by mutableStateOf<PeriodForecast?>(null); private set
    internal var learnPattern by mutableStateOf(false); private set
    private var baseline: PeriodForecast? = null
    private var forecastJob: Job? = null
    private var forecastRevision = 0L

    private val reminders = CycleReminders(application)
    internal var reminderPlan by mutableStateOf(reminders.read()); private set
    internal var remindersAllowed by mutableStateOf(reminders.allowed()); private set
    internal var example by mutableStateOf<ReminderStage?>(null)
    internal var openCheckIn by mutableStateOf(false)

    internal fun handleNotification(intent: Intent) {
        when (intent.action) {
            CycleReminders.EXAMPLE -> if (developerMode) example = CycleReminders.stage(intent)
            CycleReminders.OPEN -> {
                openCheckIn = true
                runCatching { reminders.clearPosted() }
            }
        }
    }

    internal var dailyWindow by mutableStateOf(UnlockService.enabled(application)); private set

    internal fun chooseDailyWindow(enabled: Boolean) {
        if (developerMode) return
        if (!UnlockService.setEnabled(getApplication(), enabled)) {
            message = "Allow Cyclekeep to appear on top to use the daily window."
        }
        dailyWindow = UnlockService.enabled(getApplication())
    }

    internal fun checkReminderPermission() {
        val app = getApplication<Application>()
        dailyWindow = UnlockService.enabled(app)
        if (dailyWindow && !android.provider.Settings.canDrawOverlays(app)) {
            UnlockService.setEnabled(app, false)
            dailyWindow = false
        }
        val allowed = reminders.allowed()
        if (allowed == remindersAllowed) return
        remindersAllowed = allowed
        if (!developerMode && reminderPlan.enabled) updateAlarms(reset = true)
    }

    internal fun chooseReminders(plan: ReminderPlan) {
        if (developerMode) return
        reminders.save(plan)
        reminderPlan = plan
        updateAlarms(reset = true)
    }

    internal fun requestUnlockTest() {
        if (!developerMode) return
        val snapshot = forecast ?: return
        if (!UnlockService.requestTest(getApplication(), snapshot)) {
            message = "Allow Cyclekeep to appear on top to test the window."
        }
    }

    internal fun sendExample(stage: ReminderStage) {
        if (!developerMode) return
        val posted = runCatching { reminders.preview(stage) }.getOrDefault(false)
        message = if (posted) "Example sent. Check your notification panel."
            else "Allow notifications in Android settings to see the example."
        example = null
    }

    private fun updateAlarms(reset: Boolean = false) {
        if (developerMode) return
        try {
            reminders.sync(forecast?.nextStart, reset)
        } catch (_: Exception) {
            message = "Couldn’t schedule reminders. Check Android notification settings."
        }
    }

    internal fun chooseLearning(enabled: Boolean) {
        if (!developerMode || enabled == learnPattern) return
        learnPattern = enabled
        prefs.edit { putBoolean("sandboxLearning", enabled) }
        refreshForecast(keepBaseline = true)
    }

    internal fun refreshToday(date: LocalDate = LocalDate.now()) {
        if (today == date) return
        today = date
        refreshForecast()
    }

    private fun clearForecast() {
        forecastJob?.cancel()
        forecastRevision++
        baseline = null
        forecast = null
    }

    private fun committedEntries(next: List<DayEntry>, reload: Boolean = false) {
        if (!developerMode && reminderPlan.enabled && !reload &&
            entries.mapNotNull { if (it.periodStart) it.date else null } != next.mapNotNull { if (it.periodStart) it.date else null }) {
            runCatching { reminders.sync(null, reset = true) }
        }
        entries = next
        today = LocalDate.now()
        refreshForecast()
    }

    private fun refreshForecast(keepBaseline: Boolean = false) {
        val previous = baseline.takeIf { keepBaseline }
        clearForecast()
        if (loadError) return
        baseline = previous
        forecast = previous
        if (previous != null && !learnPattern) return
        val revision = forecastRevision
        val source = store
        val records = entries
        val reference = today
        val enabled = learnPattern
        forecastJob = viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.Default) {
                    val starts = records.mapNotNull { if (it.periodStart) it.date else null }
                    PeriodForecaster.calculate(starts, reference, enabled)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // An estimate is optional. Never interrupt a write or log history on failure.
                return@launch
            }
            if (revision == forecastRevision && source === store && reference == today &&
                enabled == learnPattern && !loadError) {
                baseline = result.baseline
                forecast = result.selected
                if (reminderPlan.enabled) updateAlarms()
            }
        }
    }

    var periodDays by mutableStateOf(prefs.getInt("periodDays", 5)); private set
    var cycleDays by mutableStateOf(prefs.getInt("cycleDays", 28)); private set
    private var realPeriodDays = periodDays
    private var realCycleDays = cycleDays
    fun choosePeriodDays(value: Int) {
        periodDays = value.coerceIn(1, 14)
        if (!developerMode) prefs.edit { putInt("periodDays", periodDays) }
    }
    fun chooseCycleDays(value: Int) {
        cycleDays = value.coerceIn(15, 90)
        if (!developerMode) prefs.edit { putInt("cycleDays", cycleDays) }
    }
    fun chooseDeveloperMode(value: Boolean) {
        if (busy || value == developerMode || output != null) return
        if (value) { realPeriodDays = periodDays; realCycleDays = cycleDays }
        else { periodDays = realPeriodDays; cycleDays = realCycleDays }
        clearForecast()
        if (!value) {
            example = null
            UnlockService.cancelTest(getApplication())
            reminders.clearExamples()
            checkReminderPermission()
        }
        developerMode = value
        learnPattern = value && prefs.getBoolean("sandboxLearning", false)
        preview = null
        exportLabel = if (value) null else prefs.getString("lastExport", null)
        entries = emptyList()
        care = CareData()
        store = LocalStore(getApplication(), if (value) "developer-history" else "history", allowFutureDates = value)
        reload()
    }
    fun loadSamples(empty: Boolean = false) = replaceSamples {
        if (empty) HistorySnapshot() else HistorySnapshot(CyclePattern.samples(), CareData.samples())
    }

    internal fun loadForecastSamples() = replaceSamples {
        val starts = (0 until 20).runningFold(LocalDate.now().minusDays(3)) { date, index ->
            date.minusDays(if (index % 2 == 0) 32L else 24L)
        }
        HistorySnapshot(starts.asReversed().map { DayEntry(it, Flow.UNKNOWN, periodStart = true) })
    }

    private fun replaceSamples(create: () -> HistorySnapshot) {
        if (!developerMode || busy || loadError) return
        work {
            val next = create()
            withContext(Dispatchers.IO) { store.saveSnapshot(next) }
            committedEntries(next.entries)
            care = next.care
            message = "Test history updated. Personal history is unchanged."
        }
    }
    init { reload() }
    fun consumeMessage() { message = null }
    fun dismissPreview() { preview = null }
    fun chooseTheme(value: String) { theme = value; prefs.edit { putString("theme", value) } }
    fun chooseDisplayZoom(percent: Int) {
        if (percent !in displayZoomOptions) return
        displayZoom = percent
        prefs.edit { putInt("displayZoom", percent) }
    }
    fun setMotion(value: Boolean) { reduceMotion = value; prefs.edit { putBoolean("reduceMotion", value) } }
    fun setScreenshots(value: Boolean) { allowScreenshots = value; prefs.edit { putBoolean("screenshots", value) } }

    private fun work(task: suspend () -> Unit) {
        busy = true
        viewModelScope.launch {
            try { task() }
            catch (error: CancellationException) { throw error }
            catch (error: Exception) { message = if (error is IllegalArgumentException) error.message else "Couldn’t complete that action. Existing history was kept. Check storage space and try again." }
            finally { busy = false }
        }
    }
    fun reload() = work {
        var verifyingUpdate = false
        try {
            val target = withContext(Dispatchers.IO) { store.pendingUpdateTarget() }
            verifyingUpdate = target != null && installedVersionCode() >= target
            val snapshot = if (verifyingUpdate) {
                updateStage = UpdateStage.VERIFYING
                withContext(Dispatchers.IO) { store.verifyUpdatedHistory() }
            } else withContext(Dispatchers.IO) { store.loadSnapshot() }
            care = snapshot.care
            hasPrevious = withContext(Dispatchers.IO) { store.hasPrevious() }
            loadError = false
            committedEntries(snapshot.entries, reload = true)
            if (verifyingUpdate) updateStage = UpdateStage.COMPLETE
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            clearForecast()
            loadError = true
            if (reminderPlan.enabled) updateAlarms(reset = true)
            if (verifyingUpdate) updateStage = UpdateStage.RECOVERY
            else message = "Couldn’t unlock local history. It has not been replaced. Keep app storage intact and retry."
        }
    }
    fun save(entry: DayEntry, earlyConfirmed: Boolean = false, onSaved: () -> Unit = {}) {
        if (busy || loadError) return
        work {
            entry.validate(allowFutureDates = developerMode)
            if (!developerMode && entry.periodStart && entries.find { it.date == entry.date }?.periodStart != true) {
                require(CyclePattern.conflict(entries, entry.date, periodDays) == null) { "This period already has a start. Edit its original start to correct it." }
                require(!CyclePattern.early(entries, entry.date, cycleDays) || earlyConfirmed) { "Confirm that a new period started early." }
            }
            val next = (entries.filter { it.date != entry.date } + entry).sortedBy { it.date }
            withContext(Dispatchers.IO) { store.save(next) }
            committedEntries(next)
            message = "Saved on this device."
            onSaved()
        }
    }
    fun delete(entry: DayEntry, onDeleted: () -> Unit = {}) {
        if (busy || loadError) return
        work {
            val next = entries.filter { it.date != entry.date }
            withContext(Dispatchers.IO) { store.save(next) }
            committedEntries(next)
            message = "Entry deleted. Exported backups are unchanged."
            onDeleted()
        }
    }
    fun prepareExport(kind: String, password: CharArray = charArrayOf()) {
        if (busy || loadError || output != null || (kind == "update-backup" && (developerMode || updateStage != UpdateStage.REVIEW))) {
            password.fill('\u0000')
            return
        }
        if (kind == "update-backup") {
            portableUpdateBackupSaved = false
            updateDetail = null
        }
        val snapshot = HistorySnapshot(entries, care)
        work {
            try {
                output = withContext(Dispatchers.Default) {
                    if (kind == "csv") Records.csv(snapshot.entries) else {
                        val plain = Records.encode(snapshot.entries, allowFutureDates = developerMode, care = snapshot.care)
                        try { BackupCrypto.encrypt(plain, password) } finally { plain.fill(0) }
                    }
                }
                pendingExportKind = kind
                pendingUpdateSnapshot = snapshot.takeIf { kind == "update-backup" }
                outputKind = kind
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (kind != "update-backup") throw error
                updateDetail = "Couldn’t prepare the portable backup. You can retry or proceed with the temporary copy."
            } finally { password.fill('\u0000') }
        }
    }
    fun exportPickerLaunched() { outputKind = null }
    fun writeExport(uri: Uri?) {
        val bytes = output ?: return
        val kind = pendingExportKind
        val backupSnapshot = pendingUpdateSnapshot
        output = null
        pendingExportKind = null
        pendingUpdateSnapshot = null
        if (uri == null) { bytes.fill(0); return }
        work {
            try {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes); it.flush() }
                        ?: throw IllegalStateException("Destination unavailable")
                    if (kind == "update-backup") {
                        val readBack = getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readLimited(BackupCrypto.MAX_FILE_BYTES + 1) }
                            ?: throw IllegalArgumentException("Couldn’t read back the backup. Choose another location before updating.")
                        try {
                            require(MessageDigest.isEqual(bytes, readBack)) { "The backup could not be verified. Choose another location before updating." }
                        } finally { readBack.fill(0) }
                    }
                }
                if (kind == "update-backup") {
                    require(backupSnapshot == HistorySnapshot(entries, care)) { "Your history changed while saving the backup." }
                    portableUpdateBackupSaved = true
                }
                exportLabel = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm"))
                if (!developerMode) prefs.edit { putString("lastExport", exportLabel) }
                if (kind != "update-backup") message = "Export saved to your chosen location. Keep a copy outside this device."
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (kind != "update-backup") throw error
                updateDetail = "Couldn’t verify the portable backup. Try another location or proceed with the temporary copy."
            } finally { bytes.fill(0) }
        }
    }
    fun readBackup(uri: Uri, password: CharArray) {
        if (busy) { password.fill('\u0000'); return }
        work {
            try {
                preview = withContext(Dispatchers.IO) {
                    val bytes = getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readLimited(BackupCrypto.MAX_FILE_BYTES + 1) }
                        ?: throw IllegalArgumentException("Couldn’t open that backup.")
                    val plain = BackupCrypto.decrypt(bytes, password)
                    try { Records.decodeSnapshot(plain, allowFutureDates = developerMode) } finally { plain.fill(0) }
                }
            } finally { password.fill('\u0000') }
        }
    }
    fun restore() {
        if (busy || loadError) return
        val next = preview ?: return
        work {
            withContext(Dispatchers.IO) { store.restoreSnapshot(next) }
            committedEntries(next.entries)
            care = next.care
            preview = null
            hasPrevious = true
            message = "History restored. Your pre-restore copy is available in Settings."
        }
    }
    fun undoRestore() {
        if (busy || loadError) return
        work {
            val snapshot = withContext(Dispatchers.IO) { store.undoRestoreSnapshot() }
            committedEntries(snapshot.entries)
            care = snapshot.care
            hasPrevious = false
            message = "Pre-restore history recovered."
        }
    }
    fun saveCare(next: CareData, onSaved: () -> Unit = {}) {
        if (busy || loadError) return
        work {
            next.validate(developerMode)
            withContext(Dispatchers.IO) { store.saveSnapshot(HistorySnapshot(entries, next)) }
            care = next
            message = "Care plan saved on this device."
            onSaved()
        }
    }
    fun logDose(plan: PillPlan, date: java.time.LocalDate, status: DoseStatus?) {
        if (!developerMode && date > java.time.LocalDate.now()) return
        val logs = care.doses.filterNot { it.planId == plan.id && it.date == date }
        saveCare(care.copy(doses = if (status == null) logs else logs + PillLog(plan.id, date, status)))
    }
    internal fun installedVersion(): String {
        val app = getApplication<Application>()
        return requireNotNull(app.packageManager.getPackageInfo(app.packageName, 0).versionName)
    }

    fun checkForUpdates(manual: Boolean = false) {
        if (updateChecking || updateStage != null) return
        val version = installedVersion()
        if (!manual && ReleaseUpdates.canSkipCheck(
                version, prefs.getString("lastCurrentVersion", null),
                System.currentTimeMillis() - prefs.getLong("lastUpdateCheck", 0L)
            )) return

        val review = manual && availableUpdate != null
        updateChecking = true
        viewModelScope.launch {
            try {
                val latest = withContext(Dispatchers.IO) { ReleaseUpdates.latest(version) }
                availableUpdate = latest
                prefs.edit {
                    remove("cachedUpdate")
                    remove("lastUpdateCheckVersion")
                    putString("lastCurrentVersion", version.takeIf { latest == null })
                    putLong("lastUpdateCheck", System.currentTimeMillis())
                }
                if (manual && latest == null) message = "You have the latest published release."
                if (review && latest != null && !busy && !loadError && !developerMode && updateStage == null) {
                    updateDetail = null
                    portableUpdateBackupSaved = false
                    updateStage = UpdateStage.REVIEW
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                availableUpdate = null
                if (manual) message = "Couldn’t check GitHub for updates. Check your connection and try again."
            } finally { updateChecking = false }
        }
    }

    fun dismissUpdate() {
        if (busy || updateStage !in setOf(UpdateStage.REVIEW, UpdateStage.FAILED, UpdateStage.COMPLETE, UpdateStage.RECOVERY)) return
        downloadedUpdate = null
        updateStage = null
        updateDetail = null
    }

    fun proceedWithUpdate() {
        val update = availableUpdate ?: return
        if (busy || output != null || updateStage != UpdateStage.REVIEW) return
        updateDetail = null
        updateStage = UpdateStage.DOWNLOADING
        viewModelScope.launch {
            try {
                // A review can stay open across releases, including while exporting a backup.
                val latest = withContext(Dispatchers.IO) { ReleaseUpdates.latest(installedVersion()) }
                availableUpdate = latest
                if (latest == null) {
                    failUpdate("No compatible update is currently available. Check again later.")
                    return@launch
                }
                if (latest != update) {
                    updateDetail = "The release changed. Review the latest version before proceeding."
                    updateStage = UpdateStage.REVIEW
                    return@launch
                }
                downloadedUpdate = withContext(Dispatchers.IO) { ReleaseUpdates.downloadAndVerify(getApplication(), latest) }
                if (canInstallUpdates()) prepareUpdateInstallation()
                else updateStage = UpdateStage.NEED_PERMISSION
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                failUpdate(if (error is IllegalArgumentException) error.message.orEmpty() else "Couldn’t download or verify the update. Try again.")
            }
        }
    }

    fun updatePermissionReturned() {
        if (updateStage != UpdateStage.NEED_PERMISSION) return
        if (canInstallUpdates()) prepareUpdateInstallation()
        else failUpdate("Android needs permission to install this update from Cyclekeep.")
    }

    private fun prepareUpdateInstallation() {
        val downloaded = downloadedUpdate ?: return
        updateStage = UpdateStage.SAVING_COPY
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    check(downloaded.apk.isFile)
                    store.prepareUpdateCheckpoint(downloaded.versionCode)
                }
                updateStage = UpdateStage.INSTALLING
                installRequest = downloaded.apk
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failUpdate("Couldn’t prepare a verified temporary backup and APK. Free up space or retry the update.")
            }
        }
    }

    fun installRequestLaunched() { installRequest = null }

    fun updateInstallationReturned() {
        val downloaded = downloadedUpdate ?: return
        if (updateStage != UpdateStage.INSTALLING) return
        if (installedVersionCode() >= downloaded.versionCode) {
            availableUpdate = null
            reload()
        } else {
            work {
                withContext(Dispatchers.IO) { store.discardUpdateCheckpoint() }
                failUpdate("Android didn’t install the update. You can try again.")
            }
        }
    }

    fun failUpdate(detail: String) {
        downloadedUpdate = null
        installRequest = null
        updateDetail = detail
        updateStage = UpdateStage.FAILED
    }

    fun recoverAfterUpdate() {
        if (busy || updateStage != UpdateStage.RECOVERY) return
        updateStage = UpdateStage.VERIFYING
        work {
            try {
                val snapshot = withContext(Dispatchers.IO) { store.recoverUpdateHistory() }
                care = snapshot.care
                hasPrevious = withContext(Dispatchers.IO) { store.hasPrevious() }
                loadError = false
                committedEntries(snapshot.entries)
                updateDetail = "Your history was restored from the temporary backup and verified."
                updateStage = UpdateStage.COMPLETE
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                updateDetail = "Cyclekeep couldn’t recover the temporary backup. Keep app storage intact and try again."
                updateStage = UpdateStage.RECOVERY
            }
        }
    }

    private fun installedVersionCode(): Long {
        val app = getApplication<Application>()
        return app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode
    }

    private fun canInstallUpdates() = getApplication<Application>().packageManager.canRequestPackageInstalls()
    override fun onCleared() {
        if (developerMode) UnlockService.cancelTest(getApplication())
        output?.fill(0)
        super.onCleared()
    }
}
