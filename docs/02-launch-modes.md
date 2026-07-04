# Launch Modes — All Five, Verified

> Every behavior below was observed first-hand (API 36 device, 2026-07-04) with
> instance hashcodes and task ids in the logs. Where the official docs are
> misleading, that's called out explicitly.

## 0. The one-breath summary

> **standard** piles onto the caller's task; **singleTop** reuses only if it's
> literally on top; **singleTask** deep-searches the affinity-matching task,
> clear-tops everything above it, and delivers `onNewIntent` — it does NOT
> necessarily create a new task; **singleInstance** is singleTask plus solitary
> confinement — its task holds nothing else, launches get evicted;
> **singleInstancePerTask** is always a task root with per-task uniqueness, so
> `MULTIPLE_TASK`/`NEW_DOCUMENT` can legitimately spawn parallel instances.

## 1. Matrix

| Mode | Reuse check | New task? | Others allowed in its task? | Multiple instances? |
|---|---|---|---|---|
| `standard` | never | no — joins caller's task | n/a | unlimited, anywhere |
| `singleTop` | **top of task only** | no | n/a | yes (when not on top) |
| `singleTask` | whole affinity-matching task | only if no matching task exists | yes (on top of it) | no — one per affinity |
| `singleInstance` | global search | always alone | **never** | no — one, period |
| `singleInstancePerTask` (API 31+) | task roots | always a root | yes | **one per task, many tasks** |

## 2. standard

New instance every launch, pushed onto the **caller's** task — even a task whose
affinity it doesn't share (verified: our standard MainActivity joined B's
custom-affinity task). Affinity is never consulted. See
[taskAffinity doc](03-task-affinity.md), rule 1.

## 3. singleTop

```mermaid
flowchart TD
    L["startActivity → target is singleTop"] --> Q{"Is an instance of the target
the TOP activity of the focused task?"}
    Q -- yes --> R["onPause → onNewIntent → onResume
same instance, nothing created"]
    Q -- no --> N["NEW instance pushed on top
(even if one exists lower in the stack)"]
```

Observed:
- On top, relaunched → `onPause → onNewIntent → onResume`, same hash. No save
  (never at risk), no `onCreate`.
- One level down (stack `A B`, launch A) → new instance: stack `A B A`, two live
  A's with different hashes.

**Trap:** `getIntent()` is not updated by `onNewIntent` — call `setIntent()`.
Use for notification targets / search screens to avoid stacking duplicates.
Flag equivalent: `FLAG_ACTIVITY_SINGLE_TOP` (per-call).

## 4. singleTask — the most misunderstood

What actually happens (see [pipeline doc](04-launch-pipeline.md) for the code path):

1. System **auto-adds `FLAG_ACTIVITY_NEW_TASK`** (we observed `flg=0x10000000` we never set).
2. Hunts for a task matching the activity's **affinity**. Default affinity =
   appId ⇒ the current task matches ⇒ **stays in the same task**. Docs-busting
   fact verified: task id unchanged through a same-app singleTask launch.
3. If an instance exists anywhere in that task: **everything above it is
   destroyed** (straight `onStop → onDestroy`, NO `onSaveInstanceState`) and the
   surviving instance gets `onRestart → onStart → onNewIntent → onResume`.
4. Only creates a new task when no matching task exists (in practice: when you
   give it a custom `taskAffinity`).

Observed clear-top log (the money shot):
```
Main@526effe onPause
B@7184907    onRestart → onStart → onNewIntent(flg=0x10000000) → onResume
Main@526effe onStop → onDestroy          ← evicted, never saved
Main@9200023 [other task]                 ← untouched, silent
```

Use for true entry points: browser main screen, deep-link landing.

## 5. singleInstance

singleTask + the task may NEVER contain another activity.

- Launches **from** it are evicted: B(singleInstance) started MainActivity →
  Main landed in the task matching *Main's* affinity (the original Main task),
  stacked on the existing Main there. B's task stayed single forever.
- Consequence observed: **Back skips it.** History Main → B → Main₂ put Main₂ in
  Main's task; Back from Main₂ revealed Main₁ — B (chronologically the previous
  screen) was never visited. Back walks the current task, not your journey.

Use for full-screen interruptions: incoming call, alarm, kiosk.

## 6. singleInstancePerTask (API 31+)

Between singleTask and singleInstance:
- Must always be the **root** of its task (the pipeline rejects reusing a task
  where it isn't the root — see `resolveReusableTask`).
- Unlike singleInstance: other activities MAY stack on top of it in its task.
- Uniqueness is **per-task**: with `FLAG_ACTIVITY_MULTIPLE_TASK` (or
  `FLAG_ACTIVITY_NEW_DOCUMENT`) you get parallel instances in parallel tasks.

Observed: plain relaunch → singleTask-like reuse; MULTIPLE_TASK launch →
`B@7184907 [task 6110]` AND `B@6407ddc [task 6111]` alive simultaneously, two
Recents cards. With plain `singleTask` the same flags would NOT duplicate —
the stricter contract wins.

The document-app mode: browser windows, note editors, mail composers.

## 7. Caller-side flags (they negotiate with the manifest mode)

| Flag | Effect |
|---|---|
| `FLAG_ACTIVITY_NEW_TASK` | NEW_TASK semantics: affinity hunt; bring existing task forward. Mandatory from non-activity contexts |
| `FLAG_ACTIVITY_SINGLE_TOP` | per-call singleTop |
| `FLAG_ACTIVITY_CLEAR_TOP` | destroy everything above the existing target in the current task. **With a `standard` target the target itself is ALSO destroyed and recreated** — combine with SINGLE_TOP to reuse (`CLEAR_TOP or SINGLE_TOP` = "back to app home") |
| `FLAG_ACTIVITY_CLEAR_TASK` (+NEW_TASK) | nuke the whole target task first — the logout → Login pattern |
| `FLAG_ACTIVITY_MULTIPLE_TASK` | with NEW_TASK: skip task reuse, always create. Only sane with the two "document" modes |
| `FLAG_ACTIVITY_NEW_DOCUMENT` | each document its own task/Recents card |

External launches (notifications) always carry NEW_TASK → build synthetic back
stacks with `TaskStackBuilder` / Navigation deep links.

**Modern guidance:** prefer flags over manifest modes when the behavior is
per-navigation-path; in single-Activity Compose apps this becomes Navigation's
`launchSingleTop` / `popUpTo`.

## Related docs
- [Lifecycle](01-activity-lifecycle.md) · [taskAffinity](03-task-affinity.md) · [Launch pipeline](04-launch-pipeline.md)
