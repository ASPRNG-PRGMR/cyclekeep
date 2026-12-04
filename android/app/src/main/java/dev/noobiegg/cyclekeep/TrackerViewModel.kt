package dev.noobiegg.cyclekeep

import android.app.Application
import android.net.Uri
import androidx.core.content.edit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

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
    var theme by mutableStateOf(prefs.getString("theme", "System") ?: "System"); private set
    var reduceMotion by mutableStateOf(prefs.getBoolean("reduceMotion", false)); private set
    var allowScreenshots by mutableStateOf(prefs.getBoolean("screenshots", false)); private set
    var exportLabel by mutableStateOf(prefs.getString("lastExport", null)); private set
    private var output: ByteArray? = null
    private var pendingExportKind: String? = null
    private var pendingUpdateSnapshot: HistorySnapshot? = null
    var outputKind by mutableStateOf<String?>(null); private set
    var availableUpdate by mutableStateOf<ReleaseUpdate?>(null); private set
    var updateChecking by mutableStateOf(false); private set
    var updateDownloading by mutableStateOf(false); private set
    var updateBackupVerified by mutableStateOf(false); private set
    var readyUpdateApk by mutableStateOf<File?>(null); private set

    var developerMode by mutableStateOf(false); private set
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
        developerMode = value
        updateBackupVerified = false
        readyUpdateApk = null
        preview = null
        exportLabel = if (value) null else prefs.getString("lastExport", null)
        entries = emptyList()
        care = CareData()
        store = LocalStore(getApplication(), if (value) "developer-history" else "history", allowFutureDates = value)
        reload()
    }
    fun loadSamples(empty: Boolean = false) {
        if (!developerMode || busy || loadError) return
        work {
            val next = if (empty) emptyList() else CyclePattern.samples()
            val nextCare = if (empty) CareData() else CareData.samples()
            withContext(Dispatchers.IO) { store.saveSnapshot(HistorySnapshot(next, nextCare)) }
            entries = next
            care = nextCare
            updateBackupVerified = false
            message = "Test history updated. Personal history is unchanged."
        }
    }
    init { reload() }
    fun consumeMessage() { message = null }
    fun dismissPreview() { preview = null }
    fun chooseTheme(value: String) { theme = value; prefs.edit { putString("theme", value) } }
    fun setMotion(value: Boolean) { reduceMotion = value; prefs.edit { putBoolean("reduceMotion", value) } }
    fun setScreenshots(value: Boolean) { allowScreenshots = value; prefs.edit { putBoolean("screenshots", value) } }

    private fun work(task: suspend () -> Unit) {
        busy = true
        viewModelScope.launch {
            try { task() }
            catch (error: Exception) { message = if (error is IllegalArgumentException) error.message else "Couldn’t complete that action. Existing history was kept. Check storage space and try again." }
            finally { busy = false }
        }
    }
    fun reload() = work {
        try {
            val snapshot = withContext(Dispatchers.IO) { store.loadSnapshot() }
            entries = snapshot.entries
            care = snapshot.care
            hasPrevious = withContext(Dispatchers.IO) { store.hasPrevious() }
            loadError = false
        } catch (_: Exception) {
            loadError = true
            message = "Couldn’t unlock local history. It has not been replaced. Keep app storage intact and retry."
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
            entries = next
            updateBackupVerified = false
            message = "Saved on this device."
            onSaved()
        }
    }
    fun delete(entry: DayEntry) {
        if (busy || loadError) return
        work {
            val next = entries.filter { it.date != entry.date }
            withContext(Dispatchers.IO) { store.save(next) }
            entries = next
            updateBackupVerified = false
            message = "Entry deleted. Exported backups are unchanged."
        }
    }
    fun prepareExport(kind: String, password: CharArray = charArrayOf()) {
        if (busy || loadError || output != null || (kind == "update-backup" && (developerMode || availableUpdate == null))) {
            password.fill('\u0000')
            return
        }
        if (kind == "update-backup") updateBackupVerified = false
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
                    updateBackupVerified = backupSnapshot == HistorySnapshot(entries, care)
                    require(updateBackupVerified) { "Your history changed while saving the backup. Export it again before updating." }
                }
                exportLabel = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm"))
                if (!developerMode) prefs.edit { putString("lastExport", exportLabel) }
                message = if (kind == "update-backup") "Backup saved and read back successfully. Keep it outside this phone before installing." else "Export saved to your chosen location. Keep a copy outside this device."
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
            entries = next.entries
            care = next.care
            updateBackupVerified = false
            preview = null
            hasPrevious = true
            message = "History restored. Your pre-restore copy is available in Settings."
        }
    }
    fun undoRestore() {
        if (busy || loadError) return
        work {
            val snapshot = withContext(Dispatchers.IO) { store.undoRestoreSnapshot() }
            entries = snapshot.entries
            care = snapshot.care
            updateBackupVerified = false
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
            updateBackupVerified = false
            message = "Care plan saved on this device."
            onSaved()
        }
    }
    fun logDose(plan: PillPlan, date: java.time.LocalDate, status: DoseStatus?) {
        if (!developerMode && date > java.time.LocalDate.now()) return
        val logs = care.doses.filterNot { it.planId == plan.id && it.date == date }
        saveCare(care.copy(doses = if (status == null) logs else logs + PillLog(plan.id, date, status)))
    }
    fun checkForUpdates(manual: Boolean = false) {
        if (updateChecking || updateDownloading) return
        val app = getApplication<Application>()
        val version = app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: return
        val now = System.currentTimeMillis()
        val recent = prefs.getString("lastUpdateCheckVersion", null) == version &&
            now - prefs.getLong("lastUpdateCheck", 0L) in 0 until 24 * 60 * 60 * 1000L
        if (!manual && recent) {
            if (availableUpdate == null) {
                val cached = prefs.getString("cachedUpdate", null)
                availableUpdate = cached?.let { runCatching { ReleaseUpdates.parse(it, version) }.getOrNull() }
            }
            return
        }
        prefs.edit { putLong("lastUpdateCheck", now); putString("lastUpdateCheckVersion", version) }
        updateChecking = true
        viewModelScope.launch {
            try {
                val response = withContext(Dispatchers.IO) { ReleaseUpdates.fetchLatest() }
                val latest = ReleaseUpdates.parse(response, version)
                if (latest?.version != availableUpdate?.version) { readyUpdateApk = null; updateBackupVerified = false }
                availableUpdate = latest
                prefs.edit { putString("cachedUpdate", response.takeIf { latest != null }) }
                if (manual) message = availableUpdate?.let { "Cyclekeep v${it.version} is available." } ?: "You have the latest published release."
            } catch (error: Exception) {
                if (manual) message = "Couldn’t check GitHub for updates. Check your connection and try again."
            } finally { updateChecking = false }
        }
    }
    fun downloadUpdate() {
        val update = availableUpdate ?: return
        if (busy || developerMode || !updateBackupVerified || updateDownloading || updateChecking) return
        updateDownloading = true
        readyUpdateApk = null
        viewModelScope.launch {
            try {
                readyUpdateApk = withContext(Dispatchers.IO) { ReleaseUpdates.downloadAndVerify(getApplication(), update) }
                message = "Verified APK ready. Android will ask you to approve installation."
            } catch (error: Exception) {
                message = if (error is IllegalArgumentException) error.message else "Couldn’t prepare the update. Your app and backup were not changed."
            } finally { updateDownloading = false }
        }
    }
    override fun onCleared() { output?.fill(0); super.onCleared() }
}
