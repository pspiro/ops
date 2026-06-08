---
title: Agent Operations System — Spec
tags: [ops, spec, agents, long-running]
status: live
created: 2026-05-18
updated: 2026-06-05
---

# Agent Operations System — Spec

> [!IMPORTANT] **Revised 2026-06-02 — single-loop inline model.** The multi-agent
> build pipeline described in parts of this spec (PM → implementer → reviewers →
> chief-of-staff routing across six queue folders) was retired. Queue work now runs
> **inline** in one Claude session via `/process-queue`: three folders only
> (`inbox/`, `blocked/`, `completed/`), no specialist dispatch, no risk tiers.
> Scheduled *audit* agents (news-curator, frontend-sentry, style-editor,
> fact-checker, topic-curator) still run via `/run-schedule`. Historical sections
> below are marked as such; `ops/README.md` and
> `.claude/commands/process-queue.md` are authoritative for the current queue model.

## End goal

An operations system that keeps **SexualHealthForMen.com** growing and healthy with minimal hands-on work from Peter. Peter drops requests in via `/propose` or a markdown file in `ops/queue/inbox/`; queue processing refines, builds, and ships them inline. Scheduled jobs continuously audit content quality, fact-check claims, scrape news, and verify frontend health.

The single human-facing surface is the `## from claude` section of each task file (plus the daily digest and WhatsApp for STUCK states).

## Locked decisions (from 2026-05-18 design session)

> [!NOTE] These are the answers Peter gave during system design. Treat them as binding unless explicitly revisited.

1. **Autonomy tier**: Auto-merge low-stakes work (style fixes, news drafts that pass review, dead-link repairs). Open PRs for medium/high-stakes work (features, schema, topic add/delete/merge).
2. **Intake**: Two surfaces — `/propose "<text>"` slash command (writes to `inbox/`) **and** dropping a `.md` file directly into `ops/queue/inbox/`.
3. **News pipeline**: 2-of-2 auto-publish — news-curator drafts, news-reviewer checks against `docs/website/style-guide.md` Part 5 + Tier 1 sourcing rules in `docs/website/sources.md`; if both pass, the entry ships. If the reviewer blocks for fixable craft issues (quote accuracy, length, voice, summary char count), `news-curator` gets a revise-mode pass to address the feedback; up to `MAX_NEWS_REVISIONS = 2` revision cycles are allowed before the item escalates to `blocked/` for Peter. The curator may also decline a revision (fundamental block — off-topic, off-source, duplicate), which short-circuits to `blocked/`. Revisited 2026-05-29. *(2026-06-02: under the inline model the draft + traceability review both happen inside `/process-queue`; the Tier 1 sourcing bar is unchanged — a draft that can't be honestly sourced goes to `blocked/`.)*
4. **Status reporting**: Daily digest written to `ops/digest/YYYY-MM-DD.md`. WhatsApp message to 914 393 3732 for blockers only (silent on green days).

## Constraints

- **Production safety** (revised 2026-05-31, item `2026-05-31-001`): committing, pushing, deploying, and routine prod-DB writes (inserts, content updates, seeding) are permitted when a task requires them — Peter granted standing permission, the old "explicit ask in production" gate is retired. Still hard-banned: force-push, hook/signing bypass, and `git stash`. Still Peter-gated: irreversible/destructive prod-DB ops (DROP, TRUNCATE, bulk DELETE/UPDATE without a WHERE guard, schema-destructive migrations). Auto-merge means `main` branch + GH Actions ships — that's already the prod path. Per-item review gates still apply.
- **Style guide is canonical**: `docs/website/style-guide.md` governs all writing. Avoid words like "weakness", "embarrassment", "shame".
- **Sourcing is canonical**: `docs/website/sources.md` Tier 1 (AUA, ISSM, EAU, NIH, CDC, Mayo, Cleveland Clinic, Harvard Health) gets the highest weight on fact-checks and news selection.
- **Cost-aware**: scheduled jobs should be parsimonious. The Anthropic API key is unfunded until 2026-06-15 (see memory: project_anthropic_api_funding) — until then, all agents run inside the Claude Code subscription, not via headless API.
- **No medical advice**: educational tone only.
- **No real-time**: REST polling only; the existing site has no WebSockets.

## Architecture

### The work queue (`ops/queue/`)

Source of truth for all in-flight work. Markdown files with frontmatter, three folders (since 2026-06-02):

```
inbox/      → filed, not yet worked
blocked/    → needs Peter (a question, or it can't proceed)
completed/  → done; kept for history
```

`ops/` is **gitignored** — task files are working state, never committed. Only the
code/content a task produces gets committed. Work-item schema and lifecycle: see
`ops/README.md`.

### Chief of Staff agent *(historical)*

`.claude/agents/chief-of-staff.md` is kept as a routing-rationale reference only.
The executable brain is `/process-queue` (queue work, inline) and `/run-schedule`
(scheduled tasks). Digest writing and WhatsApp escalation now happen inside
`/process-queue` (digest at end of wave; WhatsApp only on STUCK).

### Specialist roster

Scheduled audit agents still dispatched by `/run-schedule`: `news-curator`,
`frontend-sentry`, `style-editor`, `fact-checker`, `topic-curator`. The build-loop
agents (product-manager, implementer, code-reviewer, qa-tester, researcher,
news-reviewer, topic-reviewer) are retired from queue processing — their `.md`
definitions remain under `.claude/agents/` as reference. Original phase table
*(historical)*:

| Agent | Phase | Job |
|---|---|---|
| `chief-of-staff` | 1 | Orchestration, digest, escalation |
| `product-manager` | 2 | Triage Peter's proposals; refine or push back |
| `implementer` | 2 | Write code on a feature branch |
| `code-reviewer` | 2 | Review diffs before merge |
| `qa-tester` | 2 | Browser smoke tests (links, login, forum CRUD) |
| `news-curator` | 3 | Find + draft `content/news/*.md` entries |
| `news-reviewer` | 3 | Second-pair-of-eyes for the 2-of-2 news gate |
| `style-editor` | 3 | Audit existing writing against the style guide |
| `fact-checker` | 3 | Verify claims, add footnotes from Tier 1 sources |
| `topic-curator` | 4 | Propose new / merged / deleted topics |
| `topic-reviewer` | 4 | Dispatched 3× in parallel (one per lens) for topic-* items |
| `researcher` | 2+ | Answers `type: question` items; writes `## Answer` and ships |
| `frontend-sentry` | 5 | Daily click-through tests of every link/flow |

### Review patterns *(revised 2026-06-02)*

Risk tiers and reviewer counts are retired. `/process-queue` does the work inline
and applies judgment per task: anything ambiguous, high-stakes, or that fails the
sanity check goes to `blocked/` with a `## from claude` note for Peter.
**Peter-only** remains: irreversible/destructive production DB ops (DROP, TRUNCATE,
unguarded bulk DELETE/UPDATE, schema-destructive migrations). Routine prod writes
and the `main` deploy path do not require a Peter sign-off (revised 2026-05-31).

### Scheduling — two paths, one session

> [!IMPORTANT] **Revised 2026-05-21**: The single `/loop /orchestrate` model was retired. The combined loop conflated time-based scheduled polling with event-driven queue processing, made the loop fragile (user input cancels pending wakeups), and forced "one unit per iteration" pacing on what is naturally batch work.
>
> Replaced with two independent paths running inside **one** Claude session.

**Path A — Scheduled tasks (time-based polling)** — runs via a single
`/run-schedule` invocation (it self-loops every 20 min via ScheduleWakeup).

*(Revised 2026-06-06, item `2026-06-06-002`.)* `/run-schedule` reads
`ops/schedule.md` and, for each due item, **proposes a queue task** (standard
inbox file whose raw prompt is the item's `command:` text) and touches
`ops/wakeup` — `/process-queue` then does the work inline. The schedule block
tracks `running_task:`/`running_since:` so an in-flight item is never
re-proposed; when the task lands in `completed/`, the next poll sets
`last_run:` and clears the marker. A marker older than **1 day** is assumed
dead and cleared (the item retries at its next due time). The scheduler never
dispatches subagents and never does the work itself.

**Path B — Queue processing (self-perpetuating; Monitor is a latency optimization)**:

- `/propose` writes a new inbox item AND touches `ops/wakeup`.
- On the FIRST invocation of `/run-schedule` in a session, that command arms a persistent Monitor on `ops/wakeup` whose command is `/process-queue` — a **low-latency trigger** so a wave starts seconds after a `/propose`.
- When invoked, `/process-queue` drains the queue: every item ends up in `completed/` or `blocked/`. It does NOT stop after one unit — it loops internally until no item can move further.
- **`/process-queue` re-arms itself** (revised 2026-06-07, item `2026-06-06-016`): every wave ends with its own 20-minute `ScheduleWakeup → /process-queue`, so the queue keeps getting swept **without** depending on `/run-schedule` or `/loop`. This is the backstop for items proposed while a prior wave held `ops/queue.lock` (whose Monitor fire was skipped) — they're picked up on the next self-sweep within 20 minutes.

**Schedule format** — `ops/schedule.md`. Each task block uses `cadence:`
(frequency), an optional auto-derived `cron:`, a plain-language `command:`
(the proposed task's raw prompt), `last_run:`, and the in-flight markers
`running_task:`/`running_since:`. See `ops/schedule.md` for the full field
reference. *(The old "scheduled tasks never touch `ops/wakeup`" rule was
retired 2026-06-06 — proposing a task and waking the queue is now exactly the
point.)*

### Pausing

| File | Effect |
|---|---|
| `ops/PAUSED` | Skip scheduled-task dispatches **and** queue processing (`/process-queue` logs to the digest and returns). The Monitor stays armed. |
| `ops/PAUSED-ALL` | Skip everything. Both Path A and Path B return immediately while this file exists. |
| `ops/STUCK` | One-way latch written by `/process-queue` when only Peter can fix something (merge conflict, rejected push). Queue processing refuses to run until Peter deletes it. |

Touch the file to pause; delete to resume. A dirty working tree at queue start (or checkout) is **not** a halt: the changes are committed to a `wip/<timestamp>` branch (never stashed, never discarded, never committed to `main`), noted in the digest, and processing continues (revised 2026-06-05, item `2026-06-04-006`).

### Constraints of the model

- **CC session must stay open.** Close Claude Code or sleep your machine → both paths pause. Reopen and `/loop 20m /run-schedule` again to resume.
- **One session per project.** Don't run two ops sessions on the same repo — they'd race on queue mutations.
- **User input cancels pending wakeups.** Dynamic-mode `/loop` discards its pending wakeup when a non-loop prompt comes in. The Monitor on `ops/wakeup` is more robust — it fires from file events, not from a queued ScheduleWakeup deadline. (Lesson from the 2026-05-21 outage: the old single-loop chain broke at 09:15 EDT when an unrelated user prompt arrived.)
- **API cost.** With a 20-minute schedule poll and event-driven queue processing, expect 70–100+ model invocations per day at steady state. Bursts when `/process-queue` drains a backed-up queue can be larger.
- **Latency.** From `/propose` to `/process-queue` running: bounded by Monitor responsiveness (effectively real-time on file mtime change). From a scheduled task being due to it firing: bounded by the 20-minute poll cadence.

## Phases — all complete

- [x] **Phase 0** — Design session, decisions locked.
- [x] **Phase 1 — Spine** — queue tree, README, SPEC/TRACKER, chief-of-staff, `/propose`.
- [x] **Phase 2 — Build loop** — PM, implementer, code-reviewer, qa-tester agents.
- [x] **Phase 3 — Content agents** — news-curator/reviewer, style-editor, fact-checker + schedules.
- [x] **Phase 4 — Topic curation** — topic-curator + 3-lens review panel.
- [x] **Phase 5 — Frontend health** — frontend-sentry daily Playwright walk.
- [x] **2026-05-21 rearchitecture** — two-path model (`/run-schedule` + Monitor-fired `/process-queue`); `/orchestrate` retired.
- [x] **2026-06-02 simplification** — inline single-loop queue model; three folders; build-loop agents retired.

## Open questions

- ~~Where does the WhatsApp ping originate?~~ Resolved: from inside `/process-queue` (STUCK protocol) via the WhatsApp MCP.
- Cost cap per day on scheduled runs — still open, low priority while running inside the CC subscription.

## Cross-references

- Current state and next step: see [[TRACKER]]
- Work-item schema and queue lifecycle: see [[../README]] (i.e. `ops/README.md`)
- Style guide: `docs/website/style-guide.md`
- Sources tier list: `docs/website/sources.md`
