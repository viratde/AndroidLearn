# Activity Lifecycle — Complete Notes

> All sequences below were observed first-hand (API 36 device, 2026-07-04) via
> `BaseActivity` logging every callback as `<Activity>@<hash> [task=<id>] <callback>`
> under the `ACTIVITY_LIFECYCLE` Logcat tag.

## 1. The mental model: three nested rings

```mermaid
stateDiagram-v2
    [*] --> Created : onCreate
    Created --> Started : onStart
    Started --> Resumed : onResume
    Resumed --> Started : onPause
    Started --> Created : onStop
    Created --> [*] : onDestroy
    Created --> Started : onRestart → onStart
```

**created** (exists in memory) ⊃ **started** (visible) ⊃ **resumed** (interactive, foreground).
Every callback is a crossing of one ring boundary. Any scenario question ("what happens
when X?") reduces to: *which rings did I leave, which did I re-enter?*

- Visible lifetime: `onStart` → `onStop`
- Foreground lifetime: `onResume` → `onPause`
- Paired guarantees: `onCreate/onDestroy`, `onStart/onStop`, `onResume/onPause`
  (destroy pair NOT guaranteed on process death — see §6)

## 2. Observed sequences

### Fresh launch
```
onCreate(null) → onStart → onPostCreate → onResume → onPostResume → onTopResumedActivityChanged(true)
```
- `onPostCreate` fires AFTER `onStart` (and after `onRestoreInstanceState` when there is one).
  Despite the name it means "creation **and restoration** fully complete" — that's why
  `ActionBarDrawerToggle.syncState()` lives there. App code rarely overrides it.
- Whole sequence ≈ 50 ms on the main thread. Heavy `onCreate` work directly delays first frame.

### Rotation / configuration change (destroy + recreate, same process)
```
onTopResumed(false) → onPause → onStop → onSaveInstanceState → onDestroy
→ onCreate(bundle≠null) → onStart → onRestoreInstanceState → onPostCreate → onResume → ...
```
- `onSaveInstanceState` is AFTER `onStop` on API 28+ (before it on older versions).
- Same PID throughout → the *instance* died, the *process* lived. `ViewModel` survives
  this; plain fields don't; the Bundle survives both this AND process death.

### What the system auto-saves in the Bundle (observed contents)
| Key | What it is |
|---|---|
| `android:viewHierarchyState` | every View **with an android:id** saves itself (EditText text, scroll positions). No id → no save. |
| `androidx.lifecycle.BundlableSavedStateRegistry.key` | Jetpack `SavedStateRegistry` — how `SavedStateHandle` and Compose `rememberSaveable` plug into the same mechanism |
| `android:fragments` | FragmentManager saves its whole back stack — why re-adding fragments in `onCreate` without `savedInstanceState == null` check duplicates them |

### Launching B over A (same task)
```
A.onPause → B.onCreate → B.onStart → B.onResume → A.onStop → A.onSaveInstanceState
```
A stops only AFTER B is fully resumed. `onPause` must be fast — B can't start until it returns.

### Back press (same task)
```
B.onPause → A.onRestart → A.onStart → A.onResume → B.onStop → B.onDestroy
```
- NO `onSaveInstanceState` for B: Back = the user discarding the screen; nothing to save.
- B's destroy is deferred (~500 ms after A resumed) — corpse cleanup is low priority.

### Cross-task Back (task boundary) — ordering flip!
```
A.onRestart → A.onStart   ← revealed activity becomes visible FIRST
B.onPause                  ← then the departing one pauses
A.onResume                 ← resume still waits for the pause
B.onStop → B.onDestroy
```
The system brings the underlying task to visible early (transition animation /
predictive back needs content behind). See §5 for what is and isn't guaranteed.

## 3. When is onSaveInstanceState called?

Only when the system might destroy something **the user expects to come back to**:

| Scenario | Saved? |
|---|---|
| Covered by another activity | ✅ after `onStop` |
| Home press | ✅ |
| Config change (rotation) | ✅ |
| Back press / `finish()` | ❌ |
| Clear-top eviction (singleTask launch destroys activities above) | ❌ |
| Reuse-in-place via `onNewIntent` | ❌ (never at risk) |

## 4. onNewIntent — the complete story

- **Guarantee:** delivered while NOT resumed, always before the following `onResume`.
- **Path varies** (both observed):
  - was resumed on top → `onPause → onNewIntent → onResume`
  - was stopped in the stack → `onRestart → onStart → onNewIntent → onResume`
- `getIntent()` still returns the ORIGINAL intent — call `setIntent(intent)` yourself.
- If the process died meanwhile, there is no instance to deliver to: the activity is
  recreated via `onCreate` with the new intent, `onNewIntent` never fires.
  → handle intents in BOTH `onCreate` and `onNewIntent`:

```kotlin
override fun onCreate(savedInstanceState: Bundle?) { ...; handleIntent(intent) }
override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIntent(intent)
}
```
- API 35+: framework calls `onNewIntent(Intent, ComponentCaller)`; its default impl
  calls the 1-arg one. `caller` identifies who sent the intent (security checks on
  exported activities).

## 5. Guarantees vs. accidents (cross-activity ordering)

The framework guarantees **states**, not a global callback order:

1. At most ONE resumed activity (per display); the previous top must `onPause`
   before the next `onResume`. (Held in every log we captured.)
2. `onNewIntent` before `onResume`, never while resumed.
3. State is saved before an activity becomes safely-killable (`onStop` on 28+).

NOT guaranteed: `onStart` ordering between activities (two visible at once is normal
during transitions — the cross-task Back log showed reveal-before-pause), destroy
timing (deferred), `onDestroy` at all (process death).

## 6. Process death

- System kills backgrounded processes with **no callbacks** — `onDestroy` never runs.
  Persist data by `onStop` at the latest.
- The saved Bundle lives in **system_server**, so it survives your process:
  `adb shell am kill <pkg>` → reopen → new PID but `savedInstanceState != null`.
- Test tools: "Don't keep activities" in dev options, or `am kill`.

### State-saving hierarchy (the interview answer)
| Mechanism | Config change | Process death | Reboot | For |
|---|---|---|---|---|
| `onSaveInstanceState` Bundle / `SavedStateHandle` / `rememberSaveable` | ✅ | ✅ | ❌ | small UI state |
| `ViewModel` | ✅ | ❌ | ❌ | session data, network results |
| Room / DataStore | ✅ | ✅ | ✅ | real data (source of truth) |

Use all three together.

## 7. The PersistableBundle callbacks (and the AOSP bug we found)

`onCreate/onSaveInstanceState/onRestoreInstanceState/onPostCreate(Bundle, PersistableBundle)`
fire only with `android:persistableMode="persistAcrossReboots"`. The PersistableBundle
(primitives/Strings only) is written to disk and redelivered when the task is restored
from Recents after a reboot. Capture happens on every normal save; delivery only on
post-reboot restore.

**Broken since Android 15** (still broken in 16/master): the launch transaction
`LaunchActivityItem` copies the ActivityInfo — `mInfo = new ActivityInfo(info)` — and
the copy constructor **omits `persistableMode`**, so `ActivityClientRecord.isPersistable()`
is always false and the two-arg callbacks never fire. We proved it:
`packageManager.getActivityInfo(...)` returned mode=2 while the launched activity's
`mActivityInfo` had 0. Draft bug report: `persistableMode-bug-report.md`.
Practical takeaway: never rely on PersistableBundle — use the §6 hierarchy.

## 8. Misc facts with receipts

- Android 12+: Back on a ROOT LAUNCHER activity moves the task to background
  (no destroy). A non-launcher task root DOES get destroyed on Back (observed).
- `onTopResumedActivityChanged` (API 29+): fires after resume / before pause;
  in multi-window several activities can be resumed but only one is "top".
- A Dialog shown by the same activity: NO lifecycle callbacks. A transparent
  activity on top: `onPause` only (still visible → no `onStop`).
- Everything runs on the main thread — all our logs show one tid.
- Modern lifecycle handling: `repeatOnLifecycle(Lifecycle.State.STARTED)` to collect
  flows only while visible; `LifecycleObserver` for lifecycle-aware components.

## Related docs
- [Launch modes](02-launch-modes.md)
- [taskAffinity](03-task-affinity.md)
- [The launch pipeline — how the system actually decides](04-launch-pipeline.md)
