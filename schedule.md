---
title: Agent Operations Schedule
tags: [ops, schedule]
last_updated: 2026-06-06
---

# Schedule

`/run-schedule` polls this file (every 20 minutes via its ScheduleWakeup
self-loop). **It does not do the work itself** — for each item that's due it
*proposes a queue task* (a normal `ops/queue/inbox/` item whose raw prompt is
the `command:` text below) and `/process-queue` does the work inline.

## How it works (simplified 2026-06-06)

- **Due** = `last_run: never`, or `now - last_run >= cadence`.
- When due, `/run-schedule` writes an inbox task, records `running_task:` +
  `running_since:` in the block below, and touches `ops/wakeup` so the
  queue-watcher Monitor fires.
- While `running_task:` is set the item can't be re-proposed.
- When that task reaches `ops/queue/completed/`, the next poll sets
  `last_run:` to now and clears the marker.
- **Stale rule**: if `running_since:` is more than **1 day** old, the run is
  assumed dead (never completed, never will) — the marker is cleared and the
  item simply becomes eligible again at its next due time.
- `ops/PAUSED` skips resolving/proposing (Monitor still armed);
  `ops/PAUSED-ALL` pauses everything.

## Field reference

| Field | Purpose | Example |
|---|---|---|
| `cadence:` | How often to run. Plain duration. | `24h`, `7d`, `30d` |
| `cron:` | Optional canonical form, auto-derived once. | `0 0 * * *` |
| `command:` | Plain-language instruction — becomes the proposed task's raw prompt. | `Run the daily news sweep…` |
| `last_run:` | ISO timestamp of last **completed** run, or `never`. | `2026-06-04T11:45:40Z` |
| `running_task:` | Queue-task id currently in flight for this item (absent when idle). | `2026-06-07-002` |
| `running_since:` | When that task was proposed (absent when idle). | `2026-06-07T00:00:10Z` |
| `enabled:` | `true` / `false` | `true` |

## Tasks

### news-curator

- **cadence**: 24h
- **cron**: 0 0 * * *
- **command**: Run the daily news sweep: discover fresh men's sexual-health news from the last 7 days (allowlist sources only, per docs/website/sources.md), draft entries per style guide Part 5, verify full traceability to the source, and publish those that pass to content/news/. Anything that can't be honestly sourced gets dropped with a note.
- **last_run**: 2026-06-04T11:45:40Z
- **enabled**: true

### frontend-sentry

- **cadence**: 24h
- **cron**: 0 0 * * *
- **command**: Run the production smoke test against https://sexualhealthformen.com — walk every route, exercise login and forum CRUD with the monitoring account, and file a queue item (with screenshot under ops/sentry-screenshots/) for any regression found. If everything is green, just note it in the digest.
- **last_run**: 2026-06-04T11:45:40Z
- **enabled**: true

### style-editor

- **cadence**: 7d
- **cron**: 0 0 */7 * *
- **command**: Weekly style audit: pick 5 random blog/topic markdown pages and check them against docs/website/style-guide.md. Fix clear, low-risk violations directly (one branch, normal review); park anything judgment-heavy as a blocked item for Peter.
- **last_run**: 2026-06-04T12:39:40Z
- **enabled**: true

### fact-checker

- **cadence**: 7d
- **cron**: 0 0 */7 * *
- **command**: Weekly fact check: pick 3 random blog/topic pages, verify factual claims and footnote URLs against Tier 1 sources (docs/website/sources.md). Repair dead links and add missing citations directly; park contested claims as blocked items.
- **last_run**: 2026-06-04T12:42:10Z
- **enabled**: true

### topic-curator

- **cadence**: 30d
- **cron**: 0 0 1 * *
- **command**: Monthly topic-coverage review: assess whether any health/wellness topic should be added, merged, or removed (be conservative — most months the answer is "no change"). Any proposal goes to blocked/ for Peter with evidence; never change the topic list without his sign-off.
- **last_run**: 2026-05-21T00:00:00Z
- **enabled**: true

### digest-end-of-day

- **cadence**: 24h
- **cron**: 0 0 * * *
- **command**: Ensure today's ops/digest/YYYY-MM-DD.md exists; if not, create it with the current queue counts. (Trivial housekeeping — completes immediately.)
- **last_run**: 2026-06-04T11:45:40Z
- **enabled**: true

### refresh-claude-md

- **cadence**: 24h
- **cron**: 0 0 * * *
- **command**: Refresh CLAUDE.md to keep it current with the codebase — the equivalent of running /init, but UPDATE in place, never recreate from scratch. Re-derive the architecture/commands/structure sections from the actual repo and correct anything stale; if a regeneration step would ask to overwrite, treat that as "yes, update." MUST preserve verbatim the human-authored sections (the "## Human-added info and rules; don't delete" block and any other hand-written rules). If nothing material changed since the last run, make no commit. Normal branch + commit + merge for any real change.
- **last_run**: never
- **enabled**: true

### nightly-code-review

- **cadence**: 24h
- **cron**: 0 0 * * *
- **command**: Nightly code review. Review the last 24h of commits on main (git log since the previous run; if there are none, do nothing and complete). Run the /code-review-style pass over that diff — correctness bugs, security issues, and reuse/simplification opportunities. Write findings to ops/reviews/YYYY-MM-DD.md; for any clear, low-risk, high-confidence fix, /propose a task to apply it; leave judgment calls in the report for Peter. Parsimonious by design — do not re-review the whole codebase every night, only what changed.
- **last_run**: never
- **enabled**: true

## Adding new tasks

Append a `### task-name` block with the fields above (`cadence:` +
`command:` + `last_run: never` + `enabled: true`). `/run-schedule` picks it up
next poll. When Peter says "add X to the schedule" he means: add a block here;
he'll specify the cadence.

Write the `command:` as instructions to the queue, not as a subagent dispatch —
the queue session executes it inline.

## Manual override

To force a run now: delete the item's `running_task:`/`running_since:` lines
(if any), set `last_run: never`, and run `/run-schedule` — or just `/propose`
the command text directly yourself.

## Two-path architecture (for context)

This file drives **Path A** — time-based polling that feeds the queue. **Path
B** is the queue itself: `/propose` (or step 4 of `/run-schedule`) touches
`ops/wakeup`; the Monitor armed by `/run-schedule` fires `/process-queue`,
which drains everything to `completed/` or `blocked/`.

Single session runs both paths. Start with: `/run-schedule` (it self-loops).

See `ops/_meta/SPEC.md` for the full architecture write-up.
