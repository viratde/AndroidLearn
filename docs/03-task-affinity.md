# taskAffinity — Exactly When It Participates (and When It Doesn't)

> Verified by experiment (API 36, 2026-07-04) and against the real matching code
> in `RootWindowContainer.FindTaskResult` — see [pipeline doc](04-launch-pipeline.md).

## 1. What it is

- Every activity has an affinity string. Default = the application ID, so **all
  activities of an app want to live together** by default.
- Every task takes its affinity from its **root** activity (`Task.rootAffinity`,
  fixed at task creation, never changes afterwards — the field is literally
  commented "does not change from initial root").
- Override per-activity: `android:taskAffinity="some.other.string"`.
  Empty string `""` = no affinity — never matches any task hunt.

## 2. THE rule (memorize this sentence)

> **taskAffinity is passive. It does nothing on its own. It is only *read* when
> NEW_TASK semantics are in play — and then it decides WHICH task, while the
> launch mode decides WHETHER to reuse an instance.**

Verified both failure directions:
- custom affinity + `standard` mode + plain `startActivity()` → **stayed in the
  caller's task** (affinity never read).
- `singleTask` + default affinity → **stayed in the current task** (hunt found it).
- Only `singleTask` **+** custom affinity → new task, two Recents cards.

## 3. Decision map

```mermaid
flowchart TD
    S["startActivity(intent)"] --> F{"NEW_TASK in effect?
(explicit flag, or auto-added because:
target is singleTask / singleInstance,
caller is singleInstance,
or caller is not an activity)"}
    F -- no --> C["Affinity IGNORED.
Activity joins the CALLER's task."]
    F -- yes --> M{"MULTIPLE_TASK also set?"}
    M -- yes --> NEW["Affinity hunt SKIPPED.
Always create a new task."]
    M -- no --> H{"Hunt all tasks:
1. task rooted in the same component?  (ideal)
2. task.rootAffinity == target's affinity?  (candidate)"}
    H -- "match found" --> R["Launch into / bring forward that task.
Launch mode then decides reuse vs new instance
(singleTask: clear-top + onNewIntent)"]
    H -- "no match" --> NT["Create a NEW task;
its rootAffinity = this activity's affinity"]
```

## 4. The complete list of moments affinity is consulted

| # | Moment | What happens |
|---|---|---|
| 1 | Launch with NEW_TASK semantics (flag, or auto-added for singleTask/singleInstance targets, singleInstance callers, non-activity contexts) | The task hunt (`RootWindowContainer.findTask`) compares the target's affinity against each task's `rootAffinity` as a **fallback** — a task actually *rooted in the same component* is preferred over a mere affinity match |
| 2 | Task creation | New task's `rootAffinity` = root activity's affinity, permanently |
| 3 | `android:allowTaskReparenting="true"` | When a task comes to the foreground, background activities in other tasks whose affinity matches it can be **re-parented** into it (the docs' weather-app example) |
| 4 | Launcher icon press | It's just a NEW_TASK launch of the launcher activity → its affinity decides which existing task comes forward. Verified: with B alive in its own task, the icon brought MAIN's task forward, not B's — "the icon resumes a task, not the app" |

## 5. The complete list of moments affinity is IGNORED

- Plain `startActivity()` between activities (no NEW_TASK) — the 99% case.
- Back navigation, `finish()`, Recents swipes — task membership is fixed at launch.
- `singleTop` top-of-stack checks — component comparison only.
- With `FLAG_ACTIVITY_MULTIPLE_TASK` — hunt skipped entirely (that's its purpose).
- `startActivityForResult` — the pipeline disables task reuse when a result is
  expected (`putIntoExistingTask &= resultTo == null`), so even a singleTask
  activity launched for-result stays in the caller's task. (Source-verified gem.)

## 6. Observed proof logs (condensed)

```text
# custom affinity, standard mode, plain launch → affinity ignored:
B(affinity=other, standard)      → B  [task 6080]  == caller's task

# singleTask + custom affinity → new task born:
Main [task 6084] → B(singleTask, affinity=other) [task 6085]   two Recents cards

# standard Main launched FROM B's affinity task → joins it happily:
B [task 6097] → Main@526effe [task 6097]

# icon press with B foregrounded earlier → Main's task comes forward, B untouched
```

## 7. Practical & security notes

- Task membership is decided **per launch**, not per class — we had two
  MainActivity instances in two different-affinity tasks simultaneously.
- Don't set `taskAffinity` casually on exported activities: shared/spoofed
  affinities enabled task-hijacking phishing (StrandHogg). Android 11+
  restricts cross-app affinity joining, but the attribute is still a security
  surface.
- Legit uses: split flows into separate Recents documents (compose windows,
  call screens) — usually **together with** `singleTask`/`singleInstancePerTask`
  or `NEW_DOCUMENT`, never alone.

## Related docs
- [Lifecycle](01-activity-lifecycle.md) · [Launch modes](02-launch-modes.md) · [Launch pipeline](04-launch-pipeline.md)
