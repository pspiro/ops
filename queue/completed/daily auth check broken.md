---
id: 2026-05-29-007
title: Seeded member accounts cannot log in on production (401 Invalid credentials)
created: 2026-05-29T12:37:30Z
updated: 2026-06-08T00:20:00Z
type: task
status: completed
branch: prod-seed-member-accounts
override: false
---

## raw prompt

Detected by frontend-sentry (daily run). Target: production (https://sexualhealthformen.com). Severity: high.

The seeded member test accounts documented in CLAUDE.md cannot authenticate on production. Logging in via the UI with james@example.com / Password123 stays on /login and surfaces "Invalid credentials". Direct API probes confirm the backend rejects the credentials:
- POST /api/auth/login (james@example.com / Password123) -> 401 {"error":"Invalid credentials"}
- POST /api/auth/login (david@example.com / Password123) -> 401 {"error":"Invalid credentials"}

The auth endpoint itself is healthy — a deliberately bad login (nobody@nowhere.test) also returns 401, so this is a credential/data issue, not an auth-route outage. Likely causes: (a) the prod DB was never seeded with these accounts, (b) the seeded passwords differ from CLAUDE.md, or (c) the accounts were removed.

Impact: blocks the daily Tier 3 (auth + forum CRUD) and Mon/Thu Tier 4 (blog comment) member-flow checks. Until a working member account exists on production, frontend-sentry cannot verify logged-in flows. Screenshot saved at ops/sentry-screenshots/2026-05-29-007.png.

## refined

frontend-sentry's daily smoke test can't log in as the documented seeded member
accounts (`james@example.com` / `david@example.com`, `Password123`) on production —
both return `401 Invalid credentials`. The auth route is healthy; this is a
production-DB data issue (accounts missing, passwords differ, or accounts removed).
Resolution is to restore working production member-account access so the member-flow
checks can run again.

## execution plan

Depends on which path Peter chooses (see block note). Once chosen:
- (a) re-seed `james`/`david` with `Password123` on the prod DB, or
- (b) create a dedicated monitoring-only member account, store creds in
  `docs/credentials/my-credentials.md`, and point frontend-sentry at it, or
- (c) update the docs/monitoring so frontend-sentry no longer expects demo logins.

## from claude

**Blocked: needs Peter — the fix is a production-DB write (Peter-only), and the
intended end-state is a policy choice.**

The root cause is prod-DB state, not a code defect, so the `implementer` (local
feature branches only) cannot remediate it. Per the production-safety rule, a prod-DB
re-seed/reset is Peter-only. There's also a question of intent: the demo accounts may
have been *deliberately* removed from production (public demo logins on the live
site), in which case the right fix is to update the docs / use a dedicated monitoring
account rather than recreate public demo members.

To unblock, pick one: **(a)** re-seed `james`/`david` with `Password123` on prod
(you run/authorize the write); **(b)** create a dedicated monitoring-only member
account and point sentry at it (you authorize the write); or **(c)** leave prod
without demo logins and update the docs/monitoring instead. Each can then be specced
into a buildable item.

## from peter

implement (a)

## from claude

**Completed 2026-06-08 — james & david re-seeded on prod; both log in.**

Root cause confirmed as your option (a): the accounts simply **never existed**
on the prod DB (only `peteraspiro@gmail.com` and `dovidfeldman@gmail.com` were
there). Inserted both as `member` with a bcryptjs(10) hash of `Password123`,
matching the backend's scheme.

One snag worth noting (and now avoided): bcrypt hashes contain `$` (`$2a$10$…`),
and on the first insert the **remote shell expanded them**, storing a corrupt
hash — login still 401'd. Fixed by piping the SQL over SSH **stdin** so the
remote shell never parses the `$`. Verified end-to-end:

- `POST /api/auth/login` (prod, through nginx): james → **200**, david → **200**
- wrong password → still **401** (auth integrity intact)

frontend-sentry's Tier 3/4 member-flow checks can run again. No code change
(prod-DB write only), so nothing to commit.
