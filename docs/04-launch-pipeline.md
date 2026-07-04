# The Activity Launch Pipeline — How Android Actually Decides

> Grounded in the real AOSP source (`android16-release`):
> `services/core/java/com/android/server/wm/ActivityStarter.java` and
> `RootWindowContainer.java`. Method names and conditions below are quoted from
> the actual code, not paraphrased from blogs.

## 0. The journey of one startActivity()

```
your Activity.startActivity(intent)
  → Instrumentation.execStartActivity()            [your process]
  → Binder → ActivityTaskManagerService            [system_server]
  → ActivityStarter.executeRequest()               [all decisions happen here]
  → ClientTransaction { LaunchActivityItem | NewIntentItem | ... }
  → Binder → ActivityThread → your callbacks       [your process]
```

Everything interesting — launch mode resolution, affinity hunting, clear-top —
happens inside **system_server**, which is why task state survives your process.

## 1. The decision pipeline

```mermaid
flowchart TD
    A["executeRequest()"] --> B["<b>computeLaunchingTaskFlags()</b>
mutate the flags"]
    B --> B1["no caller activity (Service/Receiver/App ctx)?
→ force NEW_TASK (logs a warning)"]
    B --> B2["caller is singleInstance?
→ add NEW_TASK"]
    B --> B3["target is singleTask / singleInstance?
→ add NEW_TASK"]
    B1 --> C
    B2 --> C
    B3 --> C
    C["<b>deliverToCurrentTopIfNeeded()</b>
top of focused task == target component
AND (SINGLE_TOP flag OR singleTop mode)?"] -- yes --> C1["deliverNewIntent(top)
→ return START_DELIVERED_TO_TOP
(the onPause→onNewIntent→onResume sandwich)"]
    C -- no --> D["<b>resolveReusableTask()</b>
putIntoExistingTask =
(NEW_TASK && !MULTIPLE_TASK) || singleTask || singleInstance
&& mInTask == null && resultTo == null"]
    D -- "putIntoExistingTask == false" --> G
    D -- true --> E{"which search?"}
    E -- singleInstance --> E1["findActivity() — GLOBAL search,
there can be only one"]
    E -- otherwise --> E2["RootWindowContainer.findTask()
per-task matching (see §2)"]
    E1 --> F{"found?"}
    E2 --> F
    F -- yes --> F1["singleInstancePerTask extra check:
found task's ROOT == target component?
if not → treat as not found"]
    F1 --> H["<b>recycleTask() / complyActivityFlags()</b>
bring task forward;
singleTask or CLEAR_TOP → destroy everything
above the instance (no save);
deliver onNewIntent OR create on top"]
    F -- no --> G["<b>computeTargetTask()</b>
NEW_TASK → create new task
(rootAffinity = activity's affinity);
else → caller's task"]
    G --> I["ClientTransaction → LaunchActivityItem
→ your onCreate"]
    H --> I2["ClientTransaction → NewIntentItem
→ your onNewIntent"]
```

## 2. The task hunt — `RootWindowContainer.FindTaskResult.test(task)`

For every leaf task, in order:

1. **Eligibility filters** (any failure → skip task): compatible activity type;
   not a voice session; same userId; task's top activity not finishing and
   **not singleInstance** (singleInstance tasks are invisible to the hunt).
2. **Ideal match:** `task.realActivity == target component` (the task is *rooted
   in the same activity class*) and document data equal → return immediately.
3. **Affinity candidate:** `task.rootAffinity == target's taskAffinity` (non-document
   only) → remembered as a fallback candidate, but the scan keeps looking for an
   ideal match.

**Insight:** a component-rooted task always beats a mere affinity match, and
affinity matching is only the *fallback* branch of the hunt. This is why
launching the launcher activity brings "its" task forward even if other tasks
share the affinity.

## 3. Source-verified facts most developers don't know

| Fact | Where in the code |
|---|---|
| Manifest launch modes are implemented by **rewriting the flags** — singleTask/singleInstance targets get `FLAG_ACTIVITY_NEW_TASK` added by the server (we saw `flg=0x10000000` we never set) | `computeLaunchingTaskFlags()` |
| A **singleInstance caller** forces NEW_TASK onto everything it launches — that's the eviction mechanism | `computeLaunchingTaskFlags()`: `mSourceRecord.launchMode == LAUNCH_SINGLE_INSTANCE` |
| Non-activity contexts force NEW_TASK with a logged warning, they don't throw (older versions threw) | `computeLaunchingTaskFlags()` |
| **`startActivityForResult` disables task reuse** — `putIntoExistingTask &= resultTo == null`. A singleTask activity launched for-result stays in the caller's task! | `resolveReusableTask()` |
| `MULTIPLE_TASK` doesn't "create a task" itself — it just **skips the reuse hunt**, and creation falls out naturally | `resolveReusableTask()` first condition |
| singleInstancePerTask reuse requires the found task's **root** to be the same component; an affinity-matched task with a different root is rejected | `resolveReusableTask()` tail check |
| The singleTop reuse check compares the **component and userId of the top running activity only** — nothing deeper | `deliverToCurrentTopIfNeeded()` |
| The clear-top destruction happens in `complyActivityFlags` via `finishActivityInHistory` — destroyed activities get NO `onSaveInstanceState` | `complyActivityFlags()` |
| Tasks whose top activity is singleInstance are skipped by everyone else's hunt | `FindTaskResult.test()` |

## 4. Why the lifecycle interleavings look the way they do

- **Pause-first:** step one of any launch is pausing the current top — the
  server dispatches it before it finishes deciding what to do with the target.
  That's why even a same-instance singleTop delivery shows
  `onPause → onNewIntent → onResume`.
- **Reveal-before-pause across tasks:** task visibility is computed at the task
  level; a task being revealed gets its activities started early (transition /
  predictive back), independent of the departing activity's pause. Only
  `onResume` waits (one-resumed-at-a-time invariant).
- **Deferred destruction:** clear-top/back victims are destroyed ~500 ms after
  the new top resumes — user-visible latency first, cleanup later.

## 5. Debugging toolbox

```bash
# The system's actual view of every task and stack:
adb shell dumpsys activity activities | grep -E "Task id|Hist  #|affinity|topResumed"

# Watch the hunt decisions live (the ProtoLog tags shown in §2):
adb shell wm logging enable-text WM_DEBUG_TASKS && adb logcat -s WindowManager

# Simulate process death:
adb shell am kill <package>       # only while app is backgrounded
```

## Related docs
- [Lifecycle](01-activity-lifecycle.md) · [Launch modes](02-launch-modes.md) · [taskAffinity](03-task-affinity.md)
