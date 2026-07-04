# Interview Prep — Index

Detailed notes (each self-contained, with Mermaid diagrams and our verified logs):

1. **[Activity Lifecycle](01-activity-lifecycle.md)** — rings model, all observed
   sequences, save/restore rules, onNewIntent, process death, guarantees vs
   accidents, the persistableMode AOSP bug.
2. **[Launch Modes](02-launch-modes.md)** — all five modes verified, the matrix,
   caller-side intent flags, one-breath summary.
3. **[taskAffinity](03-task-affinity.md)** — THE rule ("passive; only read under
   NEW_TASK semantics"), complete participate/ignore lists, decision map.
4. **[Launch Pipeline](04-launch-pipeline.md)** — the actual AOSP decision logic
   (ActivityStarter / FindTaskResult), source-verified facts, debugging toolbox.

Other artifacts:
- [persistableMode bug report draft](persistableMode-bug-report.md)

## Quick-fire interview answers

- *singleTask?* "One instance per affinity-matching task; deep-searches the task,
  clear-tops everything above, delivers onNewIntent. Same-app default-affinity ⇒
  same task — it does NOT necessarily create a new task."
- *When to use each mode?* standard: 95% of screens. singleTop: notification
  targets. singleTask: app entry/deep-link roots. singleInstance: call/alarm/kiosk.
  singleInstancePerTask: document apps. Prefer intent flags for per-path behavior;
  in Compose single-Activity apps → Navigation `launchSingleTop`/`popUpTo`.
- *taskAffinity?* "Passive attribute; only consulted under NEW_TASK semantics or
  allowTaskReparenting. NEW_TASK + non-matching affinity ⇒ new task."
- *Notification deep link with correct Back?* External launches carry NEW_TASK —
  synthesize the parent stack (TaskStackBuilder / Navigation deep links).
- *Logout?* `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK` to Login.
- *Back to app home keeping the instance?* `CLEAR_TOP | SINGLE_TOP`
  (CLEAR_TOP alone recreates a standard activity).
- *onSaveInstanceState vs ViewModel vs DB?* Bundle: config change + process death,
  small. ViewModel: config change only, big. Room/DataStore: everything. Use all three.

## Not yet tested (future sessions)

- Intent flags hands-on: CLEAR_TOP (±SINGLE_TOP), CLEAR_TASK, NEW_DOCUMENT
- allowTaskReparenting, clearTaskOnLaunch, alwaysRetainTaskState, finishOnTaskLaunch
- Fragment lifecycle & viewLifecycleOwner; ViewModel + SavedStateHandle internals
