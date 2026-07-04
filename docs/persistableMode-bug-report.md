# Bug report draft: persistAcrossReboots broken since Android 15

File at: https://issuetracker.google.com → Create issue → Android Public Tracker → component "Framework"

---

**Title:** `android:persistableMode="persistAcrossReboots"` broken since Android 15 — ActivityInfo copy constructor drops `persistableMode` in LaunchActivityItem

**Description:**

Since Android 15, the persistable lifecycle callbacks — `onCreate(Bundle, PersistableBundle)`, `onSaveInstanceState(Bundle, PersistableBundle)`, `onRestoreInstanceState(Bundle, PersistableBundle)`, `onPostCreate(Bundle, PersistableBundle)` — are never invoked, even when the activity declares `android:persistableMode="persistAcrossReboots"` in the manifest. Only the single-argument variants are called. The same app works correctly on API 34 and below.

**Root cause (verified against AOSP source):**

1. When the system server schedules an activity launch, `LaunchActivityItem` makes a defensive copy of the `ActivityInfo`: `mInfo = new ActivityInfo(info)` (core/java/android/app/servertransaction/LaunchActivityItem.java, line 159 on android16-release; same on master). This copy was introduced in android15-release; it does not exist in android14-release or earlier.
2. `ActivityInfo(ActivityInfo orig)` copies ~28 fields but does **not** copy `persistableMode`, so the copy silently resets to the default `PERSIST_ROOT_ONLY` (0).
3. In the app process, `ActivityThread.ActivityClientRecord.isPersistable()` checks `activityInfo.persistableMode == ActivityInfo.PERSIST_ACROSS_REBOOTS`, which is now always false, so `Instrumentation` always dispatches the single-argument callbacks.

**Evidence from a debug run (API 36 emulator):** with `persistableMode="persistAcrossReboots"` installed (verified via `aapt2 dump xmltree` on the device APK: `persistableMode(0x0101042d)=2`):

- `packageManager.getActivityInfo(componentName, 0).persistableMode` → **2** (correct)
- `Activity.mActivityInfo.persistableMode` (the instance delivered via LaunchActivityItem) → **0** (wrong)

**Steps to reproduce:**
1. Create an activity with `android:persistableMode="persistAcrossReboots"` in the manifest.
2. Override both `onSaveInstanceState(Bundle)` and `onSaveInstanceState(Bundle, PersistableBundle)` with log statements.
3. Launch the activity on an API 35+ device and rotate the screen (or press Home).

**Expected:** `onSaveInstanceState(Bundle, PersistableBundle)` is called.
**Actual:** only `onSaveInstanceState(Bundle)` is called. On API 34 and below, the two-argument variant is called.

**Suggested fix:** add `persistableMode = orig.persistableMode;` to `ActivityInfo(ActivityInfo orig)`.
