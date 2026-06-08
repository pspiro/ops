> [!WARNING] **Superseded 2026-06-02** (header added 2026-06-05). This is a
> preserved session transcript describing the original multi-agent pipeline
> (six queue folders, chief-of-staff dispatch, risk tiers, `/run-chief`). The
> live system is the single-loop inline model — see `ops/README.md` and
> `.claude/commands/process-queue.md`. Kept for history; do not treat as current.

give me a 1-2 page summary of the system we created

---

## assistant — 2026-05-19T01:25:38.108Z

[content type: thinking]

---

## assistant — 2026-05-19T01:26:10.824Z

# Agent Operations System — Summary

## What it is

A self-driving operations layer for **SexualHealthForMen.com**. You drop work in via `/propose "<text>"` or by saving a markdown file. Agents triage it, build it, review it, test it, and ship it — auto-merging low-risk changes, surfacing only what truly needs a human. Scheduled jobs constantly scrape news, audit writing quality, fact-check claims, and watch the live site for breakage.

The whole thing lives in your repo as markdown files in `ops/` plus 12 agent definitions in `.claude/agents/`.

---

## The pieces

**The queue** (`ops/queue/`) is a kanban made of folders: `inbox/ → triaged/ → in-review/ → building/ → shipped/`, with `blocked/` as a parking lot for human decisions. Each work item is one markdown file with frontmatter (id, type, risk, reviewers, status). Items move between folders as state changes. Everything is diffable in git.

**The orchestrator** is the `chief-of-staff` agent — the only agent that addresses you directly. It sweeps the queue, dispatches specialists, writes a daily digest to `ops/digest/<date>.md`, and is meant to ping your phone (914-393-3732) via WhatsApp for new blockers only (wiring deferred).

**Twelve specialist agents**:

| Agent | What it does |
|---|---|
| `product-manager` | Refines vague proposals, writes acceptance criteria, pushes back on bad ideas |
| `implementer` | Writes the code on a feature branch, runs tests, pushes |
| `code-reviewer` | Reads the diff, checks scope/style/security, logs verdict |
| `qa-tester` | Runs Jest + frontend build + lint on the branch |
| `news-curator` | Daily: discovers news, drafts entries to `ops/news-drafts/`, files inbox items |
| `news-reviewer` | Reviews each draft against style guide + sourcing rules |
| `style-editor` | Weekly: audits 5 random blog/topic pages, files fix proposals |
| `fact-checker` | Weekly: audits 3 random pages, files footnote/correction proposals |
| `topic-curator` | Monthly: proposes adding/merging/deleting topics |
| `topic-reviewer` | Dispatched 3× in parallel (lenses: user-need / editorial-medical / strategic). All 3 must approve |
| `frontend-sentry` | Daily: Playwright walk of every route + auth/forum-CRUD smoke test |

**Two slash commands**:
- `/propose "<text>"` — files an inbox item, auto-classifies type and risk
- `/run-chief` — sweeps the queue, dispatches specialists, writes today's digest

---

## How a typical change flows

1. You drop a request: `/propose "Add a comment-count badge to forum rows"`
2. `/run-chief` (or the daily cron) dispatches `product-manager`. PM refines scope, writes acceptance criteria, sets risk. Either moves to `triaged/` or pushes back to `blocked/`.
3. Next sweep dispatches `implementer`. It creates `feat/2026-05-18-001-comment-count`, writes code, runs tests, pushes.
4. Item moves to `in-review/`. Chief dispatches `code-reviewer` and `qa-tester` in parallel.
5. Both verdicts logged. Next sweep:
   - **Low-risk + both approved** → chief auto-merges to `main`, item goes to `shipped/`, GitHub Actions deploys.
   - **Medium/high-risk + both approved** → item stays in `in-review/`, surfaces in your digest under "Peter needs to act."
   - **Any block** → item bounces to `triaged/` for the implementer to fix.

Other flows have similar shape: the **news pipeline** is curator-draft + reviewer-approve = 2-of-2 auto-publish; **topic changes** require a 3-agent panel plus your final yes; **content audits** (style/fact) just file low-risk inbox items that go through the normal build loop.

---

## Locked decisions (your choices)

- **Auto-merge low-stakes, PR for the rest.** Style fixes, news drafts that pass review, dead-link repairs ship without you. Features, schema, topic changes wait.
- **Two intake surfaces**: `/propose` for quick thoughts, `.md` files in `ops/queue/inbox/` for structured briefs.
- **News pipeline is 2-of-2 auto-publish**: curator + reviewer both pass → ships.
- **Daily digest file** + **WhatsApp ping only for new blockers** (silent on green days).
- **Pushback is explicit**: PM is empowered to reject bad proposals with reasoning, not just rubber-stamp.

---

## Schedule (planned, not yet registered)

| Cadence | Agent | Why |
|---|---|---|
| Daily 06:00 ET | `news-curator` | Find fresh news |
| Daily 06:15 + 14:00 | `chief-of-staff` | Sweep queue, run reviewers, ship green items |
| Daily 03:00 ET | `frontend-sentry` | Catch regressions before users do |
| Weekly Sun 07:00/07:30 | `style-editor`, `fact-checker` | Drift up writing quality over time |
| Monthly 1st 08:00 ET | `topic-curator` | High-bar coverage review |

---

## What's done vs. what's pending

**Done** — all 5 phases of construction. Twelve agents, two slash commands, the queue spine, the docs (`SPEC.md`, `TRACKER.md`, `README.md`, `SMOKE-TEST.md`).

**Not done**:
1. **The smoke test hasn't been run.** Tests 1–2 passed inline; Tests 3–5 require a Claude Code restart so the new agent files register with the dispatch system.
2. **The schedules aren't turned on.** Registration commands are in `SMOKE-TEST.md`, ready to fire after validation passes.
3. **WhatsApp wiring** in chief-of-staff is a TODO note — the system works without it, but new blockers stay only in the daily digest file until you hook it up.

**Current Phase 1 dummy item** still sits in `ops/queue/inbox/2026-05-18-001.md` as a sample artifact (the comment-count badge feature). You can keep it for the real first run or delete it.

---

## Where to find things

- **End goal + decisions**: `ops/_meta/SPEC.md`
- **Current state + decisions log**: `ops/_meta/TRACKER.md`
- **Validation runbook**: `ops/_meta/SMOKE-TEST.md`
- **Work-item schema + lifecycle**: `ops/README.md`
- **All agents**: `.claude/agents/*.md`
- **The two slash commands**: `.claude/commands/propose.md`, `run-chief.md`

Total: ~2,400 lines of markdown defining the whole system. No code added to backend or frontend. Zero production impact until you turn on schedules.
