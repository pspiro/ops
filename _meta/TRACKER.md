---
title: Agent Operations System — Tracker
tags: [ops, tracker, long-running]
status: live
last_updated: 2026-06-05
---

# Agent Operations System — Tracker

> [!NOTE] This is the **living** doc — update it every time the state of the build advances. The fixed end-goal and decisions live in [[SPEC]].

## Current phase

**Live — single-loop inline model (since 2026-06-02).** All build phases complete.
Queue work runs inline in one Claude session via `/process-queue` (three folders:
`inbox/`, `blocked/`, `completed/`). Scheduled audits run via `/run-schedule`.
The multi-agent build pipeline (PM → implementer → reviewers) is retired.

## Last step completed

2026-06-05 — docs reconciliation pass (`2026-05-30-010`): SPEC/TRACKER/SMOKE-TEST
and the readme-*.md files brought in line with the inline three-folder model;
dead "commit ops/" steps removed from `/run-schedule`.

## System inventory

**Agents** under `.claude/agents/` — 13 definitions on disk. Active for scheduled
audits: `news-curator`, `frontend-sentry`, `style-editor`, `fact-checker`,
`topic-curator`. The rest (chief-of-staff, product-manager, implementer,
code-reviewer, qa-tester, researcher, news-reviewer, topic-reviewer) are retained
as historical reference — queue work no longer dispatches them.

**3 slash commands** under `.claude/commands/`:

- `/propose "<text>"` — file an inbox item AND touch `ops/wakeup` so the queue-watcher Monitor fires
- `/run-schedule` — Path A: poll `ops/schedule.md` for due scheduled tasks; on first invocation, arms a persistent Monitor on `ops/wakeup` whose command is `/process-queue`. Self-loops via ScheduleWakeup every 20 min.
- `/process-queue` — Path B: drain the ops queue inline. Invoked by the Monitor when `ops/wakeup` changes. Loops internally until everything is in `completed/` or `blocked/`. Declares STUCK (latch + banner + beeps + WhatsApp) on Peter-only failures.

The retired `/orchestrate` command (the old single-loop entry point) was deleted 2026-05-21.

**Queue + supporting folders** under `ops/` (all gitignored):

```
ops/_meta/        SPEC.md, TRACKER.md, SMOKE-TEST.md
ops/queue/        inbox, blocked, completed
ops/news-drafts/  staging for news drafts before publication
ops/digest/       end-of-wave digests
ops/sentry-screenshots/  failed-test captures from frontend-sentry
```

## Next step

Steady state — no build work pending. Run `/loop 20m /run-schedule` to keep both
paths alive; `/process-queue` drains the queue on demand.

## Phase 1 checklist

- [x] Locked design decisions (autonomy, intake, news pipeline, reporting)
- [x] Directory tree created
- [x] `ops/_meta/SPEC.md`
- [x] `ops/_meta/TRACKER.md` (this file)
- [x] `ops/README.md` (lifecycle + schema)
- [x] `.claude/agents/chief-of-staff.md`
- [x] `.claude/commands/propose.md`
- [x] `.claude/commands/orchestrate.md`
- [x] One dummy work item in `inbox/` (2026-05-18-001)

## Phase 2 checklist

- [x] `.claude/agents/product-manager.md`
- [x] `.claude/agents/implementer.md`
- [x] `.claude/agents/code-reviewer.md`
- [x] `.claude/agents/qa-tester.md`
- [x] Chief of Staff updated with Phase 2 dispatch logic + auto-merge rule for low-risk items
- [ ] End-to-end smoke test of the dummy work item *(deferred — better tested with a smaller, real change. The dummy 2026-05-18-001 is medium-risk and would not auto-merge anyway; it's been retained as a sample artifact.)*

## Phase 3 checklist

- [x] `.claude/agents/news-curator.md`
- [x] `.claude/agents/news-reviewer.md`
- [x] `.claude/agents/style-editor.md`
- [x] `.claude/agents/fact-checker.md`
- [x] `ops/news-drafts/` staging folder
- [x] Chief of Staff updated with news-pipeline auto-publish (curator-draft + reviewer-approve = 2-of-2)
- [x] Schedule cadence documented in `SPEC.md`
- [ ] One-cycle smoke test of news-curator → news-reviewer → publish *(deferred until after Phase 5 build)*
- [ ] Register schedules via `/schedule` *(deferred until after smoke test)*

## Phase 4 checklist

- [x] `.claude/agents/topic-curator.md`
- [x] `.claude/agents/topic-reviewer.md` (single agent; lens parameter)
- [x] Chief of Staff: 3-parallel dispatch for topic-* items, 3-of-3 approve → triaged for build loop
- [x] in-review folder overloading documented (code-review vs topic-panel distinguishable by type + reviewers shape)
- [ ] Real topic proposal smoke test *(deferred — will run as part of full system smoke test in Phase 5+)*

## Phase 5 checklist

- [x] `.claude/agents/frontend-sentry.md` (Playwright MCP based)
- [x] `ops/sentry-screenshots/` folder for failure captures
- [x] `ops/_meta/SMOKE-TEST.md` runbook
- [ ] Run the smoke test end-to-end *(next session)*

## Decisions log

| Date | Decision | Why |
|---|---|---|
| 2026-05-18 | Auto-merge low-stakes, PR for medium/high | Balance velocity with safety — see SPEC §"Locked decisions" |
| 2026-05-18 | Intake via both `/propose` and `inbox/` `.md` files | Quick thoughts via slash; structured requests via file |
| 2026-05-18 | News pipeline: 2-of-2 auto-publish | Curator + reviewer both pass → ships; either fails → blocked |
| 2026-05-18 | Daily digest md file + WhatsApp for blockers only | Keep phone quiet on green days |
| 2026-05-18 | Queue is markdown in git, not a DB | Auditable, diffable, no infra to run |
| 2026-05-18 | Chief of Staff is the only Peter-facing agent | Single channel, no overlapping pings |
| 2026-05-18 | Branch naming: `<prefix>/<id>-<short-slug>` | Searchable, ties branch to work item |
| 2026-05-18 | `gh` is not installed — just push branches | Per global CLAUDE.md; no automated PRs in dispatch |
| 2026-05-18 | Failed reviews bounce to `triaged/`, not `blocked/` | Implementer reruns; only push to Peter when stuck |
| 2026-05-18 | Limit parallel builds to 2 | Working tree only has one main branch state |
| 2026-05-18 | News pipeline: draft in `ops/news-drafts/`, work item in `inbox/` | Keeps drafts separate from published; reviewer reads draft, votes on item |
| 2026-05-18 | News 2-of-2 = curator draft + reviewer approve | Curator's act of drafting is the implicit first yes |
| 2026-05-18 | style-editor and fact-checker file inbox items, don't edit | Keeps the build-loop in charge of all writes; one apply path |
| 2026-05-18 | One work item per file (style + fact) | Aggregate issues; one PR per affected file |
| 2026-05-18 | High-severity fact-check findings flagged in PM refinement, not via `risk` | Lets the PM decide whether to escalate; preserves "fact-checker only files low-risk" rule |
| 2026-05-18 | Single `topic-reviewer` agent dispatched 3x with different `lens` param | Simpler than 3 nearly-identical agents; lens is the only meaningful difference |
| 2026-05-18 | Topic panel `in-review/` overlaps code-review `in-review/` | Distinguished by `type:` and the shape of `reviewers:` — simple inspection rule |
| 2026-05-18 | After 3-of-3 panel approve, topic items go to `triaged/` not direct-to-shipped | High-risk; needs the normal build loop to make the code/content edits, and still needs Peter's final yes after the PR is ready |
| 2026-05-18 | topic-curator is monthly; expect 0–1 proposals/month | High bar by design; better to defer than to fill a quota |
| 2026-05-18 | **Restart required after agent definition changes** | The Agent tool registry is captured at session start. Any time `.claude/agents/*.md` is added or edited, restart Claude Code before `/orchestrate` will actually dispatch correctly. Discovered during initial smoke test. |
| 2026-05-19 | **Scheduling model: one `/loop /orchestrate` running locally** (not `/schedule`) | Realized `/schedule` runs on Anthropic infra with no access to local files. The whole system depends on local file access. Switched to a single self-paced loop. Trade-off: CC session must stay open; close it → loop pauses. Acceptable for now. |
| 2026-05-19 | Schedule lives in `ops/schedule.md` (declarative + state) | Human-editable. Adding a task means adding a markdown block. `last_run` is updated in place by the orchestrator. No code changes for new tasks. |
| 2026-05-19 | One unit of work per iteration | Keeps the loop responsive. Peter can interrupt anytime. Inline housekeeping (digest updates) doesn't count. |
| 2026-05-19 | Queue work beats scheduled work | Inbox/in-progress items are user-initiated or sensor-fired; they're already prioritized by definition. Scheduled tasks are background. |
| 2026-05-19 | Implementer auto-skips when working tree is dirty | Protects Peter's in-flight coding sessions. No branch checkout collisions. |
| 2026-05-19 | `ops/PAUSED` + `ops/PAUSED-ALL` as manual pause | Simpler than auto-detect. Touch a file; orchestrator honors it next iteration. |
| 2026-05-21 | **Split ops into two paths**: time-based `/run-schedule` + event-driven `/process-queue` (Monitor on `ops/wakeup`). Retired `/orchestrate`. | Single `/loop /orchestrate` model was fragile — user input cancels pending ScheduleWakeup, breaking the chain (saw this fail at 09:15 EDT on 2026-05-21). Monitor on a file is event-driven and survives user input. "One unit per iter" was also wrong for queue drains — `/process-queue` now loops internally until done. |
| 2026-05-21 | Scheduled tasks do NOT touch `ops/wakeup` | Decouples Path A from Path B. Items filed by scheduled tasks wait for the next `/propose` to be processed. Avoids cascading triggers and race conditions. |
| 2026-05-21 | `/run-schedule` arms the queue-watcher Monitor on first invocation | Lets users start the whole system with a single command (`/loop 20m /run-schedule`). The Monitor self-installs; no second command required. |
| 2026-05-21 | Natural-language schedule entries (`cadence:` or `runAt:`), with auto-derived `cron:` | Peter writes in whatever form is natural; `/run-schedule` normalizes to cron on first sight. Keeps the schedule file human-readable while giving the runtime a canonical form. |
| 2026-06-02 | **Single-loop inline queue model** — three folders (`inbox/`, `blocked/`, `completed/`), `/process-queue` does all work itself; no specialist dispatch, no risk tiers, no reviewer counts | The multi-agent pipeline added latency and hand-off failure modes (e.g. reviewer blocks dead-ending in `blocked/` with nothing for Peter to do). Inline = author and reviewer are the same pass; `blocked/` is strictly Peter-only by construction. |
| 2026-06-02 | `ops/` fully gitignored — task files, schedule state, digests are working state, never committed | Queue mutations were generating commit noise; only the code/content a task produces belongs in history. |
| 2026-06-02 | STUCK protocol — `ops/STUCK` one-way latch + banner + 3 low beeps + one WhatsApp | Peter-only failures (dirty tree, merge conflict, rejected push) must halt the whole pipeline without retry spam or repeat notifications. Only Peter deletes the latch. |
| 2026-06-02 | `ops/PAUSED` now pauses queue work too (not just scheduled tasks) | Simplified model — one flag, one meaning per file; `PAUSED-ALL` kept for symmetry. |

## Open questions (deferred)

- WhatsApp ping origin (Phase 3+)
- Daily cost cap on scheduled runs (Phase 3+)

## How to resume after interruption

1. Read [[SPEC]] for the end goal and locked decisions.
2. Read this file to see what's done and what's next.
3. Check `TaskList` for live in-session tasks.
4. The most authoritative source for what's been built is the filesystem — check `ops/`, `.claude/agents/`, `.claude/commands/` for what exists.
