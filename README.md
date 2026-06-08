---
title: Ops Queue — Lifecycle and Task Schema
tags: [ops, queue, schema]
---

# Ops Queue

The `ops/queue/` directory holds every piece of work in flight on this site.
Each subfolder is a **state**; each markdown file is a **task**. Queue
processing moves tasks between folders as they progress.

As of 2026-06-02 the queue runs a **single-loop, inline model**: one Claude
session refines and works each task itself — no specialist-agent pipeline, no
risk tiers, no multi-folder hand-off. See `.claude/commands/process-queue.md`
for the loop and `_meta/SPEC.md` for background.

> [!NOTE] `ops/queue/` is **gitignored** — task files are working state, not
> commits. Only the actual code/content a task produces gets committed.

## States

Three states, one folder each:

| State | Folder | Means |
|---|---|---|
| `inbox` | `ops/queue/inbox/` | Filed, not yet worked. |
| `blocked` | `ops/queue/blocked/` | Needs Peter — a question for him, or it can't proceed. |
| `completed` | `ops/queue/completed/` | Done. Kept as history. |

`-> <state>` means: move the file into that folder, set `status:` to match, and
bump `updated:`.

```
inbox  →  (refine + work)  →  completed
   ↑                            
   └──  blocked  (needs Peter; returns to inbox when he replies)
```

## Task file format

**Filename** is `<id>.md` by default, where `<id>` is `YYYY-MM-DD-NNN`
(sequence within a day). Peter may rename a file to something friendlier (e.g.
`stds-010.md`) — that's fine: processing keys on the **frontmatter `id`**, not
the filename. One caveat: don't rename items filed **today** in a way that
drops the date prefix — `/propose` derives the next sequence number by globbing
`<today>-*.md`, so a same-day rename can cause a duplicate id. Older items can
be renamed freely.

```markdown
---
id: 2026-06-02-001
title: One-line summary
created: 2026-06-02T14:00:00Z
updated: 2026-06-02T14:00:00Z
type: task | question        # question = Peter wants an answer, not a change
status: inbox                # mirrors the folder; updated on every move
branch: feat/foo             # branch the task's changes land on; blank for questions
override: false              # set true to force a task past the "does this make sense?" gate
---

## raw prompt

Peter's prompt, verbatim. Never edited or condensed.

## refined

Claude's clear restatement of the goal, with detail added. Written during the
inbox pass. Peter's answers from `## from peter` are folded in here.

## execution plan

The steps Claude will run. May be blank for questions or trivial tasks.

## from claude

**The only section Peter reads.** Questions for Peter, answers to his
questions, the final resolution note, or the reason a task is blocked.

## from peter

Peter's reply to the latest `## from claude`. The `from claude` / `from peter`
pair may repeat as a back-and-forth — append new rounds, never overwrite.
```

## The loop (summary)

One pass of `/process-queue`:

1. **blocked → inbox:** any blocked task whose latest `## from peter` reply comes
   after the latest `## from claude` round goes back to `inbox`.
2. **drain inbox:** for each task — refine it; fold in Peter's answers; if it
   needs clarification or is a pure `question`, answer/ask in `## from claude` and
   `-> blocked`; if it doesn't make sense and `override` isn't true, explain and
   `-> blocked`; otherwise plan, do the work inline, then `-> completed` (or
   `-> blocked` if stuck).

Repeat until a full pass changes nothing. **One task at a time** against the git
tree. Every `-> blocked` rings a beep (`[console]::beep(800,400)`).

## Folder conventions

- `completed/` is kept indefinitely as an audit trail.
- Always update `status:` and `updated:` when moving a file.
- End-of-wave summaries are appended to `ops/digest/YYYY-MM-DD.md`.

## Quick start (for Peter)

Drop a request in:

```
/propose "Add a comment-count badge to forum topic rows on the listing page"
```

…or drop a `.md` file straight into `ops/queue/inbox/` using the frontmatter
above.

Run the system:

```
/loop 20m /run-schedule
```

That one command starts both paths in one session:

- **Path A (scheduled tasks)** — polls `ops/schedule.md` every 20 min.
- **Path B (queue processing)** — `/run-schedule` arms a Monitor on `ops/wakeup`;
  `/propose` touches that file, the Monitor fires `/process-queue`, the queue
  drains.

To drain the queue once manually: run `/process-queue` directly.
