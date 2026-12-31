package com.kgma.avn.ui

import android.app.Application
import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kgma.avn.api.AvnApiClient
import com.kgma.avn.api.JournalEntry
import com.kgma.avn.api.KgmaDirectory
import com.kgma.avn.api.KgmaScheduleClient
import com.kgma.avn.api.ScheduleLesson
import com.kgma.avn.api.VmApiClient
import com.kgma.avn.api.VmOption
import com.kgma.avn.data.AuthPreferences
import com.kgma.avn.model.AvnDashboardData
import com.kgma.avn.model.MarkNotification
import com.kgma.avn.model.SavedAccount
import com.kgma.avn.model.WidgetMarkItem
import com.kgma.avn.service.ClassReminderReceiver
import com.kgma.avn.service.MarkCheckJobService
import com.kgma.avn.util.AppLanguage
import com.kgma.avn.util.AppThemeMode
import com.kgma.avn.util.LiveTranslator
import com.kgma.avn.util.MarkTracker
import com.kgma.avn.util.Translator
import com.kgma.avn.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

data class GithubReleaseInfo(
    val tagName: String,
    val name: String,
    val body: String,
    val downloadUrl: String,
    val htmlUrl: String
)

data class DateClassMark(
    val subject: String,
    val lessonType: String,
    val teacher: String,
    val visitDate: String,
    val timesCount: String,
    val otsenka: String,
    val scoreBall: Double,
    val missedHours: Double,
    val attempt: Int
)

class AvnViewModel(application: Application) : AndroidViewModel(application) {

    private val api = AvnApiClient()
    private val vmApi = VmApiClient()
    private val kgmaApi = KgmaScheduleClient()
    private val prefs = AuthPreferences(application)

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _isRestoringSession = MutableStateFlow(true)
    val isRestoringSession: StateFlow<Boolean> = _isRestoringSession.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _dashboard = MutableStateFlow(AvnDashboardData())
    val dashboard: StateFlow<AvnDashboardData> = _dashboard.asStateFlow()

    private val _savedId = MutableStateFlow("")
    val savedId: StateFlow<String> = _savedId.asStateFlow()

    private val _savedPassword = MutableStateFlow("")
    val savedPassword: StateFlow<String> = _savedPassword.asStateFlow()

    private val _rememberMe = MutableStateFlow(true)
    val rememberMe: StateFlow<Boolean> = _rememberMe.asStateFlow()

    // VM Journal state
    val vmYears = MutableStateFlow<List<VmOption>>(emptyList())
    val vmHalfYears = MutableStateFlow<List<VmOption>>(emptyList())
    val vmSemesters = MutableStateFlow<List<VmOption>>(emptyList())
    val vmDisciplines = MutableStateFlow<List<VmOption>>(emptyList())
    val vmLessonTypes = MutableStateFlow<List<VmOption>>(emptyList())
    val vmTeachers = MutableStateFlow<List<VmOption>>(emptyList())
    val vmJournal = MutableStateFlow<List<JournalEntry>>(emptyList())
    val journalSubjectModeSignal = MutableStateFlow(0)

    val selYear = MutableStateFlow<VmOption?>(null)
    val selHalfYear = MutableStateFlow<VmOption?>(null)
    val selSemester = MutableStateFlow<VmOption?>(null)
    val selDiscipline = MutableStateFlow<VmOption?>(null)
    val selLessonType = MutableStateFlow<VmOption?>(null)
    val selTeacher = MutableStateFlow<VmOption?>(null)
    val isLoadingJournal = MutableStateFlow(false)

    val vmSelectedDate = MutableStateFlow(LocalDate.now())
    val vmDateMarks = MutableStateFlow<List<DateClassMark>>(emptyList())
    val isLoadingDateMarks = MutableStateFlow(false)

    val vmReworks = MutableStateFlow<List<DateClassMark>>(emptyList())
    val isLoadingReworks = MutableStateFlow(false)

    // KGMA Class Schedule state
    val kgmaDirectory = MutableStateFlow<KgmaDirectory?>(null)
    val kgmaFacultyId = MutableStateFlow("")
    val kgmaFacultyName = MutableStateFlow("")
    val kgmaCourse = MutableStateFlow("")
    val kgmaGroupId = MutableStateFlow("")
    val kgmaGroupName = MutableStateFlow("")
    val kgmaLessons = MutableStateFlow<List<ScheduleLesson>>(emptyList())
    val scheduleWeekMonday = MutableStateFlow(LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))
    val scheduleSelectedDate = MutableStateFlow(LocalDate.now())
    val isLoadingSchedule = MutableStateFlow(false)

    private val _language = MutableStateFlow(AppLanguage.EN)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _themeMode = MutableStateFlow(AppThemeMode.SYSTEM)
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()
    private val _materialYouEnabled = MutableStateFlow(false)
    val materialYouEnabled: StateFlow<Boolean> = _materialYouEnabled.asStateFlow()
    private val _widgetMaterialYou = MutableStateFlow(false)
    val widgetMaterialYou: StateFlow<Boolean> = _widgetMaterialYou.asStateFlow()
    private val _blurEnabled = MutableStateFlow(true)
    val blurEnabled: StateFlow<Boolean> = _blurEnabled.asStateFlow()
    private val _nextClassAlertsEnabled = MutableStateFlow(false)
    val nextClassAlertsEnabled: StateFlow<Boolean> = _nextClassAlertsEnabled.asStateFlow()

    val savedAccounts = MutableStateFlow<List<SavedAccount>>(emptyList())
    val activeAccountId = MutableStateFlow("")
    val canCancelAddAccount = MutableStateFlow(false)
    private var previousAccountBackup: SavedAccount? = null

    val githubRelease = MutableStateFlow<GithubReleaseInfo?>(null)
    val isCheckingGithub = MutableStateFlow(false)

    val markNotifications = MutableStateFlow<List<MarkNotification>>(emptyList())
    val isCheckingMarks = MutableStateFlow(false)
    private val _markAlertsEnabled = MutableStateFlow(false)
    val markAlertsEnabled: StateFlow<Boolean> = _markAlertsEnabled.asStateFlow()
    private val _widgetOpenApp = MutableStateFlow(true)
    val widgetOpenApp: StateFlow<Boolean> = _widgetOpenApp.asStateFlow()
    private val _widgetScheduleDays = MutableStateFlow(3)
    val widgetScheduleDays: StateFlow<Int> = _widgetScheduleDays.asStateFlow()
    private val _widgetMarkSubjects = MutableStateFlow<List<String>>(emptyList())
    val widgetMarkSubjects: StateFlow<List<String>> = _widgetMarkSubjects.asStateFlow()
    private val _liveTranslateEnabled = MutableStateFlow(false)
    val liveTranslateEnabled: StateFlow<Boolean> = _liveTranslateEnabled.asStateFlow()
    val liveTranslateDownloading: StateFlow<Boolean> = LiveTranslator.isDownloadingModel
    val liveTranslateReady: StateFlow<Boolean> = LiveTranslator.isModelReady
    val translationVersion: StateFlow<Int> = LiveTranslator.version
    private var lastAutoCheckedSemKey: String = ""

    init {
        viewModelScope.launch {
            var initLang = prefs.getLanguage()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val lm = getApplication<Application>().getSystemService(LocaleManager::class.java)
                val sysTag = lm?.applicationLocales?.get(0)?.language
                if (sysTag == "ru") initLang = AppLanguage.RU
                else if (sysTag == "en") initLang = AppLanguage.EN
            }
            _language.value = initLang
            _themeMode.value = prefs.getThemeMode()
            _materialYouEnabled.value = prefs.isMaterialYouEnabled()
            _widgetMaterialYou.value = prefs.isWidgetMaterialYouEnabled()
            _blurEnabled.value = prefs.isBlurEnabled()
            _markAlertsEnabled.value = prefs.isMarkAlertsEnabled()
            _nextClassAlertsEnabled.value = prefs.isNextClassAlertsEnabled()
            _widgetOpenApp.value = prefs.isWidgetOpenAppEnabled()
            _widgetScheduleDays.value = prefs.getWidgetScheduleDays()
            _widgetMarkSubjects.value = prefs.getWidgetMarkSubjects()
            val liveEn = prefs.isLiveTranslateEnabled()
            _liveTranslateEnabled.value = liveEn
            LiveTranslator.initFromSaved(prefs, liveEn, prefs.getLiveTranslateCache())
            val accounts = prefs.getSavedAccounts()
            savedAccounts.value = accounts
            val activeId = prefs.getActiveAccountId()
            activeAccountId.value = activeId

            val (id, pass, remember) = prefs.getSavedCredentials()
            val activeAcc = accounts.firstOrNull { it.studentId == activeId } ?: accounts.firstOrNull()
            val bootId = activeAcc?.studentId ?: id
            val bootPass = activeAcc?.password ?: pass
            _savedId.value = bootId
            _savedPassword.value = bootPass
            _rememberMe.value = remember

            val savedKgma = prefs.getSavedKgmaSelection()
            kgmaFacultyId.value = savedKgma[0]
            kgmaFacultyName.value = savedKgma[1]
            kgmaCourse.value = savedKgma[2]
            kgmaGroupId.value = savedKgma[3]
            kgmaGroupName.value = savedKgma[4]
            if (savedKgma[3].isNotBlank()) {
                fetchKgmaSchedule(savedKgma[3])
            }

            val cached = if (bootId.isNotBlank()) prefs.getCachedDashboardFor(bootId) else prefs.getCachedDashboard()
            if (bootId.isNotBlank()) {
                markNotifications.value = prefs.getMarkNotifications(bootId)
            }
            if (cached != null && bootId.isNotBlank() && bootPass.isNotBlank()) {
                _dashboard.value = cached
                activeAccountId.value = bootId
                _isLoggedIn.value = true
                _isRestoringSession.value = false
                refreshWithCredentials(bootId, bootPass)
            } else {
                _isRestoringSession.value = false
            }
        }
    }

    fun setLanguage(lang: AppLanguage) {
        _language.value = lang
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val lm = getApplication<Application>().getSystemService(LocaleManager::class.java)
            lm?.applicationLocales = LocaleList.forLanguageTags(lang.code)
        }
        viewModelScope.launch {
            prefs.saveLanguage(lang)
            WidgetUpdater.refreshAllWidgets(getApplication())
            if (_nextClassAlertsEnabled.value) {
                ClassReminderReceiver.scheduleNext(getApplication(), kgmaLessons.value, lang)
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        _themeMode.value = mode
        viewModelScope.launch {
            prefs.saveThemeMode(mode)
        }
    }

    fun setMaterialYouEnabled(enabled: Boolean) {
        _materialYouEnabled.value = enabled
        viewModelScope.launch {
            prefs.setMaterialYouEnabled(enabled)
        }
    }

    fun setWidgetMaterialYou(enabled: Boolean) {
        _widgetMaterialYou.value = enabled
        viewModelScope.launch {
            prefs.setWidgetMaterialYouEnabled(enabled)
            WidgetUpdater.refreshAllWidgets(getApplication())
        }
    }

    fun setBlurEnabled(enabled: Boolean) {
        _blurEnabled.value = enabled
        viewModelScope.launch {
            prefs.setBlurEnabled(enabled)
        }
    }

    fun setNextClassAlertsEnabled(enabled: Boolean) {
        _nextClassAlertsEnabled.value = enabled
        viewModelScope.launch {
            prefs.setNextClassAlertsEnabled(enabled)
            val lessons = kgmaLessons.value.ifEmpty { prefs.getCachedScheduleLessons() }
            if (enabled) {
                ClassReminderReceiver.scheduleNext(getApplication(), lessons, _language.value)
            } else {
                ClassReminderReceiver.cancel(getApplication())
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun login(studentId: String, password: String, rememberMe: Boolean) {
        if (studentId.isBlank() || password.isBlank()) {
            _loginError.value = "Enter both Student ID and Password"
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _loginError.value = null
            val loginRes = api.login(studentId, password)
            if (loginRes.isFailure) {
                _isLoading.value = false
                _loginError.value = loginRes.exceptionOrNull()?.message ?: "Login failed"
                return@launch
            }

            prefs.saveCredentials(studentId.trim(), password, rememberMe)
            _savedId.value = studentId.trim()
            _savedPassword.value = password
            _rememberMe.value = rememberMe

            val dataRes = api.fetchAllDashboardData()
            _isLoading.value = false
            dataRes.onSuccess { data ->
                val cleanId = studentId.trim()
                _dashboard.value = data
                prefs.saveCachedDashboardFor(cleanId, data)
                if (rememberMe) {
                    val acc = SavedAccount(cleanId, password, data.profile.fio.trim())
                    prefs.upsertAccount(acc)
                    savedAccounts.value = prefs.getSavedAccounts()
                }
                activeAccountId.value = cleanId
                canCancelAddAccount.value = false
                previousAccountBackup = null
                _isLoggedIn.value = true
                initVmJournal(cleanId, password)
            }.onFailure { err ->
                _loginError.value = "Signed in, but failed to load data: ${err.message}"
            }
        }
    }

    private fun formatFetchError(err: Throwable): String {
        val isUnreachable = err is java.net.UnknownHostException ||
            err is java.net.ConnectException ||
            err is java.net.SocketTimeoutException ||
            err is javax.net.ssl.SSLException ||
            err.cause is java.net.UnknownHostException ||
            err.cause is java.net.ConnectException ||
            err.cause is java.net.SocketTimeoutException
        return if (isUnreachable) {
            if (_language.value == AppLanguage.RU) "Сайт недоступен. Проверьте подключение."
            else "Website is unreachable. Please check again later."
        } else {
            err.message ?: if (_language.value == AppLanguage.RU) "Ошибка загрузки" else "Fetch failed"
        }
    }

    fun refresh() {
        lastAutoCheckedSemKey = ""
        val id = _savedId.value
        val pass = _savedPassword.value
        if (id.isNotBlank() && pass.isNotBlank()) {
            refreshWithCredentials(id, pass, showToast = true)
        } else {
            viewModelScope.launch {
                _isLoading.value = true
                api.fetchAllDashboardData()
                    .onSuccess {
                        val hasData = it.profile.fio.isNotBlank() || it.scores.isNotEmpty() ||
                            it.contracts.isNotEmpty() || it.orders.isNotEmpty()
                        if (hasData) {
                            _dashboard.value = it
                            prefs.saveCachedDashboard(it)
                            _statusMessage.value = "Refreshed!"
                        } else {
                            _statusMessage.value = "No data returned from server"
                        }
                    }
                    .onFailure { _statusMessage.value = "Refresh failed: ${formatFetchError(it)}" }
                _isLoading.value = false
            }
        }
    }

    private fun refreshWithCredentials(id: String, pass: String, showToast: Boolean = false) {
        viewModelScope.launch {
            _isLoading.value = true
            var res = api.fetchAllDashboardData()
            if (res.isFailure) {
                // Re-authenticate if cookie expired
                if (api.login(id, pass).isSuccess) {
                    res = api.fetchAllDashboardData()
                }
            }
            _isLoading.value = false
            res.onSuccess { data ->
                val hasData = data.profile.fio.isNotBlank() || data.scores.isNotEmpty() ||
                    data.contracts.isNotEmpty() || data.orders.isNotEmpty()
                if (hasData) {
                    prefs.saveCachedDashboardFor(id, data)
                    if (activeAccountId.value == id || activeAccountId.value.isBlank()) {
                        _dashboard.value = data
                        initVmJournal(id, pass, showError = showToast)
                    }
                    if (showToast) _statusMessage.value = "Updated!"
                } else if (showToast) {
                    _statusMessage.value = "No data returned from server"
                }
            }.onFailure { err ->
                _statusMessage.value = "Refresh error: ${formatFetchError(err)}"
            }
        }
    }

    fun switchAccount(account: SavedAccount) {
        viewModelScope.launch {
            api.clearSession()
            vmApi.clearSession()
            prefs.setActiveAccount(account)
            activeAccountId.value = account.studentId
            _savedId.value = account.studentId
            _savedPassword.value = account.password
            _dashboard.value = prefs.getCachedDashboardFor(account.studentId) ?: AvnDashboardData()
            markNotifications.value = prefs.getMarkNotifications(account.studentId)
            lastAutoCheckedSemKey = ""
            _isLoggedIn.value = true
            refreshWithCredentials(account.studentId, account.password, showToast = true)
        }
    }

    fun startAddAccount() {
        val curId = activeAccountId.value.ifBlank { _savedId.value }
        if (curId.isNotBlank()) {
            previousAccountBackup = SavedAccount(curId, _savedPassword.value, _dashboard.value.profile.fio.trim())
            canCancelAddAccount.value = true
        }
        _savedId.value = ""
        _savedPassword.value = ""
        _loginError.value = null
        _isLoggedIn.value = false
    }

    fun cancelAddAccount() {
        val prev = previousAccountBackup
            ?: savedAccounts.value.firstOrNull { it.studentId == activeAccountId.value }
            ?: savedAccounts.value.firstOrNull()
        canCancelAddAccount.value = false
        if (prev != null && prev.studentId.isNotBlank()) {
            activeAccountId.value = prev.studentId
            _savedId.value = prev.studentId
            _savedPassword.value = prev.password
            _loginError.value = null
            _isLoggedIn.value = true
            viewModelScope.launch {
                prefs.getCachedDashboardFor(prev.studentId)?.let { _dashboard.value = it }
            }
        }
    }

    fun removeSavedAccount(studentId: String) {
        viewModelScope.launch {
            prefs.removeAccount(studentId)
            val remaining = prefs.getSavedAccounts()
            savedAccounts.value = remaining
            if (activeAccountId.value == studentId) {
                val next = remaining.firstOrNull()
                if (next != null) {
                    switchAccount(next)
                } else {
                    logout()
                }
            }
        }
    }

    fun logout(removeCompletely: Boolean = false) {
        viewModelScope.launch {
            val curId = activeAccountId.value.ifBlank { _savedId.value }
            api.clearSession()
            vmApi.clearSession()
            if (curId.isNotBlank()) {
                if (removeCompletely) {
                    prefs.removeAccount(curId)
                } else {
                    prefs.clearPasswordForAccount(curId)
                }
                savedAccounts.value = prefs.getSavedAccounts()
            } else {
                prefs.clearAll()
            }
            activeAccountId.value = ""
            previousAccountBackup = null
            canCancelAddAccount.value = false
            _savedId.value = ""
            _savedPassword.value = ""
            _dashboard.value = AvnDashboardData()
            _isLoggedIn.value = false
        }
    }

    fun dismissGithubRelease() {
        githubRelease.value = null
    }

    fun checkGithubUpdate() {
        if (isCheckingGithub.value) return
        viewModelScope.launch {
            isCheckingGithub.value = true
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val client = OkHttpClient()
                    val req = Request.Builder()
                        .url("https://api.github.com/repos/avn-kgma/avn-kgma/releases/latest")
                        .header("Accept", "application/vnd.github+json")
                        .get()
                        .build()
                    val raw = client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) throw IllegalStateException("GitHub HTTP ${resp.code}")
                        resp.body?.string().orEmpty()
                    }
                    val obj = Json { ignoreUnknownKeys = true }.parseToJsonElement(raw).jsonObject
                    val tag = obj["tag_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: tag
                    val body = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val htmlUrl = obj["html_url"]?.jsonPrimitive?.contentOrNull
                        ?: "https://github.com/avn-kgma/avn-kgma/releases"
                    val apkUrl = obj["assets"]?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("browser_download_url")?.jsonPrimitive?.contentOrNull ?: htmlUrl
                    GithubReleaseInfo(tag, name, body, apkUrl, htmlUrl)
                }
            }
            isCheckingGithub.value = false
            res.onSuccess { githubRelease.value = it }
                .onFailure { _statusMessage.value = "GitHub check failed: ${it.message}" }
        }
    }

    private fun currentGroupId(): Int {
        val groups = _dashboard.value.groups
        return groups.maxByOrNull { it.rate }?.idGroup ?: groups.firstOrNull()?.idGroup ?: 0
    }

    private suspend fun <T> withVmAuth(block: suspend () -> T): T {
        val id = _savedId.value
        val pass = _savedPassword.value
        if (vmApi.currentUserId == 0 && id.isNotBlank() && pass.isNotBlank()) {
            vmApi.login(id, pass)
        }
        return try {
            block()
        } catch (e: Throwable) {
            val is401 = e.message?.contains("401") == true
            if (is401 && id.isNotBlank() && pass.isNotBlank() && vmApi.login(id, pass).isSuccess) {
                block()
            } else {
                throw e
            }
        }
    }

    fun ensureVmJournalLoaded() {
        if (vmYears.value.isNotEmpty() || isLoadingJournal.value) return
        val id = _savedId.value
        val pass = _savedPassword.value
        if (id.isNotBlank() && pass.isNotBlank()) {
            initVmJournal(id, pass, showError = true)
        }
    }

    private fun initVmJournal(id: String, pass: String, showError: Boolean = false) {
        viewModelScope.launch {
            isLoadingJournal.value = true
            runCatching {
                if (vmApi.currentUserId == 0) {
                    val loginRes = vmApi.login(id, pass)
                    if (loginRes.isFailure) {
                        throw loginRes.exceptionOrNull() ?: IllegalStateException("LMS unavailable")
                    }
                }
                val years = withVmAuth { vmApi.getYears() }
                val ws = withVmAuth { vmApi.getHalfYears() }
                vmYears.value = years
                vmHalfYears.value = ws
                val defYear = years.firstOrNull { it.isDefault } ?: years.firstOrNull()
                val defWs = ws.firstOrNull { it.isDefault } ?: ws.firstOrNull()
                selYear.value = defYear
                selHalfYear.value = defWs
                if (defYear != null && defWs != null) {
                    loadSemesters(defYear.id, defWs.id)
                }
            }.onFailure { err ->
                if (showError) {
                    _statusMessage.value = "Journal unavailable: ${formatFetchError(err)}"
                }
            }
            isLoadingJournal.value = false
        }
    }

    fun selectVmYear(option: VmOption) {
        selYear.value = option
        selSemester.value = null
        selDiscipline.value = null
        selLessonType.value = null
        selTeacher.value = null
        vmSemesters.value = emptyList()
        vmDisciplines.value = emptyList()
        vmLessonTypes.value = emptyList()
        vmTeachers.value = emptyList()
        vmJournal.value = emptyList()
        val ws = selHalfYear.value ?: return
        viewModelScope.launch { loadSemesters(option.id, ws.id) }
    }

    fun selectVmHalfYear(option: VmOption) {
        selHalfYear.value = option
        selSemester.value = null
        selDiscipline.value = null
        selLessonType.value = null
        selTeacher.value = null
        vmSemesters.value = emptyList()
        vmDisciplines.value = emptyList()
        vmLessonTypes.value = emptyList()
        vmTeachers.value = emptyList()
        vmJournal.value = emptyList()
        val yr = selYear.value ?: return
        viewModelScope.launch { loadSemesters(yr.id, option.id) }
    }

    private suspend fun loadSemesters(yearId: Int, wsId: Int) {
        val gId = currentGroupId()
        if (gId == 0) return
        isLoadingJournal.value = true
        runCatching {
            val sems = withVmAuth { vmApi.getSemesters(yearId, wsId, gId) }
            vmSemesters.value = sems
            sems.firstOrNull()?.let { selectVmSemester(it) }
        }.onFailure { _statusMessage.value = "Journal unavailable: ${formatFetchError(it)}" }
        isLoadingJournal.value = false
    }

    fun selectVmSemester(option: VmOption) {
        selSemester.value = option
        selDiscipline.value = null
        selLessonType.value = null
        selTeacher.value = null
        vmDisciplines.value = emptyList()
        vmLessonTypes.value = emptyList()
        vmTeachers.value = emptyList()
        vmJournal.value = emptyList()
        val yr = selYear.value ?: return
        val ws = selHalfYear.value ?: return
        val gId = currentGroupId()
        viewModelScope.launch {
            isLoadingJournal.value = true
            runCatching {
                val discs = withVmAuth { vmApi.getDisciplines(yr.id, ws.id, gId, option.id) }
                vmDisciplines.value = discs
                discs.firstOrNull()?.let { selectVmDiscipline(it) }
                if (discs.isNotEmpty()) refreshMarksWidget()
                val semKey = "${activeAccountId.value}_${yr.id}_${ws.id}_${option.id}"
                if (_markAlertsEnabled.value && discs.isNotEmpty() && lastAutoCheckedSemKey != semKey) {
                    lastAutoCheckedSemKey = semKey
                    checkMarkUpdates(silent = true)
                }
            }.onFailure { _statusMessage.value = "Journal unavailable: ${formatFetchError(it)}" }
            isLoadingJournal.value = false
        }
    }

    fun selectVmDiscipline(option: VmOption) {
        selDiscipline.value = option
        selLessonType.value = null
        selTeacher.value = null
        vmLessonTypes.value = emptyList()
        vmTeachers.value = emptyList()
        vmJournal.value = emptyList()
        val yr = selYear.value ?: return
        val ws = selHalfYear.value ?: return
        val sem = selSemester.value ?: return
        val gId = currentGroupId()
        viewModelScope.launch {
            isLoadingJournal.value = true
            runCatching {
                val types = withVmAuth { vmApi.getLessonTypes(yr.id, ws.id, gId, sem.id, option.id) }
                vmLessonTypes.value = types
                types.firstOrNull()?.let { selectVmLessonType(it) }
            }.onFailure { _statusMessage.value = "Journal unavailable: ${formatFetchError(it)}" }
            isLoadingJournal.value = false
        }
    }

    fun selectVmLessonType(option: VmOption) {
        selLessonType.value = option
        selTeacher.value = null
        vmTeachers.value = emptyList()
        vmJournal.value = emptyList()
        val yr = selYear.value ?: return
        val ws = selHalfYear.value ?: return
        val sem = selSemester.value ?: return
        val disc = selDiscipline.value ?: return
        val gId = currentGroupId()
        viewModelScope.launch {
            isLoadingJournal.value = true
            runCatching {
                val teachers = withVmAuth { vmApi.getTeachers(yr.id, ws.id, gId, sem.id, disc.id, option.id) }
                vmTeachers.value = teachers
                teachers.firstOrNull()?.let { selectVmTeacher(it) }
            }.onFailure { _statusMessage.value = "Journal unavailable: ${formatFetchError(it)}" }
            isLoadingJournal.value = false
        }
    }

    fun selectVmTeacher(option: VmOption) {
        selTeacher.value = option
        val yr = selYear.value ?: return
        val ws = selHalfYear.value ?: return
        val sem = selSemester.value ?: return
        val disc = selDiscipline.value ?: return
        val lt = selLessonType.value ?: return
        val gId = currentGroupId()
        viewModelScope.launch {
            isLoadingJournal.value = true
            runCatching {
                vmJournal.value = withVmAuth { vmApi.getJournal(yr.id, ws.id, gId, sem.id, disc.id, lt.id, option.id) }
            }.onFailure { _statusMessage.value = "Journal unavailable: ${formatFetchError(it)}" }
            isLoadingJournal.value = false
        }
    }

    fun loadKgmaDirectory() {
        if (isLoadingSchedule.value) return
        viewModelScope.launch {
            isLoadingSchedule.value = true
            runCatching { kgmaApi.fetchDirectory() }
                .onSuccess { dir ->
                    kgmaDirectory.value = dir
                    if (kgmaFacultyId.value.isBlank() && dir.faculties.isNotEmpty()) {
                        val f = dir.faculties.first()
                        selectKgmaFaculty(f.id, f.name)
                    }
                }
                .onFailure { _statusMessage.value = "Schedule error: ${formatFetchError(it)}" }
            isLoadingSchedule.value = false
        }
    }

    fun selectKgmaFaculty(id: String, name: String) {
        val dir = kgmaDirectory.value
        val c = dir?.coursesByFaculty?.get(id)?.firstOrNull().orEmpty()
        val g = dir?.groupsByFacultyCourse?.get(id)?.get(c)?.firstOrNull()
        kgmaFacultyId.value = id
        kgmaFacultyName.value = name
        kgmaCourse.value = c
        kgmaGroupId.value = g?.id.orEmpty()
        kgmaGroupName.value = g?.name.orEmpty()
        persistKgmaSelection()
        if (g != null) fetchKgmaSchedule(g.id)
    }

    fun selectKgmaCourse(course: String) {
        val fId = kgmaFacultyId.value
        val g = kgmaDirectory.value?.groupsByFacultyCourse?.get(fId)?.get(course)?.firstOrNull()
        kgmaCourse.value = course
        kgmaGroupId.value = g?.id.orEmpty()
        kgmaGroupName.value = g?.name.orEmpty()
        persistKgmaSelection()
        if (g != null) fetchKgmaSchedule(g.id)
    }

    fun selectKgmaGroup(id: String, name: String) {
        kgmaGroupId.value = id
        kgmaGroupName.value = name
        persistKgmaSelection()
        fetchKgmaSchedule(id)
    }

    private fun persistKgmaSelection() {
        viewModelScope.launch {
            prefs.saveKgmaSelection(
                kgmaFacultyId.value,
                kgmaFacultyName.value,
                kgmaCourse.value,
                kgmaGroupId.value,
                kgmaGroupName.value
            )
        }
    }

    fun fetchKgmaSchedule(groupId: String = kgmaGroupId.value) {
        if (groupId.isBlank()) return
        viewModelScope.launch {
            isLoadingSchedule.value = true
            runCatching { kgmaApi.fetchSchedule(groupId) }
                .onSuccess {
                    kgmaLessons.value = it
                    prefs.saveCachedScheduleLessons(it)
                    WidgetUpdater.refreshScheduleWidgets(getApplication())
                    if (_nextClassAlertsEnabled.value) {
                        ClassReminderReceiver.scheduleNext(getApplication(), it, _language.value)
                    }
                }
                .onFailure { _statusMessage.value = "Schedule error: ${formatFetchError(it)}" }
            isLoadingSchedule.value = false
        }
    }

    fun jumpScheduleToWeek(anyDateInWeek: LocalDate) {
        val monday = anyDateInWeek.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        scheduleWeekMonday.value = monday
        val groupId = kgmaGroupId.value
        if (groupId.isBlank()) return
        viewModelScope.launch {
            isLoadingSchedule.value = true
            runCatching { kgmaApi.fetchScheduleForWeek(groupId, monday) }
                .onSuccess { kgmaLessons.value = it }
                .onFailure { _statusMessage.value = "Schedule error: ${formatFetchError(it)}" }
            isLoadingSchedule.value = false
        }
    }

    fun stepScheduleWeek(deltaWeeks: Long) {
        jumpScheduleToWeek(scheduleWeekMonday.value.plusWeeks(deltaWeeks))
    }

    fun searchScheduleByDate(date: LocalDate) {
        scheduleSelectedDate.value = date
        jumpScheduleToWeek(date)
    }

    private fun matchDiscipline(discs: List<VmOption>, subjectName: String): VmOption? {
        if (discs.isEmpty()) return null
        val targetRaw = subjectName.trim().lowercase()
        val targetClean = targetRaw.substringBefore("(").trim()
        val targetEn = Translator.tr(subjectName, AppLanguage.EN).trim().lowercase().substringBefore("(").trim()
        val targetWords = targetClean.split(Regex("[\\s,./-]+")).filter { it.length >= 3 }.toSet()

        return discs.firstOrNull { d ->
            val dl = d.label.trim().lowercase()
            val dClean = dl.substringBefore("(").trim()
            val dEn = Translator.tr(d.label, AppLanguage.EN).trim().lowercase().substringBefore("(").trim()
            dl == targetRaw || dClean == targetClean || dEn == targetEn
        } ?: discs.firstOrNull { d ->
            val dl = d.label.trim().lowercase()
            val dClean = dl.substringBefore("(").trim()
            val dEn = Translator.tr(d.label, AppLanguage.EN).trim().lowercase().substringBefore("(").trim()
            (targetClean.isNotBlank() && (dClean.contains(targetClean) || targetClean.contains(dClean))) ||
                (targetEn.isNotBlank() && (dEn.contains(targetEn) || targetEn.contains(dEn)))
        } ?: discs.mapNotNull { d ->
            val dWords = d.label.trim().lowercase().substringBefore("(")
                .split(Regex("[\\s,./-]+")).filter { it.length >= 3 }.toSet()
            val overlap = targetWords.intersect(dWords).size
            if (overlap > 0) d to overlap else null
        }.maxByOrNull { it.second }?.first
    }

    fun openJournalForSubject(subjectName: String, semesterName: String) {
        journalSubjectModeSignal.value = journalSubjectModeSignal.value + 1

        val semNum = Regex("\\d+").find(semesterName)?.value
        val curSemNum = selSemester.value?.label?.let { Regex("\\d+").find(it)?.value }
        val sameSem = semNum == null || curSemNum == null || semNum == curSemNum

        if (sameSem) {
            val localMatch = matchDiscipline(vmDisciplines.value, subjectName)
            if (localMatch != null) {
                selectVmDiscipline(localMatch)
                return
            }
        }

        val gId = currentGroupId()
        if (gId == 0) {
            _statusMessage.value = "Opened Journal ($semesterName — $subjectName)"
            return
        }

        viewModelScope.launch {
            isLoadingJournal.value = true
            try {
                val years = vmYears.value.ifEmpty {
                    withVmAuth { vmApi.getYears() }.also { vmYears.value = it }
                }
                val halfYears = vmHalfYears.value.ifEmpty {
                    withVmAuth { vmApi.getHalfYears() }.also { vmHalfYears.value = it }
                }
                val curYear = selYear.value ?: years.firstOrNull { it.isDefault } ?: years.firstOrNull()
                val curWs = selHalfYear.value ?: halfYears.firstOrNull { it.isDefault } ?: halfYears.firstOrNull()

                // Order years (current first) and half-years (current first)
                val orderedYears = buildList {
                    if (curYear != null) add(curYear)
                    years.filter { it.id != curYear?.id }.forEach { add(it) }
                }
                val orderedWs = buildList {
                    if (curWs != null) add(curWs)
                    halfYears.filter { it.id != curWs?.id }.forEach { add(it) }
                }

                var found = false
                outer@ for (yr in orderedYears) {
                    for (ws in orderedWs) {
                        val sems = if (yr.id == selYear.value?.id && ws.id == selHalfYear.value?.id && vmSemesters.value.isNotEmpty()) {
                            vmSemesters.value
                        } else {
                            runCatching { withVmAuth { vmApi.getSemesters(yr.id, ws.id, gId) } }.getOrElse { emptyList() }
                        }
                        val orderedSems = if (semNum != null) {
                            val matching = sems.filter { Regex("\\d+").find(it.label)?.value == semNum }
                            val others = sems.filter { Regex("\\d+").find(it.label)?.value != semNum }
                            matching + others
                        } else sems

                        for (sem in orderedSems) {
                            val discs = if (yr.id == selYear.value?.id && ws.id == selHalfYear.value?.id && sem.id == selSemester.value?.id && vmDisciplines.value.isNotEmpty()) {
                                vmDisciplines.value
                            } else {
                                runCatching { withVmAuth { vmApi.getDisciplines(yr.id, ws.id, gId, sem.id) } }.getOrElse { emptyList() }
                            }
                            val m = matchDiscipline(discs, subjectName)
                            if (m != null) {
                                selYear.value = yr
                                selHalfYear.value = ws
                                vmSemesters.value = sems
                                selSemester.value = sem
                                vmDisciplines.value = discs
                                selectVmDiscipline(m)
                                found = true
                                break@outer
                            }
                        }
                    }
                }
                if (!found) {
                    _statusMessage.value = "Could not find $subjectName in Journal"
                }
            } catch (e: Throwable) {
                _statusMessage.value = "Journal error: ${e.message}"
            } finally {
                isLoadingJournal.value = false
            }
        }
    }

    fun fetchJournalByDate(date: LocalDate) {
        vmSelectedDate.value = date
        val yr = selYear.value ?: return
        val ws = selHalfYear.value ?: return
        val sem = selSemester.value ?: return
        val discs = vmDisciplines.value
        val gId = currentGroupId()
        if (gId == 0 || discs.isEmpty()) return

        val fmtShort = DateTimeFormatter.ofPattern("dd.MM.yy")
        val fmtFull = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        val targetShort = date.format(fmtShort)
        val targetFull = date.format(fmtFull)
        val targetIso = date.toString()

        viewModelScope.launch {
            isLoadingDateMarks.value = true
            val collected = runCatching {
                coroutineScope {
                    discs.map { disc ->
                        async {
                            val list = mutableListOf<DateClassMark>()
                            val types = runCatching {
                                vmApi.getLessonTypes(yr.id, ws.id, gId, sem.id, disc.id)
                            }.getOrElse { emptyList() }
                            for (lt in types) {
                                val teachers = runCatching {
                                    vmApi.getTeachers(yr.id, ws.id, gId, sem.id, disc.id, lt.id)
                                }.getOrElse { emptyList() }
                                for (t in teachers) {
                                    val entries = runCatching {
                                        vmApi.getJournal(yr.id, ws.id, gId, sem.id, disc.id, lt.id, t.id)
                                    }.getOrElse { emptyList() }
                                    for (e in entries) {
                                        val vd = e.visitDate.trim()
                                        if (vd == targetShort || vd == targetFull || vd == targetIso) {
                                            list += DateClassMark(
                                                subject = disc.label,
                                                lessonType = lt.label,
                                                teacher = t.label,
                                                visitDate = vd,
                                                timesCount = e.timesCount,
                                                otsenka = e.otsenka,
                                                scoreBall = e.scoreBall,
                                                missedHours = e.missedHours,
                                                attempt = e.attempt
                                            )
                                        }
                                    }
                                }
                            }
                            list
                        }
                    }.awaitAll().flatten()
                }
            }.getOrElse { emptyList() }
            vmDateMarks.value = collected
            isLoadingDateMarks.value = false
        }
    }

    fun fetchAllReworks(onlyAbsentee: Boolean = false) {
        val yr = selYear.value ?: return
        val ws = selHalfYear.value ?: return
        val sem = selSemester.value ?: return
        val discs = vmDisciplines.value
        val gId = currentGroupId()
        if (gId == 0 || discs.isEmpty() || isLoadingReworks.value) return

        viewModelScope.launch {
            isLoadingReworks.value = true
            val collected = runCatching {
                coroutineScope {
                    discs.map { disc ->
                        async {
                            val list = mutableListOf<DateClassMark>()
                            val types = runCatching {
                                vmApi.getLessonTypes(yr.id, ws.id, gId, sem.id, disc.id)
                            }.getOrElse { emptyList() }
                            for (lt in types) {
                                val teachers = runCatching {
                                    vmApi.getTeachers(yr.id, ws.id, gId, sem.id, disc.id, lt.id)
                                }.getOrElse { emptyList() }
                                for (t in teachers) {
                                    val entries = runCatching {
                                        vmApi.getJournal(yr.id, ws.id, gId, sem.id, disc.id, lt.id, t.id)
                                    }.getOrElse { emptyList() }
                                    for (e in entries) {
                                        val markTrim = e.otsenka.trim()
                                        val numMark = markTrim.toIntOrNull()
                                        val isAbsent = numMark == null || e.missedHours > 0
                                        val isLowGrade = numMark == 1 || numMark == 2
                                        val match = if (onlyAbsentee) isAbsent else isLowGrade
                                        if (match) {
                                            list += DateClassMark(
                                                subject = disc.label,
                                                lessonType = lt.label,
                                                teacher = t.label,
                                                visitDate = e.visitDate.trim(),
                                                timesCount = e.timesCount,
                                                otsenka = markTrim,
                                                scoreBall = e.scoreBall,
                                                missedHours = e.missedHours,
                                                attempt = e.attempt
                                            )
                                        }
                                    }
                                }
                            }
                            list
                        }
                    }.awaitAll().flatten()
                }
            }.getOrElse { emptyList() }
            vmReworks.value = collected
            isLoadingReworks.value = false
        }
    }

    fun checkMarkUpdates(silent: Boolean = false) {
        val yr = selYear.value ?: return
        val ws = selHalfYear.value ?: return
        val sem = selSemester.value ?: return
        val discs = vmDisciplines.value
        val gId = currentGroupId()
        val sid = activeAccountId.value.ifBlank { _savedId.value }
        if (sid.isBlank() || gId == 0 || discs.isEmpty() || isCheckingMarks.value) return

        viewModelScope.launch {
            isCheckingMarks.value = true
            markNotifications.value = prefs.getMarkNotifications(sid)
            val newNotifs = runCatching {
                MarkTracker.checkForMarkUpdates(
                    vmApi = vmApi,
                    prefs = prefs,
                    studentId = sid,
                    yrId = yr.id,
                    wsId = ws.id,
                    groupId = gId,
                    semId = sem.id,
                    disciplines = discs
                )
            }.getOrElse { emptyList() }
            markNotifications.value = prefs.getMarkNotifications(sid)
            if (newNotifs.isNotEmpty()) {
                MarkTracker.postSystemNotification(getApplication(), newNotifs, _language.value)
                _statusMessage.value = if (_language.value == AppLanguage.RU) {
                    "Обновлений оценок: ${newNotifs.size}"
                } else {
                    "${newNotifs.size} mark update(s) found"
                }
            } else if (!silent) {
                _statusMessage.value = if (_language.value == AppLanguage.RU) {
                    "Новых оценок нет"
                } else {
                    "No new mark updates"
                }
            }
            isCheckingMarks.value = false
        }
    }

    fun markNotificationRead(id: String) {
        val sid = activeAccountId.value.ifBlank { _savedId.value }
        val updated = markNotifications.value.map {
            if (it.id == id) it.copy(isRead = true) else it
        }
        markNotifications.value = updated
        if (sid.isNotBlank()) {
            viewModelScope.launch { prefs.saveMarkNotifications(sid, updated) }
        }
    }

    fun markAllNotificationsRead() {
        val sid = activeAccountId.value.ifBlank { _savedId.value }
        val updated = markNotifications.value.map { it.copy(isRead = true) }
        markNotifications.value = updated
        if (sid.isNotBlank()) {
            viewModelScope.launch { prefs.saveMarkNotifications(sid, updated) }
        }
    }

    fun clearNotifications() {
        val sid = activeAccountId.value.ifBlank { _savedId.value }
        markNotifications.value = emptyList()
        if (sid.isNotBlank()) {
            viewModelScope.launch { prefs.saveMarkNotifications(sid, emptyList()) }
        }
    }

    fun setMarkAlertsEnabled(enabled: Boolean) {
        _markAlertsEnabled.value = enabled
        viewModelScope.launch { prefs.setMarkAlertsEnabled(enabled) }
        if (enabled) {
            MarkCheckJobService.schedule(getApplication())
            checkMarkUpdates(silent = true)
        } else {
            MarkCheckJobService.cancel(getApplication())
        }
    }

    fun setWidgetOpenApp(enabled: Boolean) {
        _widgetOpenApp.value = enabled
        viewModelScope.launch {
            prefs.setWidgetOpenAppEnabled(enabled)
            WidgetUpdater.refreshAllWidgets(getApplication())
        }
    }

    fun setWidgetScheduleDays(days: Int) {
        val clamped = days.coerceIn(1, 7)
        _widgetScheduleDays.value = clamped
        viewModelScope.launch {
            prefs.setWidgetScheduleDays(clamped)
            WidgetUpdater.refreshScheduleWidgets(getApplication())
        }
    }

    fun setLiveTranslateEnabled(enabled: Boolean) {
        _liveTranslateEnabled.value = enabled
        viewModelScope.launch { prefs.setLiveTranslateEnabled(enabled) }
        if (enabled) {
            LiveTranslator.enableAndDownload(prefs) { err ->
                _statusMessage.value = "Translate model error: $err"
            }
        } else {
            LiveTranslator.disableAndDeleteModel()
        }
    }

    fun toggleWidgetMarkSubject(subjectLabel: String) {
        val current = _widgetMarkSubjects.value.toMutableList()
        if (subjectLabel in current) {
            current.remove(subjectLabel)
        } else {
            current.add(subjectLabel)
        }
        _widgetMarkSubjects.value = current
        viewModelScope.launch {
            prefs.saveWidgetMarkSubjects(current)
            refreshMarksWidget()
        }
    }

    fun refreshMarksWidget() {
        val yr = selYear.value ?: return
        val ws = selHalfYear.value ?: return
        val sem = selSemester.value ?: return
        val discs = vmDisciplines.value
        val gId = currentGroupId()
        if (gId == 0 || discs.isEmpty()) {
            WidgetUpdater.refreshAllWidgets(getApplication())
            return
        }
        val selected = _widgetMarkSubjects.value
        val targetDiscs = if (selected.isEmpty()) discs else discs.filter { it.label in selected }
        viewModelScope.launch {
            val collected = runCatching {
                coroutineScope {
                    targetDiscs.map { disc ->
                        async {
                            val list = mutableListOf<WidgetMarkItem>()
                            val types = runCatching {
                                vmApi.getLessonTypes(yr.id, ws.id, gId, sem.id, disc.id)
                            }.getOrElse { emptyList() }
                            for (lt in types) {
                                val teachers = runCatching {
                                    vmApi.getTeachers(yr.id, ws.id, gId, sem.id, disc.id, lt.id)
                                }.getOrElse { emptyList() }
                                for (t in teachers) {
                                    val entries = runCatching {
                                        vmApi.getJournal(yr.id, ws.id, gId, sem.id, disc.id, lt.id, t.id)
                                    }.getOrElse { emptyList() }
                                    for (e in entries) {
                                        if (e.otsenka.isNotBlank() || e.scoreBall > 0.0) {
                                            list += WidgetMarkItem(
                                                subject = disc.label,
                                                visitDate = e.visitDate.trim(),
                                                otsenka = e.otsenka.trim(),
                                                scoreBall = e.scoreBall,
                                                lessonType = lt.label
                                            )
                                        }
                                    }
                                }
                            }
                            list
                        }
                    }.awaitAll().flatten()
                }
            }.getOrElse { emptyList() }
            val fmtShort = DateTimeFormatter.ofPattern("dd.MM.yy")
            val fmtFull = DateTimeFormatter.ofPattern("dd.MM.yyyy")
            val sorted = collected.sortedByDescending { item ->
                val s = item.visitDate
                runCatching { LocalDate.parse(s, fmtShort) }.getOrNull()
                    ?: runCatching { LocalDate.parse(s, fmtFull) }.getOrNull()
                    ?: runCatching { LocalDate.parse(s) }.getOrNull()
                    ?: LocalDate.MIN
            }.take(25)
            prefs.saveCachedWidgetMarks(sorted)
            WidgetUpdater.refreshAllWidgets(getApplication())
        }
    }

    fun openJournalForNotification(notif: MarkNotification) {
        journalSubjectModeSignal.value = journalSubjectModeSignal.value + 1
        markNotificationRead(notif.id)
        val discs = vmDisciplines.value
        val disc = discs.firstOrNull { it.id == notif.subjectId }
            ?: discs.firstOrNull { it.label.equals(notif.subjectName, ignoreCase = true) }
        if (disc == null) {
            openJournalForSubject(notif.subjectName, selSemester.value?.label.orEmpty())
            return
        }
        selDiscipline.value = disc
        selLessonType.value = null
        selTeacher.value = null
        vmLessonTypes.value = emptyList()
        vmTeachers.value = emptyList()
        vmJournal.value = emptyList()
        val yr = selYear.value ?: return
        val ws = selHalfYear.value ?: return
        val sem = selSemester.value ?: return
        val gId = currentGroupId()
        viewModelScope.launch {
            isLoadingJournal.value = true
            runCatching {
                val types = vmApi.getLessonTypes(yr.id, ws.id, gId, sem.id, disc.id)
                vmLessonTypes.value = types
                val lt = types.firstOrNull { it.id == notif.lessonTypeId } ?: types.firstOrNull()
                if (lt != null) {
                    selLessonType.value = lt
                    val teachers = vmApi.getTeachers(yr.id, ws.id, gId, sem.id, disc.id, lt.id)
                    vmTeachers.value = teachers
                    val t = teachers.firstOrNull { it.id == notif.teacherId } ?: teachers.firstOrNull()
                    if (t != null) {
                        selTeacher.value = t
                        vmJournal.value = vmApi.getJournal(yr.id, ws.id, gId, sem.id, disc.id, lt.id, t.id)
                    }
                }
            }
            isLoadingJournal.value = false
        }
    }
}
