package com.kgma.avn.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kgma.avn.api.ScheduleLesson
import com.kgma.avn.model.AvnDashboardData
import com.kgma.avn.model.MarkNotification
import com.kgma.avn.model.SavedAccount
import com.kgma.avn.model.WidgetMarkItem
import com.kgma.avn.util.AppLanguage
import com.kgma.avn.util.AppThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.avnDataStore: DataStore<Preferences> by preferencesDataStore(name = "avn_kgma_prefs")

class AuthPreferences(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private object Keys {
        val STUDENT_ID = stringPreferencesKey("student_id")
        val PASSWORD = stringPreferencesKey("password")
        val REMEMBER_ME = booleanPreferencesKey("remember_me")
        val CACHED_DATA = stringPreferencesKey("cached_data")
        val KGMA_FACULTY_ID = stringPreferencesKey("kgma_faculty_id")
        val KGMA_FACULTY_NAME = stringPreferencesKey("kgma_faculty_name")
        val KGMA_COURSE = stringPreferencesKey("kgma_course")
        val KGMA_GROUP_ID = stringPreferencesKey("kgma_group_id")
        val KGMA_GROUP_NAME = stringPreferencesKey("kgma_group_name")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val SAVED_ACCOUNTS = stringPreferencesKey("saved_accounts")
        val ACTIVE_ACCOUNT_ID = stringPreferencesKey("active_account_id")
        val APP_THEME = stringPreferencesKey("app_theme")
        val MARK_ALERTS_ENABLED = booleanPreferencesKey("mark_alerts_enabled")
        val WIDGET_OPEN_APP = booleanPreferencesKey("widget_open_app")
        val WIDGET_SCHEDULE_DAYS = intPreferencesKey("widget_schedule_days")
        val WIDGET_MARK_SUBJECTS = stringPreferencesKey("widget_mark_subjects")
        val CACHED_SCHEDULE_LESSONS = stringPreferencesKey("cached_schedule_lessons")
        val CACHED_WIDGET_MARKS = stringPreferencesKey("cached_widget_marks")
        val LIVE_TRANSLATE_ENABLED = booleanPreferencesKey("live_translate_enabled")
        val LIVE_TRANSLATE_CACHE = stringPreferencesKey("live_translate_cache")
        val MATERIAL_YOU_ENABLED = booleanPreferencesKey("material_you_enabled")
        val WIDGET_MATERIAL_YOU = booleanPreferencesKey("widget_material_you")
        val BLUR_ENABLED = booleanPreferencesKey("blur_enabled")
        val NEXT_CLASS_ALERTS_ENABLED = booleanPreferencesKey("next_class_alerts_enabled")
    }

    suspend fun getSavedCredentials(): Triple<String, String, Boolean> {
        val prefs = context.avnDataStore.data.first()
        return Triple(
            prefs[Keys.STUDENT_ID].orEmpty(),
            prefs[Keys.PASSWORD].orEmpty(),
            prefs[Keys.REMEMBER_ME] ?: true
        )
    }

    suspend fun saveCredentials(studentId: String, password: String, rememberMe: Boolean) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.REMEMBER_ME] = rememberMe
            if (rememberMe) {
                prefs[Keys.STUDENT_ID] = studentId
                prefs[Keys.PASSWORD] = password
            } else {
                prefs.remove(Keys.STUDENT_ID)
                prefs.remove(Keys.PASSWORD)
            }
        }
    }

    suspend fun clearAll() {
        context.avnDataStore.edit { it.clear() }
    }

    suspend fun getCachedDashboard(): AvnDashboardData? {
        val raw = context.avnDataStore.data.first()[Keys.CACHED_DATA] ?: return null
        return runCatching { json.decodeFromString<AvnDashboardData>(raw) }.getOrNull()
    }

    suspend fun saveCachedDashboard(data: AvnDashboardData) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.CACHED_DATA] = json.encodeToString(data)
        }
    }

    suspend fun getSavedKgmaSelection(): List<String> {
        val prefs = context.avnDataStore.data.first()
        return listOf(
            prefs[Keys.KGMA_FACULTY_ID].orEmpty(),
            prefs[Keys.KGMA_FACULTY_NAME].orEmpty(),
            prefs[Keys.KGMA_COURSE].orEmpty(),
            prefs[Keys.KGMA_GROUP_ID].orEmpty(),
            prefs[Keys.KGMA_GROUP_NAME].orEmpty()
        )
    }

    suspend fun saveKgmaSelection(
        facultyId: String,
        facultyName: String,
        course: String,
        groupId: String,
        groupName: String
    ) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.KGMA_FACULTY_ID] = facultyId
            prefs[Keys.KGMA_FACULTY_NAME] = facultyName
            prefs[Keys.KGMA_COURSE] = course
            prefs[Keys.KGMA_GROUP_ID] = groupId
            prefs[Keys.KGMA_GROUP_NAME] = groupName
        }
    }

    suspend fun getLanguage(): AppLanguage {
        val code = context.avnDataStore.data.first()[Keys.APP_LANGUAGE] ?: "en"
        return AppLanguage.entries.firstOrNull { it.code == code } ?: AppLanguage.EN
    }

    suspend fun saveLanguage(lang: AppLanguage) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = lang.code
        }
    }

    suspend fun getThemeMode(): AppThemeMode {
        val code = context.avnDataStore.data.first()[Keys.APP_THEME] ?: "system"
        return AppThemeMode.entries.firstOrNull { it.code == code } ?: AppThemeMode.SYSTEM
    }

    suspend fun saveThemeMode(mode: AppThemeMode) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.APP_THEME] = mode.code
        }
    }

    suspend fun getSavedAccounts(): List<SavedAccount> {
        val raw = context.avnDataStore.data.first()[Keys.SAVED_ACCOUNTS] ?: return emptyList()
        return runCatching { json.decodeFromString<List<SavedAccount>>(raw) }.getOrElse { emptyList() }
    }

    suspend fun getActiveAccountId(): String {
        return context.avnDataStore.data.first()[Keys.ACTIVE_ACCOUNT_ID].orEmpty()
    }

    suspend fun upsertAccount(account: SavedAccount) {
        context.avnDataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_ACCOUNTS]?.let {
                runCatching { json.decodeFromString<List<SavedAccount>>(it) }.getOrElse { emptyList() }
            } ?: emptyList()
            val updated = current.filterNot { it.studentId == account.studentId } + account
            prefs[Keys.SAVED_ACCOUNTS] = json.encodeToString(updated)
            prefs[Keys.ACTIVE_ACCOUNT_ID] = account.studentId
            prefs[Keys.STUDENT_ID] = account.studentId
            prefs[Keys.PASSWORD] = account.password
        }
    }

    suspend fun setActiveAccount(account: SavedAccount) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_ACCOUNT_ID] = account.studentId
            prefs[Keys.STUDENT_ID] = account.studentId
            prefs[Keys.PASSWORD] = account.password
        }
    }

    suspend fun clearPasswordForAccount(studentId: String) {
        context.avnDataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_ACCOUNTS]?.let {
                runCatching { json.decodeFromString<List<SavedAccount>>(it) }.getOrElse { emptyList() }
            } ?: emptyList()
            val updated = current.map {
                if (it.studentId == studentId) it.copy(password = "") else it
            }
            prefs[Keys.SAVED_ACCOUNTS] = json.encodeToString(updated)
            if (prefs[Keys.ACTIVE_ACCOUNT_ID] == studentId) {
                prefs.remove(Keys.ACTIVE_ACCOUNT_ID)
                prefs.remove(Keys.STUDENT_ID)
                prefs.remove(Keys.PASSWORD)
            }
        }
    }

    suspend fun removeAccount(studentId: String) {
        context.avnDataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_ACCOUNTS]?.let {
                runCatching { json.decodeFromString<List<SavedAccount>>(it) }.getOrElse { emptyList() }
            } ?: emptyList()
            val updated = current.filterNot { it.studentId == studentId }
            prefs[Keys.SAVED_ACCOUNTS] = json.encodeToString(updated)
            prefs.remove(stringPreferencesKey("cached_data_$studentId"))
            prefs.remove(stringPreferencesKey("mark_notifications_$studentId"))
            if (prefs[Keys.ACTIVE_ACCOUNT_ID] == studentId) {
                prefs.remove(Keys.ACTIVE_ACCOUNT_ID)
                prefs.remove(Keys.STUDENT_ID)
                prefs.remove(Keys.PASSWORD)
            }
        }
    }

    suspend fun getCachedDashboardFor(studentId: String): AvnDashboardData? {
        val raw = context.avnDataStore.data.first()[stringPreferencesKey("cached_data_$studentId")]
            ?: return getCachedDashboard()
        return runCatching { json.decodeFromString<AvnDashboardData>(raw) }.getOrNull()
    }

    suspend fun saveCachedDashboardFor(studentId: String, data: AvnDashboardData) {
        context.avnDataStore.edit { prefs ->
            val encoded = json.encodeToString(data)
            prefs[Keys.CACHED_DATA] = encoded
            if (studentId.isNotBlank()) {
                prefs[stringPreferencesKey("cached_data_$studentId")] = encoded
            }
        }
    }

    suspend fun getMarkSnapshot(studentId: String, semKey: String): Map<String, String>? {
        val raw = context.avnDataStore.data.first()[stringPreferencesKey("mark_snapshot_${studentId}_$semKey")]
            ?: return null
        return runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrNull()
    }

    suspend fun saveMarkSnapshot(studentId: String, semKey: String, snapshot: Map<String, String>) {
        if (studentId.isBlank()) return
        context.avnDataStore.edit { prefs ->
            prefs[stringPreferencesKey("mark_snapshot_${studentId}_$semKey")] = json.encodeToString(snapshot)
        }
    }

    suspend fun getMarkNotifications(studentId: String): List<MarkNotification> {
        if (studentId.isBlank()) return emptyList()
        val raw = context.avnDataStore.data.first()[stringPreferencesKey("mark_notifications_$studentId")]
            ?: return emptyList()
        return runCatching { json.decodeFromString<List<MarkNotification>>(raw) }.getOrElse { emptyList() }
    }

    suspend fun saveMarkNotifications(studentId: String, list: List<MarkNotification>) {
        if (studentId.isBlank()) return
        context.avnDataStore.edit { prefs ->
            prefs[stringPreferencesKey("mark_notifications_$studentId")] = json.encodeToString(list)
        }
    }

    suspend fun isMarkAlertsEnabled(): Boolean {
        return context.avnDataStore.data.first()[Keys.MARK_ALERTS_ENABLED] ?: false
    }

    suspend fun setMarkAlertsEnabled(enabled: Boolean) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.MARK_ALERTS_ENABLED] = enabled
        }
    }

    suspend fun isWidgetOpenAppEnabled(): Boolean {
        return context.avnDataStore.data.first()[Keys.WIDGET_OPEN_APP] ?: true
    }

    suspend fun setWidgetOpenAppEnabled(enabled: Boolean) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.WIDGET_OPEN_APP] = enabled
        }
    }

    suspend fun getWidgetScheduleDays(): Int {
        return (context.avnDataStore.data.first()[Keys.WIDGET_SCHEDULE_DAYS] ?: 3).coerceIn(1, 7)
    }

    suspend fun setWidgetScheduleDays(days: Int) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.WIDGET_SCHEDULE_DAYS] = days.coerceIn(1, 7)
        }
    }

    suspend fun getWidgetMarkSubjects(): List<String> {
        val raw = context.avnDataStore.data.first()[Keys.WIDGET_MARK_SUBJECTS] ?: return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrElse { emptyList() }
    }

    suspend fun saveWidgetMarkSubjects(subjects: List<String>) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.WIDGET_MARK_SUBJECTS] = json.encodeToString(subjects)
        }
    }

    suspend fun getCachedScheduleLessons(): List<ScheduleLesson> {
        val raw = context.avnDataStore.data.first()[Keys.CACHED_SCHEDULE_LESSONS] ?: return emptyList()
        return runCatching { json.decodeFromString<List<ScheduleLesson>>(raw) }.getOrElse { emptyList() }
    }

    suspend fun saveCachedScheduleLessons(lessons: List<ScheduleLesson>) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.CACHED_SCHEDULE_LESSONS] = json.encodeToString(lessons)
        }
    }

    suspend fun getCachedWidgetMarks(): List<WidgetMarkItem> {
        val raw = context.avnDataStore.data.first()[Keys.CACHED_WIDGET_MARKS] ?: return emptyList()
        return runCatching { json.decodeFromString<List<WidgetMarkItem>>(raw) }.getOrElse { emptyList() }
    }

    suspend fun saveCachedWidgetMarks(items: List<WidgetMarkItem>) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.CACHED_WIDGET_MARKS] = json.encodeToString(items)
        }
    }

    suspend fun isLiveTranslateEnabled(): Boolean {
        return context.avnDataStore.data.first()[Keys.LIVE_TRANSLATE_ENABLED] ?: false
    }

    suspend fun setLiveTranslateEnabled(enabled: Boolean) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.LIVE_TRANSLATE_ENABLED] = enabled
        }
    }

    suspend fun getLiveTranslateCache(): Map<String, String> {
        val raw = context.avnDataStore.data.first()[Keys.LIVE_TRANSLATE_CACHE] ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrElse { emptyMap() }
    }

    suspend fun saveLiveTranslateCache(cache: Map<String, String>) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.LIVE_TRANSLATE_CACHE] = json.encodeToString(cache)
        }
    }

    suspend fun isMaterialYouEnabled(): Boolean {
        return context.avnDataStore.data.first()[Keys.MATERIAL_YOU_ENABLED] ?: false
    }

    suspend fun setMaterialYouEnabled(enabled: Boolean) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.MATERIAL_YOU_ENABLED] = enabled
        }
    }

    suspend fun isWidgetMaterialYouEnabled(): Boolean {
        return context.avnDataStore.data.first()[Keys.WIDGET_MATERIAL_YOU] ?: false
    }

    suspend fun setWidgetMaterialYouEnabled(enabled: Boolean) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.WIDGET_MATERIAL_YOU] = enabled
        }
    }

    suspend fun isBlurEnabled(): Boolean {
        val saved = context.avnDataStore.data.first()[Keys.BLUR_ENABLED]
        if (saved != null) return saved
        return !isLowEndDevice()
    }

    private fun isLowEndDevice(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am?.isLowRamDevice == true) return true
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val fourGb = 4L * 1024L * 1024L * 1024L
        if (memInfo.totalMem in 1L..fourGb) return true
        if (Runtime.getRuntime().availableProcessors() <= 4) return true
        return false
    }

    suspend fun setBlurEnabled(enabled: Boolean) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.BLUR_ENABLED] = enabled
        }
    }

    suspend fun isNextClassAlertsEnabled(): Boolean {
        return context.avnDataStore.data.first()[Keys.NEXT_CLASS_ALERTS_ENABLED] ?: false
    }

    suspend fun setNextClassAlertsEnabled(enabled: Boolean) {
        context.avnDataStore.edit { prefs ->
            prefs[Keys.NEXT_CLASS_ALERTS_ENABLED] = enabled
        }
    }
}
