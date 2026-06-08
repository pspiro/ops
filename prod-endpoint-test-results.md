---
title: Prod API Endpoint Smoke Test — 2026-06-06
tags: [ops/testing, reports]
---

# Prod API endpoint smoke test — 2026-06-06

Target: `https://sexualhealthformen.com/api` (prod, commit `ce1afa7` = current main).
Script: `ops/prod-endpoint-test.py` (read-only GETs + auth-rejection checks; no real
writes, no LLM spend, no emails). 59 checks across all 12 route files.

## Verdict

**36/59 checks passed.** All 23 "failures" trace to **3 root causes** — none of the
failures were random; every public read endpoint and every anon-rejection check passed.

### Finding 1 — forum topic detail + replies return 500 for EVERY id (real bug, P1)

`GET /community/topics/view/:id` and `GET /community/topics/replies/:topicId` return
`500 Internal server error` for every id (tested 0, 1, 5, 50, 500, 5000, 999999, `abc`).

Root cause: `backend/src/routes/community.ts:103` (and the replies route) pass
`req.params.id` — a **string** — straight into Prisma `where: { id: ... }` for an
**Int** column (forum IDs are SERIAL ints). Prisma rejects the type → 500.
Missing `parseInt()`.

Currently masked on prod because the forum is empty (see Finding 4) so no one can
click into a topic — but any topic page would be broken.

Filed: `ops/queue/inbox/2026-06-06-013.md`

### Finding 2 — comments are broken on every prod news page (real bug, P1)

`GET /comments/news/<slug>` → 500. The `comments.content_id` column is UUID; news
items without an explicit `id:` in frontmatter fall back to **slug-as-id**
(per `newsContent.ts`). All **8 of 8** current prod news items use slug-as-id, so the
comments fetch on every news detail page 500s. Same class of bug: any non-UUID
`contentId` (e.g. `/comments/blog/not-a-uuid`) also 500s instead of 400/404.

Fix options: catch the cast error / validate UUID format → return empty list or 400;
and/or assign real UUIDs to news frontmatter.

Filed: `ops/queue/inbox/2026-06-06-011.md`

### Finding 3 — seeded test accounts don't exist on prod → 17 auth checks unverifiable

`admin@gmail.com`, `moderator@sexualhealthformen.com`, `james@example.com` all get
401 on prod login. Prod `users` table has exactly 2 real members
(dovidfeldman@gmail.com, peteraspiro@gmail.com) — no admin, no moderator.

- This is arguably **good** (known test passwords from CLAUDE.md shouldn't exist on prod).
- But it means: every role-gated check (admin stats, user admin, flags queue, bookmarks,
  member-vs-mod 403s) **could not be tested on prod**, and —
- **frontend-sentry's daily login + forum-CRUD + comment tests against prod can't ever
  have been passing** — it uses `james@example.com`. Its prod coverage of authed flows
  is silently zero.
- Also notable: **no admin account exists on prod at all** — the admin UI is unusable
  in production.

Decision needed (filed as queue item): create dedicated prod test/admin accounts with
strong unique passwords (stored in credentials doc), or accept no authed testing on prod.

Filed: `ops/queue/inbox/2026-06-06-012.md`

### Finding 4 — prod forum is completely empty (observation)

`community_topics` = 0 rows, `community_replies` = 0 rows, stats endpoint says
`{"members":2,"discussions":0}`. `deploy/pull-forum.sh` implies prod once had forum
data. Possibly intentional (real users only, no seeding) — flagged for Peter's
awareness, no action filed.

## Full results

| Area | Checks | Result |
|---|---|---|
| Public reads (topics, blog, news, community list/stats, comments on blog, user profile) | 14 | all PASS |
| 404s on missing slugs | 3 | PASS (except community → Finding 1) |
| Anon 401 rejections on all write routes | 13 | all PASS |
| Validation-level checks (register, reset-password, journey ×3, contact) | 6 | all PASS |
| Role-gated (login-dependent) | 17 | blocked by Finding 3 |
| Community detail/replies | 2 | FAIL → Finding 1 |
| Comments on news | 1 | FAIL → Finding 2 |

Raw per-check output: run `python ops/prod-endpoint-test.py`.
