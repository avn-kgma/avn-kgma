# avn-kgma

**avn-kgma** is a fast, native Android (Kotlin + Jetpack Compose) client for the KGMA student portals (`web.kgma.kg/lmskgma`, `avn.kgma.kg/vm`, and `kgma.kg/en/student/schedule`).

---

## Features

- **Home Dashboard (`HomeScreen`):**
  - Purple-to-blue gradient student banner with name, faculty, speciality, and overall GPA.
  - Interactive **Academic Progress** bar chart — tap any subject bar to inspect its score/grade or jump straight to its Journal.
  - Semester ECTS & GPA summary table with trend indicators.
  - Tuition **Contract** & **Paid** donut charts + University Announcements.
- **Class Schedule (`ScheduleScreen`):**
  - Fetches live timetables from `kgma.kg/en/student/schedule` with **Stream / Faculty**, **Course**, and **Group** dropdowns.
  - **Today + 2 Days** view and **Week Browser** (`< Prev` / `Next >` / Calendar picker for any week).
- **Journal & Graphs (`JournalScreen`):**
  - Connects to `avn.kgma.kg/vm` using the same student credentials.
  - **By Subject** mode: cascading selectors (Year, Term, Semester, Subject, Class Type, Teacher), score trend line graph, color-coded makeup legend, and total/average summary.
  - **By Date** mode: pick any date to check marks for all classes taken on that day.
- **Finance & Academic Orders (`FinanceScreen`):**
  - Tuition contract progress bars and academic enrollment/promotion history.
- **Multi-Account, Language & Theme:**
  - Switch between multiple logged-in student accounts from the top-bar dropdown.
  - Instant **English / Русский** toggle (with full translation of KGMA subjects, modules, departments, and rooms) and **System / Light / Dark** theme selector in Profile & Settings.

---

## Building from Source

1. Open the project in **Android Studio** (JDK 17, Android SDK 34).
2. Ensure `local.properties` points to your Android SDK (`sdk.dir=...`).
3. Build the R8-optimized release APK:
   ```bash
   ./gradlew assembleRelease
   ```
   Output APK: `app/build/outputs/apk/release/app-release.apk`
