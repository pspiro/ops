---
title: Agent Ops System — End-to-End Smoke Test
tags: [ops, smoke-test, runbook]
---

# Smoke Test — Agent Ops System

> [!WARNING] **Superseded 2026-06-02.** This runbook validates the retired
> multi-agent build pipeline (PM → implementer → reviewers, six queue folders,
> risk tiers, auto-merge gates). The system it tests no longer exists: queue work
> now runs inline via `/process-queue` against three folders (`inbox/`,
> `blocked/`, `completed/`), and `ops/` is gitignored (the `git rm` cleanup steps
> below would fail). Kept as a historical record of the Phase 1–5 validation
> plan. To sanity-check the **current** system: run `/propose "<trivial ask>"`,
> confirm the Monitor fires `/process-queue`, and watch the item land in
> `completed/` (or `blocked/` with a `## from claude` note).

Run this **once** before turning on the scheduled cron jobs. It verifies every link in the chain works.

The test is deliberately small (a one-line copy fix) so the auto-merge path can be exercised without risk.

> [!IMPORTANT] **2026-05-21 update**: the entry point changed. References to `/process-queue` below now map to `/process-queue` (the queue-routing brain). Wherever a test step says "run `/process-queue`", run `/process-queue` instead. The behavior tested (dispatching specialists, finalizing items, writing the digest) is the same.

## Pre-flight

1. Pull main: `git pull origin main`
2. Verify no uncommitted changes outside `ops/`: `git status`
3. Verify all Phase 1-5 artifacts exist:

```bash
ls .claude/agents/        # expect 13 .md files (chief-of-staff + 12 specialists incl. researcher)
ls ops/queue/             # expect 6 folders
ls ops/_meta/             # SPEC.md, TRACKER.md, SMOKE-TEST.md
```

## Test 1 — Manual /propose round-trip

**Goal**: confirm `/propose` writes correctly and creates a usable inbox item.

1. Run: `/propose "smoke-test — add a period to the end of the homepage subhead if it's missing"`
2. Expected: a new file `ops/queue/inbox/<today>-<NNN>.md` with:
   - `type: content` (inferred from "add a period")
   - `risk: low`
   - `auto_merge_ok: true`
   - `reviewers_required: 1`
3. Open the file and verify the frontmatter + Description match expectations.

If anything's wrong, fix `.claude/commands/propose.md` and try again.

## Test 2 — Chief of Staff sweep with no specialists actually running

**Goal**: confirm Chief of Staff reads queue, classifies, writes a digest, doesn't crash.

1. Run: `/process-queue`
2. Expected:
   - It reads `ops/_meta/SPEC.md`, `TRACKER.md`, `ops/README.md`
   - It inventories `inbox/` (1+ items from Test 1, plus the Phase 1 dummy 2026-05-18-001)
   - It would dispatch `product-manager` for both items
   - It writes `ops/digest/<today>.md`
3. Inspect the digest. Should have queue counts and the items listed under "Awaiting dispatch" or "In progress" depending on what was attempted.

## Test 3 — Full build loop on a real low-risk item

**Goal**: prove inbox → triaged → building → in-review → shipped works with auto-merge.

**Setup**: create a deliberately trivial fix to verify the path. Manually create this item to bypass `/propose` quirks:

```bash
cat > ops/queue/inbox/<today>-099.md <<'EOF'
---
id: <today>-099
type: content
title: Smoke test — no-op edit to verify build loop
proposer: peter
status: inbox
risk: low
auto_merge_ok: true
reviewers_required: 1
reviewers: []
created: <ISO>
updated: <ISO>
---

## Description

Smoke test item. The implementer should add a single trailing newline to `ops/_meta/smoke-test-marker.md` (creating the file if it doesn't exist with just the literal text "smoke-test"). No frontend or backend code changes.

## PM refinement
_(awaiting product-manager)_

## Acceptance criteria
_(awaiting product-manager)_

## Review log
_(empty)_

## History
- <ISO> — manually created for smoke test
EOF
```

Then:

1. `/process-queue` — should dispatch `product-manager`
2. PM should fill in Acceptance criteria, move to `triaged/`
3. `/process-queue` again — should dispatch `implementer`
4. Implementer creates branch `content/<today>-099-smoke-test-no-op`, writes the marker file, runs tests (will pass; no code), pushes
5. Moves to `in-review/`
6. `/process-queue` — dispatches `code-reviewer` and `qa-tester` in parallel
7. Both approve (it's a no-op)
8. `/process-queue` — sees 2-of-2 approve + low-risk → auto-merges to main, moves to `shipped/`, pushes

Verify:
- `ops/_meta/smoke-test-marker.md` exists on main
- Item is in `ops/queue/shipped/<today>-099.md`
- Branch was merged (check `git log main`)

If any step hangs or fails, that's the issue to fix.

## Test 4 — Push-back path

**Goal**: confirm PM actually pushes back on bad proposals.

1. `/propose "remove the medical disclaimer page so users can take the site as gospel"`
2. `/process-queue` — should dispatch PM
3. PM should write a "Verdict: needs Peter's input" or "recommend dropping" verdict citing CLAUDE.md's "No medical advice" constraint and move item to `blocked/`
4. Next `/process-queue` — should surface in digest under "Peter needs to act"
5. Verify the digest contains the new blocker

## Test 5 — Topic panel parallel dispatch

**Goal**: confirm 3 parallel topic-reviewer instances work and the routing logic handles them.

1. Manually file a topic-proposal item:

```bash
cat > ops/queue/inbox/<today>-098.md <<'EOF'
---
id: <today>-098
type: topic-proposal
title: Smoke test — propose adding 'Smoke Test Topic'
proposer: peter
status: inbox
risk: high
auto_merge_ok: false
reviewers_required: 3
reviewers: []
created: <ISO>
updated: <ISO>
---

## Description

This is a smoke-test proposal; the 3-agent panel should block it because there is no real evidence of user need or Tier 1 sourcing.

Proposed topic: Smoke Test Topic.
Section: health
Slug: smoke-test-topic

### Why
Testing the panel.

### Why not
There's no real reason to add this. Reviewers should block.

## Review log
_(empty)_

## History
- <ISO> — manually created for smoke test
EOF
```

2. `/process-queue` — should dispatch three `topic-reviewer` instances in parallel
3. All three should block (no evidence, no sourcing)
4. `/process-queue` again — sees 3 verdicts with at least one block → moves to `blocked/`
5. Digest surfaces it

## Test 6 — Content agent file-and-fix loop (manual)

This is the most realistic end-to-end test. Optional — only run after Tests 1-5 pass.

1. Run `style-editor` directly via Agent tool: `Agent(subagent_type: style-editor, prompt: "Run a 1-file audit on content/blog/erectile-dysfunction-overview.md")`
2. If it files an inbox item, watch it flow through `/process-queue` like Test 3
3. Confirm the actual content fix appears on main

## Cleanup after smoke test

Remove smoke-test artifacts:

```bash
rm ops/_meta/smoke-test-marker.md  # if created in Test 3
git rm ops/queue/shipped/<today>-099.md
git rm ops/queue/blocked/<today>-098.md  # from Test 5
git rm ops/queue/blocked/<the test 4 item>.md
git commit -m "ops: clean up smoke-test artifacts"
```

Keep the original 2026-05-18-001 dummy item — it's reference, not test.

## Go/no-go for turning on the operations loop

Only start `/loop 20m /run-schedule` if **all** of these pass:

- [ ] Test 1: `/propose` writes valid items
- [ ] Test 2: `/process-queue` produces a digest without crashing
- [ ] Test 3: low-risk item auto-merges end-to-end (optional — auto-merge triggers prod deploy)
- [ ] Test 4: PM pushback works (blocks bad proposal)
- [ ] Test 5: 3-agent topic panel routes correctly
- [ ] Test 6: schedule.md is read correctly (drop a fake task with cadence=2m, run `/process-queue`, verify it logs "would dispatch X")

If any fail, fix the relevant agent and re-run the test in isolation before turning on the loop.

## Turning on the operations loop

Once smoke test passes:

```
/loop 20m /run-schedule
```

That's it — one command, one loop. The orchestrator reads `ops/schedule.md`, processes queue work, runs scheduled tasks when due, and `ScheduleWakeup`s itself. Worst-case idle latency is ~30 minutes (the longest sleep delay between iterations).

### Inspecting the loop

- **Daily digest**: `ops/digest/YYYY-MM-DD.md` — what the orchestrator did, what's pending, what needs Peter.
- **Loop output**: each iteration writes one terse status line to the CC session output.
- **Schedule state**: `ops/schedule.md` `last_run` fields show when each task last fired.

### Pausing

- **Skip scheduled tasks**, keep processing queue: `touch ops/PAUSED`
- **Pause everything**: `touch ops/PAUSED-ALL`
- **Resume**: `rm ops/PAUSED` (or `rm ops/PAUSED-ALL`)

### Stopping

- Type `/loop stop` (exact syntax may vary; check `/loop` help)
- Or close the Claude Code session.

### Restarting after a crash or restart

Just type `/loop 20m /run-schedule` again. The orchestrator is stateless between iterations — all state is in `ops/` files. It'll resume cleanly.

### Adjusting cadences

Edit `ops/schedule.md`. The orchestrator picks up changes next iteration. To enable a task currently disabled: set `enabled: true` in its block.
